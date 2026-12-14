#define _GNU_SOURCE

#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdarg.h>
#include <stdbool.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/epoll.h>
#include <sys/file.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/time.h>
#include <sys/un.h>
#include <time.h>
#include <unistd.h>

#include "bridge.h"
#include "common/protocol.h"
#include "common/socket_utils.h"

#define MAX_EVENTS 16
/* Hello fd set: { buf_ready, fence, data, shm, audio }. The daemon only relays
 * the fds; it never interprets the slots. */
#define MAX_FDS    5

struct client {
    int  ctrl_fd;
    bool is_consumer;
};

static struct client *consumer;
static struct client *producer;
static int epoll_fd;
static volatile sig_atomic_t running = 1;

static struct screen_info stored_screen;
static bool has_screen_info;

static int deposited_fds[MAX_FDS];
static int deposited_fd_count;

static bool producer_waiting_screen;
static bool producer_waiting_fds;

static void daemon_log(const char *format, ...)
{
    struct timeval now;
    struct tm *local_time;
    va_list args;

    if (gettimeofday(&now, NULL) == 0 &&
        (local_time = localtime(&now.tv_sec)) != NULL) {
        fprintf(stderr, "%02d-%02d %02d:%02d:%02d.%03ld  ",
                local_time->tm_mon + 1, local_time->tm_mday,
                local_time->tm_hour, local_time->tm_min, local_time->tm_sec,
                now.tv_usec / 1000);
    } else {
        fputs("00-00 00:00:00.000  ", stderr);
    }

    va_start(args, format);
    vfprintf(stderr, format, args);
    va_end(args);
}

static void daemon_perror(const char *message)
{
    int saved_errno = errno;

    daemon_log("%s: %s\n", message, strerror(saved_errno));
}

static const char *default_socket_path(void)
{
    static char path[sizeof(((struct sockaddr_un *)0)->sun_path)];
    const char *tmpdir = getenv("TMPDIR");

    if (!tmpdir || tmpdir[0] == '\0')
        tmpdir = "/data/data/com.termux/files/usr/tmp";

    if (snprintf(path, sizeof(path), "%s/anland/display_daemon.sock", tmpdir) >=
        (int)sizeof(path)) {
        daemon_log("daemon: default socket path is too long\n");
        exit(1);
    }

    return path;
}

static const char *parse_socket_path(int argc, char **argv, bool *daemon_only)
{
    const char *path = NULL;

    for (int i = 1; i < argc; ++i) {
        if (strcmp(argv[i], "--daemon-only") == 0) {
            *daemon_only = true;
        } else if (!path && strcmp(argv[i], "--socket") == 0) {
            if (++i >= argc || !argv[i][0])
                return NULL;
            path = argv[i];
        } else if (!path && argv[i][0] && argv[i][0] != '-') {
            path = argv[i];
        } else {
            return NULL;
        }
    }
    return path ? path : default_socket_path();
}

static int ensure_socket_parent(const char *sock_path)
{
    char dir[sizeof(((struct sockaddr_un *)0)->sun_path)];
    char *slash;

    if (strlen(sock_path) >= sizeof(dir)) {
        daemon_log("daemon: socket path is too long\n");
        return -1;
    }

    strcpy(dir, sock_path);
    slash = strrchr(dir, '/');
    if (!slash)
        return 0;
    *slash = '\0';
    if (dir[0] == '\0')
        return 0;

    if (mkdir(dir, 0700) < 0 && errno != EEXIST) {
        daemon_perror("mkdir");
        return -1;
    }
    return 0;
}

static int lock_socket_path(const char *sock_path)
{
    char path[sizeof(((struct sockaddr_un *)0)->sun_path) + sizeof(".lock")];
    snprintf(path, sizeof(path), "%s.lock", sock_path);

    int fd = open(path, O_CREAT | O_RDONLY | O_CLOEXEC | O_NOFOLLOW | O_NONBLOCK, 0600);
    if (fd < 0) {
        daemon_perror("open socket lock");
        return -1;
    }
    struct stat st;
    if (fstat(fd, &st) < 0 || !S_ISREG(st.st_mode)) {
        daemon_log("daemon: socket lock is not a regular file\n");
        close(fd);
        return -1;
    }
    if (flock(fd, LOCK_EX | LOCK_NB) < 0) {
        daemon_perror("lock socket (another anland may be running)");
        close(fd);
        return -1;
    }
    /* Keep the lock file in place: unlinking it would let another process lock
     * a different inode while this daemon still owns the socket. */
    return fd;
}

static int bind_socket(int fd, const struct sockaddr_un *addr)
{
    if (bind(fd, (const struct sockaddr *)addr, sizeof(*addr)) == 0)
        return 0;
    if (errno != EADDRINUSE)
        return -1;

    struct stat st;
    if (lstat(addr->sun_path, &st) < 0)
        return -1;
    if (!S_ISSOCK(st.st_mode)) {
        errno = EADDRINUSE;
        return -1;
    }

    /* Older daemons do not hold our lock. Probe only an existing socket, and
     * only remove it if the kernel reports that nobody is listening. */
    int probe = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC | SOCK_NONBLOCK, 0);
    if (probe < 0)
        return -1;
    int result = connect(probe, (const struct sockaddr *)addr, sizeof(*addr));
    int error = errno;
    close(probe);
    if (result == 0 || error != ECONNREFUSED) {
        errno = EADDRINUSE;
        return -1;
    }
    if (unlink(addr->sun_path) < 0)
        return -1;
    return bind(fd, (const struct sockaddr *)addr, sizeof(*addr));
}

static void handle_signal(int sig)
{
    (void)sig;
    running = 0;
}

static void client_free(struct client *c)
{
    if (!c) return;
    if (c->ctrl_fd >= 0) {
        epoll_ctl(epoll_fd, EPOLL_CTL_DEL, c->ctrl_fd, NULL);
        close(c->ctrl_fd);
    }
    free(c);
}

static void clear_deposited_fds(void)
{
    for (int i = 0; i < deposited_fd_count; i++)
        close(deposited_fds[i]);
    deposited_fd_count = 0;
}

static int send_ctrl(int fd, uint32_t type)
{
    struct ctrl_msg msg = { .type = type, .size = 0 };
    return send_all(fd, &msg, sizeof(msg));
}

static int send_screen_info_msg(int fd)
{
    struct ctrl_msg hdr = { .type = CTRL_MSG_SCREEN_INFO, .size = sizeof(struct screen_info) };
    uint8_t buf[sizeof(struct ctrl_msg) + sizeof(struct screen_info)];
    memcpy(buf, &hdr, sizeof(hdr));
    memcpy(buf + sizeof(hdr), &stored_screen, sizeof(stored_screen));
    return send_all(fd, buf, sizeof(buf));
}

static void try_deliver_fds(void)
{
    if (!producer || deposited_fd_count < MAX_FDS) {
        producer_waiting_fds = true;
        return;
    }

    struct ctrl_msg msg = { .type = CTRL_MSG_FDS_READY, .size = 0 };
    if (send_fds(producer->ctrl_fd, &msg, sizeof(msg),
                 deposited_fds, deposited_fd_count) < 0) {
        daemon_log("daemon: failed to send fds to producer\n");
        producer_waiting_fds = true;
        return;
    }

    if (consumer)
        send_ctrl(consumer->ctrl_fd, CTRL_MSG_FDS_READY);

    for (int i = 0; i < deposited_fd_count; i++)
        close(deposited_fds[i]);
    deposited_fd_count = 0;
    producer_waiting_fds = false;

    daemon_log("daemon: fds delivered to producer\n");
}

/*
 * Tear down whichever role this client holds, reset the associated state, then free
 * it. Used both for real disconnects (EPOLLHUP / recv error) and to evict a stale
 * client when a new one takes over the same role -- whether the old client is still
 * alive or already a ghost, finding one is reason enough to drop it.
 *
 * The role pointer is cleared BEFORE client_free() so that any event still queued for
 * this client in the current epoll batch fails the "is it a current role?" guard in
 * the main loop and is skipped instead of dereferencing freed memory.
 */
static void drop_client(struct client *c)
{
    if (!c)
        return;
    if (c == consumer) {
        daemon_log("daemon: consumer disconnected\n");
        consumer = NULL;
        /* The deposited fds belong to the consumer that just left; a future producer
         * must never be handed this stale set. Drop them together with the consumer. */
        clear_deposited_fds();
    } else if (c == producer) {
        daemon_log("daemon: producer disconnected\n");
        producer = NULL;
        producer_waiting_screen = false;
        producer_waiting_fds = false;
    }
    client_free(c);
}

static void handle_client_data(struct client *c)
{
    struct ctrl_msg hdr;
    int fds[MAX_FDS];
    int fd_count = 0;

    int n = recv_fds(c->ctrl_fd, &hdr, sizeof(hdr), fds, MAX_FDS, &fd_count);
    if (n <= 0) {
        drop_client(c);
        return;
    }

    uint8_t payload[sizeof(struct screen_info)];
    if (hdr.size > 0) {
        if (hdr.size > sizeof(payload) || recv_all(c->ctrl_fd, payload, hdr.size) < 0) {
            drop_client(c);
            return;
        }
    }

    switch (hdr.type) {
    case CTRL_MSG_CONSUMER_HELLO:
        if (c == consumer && fd_count >= MAX_FDS - 1) {
            clear_deposited_fds();
            memcpy(deposited_fds, fds, sizeof(int) * fd_count);
            deposited_fd_count = fd_count;
            daemon_log("daemon: consumer re-deposited %d fds\n", fd_count);
            if (producer_waiting_fds)
                try_deliver_fds();
        }
        break;

    case CTRL_MSG_SCREEN_INFO:
        if (c == consumer && hdr.size == sizeof(struct screen_info)) {
            struct screen_info si;
            memcpy(&si, payload, sizeof(si));
            /* Always accept the consumer's screen info, even if it differs from a
             * previous connection — the Android display may have rotated or switched
             * resolution. Overwrite and forward to any waiting producer. */
            stored_screen = si;
            has_screen_info = true;
            daemon_log("daemon: screen info %ux%u fmt=%u\n",
                       si.width, si.height, si.format);
            if (producer_waiting_screen && producer) {
                send_screen_info_msg(producer->ctrl_fd);
                producer_waiting_screen = false;
            }
        }
        break;

    case CTRL_MSG_PICKUP_FDS:
        if (c == producer)
            try_deliver_fds();
        break;

    default:
        break;
    }
}

static void handle_new_connection(int listen_fd)
{
    int client_fd = accept(listen_fd, NULL, NULL);
    if (client_fd < 0)
        return;

    struct ctrl_msg hdr;
    int fds[MAX_FDS];
    int fd_count = 0;

    int n = recv_fds(client_fd, &hdr, sizeof(hdr), fds, MAX_FDS, &fd_count);
    if (n < (int)sizeof(struct ctrl_msg)) {
        close(client_fd);
        return;
    }

    struct client *c = calloc(1, sizeof(*c));
    if (!c) {
        close(client_fd);
        return;
    }
    c->ctrl_fd = client_fd;

    if (hdr.type == CTRL_MSG_CONSUMER_HELLO) {
        /* Evict any prior consumer (alive or ghost) and its stale deposit before this
         * one takes over the role. */
        if (consumer)
            drop_client(consumer);
        c->is_consumer = true;
        consumer = c;

        clear_deposited_fds();
        memcpy(deposited_fds, fds, sizeof(int) * fd_count);
        deposited_fd_count = fd_count;
        daemon_log("daemon: consumer connected, %d fds\n", fd_count);

        if (producer_waiting_fds)
            try_deliver_fds();

    } else if (hdr.type == CTRL_MSG_PRODUCER_HELLO) {
        /* Evict any prior producer (alive or ghost) before this one takes over. */
        if (producer)
            drop_client(producer);
        c->is_consumer = false;
        producer = c;
        producer_waiting_screen = false;
        producer_waiting_fds = false;
        daemon_log("daemon: producer connected\n");

        if (has_screen_info)
            send_screen_info_msg(client_fd);
        else
            producer_waiting_screen = true;

    } else {
        close(client_fd);
        free(c);
        return;
    }

    struct epoll_event ev = { .events = EPOLLIN | EPOLLHUP | EPOLLERR, .data.ptr = c };
    epoll_ctl(epoll_fd, EPOLL_CTL_ADD, client_fd, &ev);
}

int main(int argc, char **argv)
{
    bool daemon_only = false;
    const char *sock_path = parse_socket_path(argc, argv, &daemon_only);
    if (!sock_path) {
        fputs("usage: anland [--daemon-only] [--socket PATH | PATH]\n", stderr);
        return 1;
    }

    struct sigaction action = { .sa_handler = handle_signal };
    sigemptyset(&action.sa_mask);
    if (sigaction(SIGINT, &action, NULL) < 0 || sigaction(SIGTERM, &action, NULL) < 0) {
        daemon_perror("sigaction");
        return 1;
    }
    signal(SIGPIPE, SIG_IGN);
    /* Keep an exited bridge waitable even if the caller ignored SIGCHLD.
     * Its PID must not be recycled before we reap it or use it for cleanup. */
    action.sa_handler = SIG_DFL;
    if (sigaction(SIGCHLD, &action, NULL) < 0) {
        daemon_perror("sigaction SIGCHLD");
        return 1;
    }

    if (ensure_socket_parent(sock_path) < 0)
        return 1;
    int lock_fd = lock_socket_path(sock_path);
    if (lock_fd < 0)
        return 1;

    int listen_fd = -1;
    pid_t bridge_pid = 0;
    bool bound = false;
    int status = 1;
    epoll_fd = -1;

    listen_fd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (listen_fd < 0) {
        daemon_perror("socket");
        goto cleanup;
    }

    struct sockaddr_un addr = { .sun_family = AF_UNIX };
    memcpy(addr.sun_path, sock_path, strlen(sock_path) + 1);
    if (bind_socket(listen_fd, &addr) < 0) {
        daemon_perror("bind");
        goto cleanup;
    }
    bound = true;
    if (listen(listen_fd, 4) < 0) {
        daemon_perror("listen");
        goto cleanup;
    }

    epoll_fd = epoll_create1(EPOLL_CLOEXEC);
    struct epoll_event ev = { .events = EPOLLIN, .data.ptr = NULL };
    if (epoll_fd < 0 || epoll_ctl(epoll_fd, EPOLL_CTL_ADD, listen_fd, &ev) < 0) {
        daemon_perror("set up listening epoll event");
        goto cleanup;
    }

    daemon_log("daemon: listening on %s\n", sock_path);
    if (!daemon_only && running)
        bridge_pid = bridge_start(sock_path);

    status = 0;
    struct epoll_event events[MAX_EVENTS];
    while (running) {
        bridge_reap(&bridge_pid);
        int nfds = epoll_wait(epoll_fd, events, MAX_EVENTS, 1000);
        if (nfds < 0) {
            if (errno == EINTR)
                continue;
            daemon_perror("epoll_wait");
            status = 1;
            break;
        }
        for (int i = 0; i < nfds && running; i++) {
            if (events[i].data.ptr == NULL) {
                handle_new_connection(listen_fd);
            } else {
                struct client *c = events[i].data.ptr;
                /* A client freed earlier in this same batch -- a real disconnect, or
                 * one evicted by a new connection taking over its role -- leaves a
                 * stale event behind. Skip anything that is no longer a current role
                 * so we never touch freed memory. */
                if (c != consumer && c != producer)
                    continue;
                if (events[i].events & (EPOLLHUP | EPOLLERR))
                    drop_client(c);
                else
                    handle_client_data(c);
            }
        }
    }

cleanup:
    bridge_stop(bridge_pid);
    clear_deposited_fds();
    client_free(consumer);
    client_free(producer);
    if (listen_fd >= 0)
        close(listen_fd);
    if (epoll_fd >= 0)
        close(epoll_fd);
    if (bound)
        unlink(sock_path);
    close(lock_fd);
    daemon_log("daemon: shutdown\n");
    return status;
}

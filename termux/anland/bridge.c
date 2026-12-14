#define _GNU_SOURCE

#include "bridge.h"

#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <signal.h>
#include <stdbool.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/prctl.h>
#include <sys/wait.h>
#include <unistd.h>

#define APP_PROCESS "/system/bin/app_process"
#define BRIDGE_JAR "anland-bridge.jar"

static bool find_bridge_jar(char *jar, size_t size)
{
    char executable[PATH_MAX];
    ssize_t len = readlink("/proc/self/exe", executable, sizeof(executable) - 1);
    if (len < 0 || (size_t)len == sizeof(executable) - 1)
        return false;
    executable[len] = '\0';
    char *slash = strrchr(executable, '/');
    if (!slash)
        return false;
    *slash = '\0';

    int n = snprintf(jar, size, "%s/../libexec/anland/%s", executable, BRIDGE_JAR);
    if (n >= 0 && (size_t)n < size && access(jar, R_OK) == 0)
        return true;

    /* The local build script puts the companion JAR next to its executable. */
    n = snprintf(jar, size, "%s/%s", executable, BRIDGE_JAR);
    return n >= 0 && (size_t)n < size && access(jar, R_OK) == 0;
}

pid_t bridge_start(const char *socket_path)
{
    if (access(APP_PROCESS, X_OK) < 0)
        return 0;

    char jar[PATH_MAX];
    if (!find_bridge_jar(jar, sizeof(jar))) {
        fputs("anland: companion JAR not found; compatible bridge skipped\n", stderr);
        return 0;
    }

    pid_t parent = getpid();
    pid_t pid = fork();
    if (pid != 0) {
        if (pid < 0)
            perror("anland: could not fork compatible bridge");
        return pid > 0 ? pid : 0;
    }

    /* The recheck covers a parent exit between fork and prctl. Do not leave an
     * app_process behind even if the daemon is killed without running cleanup. */
    if (prctl(PR_SET_PDEATHSIG, (unsigned long)SIGKILL, 0UL, 0UL, 0UL) < 0) {
        perror("anland: could not set compatible bridge parent-death signal");
        _exit(1);
    }
    if (getppid() != parent)
        _exit(1);

    int null_fd = open("/dev/null", O_RDONLY);
    if (null_fd < 0 || dup2(null_fd, STDIN_FILENO) < 0) {
        perror("anland: could not redirect compatible bridge stdin");
        _exit(1);
    }
    if (null_fd != STDIN_FILENO)
        close(null_fd);

    if (setenv("CLASSPATH", jar, 1) < 0 || setenv("PATH", "/system/bin:/system/xbin", 1) < 0 ||
        unsetenv("LD_LIBRARY_PATH") < 0 || unsetenv("LD_PRELOAD") < 0) {
        perror("anland: could not set compatible bridge environment");
        _exit(1);
    }
    signal(SIGPIPE, SIG_DFL);
    execl(APP_PROCESS, APP_PROCESS, "-Xnoimage-dex2oat", "/", "--nice-name=anland-bridge",
          "com.anland.termux.AnlandBridge", socket_path, (char *)NULL);
    perror("anland: could not exec compatible bridge");
    _exit(1);
}

void bridge_reap(pid_t *pid)
{
    if (*pid <= 0)
        return;

    int status;
    pid_t result = waitpid(*pid, &status, WNOHANG);
    if (result > 0) {
        if (WIFEXITED(status) && WEXITSTATUS(status) != 0)
            fprintf(stderr, "anland: compatible bridge exited with status %d\n", WEXITSTATUS(status));
        else if (WIFSIGNALED(status))
            fprintf(stderr, "anland: compatible bridge terminated by signal %d\n", WTERMSIG(status));
        *pid = 0;
    } else if (result < 0 && errno == ECHILD) {
        *pid = 0;
    }
}

void bridge_stop(pid_t pid)
{
    if (pid <= 0)
        return;

    /* The bridge holds no persistent state. Kill just our own child so exit
     * cannot hang in app_process or its Binder threads. */
    kill(pid, SIGKILL);
    while (waitpid(pid, NULL, 0) < 0 && errno == EINTR) {
    }
}

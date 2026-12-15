#ifndef ANLAND_BRIDGE_H
#define ANLAND_BRIDGE_H

#include <sys/types.h>

pid_t bridge_start(const char *socket_path);
void bridge_reap(pid_t *pid);
void bridge_stop(pid_t pid);

#endif

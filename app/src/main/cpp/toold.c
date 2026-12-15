#define _GNU_SOURCE
#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <fcntl.h>
#include <errno.h>
#include <signal.h>
#include <pthread.h>
#include <sys/socket.h>
#include <poll.h>
#include <termios.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <sys/stat.h>
#include <time.h>

#define MAX_TASKS 32
#define OUT_BUF_SIZE 65536

typedef enum {
    TASK_UNUSED = 0,
    TASK_RUNNING = 1,
    TASK_WAITING_INPUT = 2,
    TASK_ENDED = 3,
    TASK_TIMED_OUT = 4
} TaskState;

typedef struct {
    int used;
    char id[64];
    char command[512];
    pid_t pid;
    int master_fd;
    int tee_fd;
    TaskState state;
    int exit_code;
    long long start_ms;
    long long last_output_ms;
    int timeout_sec;
    int notified;
    char output[OUT_BUF_SIZE];
    int out_len;
} Task;

static Task g_tasks[MAX_TASKS];
static pthread_mutex_t g_lock = PTHREAD_MUTEX_INITIALIZER;
static int g_started = 0;
static char g_home_dir[512] = "/data/local/tmp";

static long long now_ms(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long long)ts.tv_sec * 1000LL + ts.tv_nsec / 1000000LL;
}

static void append_output(Task *t, const char *buf, int n) {
    if (n <= 0) return;
    if (t->out_len + n >= OUT_BUF_SIZE) {
        int keep = OUT_BUF_SIZE / 2;
        if (n >= OUT_BUF_SIZE - 1) {
            memcpy(t->output, buf + (n - (OUT_BUF_SIZE - 1)), OUT_BUF_SIZE - 1);
            t->out_len = OUT_BUF_SIZE - 1;
        } else {
            memmove(t->output, t->output + (t->out_len - keep), keep);
            memcpy(t->output + keep, buf, n);
            t->out_len = keep + n;
        }
    } else {
        memcpy(t->output + t->out_len, buf, n);
        t->out_len += n;
    }
    t->output[t->out_len] = '\0';
    t->last_output_ms = now_ms();
}

static int open_android_pty(int *master_out, int *slave_out) {
    int m = open("/dev/ptmx", O_RDWR | O_NOCTTY);
    if (m < 0) return -1;
    if (grantpt(m) != 0 || unlockpt(m) != 0) {
        close(m);
        return -1;
    }
    char *slave_name = ptsname(m);
    if (!slave_name) {
        close(m);
        return -1;
    }
    int s = open(slave_name, O_RDWR | O_NOCTTY);
    if (s < 0) {
        close(m);
        return -1;
    }
    struct winsize ws = {24, 80, 0, 0};
    ioctl(s, TIOCSWINSZ, &ws);
    *master_out = m;
    *slave_out = s;
    return 0;
}

static void *daemon_loop(void *arg) {
    (void)arg;
    char buf[4096];
    while (1) {
        struct pollfd pfds[MAX_TASKS];
        int task_idx[MAX_TASKS];
        int nfds = 0;

        pthread_mutex_lock(&g_lock);
        long long tnow = now_ms();
        for (int i = 0; i < MAX_TASKS; i++) {
            Task *t = &g_tasks[i];
            if (!t->used) continue;

            if (t->state == TASK_RUNNING || t->state == TASK_WAITING_INPUT) {
                // Check timeout
                if (t->timeout_sec > 0 && (tnow - t->start_ms) >= (long long)t->timeout_sec * 1000LL) {
                    if (t->pid > 0) kill(-t->pid, SIGKILL);
                    t->state = TASK_TIMED_OUT;
                    t->exit_code = -1;
                    if (t->master_fd > 2) {
                        close(t->master_fd);
                        t->master_fd = -1;
                    }
                    continue;
                }

                // Check if child exited
                int status = 0;
                pid_t w = waitpid(t->pid, &status, WNOHANG);
                if (w > 0) {
                    // Drain any remaining bytes from master_fd
                    if (t->master_fd > 2) {
                        fcntl(t->master_fd, F_SETFL, O_NONBLOCK);
                        ssize_t r;
                        while ((r = read(t->master_fd, buf, sizeof(buf))) > 0) {
                            append_output(t, buf, (int)r);
                        }
                        close(t->master_fd);
                        t->master_fd = -1;
                    }
                    t->state = TASK_ENDED;
                    t->exit_code = WIFEXITED(status) ? WEXITSTATUS(status) : -1;
                    continue;
                }

                // Heuristic: if alive and no output for >= 400ms, mark waiting_for_input
                if (t->state == TASK_RUNNING && (tnow - t->last_output_ms) >= 400) {
                    t->state = TASK_WAITING_INPUT;
                }

                if (t->master_fd >= 0) {
                    pfds[nfds].fd = t->master_fd;
                    pfds[nfds].events = POLLIN;
                    pfds[nfds].revents = 0;
                    task_idx[nfds] = i;
                    nfds++;
                }
            }
        }
        pthread_mutex_unlock(&g_lock);

        if (nfds > 0) {
            int pr = poll(pfds, nfds, 60);
            if (pr > 0) {
                pthread_mutex_lock(&g_lock);
                for (int k = 0; k < nfds; k++) {
                    if (pfds[k].revents & (POLLIN | POLLHUP)) {
                        Task *t = &g_tasks[task_idx[k]];
                        if (t->used && t->master_fd == pfds[k].fd) {
                            fcntl(t->master_fd, F_SETFL, O_NONBLOCK);
                            ssize_t r = read(t->master_fd, buf, sizeof(buf));
                            if (r > 0) {
                                append_output(t, buf, (int)r);
                                if (t->tee_fd > 2) {
                                    ssize_t w = send(t->tee_fd, buf, (size_t)r, MSG_NOSIGNAL);
                                    if (w < 0 && errno != EAGAIN && errno != EWOULDBLOCK) {
                                        close(t->tee_fd);
                                        t->tee_fd = -1;
                                    }
                                }
                                if (t->state == TASK_WAITING_INPUT) t->state = TASK_RUNNING;
                            }
                        }
                    }
                }
                pthread_mutex_unlock(&g_lock);
            }
        } else {
            usleep(60000);
        }
    }
    return NULL;
}

static void json_escape(const char *src, char *dst, int dst_size) {
    int j = 0;
    for (int i = 0; src[i] && j < dst_size - 7; i++) {
        unsigned char c = (unsigned char)src[i];
        if (c == '"' || c == '\\') {
            dst[j++] = '\\';
            dst[j++] = c;
        } else if (c == '\n') {
            dst[j++] = '\\';
            dst[j++] = 'n';
        } else if (c == '\r') {
            dst[j++] = '\\';
            dst[j++] = 'r';
        } else if (c == '\t') {
            dst[j++] = '\\';
            dst[j++] = 't';
        } else if (c < 32) {
            j += snprintf(dst + j, dst_size - j, "\\u%04x", c);
        } else {
            dst[j++] = c;
        }
    }
    dst[j] = '\0';
}

static const char *state_str(TaskState s) {
    switch (s) {
        case TASK_RUNNING: return "running";
        case TASK_WAITING_INPUT: return "waiting_for_input";
        case TASK_ENDED: return "ended";
        case TASK_TIMED_OUT: return "timed_out";
        default: return "unknown";
    }
}

static Task *find_task(const char *id) {
    for (int i = 0; i < MAX_TASKS; i++) {
        if (g_tasks[i].used && strcmp(g_tasks[i].id, id) == 0) return &g_tasks[i];
    }
    return NULL;
}

static void format_task_json(Task *t, char *out, int out_size) {
    char esc_id[192], esc_out[OUT_BUF_SIZE * 2];
    json_escape(t->id, esc_id, sizeof(esc_id));
    int tail_start = t->out_len > 12000 ? t->out_len - 12000 : 0;
    json_escape(t->output + tail_start, esc_out, sizeof(esc_out));
    snprintf(out, out_size,
             "{\"id\":\"%s\",\"status\":\"%s\",\"exit_code\":%d,\"output\":\"%s\"}",
             esc_id, state_str(t->state), t->exit_code, esc_out);
}

JNIEXPORT void JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativeInit(JNIEnv *env, jobject thiz, jstring homeDir) {
    (void)thiz;
    const char *h = (*env)->GetStringUTFChars(env, homeDir, NULL);
    pthread_mutex_lock(&g_lock);
    if (h) {
        snprintf(g_home_dir, sizeof(g_home_dir), "%s", h);
        mkdir(g_home_dir, 0755);
    }
    if (!g_started) {
        g_started = 1;
        pthread_t th;
        pthread_create(&th, NULL, daemon_loop, NULL);
        pthread_detach(th);
    }
    pthread_mutex_unlock(&g_lock);
    if (h) (*env)->ReleaseStringUTFChars(env, homeDir, h);
}

JNIEXPORT jstring JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativeRunCommand(
    JNIEnv *env, jobject thiz,
    jstring jId, jstring jCmd, jstring jPath, jint waitMs, jint timeoutSec
) {
    (void)thiz;
    const char *id = (*env)->GetStringUTFChars(env, jId, NULL);
    const char *cmd = (*env)->GetStringUTFChars(env, jCmd, NULL);
    const char *path = (*env)->GetStringUTFChars(env, jPath, NULL);

    int master_fd = -1, slave_fd = -1;
    if (open_android_pty(&master_fd, &slave_fd) != 0) {
        if (id) (*env)->ReleaseStringUTFChars(env, jId, id);
        if (cmd) (*env)->ReleaseStringUTFChars(env, jCmd, cmd);
        if (path) (*env)->ReleaseStringUTFChars(env, jPath, path);
        return (*env)->NewStringUTF(env, "{\"error\":\"Failed to open PTY\"}");
    }

    pid_t pid = fork();
    if (pid == 0) {
        setsid();
        ioctl(slave_fd, TIOCSCTTY, 0);
        dup2(slave_fd, STDIN_FILENO);
        dup2(slave_fd, STDOUT_FILENO);
        dup2(slave_fd, STDERR_FILENO);
        if (slave_fd > 2) close(slave_fd);
        if (master_fd > 2) close(master_fd);

        setenv("HOME", g_home_dir, 1);
        setenv("TERM", "xterm-256color", 1);
        const char *cwd = (path && path[0]) ? path : g_home_dir;
        if (chdir(cwd) != 0) chdir(g_home_dir);

        execl("/system/bin/sh", "sh", "-c", cmd, (char *)NULL);
        _exit(127);
    }

    close(slave_fd);

    if (pid < 0) {
        close(master_fd);
        if (id) (*env)->ReleaseStringUTFChars(env, jId, id);
        if (cmd) (*env)->ReleaseStringUTFChars(env, jCmd, cmd);
        if (path) (*env)->ReleaseStringUTFChars(env, jPath, path);
        return (*env)->NewStringUTF(env, "{\"error\":\"fork() failed\"}");
    }

    pthread_mutex_lock(&g_lock);
    Task *slot = find_task(id);
    if (!slot) {
        for (int i = 0; i < MAX_TASKS; i++) {
            if (!g_tasks[i].used) { slot = &g_tasks[i]; break; }
        }
        if (!slot) {
            for (int i = 0; i < MAX_TASKS; i++) {
                if (g_tasks[i].state == TASK_ENDED || g_tasks[i].state == TASK_TIMED_OUT) {
                    slot = &g_tasks[i];
                    break;
                }
            }
        }
    }
    if (slot) {
        memset(slot, 0, sizeof(Task));
        slot->used = 1;
        snprintf(slot->id, sizeof(slot->id), "%s", id);
        snprintf(slot->command, sizeof(slot->command), "%s", cmd);
        slot->pid = pid;
        slot->master_fd = master_fd;
        slot->state = TASK_RUNNING;
        slot->exit_code = -1;
        slot->start_ms = now_ms();
        slot->last_output_ms = slot->start_ms;
        slot->timeout_sec = timeoutSec;
        slot->notified = 0;
    } else {
        close(master_fd);
        kill(-pid, SIGKILL);
    }
    pthread_mutex_unlock(&g_lock);

    // Wait up to waitMs (e.g. 5000ms) for task to finish or wait for input
    long long deadline = now_ms() + waitMs;
    while (now_ms() < deadline) {
        usleep(50000);
        pthread_mutex_lock(&g_lock);
        Task *t = find_task(id);
        int done = (!t || t->state == TASK_ENDED || t->state == TASK_TIMED_OUT);
        pthread_mutex_unlock(&g_lock);
        if (done) break;
    }

    char *json_buf = (char *)malloc(OUT_BUF_SIZE * 2 + 512);
    pthread_mutex_lock(&g_lock);
    Task *t = find_task(id);
    if (t) {
        if (t->state == TASK_ENDED || t->state == TASK_TIMED_OUT) {
            t->notified = 1; // returned directly
        }
        format_task_json(t, json_buf, OUT_BUF_SIZE * 2 + 512);
    } else {
        snprintf(json_buf, 256, "{\"error\":\"Task slot unavailable\"}");
    }
    pthread_mutex_unlock(&g_lock);

    jstring res = (*env)->NewStringUTF(env, json_buf);
    free(json_buf);
    if (id) (*env)->ReleaseStringUTFChars(env, jId, id);
    if (cmd) (*env)->ReleaseStringUTFChars(env, jCmd, cmd);
    if (path) (*env)->ReleaseStringUTFChars(env, jPath, path);
    return res;
}

JNIEXPORT jstring JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativeSendInput(JNIEnv *env, jobject thiz, jstring jId, jstring jInput) {
    (void)thiz;
    const char *id = (*env)->GetStringUTFChars(env, jId, NULL);
    const char *input = (*env)->GetStringUTFChars(env, jInput, NULL);

    pthread_mutex_lock(&g_lock);
    Task *t = find_task(id);
    int ok = 0;
    if (t && t->master_fd >= 0 && (t->state == TASK_RUNNING || t->state == TASK_WAITING_INPUT)) {
        ssize_t w = write(t->master_fd, input, strlen(input));
        if (w >= 0) {
            ok = 1;
            t->state = TASK_RUNNING;
            t->last_output_ms = now_ms();
        }
    }
    pthread_mutex_unlock(&g_lock);

    if (ok) usleep(250000);

    char *json_buf = (char *)malloc(OUT_BUF_SIZE * 2 + 512);
    pthread_mutex_lock(&g_lock);
    t = find_task(id);
    if (!t) {
        snprintf(json_buf, 256, "{\"error\":\"Task not found\"}");
    } else if (!ok) {
        snprintf(json_buf, 256, "{\"error\":\"Task is not accepting input\",\"status\":\"%s\"}", state_str(t->state));
    } else {
        format_task_json(t, json_buf, OUT_BUF_SIZE * 2 + 512);
    }
    pthread_mutex_unlock(&g_lock);

    jstring res = (*env)->NewStringUTF(env, json_buf);
    free(json_buf);
    if (id) (*env)->ReleaseStringUTFChars(env, jId, id);
    if (input) (*env)->ReleaseStringUTFChars(env, jInput, input);
    return res;
}

JNIEXPORT jstring JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativeKill(JNIEnv *env, jobject thiz, jstring jId) {
    (void)thiz;
    const char *id = (*env)->GetStringUTFChars(env, jId, NULL);
    pthread_mutex_lock(&g_lock);
    Task *t = find_task(id);
    if (t && (t->state == TASK_RUNNING || t->state == TASK_WAITING_INPUT)) {
        if (t->pid > 0) kill(-t->pid, SIGKILL);
        if (t->master_fd > 2) {
            close(t->master_fd);
            t->master_fd = -1;
        }
        t->state = TASK_ENDED;
        t->exit_code = -9;
        t->notified = 1;
    }
    char out[256];
    if (t) {
        snprintf(out, sizeof(out), "{\"id\":\"%s\",\"status\":\"ended\",\"killed\":true}", t->id);
    } else {
        snprintf(out, sizeof(out), "{\"error\":\"Task not found\"}");
    }
    pthread_mutex_unlock(&g_lock);
    if (id) (*env)->ReleaseStringUTFChars(env, jId, id);
    return (*env)->NewStringUTF(env, out);
}

JNIEXPORT jstring JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativeInspect(JNIEnv *env, jobject thiz, jstring jId) {
    (void)thiz;
    const char *id = (*env)->GetStringUTFChars(env, jId, NULL);
    char *json_buf = (char *)malloc(OUT_BUF_SIZE * 2 + 512);
    pthread_mutex_lock(&g_lock);
    Task *t = find_task(id);
    if (t) {
        if (t->state == TASK_ENDED || t->state == TASK_TIMED_OUT) {
            t->notified = 1;
        }
        format_task_json(t, json_buf, OUT_BUF_SIZE * 2 + 512);
    } else {
        snprintf(json_buf, 256, "{\"error\":\"Task not found\"}");
    }
    pthread_mutex_unlock(&g_lock);
    jstring res = (*env)->NewStringUTF(env, json_buf);
    free(json_buf);
    if (id) (*env)->ReleaseStringUTFChars(env, jId, id);
    return res;
}

JNIEXPORT jstring JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativePollNotifications(JNIEnv *env, jobject thiz) {
    (void)thiz;
    char *buf = (char *)malloc(OUT_BUF_SIZE * 2 + 1024);
    int pos = 0;
    pos += snprintf(buf + pos, 16, "[");
    int first = 1;
    pthread_mutex_lock(&g_lock);
    for (int i = 0; i < MAX_TASKS; i++) {
        Task *t = &g_tasks[i];
        if (t->used && !t->notified && (t->state == TASK_ENDED || t->state == TASK_TIMED_OUT)) {
            t->notified = 1;
            if (!first) pos += snprintf(buf + pos, 4, ",");
            first = 0;
            char item[OUT_BUF_SIZE + 512];
            format_task_json(t, item, sizeof(item));
            int len = (int)strlen(item);
            if (pos + len < OUT_BUF_SIZE * 2 + 900) {
                memcpy(buf + pos, item, len);
                pos += len;
            }
        }
    }
    pthread_mutex_unlock(&g_lock);
    snprintf(buf + pos, 4, "]");
    jstring res = (*env)->NewStringUTF(env, buf);
    free(buf);
    return res;
}


JNIEXPORT jstring JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativePeekTask(JNIEnv *env, jobject thiz, jstring jId) {
    (void)thiz;
    // Like inspect, but does NOT mark the task notified. Used by the UI
    // watcher so completions stay in the notification queue for the model.
    const char *id = (*env)->GetStringUTFChars(env, jId, NULL);
    char *json_buf = (char *)malloc(OUT_BUF_SIZE * 2 + 512);
    pthread_mutex_lock(&g_lock);
    Task *t = find_task(id);
    if (t) {
        format_task_json(t, json_buf, OUT_BUF_SIZE * 2 + 512);
    } else {
        snprintf(json_buf, 256, "{\"error\":\"Task not found\"}");
    }
    pthread_mutex_unlock(&g_lock);
    jstring res = (*env)->NewStringUTF(env, json_buf);
    free(json_buf);
    if (id) (*env)->ReleaseStringUTFChars(env, jId, id);
    return res;
}

JNIEXPORT jstring JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativeListTasks(JNIEnv *env, jobject thiz) {
    (void)thiz;
    // List every spawned task (id/status/pid/command/
    // elapsed/output size) for `manage list`. Use inspect for output.
    int cap = 32768;
    char *buf = (char *)malloc(cap);
    int pos = 0;
    pos += snprintf(buf + pos, 4, "[");
    int first = 1;
    pthread_mutex_lock(&g_lock);
    long long now = now_ms();
    for (int i = 0; i < MAX_TASKS; i++) {
        Task *t = &g_tasks[i];
        if (!t->used) continue;
        char esc_id[192], esc_cmd[1024];
        json_escape(t->id, esc_id, sizeof(esc_id));
        json_escape(t->command, esc_cmd, sizeof(esc_cmd));
        long long elapsed = (now - t->start_ms) / 1000;
        if (elapsed < 0) elapsed = 0;
        char item[2048];
        int len = snprintf(item, sizeof(item),
            "%s{\"id\":\"%s\",\"status\":\"%s\",\"pid\":%d,\"command\":\"%s\",\"exit_code\":%d,\"running_sec\":%lld,\"output_len\":%d}",
            first ? "" : ",", esc_id, state_str(t->state), (int)t->pid,
            esc_cmd, t->exit_code, elapsed, t->out_len);
        if (len < 0 || len >= (int)sizeof(item)) continue;
        if (pos + len + 2 >= cap) break;
        memcpy(buf + pos, item, len);
        pos += len;
        first = 0;
    }
    pthread_mutex_unlock(&g_lock);
    snprintf(buf + pos, 4, "]");
    jstring res = (*env)->NewStringUTF(env, buf);
    free(buf);
    return res;
}

typedef struct {
    int slot;
    int tee_fd;
} TeeBridgeArg;

static void *tee_input_thread(void *arg) {
    TeeBridgeArg *a = (TeeBridgeArg *)arg;
    int slot = a->slot;
    int fd = a->tee_fd;
    free(a);
    char buf[512];
    while (1) {
        ssize_t r = read(fd, buf, sizeof(buf));
        if (r <= 0) break;
        pthread_mutex_lock(&g_lock);
        Task *t = &g_tasks[slot];
        int mfd = (t->used && t->tee_fd == fd && t->master_fd >= 0) ? t->master_fd : -1;
        pthread_mutex_unlock(&g_lock);
        if (mfd < 0) break;
        write(mfd, buf, (size_t)r);
    }
    pthread_mutex_lock(&g_lock);
    if (g_tasks[slot].tee_fd == fd) {
        close(fd);
        g_tasks[slot].tee_fd = -1;
    }
    pthread_mutex_unlock(&g_lock);
    return NULL;
}

JNIEXPORT jint JNICALL
Java_com_shado_localai_tools_ToolDaemon_nativeAttachTaskPty(
    JNIEnv *env, jobject thiz, jstring jid
) {
    (void)thiz;
    const char *id = (*env)->GetStringUTFChars(env, jid, NULL);
    int client_fd = -1;
    pthread_mutex_lock(&g_lock);
    for (int i = 0; i < MAX_TASKS; i++) {
        Task *t = &g_tasks[i];
        if (t->used && strcmp(t->id, id) == 0 &&
            (t->state == TASK_RUNNING || t->state == TASK_WAITING_INPUT) &&
            t->master_fd >= 0) {
            int sv[2];
            if (socketpair(AF_UNIX, SOCK_STREAM, 0, sv) == 0) {
                if (t->tee_fd > 2) {
                    close(t->tee_fd);
                }
                t->tee_fd = sv[0];
                if (t->out_len > 0) {
                    send(sv[0], t->output, (size_t)t->out_len, MSG_NOSIGNAL);
                }
                TeeBridgeArg *arg = (TeeBridgeArg *)malloc(sizeof(TeeBridgeArg));
                arg->slot = i;
                arg->tee_fd = sv[0];
                pthread_t th;
                pthread_attr_t attr;
                pthread_attr_init(&attr);
                pthread_attr_setdetachstate(&attr, PTHREAD_CREATE_DETACHED);
                pthread_create(&th, &attr, tee_input_thread, arg);
                pthread_attr_destroy(&attr);
                client_fd = sv[1];
            }
            break;
        }
    }
    pthread_mutex_unlock(&g_lock);
    (*env)->ReleaseStringUTFChars(env, jid, id);
    return client_fd;
}

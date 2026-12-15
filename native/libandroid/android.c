// libandroid for the apk2web emulator: the NDK's native activity, looper, input queue, configuration, asset, native
// window, sensor, choreographer and trace functions, and OpenSL ES and AAudio (audio.c, included at the end), as ARM
// code (built by build.sh). The page loads it as libandroid.so before the app's libraries, which link against it (and
// resolve libOpenSLES.so's and libaaudio.so's functions to it); the host's libc is below it.
//
// It reaches the Java side through JNI (static methods of a2w.NativeBridge, which the linker puts in the app's JNI
// table because this library names them), and Java reaches it through its exported a2w_* functions, called like
// native methods: (JNIEnv*, jobject or jclass, arguments...).
//
// Threads: the emulator's threads are cooperative (a blocking call lets the others run), and every waiting call here
// waits on one condition variable that every change signals. A NativeActivity library's glue talks to its thread
// through pipe(): the host has no pipes, so the activity's library gets this library's pipe, read, write, close, poll
// and fcntl (its imports are rebound when it is loaded), which keep in-memory pipes the looper can watch. Its
// eglSwapBuffers is rebound too: a rendering thread waits for the next frame after each swap, as a device's does.
#include <android/ndk.h>

#define EXPORT __attribute__((visibility("default")))
/* pointers handed to Java as jint handles (the emulator's addresses are below 2 GB, also for AArch64 code) */
#define P2J(p) ((jint)(intptr_t)(p))
#define J2P(T, j) ((T)(intptr_t)(j))
#define P_NS 16666667LL   /* the display's frame period */

static JavaVM *vm;
static JNIEnv *jenv;          /* the emulator has one JNIEnv for every thread */
static pthread_t main_thread;
static jclass bridge;         /* a2w.NativeBridge */
static jmethodID m_surfaceInfo, m_post, m_geometry, m_activity, m_inputFinished, m_asset, m_assetInfo, m_assetDir,
    m_apkPath, m_config, m_sensors, m_sensorNames, m_sensorFloats, m_sensorEnable, m_mainLooper, m_eventData,
    m_eventToJava, m_queuePtr;

static void audio_init(JNIEnv *e);   /* audio.c */
static void camera_init(JNIEnv *e);   /* camera.c */
static void media_init(JNIEnv *e);   /* media.c */
static int jcheck(JNIEnv *e) {   /* a pending exception from a Java call: logged and cleared; 1 if there was one */
  if (!(*e)->ExceptionCheck(e)) return 0;
  (*e)->ExceptionDescribe(e);
  (*e)->ExceptionClear(e);
  return 1;
}

EXPORT jint JNI_OnLoad(JavaVM *v, void *reserved) {
  (void)reserved;
  vm = v;
  (*vm)->GetEnv(vm, (void **)&jenv, JNI_VERSION_1_6);
  main_thread = pthread_self();
  JNIEnv *e = jenv;
  jclass c = (*e)->FindClass(e, "a2w/NativeBridge");
  if (jcheck(e) || !c) { __android_log_print(ANDROID_LOG_WARN, "a2w", "libandroid: a2w.NativeBridge is not in the JNI table"); return JNI_VERSION_1_6; }
  bridge = (jclass)(*e)->NewGlobalRef(e, c);
#define M(v, n, s) v = (*e)->GetStaticMethodID(e, bridge, n, s); jcheck(e)
  M(m_surfaceInfo, "naSurfaceInfo", "(Ljava/lang/Object;II)I");
  M(m_post, "naPost", "(Ljava/lang/Object;[BIIII)V");
  M(m_geometry, "naGeometry", "(Ljava/lang/Object;III)V");
  M(m_activity, "naActivity", "(Ljava/lang/Object;III)V");
  M(m_inputFinished, "naInputFinished", "(IIZ)V");
  M(m_asset, "naAsset", "(Ljava/lang/Object;Ljava/lang/String;I)[B");
  M(m_assetInfo, "naAssetInfo", "(Ljava/lang/Object;Ljava/lang/String;I)[I");
  M(m_assetDir, "naAssetDir", "(Ljava/lang/Object;Ljava/lang/String;I)[Ljava/lang/String;");
  M(m_apkPath, "naApkPath", "(III)Ljava/lang/String;");
  M(m_config, "naConfig", "(Ljava/lang/Object;II)[I");
  M(m_sensors, "naSensors", "(III)[I");
  M(m_sensorNames, "naSensorNames", "(III)[Ljava/lang/String;");
  M(m_sensorFloats, "naSensorFloats", "(III)[F");
  M(m_sensorEnable, "naSensorEnable", "(IIIZ)Z");
  M(m_mainLooper, "naMainLooper", "(III)V");
  M(m_eventData, "naEventData", "(Ljava/lang/Object;II)[I");
  M(m_eventToJava, "naEventToJava", "([III)Ljava/lang/Object;");
  M(m_queuePtr, "naQueuePtr", "(Ljava/lang/Object;II)I");
#undef M
  audio_init(e);
  camera_init(e);
  media_init(e);
  return JNI_VERSION_1_6;
}

// ---------------------------------------------------------------------------------------------------- time, waiting
static int64_t now_ns(void) {
  struct timespec t;
  clock_gettime(CLOCK_MONOTONIC, &t);
  return (int64_t)t.tv_sec * 1000000000LL + t.tv_nsec;
}
static void sleep_ns(int64_t ns) {
  if (ns <= 0) return;
  struct timespec t = { (time_t)(ns / 1000000000LL), (long)(ns % 1000000000LL) };
  nanosleep(&t, 0);
}
/** a thread other than the main one that produced a frame waits for the next one (as a device's buffer queue does) */
static void pace(int64_t *last) {
  if (pthread_self() == main_thread) return;
  int64_t now = now_ns(), next = *last + P_NS;
  if (next > now && next - now <= P_NS) { sleep_ns(next - now); *last = next; }
  else *last = now;
}

static pthread_mutex_t G = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t C = PTHREAD_COND_INITIALIZER;
static void lock(void) { pthread_mutex_lock(&G); }
static void unlock(void) { pthread_mutex_unlock(&G); }
static void changed(void) { pthread_cond_broadcast(&C); }
/** with G held: wait for a change, or until the deadline (CLOCK_MONOTONIC ns; < 0: none) */
static void wait_change(int64_t deadline) {
  if (deadline < 0) { pthread_cond_wait(&C, &G); return; }
  struct timespec rt;
  clock_gettime(CLOCK_REALTIME, &rt);
  int64_t rel = deadline - now_ns();
  if (rel < 0) rel = 0;
  int64_t abs = (int64_t)rt.tv_sec * 1000000000LL + rt.tv_nsec + rel;
  struct timespec ts = { (time_t)(abs / 1000000000LL), (long)(abs % 1000000000LL) };
  pthread_cond_timedwait(&C, &G, &ts);
}

// ---------------------------------------------------------------------------------------------------- virtual fds
#define VFD_BASE 0x40000
#define VFD_MAX 512
enum { VK_FREE, VK_PIPE_R, VK_PIPE_W, VK_QUEUE, VK_SENSORS };
typedef struct Pipe { uint8_t *buf; int len, cap, readers, writers; } Pipe;
typedef struct { int kind, flags; void *obj; } VFd;
static VFd vfds[VFD_MAX];
static int vfd_new(int kind, void *obj, int flags) {   /* G held */
  for (int i = 0; i < VFD_MAX; i++)
    if (!vfds[i].kind) { vfds[i].kind = kind; vfds[i].obj = obj; vfds[i].flags = flags; return VFD_BASE + i; }
  return -1;
}
static VFd *vfd(int fd) {
  unsigned i = (unsigned)(fd - VFD_BASE);
  return i < VFD_MAX && vfds[i].kind ? &vfds[i] : 0;
}
static int is_vfd_range(int fd) { return (unsigned)(fd - VFD_BASE) < VFD_MAX; }

typedef struct ASensorEventQueue SQ;
struct AInputQueue;
static int queue_pending(struct AInputQueue *q);
static int sensors_pending(SQ *q);
/** G held: the looper events an fd has (0 for the host's own fds, which the looper cannot watch) */
static int ready_locked(int fd) {
  VFd *v = vfd(fd);
  if (!v) return is_vfd_range(fd) ? ALOOPER_EVENT_INVALID : 0;
  switch (v->kind) {
    case VK_PIPE_R: { Pipe *p = v->obj; return (p->len ? ALOOPER_EVENT_INPUT : 0) | (p->writers ? 0 : ALOOPER_EVENT_HANGUP); }
    case VK_PIPE_W: { Pipe *p = v->obj; return p->readers ? ALOOPER_EVENT_OUTPUT : ALOOPER_EVENT_ERROR; }
    case VK_QUEUE: return queue_pending(v->obj) ? ALOOPER_EVENT_INPUT : 0;
    case VK_SENSORS: return sensors_pending(v->obj) ? ALOOPER_EVENT_INPUT : 0;
  }
  return 0;
}
static void loopers_forget_fd(int fd);

static int a2w_pipe2(int fds[2], int flags) {
  lock();
  Pipe *p = calloc(1, sizeof *p);
  int r = p ? vfd_new(VK_PIPE_R, p, flags) : -1, w = r >= 0 ? vfd_new(VK_PIPE_W, p, flags) : -1;
  if (w < 0) {
    if (r >= 0) vfds[r - VFD_BASE].kind = VK_FREE;
    free(p);
    unlock();
    errno = EMFILE;
    return -1;
  }
  p->readers = p->writers = 1;
  fds[0] = r;
  fds[1] = w;
  unlock();
  return 0;
}
static int a2w_pipe(int fds[2]) { return a2w_pipe2(fds, 0); }
static ssize_t a2w_read(int fd, void *buf, size_t n) {
  if (!vfd(fd)) return read(fd, buf, n);
  lock();
  VFd *v = vfd(fd);
  if (!v || v->kind != VK_PIPE_R) { unlock(); errno = EBADF; return -1; }
  Pipe *p = v->obj;
  while (p->len == 0) {
    if (p->writers == 0 || n == 0) { unlock(); return 0; }
    if (v->flags & O_NONBLOCK) { unlock(); errno = EAGAIN; return -1; }
    wait_change(-1);
    v = vfd(fd);
    if (!v || v->obj != p) { unlock(); errno = EBADF; return -1; }
  }
  size_t k = n < (size_t)p->len ? n : (size_t)p->len;
  memcpy(buf, p->buf, k);
  memmove(p->buf, p->buf + k, p->len - k);
  p->len -= (int)k;
  changed();
  unlock();
  return (ssize_t)k;
}
static ssize_t a2w_read_chk(int fd, void *buf, size_t n, size_t size) { (void)size; return a2w_read(fd, buf, n); }
static ssize_t a2w_write(int fd, const void *buf, size_t n) {
  if (!vfd(fd)) return write(fd, buf, n);
  lock();
  VFd *v = vfd(fd);
  if (!v || v->kind != VK_PIPE_W) { unlock(); errno = EBADF; return -1; }
  Pipe *p = v->obj;
  if (!p->readers) { unlock(); errno = EPIPE; return -1; }
  if (p->len + (int)n > p->cap) {
    int cap = p->cap ? p->cap : 256;
    while (cap < p->len + (int)n) cap *= 2;
    uint8_t *b = realloc(p->buf, cap);
    if (!b) { unlock(); errno = ENOMEM; return -1; }
    p->buf = b;
    p->cap = cap;
  }
  memcpy(p->buf + p->len, buf, n);
  p->len += (int)n;
  changed();
  unlock();
  return (ssize_t)n;
}
static ssize_t a2w_write_chk(int fd, const void *buf, size_t n, size_t size) { (void)size; return a2w_write(fd, buf, n); }
static int a2w_close(int fd) {
  if (!vfd(fd)) return close(fd);
  lock();
  VFd *v = vfd(fd);
  if (!v) { unlock(); errno = EBADF; return -1; }
  if (v->kind == VK_PIPE_R || v->kind == VK_PIPE_W) {
    Pipe *p = v->obj;
    if (v->kind == VK_PIPE_R) p->readers--; else p->writers--;
    if (!p->readers && !p->writers) { free(p->buf); free(p); }
  } else { unlock(); errno = EBADF; return -1; }   /* queues' fds belong to their queues */
  v->kind = VK_FREE;
  v->obj = 0;
  loopers_forget_fd(fd);
  changed();
  unlock();
  return 0;
}
static int a2w_poll(struct pollfd *fds, nfds_t n, int timeout) {
  int any = 0;
  for (nfds_t i = 0; i < n; i++) if (is_vfd_range(fds[i].fd)) any = 1;
  if (!any) return poll(fds, n, timeout);
  int64_t deadline = timeout < 0 ? -1 : now_ns() + (int64_t)timeout * 1000000LL;
  lock();
  for (;;) {
    int count = 0;
    for (nfds_t i = 0; i < n; i++) {
      fds[i].revents = 0;
      if (fds[i].fd < 0) continue;
      int ev = ready_locked(fds[i].fd);
      short r = 0;
      if ((ev & ALOOPER_EVENT_INPUT) && (fds[i].events & POLLIN)) r |= POLLIN;
      if ((ev & ALOOPER_EVENT_OUTPUT) && (fds[i].events & POLLOUT)) r |= POLLOUT;
      if (ev & ALOOPER_EVENT_HANGUP) r |= POLLHUP;
      if (ev & ALOOPER_EVENT_ERROR) r |= POLLERR;
      if (ev & ALOOPER_EVENT_INVALID) r |= POLLNVAL;
      fds[i].revents = r;
      if (r) count++;
    }
    if (count || timeout == 0 || (deadline >= 0 && now_ns() >= deadline)) { unlock(); return count; }
    wait_change(deadline);
  }
}
static int a2w_fcntl(int fd, int cmd, long arg) {
  VFd *v = vfd(fd);
  if (!v) return fcntl(fd, cmd, arg);
  if (cmd == F_GETFL) return (v->flags & O_NONBLOCK) | (v->kind == VK_PIPE_W ? O_WRONLY : O_RDONLY);
  if (cmd == F_SETFL) { v->flags = (v->flags & ~O_NONBLOCK) | ((int)arg & O_NONBLOCK); return 0; }
  return 0;
}
extern unsigned eglSwapBuffers(void *dpy, void *surface);
static int64_t last_swap;
static unsigned a2w_eglSwapBuffers(void *dpy, void *surface) {
  unsigned r = eglSwapBuffers(dpy, surface);
  pace(&last_swap);
  return r;
}

// the activity library's imports this library takes over
static const struct { const char *name; void *fn; } INTERPOSE[] = {
  {"pipe", (void *)a2w_pipe}, {"pipe2", (void *)a2w_pipe2}, {"read", (void *)a2w_read}, {"__read_chk", (void *)a2w_read_chk},
  {"write", (void *)a2w_write}, {"__write_chk", (void *)a2w_write_chk}, {"close", (void *)a2w_close},
  {"poll", (void *)a2w_poll}, {"fcntl", (void *)a2w_fcntl}, {"eglSwapBuffers", (void *)a2w_eglSwapBuffers},
};
#ifdef __LP64__   /* ELF64 (AArch64): RELA relocations, R_AARCH64_GLOB_DAT and JUMP_SLOT */
typedef struct { uint8_t ident[16]; uint16_t type, machine; uint32_t version; uint64_t entry, phoff, shoff; uint32_t flags;
  uint16_t ehsize, phentsize, phnum, shentsize, shnum, shstrndx; } Ehdr;
typedef struct { uint32_t type, flags; uint64_t offset, vaddr, paddr, filesz, memsz, align; } Phdr;
typedef struct { int64_t tag; uint64_t val; } Dyn;
typedef struct { uint32_t name; uint8_t info, other; uint16_t shndx; uint64_t value, size; } Sym;
typedef struct { uint64_t offset, info; int64_t addend; } Rel;
#define REL_TYPE(i) ((uint32_t)(i))
#define REL_SYM(i) ((uint32_t)((i) >> 32))
enum { R_GLOB_DAT = 1025, R_JUMP_SLOT = 1026, DT_RELS = 7, DT_RELS_SZ = 8 };
#else   /* ELF32 (ARM): REL relocations, R_ARM_GLOB_DAT and JUMP_SLOT */
typedef struct { uint8_t ident[16]; uint16_t type, machine; uint32_t version, entry, phoff, shoff, flags;
  uint16_t ehsize, phentsize, phnum, shentsize, shnum, shstrndx; } Ehdr;
typedef struct { uint32_t type, offset, vaddr, paddr, filesz, memsz, flags, align; } Phdr;
typedef struct { int32_t tag; uint32_t val; } Dyn;
typedef struct { uint32_t name, value, size; uint8_t info, other; uint16_t shndx; } Sym;
typedef struct { uint32_t offset, info; } Rel;
#define REL_TYPE(i) ((i) & 0xff)
#define REL_SYM(i) ((i) >> 8)
enum { R_GLOB_DAT = 21, R_JUMP_SLOT = 22, DT_RELS = 17, DT_RELS_SZ = 18 };
#endif
static int rebind_rels(uint8_t *base, const Rel *r, uintptr_t size, const Sym *syms, const char *strs) {
  int n = 0;
  for (uintptr_t i = 0; i < size / sizeof(Rel); i++) {
    uint32_t type = REL_TYPE(r[i].info), si = REL_SYM(r[i].info);
    if (!si || (type != R_GLOB_DAT && type != R_JUMP_SLOT)) continue;
    if (syms[si].shndx) continue;                       /* the library's own definition */
    const char *name = strs + syms[si].name;
    for (unsigned k = 0; k < sizeof INTERPOSE / sizeof INTERPOSE[0]; k++)
      if (!strcmp(name, INTERPOSE[k].name)) { *(uintptr_t *)(base + r[i].offset) = (uintptr_t)INTERPOSE[k].fn; n++; }
  }
  return n;
}
/** the loaded library at base (its ELF header is mapped there) calls this library's pipe, read, write... */
static void rebind(uint8_t *base) {
  const Ehdr *eh = (const Ehdr *)base;
  if (!base || memcmp(eh->ident, "\177ELF", 4)) return;
  const Phdr *ph = (const Phdr *)(base + eh->phoff);
  const Dyn *dyn = 0;
  for (int i = 0; i < eh->phnum; i++) if (ph[i].type == 2) dyn = (const Dyn *)(base + ph[i].vaddr);
  if (!dyn) return;
  uintptr_t symtab = 0, strtab = 0, rel = 0, relsz = 0, jmprel = 0, pltrelsz = 0;
  for (const Dyn *d = dyn; d->tag; d++)
    switch (d->tag) {
      case 6: symtab = d->val; break;
      case 5: strtab = d->val; break;
      case DT_RELS: rel = d->val; break;
      case DT_RELS_SZ: relsz = d->val; break;
      case 23: jmprel = d->val; break;
      case 2: pltrelsz = d->val; break;
    }
  if (!symtab || !strtab) return;
  const Sym *syms = (const Sym *)(base + symtab);
  const char *strs = (const char *)(base + strtab);
  int n = 0;
  if (rel) n += rebind_rels(base, (const Rel *)(base + rel), relsz, syms, strs);
  if (jmprel) n += rebind_rels(base, (const Rel *)(base + jmprel), pltrelsz, syms, strs);
  __android_log_print(ANDROID_LOG_DEBUG, "a2w", "libandroid: %d imports of the activity's library rebound", n);
}

// ---------------------------------------------------------------------------------------------------- looper
typedef struct Req { int fd, ident, events, seq; ALooper_callbackFunc cb; void *data; struct Req *next; } Req;
enum { F_LONG, F_64, F_VSYNC, F_RATE };
typedef struct Frame { int kind; void *cb; void *data; int64_t due; struct Frame *next; } Frame;
typedef struct Rate { AChoreographer_refreshRateCallback cb; void *data; struct Rate *next; } Rate;
struct AChoreographer { ALooper *looper; };
struct AChoreographerFrameCallbackData { int64_t frameTime; AVsyncId vsync; };
struct ALooper {
  int refs, opts, wake, seq;
  pthread_t thread;
  Req *reqs;
  Frame *frames;
  Rate *rates;
  struct AChoreographer ch;
  struct ALooper *next;
};
static ALooper *loopers, *main_looper;
static pthread_key_t looper_key;
static int looper_key_made;
static AVsyncId vsync_ids;

static ALooper *new_looper(int opts) {   /* G held */
  ALooper *l = calloc(1, sizeof *l);
  l->refs = 1;
  l->opts = opts;
  l->thread = pthread_self();
  l->ch.looper = l;
  l->next = loopers;
  loopers = l;
  return l;
}
static void loopers_forget_fd(int fd) {   /* G held */
  for (ALooper *l = loopers; l; l = l->next)
    for (Req **p = &l->reqs; *p;) {
      if ((*p)->fd == fd) { Req *r = *p; *p = r->next; free(r); } else p = &(*p)->next;
    }
}
static void notify_main(void) {   /* the main thread's looper has work: the Java side polls it */
  if (bridge && m_mainLooper) { (*jenv)->CallStaticVoidMethod(jenv, bridge, m_mainLooper, 0, 0, 0); jcheck(jenv); }
}
EXPORT ALooper *ALooper_forThread(void) {
  if (!looper_key_made) return 0;
  ALooper *l = pthread_getspecific(looper_key);
  if (!l && pthread_self() == main_thread) {   /* the main thread always has its looper */
    lock();
    if (!main_looper) main_looper = new_looper(0);
    l = main_looper;
    unlock();
  }
  return l;
}
EXPORT ALooper *ALooper_prepare(int opts) {
  ALooper *l = ALooper_forThread();
  if (l) return l;
  lock();
  l = new_looper(opts);
  unlock();
  pthread_setspecific(looper_key, l);
  return l;
}
EXPORT void ALooper_acquire(ALooper *l) { if (l) { lock(); l->refs++; unlock(); } }
EXPORT void ALooper_release(ALooper *l) { if (l) { lock(); if (l->refs > 0) l->refs--; unlock(); } }   /* kept: a thread's looper lives with it */
EXPORT void ALooper_wake(ALooper *l) { if (!l) return; lock(); l->wake = 1; changed(); unlock(); }
EXPORT int ALooper_addFd(ALooper *l, int fd, int ident, int events, ALooper_callbackFunc cb, void *data) {
  if (!l) return -1;
  if (!cb) {
    if (!(l->opts & ALOOPER_PREPARE_ALLOW_NON_CALLBACKS)) {
      __android_log_print(ANDROID_LOG_ERROR, "Looper", "Invalid attempt to set NULL callback but not allowed for this looper.");
      return -1;
    }
    if (ident < 0) { __android_log_print(ANDROID_LOG_ERROR, "Looper", "Invalid attempt to set NULL callback with ident < 0."); return -1; }
  } else ident = ALOOPER_POLL_CALLBACK;
  lock();
  Req *r = 0;
  for (Req *q = l->reqs; q; q = q->next) if (q->fd == fd) r = q;
  if (!r) {
    r = calloc(1, sizeof *r);
    Req **end = &l->reqs;
    while (*end) end = &(*end)->next;
    *end = r;
  }
  r->fd = fd; r->ident = ident; r->events = events; r->cb = cb; r->data = data; r->seq = ++l->seq;
  changed();
  int main = l == main_looper;
  unlock();
  if (main && cb) notify_main();
  return 1;
}
EXPORT int ALooper_removeFd(ALooper *l, int fd) {
  if (!l) return -1;
  lock();
  int n = 0;
  for (Req **p = &l->reqs; *p;) {
    if ((*p)->fd == fd) { Req *r = *p; *p = r->next; free(r); n = 1; } else p = &(*p)->next;
  }
  changed();
  unlock();
  return n;
}
static int64_t vsync_at_or_after(int64_t t) { return (t + P_NS - 1) / P_NS * P_NS; }
static void post_frame(AChoreographer *ch, int kind, void *cb, void *data, int64_t delay_ns) {
  if (!ch || !cb) return;
  ALooper *l = ch->looper;
  Frame *f = calloc(1, sizeof *f);
  f->kind = kind; f->cb = cb; f->data = data;
  f->due = kind == F_RATE ? now_ns() : vsync_at_or_after(now_ns() + (delay_ns > 0 ? delay_ns : 1));
  lock();
  Frame **end = &l->frames;
  while (*end) end = &(*end)->next;
  *end = f;
  changed();
  int main = l == main_looper;
  unlock();
  if (main) notify_main();
}
static void run_frame(Frame *f) {
  switch (f->kind) {
    case F_LONG: ((AChoreographer_frameCallback)f->cb)((long)f->due, f->data); break;
    case F_64: ((AChoreographer_frameCallback64)f->cb)(f->due, f->data); break;
    case F_VSYNC: {
      struct AChoreographerFrameCallbackData d;
      d.frameTime = f->due;
      lock();
      d.vsync = ++vsync_ids;
      unlock();
      ((AChoreographer_vsyncCallback)f->cb)(&d, f->data);
      break;
    }
    case F_RATE: ((AChoreographer_refreshRateCallback)f->cb)(P_NS, f->data); break;
  }
}
EXPORT int ALooper_pollOnce(int timeoutMillis, int *outFd, int *outEvents, void **outData) {
  ALooper *l = ALooper_forThread();
  if (!l) return ALOOPER_POLL_ERROR;
  int64_t deadline = timeoutMillis < 0 ? -1 : now_ns() + (int64_t)timeoutMillis * 1000000LL;
  lock();
  for (;;) {
    int64_t now = now_ns();
    // frame callbacks that are due
    Frame *due = 0, **dt = &due, *next_frame = 0;
    for (Frame **p = &l->frames; *p;) {
      Frame *f = *p;
      if (f->due <= now) { *p = f->next; f->next = 0; *dt = f; dt = &f->next; }
      else { if (!next_frame || f->due < next_frame->due) next_frame = f; p = &f->next; }
    }
    if (due) {
      unlock();
      while (due) { Frame *f = due; due = f->next; run_frame(f); free(f); }
      return ALOOPER_POLL_CALLBACK;
    }
    // fds: one without a callback is the answer; those with callbacks are called
    struct { int fd, events, seq; ALooper_callbackFunc cb; void *data; } calls[32];
    int ncalls = 0;
    for (Req *r = l->reqs; r; r = r->next) {
      int ev = ready_locked(r->fd) & (r->events | ALOOPER_EVENT_ERROR | ALOOPER_EVENT_HANGUP | ALOOPER_EVENT_INVALID);
      if (!ev) continue;
      if (!r->cb) {
        if (outFd) *outFd = r->fd;
        if (outEvents) *outEvents = ev;
        if (outData) *outData = r->data;
        int ident = r->ident;
        unlock();
        return ident;
      }
      if (ncalls < 32) { calls[ncalls].fd = r->fd; calls[ncalls].events = ev; calls[ncalls].seq = r->seq; calls[ncalls].cb = r->cb; calls[ncalls].data = r->data; ncalls++; }
    }
    if (ncalls) {
      unlock();
      for (int i = 0; i < ncalls; i++) {
        int keep = calls[i].cb(calls[i].fd, calls[i].events, calls[i].data);
        if (!keep) {
          lock();
          for (Req **p = &l->reqs; *p; p = &(*p)->next)
            if ((*p)->seq == calls[i].seq) { Req *r = *p; *p = r->next; free(r); break; }
          unlock();
        }
      }
      if (outFd) *outFd = calls[ncalls - 1].fd;
      if (outEvents) *outEvents = calls[ncalls - 1].events;
      if (outData) *outData = calls[ncalls - 1].data;
      return ALOOPER_POLL_CALLBACK;
    }
    if (l->wake) { l->wake = 0; unlock(); return ALOOPER_POLL_WAKE; }
    if (timeoutMillis == 0 || (deadline >= 0 && now >= deadline)) { unlock(); return ALOOPER_POLL_TIMEOUT; }
    int64_t until = deadline;
    if (next_frame && (until < 0 || next_frame->due < until)) until = next_frame->due;
    if (pthread_self() == main_thread && until < 0) {   /* the page's thread cannot wait forever */
      unlock();
      return ALOOPER_POLL_TIMEOUT;
    }
    wait_change(until);
  }
}
EXPORT int ALooper_pollAll(int timeoutMillis, int *outFd, int *outEvents, void **outData) {
  if (timeoutMillis <= 0) {
    int r;
    do { r = ALooper_pollOnce(timeoutMillis, outFd, outEvents, outData); } while (r == ALOOPER_POLL_CALLBACK);
    return r;
  }
  int64_t end = now_ns() + (int64_t)timeoutMillis * 1000000LL;
  for (;;) {
    int r = ALooper_pollOnce(timeoutMillis, outFd, outEvents, outData);
    if (r != ALOOPER_POLL_CALLBACK) return r;
    int64_t left = end - now_ns();
    if (left <= 0) return ALOOPER_POLL_TIMEOUT;
    timeoutMillis = (int)((left + 999999) / 1000000);
  }
}
/** Java: the main thread's looper (its fd callbacks and choreographer), once a frame; non-zero while it has work */
EXPORT jint a2w_main_dispatch(JNIEnv *env, jclass cls) {
  (void)env; (void)cls;
  if (!main_looper) return 0;
  for (int i = 0; i < 16; i++) if (ALooper_pollOnce(0, 0, 0, 0) != ALOOPER_POLL_CALLBACK) break;
  lock();
  int active = main_looper->reqs || main_looper->frames;
  unlock();
  return active;
}

// ---------------------------------------------------------------------------------------------------- choreographer
EXPORT AChoreographer *AChoreographer_getInstance(void) {
  ALooper *l = ALooper_forThread();
  return l ? &l->ch : 0;
}
EXPORT void AChoreographer_postFrameCallback(AChoreographer *ch, AChoreographer_frameCallback cb, void *data) { post_frame(ch, F_LONG, (void *)cb, data, 0); }
EXPORT void AChoreographer_postFrameCallbackDelayed(AChoreographer *ch, AChoreographer_frameCallback cb, void *data, long delayMillis) {
  post_frame(ch, F_LONG, (void *)cb, data, (int64_t)delayMillis * 1000000LL);
}
EXPORT void AChoreographer_postFrameCallback64(AChoreographer *ch, AChoreographer_frameCallback64 cb, void *data) { post_frame(ch, F_64, (void *)cb, data, 0); }
EXPORT void AChoreographer_postFrameCallbackDelayed64(AChoreographer *ch, AChoreographer_frameCallback64 cb, void *data, uint32_t delayMillis) {
  post_frame(ch, F_64, (void *)cb, data, (int64_t)delayMillis * 1000000LL);
}
EXPORT void AChoreographer_postVsyncCallback(AChoreographer *ch, AChoreographer_vsyncCallback cb, void *data) { post_frame(ch, F_VSYNC, (void *)cb, data, 0); }
EXPORT void AChoreographer_registerRefreshRateCallback(AChoreographer *ch, AChoreographer_refreshRateCallback cb, void *data) {
  if (!ch || !cb) return;
  lock();
  for (Rate *r = ch->looper->rates; r; r = r->next) if (r->cb == cb && r->data == data) { unlock(); return; }
  Rate *r = calloc(1, sizeof *r);
  r->cb = cb; r->data = data; r->next = ch->looper->rates;
  ch->looper->rates = r;
  unlock();
  post_frame(ch, F_RATE, (void *)cb, data, 0);   /* called once with the display's rate */
}
EXPORT void AChoreographer_unregisterRefreshRateCallback(AChoreographer *ch, AChoreographer_refreshRateCallback cb, void *data) {
  if (!ch) return;
  lock();
  for (Rate **p = &ch->looper->rates; *p; p = &(*p)->next)
    if ((*p)->cb == cb && (*p)->data == data) { Rate *r = *p; *p = r->next; free(r); break; }
  for (Frame **p = &ch->looper->frames; *p;) {
    Frame *f = *p;
    if (f->kind == F_RATE && f->cb == (void *)cb && f->data == data) { *p = f->next; free(f); } else p = &f->next;
  }
  unlock();
}
EXPORT int64_t AChoreographerFrameCallbackData_getFrameTimeNanos(const AChoreographerFrameCallbackData *d) { return d ? d->frameTime : 0; }
EXPORT size_t AChoreographerFrameCallbackData_getFrameTimelinesLength(const AChoreographerFrameCallbackData *d) { return d ? 1 : 0; }
EXPORT size_t AChoreographerFrameCallbackData_getPreferredFrameTimelineIndex(const AChoreographerFrameCallbackData *d) { (void)d; return 0; }
EXPORT AVsyncId AChoreographerFrameCallbackData_getFrameTimelineVsyncId(const AChoreographerFrameCallbackData *d, size_t i) { return d && !i ? d->vsync : -1; }
EXPORT int64_t AChoreographerFrameCallbackData_getFrameTimelineExpectedPresentationTimeNanos(const AChoreographerFrameCallbackData *d, size_t i) {
  return d && !i ? d->frameTime + 2 * P_NS : 0;
}
EXPORT int64_t AChoreographerFrameCallbackData_getFrameTimelineDeadlineNanos(const AChoreographerFrameCallbackData *d, size_t i) {
  return d && !i ? d->frameTime + P_NS : 0;
}

// ---------------------------------------------------------------------------------------------------- input
typedef struct Ev {
  int type, device, source, action, flags, meta;
  int64_t down, time;
  int key, scan, repeat;
  int buttons, edge, actionButton, classification;
  float xprec, yprec, xoff, yoff;
  int np, nh;
  int ids[16], tools[16];
  int64_t *times;   /* nh + 1 samples, the current one last */
  float *axes;      /* (nh + 1) x np x A2W_AXES */
  int *raw, nraw;   /* as the Java side packed it (AInputEvent_toJava) */
  int seq, owned;
  struct Ev *next;
} Ev;
struct AInputQueue { int vfd; Ev *head; ALooper *looper; };
static int queue_pending(struct AInputQueue *q) { return q && q->head; }

static float fbits(int v) { union { int i; float f; } u; u.i = v; return u.f; }
static int64_t i64(const int *d) { return (int64_t)(uint32_t)d[0] | ((int64_t)d[1] << 32); }
static void free_ev(Ev *e) { if (e) { free(e->times); free(e->axes); free(e->raw); free(e); } }
/** an event as a2w.NativeBridge packs it: type, device, source, action, flags, meta, down (2), time (2), then for a
 *  key: code, scan code, repeat; for a motion: buttons, edges, action button, classification, x/y precision and
 *  offset (float bits), pointers P, history H, P x (id, tool), and H + 1 samples of time (2) and P x (n, n x (axis, value)) */
static Ev *parse_event(const int *d, int n) {
  if (n < 13) return 0;
  Ev *e = calloc(1, sizeof *e);
  if (!e) return 0;
  e->type = d[0]; e->device = d[1]; e->source = d[2]; e->action = d[3]; e->flags = d[4]; e->meta = d[5];
  e->down = i64(d + 6); e->time = i64(d + 8);
  if (e->type == AINPUT_EVENT_TYPE_KEY) { e->key = d[10]; e->scan = d[11]; e->repeat = d[12]; }
  else if (e->type == AINPUT_EVENT_TYPE_MOTION) {
    if (n < 20) goto bad;
    e->buttons = d[10]; e->edge = d[11]; e->actionButton = d[12]; e->classification = d[13];
    e->xprec = fbits(d[14]); e->yprec = fbits(d[15]); e->xoff = fbits(d[16]); e->yoff = fbits(d[17]);
    e->np = d[18]; e->nh = d[19];
    if (e->np < 0 || e->np > 16 || e->nh < 0 || e->nh > 4096) goto bad;
    int k = 20;
    if (k + 2 * e->np > n) goto bad;
    for (int p = 0; p < e->np; p++) { e->ids[p] = d[k++]; e->tools[p] = d[k++]; }
    int samples = e->nh + 1;
    e->times = calloc(samples, sizeof(int64_t));
    e->axes = calloc((size_t)samples * (e->np ? e->np : 1) * A2W_AXES, sizeof(float));
    if (!e->times || !e->axes) goto bad;
    for (int s = 0; s < samples; s++) {
      if (k + 2 > n) goto bad;
      e->times[s] = i64(d + k); k += 2;
      for (int p = 0; p < e->np; p++) {
        if (k >= n) goto bad;
        int na = d[k++];
        if (na < 0 || k + 2 * na > n) goto bad;
        for (int a = 0; a < na; a++, k += 2)
          if ((unsigned)d[k] < A2W_AXES) e->axes[((size_t)s * e->np + p) * A2W_AXES + d[k]] = fbits(d[k + 1]);
      }
    }
  } else goto bad;
  e->raw = malloc(n * sizeof(int));
  if (e->raw) { memcpy(e->raw, d, n * sizeof(int)); e->nraw = n; }
  return e;
bad:
  free_ev(e);
  return 0;
}
static Ev *event_from_java(JNIEnv *env, jobject o) {
  if (!bridge || !o) return 0;
  jintArray a = (jintArray)(*env)->CallStaticObjectMethod(env, bridge, m_eventData, o, 0, 0);
  if (jcheck(env) || !a) return 0;
  jsize n = (*env)->GetArrayLength(env, a);
  int *d = malloc((n ? n : 1) * sizeof(int));
  if (!d) return 0;
  (*env)->GetIntArrayRegion(env, a, 0, n, d);
  (*env)->DeleteLocalRef(env, a);
  Ev *e = parse_event(d, n);
  free(d);
  if (e) { e->owned = 1; e->seq = -1; }
  return e;
}

/** Java: a new input queue (android.view.InputQueue) */
EXPORT jint a2w_iq_new(JNIEnv *env, jclass cls) {
  (void)env; (void)cls;
  struct AInputQueue *q = calloc(1, sizeof *q);
  if (!q) return 0;
  lock();
  q->vfd = vfd_new(VK_QUEUE, q, 0);
  unlock();
  if (q->vfd < 0) { free(q); return 0; }
  return P2J(q);
}
/** Java: an event for the queue (seq: the Java side's, for finishEvent) */
EXPORT jint a2w_iq_send(JNIEnv *env, jclass cls, jint qp, jint seq, jintArray data) {
  (void)cls;
  struct AInputQueue *q = J2P(struct AInputQueue *, qp);
  if (!q || !data) return 0;
  jsize n = (*env)->GetArrayLength(env, data);
  int *d = malloc((n ? n : 1) * sizeof(int));
  if (!d) return 0;
  (*env)->GetIntArrayRegion(env, data, 0, n, d);
  Ev *e = parse_event(d, n);
  free(d);
  if (!e) return 0;
  e->seq = seq;
  lock();
  Ev **end = &q->head;
  while (*end) end = &(*end)->next;
  *end = e;
  changed();
  unlock();
  return 1;
}
EXPORT void a2w_iq_dispose(JNIEnv *env, jclass cls, jint qp) {
  (void)env; (void)cls;
  struct AInputQueue *q = J2P(struct AInputQueue *, qp);
  if (!q) return;
  lock();
  loopers_forget_fd(q->vfd);
  VFd *v = vfd(q->vfd);
  if (v) { v->kind = VK_FREE; v->obj = 0; }
  Ev *e = q->head;
  q->head = 0;
  changed();
  unlock();
  while (e) { Ev *n = e->next; free_ev(e); e = n; }
  free(q);
}
EXPORT void AInputQueue_attachLooper(AInputQueue *q, ALooper *l, int ident, ALooper_callbackFunc cb, void *data) {
  if (!q || !l) return;
  q->looper = l;
  ALooper_addFd(l, q->vfd, ident, ALOOPER_EVENT_INPUT, cb, data);
}
EXPORT void AInputQueue_detachLooper(AInputQueue *q) {
  if (!q || !q->looper) return;
  ALooper_removeFd(q->looper, q->vfd);
  q->looper = 0;
}
EXPORT int32_t AInputQueue_hasEvents(AInputQueue *q) {
  if (!q) return -EINVAL;
  lock();
  int r = q->head ? 1 : 0;
  unlock();
  return r;
}
EXPORT int32_t AInputQueue_getEvent(AInputQueue *q, AInputEvent **out) {
  if (!q || !out) return -EINVAL;
  lock();
  Ev *e = q->head;
  if (e) { q->head = e->next; e->next = 0; }
  unlock();
  *out = (AInputEvent *)e;
  return e ? 0 : -EAGAIN;
}
EXPORT int32_t AInputQueue_preDispatchEvent(AInputQueue *q, AInputEvent *event) { (void)q; (void)event; return 0; }
EXPORT void AInputQueue_finishEvent(AInputQueue *q, AInputEvent *event, int handled) {
  Ev *e = (Ev *)event;
  if (!e) return;
  if (bridge && e->seq >= 0) {
    (*jenv)->CallStaticVoidMethod(jenv, bridge, m_inputFinished, P2J(q), (jint)e->seq, (jboolean)(handled != 0));
    jcheck(jenv);
  }
  if (!e->owned) free_ev(e);
}
EXPORT AInputQueue *AInputQueue_fromJava(JNIEnv *env, jobject queue) {
  if (!bridge || !queue) return 0;
  jint p = (*env)->CallStaticIntMethod(env, bridge, m_queuePtr, queue, 0, 0);
  jcheck(env);
  return J2P(AInputQueue *, p);
}

static const Ev *EV(const AInputEvent *e) { return (const Ev *)e; }
static const Ev *MOTION(const AInputEvent *e) { const Ev *v = EV(e); return v && v->type == AINPUT_EVENT_TYPE_MOTION ? v : 0; }
static const Ev *KEY(const AInputEvent *e) { const Ev *v = EV(e); return v && v->type == AINPUT_EVENT_TYPE_KEY ? v : 0; }
static float ax(const AInputEvent *ev, int32_t axis, size_t p, size_t sample) {
  const Ev *e = MOTION(ev);
  if (!e || p >= (size_t)e->np || (uint32_t)axis >= A2W_AXES || sample > (size_t)e->nh) return 0;
  return e->axes[(sample * e->np + p) * A2W_AXES + axis];
}
static size_t CUR(const AInputEvent *ev) { const Ev *e = MOTION(ev); return e ? (size_t)e->nh : 0; }
EXPORT int32_t AInputEvent_getType(const AInputEvent *e) { return EV(e) ? EV(e)->type : 0; }
EXPORT int32_t AInputEvent_getDeviceId(const AInputEvent *e) { return EV(e) ? EV(e)->device : 0; }
EXPORT int32_t AInputEvent_getSource(const AInputEvent *e) { return EV(e) ? EV(e)->source : 0; }
EXPORT void AInputEvent_release(const AInputEvent *e) { Ev *v = (Ev *)e; if (v && v->owned) free_ev(v); }
EXPORT jobject AInputEvent_toJava(JNIEnv *env, const AInputEvent *e) {
  const Ev *v = EV(e);
  if (!bridge || !v || !v->raw) return 0;
  jintArray a = (*env)->NewIntArray(env, v->nraw);
  if (!a) return 0;
  (*env)->SetIntArrayRegion(env, a, 0, v->nraw, v->raw);
  jobject o = (*env)->CallStaticObjectMethod(env, bridge, m_eventToJava, a, 0, 0);
  jcheck(env);
  (*env)->DeleteLocalRef(env, a);
  return o;
}
EXPORT int32_t AKeyEvent_getAction(const AInputEvent *e) { return KEY(e) ? KEY(e)->action : 0; }
EXPORT int32_t AKeyEvent_getFlags(const AInputEvent *e) { return KEY(e) ? KEY(e)->flags : 0; }
EXPORT int32_t AKeyEvent_getKeyCode(const AInputEvent *e) { return KEY(e) ? KEY(e)->key : 0; }
EXPORT int32_t AKeyEvent_getScanCode(const AInputEvent *e) { return KEY(e) ? KEY(e)->scan : 0; }
EXPORT int32_t AKeyEvent_getMetaState(const AInputEvent *e) { return KEY(e) ? KEY(e)->meta : 0; }
EXPORT int32_t AKeyEvent_getRepeatCount(const AInputEvent *e) { return KEY(e) ? KEY(e)->repeat : 0; }
EXPORT int64_t AKeyEvent_getDownTime(const AInputEvent *e) { return KEY(e) ? KEY(e)->down : 0; }
EXPORT int64_t AKeyEvent_getEventTime(const AInputEvent *e) { return KEY(e) ? KEY(e)->time : 0; }
EXPORT const AInputEvent *AKeyEvent_fromJava(JNIEnv *env, jobject keyEvent) {
  Ev *e = event_from_java(env, keyEvent);
  if (e && e->type != AINPUT_EVENT_TYPE_KEY) { free_ev(e); e = 0; }
  return (const AInputEvent *)e;
}
EXPORT const AInputEvent *AMotionEvent_fromJava(JNIEnv *env, jobject motionEvent) {
  Ev *e = event_from_java(env, motionEvent);
  if (e && e->type != AINPUT_EVENT_TYPE_MOTION) { free_ev(e); e = 0; }
  return (const AInputEvent *)e;
}
EXPORT int32_t AMotionEvent_getAction(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->action : 0; }
EXPORT int32_t AMotionEvent_getFlags(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->flags : 0; }
EXPORT int32_t AMotionEvent_getMetaState(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->meta : 0; }
EXPORT int32_t AMotionEvent_getButtonState(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->buttons : 0; }
EXPORT int32_t AMotionEvent_getEdgeFlags(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->edge : 0; }
EXPORT int64_t AMotionEvent_getDownTime(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->down : 0; }
EXPORT int64_t AMotionEvent_getEventTime(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->time : 0; }
EXPORT float AMotionEvent_getXOffset(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->xoff : 0; }
EXPORT float AMotionEvent_getYOffset(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->yoff : 0; }
EXPORT float AMotionEvent_getXPrecision(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->xprec : 0; }
EXPORT float AMotionEvent_getYPrecision(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->yprec : 0; }
EXPORT size_t AMotionEvent_getPointerCount(const AInputEvent *e) { return MOTION(e) ? (size_t)MOTION(e)->np : 0; }
EXPORT int32_t AMotionEvent_getPointerId(const AInputEvent *e, size_t p) { const Ev *v = MOTION(e); return v && p < (size_t)v->np ? v->ids[p] : -1; }
EXPORT int32_t AMotionEvent_getToolType(const AInputEvent *e, size_t p) { const Ev *v = MOTION(e); return v && p < (size_t)v->np ? v->tools[p] : 0; }
EXPORT float AMotionEvent_getRawX(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_X, p, CUR(e)) + AMotionEvent_getXOffset(e); }
EXPORT float AMotionEvent_getRawY(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_Y, p, CUR(e)) + AMotionEvent_getYOffset(e); }
EXPORT float AMotionEvent_getX(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_X, p, CUR(e)); }
EXPORT float AMotionEvent_getY(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_Y, p, CUR(e)); }
EXPORT float AMotionEvent_getPressure(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_PRESSURE, p, CUR(e)); }
EXPORT float AMotionEvent_getSize(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_SIZE, p, CUR(e)); }
EXPORT float AMotionEvent_getTouchMajor(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_TOUCH_MAJOR, p, CUR(e)); }
EXPORT float AMotionEvent_getTouchMinor(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_TOUCH_MINOR, p, CUR(e)); }
EXPORT float AMotionEvent_getToolMajor(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_TOOL_MAJOR, p, CUR(e)); }
EXPORT float AMotionEvent_getToolMinor(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_TOOL_MINOR, p, CUR(e)); }
EXPORT float AMotionEvent_getOrientation(const AInputEvent *e, size_t p) { return ax(e, AMOTION_EVENT_AXIS_ORIENTATION, p, CUR(e)); }
EXPORT float AMotionEvent_getAxisValue(const AInputEvent *e, int32_t axis, size_t p) { return ax(e, axis, p, CUR(e)); }
EXPORT size_t AMotionEvent_getHistorySize(const AInputEvent *e) { return MOTION(e) ? (size_t)MOTION(e)->nh : 0; }
EXPORT int64_t AMotionEvent_getHistoricalEventTime(const AInputEvent *e, size_t h) { const Ev *v = MOTION(e); return v && h < (size_t)v->nh ? v->times[h] : 0; }
static float hax(const AInputEvent *e, int32_t axis, size_t p, size_t h) { return h < AMotionEvent_getHistorySize(e) ? ax(e, axis, p, h) : 0; }
EXPORT float AMotionEvent_getHistoricalRawX(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_X, p, h) + AMotionEvent_getXOffset(e); }
EXPORT float AMotionEvent_getHistoricalRawY(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_Y, p, h) + AMotionEvent_getYOffset(e); }
EXPORT float AMotionEvent_getHistoricalX(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_X, p, h); }
EXPORT float AMotionEvent_getHistoricalY(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_Y, p, h); }
EXPORT float AMotionEvent_getHistoricalPressure(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_PRESSURE, p, h); }
EXPORT float AMotionEvent_getHistoricalSize(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_SIZE, p, h); }
EXPORT float AMotionEvent_getHistoricalTouchMajor(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_TOUCH_MAJOR, p, h); }
EXPORT float AMotionEvent_getHistoricalTouchMinor(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_TOUCH_MINOR, p, h); }
EXPORT float AMotionEvent_getHistoricalToolMajor(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_TOOL_MAJOR, p, h); }
EXPORT float AMotionEvent_getHistoricalToolMinor(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_TOOL_MINOR, p, h); }
EXPORT float AMotionEvent_getHistoricalOrientation(const AInputEvent *e, size_t p, size_t h) { return hax(e, AMOTION_EVENT_AXIS_ORIENTATION, p, h); }
EXPORT float AMotionEvent_getHistoricalAxisValue(const AInputEvent *e, int32_t axis, size_t p, size_t h) { return hax(e, axis, p, h); }
EXPORT int32_t AMotionEvent_getActionButton(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->actionButton : 0; }
EXPORT int32_t AMotionEvent_getClassification(const AInputEvent *e) { return MOTION(e) ? MOTION(e)->classification : 0; }

// ---------------------------------------------------------------------------------------------------- configuration
struct AConfiguration {
  int32_t mcc, mnc;
  char lang[2], country[2];
  int32_t orientation, touchscreen, density, keyboard, navigation, keysHidden, navHidden, sdk, screenSize, screenLong,
      screenRound, uiModeType, uiModeNight, widthDp, heightDp, smallestDp, layoutDir, gender;
};
struct AAssetManager { jobject ref; struct AAssetManager *next; };
EXPORT AConfiguration *AConfiguration_new(void) { return calloc(1, sizeof(AConfiguration)); }
EXPORT void AConfiguration_delete(AConfiguration *c) { free(c); }
EXPORT void AConfiguration_copy(AConfiguration *d, AConfiguration *s) { if (d && s) memcpy(d, s, sizeof *d); }
/** the app's resources' configuration (the Java side's), whichever asset manager */
EXPORT void AConfiguration_fromAssetManager(AConfiguration *out, AAssetManager *am) {
  if (!out || !bridge) return;
  JNIEnv *e = jenv;
  jintArray a = (jintArray)(*e)->CallStaticObjectMethod(e, bridge, m_config, am ? am->ref : 0, 0, 0);
  if (jcheck(e) || !a) return;
  int d[24] = {0};
  jsize n = (*e)->GetArrayLength(e, a);
  (*e)->GetIntArrayRegion(e, a, 0, n < 24 ? n : 24, d);
  (*e)->DeleteLocalRef(e, a);
  out->mcc = d[0]; out->mnc = d[1];
  out->lang[0] = (char)d[2]; out->lang[1] = (char)d[3]; out->country[0] = (char)d[4]; out->country[1] = (char)d[5];
  out->orientation = d[6]; out->touchscreen = d[7]; out->density = d[8]; out->keyboard = d[9]; out->navigation = d[10];
  out->keysHidden = d[11]; out->navHidden = d[12]; out->sdk = d[13]; out->screenSize = d[14]; out->screenLong = d[15];
  out->screenRound = d[16]; out->uiModeType = d[17]; out->uiModeNight = d[18]; out->widthDp = d[19]; out->heightDp = d[20];
  out->smallestDp = d[21]; out->layoutDir = d[22]; out->gender = d[23];
}
#define CFG(Name, f) \
  EXPORT int32_t AConfiguration_get##Name(AConfiguration *c) { return c ? c->f : 0; } \
  EXPORT void AConfiguration_set##Name(AConfiguration *c, int32_t v) { if (c) c->f = v; }
CFG(Mcc, mcc) CFG(Mnc, mnc) CFG(Orientation, orientation) CFG(Touchscreen, touchscreen) CFG(Density, density)
CFG(Keyboard, keyboard) CFG(Navigation, navigation) CFG(KeysHidden, keysHidden) CFG(NavHidden, navHidden)
CFG(SdkVersion, sdk) CFG(ScreenSize, screenSize) CFG(ScreenLong, screenLong) CFG(ScreenRound, screenRound)
CFG(UiModeType, uiModeType) CFG(UiModeNight, uiModeNight) CFG(ScreenWidthDp, widthDp) CFG(ScreenHeightDp, heightDp)
CFG(SmallestScreenWidthDp, smallestDp) CFG(LayoutDirection, layoutDir) CFG(GrammaticalGender, gender)
#undef CFG
EXPORT void AConfiguration_getLanguage(AConfiguration *c, char *out) { if (c && out) { out[0] = c->lang[0]; out[1] = c->lang[1]; } }
EXPORT void AConfiguration_setLanguage(AConfiguration *c, const char *s) {
  if (!c) return;
  c->lang[0] = s && s[0] ? s[0] : 0;
  c->lang[1] = s && s[0] ? s[1] : 0;
}
EXPORT void AConfiguration_getCountry(AConfiguration *c, char *out) { if (c && out) { out[0] = c->country[0]; out[1] = c->country[1]; } }
EXPORT void AConfiguration_setCountry(AConfiguration *c, const char *s) {
  if (!c) return;
  c->country[0] = s && s[0] ? s[0] : 0;
  c->country[1] = s && s[0] ? s[1] : 0;
}
EXPORT int32_t AConfiguration_diff(AConfiguration *a, AConfiguration *b) {
  if (!a || !b) return 0;
  int32_t d = 0;
  if (a->mcc != b->mcc) d |= ACONFIGURATION_MCC;
  if (a->mnc != b->mnc) d |= ACONFIGURATION_MNC;
  if (memcmp(a->lang, b->lang, 2) || memcmp(a->country, b->country, 2)) d |= ACONFIGURATION_LOCALE;
  if (a->touchscreen != b->touchscreen) d |= ACONFIGURATION_TOUCHSCREEN;
  if (a->keyboard != b->keyboard) d |= ACONFIGURATION_KEYBOARD;
  if (a->keysHidden != b->keysHidden || a->navHidden != b->navHidden) d |= ACONFIGURATION_KEYBOARD_HIDDEN;
  if (a->navigation != b->navigation) d |= ACONFIGURATION_NAVIGATION;
  if (a->orientation != b->orientation) d |= ACONFIGURATION_ORIENTATION;
  if (a->density != b->density) d |= ACONFIGURATION_DENSITY;
  if (a->widthDp != b->widthDp || a->heightDp != b->heightDp) d |= ACONFIGURATION_SCREEN_SIZE;
  if (a->sdk != b->sdk) d |= ACONFIGURATION_VERSION;
  if (a->screenSize != b->screenSize || a->screenLong != b->screenLong) d |= ACONFIGURATION_SCREEN_LAYOUT;
  if (a->layoutDir != b->layoutDir) d |= ACONFIGURATION_LAYOUTDIR | ACONFIGURATION_SCREEN_LAYOUT;
  if (a->uiModeType != b->uiModeType || a->uiModeNight != b->uiModeNight) d |= ACONFIGURATION_UI_MODE;
  if (a->smallestDp != b->smallestDp) d |= ACONFIGURATION_SMALLEST_SCREEN_SIZE;
  if (a->screenRound != b->screenRound) d |= ACONFIGURATION_SCREEN_ROUND;
  if (a->gender != b->gender) d |= ACONFIGURATION_GRAMMATICAL_GENDER;
  return d;
}
/** whether resources for base suit a device configured as requested (ResTable_config::match) */
EXPORT int32_t AConfiguration_match(AConfiguration *b, AConfiguration *r) {
  if (!b || !r) return 0;
#define EQ(f) if (b->f && r->f && b->f != r->f) return 0
  EQ(mcc); EQ(mnc); EQ(orientation); EQ(touchscreen); EQ(keyboard); EQ(navigation); EQ(screenLong); EQ(screenRound);
  EQ(uiModeType); EQ(uiModeNight); EQ(layoutDir); EQ(gender);
#undef EQ
  if (b->lang[0] && (b->lang[0] != r->lang[0] || b->lang[1] != r->lang[1])) return 0;
  if (b->country[0] && (b->country[0] != r->country[0] || b->country[1] != r->country[1])) return 0;
  if (b->keysHidden && r->keysHidden && b->keysHidden != r->keysHidden && !(b->keysHidden == ACONFIGURATION_KEYSHIDDEN_NO && r->keysHidden == 3)) return 0;
  if (b->navHidden && r->navHidden && b->navHidden != r->navHidden) return 0;
  if (b->screenSize && r->screenSize && b->screenSize > r->screenSize) return 0;
  if (b->sdk && r->sdk && b->sdk > r->sdk) return 0;
  if (b->widthDp && r->widthDp && b->widthDp > r->widthDp) return 0;
  if (b->heightDp && r->heightDp && b->heightDp > r->heightDp) return 0;
  if (b->smallestDp && r->smallestDp && b->smallestDp > r->smallestDp) return 0;
  return 1;
}
/** whether test suits requested better than base (both matching it), in the order resources are chosen */
EXPORT int32_t AConfiguration_isBetterThan(AConfiguration *b, AConfiguration *t, AConfiguration *r) {
  if (!b || !t || !r) return 0;
#define PREFER(f) if (b->f != t->f) { if (r->f && t->f == r->f) return 1; if (r->f && b->f == r->f) return 0; return !b->f; }
  PREFER(mcc) PREFER(mnc)
  if (memcmp(b->lang, t->lang, 2)) { if (r->lang[0] && !memcmp(t->lang, r->lang, 2)) return 1; if (r->lang[0] && !memcmp(b->lang, r->lang, 2)) return 0; return !b->lang[0]; }
  if (memcmp(b->country, t->country, 2)) { if (r->country[0] && !memcmp(t->country, r->country, 2)) return 1; if (r->country[0] && !memcmp(b->country, r->country, 2)) return 0; return !b->country[0]; }
  PREFER(layoutDir)
  if (b->smallestDp != t->smallestDp) return t->smallestDp > b->smallestDp;
  if (b->widthDp != t->widthDp) return t->widthDp > b->widthDp;
  if (b->heightDp != t->heightDp) return t->heightDp > b->heightDp;
  if (b->screenSize != t->screenSize) return t->screenSize > b->screenSize;
  PREFER(screenLong) PREFER(screenRound) PREFER(orientation) PREFER(uiModeType) PREFER(uiModeNight)
  if (b->density != t->density) {
    int want = r->density ? r->density : ACONFIGURATION_DENSITY_MEDIUM;
    int db = b->density ? b->density : ACONFIGURATION_DENSITY_MEDIUM, dt = t->density ? t->density : ACONFIGURATION_DENSITY_MEDIUM;
    int eb = db >= want ? db - want : 2 * (want - db), et = dt >= want ? dt - want : 2 * (want - dt);   /* scaling down beats scaling up */
    return et < eb;
  }
  PREFER(touchscreen) PREFER(keysHidden) PREFER(navHidden) PREFER(keyboard) PREFER(navigation)
  if (b->sdk != t->sdk) return t->sdk > b->sdk;
  PREFER(gender)
#undef PREFER
  return 0;
}

// ---------------------------------------------------------------------------------------------------- assets
struct AAsset { AAssetManager *mgr; char *name; uint8_t *buf; off64_t len, pos; };
struct AAssetDir { char **names; int n, i; };
static AAssetManager *asset_managers;
EXPORT AAssetManager *AAssetManager_fromJava(JNIEnv *env, jobject am) {
  if (!am) return 0;
  lock();
  for (AAssetManager *m = asset_managers; m; m = m->next)
    if ((*env)->IsSameObject(env, m->ref, am)) { unlock(); return m; }
  AAssetManager *m = calloc(1, sizeof *m);
  m->ref = (*env)->NewGlobalRef(env, am);
  m->next = asset_managers;
  asset_managers = m;
  unlock();
  return m;
}
EXPORT AAsset *AAssetManager_open(AAssetManager *mgr, const char *filename, int mode) {
  (void)mode;
  if (!mgr || !filename || !bridge) return 0;
  JNIEnv *e = jenv;
  jstring n = (*e)->NewStringUTF(e, filename);
  jbyteArray a = (jbyteArray)(*e)->CallStaticObjectMethod(e, bridge, m_asset, mgr->ref, n, 0);
  (*e)->DeleteLocalRef(e, n);
  if (jcheck(e) || !a) return 0;
  jsize len = (*e)->GetArrayLength(e, a);
  AAsset *as = calloc(1, sizeof *as);
  as->buf = malloc(len ? len : 1);
  as->name = strdup(filename);
  if (!as->buf || !as->name) { free(as->buf); free(as->name); free(as); (*e)->DeleteLocalRef(e, a); return 0; }
  (*e)->GetByteArrayRegion(e, a, 0, len, (jbyte *)as->buf);
  (*e)->DeleteLocalRef(e, a);
  as->mgr = mgr;
  as->len = len;
  return as;
}
EXPORT AAssetDir *AAssetManager_openDir(AAssetManager *mgr, const char *dirName) {
  if (!mgr || !bridge) return 0;
  JNIEnv *e = jenv;
  jstring n = (*e)->NewStringUTF(e, dirName ? dirName : "");
  jobjectArray a = (jobjectArray)(*e)->CallStaticObjectMethod(e, bridge, m_assetDir, mgr->ref, n, 0);
  (*e)->DeleteLocalRef(e, n);
  AAssetDir *d = calloc(1, sizeof *d);
  if (jcheck(e) || !a) return d;
  jsize len = (*e)->GetArrayLength(e, a);
  d->names = calloc(len ? len : 1, sizeof(char *));
  for (jsize i = 0; i < len && d->names; i++) {
    jstring s = (jstring)(*e)->GetObjectArrayElement(e, a, i);
    const char *c = s ? (*e)->GetStringUTFChars(e, s, 0) : 0;
    if (c) { d->names[d->n++] = strdup(c); (*e)->ReleaseStringUTFChars(e, s, c); }
    if (s) (*e)->DeleteLocalRef(e, s);
  }
  (*e)->DeleteLocalRef(e, a);
  return d;
}
EXPORT const char *AAssetDir_getNextFileName(AAssetDir *d) { return d && d->i < d->n ? d->names[d->i++] : 0; }
EXPORT void AAssetDir_rewind(AAssetDir *d) { if (d) d->i = 0; }
EXPORT void AAssetDir_close(AAssetDir *d) {
  if (!d) return;
  for (int i = 0; i < d->n; i++) free(d->names[i]);
  free(d->names);
  free(d);
}
EXPORT int AAsset_read(AAsset *a, void *buf, size_t count) {
  if (!a || !buf) return -1;
  off64_t left = a->len - a->pos;
  size_t n = (off64_t)count < left ? count : (size_t)left;
  memcpy(buf, a->buf + a->pos, n);
  a->pos += n;
  return (int)n;
}
EXPORT off64_t AAsset_seek64(AAsset *a, off64_t offset, int whence) {
  if (!a) return -1;
  off64_t p = whence == SEEK_SET ? offset : whence == SEEK_CUR ? a->pos + offset : whence == SEEK_END ? a->len + offset : -1;
  if (p < 0 || p > a->len) return -1;
  a->pos = p;
  return p;
}
EXPORT off_t AAsset_seek(AAsset *a, off_t offset, int whence) { return (off_t)AAsset_seek64(a, offset, whence); }
EXPORT void AAsset_close(AAsset *a) { if (a) { free(a->buf); free(a->name); free(a); } }
EXPORT const void *AAsset_getBuffer(AAsset *a) { return a ? a->buf : 0; }
EXPORT off64_t AAsset_getLength64(AAsset *a) { return a ? a->len : 0; }
EXPORT off_t AAsset_getLength(AAsset *a) { return (off_t)AAsset_getLength64(a); }
EXPORT off64_t AAsset_getRemainingLength64(AAsset *a) { return a ? a->len - a->pos : 0; }
EXPORT off_t AAsset_getRemainingLength(AAsset *a) { return (off_t)AAsset_getRemainingLength64(a); }
/** an asset stored uncompressed: the APK file, open, with the asset's offset and length in it; else -1 */
EXPORT int AAsset_openFileDescriptor64(AAsset *a, off64_t *outStart, off64_t *outLength) {
  if (!a || !bridge) return -1;
  JNIEnv *e = jenv;
  jstring n = (*e)->NewStringUTF(e, a->name);
  jintArray info = (jintArray)(*e)->CallStaticObjectMethod(e, bridge, m_assetInfo, a->mgr->ref, n, 0);
  (*e)->DeleteLocalRef(e, n);
  if (jcheck(e) || !info) return -1;
  int d[2] = {0, 0};
  (*e)->GetIntArrayRegion(e, info, 0, 2, d);
  (*e)->DeleteLocalRef(e, info);
  jstring p = (jstring)(*e)->CallStaticObjectMethod(e, bridge, m_apkPath, 0, 0, 0);
  if (jcheck(e) || !p) return -1;
  const char *path = (*e)->GetStringUTFChars(e, p, 0);
  int fd = path ? open(path, O_RDONLY) : -1;
  if (path) (*e)->ReleaseStringUTFChars(e, p, path);
  (*e)->DeleteLocalRef(e, p);
  if (fd < 0) return -1;
  if (outStart) *outStart = (uint32_t)d[0];
  if (outLength) *outLength = (uint32_t)d[1];
  return fd;
}
EXPORT int AAsset_openFileDescriptor(AAsset *a, off_t *outStart, off_t *outLength) {
  off64_t s = 0, l = 0;
  int fd = AAsset_openFileDescriptor64(a, &s, &l);
  if (fd >= 0) { if (outStart) *outStart = (off_t)s; if (outLength) *outLength = (off_t)l; }
  return fd;
}
EXPORT int AAsset_isAllocated(AAsset *a) { return a != 0; }

// ---------------------------------------------------------------------------------------------------- native windows
struct ANativeWindow {
  int refs;
  jobject surface;
  int32_t bufW, bufH, bufFmt;        /* setBuffersGeometry (0: the window's) */
  uint8_t *bits;                     /* software rendering: the locked buffer */
  int32_t bitsW, bitsH, bitsFmt, locked;
  int64_t lastPost;
  struct ANativeWindow *next;
};
static ANativeWindow *windows;
EXPORT ANativeWindow *ANativeWindow_fromSurface(JNIEnv *env, jobject surface) {
  if (!surface) return 0;
  lock();
  for (ANativeWindow *w = windows; w; w = w->next)
    if ((*env)->IsSameObject(env, w->surface, surface)) { w->refs++; unlock(); return w; }
  ANativeWindow *w = calloc(1, sizeof *w);
  w->refs = 1;
  w->surface = (*env)->NewGlobalRef(env, surface);
  w->next = windows;
  windows = w;
  unlock();
  return w;
}
EXPORT jobject ANativeWindow_toSurface(JNIEnv *env, ANativeWindow *w) { return w ? (*env)->NewLocalRef(env, w->surface) : 0; }
EXPORT void ANativeWindow_acquire(ANativeWindow *w) { if (w) { lock(); w->refs++; unlock(); } }
EXPORT void ANativeWindow_release(ANativeWindow *w) {
  if (!w) return;
  lock();
  if (--w->refs > 0) { unlock(); return; }
  for (ANativeWindow **p = &windows; *p; p = &(*p)->next) if (*p == w) { *p = w->next; break; }
  unlock();
  (*jenv)->DeleteGlobalRef(jenv, w->surface);
  free(w->bits);
  free(w);
}
static int32_t surface_info(ANativeWindow *w, int which) {
  if (!w || !bridge) return -EINVAL;
  jint v = (*jenv)->CallStaticIntMethod(jenv, bridge, m_surfaceInfo, w->surface, which, 0);
  return jcheck(jenv) ? -EINVAL : v;
}
EXPORT int32_t ANativeWindow_getWidth(ANativeWindow *w) { return w && w->bufW > 0 ? w->bufW : surface_info(w, 0); }
EXPORT int32_t ANativeWindow_getHeight(ANativeWindow *w) { return w && w->bufH > 0 ? w->bufH : surface_info(w, 1); }
EXPORT int32_t ANativeWindow_getFormat(ANativeWindow *w) { return w && w->bufFmt > 0 ? w->bufFmt : surface_info(w, 2); }
EXPORT int32_t ANativeWindow_setBuffersGeometry(ANativeWindow *w, int32_t width, int32_t height, int32_t format) {
  if (!w || width < 0 || height < 0 || (width == 0) != (height == 0)) return -EINVAL;
  w->bufW = width;
  w->bufH = height;
  w->bufFmt = format;
  if (bridge) { (*jenv)->CallStaticVoidMethod(jenv, bridge, m_geometry, w->surface, width, height, format); jcheck(jenv); }
  return 0;
}
static int bpp(int fmt) { return fmt == WINDOW_FORMAT_RGB_565 ? 2 : 4; }
EXPORT int32_t ANativeWindow_lock(ANativeWindow *w, ANativeWindow_Buffer *out, ARect *dirty) {
  if (!w || !out || w->locked) return -EINVAL;
  pace(&w->lastPost);   /* a drawing thread draws a frame a vsync */
  int32_t width = ANativeWindow_getWidth(w), height = ANativeWindow_getHeight(w), fmt = ANativeWindow_getFormat(w);
  if (width <= 0 || height <= 0) return -EINVAL;
  if (fmt != WINDOW_FORMAT_RGB_565 && fmt != WINDOW_FORMAT_RGBX_8888) fmt = WINDOW_FORMAT_RGBA_8888;
  if (!w->bits || w->bitsW != width || w->bitsH != height || bpp(w->bitsFmt) != bpp(fmt)) {
    uint8_t *b = calloc((size_t)width * height, bpp(fmt));
    if (!b) return -ENOMEM;
    free(w->bits);
    w->bits = b;
  }
  w->bitsW = width; w->bitsH = height; w->bitsFmt = fmt;
  memset(out, 0, sizeof *out);
  out->width = width; out->height = height; out->stride = width; out->format = fmt; out->bits = w->bits;
  if (dirty) { dirty->left = 0; dirty->top = 0; dirty->right = width; dirty->bottom = height; }
  w->locked = 1;
  return 0;
}
EXPORT int32_t ANativeWindow_unlockAndPost(ANativeWindow *w) {
  if (!w || !w->locked) return -EINVAL;
  w->locked = 0;
  if (!bridge) return 0;
  JNIEnv *e = jenv;
  jsize size = w->bitsW * w->bitsH * bpp(w->bitsFmt);
  jbyteArray a = (*e)->NewByteArray(e, size);
  if (!a) return -ENOMEM;
  (*e)->SetByteArrayRegion(e, a, 0, size, (const jbyte *)w->bits);
  (*e)->CallStaticVoidMethod(e, bridge, m_post, w->surface, a, w->bitsW, w->bitsH, w->bitsW, w->bitsFmt);
  jcheck(e);
  (*e)->DeleteLocalRef(e, a);
  return 0;
}
EXPORT int32_t ANativeWindow_setBuffersTransform(ANativeWindow *w, int32_t t) { (void)t; return w ? 0 : -EINVAL; }
static int32_t dataspace;
EXPORT int32_t ANativeWindow_setBuffersDataSpace(ANativeWindow *w, int32_t d) { if (!w) return -EINVAL; dataspace = d; return 0; }
EXPORT int32_t ANativeWindow_getBuffersDataSpace(ANativeWindow *w) { return w ? dataspace : -EINVAL; }
EXPORT int32_t ANativeWindow_getBuffersDefaultDataSpace(ANativeWindow *w) { return w ? 0 : -EINVAL; }
EXPORT int32_t ANativeWindow_setFrameRate(ANativeWindow *w, float rate, int8_t c) { (void)c; return !w || rate < 0 ? -EINVAL : 0; }
EXPORT int32_t ANativeWindow_setFrameRateWithChangeStrategy(ANativeWindow *w, float rate, int8_t c, int8_t s) { (void)s; return ANativeWindow_setFrameRate(w, rate, c); }
EXPORT void ANativeWindow_tryAllocateBuffers(ANativeWindow *w) { (void)w; }

// ---------------------------------------------------------------------------------------------------- native activity
typedef struct NativeCode {
  ANativeActivity a;   /* first: the activity pointer is the code's */
  ANativeActivityCallbacks cb;
  ANativeWindow *window;
  int32_t lastW, lastH;
  char *internal, *external, *obb;
} NativeCode;
static char dl_err[256];
static char *jstrdup(JNIEnv *e, jstring s) {
  if (!s) return 0;
  const char *c = (*e)->GetStringUTFChars(e, s, 0);
  char *r = c ? strdup(c) : 0;
  if (c) (*e)->ReleaseStringUTFChars(e, s, c);
  return r;
}
/** NativeActivity.loadNativeCode: loads the library, rebinds its imports and calls its entry; returns the handle */
EXPORT jint a2w_na_load(JNIEnv *env, jobject thiz, jstring path, jstring func, jstring internal, jstring obb,
                        jstring external, jint sdk, jobject am, jbyteArray saved) {
  char *p = jstrdup(env, path), *f = jstrdup(env, func);
  void *h = p ? dlopen(p, RTLD_NOW) : 0;
  if (!h) {
    const char *err = dlerror();
    snprintf(dl_err, sizeof dl_err, "%s", err ? err : "dlopen failed");
    free(p); free(f);
    return 0;
  }
  void *fn = f ? dlsym(h, f) : 0;
  if (!fn) {
    snprintf(dl_err, sizeof dl_err, "undefined symbol: %s", f ? f : "(null)");
    free(p); free(f);
    return 0;
  }
  Dl_info info;
  if (dladdr(fn, &info) && info.dli_fbase) rebind((uint8_t *)info.dli_fbase);
  free(p); free(f);
  NativeCode *c = calloc(1, sizeof *c);
  c->a.callbacks = &c->cb;
  c->a.vm = vm;
  c->a.env = env;
  c->a.clazz = (*env)->NewGlobalRef(env, thiz);
  c->a.internalDataPath = c->internal = jstrdup(env, internal);
  c->a.externalDataPath = c->external = jstrdup(env, external);
  c->a.obbPath = c->obb = jstrdup(env, obb);
  c->a.sdkVersion = sdk;
  c->a.assetManager = AAssetManager_fromJava(env, am);
  void *state = 0;
  jsize len = 0;
  if (saved) {
    len = (*env)->GetArrayLength(env, saved);
    state = malloc(len ? len : 1);
    if (state) (*env)->GetByteArrayRegion(env, saved, 0, len, (jbyte *)state);
  }
  ((ANativeActivity_createFunc *)fn)(&c->a, state, state ? (size_t)len : 0);
  free(state);
  return P2J(c);
}
EXPORT jstring a2w_na_dlerror(JNIEnv *env, jobject thiz) { (void)thiz; return (*env)->NewStringUTF(env, dl_err); }
enum { NA_START, NA_RESUME, NA_PAUSE, NA_STOP, NA_CONFIG, NA_LOW_MEMORY, NA_FOCUS, NA_DESTROY };
EXPORT void a2w_na_lifecycle(JNIEnv *env, jobject thiz, jint handle, jint what, jint arg) {
  (void)thiz;
  NativeCode *c = J2P(NativeCode *, handle);
  if (!c) return;
  c->a.env = env;
  ANativeActivity *a = &c->a;
  switch (what) {
    case NA_START: if (c->cb.onStart) c->cb.onStart(a); break;
    case NA_RESUME: if (c->cb.onResume) c->cb.onResume(a); break;
    case NA_PAUSE: if (c->cb.onPause) c->cb.onPause(a); break;
    case NA_STOP: if (c->cb.onStop) c->cb.onStop(a); break;
    case NA_CONFIG: if (c->cb.onConfigurationChanged) c->cb.onConfigurationChanged(a); break;
    case NA_LOW_MEMORY: if (c->cb.onLowMemory) c->cb.onLowMemory(a); break;
    case NA_FOCUS: if (c->cb.onWindowFocusChanged) c->cb.onWindowFocusChanged(a, arg); break;
    case NA_DESTROY:   /* unloadNativeCode: the activity's end */
      if (c->cb.onDestroy) c->cb.onDestroy(a);
      if (c->window) ANativeWindow_release(c->window);
      (*env)->DeleteGlobalRef(env, c->a.clazz);
      free(c->internal); free(c->external); free(c->obb);
      free(c);
      break;
  }
}
EXPORT jbyteArray a2w_na_save(JNIEnv *env, jobject thiz, jint handle) {
  (void)thiz;
  NativeCode *c = J2P(NativeCode *, handle);
  if (!c || !c->cb.onSaveInstanceState) return 0;
  size_t len = 0;
  void *state = c->cb.onSaveInstanceState(&c->a, &len);
  jbyteArray a = 0;
  if (state && len > 0) {
    a = (*env)->NewByteArray(env, (jsize)len);
    if (a) (*env)->SetByteArrayRegion(env, a, 0, (jsize)len, (const jbyte *)state);
  }
  free(state);
  return a;
}
enum { NS_CREATED, NS_CHANGED, NS_REDRAW, NS_DESTROYED };
static void set_surface(NativeCode *c, JNIEnv *env, jobject surface) {
  ANativeWindow *w = surface ? ANativeWindow_fromSurface(env, surface) : 0;
  if (c->window) ANativeWindow_release(c->window);
  c->window = w;
}
EXPORT void a2w_na_surface(JNIEnv *env, jobject thiz, jint handle, jint what, jobject surface) {
  (void)thiz;
  NativeCode *c = J2P(NativeCode *, handle);
  if (!c) return;
  c->a.env = env;
  ANativeActivity *a = &c->a;
  switch (what) {
    case NS_CREATED:
      set_surface(c, env, surface);
      if (c->window) {
        c->lastW = ANativeWindow_getWidth(c->window);
        c->lastH = ANativeWindow_getHeight(c->window);
        if (c->cb.onNativeWindowCreated) c->cb.onNativeWindowCreated(a, c->window);
      }
      break;
    case NS_CHANGED: {
      ANativeWindow *old = c->window;
      if (old) ANativeWindow_acquire(old);
      set_surface(c, env, surface);
      if (old != c->window) {
        if (old && c->cb.onNativeWindowDestroyed) c->cb.onNativeWindowDestroyed(a, old);
        if (c->window) {
          if (c->cb.onNativeWindowCreated) c->cb.onNativeWindowCreated(a, c->window);
          c->lastW = ANativeWindow_getWidth(c->window);
          c->lastH = ANativeWindow_getHeight(c->window);
        }
      } else if (c->window) {
        int32_t w = ANativeWindow_getWidth(c->window), h = ANativeWindow_getHeight(c->window);
        if (w != c->lastW || h != c->lastH) {
          c->lastW = w; c->lastH = h;
          if (c->cb.onNativeWindowResized) c->cb.onNativeWindowResized(a, c->window);
        }
      }
      if (old) ANativeWindow_release(old);
      break;
    }
    case NS_REDRAW: if (c->window && c->cb.onNativeWindowRedrawNeeded) c->cb.onNativeWindowRedrawNeeded(a, c->window); break;
    case NS_DESTROYED:
      if (c->window && c->cb.onNativeWindowDestroyed) c->cb.onNativeWindowDestroyed(a, c->window);
      set_surface(c, env, 0);
      break;
  }
}
EXPORT void a2w_na_input(JNIEnv *env, jobject thiz, jint handle, jint what, jint queue) {
  (void)thiz;
  NativeCode *c = J2P(NativeCode *, handle);
  if (!c) return;
  c->a.env = env;
  if (what == 0 && c->cb.onInputQueueCreated) c->cb.onInputQueueCreated(&c->a, J2P(AInputQueue *, queue));
  if (what == 1 && c->cb.onInputQueueDestroyed) c->cb.onInputQueueDestroyed(&c->a, J2P(AInputQueue *, queue));
}
EXPORT void a2w_na_rect(JNIEnv *env, jobject thiz, jint handle, jint x, jint y, jint w, jint h) {
  (void)thiz;
  NativeCode *c = J2P(NativeCode *, handle);
  if (!c || !c->cb.onContentRectChanged) return;
  c->a.env = env;
  ARect r = { x, y, x + w, y + h };
  c->cb.onContentRectChanged(&c->a, &r);
}
static void activity_work(ANativeActivity *a, int cmd, int x, int y) {
  if (!a || !bridge) return;
  (*jenv)->CallStaticVoidMethod(jenv, bridge, m_activity, a->clazz, cmd, x, y);
  jcheck(jenv);
}
EXPORT void ANativeActivity_finish(ANativeActivity *a) { activity_work(a, 0, 0, 0); }
EXPORT void ANativeActivity_setWindowFlags(ANativeActivity *a, uint32_t add, uint32_t remove) { activity_work(a, 1, (int)add, (int)remove); }
EXPORT void ANativeActivity_setWindowFormat(ANativeActivity *a, int32_t format) { activity_work(a, 2, format, 0); }
EXPORT void ANativeActivity_showSoftInput(ANativeActivity *a, uint32_t flags) { activity_work(a, 3, (int)flags, 0); }
EXPORT void ANativeActivity_hideSoftInput(ANativeActivity *a, uint32_t flags) { activity_work(a, 4, (int)flags, 0); }

// ---------------------------------------------------------------------------------------------------- sensors
struct ASensor { int type, handle, minDelay, fifoMax, fifoRes, mode, wake; float resolution, range, power; char *name, *vendor, *stype; };
struct ASensorManager { int n; ASensor *s; ASensorRef *list; };
struct ASensorEventQueue { int vfd; ALooper *looper; ASensorEvent *ev; int len, cap; };
static int sensors_pending(SQ *q) { return q && q->len > 0; }
static ASensorManager *sensor_mgr;
static char *dup_elem(JNIEnv *e, jobjectArray a, jsize i) {
  jstring s = (jstring)(*e)->GetObjectArrayElement(e, a, i);
  char *r = jstrdup(e, s);
  if (s) (*e)->DeleteLocalRef(e, s);
  return r ? r : strdup("");
}
EXPORT ASensorManager *ASensorManager_getInstance(void) {
  if (sensor_mgr) return sensor_mgr;
  ASensorManager *m = calloc(1, sizeof *m);
  JNIEnv *e = jenv;
  if (bridge) {
    jintArray ia = (jintArray)(*e)->CallStaticObjectMethod(e, bridge, m_sensors, 0, 0, 0);
    jcheck(e);
    jfloatArray fa = (jfloatArray)(*e)->CallStaticObjectMethod(e, bridge, m_sensorFloats, 0, 0, 0);
    jcheck(e);
    jobjectArray sa = (jobjectArray)(*e)->CallStaticObjectMethod(e, bridge, m_sensorNames, 0, 0, 0);
    jcheck(e);
    int n = ia ? (*e)->GetArrayLength(e, ia) / 6 : 0;
    if (fa && (*e)->GetArrayLength(e, fa) < 3 * n) n = 0;
    if (sa && (*e)->GetArrayLength(e, sa) < 3 * n) n = 0;
    if (n > 0) {
      int *iv = malloc(6 * n * sizeof(int));
      float *fv = malloc(3 * n * sizeof(float));
      m->s = calloc(n, sizeof(ASensor));
      m->list = calloc(n + 1, sizeof(ASensorRef));
      if (iv && fv && m->s && m->list) {
        (*e)->GetIntArrayRegion(e, ia, 0, 6 * n, iv);
        (*e)->GetFloatArrayRegion(e, fa, 0, 3 * n, fv);
        for (int i = 0; i < n; i++) {
          ASensor *s = &m->s[i];
          s->type = iv[6 * i]; s->minDelay = iv[6 * i + 1]; s->fifoMax = iv[6 * i + 2]; s->fifoRes = iv[6 * i + 3];
          s->mode = iv[6 * i + 4]; s->wake = iv[6 * i + 5]; s->handle = i + 1;
          s->resolution = fv[3 * i]; s->range = fv[3 * i + 1]; s->power = fv[3 * i + 2];
          s->name = dup_elem(e, sa, 3 * i); s->vendor = dup_elem(e, sa, 3 * i + 1); s->stype = dup_elem(e, sa, 3 * i + 2);
          m->list[i] = s;
        }
        m->n = n;
      }
      free(iv);
      free(fv);
    }
    if (ia) (*e)->DeleteLocalRef(e, ia);
    if (fa) (*e)->DeleteLocalRef(e, fa);
    if (sa) (*e)->DeleteLocalRef(e, sa);
  }
  if (!m->list) m->list = calloc(1, sizeof(ASensorRef));
  lock();
  if (!sensor_mgr) sensor_mgr = m;   /* (another thread may have made it meanwhile: that one stays) */
  unlock();
  return sensor_mgr;
}
EXPORT ASensorManager *ASensorManager_getInstanceForPackage(const char *pkg) { (void)pkg; return ASensorManager_getInstance(); }
EXPORT int ASensorManager_getSensorList(ASensorManager *m, ASensorList *list) {
  if (!m) return 0;
  if (list) *list = m->list;
  return m->n;
}
EXPORT ssize_t ASensorManager_getDynamicSensorList(ASensorManager *m, ASensorList *list) { (void)m; if (list) *list = 0; return 0; }
EXPORT ASensor const *ASensorManager_getDefaultSensor(ASensorManager *m, int type) {
  if (!m) return 0;
  for (int i = 0; i < m->n; i++) if (m->s[i].type == type) return &m->s[i];
  return 0;
}
EXPORT ASensor const *ASensorManager_getDefaultSensorEx(ASensorManager *m, int type, bool wakeUp) {
  if (!m) return 0;
  for (int i = 0; i < m->n; i++) if (m->s[i].type == type && (m->s[i].wake != 0) == wakeUp) return &m->s[i];
  return 0;
}
EXPORT ASensorEventQueue *ASensorManager_createEventQueue(ASensorManager *m, ALooper *l, int ident, ALooper_callbackFunc cb, void *data) {
  if (!m || !l) return 0;
  SQ *q = calloc(1, sizeof *q);
  lock();
  q->vfd = vfd_new(VK_SENSORS, q, 0);
  unlock();
  if (q->vfd < 0) { free(q); return 0; }
  q->looper = l;
  ALooper_addFd(l, q->vfd, ident, ALOOPER_EVENT_INPUT, cb, data);
  return q;
}
static int sensor_enable(SQ *q, ASensor const *s, int periodUs, int on) {
  if (!q || !s || !bridge) return -EINVAL;
  jboolean ok = (*jenv)->CallStaticBooleanMethod(jenv, bridge, m_sensorEnable, P2J(q), s->type, periodUs, (jboolean)on);
  return jcheck(jenv) || !ok ? -EINVAL : 0;
}
EXPORT int ASensorManager_destroyEventQueue(ASensorManager *m, ASensorEventQueue *q) {
  if (!m || !q) return -EINVAL;
  for (int i = 0; i < m->n; i++) sensor_enable(q, &m->s[i], 0, 0);
  if (q->looper) ALooper_removeFd(q->looper, q->vfd);
  lock();
  VFd *v = vfd(q->vfd);
  if (v) { v->kind = VK_FREE; v->obj = 0; }
  loopers_forget_fd(q->vfd);
  unlock();
  free(q->ev);
  free(q);
  return 0;
}
EXPORT int ASensorManager_createSharedMemoryDirectChannel(ASensorManager *m, int fd, size_t size) { (void)m; (void)fd; (void)size; return -EINVAL; }
EXPORT int ASensorManager_createHardwareBufferDirectChannel(ASensorManager *m, const void *b, size_t size) { (void)m; (void)b; (void)size; return -EINVAL; }
EXPORT void ASensorManager_destroyDirectChannel(ASensorManager *m, int channelId) { (void)m; (void)channelId; }
EXPORT int ASensorManager_configureDirectReport(ASensorManager *m, ASensor const *s, int channelId, int rate) { (void)m; (void)s; (void)channelId; (void)rate; return -EINVAL; }
EXPORT int ASensorEventQueue_registerSensor(ASensorEventQueue *q, ASensor const *s, int32_t periodUs, int64_t latencyUs) {
  (void)latencyUs;
  return sensor_enable(q, s, periodUs >= 0 ? periodUs : 200000, 1);
}
EXPORT int ASensorEventQueue_enableSensor(ASensorEventQueue *q, ASensor const *s) { return sensor_enable(q, s, 200000, 1); }   /* SENSOR_DELAY_NORMAL */
EXPORT int ASensorEventQueue_disableSensor(ASensorEventQueue *q, ASensor const *s) { return sensor_enable(q, s, 0, 0); }
EXPORT int ASensorEventQueue_setEventRate(ASensorEventQueue *q, ASensor const *s, int32_t usec) { return usec < 0 ? -EINVAL : sensor_enable(q, s, usec, 1); }
EXPORT int ASensorEventQueue_hasEvents(ASensorEventQueue *q) {
  if (!q) return -EINVAL;
  lock();
  int r = q->len > 0;
  unlock();
  return r;
}
EXPORT ssize_t ASensorEventQueue_getEvents(ASensorEventQueue *q, ASensorEvent *events, size_t count) {
  if (!q || !events) return -EINVAL;
  lock();
  int n = (size_t)q->len < count ? q->len : (int)count;
  memcpy(events, q->ev, n * sizeof(ASensorEvent));
  memmove(q->ev, q->ev + n, (q->len - n) * sizeof(ASensorEvent));
  q->len -= n;
  unlock();
  return n;
}
EXPORT int ASensorEventQueue_requestAdditionalInfoEvents(ASensorEventQueue *q, bool enable) { (void)enable; return q ? 0 : -EINVAL; }
/** Java: a sensor's event for a queue: type, timestamp (2), accuracy, n, n values (float bits) */
EXPORT void a2w_sensor_push(JNIEnv *env, jclass cls, jint qp, jintArray data) {
  (void)cls;
  SQ *q = J2P(SQ *, qp);
  if (!q || !data) return;
  int d[24] = {0};
  jsize n = (*env)->GetArrayLength(env, data);
  (*env)->GetIntArrayRegion(env, data, 0, n < 24 ? n : 24, d);
  if (n < 5) return;
  ASensorEvent ev;
  memset(&ev, 0, sizeof ev);
  ev.version = sizeof(ASensorEvent);
  ev.type = d[0];
  ASensorManager *m = sensor_mgr;
  for (int i = 0; m && i < m->n; i++) if (m->s[i].type == d[0]) { ev.sensor = m->s[i].handle; break; }
  ev.timestamp = i64(d + 1);
  int nv = d[4];
  for (int i = 0; i < nv && i < 16 && 5 + i < n && 5 + i < 24; i++) ev.data[i] = fbits(d[5 + i]);
  if (d[0] == ASENSOR_TYPE_ACCELEROMETER || d[0] == ASENSOR_TYPE_MAGNETIC_FIELD || d[0] == 3 /* orientation */ || d[0] == ASENSOR_TYPE_GYROSCOPE)
    ev.vector.status = (int8_t)d[3];
  if (d[0] == ASENSOR_TYPE_STEP_COUNTER) ev.u64.step_counter = (uint64_t)ev.data[0];
  lock();
  if (q->len == q->cap) {
    if (q->cap >= 512) { memmove(q->ev, q->ev + 1, (q->len - 1) * sizeof(ASensorEvent)); q->len--; }   /* the oldest goes */
    else {
      int cap = q->cap ? q->cap * 2 : 16;
      ASensorEvent *b = realloc(q->ev, cap * sizeof(ASensorEvent));
      if (!b) { unlock(); return; }
      q->ev = b;
      q->cap = cap;
    }
  }
  q->ev[q->len++] = ev;
  changed();
  unlock();
}
EXPORT const char *ASensor_getName(ASensor const *s) { return s ? s->name : 0; }
EXPORT const char *ASensor_getVendor(ASensor const *s) { return s ? s->vendor : 0; }
EXPORT int ASensor_getType(ASensor const *s) { return s ? s->type : ASENSOR_TYPE_INVALID; }
EXPORT float ASensor_getResolution(ASensor const *s) { return s ? s->resolution : 0; }
EXPORT int ASensor_getMinDelay(ASensor const *s) { return s ? s->minDelay : 0; }
EXPORT int ASensor_getFifoMaxEventCount(ASensor const *s) { return s ? s->fifoMax : 0; }
EXPORT int ASensor_getFifoReservedEventCount(ASensor const *s) { return s ? s->fifoRes : 0; }
EXPORT const char *ASensor_getStringType(ASensor const *s) { return s ? s->stype : 0; }
EXPORT int ASensor_getReportingMode(ASensor const *s) { return s ? s->mode : AREPORTING_MODE_INVALID; }
EXPORT bool ASensor_isWakeUpSensor(ASensor const *s) { return s && s->wake; }
EXPORT bool ASensor_isDirectChannelTypeSupported(ASensor const *s, int channelType) { (void)s; (void)channelType; return false; }
EXPORT int ASensor_getHighestDirectReportRateLevel(ASensor const *s) { (void)s; return 0; }
EXPORT int ASensor_getHandle(ASensor const *s) { return s ? s->handle : -1; }

// ---------------------------------------------------------------------------------------------------- trace
EXPORT bool ATrace_isEnabled(void) { return false; }
EXPORT void ATrace_beginSection(const char *name) { (void)name; }
EXPORT void ATrace_endSection(void) {}
EXPORT void ATrace_beginAsyncSection(const char *name, int32_t cookie) { (void)name; (void)cookie; }
EXPORT void ATrace_endAsyncSection(const char *name, int32_t cookie) { (void)name; (void)cookie; }
EXPORT void ATrace_setCounter(const char *name, int64_t value) { (void)name; (void)value; }

// this library's own start: its thread-local looper key (before any thread asks for a looper)
__attribute__((constructor)) static void init(void) {
  if (!looper_key_made) { pthread_key_create(&looper_key, 0); looper_key_made = 1; }
}

_Static_assert(sizeof(ASensorEvent) == 104, "ASensorEvent is 104 bytes on ARM and AArch64");
#ifdef __LP64__
_Static_assert(sizeof(ANativeWindow_Buffer) == 48, "ANativeWindow_Buffer is 48 bytes on AArch64");
_Static_assert(sizeof(ANativeActivity) == 80, "ANativeActivity is 80 bytes on AArch64");
_Static_assert(sizeof(ANativeActivityCallbacks) == 128, "16 callbacks");
#else
_Static_assert(sizeof(ANativeWindow_Buffer) == 44, "ANativeWindow_Buffer is 44 bytes on 32-bit ARM");
_Static_assert(sizeof(ANativeActivity) == 40, "ANativeActivity is 40 bytes on 32-bit ARM");
_Static_assert(sizeof(ANativeActivityCallbacks) == 64, "16 callbacks");
#endif

#include "audio.c"
#include "camera.c"
#include "media.c"

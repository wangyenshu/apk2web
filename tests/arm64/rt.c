// Runtime test for the apk2web emulator's host libc, for both ABIs (built as ARMv7 soft-float and as AArch64 code):
// formatted output and input, string conversions, math with floating-point arguments, qsort/bsearch callbacks,
// setjmp/longjmp, threads (mutexes, condition variables, thread-specific data, ELF TLS), time structures, files and
// struct stat, mmap, zlib streams, the dynamic linker's dladdr/dlsym/dl_iterate_phdr, signals and variadic functions.
// The declarations follow bionic's headers for the target (long and pointers are 64-bit for __LP64__). rt_main()
// returns the report: one PASS or FAIL line per check.
#include <stdint.h>
#include <stddef.h>
#include <stdarg.h>

typedef long ssize_t;
typedef long off_t;
typedef long time_t;
struct timespec { time_t tv_sec; long tv_nsec; };
struct timeval { time_t tv_sec; long tv_usec; };
struct tm { int tm_sec, tm_min, tm_hour, tm_mday, tm_mon, tm_year, tm_wday, tm_yday, tm_isdst; long tm_gmtoff; const char *tm_zone; };
#ifdef __LP64__
struct stat { unsigned long long st_dev; unsigned long long st_ino; unsigned st_mode, st_nlink, st_uid, st_gid; unsigned long long st_rdev, pad1;
  long long st_size; int st_blksize, pad2; long long st_blocks; struct timespec st_atim, st_mtim, st_ctim; unsigned u4, u5; };
typedef long jmp_buf[32];
typedef struct { int32_t p[10]; } pthread_mutex_t;
typedef struct { int32_t p[12]; } pthread_cond_t;
struct sigaction { int sa_flags; void (*sa_handler)(int); unsigned long sa_mask; void (*sa_restorer)(void); };
#else
struct stat { unsigned long long st_dev; unsigned char pad0[4]; unsigned long st_ino_lo; unsigned st_mode, st_nlink, st_uid, st_gid;
  unsigned long long st_rdev; unsigned char pad3[4]; long long st_size; unsigned long st_blksize; unsigned long long st_blocks;
  struct timespec st_atim, st_mtim, st_ctim; unsigned long long st_ino; };
typedef long jmp_buf[64];
typedef struct { int32_t p[1]; } pthread_mutex_t;
typedef struct { int32_t p[1]; } pthread_cond_t;
struct sigaction { void (*sa_handler)(int); unsigned long sa_mask; int sa_flags; void (*sa_restorer)(void); };
#endif
typedef long pthread_t;
typedef int pthread_key_t;
typedef struct { void *base; size_t len; } iovec_t;
typedef struct {
  const unsigned char *next_in; unsigned avail_in; unsigned long total_in;
  unsigned char *next_out; unsigned avail_out; unsigned long total_out;
  const char *msg; void *state; void *zalloc, *zfree, *opaque; int data_type; unsigned long adler, reserved;
} z_stream;
typedef struct { const char *dli_fname; void *dli_fbase; const char *dli_sname; void *dli_saddr; } Dl_info;
struct dl_phdr_info { uintptr_t dlpi_addr; const char *dlpi_name; const void *dlpi_phdr; uint16_t dlpi_phnum; };
typedef struct { long quot, rem; } ldiv_t;
typedef struct { int quot, rem; } div_t;

int snprintf(char *, size_t, const char *, ...);
int vsnprintf(char *, size_t, const char *, va_list);
int sscanf(const char *, const char *, ...);
int vsscanf(const char *, const char *, va_list);
long strtol(const char *, char **, int);
unsigned long strtoul(const char *, char **, int);
long long strtoll(const char *, char **, int);
double strtod(const char *, char **);
float strtof(const char *, char **);
long atol(const char *);
size_t strlen(const char *);
int strcmp(const char *, const char *);
int memcmp(const void *, const void *, size_t);
void *memset(void *, int, size_t);
void *memcpy(void *, const void *, size_t);
char *strtok_r(char *, const char *, char **);
void *malloc(size_t);
void free(void *);
int posix_memalign(void **, size_t, size_t);
double sin(double), cos(double), pow(double, double), atan2(double, double), ldexp(double, int), frexp(double, int *);
double modf(double, double *), fmod(double, double), sqrt(double), floor(double), hypot(double, double);
float sinf(float), powf(float, float), atan2f(float, float), ldexpf(float, int), frexpf(float, int *), sqrtf(float);
long lround(double); long long llround(double); long lrintf(float);
void sincos(double, double *, double *);
ldiv_t ldiv(long, long);
div_t div(int, int);
long labs(long);
void qsort(void *, size_t, size_t, int (*)(const void *, const void *));
void *bsearch(const void *, const void *, size_t, size_t, int (*)(const void *, const void *));
int setjmp(jmp_buf);
__attribute__((noreturn)) void longjmp(jmp_buf, int);
int pthread_create(pthread_t *, const void *, void *(*)(void *), void *);
int pthread_join(pthread_t, void **);
int pthread_mutex_lock(pthread_mutex_t *), pthread_mutex_unlock(pthread_mutex_t *);
int pthread_cond_wait(pthread_cond_t *, pthread_mutex_t *), pthread_cond_signal(pthread_cond_t *);
int pthread_key_create(pthread_key_t *, void (*)(void *));
int pthread_setspecific(pthread_key_t, const void *);
void *pthread_getspecific(pthread_key_t);
int pthread_attr_init(void *), pthread_attr_setstacksize(void *, size_t), pthread_attr_getstacksize(const void *, size_t *);
time_t time(time_t *);
int clock_gettime(int, struct timespec *);
int gettimeofday(struct timeval *, void *);
struct tm *gmtime_r(const time_t *, struct tm *);
struct tm *gmtime(const time_t *);
time_t timegm(struct tm *);
size_t strftime(char *, size_t, const char *, const struct tm *);
int open(const char *, int, ...);
int close(int);
ssize_t read(int, void *, size_t);
ssize_t write(int, const void *, size_t);
off_t lseek(int, off_t, int);
ssize_t pread(int, void *, size_t, off_t);
int fstat(int, struct stat *);
int stat(const char *, struct stat *);
ssize_t writev(int, const iovec_t *, int);
void *mmap(void *, size_t, int, int, int, off_t);
int munmap(void *, size_t);
int deflateInit_(z_stream *, int, const char *, int), deflate(z_stream *, int), deflateEnd(z_stream *);
int inflateInit_(z_stream *, const char *, int), inflate(z_stream *, int), inflateEnd(z_stream *);
int compress(unsigned char *, unsigned long *, const unsigned char *, unsigned long);
int uncompress(unsigned char *, unsigned long *, const unsigned char *, unsigned long);
unsigned long crc32(unsigned long, const unsigned char *, unsigned);
int dladdr(const void *, Dl_info *);
void *dlsym(void *, const char *);
void *dlopen(const char *, int);
int dl_iterate_phdr(int (*)(struct dl_phdr_info *, size_t, void *), void *);
int sigaction(int, const struct sigaction *, struct sigaction *);
int raise(int);
int *__errno(void);
size_t __strlen_chk(const char *, size_t);
void *__memcpy_chk(void *, const void *, size_t, size_t);
char *__strcpy_chk(char *, const char *, size_t);
char *__strcat_chk(char *, const char *, size_t);
int __vsnprintf_chk(char *, size_t, int, size_t, const char *, va_list);
int __snprintf_chk(char *, size_t, int, size_t, const char *, ...);
ssize_t __read_chk(int, void *, size_t, size_t);
int __open_2(const char *, int);
int __system_property_get(const char *, char *);
const void *__system_property_find(const char *);
int __system_property_read(const void *, char *, char *);
void arc4random_buf(void *, size_t);
uint32_t arc4random_uniform(uint32_t);
int getentropy(void *, size_t);
size_t malloc_usable_size(const void *);
int __android_log_buf_print(int, int, const char *, const char *, ...);
typedef unsigned long sigset_t;
int sigemptyset(sigset_t *), sigfillset(sigset_t *), sigaddset(sigset_t *, int), sigdelset(sigset_t *, int), sigismember(const sigset_t *, int);
long syscall(long, ...);
int getpid(void), gettid(void);
const char *dlerror(void);

static char out[8192];
static int pos, fails;
static void check(const char *what, int ok) {
  pos += snprintf(out + pos, sizeof out - pos, "%s %s\n", ok ? "PASS" : "FAIL", what);
  if (!ok) fails++;
}
static void checks(const char *what, const char *got, const char *want) {
  int ok = !strcmp(got, want);
  if (ok) check(what, 1);
  else { pos += snprintf(out + pos, sizeof out - pos, "FAIL %s: got [%s] want [%s]\n", what, got, want); fails++; }
}

// ---------------------------------------------------------------------------------------------------- formatting
static int my_format(char *buf, size_t n, const char *fmt, ...) {   // a guest variadic function passing a va_list on
  va_list ap;
  va_start(ap, fmt);
  int r = vsnprintf(buf, n, fmt, ap);
  va_end(ap);
  return r;
}
static long sum_ints(int count, ...) {   // va_arg in guest code
  va_list ap;
  va_start(ap, count);
  long s = 0;
  for (int i = 0; i < count; i++) s += va_arg(ap, long);
  va_end(ap);
  return s;
}
static double sum_mixed(int count, ...) {
  va_list ap;
  va_start(ap, count);
  double s = 0;
  for (int i = 0; i < count; i++) { s += va_arg(ap, int); s += va_arg(ap, double); }
  va_end(ap);
  return s;
}
static int my_scan(const char *in, const char *fmt, ...) {
  va_list ap;
  va_start(ap, fmt);
  int r = vsscanf(in, fmt, ap);
  va_end(ap);
  return r;
}
static void t_format(void) {
  char b[256];
  snprintf(b, sizeof b, "%d %u %x %ld %lu %lld %zu %c %s %5.2f %e %g", -5, 4000000000u, 0xbeef, (long)(sizeof(long) == 8 ? -1234567890130LL : -7),
           (unsigned long)-1, -9000000000LL, (size_t)77, 'q', "str", 3.14159, 1e-300, 0.5);
  checks("snprintf integers, longs, doubles", b, sizeof(long) == 8 ? "-5 4000000000 beef -1234567890130 18446744073709551615 -9000000000 77 q str  3.14 1.000000e-300 0.5"
                                                                  : "-5 4000000000 beef -7 4294967295 -9000000000 77 q str  3.14 1.000000e-300 0.5");
  snprintf(b, sizeof b, "%.3f|%.1f|%f|%f|%f|%f|%f|%f|%f|%f", 1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0);   // past V7 / the registers
  checks("snprintf with doubles on the stack", b, "1.000|2.0|3.000000|4.000000|5.000000|6.000000|7.000000|8.000000|9.000000|10.000000");
  snprintf(b, sizeof b, "%d %d %d %d %d %d %d %d %ld %s", 1, 2, 3, 4, 5, 6, 7, 8, 9L, "ten");
  checks("snprintf with integers on the stack", b, "1 2 3 4 5 6 7 8 9 ten");
  snprintf(b, sizeof b, "%p", (void *)0x1234);
  checks("%p", b, "0x1234");
  my_format(b, sizeof b, "[%s:%d:%.2f:%lld:%f]", "va", 42, 2.5, 1LL << 40, -0.125);
  checks("vsnprintf with a va_list from guest code", b, "[va:42:2.50:1099511627776:-0.125000]");
  check("va_arg of longs in guest code", sum_ints(10, 1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L) == 55);
  check("va_arg of ints and doubles in guest code", sum_mixed(5, 1, 0.5, 2, 0.25, 3, 0.125, 4, 1.0, 5, 2.0) == 18.875);
  long l = 0; double d = 0; int i = 0; char w[16]; unsigned long ul = 0; float f = 0;
  int n = sscanf("-1234567890 2.75 -17 word 4096 1.5", "%ld %lf %d %15s %lu %f", &l, &d, &i, w, &ul, &f);
  check("sscanf %ld %lf %d %s %lu %f", n == 6 && l == -1234567890L && d == 2.75 && i == -17 && !strcmp(w, "word") && ul == 4096 && f == 1.5f);
#ifdef __LP64__
  long big[2] = {0, 0x5555};
  n = sscanf("123456789012", "%ld", &big[0]);
  check("sscanf %ld at 64 bits", n == 1 && big[0] == 123456789012L && big[1] == 0x5555);
#endif
  long long ll = 0; short h = 0;
  n = my_scan("-77 31000 0x1f", "%lld %hd %x", &ll, &h, &i);
  check("vsscanf with a va_list", n == 3 && ll == -77 && h == 31000 && i == 31);
}

// ---------------------------------------------------------------------------------------------------- conversions
static void t_convert(void) {
  char *end;
  long v = strtol("  -1234567xyz", &end, 10);
  check("strtol and its end pointer", v == -1234567 && !strcmp(end, "xyz"));
  unsigned long u = strtoul("ffffffffff", &end, 16);
  check("strtoul (long's width)", sizeof(long) == 8 ? u == 0xffffffffffUL : u == 0xffffffffUL);
  check("strtoll", strtoll("-9223372036854775807", &end, 10) == -9223372036854775807LL && !*end);
  double d = strtod("6.25e3rest", &end);
  check("strtod and its end pointer", d == 6250.0 && !strcmp(end, "rest"));
  float f = strtof("0.375", &end);
  check("strtof", f == 0.375f && !*end);
  check("atol", atol("88") == 88);
  ldiv_t q = ldiv(-17, 5);
  check("ldiv (a structure result)", q.quot == -3 && q.rem == -2);
  div_t dq = div(17, 5);
  check("div", dq.quot == 3 && dq.rem == 2);
  check("labs", labs(-5) == 5);
  char s[] = "a,b,,c", *save = 0, *t1 = strtok_r(s, ",", &save), *t2 = strtok_r(0, ",", &save);
  check("strtok_r and its save pointer", t1 && t2 && !strcmp(t1, "a") && !strcmp(t2, "b"));
}

// ---------------------------------------------------------------------------------------------------- math
static int near(double a, double b) { double e = a - b; return e < 1e-12 && e > -1e-12; }
static void t_math(void) {
  check("sin, cos", near(sin(0.5), 0.479425538604203) && near(cos(0.5), 0.8775825618903728));
  check("pow, atan2 (two doubles)", near(pow(2.0, 0.5), 1.4142135623730951) && near(atan2(1.0, -1.0), 2.356194490192345));
  check("ldexp (double, int)", ldexp(0.75, 4) == 12.0);
  int e = 0;
  double m = frexp(48.0, &e);
  check("frexp (double, int *)", m == 0.75 && e == 6);
  double ip = 0, fr = modf(-3.25, &ip);
  check("modf", fr == -0.25 && ip == -3.0);
  check("fmod, hypot, sqrt, floor", fmod(7.5, 2.0) == 1.5 && hypot(3.0, 4.0) == 5.0 && sqrt(2.25) == 1.5 && floor(-0.5) == -1.0);
  check("sinf, powf, atan2f, sqrtf (floats)", sinf(0.0f) == 0.0f && powf(2.0f, 10.0f) == 1024.0f && atan2f(0.0f, 1.0f) == 0.0f && sqrtf(6.25f) == 2.5f);
  int fe = 0;
  check("ldexpf, frexpf", ldexpf(1.5f, 3) == 12.0f && frexpf(5.0f, &fe) == 0.625f && fe == 3);
  check("lround, llround, lrintf", lround(-2.5) == -3 && llround(1e15 + 0.5) == 1000000000000001LL && lrintf(3.0f) == 3);
  double s = 0, c = 0;
  sincos(0.0, &s, &c);
  check("sincos (results through pointers)", s == 0.0 && c == 1.0);
}

// ---------------------------------------------------------------------------------------------------- callbacks
static int cmp_long(const void *a, const void *b) { long x = *(const long *)a, y = *(const long *)b; return x < y ? -1 : x > y; }
static void t_callbacks(void) {
  long a[20];
  for (int i = 0; i < 20; i++) a[i] = (long)((i * 7919) % 20) * 1000000007L - 5;
  qsort(a, 20, sizeof a[0], cmp_long);
  int sorted = 1;
  for (int i = 1; i < 20; i++) if (a[i - 1] > a[i]) sorted = 0;
  check("qsort with a guest comparator", sorted);
  long key = a[13];
  long *hit = bsearch(&key, a, 20, sizeof a[0], cmp_long);
  check("bsearch", hit == &a[13]);
}

// ---------------------------------------------------------------------------------------------------- setjmp
static jmp_buf jb;
static int depth;
__attribute__((noinline)) static void deep(int n) { if (n == 0) longjmp(jb, 7); depth++; deep(n - 1); }
static void t_setjmp(void) {
  volatile int stage = 0;
  volatile double keep = 2.5;
  int r = setjmp(jb);
  if (!r) { stage = 1; deep(10); stage = 2; }
  check("setjmp/longjmp through nested calls", r == 7 && stage == 1 && depth == 10 && keep == 2.5);
}

// ---------------------------------------------------------------------------------------------------- threads
static pthread_mutex_t mu;
static pthread_cond_t cv;
static int ready, counter;
static pthread_key_t key;
// ELF TLS (AArch64: TLSDESC; ARM: __tls_get_addr with DTPMOD32/DTPOFF32, and an initial-exec variable, TPOFF32)
static __thread long tls_value = 5;
static __thread char tls_buf[16];
static int tls_target = 77;
static __thread const char *tls_str = "tls template";   // a relocated template: pointers into the library
static __thread int *tls_ptr = &tls_target;
static __thread int tls_ie __attribute__((tls_model("initial-exec"))) = 9;
#define TLS_OK(id) (tls_value == 5 + (id) && tls_buf[0] == 'a' + (id) && !strcmp(tls_str, "tls template") && *tls_ptr == 77 && tls_ie == 9 + (int)(id))
#define TLS_SET(id) (tls_value += (id), tls_buf[0] = (char)('a' + (id)), tls_ie += (int)(id))
#define TLS_MAIN_OK (tls_value == 5 && tls_buf[0] == 0 && !strcmp(tls_str, "tls template") && *tls_ptr == 77 && tls_ie == 9)
static void *worker(void *arg) {
  long id = (long)arg;
  pthread_setspecific(key, (void *)(id * 1000));
  (void)TLS_SET(id);
  for (int i = 0; i < 100; i++) { pthread_mutex_lock(&mu); counter++; pthread_mutex_unlock(&mu); }
  pthread_mutex_lock(&mu);
  ready++;
  pthread_cond_signal(&cv);
  pthread_mutex_unlock(&mu);
  long ok = (long)pthread_getspecific(key) == id * 1000 && TLS_OK(id);
  return (void *)(ok ? id + 100 : 0);
}
static void t_threads(void) {
  pthread_key_create(&key, 0);
  pthread_setspecific(key, (void *)0x5555);
  char attr[64];
  size_t ss = 0;
  pthread_attr_init(attr);
  pthread_attr_setstacksize(attr, 256 * 1024);
  pthread_attr_getstacksize(attr, &ss);
  check("pthread_attr stack size", ss == 256 * 1024);
  pthread_t t[3];
  for (long i = 0; i < 3; i++) pthread_create(&t[i], attr, worker, (void *)(i + 1));
  pthread_mutex_lock(&mu);
  while (ready < 3) pthread_cond_wait(&cv, &mu);
  pthread_mutex_unlock(&mu);
  long sum = 0;
  for (int i = 0; i < 3; i++) { void *r = 0; pthread_join(t[i], &r); sum += (long)r; }
  check("threads: mutex, condition variable, join results", counter == 300 && sum == 306);
  check("thread-specific data and ELF TLS per thread", (long)pthread_getspecific(key) == 0x5555 && TLS_MAIN_OK);
  long all = 0;   // threads that come and go (their stacks are reused)
  for (long i = 0; i < 40; i++) { pthread_t w; void *r = 0; pthread_create(&w, 0, worker, (void *)1); pthread_join(w, &r); all += (long)r; }
  check("40 threads created and joined in turn", all == 40 * 101);
}

// ---------------------------------------------------------------------------------------------------- time
static void t_time(void) {
  time_t now = 0;
  time_t r = time(&now);
  check("time (time_t through a pointer)", r > 1600000000 && now == r);
  struct timespec ts = {0, 0};
  clock_gettime(0, &ts);
  check("clock_gettime", ts.tv_sec >= r - 1 && ts.tv_nsec >= 0 && ts.tv_nsec < 1000000000);
  struct timeval tv = {0, 0};
  gettimeofday(&tv, 0);
  check("gettimeofday", tv.tv_sec >= r - 1 && tv.tv_usec >= 0 && tv.tv_usec < 1000000);
  time_t when = 1700000000;
  struct tm tm;
  memset(&tm, 0x55, sizeof tm);
  gmtime_r(&when, &tm);
  check("gmtime_r (struct tm)", tm.tm_year == 123 && tm.tm_mon == 10 && tm.tm_mday == 14 && tm.tm_hour == 22 && tm.tm_min == 13 && tm.tm_gmtoff == 0);
  struct tm *g = gmtime(&when);
  check("gmtime", g && g->tm_yday == tm.tm_yday && g->tm_sec == 20);
  check("timegm", timegm(&tm) == when);
  char b[64];
  strftime(b, sizeof b, "%Y-%m-%d %H:%M:%S", &tm);
  checks("strftime", b, "2023-11-14 22:13:20");
}

// ---------------------------------------------------------------------------------------------------- files, memory
static void t_files(void) {
  int fd = open("/tmp/rt-test.bin", 0102 | 01000, 0644);   // O_RDWR | O_CREAT | O_TRUNC
  check("open", fd >= 0);
  const char msg[] = "0123456789abcdef";
  iovec_t iov[2] = {{(void *)msg, 10}, {(void *)(msg + 10), 6}};
  check("writev (struct iovec)", writev(fd, iov, 2) == 16);
  check("lseek (off_t)", lseek(fd, -6, 2) == 10);
  char b[8] = {0};
  check("read", read(fd, b, 6) == 6 && !memcmp(b, "abcdef", 6));
  check("pread", pread(fd, b, 4, 3) == 4 && !memcmp(b, "3456", 4));
  struct stat st;
  memset(&st, 0, sizeof st);
  check("fstat (struct stat)", fstat(fd, &st) == 0 && st.st_size == 16 && (st.st_mode & 0170000) == 0100000 && st.st_mtim.tv_sec > 1600000000);
  close(fd);
  check("stat", stat("/tmp/rt-test.bin", &st) == 0 && st.st_size == 16);
  check("errno after a failed stat (ENOENT)", stat("/tmp/no-such-file", &st) == -1 && *__errno() == 2);
  unsigned char *m = mmap(0, 65536, 3, 0x22, -1, 0);
  check("mmap anonymous", m != (void *)-1 && m[100] == 0);
  m[65535] = 1;
  munmap(m, 65536);
  void *p = 0;
  check("posix_memalign (pointer result)", posix_memalign(&p, 64, 100) == 0 && p && ((uintptr_t)p & 63) == 0);
  free(p);
}

// ---------------------------------------------------------------------------------------------------- zlib
static void t_zlib(void) {
  static unsigned char src[4000], comp[4200], back[4000];
  for (int i = 0; i < 4000; i++) src[i] = (unsigned char)("zlib test data "[i % 15] + (i / 1000));
  unsigned long clen = sizeof comp, blen = sizeof back;
  check("compress (unsigned long *)", compress(comp, &clen, src, 4000) == 0 && clen < 400);
  check("uncompress", uncompress(back, &blen, comp, clen) == 0 && blen == 4000 && !memcmp(back, src, 4000));
  z_stream z;
  memset(&z, 0, sizeof z);
  check("deflateInit_ (z_stream)", deflateInit_(&z, 6, "1.2.13", sizeof z) == 0);
  z.next_in = src; z.avail_in = 4000; z.next_out = comp; z.avail_out = sizeof comp;
  int r = deflate(&z, 4);   // Z_FINISH
  check("deflate streams through z_stream", r == 1 && z.total_in == 4000 && z.total_out == sizeof comp - z.avail_out && z.next_out == comp + z.total_out);
  unsigned long dlen = z.total_out;
  check("deflateEnd", deflateEnd(&z) == 0);
  memset(&z, 0, sizeof z);
  memset(back, 0, sizeof back);
  check("inflateInit_", inflateInit_(&z, "1.2.13", sizeof z) == 0);
  z.next_in = comp; z.avail_in = (unsigned)dlen;
  int chunks = 0;
  do { z.next_out = back + z.total_out; z.avail_out = 1000; r = inflate(&z, 0); chunks++; } while (r == 0);
  check("inflate in chunks", r == 1 && chunks >= 4 && chunks <= 5 && z.total_out == 4000 && !memcmp(back, src, 4000) && z.adler != 0);
  inflateEnd(&z);
  check("crc32 (unsigned long)", crc32(0, (const unsigned char *)"123456789", 9) == 0xCBF43926UL);
}

// ---------------------------------------------------------------------------------------------------- dynamic linker
static int phdr_libs, phdr_found_self;
static int phdr_cb(struct dl_phdr_info *info, size_t size, void *data) {
  phdr_libs++;
  if ((uintptr_t)data >= info->dlpi_addr && info->dlpi_phnum > 0 && size >= 4 * sizeof(void *)) {
    const unsigned char *ph = info->dlpi_phdr;
    for (int i = 0; i < info->dlpi_phnum; i++) {
      unsigned type = *(const unsigned *)(ph + i * (sizeof(void *) == 8 ? 56 : 32));
      if (type == 1) phdr_found_self = 1;   // PT_LOAD
    }
  }
  return 0;
}
int rt_exported(int x) { return x * 3; }
// data relocations: relative ones (RELR when packed) and symbolic ones (APS2 when packed)
static const char *const words[] = {"w0", "w1", "w2", "w3", "w4", "w5", "w6", "w7", "w8", "w9", "w10", "w11", "w12", "w13", "w14", "w15"};
size_t (*rt_imported[])(const char *) = {strlen, strlen, strlen, strlen, strlen, strlen};
int (*rt_local_fns[])(int) = {rt_exported, rt_exported, rt_exported, rt_exported};
static volatile int which = 2;
static void t_relocs(void) {
  int ok = 1;
  for (int i = 0; i < 16; i++) { char b[8]; snprintf(b, sizeof b, "w%d", i); ok &= !strcmp(words[i], b); }
  check("data relocations (relative, imported and exported symbols)", ok && rt_imported[which]("four") == 4 && rt_local_fns[which](2) == 6);
}
static void t_dl(void) {
  Dl_info info;
  memset(&info, 0, sizeof info);
  check("dladdr (Dl_info)", dladdr((void *)t_dl, &info) && info.dli_fname && info.dli_fbase && (uintptr_t)info.dli_fbase <= (uintptr_t)t_dl);
  void *self = dlopen(info.dli_fname, 0);
  int (*f)(int) = self ? (int (*)(int))dlsym(self, "rt_exported") : 0;
  check("dlopen + dlsym", f && f(5) == 15);
  check("dlsym of a platform function", dlsym(self, "strlen") != 0);
  dl_iterate_phdr(phdr_cb, (void *)t_dl);
  check("dl_iterate_phdr", phdr_libs >= 1 && phdr_found_self);
  // a library for the other ABI (an app trying each in turn): dlopen fails, the page goes on
  unsigned char other[64];
  memset(other, 0, sizeof other);
  memcpy(other, "\177ELF", 4);
  other[4] = sizeof(void *) == 8 ? 1 : 2;
  other[18] = sizeof(void *) == 8 ? 40 : 183;
  int fd = open("/tmp/rt-other.so", 0101 | 01000, 0644);
  write(fd, other, sizeof other);
  close(fd);
  check("dlopen of the other ABI's library fails with dlerror", dlopen("/tmp/rt-other.so", 0) == 0 && dlerror() != 0);
#ifdef __aarch64__
  unsigned long isar0;
  __asm__ volatile("mrs %0, id_aa64isar0_el1" : "=r"(isar0));
  check("ID_AA64ISAR0_EL1 reports AES/PMULL, SHA1, SHA2, CRC32 and atomics", isar0 == 0x211120);
#endif
}

// ---------------------------------------------------------------------------------------------------- signals
static volatile int got_signal;
static void on_signal(int sig) { got_signal = sig; }
static void t_sigsets(void) {
  sigset_t set = (sigset_t)0x5A5A5A5A;
  check("sigemptyset, sigaddset, sigismember, sigdelset", sigemptyset(&set) == 0 && set == 0 && sigaddset(&set, 10) == 0 && sigaddset(&set, 1) == 0
        && set == 0x201 && sigismember(&set, 10) == 1 && sigismember(&set, 11) == 0 && sigdelset(&set, 10) == 0 && set == 1
        && sigaddset(&set, 0) == -1 && sigfillset(&set) == 0 && sigismember(&set, 31) == 1);
#ifdef __aarch64__
  check("raw getpid and gettid system calls match getpid() and gettid()", syscall(172) == getpid() && syscall(178) == gettid());
#else
  check("raw getpid and gettid system calls match getpid() and gettid()", syscall(20) == getpid() && syscall(224) == gettid());
#endif
}
static void t_signals(void) {
  struct sigaction sa, old;
  memset(&sa, 0, sizeof sa);
  sa.sa_handler = on_signal;
  check("sigaction", sigaction(10, &sa, 0) == 0);
  memset(&old, 0, sizeof old);
  sigaction(10, 0, &old);
  check("sigaction reads back the handler", old.sa_handler == on_signal);
  raise(10);
  check("raise runs the handler", got_signal == 10);
}

// ---------------------------------------------------------------------------------------------------- faults
// a load from the null page in code outside the libraries (as a JIT's null check) runs the SIGSEGV handler, with the
// address and the instruction's pc in its siginfo and context; the handler moves the pc on and sets the result. An
// unknown instruction runs the SIGILL handler. A null-page load in a library's own code is no signal.
struct rt_siginfo { int signo, err, code;
#ifdef __aarch64__
  int pad;
#endif
  void *addr; };
static volatile int fault_sig;
static volatile unsigned long fault_addr, fault_pc;
static void on_fault(int sig, struct rt_siginfo *si, void *ucv) {
  unsigned char *uc = ucv;
#ifdef __aarch64__
  unsigned long *pc = (unsigned long *)(uc + 440), *x0 = (unsigned long *)(uc + 184);   // uc_mcontext: regs[0], pc
#else
  unsigned long *pc = (unsigned long *)(uc + 92), *x0 = (unsigned long *)(uc + 32);     // arm_pc, arm_r0
#endif
  fault_sig = sig; fault_addr = (unsigned long)si->addr; fault_pc = *pc;
  *pc += 4; *x0 = 42;
}
static void t_faults(void) {
  struct sigaction sa;
  memset(&sa, 0, sizeof sa);
  sa.sa_handler = (void (*)(int))on_fault;
  sa.sa_flags = 4;   // SA_SIGINFO
  sigaction(11, &sa, 0);
  sigaction(4, &sa, 0);
  unsigned *code = malloc(64);
#ifdef __aarch64__
  code[0] = 0xF9400000; code[1] = 0xD65F03C0;   // ldr x0, [x0]; ret
  code[2] = 0x00000000; code[3] = 0xD65F03C0;   // udf #0; ret
#else
  code[0] = 0xE5900000; code[1] = 0xE12FFF1E;   // ldr r0, [r0]; bx lr (ARM)
  code[2] = 0xEE000710; code[3] = 0xE12FFF1E;   // mcr p7 (no such coprocessor); bx lr
#endif
  long (*f)(long) = (long (*)(long))code;
  long r = f(8);
  check("SIGSEGV: a null-page load in generated code runs the handler (si_addr, the context's pc), which moves on",
        r == 42 && fault_sig == 11 && fault_addr == 8 && fault_pc == (unsigned long)code);
  fault_sig = 0;
  long (*g)(long) = (long (*)(long))(code + 2);
  r = g(0);
  check("SIGILL: an unknown instruction runs the handler", r == 42 && fault_sig == 4 && fault_pc == (unsigned long)(code + 2));
  fault_sig = 0;
  volatile int *np = (volatile int *)(long)16;
  int v = *np;
  (void)v;
  check("a null-page load in a library's own code raises no signal", fault_sig == 0);
  sa.sa_handler = 0;
  sa.sa_flags = 0;
  sigaction(11, &sa, 0);
  sigaction(4, &sa, 0);
  free(code);
}

// ---------------------------------------------------------------------------------------------------- fortify, properties
static int chk_format(char *buf, size_t n, const char *fmt, ...) {
  va_list ap;
  va_start(ap, fmt);
  int r = __vsnprintf_chk(buf, n, 0, n, fmt, ap);
  va_end(ap);
  return r;
}
static void t_fortify(void) {
  char b[64], c[64];
  check("__strlen_chk", __strlen_chk("fortified", sizeof "fortified") == 9);
  __strcpy_chk(b, "ab", sizeof b);
  __strcat_chk(b, "cd", sizeof b);
  __memcpy_chk(c, b, 5, sizeof c);
  check("__strcpy_chk, __strcat_chk, __memcpy_chk", !strcmp(c, "abcd"));
  chk_format(b, sizeof b, "%s-%d-%.1f", "x", 3, 0.5);
  checks("__vsnprintf_chk", b, "x-3-0.5");
  __snprintf_chk(b, sizeof b, 0, sizeof b, "%ld|%c", 12345678L, 'z');
  checks("__snprintf_chk", b, "12345678|z");
  int fd = __open_2("/tmp/rt-test.bin", 0);
  check("__open_2, __read_chk", fd >= 0 && __read_chk(fd, b, 4, sizeof b) == 4 && !memcmp(b, "0123", 4));
  close(fd);
  char v[92];
  int n = __system_property_get("ro.product.cpu.abi", v);
  checks("__system_property_get", v, sizeof(void *) == 8 ? "arm64-v8a" : "armeabi-v7a");
  check("__system_property_get's length, and an unset property", n == (int)strlen(v) && __system_property_get("no.such.property", v) == 0 && !v[0]);
  const void *pi = __system_property_find("ro.build.version.sdk");
  char name[96];
  unsigned char r1[300], r2[32];
  memset(r1, 0, sizeof r1);
  arc4random_buf(r1, sizeof r1);
  int nz = 0;
  for (int i = 0; i < 300; i++) nz += r1[i] != 0;
  uint32_t u = arc4random_uniform(10);
  check("arc4random_buf, arc4random_uniform, getentropy", nz > 250 && u < 10 && getentropy(r2, sizeof r2) == 0);
  void *m = malloc(100);
  check("malloc_usable_size", malloc_usable_size(m) >= 100);
  free(m);
  check("__android_log_buf_print", __android_log_buf_print(0, 4, "rt", "%s %ld", "log", 5L) == 0);
  check("__system_property_find and _read", pi && __system_property_read(pi, name, v) == 2 && !strcmp(name, "ro.build.version.sdk") && !strcmp(v, "29")
        && !__system_property_find("no.such.property"));
}

const char *rt_main(void) {
  pos = 0; fails = 0;
  t_format();
  t_convert();
  t_math();
  t_callbacks();
  t_setjmp();
  t_threads();
  t_time();
  t_files();
  t_zlib();
  t_dl();
  t_relocs();
  t_sigsets();
  t_signals();
  t_faults();
  t_fortify();
  pos += snprintf(out + pos, sizeof out - pos, "%d failed\n", fails);
  return out;
}

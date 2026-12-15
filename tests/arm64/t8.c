// AArch64 conformance test for the apk2web emulator: integer, floating-point and Advanced SIMD code as compilers emit
// it, through the ACLE and NEON intrinsics, and in inline assembly for the instructions compilers rarely choose
// (atomics, CRC32, crypto, system registers, edge cases of the floating-point rules). run_all() writes result words;
// the same code runs under qemu-aarch64 (t8_qemu.c) to produce the reference output. Every test is preceded by a
// marker word 0x7E580000|id.
#include <stdint.h>
#include <arm_acle.h>
#include <arm_neon.h>

#define NOINLINE __attribute__((noinline))
static uint32_t *OUT;
static int NOUT;
static void put(uint32_t v) { OUT[NOUT++] = v; }
static void put64(uint64_t v) { put((uint32_t)v); put((uint32_t)(v >> 32)); }
static void putf(float f) { uint32_t u; __builtin_memcpy(&u, &f, 4); put(u); }
static void putd(double d) { uint64_t u; __builtin_memcpy(&u, &d, 8); put64(u); }
static void putv(const void *p, int n) { const uint8_t *b = p; for (int i = 0; i < n; i += 4) { uint32_t w; __builtin_memcpy(&w, b + i, 4); put(w); } }
static void mark(int id) { put(0x7E580000u | (uint32_t)id); }
static float fbits(uint32_t u) { float f; __builtin_memcpy(&f, &u, 4); return f; }
static double dbits(uint64_t u) { double d; __builtin_memcpy(&d, &u, 8); return d; }

static uint64_t seed = 0x123456789ABCDEFull;
static uint64_t rnd(void) { seed ^= seed << 13; seed ^= seed >> 7; seed ^= seed << 17; return seed; }
static float rndf(void) { return (float)(int32_t)(rnd() % 20001 - 10000) / 97.0f; }

static uint8_t B8[256], C8[256];
static int16_t S16[128], T16[128];
static int32_t I32[64], J32[64];
static int64_t L64[64], M64[64];
static float F[64], G[64];
static double D[64], E[64];

static void fill(void) {
  for (int i = 0; i < 256; i++) { B8[i] = (uint8_t)rnd(); C8[i] = (uint8_t)rnd(); }
  for (int i = 0; i < 128; i++) { S16[i] = (int16_t)rnd(); T16[i] = (int16_t)rnd(); }
  for (int i = 0; i < 64; i++) {
    I32[i] = (int32_t)rnd(); J32[i] = (int32_t)rnd(); L64[i] = (int64_t)rnd(); M64[i] = (int64_t)rnd();
    F[i] = rndf(); G[i] = rndf();
    D[i] = (double)rndf() * 3.25 + (double)(int32_t)rnd() / 1e6; E[i] = (double)(int64_t)rnd() / 1e12;
  }
  I32[5] = 0; J32[7] = -1; I32[9] = INT32_MIN; L64[3] = INT64_MIN; M64[3] = -1; L64[4] = 0; M64[5] = 0;
}

// special floating-point values (bits)
static const uint32_t FS[] = {0x00000000, 0x80000000, 0x3F800000, 0xBF800000, 0x7F800000, 0xFF800000, 0x7FC00000, 0xFFC00001,
  0x7F800001, 0xFF812345, 0x00000001, 0x807FFFFF, 0x00800000, 0x7F7FFFFF, 0x4F000000, 0xCF000000, 0x4F800000, 0x5F000000,
  0x3F000000, 0x3FC00000, 0x40200000, 0xC0200000, 0x3EAAAAAB, 0x4B800001, 0x33800000, 0x40490FDB};
static const uint64_t DS[] = {0, 0x8000000000000000ull, 0x3FF0000000000000ull, 0x7FF0000000000000ull, 0xFFF0000000000000ull,
  0x7FF8000000000000ull, 0xFFF8000000000123ull, 0x7FF0000000000001ull, 0x0000000000000001ull, 0x000FFFFFFFFFFFFFull,
  0x7FEFFFFFFFFFFFFFull, 0x43E0000000000000ull, 0xC3E0000000000000ull, 0x41DFFFFFFFC00000ull, 0x3FE0000000000000ull,
  0x3FF8000000000000ull, 0x4004000000000000ull, 0xC004000000000000ull, 0x3FB999999999999Aull, 0x47EFFFFFE0000000ull,
  0x36A0000000000000ull, 0x400921FB54442D18ull};
#define NFS (int)(sizeof FS / sizeof FS[0])
#define NDS (int)(sizeof DS / sizeof DS[0])

// --------------------------------------------------------------------------- integer code
NOINLINE static void t_int64(void) {
  uint64_t h = 0;
  for (int i = 0; i < 64; i++) {
    uint64_t a = (uint64_t)L64[i], b = (uint64_t)M64[i];
    int64_t sa = L64[i], sb = M64[i];
    put64(a + b); put64(a - b); put64(a * b); put64(b ? a / b : 0); put64(sb && !(sa == INT64_MIN && sb == -1) ? (uint64_t)(sa / sb) : 0);
    put64(b ? a % b : 0); put64(a << (i % 64)); put64(a >> (i % 64)); put64((uint64_t)(sa >> (i % 64)));
    put64((a >> (i % 64)) | (a << ((64 - i % 64) % 64)));
    put64((uint64_t)(((unsigned __int128)a * b) >> 64)); put64((uint64_t)(((__int128)sa * sb) >> 64));
    put64((uint64_t)__builtin_clzll(a | 1) + ((uint64_t)__builtin_ctzll(b | 0x8000000000000000ull) << 8) + ((uint64_t)__builtin_popcountll(a) << 16));
    put64(__builtin_bitreverse64(a)); put64(__builtin_bswap64(b));
    put((uint32_t)(a < b) | (uint32_t)(sa < sb) << 1 | (uint32_t)(a == b) << 2 | (uint32_t)(sa >= 0) << 3);
    h = h * 0x100000001B3ull ^ a; h += (uint64_t)(int64_t)(int32_t)b + (uint64_t)(uint32_t)a * (uint32_t)b;
    h -= (uint64_t)(int32_t)a * (int64_t)(int32_t)b;
    h = h > a ? h - a : h + b;
    put64(h);
    put64((uint64_t)(int64_t)(int8_t)a + (uint64_t)(uint16_t)b + (uint64_t)(int64_t)(int32_t)(a >> 7));
  }
}
NOINLINE static void t_int32(void) {
  uint32_t h = 0;
  for (int i = 0; i < 64; i++) {
    uint32_t a = (uint32_t)I32[i], b = (uint32_t)J32[i];
    int32_t sa = I32[i], sb = J32[i];
    h = h * 31 + (b ? a / b : 7) + (uint32_t)(sb && !(sa == INT32_MIN && sb == -1) ? sa / sb : 9) + (b ? a % b : 3);
    h ^= (uint32_t)__builtin_clz(a | 1) + (uint32_t)__builtin_ctz(b | 1) + __builtin_bitreverse32(a) + __builtin_bswap32(b);
    h += (uint32_t)(((uint64_t)a * b) >> 32) + (uint32_t)(((int64_t)sa * sb) >> 32);
    h -= a * b - h;
    h = (h << (i & 31)) | (h >> ((32 - (i & 31)) & 31));
    h += (uint16_t)(a >> 3) + (uint32_t)(int8_t)b + (uint32_t)(int16_t)(a >> 9);
    put(h);
    put((uint32_t)(sa < sb ? sa : sb) ^ (uint32_t)(a > b ? a : b));
    put(a & 0xFF00FF00u); put(a | 0x0F0F0F0Fu); put(a ^ 0xAAAAAAAAu); put(b & ~0x7FFu);
  }
}
struct bits { unsigned long long a : 3, b : 17, c : 29, d : 15; signed long long e : 5, f : 27, g : 32; };
NOINLINE static void t_bitfields(void) {
  struct bits x = {0};
  for (int i = 0; i < 32; i++) {
    x.a += (uint64_t)L64[i]; x.b ^= (uint64_t)L64[i] >> 3; x.c += (uint64_t)M64[i]; x.d = x.d * 3 + (unsigned)i;
    x.e = (int64_t)x.e - (L64[i] & 7); x.f += M64[i] >> 9; x.g -= L64[i] >> 35;
    put64(x.a | x.b << 3 | (uint64_t)x.c << 20); put64((uint64_t)x.d | (uint64_t)(x.e & 31) << 15); put64((uint64_t)x.f ^ (uint64_t)x.g);
  }
}
NOINLINE static void t_asm_int(void) {
  for (int i = 0; i < 32; i++) {
    uint64_t a = (uint64_t)L64[i], b = (uint64_t)M64[i], r, f;
    __asm__("adds %0, %2, %3\n mrs %1, nzcv" : "=r"(r), "=r"(f) : "r"(a), "r"(b) : "cc"); put64(r); put64(f);
    __asm__("subs %w0, %w2, %w3\n mrs %1, nzcv" : "=r"(r), "=r"(f) : "r"(a), "r"(b) : "cc"); put64(r); put64(f);
    __asm__("adds xzr, %2, %3\n adcs %0, %2, %3\n mrs %1, nzcv" : "=r"(r), "=r"(f) : "r"(a), "r"(b) : "cc"); put64(r); put64(f);
    __asm__("cmp %2, %3\n sbcs %w0, %w2, %w3\n mrs %1, nzcv" : "=r"(r), "=r"(f) : "r"(a), "r"(b) : "cc"); put64(r); put64(f);
    __asm__("cmp %1, %2\n ccmp %1, #5, #4, ne\n csinc %0, %1, %2, gt" : "=r"(r) : "r"(a), "r"(b) : "cc"); put64(r);
    __asm__("tst %1, #0xFF\n ccmn %w1, %w2, #2, eq\n csneg %w0, %w1, %w2, lo" : "=r"(r) : "r"(a), "r"(b) : "cc"); put64(r);
    __asm__("cmp %1, %2\n csinv %0, %1, %2, le" : "=r"(r) : "r"(a), "r"(b) : "cc"); put64(r);
    __asm__("extr %0, %1, %2, #13" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("extr %w0, %w1, %w2, #7" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("mov %0, %1\n bfi %0, %2, #9, #17" : "=&r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("mov %0, %1\n bfxil %w0, %w2, #3, #11" : "=&r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("sbfx %0, %1, #5, #40" : "=r"(r) : "r"(a)); put64(r);
    __asm__("ubfiz %0, %1, #12, #20" : "=r"(r) : "r"(a)); put64(r);
    __asm__("sbfiz %w0, %w1, #3, #9" : "=r"(r) : "r"(a)); put64(r);
    __asm__("cls %0, %1" : "=r"(r) : "r"(a)); put64(r);
    __asm__("cls %w0, %w1" : "=r"(r) : "r"(b)); put64(r);
    __asm__("rev16 %0, %1" : "=r"(r) : "r"(a)); put64(r);
    __asm__("rev32 %0, %1" : "=r"(r) : "r"(a)); put64(r);
    __asm__("rev %w0, %w1" : "=r"(r) : "r"(b)); put64(r);
    __asm__("rbit %w0, %w1" : "=r"(r) : "r"(a)); put64(r);
    __asm__("smaddl %0, %w1, %w2, %3" : "=r"(r) : "r"(a), "r"(b), "r"(a)); put64(r);
    __asm__("umsubl %0, %w1, %w2, %3" : "=r"(r) : "r"(a), "r"(b), "r"(b)); put64(r);
    __asm__("msub %w0, %w1, %w2, %w3" : "=r"(r) : "r"(a), "r"(b), "r"(a)); put64(r);
    __asm__("asrv %w0, %w1, %w2" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("rorv %0, %1, %2" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("add %0, %1, %w2, sxtb #3" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("sub %0, %1, %w2, uxth #2" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("adds %w0, %w1, %w2, sxtw\n mrs %1, nzcv" : "=r"(r), "+r"(a) : "r"(b) : "cc"); put64(r); put64(a);
    __asm__("eon %0, %1, %2, ror #9" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("bics %w0, %w1, %w2, asr #3\n cset %1, mi" : "=r"(r), "+r"(a) : "r"(b) : "cc"); put64(r); put64(a);
    __asm__("orn %0, %1, %2, lsr #60" : "=r"(r) : "r"(a), "r"(b)); put64(r);
    __asm__("movz %0, #0x1234, lsl #32\n movk %0, #0xABCD, lsl #16\n movk %0, #0x5555" : "=r"(r)); put64(r);
    __asm__("movn %w0, #0x7, lsl #16" : "=r"(r)); put64(r);
    __asm__("and %0, %1, #0x00FF00FF00FF00FF" : "=r"(r) : "r"(a)); put64(r);
    __asm__("orr %w0, %w1, #0x7FFFFFC0" : "=r"(r) : "r"(b)); put64(r);
    __asm__("eor %0, %1, #0xFFFF0000FFFF0000" : "=r"(r) : "r"(a)); put64(r);
    __asm__("ands %0, %1, #0x3\n cset %w1, eq" : "=r"(r), "+r"(b) :: "cc"); put64(r); put64(b);
  }
}
NOINLINE static void t_branches(void) {
  uint64_t acc = 0;
  for (int i = 0; i < 64; i++) {
    uint64_t a = (uint64_t)L64[i], b = (uint64_t)M64[i];
    switch ((a ^ b) % 7) {
      case 0: acc += a; break;
      case 1: acc ^= b; break;
      case 2: acc = acc * 3 + 1; break;
      case 3: acc -= a >> 3; break;
      case 4: acc += (a & 0x80) ? 7 : 11; break;
      case 5: acc ^= (b >> 63) ? 13 : 17; break;
      default: acc = ~acc; break;
    }
    if ((int32_t)a > (int32_t)b) acc += 5; else if ((int64_t)a < 0) acc -= 3;
    if (a & (1ull << 40)) acc ^= 0x55;
    if (!(b & (1ull << 3))) acc += 0x101;
    if (!(uint32_t)a) acc++;
    put64(acc);
  }
}
NOINLINE static uint64_t fib(int n) { return n < 2 ? (uint64_t)n : fib(n - 1) + fib(n - 2); }
typedef uint64_t (*fn2)(uint64_t, uint64_t);
NOINLINE static uint64_t g_add(uint64_t a, uint64_t b) { return a + b; }
NOINLINE static uint64_t g_xor(uint64_t a, uint64_t b) { return a ^ (b << 1); }
NOINLINE static uint64_t many(uint64_t a, uint64_t b, uint64_t c, uint64_t d, uint64_t e, uint64_t f, uint64_t g, uint64_t h, uint64_t i, uint64_t j, double x, double y, float z, double w, double v, double u, double t, double s, double q, double p) {
  return a + 2 * b + 3 * c + 4 * d + 5 * e + 6 * f + 7 * g + 8 * h + 9 * i + 10 * j + (uint64_t)(int64_t)(x * 1000 + y * 100 + z * 10 + w + v + u + t + s + q + p);
}
NOINLINE static void t_calls(void) {
  put64(fib(20));
  static fn2 tab[2] = {g_add, g_xor};
  uint64_t a = 1;
  for (int i = 0; i < 16; i++) a = tab[i & 1](a, (uint64_t)L64[i]);
  put64(a);
  put64(many(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 1.5, 2.25, 3.0f, 4, 5, 6, 7, 8, 9, 10));
}
NOINLINE static void t_memory(void) {
  static uint8_t buf[512];
  for (int i = 0; i < 512; i++) buf[i] = (uint8_t)(i * 7 + 3);
  uint64_t r, r2, base;
  for (int i = 0; i < 16; i++) {
    base = (uint64_t)(buf + 64 + i * 8);
    __asm__("ldrsb %0, [%1, #3]" : "=r"(r) : "r"(base)); put64(r);
    __asm__("ldrsh %w0, [%1, #6]" : "=r"(r) : "r"(base)); put64(r);
    __asm__("ldrsw %0, [%1, #-12]" : "=r"(r) : "r"(base)); put64(r);
    __asm__("ldur %0, [%1, #-5]" : "=r"(r) : "r"(base)); put64(r);
    __asm__("ldrh %w0, [%1, %2, lsl #1]" : "=r"(r) : "r"(base), "r"((uint64_t)i)); put64(r);
    __asm__("ldr %w0, [%1, %w2, sxtw #2]" : "=r"(r) : "r"(base), "r"((int64_t)-i)); put64(r);
    __asm__("ldrb %w0, [%1, %w2, uxtw]" : "=r"(r) : "r"(base), "r"((uint64_t)i)); put64(r);
    uint64_t p = base;
    __asm__("ldr %0, [%1, #16]!" : "=r"(r), "+r"(p)); put64(r); put64(p - base);
    __asm__("ldr %0, [%1], #-24" : "=r"(r), "+r"(p)); put64(r); put64(p - base);
    __asm__("ldp %0, %1, [%2, #8]" : "=r"(r), "=r"(r2) : "r"(base)); put64(r); put64(r2);
    __asm__("ldpsw %0, %1, [%2, #-8]" : "=r"(r), "=r"(r2) : "r"(base)); put64(r); put64(r2);
    __asm__("ldp %w0, %w1, [%2], #12" : "=r"(r), "=r"(r2), "+r"(p)); put64(r); put64(r2); put64(p - base);
    __asm__("stp %2, %3, [%1, #-16]!\n ldr %0, [%1, #8]" : "=r"(r), "+r"(p) : "r"(r), "r"(r2) : "memory"); put64(r); put64(p - base);
    __asm__("strh %w1, [%0, #2]\n strb %w1, [%0, #5]\n str %w1, [%0, #-4]" :: "r"(base), "r"(r2 ^ 0x12345678) : "memory");
    __asm__("sturh %w1, [%0, #-3]" :: "r"(base), "r"(r2) : "memory");
  }
  putv(buf, 512);
  double dv; float fv; uint64_t q[2];
  __asm__("ldr %d0, [%1, #24]" : "=w"(dv) : "r"(buf)); putd(dv);
  __asm__("ldr %s0, [%1, %2]" : "=w"(fv) : "r"(buf), "r"((uint64_t)44)); putf(fv);
  __asm__("ldr q0, [%1, #32]\n str q0, [%0]" :: "r"(q), "r"(buf) : "v0", "memory"); put64(q[0]); put64(q[1]);
  __asm__("ldp q0, q1, [%1]\n stp q1, q0, [%1, #64]\n ldr %0, [%1, #80]" : "=r"(r) : "r"(buf) : "v0", "v1", "memory"); put64(r);
  __asm__("ldr b2, [%1, #7]\n umov %w0, v2.b[0]" : "=r"(r) : "r"(buf) : "v2"); put64(r);
  __asm__("ldr h2, [%1, #9]\n mov %0, v2.d[0]" : "=r"(r) : "r"(buf) : "v2"); put64(r);
  static const uint64_t lit = 0x0123456789ABCDEFull;
  r = lit; put64(r);
}
static int64_t counter;
NOINLINE static void t_atomics(void) {
  int64_t v = 5;
  for (int i = 0; i < 8; i++) {
    put64((uint64_t)__atomic_fetch_add(&counter, L64[i], __ATOMIC_SEQ_CST));
    put64((uint64_t)__atomic_exchange_n(&counter, M64[i], __ATOMIC_ACQ_REL));
    int64_t exp = M64[i];
    put((uint32_t)__atomic_compare_exchange_n(&counter, &exp, 42, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST));
    exp = 7;
    put((uint32_t)__atomic_compare_exchange_n(&counter, &exp, 43, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST)); put64((uint64_t)exp);
    put64((uint64_t)__atomic_fetch_and(&counter, ~(int64_t)i, __ATOMIC_RELAXED));
    put64((uint64_t)__atomic_load_n(&counter, __ATOMIC_ACQUIRE));
    __atomic_store_n(&v, v * 3 + i, __ATOMIC_RELEASE);
  }
  put64((uint64_t)v);
  uint32_t w = 10, out, st;
  __asm__ volatile("1: ldaxr %w0, [%2]\n add %w0, %w0, #3\n stlxr %w1, %w0, [%2]\n cbnz %w1, 1b" : "=&r"(out), "=&r"(st) : "r"(&w) : "memory");
  put(out); put(w);
  uint64_t pr[2] = {11, 22}, a0, a1;
  __asm__ volatile("1: ldxp %0, %1, [%3]\n add %0, %0, #1\n stxp %w2, %0, %1, [%3]\n cbnz %w2, 1b" : "=&r"(a0), "=&r"(a1), "=&r"(st) : "r"(pr) : "memory");
  put64(pr[0]); put64(pr[1]);
  __asm__ volatile("ldxr %w0, [%2]\n clrex\n stxr %w1, %w0, [%2]" : "=&r"(out), "=&r"(st) : "r"(&w) : "memory");
  put(st);
  uint16_t hw = 0x1234;
  __asm__ volatile("ldxrh %w0, [%2]\n stxrh %w1, %w3, [%2]" : "=&r"(out), "=&r"(st) : "r"(&hw), "r"(0xBEEF) : "memory");
  put(out); put(st); put(hw);
  uint64_t ar = 0xA5;
  __asm__ volatile("ldar %0, [%1]\n stlr %0, [%1, #0]" : "=&r"(a0) : "r"(&ar) : "memory"); put64(a0);
}
__attribute__((target("lse"))) NOINLINE static void t_lse(void) {
  uint64_t m = 100, old;
  for (int i = 0; i < 8; i++) {
    uint64_t s = (uint64_t)L64[i];
    __asm__ volatile("ldadd %1, %0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old); put64(m);
    __asm__ volatile("ldclr %1, %0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old);
    __asm__ volatile("ldeor %1, %0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old);
    __asm__ volatile("ldset %1, %0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old);
    __asm__ volatile("ldsmax %1, %0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old); put64(m);
    __asm__ volatile("ldumin %w1, %w0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old); put64(m);
    __asm__ volatile("ldsminh %w1, %w0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old); put64(m);
    __asm__ volatile("ldumaxb %w1, %w0, [%2]" : "=r"(old) : "r"(s), "r"(&m) : "memory"); put64(old); put64(m);
    __asm__ volatile("swp %1, %0, [%2]" : "=r"(old) : "r"(s ^ 0x77), "r"(&m) : "memory"); put64(old);
    uint64_t cmp = m;
    __asm__ volatile("cas %0, %1, [%2]" : "+r"(cmp) : "r"((uint64_t)i), "r"(&m) : "memory"); put64(cmp); put64(m);
    cmp = 12345;
    __asm__ volatile("casal %w0, %w1, [%2]" : "+r"(cmp) : "r"((uint64_t)7), "r"(&m) : "memory"); put64(cmp); put64(m);
  }
  uint64_t pair[2] = {1, 2};
  register uint64_t x0 __asm__("x0") = 1, x1 __asm__("x1") = 2, x2 __asm__("x2") = 33, x3 __asm__("x3") = 44;
  __asm__ volatile("casp x0, x1, x2, x3, [%4]" : "+r"(x0), "+r"(x1) : "r"(x2), "r"(x3), "r"(pair) : "memory");
  put64(x0); put64(x1); put64(pair[0]); put64(pair[1]);
}
__attribute__((target("crc"))) NOINLINE static void t_crc(void) {
  uint32_t c = 0xFFFFFFFF, d = 0;
  for (int i = 0; i < 64; i++) {
    c = __crc32b(c, B8[i]); c = __crc32h(c, (uint16_t)S16[i]); c = __crc32w(c, (uint32_t)I32[i]); c = __crc32d(c, (uint64_t)L64[i]);
    d = __crc32cb(d, C8[i]); d = __crc32ch(d, (uint16_t)T16[i]); d = __crc32cw(d, (uint32_t)J32[i]); d = __crc32cd(d, (uint64_t)M64[i]);
    put(c); put(d);
  }
}
NOINLINE static void t_sysregs(void) {
  uint64_t v, old;
  __asm__ volatile("mrs %0, tpidr_el0" : "=r"(old));
  __asm__ volatile("msr tpidr_el0, %1\n mrs %0, tpidr_el0\n msr tpidr_el0, %2" : "=&r"(v) : "r"(0x1122334455667788ull), "r"(old)); put64(v);
  __asm__ volatile("mrs %0, fpcr" : "=r"(old));
  __asm__ volatile("msr fpcr, %1\n mrs %0, fpcr\n msr fpcr, %2" : "=&r"(v) : "r"((uint64_t)(3u << 22)), "r"(old)); put64(v);
  __asm__ volatile("msr nzcv, %1\n mrs %0, nzcv" : "=r"(v) : "r"((uint64_t)0xA0000000)); put64(v);
  __asm__ volatile("mrs %0, dczid_el0" : "=r"(v)); put64(v & 0x1F);
  static uint8_t zbuf[256] __attribute__((aligned(64)));
  for (int i = 0; i < 256; i++) zbuf[i] = 0xEE;
  __asm__ volatile("dc zva, %0" :: "r"(zbuf + 64 + 13) : "memory");
  putv(zbuf, 256);
  __asm__ volatile("dmb ish\n dsb sy\n isb\n yield\n nop" ::: "memory");
  uint64_t lr = 0x1234;
  __asm__ volatile("hint #25\n hint #29" ::: "memory");   // PACIASP, AUTIASP: no keys
  __asm__ volatile("xpaclri" : "+r"(lr));
  put64(lr);
}

// --------------------------------------------------------------------------- scalar floating point
NOINLINE static void t_fp_scalar(void) {
  float s = 0; double d = 0;
  for (int i = 0; i < 64; i++) {
    float a = F[i], b = G[i];
    s = s * 0.75f + a * b - a / (b == 0 ? 1 : b);
    s += __builtin_sqrtf(a * a + 1) - __builtin_fabsf(b);
    s = __builtin_fmaf(a, b, s) - (float)(int32_t)(a * 100);
    putf(s); put((uint32_t)(int32_t)(s * 3.5f)); put((uint32_t)(s > a) | (uint32_t)(s <= b) << 1 | (uint32_t)(a == b) << 2);
    put64((uint64_t)(int64_t)(s * 1e6f)); put((uint32_t)(s < 0 ? 0u : (uint32_t)s));
    d = d * 0.5 + (double)a * D[i] - E[i] / ((double)b + 0.5);
    d += __builtin_sqrt(__builtin_fabs(d) + 2.0) + (double)L64[i] / 1e15 + (double)(uint64_t)M64[i] / 4e18;
    d = __builtin_fma(d, 0.125, (double)s);
    putd(d); putf((float)d); putd((double)s); put64((uint64_t)(int64_t)(d * 1000.0)); put64((uint64_t)(d < 0 ? 0 : d * 1e9));
    put((uint32_t)(d < (double)s) | (uint32_t)(d >= 0) << 1);
    putf(__builtin_fminf(a, b)); putf(__builtin_fmaxf(a, s)); putd(__builtin_fmin(d, D[i])); putd(__builtin_fmax(E[i], d));
    putf(__builtin_roundf(s * 3)); putf(__builtin_floorf(a)); putf(__builtin_ceilf(b)); putf(__builtin_truncf(s));
    putd(__builtin_round(d)); putd(__builtin_floor(d)); putd(__builtin_ceil(-d)); putd(__builtin_trunc(d * 7));
    putd(__builtin_rint(d * 3.5)); putf(__builtin_rintf(a * 2.5f)); put((uint32_t)__builtin_lroundf(b * 1.5f)); put64((uint64_t)__builtin_llround(d));
    putd((double)(float)(d / 7)); putf((float)(int64_t)L64[i]); putd((double)(uint64_t)M64[i]); putf((float)(uint32_t)J32[i]);
  }
}
#define FOP2(name, insn, reg, T, put_) \
  static T name(T a, T b) { T r; __asm__(insn " %" reg "0, %" reg "1, %" reg "2" : "=w"(r) : "w"(a), "w"(b)); return r; }
FOP2(f_add, "fadd", "s", float, putf) FOP2(f_sub, "fsub", "s", float, putf) FOP2(f_mul, "fmul", "s", float, putf)
FOP2(f_div, "fdiv", "s", float, putf) FOP2(f_max, "fmax", "s", float, putf) FOP2(f_min, "fmin", "s", float, putf)
FOP2(f_maxnm, "fmaxnm", "s", float, putf) FOP2(f_minnm, "fminnm", "s", float, putf) FOP2(f_nmul, "fnmul", "s", float, putf)
FOP2(f_mulx, "fmulx", "s", float, putf) FOP2(f_abd, "fabd", "s", float, putf) FOP2(f_recps, "frecps", "s", float, putf)
FOP2(f_rsqrts, "frsqrts", "s", float, putf)
FOP2(d_add, "fadd", "d", double, putd) FOP2(d_sub, "fsub", "d", double, putd) FOP2(d_mul, "fmul", "d", double, putd)
FOP2(d_div, "fdiv", "d", double, putd) FOP2(d_max, "fmax", "d", double, putd) FOP2(d_minnm, "fminnm", "d", double, putd)
FOP2(d_mulx, "fmulx", "d", double, putd)
#define FOP1(name, insn, reg, T) static T name(T a) { T r; __asm__(insn " %" reg "0, %" reg "1" : "=w"(r) : "w"(a)); return r; }
FOP1(f_sqrt, "fsqrt", "s", float) FOP1(f_recpe, "frecpe", "s", float) FOP1(f_rsqrte, "frsqrte", "s", float) FOP1(f_recpx, "frecpx", "s", float)
FOP1(f_frintn, "frintn", "s", float) FOP1(f_frinta, "frinta", "s", float) FOP1(f_frintx, "frintx", "s", float) FOP1(f_frintz, "frintz", "s", float)
FOP1(d_sqrt, "fsqrt", "d", double) FOP1(d_recpe, "frecpe", "d", double) FOP1(d_rsqrte, "frsqrte", "d", double) FOP1(d_frinta, "frinta", "d", double)
FOP1(d_frintm, "frintm", "d", double) FOP1(d_recpx, "frecpx", "d", double)
NOINLINE static void t_fp_special(void) {
  for (int i = 0; i < NFS; i++) {
    float a = fbits(FS[i]);
    putf(f_sqrt(a)); putf(f_recpe(a)); putf(f_rsqrte(a)); putf(f_recpx(a)); putf(f_frintn(a)); putf(f_frinta(a)); putf(f_frintx(a)); putf(f_frintz(a));
    int32_t si; uint32_t ui; int64_t sl; uint64_t ul;
    __asm__("fcvtzs %w0, %s1" : "=r"(si) : "w"(a)); put((uint32_t)si);
    __asm__("fcvtzu %w0, %s1" : "=r"(ui) : "w"(a)); put(ui);
    __asm__("fcvtns %0, %s1" : "=r"(sl) : "w"(a)); put64((uint64_t)sl);
    __asm__("fcvtau %0, %s1" : "=r"(ul) : "w"(a)); put64(ul);
    __asm__("fcvtps %w0, %s1" : "=r"(si) : "w"(a)); put((uint32_t)si);
    __asm__("fcvtmu %w0, %s1" : "=r"(ui) : "w"(a)); put(ui);
    __asm__("fcvtzs %w0, %s1, #8" : "=r"(si) : "w"(a)); put((uint32_t)si);
    double dd; __asm__("fcvt %d0, %s1" : "=w"(dd) : "w"(a)); putd(dd);
    __fp16 h; __asm__("fcvt %h0, %s1" : "=w"(h) : "w"(a)); uint16_t hb; __builtin_memcpy(&hb, &h, 2); put(hb);
    float back; __asm__("fcvt %s0, %h1" : "=w"(back) : "w"(h)); putf(back);
    uint32_t nzcv;
    for (int j = 0; j < NFS; j += 3) {
      float b = fbits(FS[j]);
      putf(f_add(a, b)); putf(f_sub(a, b)); putf(f_mul(a, b)); putf(f_div(a, b)); putf(f_max(a, b)); putf(f_min(a, b));
      putf(f_maxnm(a, b)); putf(f_minnm(a, b)); putf(f_nmul(a, b)); putf(f_mulx(a, b)); putf(f_abd(a, b)); putf(f_recps(a, b)); putf(f_rsqrts(a, b));
      float r = a;
      __asm__("fmadd %s0, %s1, %s2, %s3" : "=w"(r) : "w"(a), "w"(b), "w"(fbits(FS[(i + j) % NFS]))); putf(r);
      __asm__("fnmsub %s0, %s1, %s2, %s3" : "=w"(r) : "w"(b), "w"(a), "w"(fbits(FS[(i * 7 + j) % NFS]))); putf(r);
      __asm__("fcmp %s1, %s2\n mrs %x0, nzcv" : "=r"(nzcv) : "w"(a), "w"(b) : "cc"); put(nzcv);
      __asm__("fcmpe %s1, #0.0\n fccmp %s1, %s2, #5, ge\n mrs %x0, nzcv" : "=r"(nzcv) : "w"(a), "w"(b) : "cc"); put(nzcv);
      __asm__("fcmp %s1, %s2\n fcsel %s0, %s1, %s2, gt" : "=w"(r) : "w"(a), "w"(b) : "cc"); putf(r);
    }
  }
  for (int i = 0; i < NDS; i++) {
    double a = dbits(DS[i]);
    putd(d_sqrt(a)); putd(d_recpe(a)); putd(d_rsqrte(a)); putd(d_frinta(a)); putd(d_frintm(a)); putd(d_recpx(a));
    int64_t sl; uint64_t ul; int32_t si;
    __asm__("fcvtzs %0, %d1" : "=r"(sl) : "w"(a)); put64((uint64_t)sl);
    __asm__("fcvtzu %0, %d1" : "=r"(ul) : "w"(a)); put64(ul);
    __asm__("fcvtas %w0, %d1" : "=r"(si) : "w"(a)); put((uint32_t)si);
    __asm__("fcvtzu %0, %d1, #30" : "=r"(ul) : "w"(a)); put64(ul);
    float f; __asm__("fcvt %s0, %d1" : "=w"(f) : "w"(a)); putf(f);
    __fp16 h; __asm__("fcvt %h0, %d1" : "=w"(h) : "w"(a)); uint16_t hb; __builtin_memcpy(&hb, &h, 2); put(hb);
    double back; __asm__("fcvt %d0, %h1" : "=w"(back) : "w"(h)); putd(back);
    for (int j = 0; j < NDS; j += 2) {
      double b = dbits(DS[j]);
      putd(d_add(a, b)); putd(d_sub(a, b)); putd(d_mul(a, b)); putd(d_div(a, b)); putd(d_max(a, b)); putd(d_minnm(a, b)); putd(d_mulx(a, b));
      double r;
      __asm__("fmsub %d0, %d1, %d2, %d3" : "=w"(r) : "w"(a), "w"(b), "w"(dbits(DS[(i + j) % NDS]))); putd(r);
      __asm__("fnmadd %d0, %d1, %d2, %d3" : "=w"(r) : "w"(a), "w"(b), "w"(dbits(DS[(3 * i + j) % NDS]))); putd(r);
    }
  }
  // integer -> float, with rounding and fixed point
  for (int i = 0; i < 32; i++) {
    float f; double d;
    __asm__("scvtf %s0, %1" : "=w"(f) : "r"(L64[i])); putf(f);
    __asm__("ucvtf %d0, %1" : "=w"(d) : "r"(M64[i])); putd(d);
    __asm__("scvtf %s0, %w1, #12" : "=w"(f) : "r"(I32[i])); putf(f);
    __asm__("ucvtf %d0, %1, #40" : "=w"(d) : "r"(L64[i])); putd(d);
    __asm__("fmov %d0, %1" : "=w"(d) : "r"(L64[i])); putd(d);
    uint64_t x; __asm__("fmov %0, %d1" : "=r"(x) : "w"(D[i])); put64(x);
    float g; __asm__("fmov %s0, #-1.875" : "=w"(g)); putf(g);
    double k; __asm__("fmov %d0, #0.15625" : "=w"(k)); putd(k);
  }
  // FPCR: default NaN and flush-to-zero
  uint64_t old, mode;
  __asm__ volatile("mrs %0, fpcr" : "=r"(old));
  for (int m = 1; m <= 3; m++) {
    mode = (m & 1 ? 1u << 25 : 0) | (m & 2 ? 1u << 24 : 0);
    __asm__ volatile("msr fpcr, %0" :: "r"(mode));
    for (int i = 0; i < NFS; i += 2) { float a = fbits(FS[i]); putf(f_add(a, fbits(FS[(i + 5) % NFS]))); putf(f_mul(a, fbits(0x00400000))); putf(f_sqrt(a)); putf(f_max(a, fbits(FS[(i + 7) % NFS]))); }
    for (int i = 0; i < NDS; i += 2) { double a = dbits(DS[i]); putd(d_add(a, dbits(DS[(i + 3) % NDS]))); putd(d_mul(a, dbits(0x0008000000000000ull))); }
    __asm__ volatile("msr fpcr, %0" :: "r"(old));
  }
  // FRINTI / FRINTX with the rounding mode
  for (int rm = 0; rm < 4; rm++) {
    __asm__ volatile("msr fpcr, %0" :: "r"((uint64_t)rm << 22));
    for (int i = 0; i < 8; i++) {
      float a = F[i] / 3.0f, r; double b = D[i] / 7.0, s;
      __asm__ volatile("frinti %s0, %s1" : "=w"(r) : "w"(a)); putf(r);
      __asm__ volatile("frintx %d0, %d1" : "=w"(s) : "w"(b)); putd(s);
    }
    __asm__ volatile("msr fpcr, %0" :: "r"(old));
  }
}

// --------------------------------------------------------------------------- auto-vectorized loops
NOINLINE static void t_vec_auto(void) {
  static uint8_t o8[256]; static int16_t o16[128]; static int32_t o32[64]; static float of[64]; static uint16_t w16[256];
  static double od[64]; static int64_t o64[64];
  for (int i = 0; i < 256; i++) o8[i] = (uint8_t)((B8[i] + C8[i] + 1) >> 1);
  putv(o8, 256);
  for (int i = 0; i < 256; i++) o8[i] = B8[i] > C8[i] ? B8[i] - C8[i] : C8[i] - B8[i];
  putv(o8, 256);
  for (int i = 0; i < 256; i++) { int v = B8[i] + C8[i]; o8[i] = v > 255 ? 255 : (uint8_t)v; }
  putv(o8, 256);
  for (int i = 0; i < 128; i++) o16[i] = (int16_t)(S16[i] * T16[i] + (S16[i] >> 3));
  putv(o16, 256);
  for (int i = 0; i < 128; i++) { int v = S16[i] + T16[i]; o16[i] = (int16_t)(v > 32767 ? 32767 : v < -32768 ? -32768 : v); }
  putv(o16, 256);
  for (int i = 0; i < 64; i++) o32[i] = I32[i] * J32[i] + (I32[i] >> 7) - (J32[i] << 3);
  putv(o32, 256);
  for (int i = 0; i < 64; i++) o32[i] = I32[i] < J32[i] ? I32[i] : J32[i];
  putv(o32, 256);
  for (int i = 0; i < 64; i++) of[i] = F[i] * G[i] + of[i] * 0.5f;
  putv(of, 256);
  for (int i = 0; i < 64; i++) of[i] = F[i] > G[i] ? F[i] - G[i] : G[i] * 2.0f;
  putv(of, 256);
  for (int i = 0; i < 64; i++) o32[i] = (int32_t)(F[i] * 16.0f);
  putv(o32, 256);
  for (int i = 0; i < 64; i++) of[i] = (float)I32[i] * (1.0f / 65536.0f);
  putv(of, 256);
  for (int i = 0; i < 256; i++) w16[i] = (uint16_t)(B8[i] * C8[i]);
  putv(w16, 512);
  for (int i = 0; i < 64; i++) od[i] = D[i] * E[i] - od[i] / 3.0;
  putv(od, 512);
  for (int i = 0; i < 64; i++) o64[i] = L64[i] + (M64[i] >> 5) - (int64_t)I32[i] * J32[i];
  putv(o64, 512);
  for (int i = 0; i < 64; i++) od[i] = (double)L64[i] * 1e-9 + __builtin_sqrt(__builtin_fabs(D[i]));
  putv(od, 512);
  for (int i = 0; i < 64; i++) o64[i] = (int64_t)(D[i] * 1e6);
  putv(o64, 512);
  uint32_t sum = 0; for (int i = 0; i < 256; i++) sum += B8[i] * 3u + C8[i];
  put(sum);
  int32_t ssum = 0; for (int i = 0; i < 128; i++) ssum += S16[i] * T16[i];
  put((uint32_t)ssum);
  int64_t lsum = 0; for (int i = 0; i < 64; i++) lsum += (int64_t)I32[i] * J32[i];
  put64((uint64_t)lsum);
  float fs = 0; for (int i = 0; i < 64; i++) fs += F[i] * G[i];
  putf(fs);
  int32_t mx = I32[0]; for (int i = 1; i < 64; i++) mx = I32[i] > mx ? I32[i] : mx;
  put((uint32_t)mx);
  uint8_t mn = 255; for (int i = 0; i < 256; i++) mn = B8[i] < mn ? B8[i] : mn;
  put(mn);
  for (int i = 0; i < 80; i++) {   // interleaved RGB -> gray (LD3)
    uint8_t r = B8[3 * i % 240], g = B8[(3 * i + 1) % 240], b = B8[(3 * i + 2) % 240];
    o8[i] = (uint8_t)((r * 77 + g * 150 + b * 29) >> 8);
  }
  putv(o8, 80);
  for (int i = 0; i < 64; i++) { o8[2 * i] = B8[i]; o8[2 * i + 1] = C8[i]; }   // interleave (ST2)
  putv(o8, 128);
  for (int i = 0; i < 64; i++) o16[i] = (int16_t)(((int32_t)S16[i] * T16[i]) >> 15);
  putv(o16, 128);
  for (int i = 0; i < 64; i++) o8[i] = (uint8_t)__builtin_popcount((unsigned)I32[i]);
  putv(o8, 64);
}

// --------------------------------------------------------------------------- NEON intrinsics
#define PQ(x) do { __typeof__(x) _t = (x); putv(&_t, 16); } while (0)
#define PD(x) do { __typeof__(x) _t = (x); putv(&_t, 8); } while (0)
static uint32_t qc(void) { uint64_t v; __asm__ volatile("mrs %0, fpsr" : "=r"(v)); __asm__ volatile("msr fpsr, xzr"); return (uint32_t)(v >> 27) & 1; }
NOINLINE static void t_neon_int(void) {
  for (int k = 0; k < 8; k++) {
    const uint8_t *p = B8 + 32 * k, *q = C8 + 32 * k;
    uint8x16_t a = vld1q_u8(p), b = vld1q_u8(q);
    int8x16_t sa = vreinterpretq_s8_u8(a), sb = vreinterpretq_s8_u8(b);
    int16x8_t h = vld1q_s16(S16 + 8 * (k % 16)), g = vld1q_s16(T16 + 8 * (k % 16));
    uint16x8_t uh = vreinterpretq_u16_s16(h), ug = vreinterpretq_u16_s16(g);
    int32x4_t w = vld1q_s32(I32 + 4 * k), x = vld1q_s32(J32 + 4 * k);
    uint32x4_t uw = vreinterpretq_u32_s32(w), ux = vreinterpretq_u32_s32(x);
    int64x2_t l = vld1q_s64(L64 + 2 * k), m = vld1q_s64(M64 + 2 * k);
    uint64x2_t ul = vreinterpretq_u64_s64(l), um = vreinterpretq_u64_s64(m);
    PQ(vaddq_u8(a, b)); PQ(vsubq_u8(a, b)); PQ(vqaddq_u8(a, b)); PQ(vqsubq_s8(sa, sb)); PQ(vhaddq_u8(a, b)); PQ(vrhaddq_s8(sa, sb));
    PQ(vhsubq_s16(h, g)); PQ(vmaxq_u8(a, b)); PQ(vminq_s8(sa, sb)); PQ(vabdq_u8(a, b)); PQ(vabaq_s16(h, g, h));
    PQ(vcgtq_u8(a, b)); PQ(vcgeq_s16(h, g)); PQ(vceqq_s32(w, w)); PQ(vtstq_u8(a, b)); PQ(vcgtq_s64(l, m)); PQ(vcleq_u64(ul, um));
    PQ(vceqzq_s8(sa)); PQ(vcltzq_s16(h)); PQ(vcgezq_s32(w)); PQ(vclezq_s64(l)); PQ(vcgtzq_s8(sb));
    PQ(vmulq_s16(h, g)); PQ(vmlaq_s32(w, x, w)); PQ(vmlsq_u16(uh, ug, uh)); PQ(vmulq_p8(vreinterpretq_p8_u8(a), vreinterpretq_p8_u8(b)));
    PQ(vqdmulhq_s16(h, g)); PQ(vqrdmulhq_s32(w, x)); put(qc());
    PQ(vshlq_s16(h, vreinterpretq_s16_u16(vandq_u16(ug, vdupq_n_u16(0x1F))))); PQ(vqshlq_u8(a, vreinterpretq_s8_u8(vandq_u8(b, vdupq_n_u8(7)))));
    PQ(vrshlq_s32(w, vnegq_s32(vandq_s32(x, vdupq_n_s32(31))))); PQ(vqrshlq_s16(h, vandq_s16(g, vdupq_n_s16(15)))); PQ(vshlq_u64(ul, vandq_s64(m, vdupq_n_s64(63)))); put(qc());
    PQ(vqshlq_s64(l, vdupq_n_s64(3))); PQ(vqaddq_s64(l, m)); PQ(vqsubq_u64(ul, um)); put(qc());
    PQ(vandq_u8(a, b)); PQ(vbicq_u8(a, b)); PQ(vorrq_u8(a, b)); PQ(vornq_u8(a, b)); PQ(veorq_u8(a, b)); PQ(vbslq_u8(b, a, vmvnq_u8(a)));
    PQ(vpaddq_u8(a, b)); PQ(vpmaxq_s16(h, g)); PQ(vpminq_u32(uw, ux)); PQ(vpaddq_s64(l, m)); PD(vpadd_s32(vget_low_s32(w), vget_high_s32(x)));
    PQ(vpaddlq_u8(a)); PQ(vpadalq_s16(w, h)); PQ(vpaddlq_u32(uw));
    put(vaddvq_u8(a)); put((uint32_t)vaddvq_s16(h)); put(vaddvq_u32(uw)); put64(vaddvq_u64(ul)); put(vaddlvq_u8(a)); put64((uint64_t)vaddlvq_s32(w));
    put(vmaxvq_u8(a)); put((uint32_t)vminvq_s16(h)); put(vmaxvq_u32(uw)); put((uint32_t)vminvq_s32(x)); put(vaddv_u8(vget_low_u8(b)));
    PQ(vabsq_s8(sa)); PQ(vnegq_s16(h)); PQ(vqabsq_s32(w)); PQ(vqnegq_s64(l)); PQ(vabsq_s64(m)); put(qc());
    PQ(vclzq_u8(a)); PQ(vclsq_s16(h)); PQ(vclzq_u32(uw)); PQ(vcntq_u8(a)); PQ(vmvnq_u8(b)); PQ(vrbitq_u8(a));
    PQ(vrev64q_u8(a)); PQ(vrev32q_u16(uh)); PQ(vrev16q_u8(b)); PQ(vrev64q_u32(uw));
    PQ(vmovl_u8(vget_low_u8(a))); PQ(vmovl_high_s16(h)); PD(vmovn_u16(uh)); PQ(vmovn_high_u32(vget_low_u16(uh), uw));
    PD(vqmovn_s16(h)); PD(vqmovun_s16(g)); PQ(vqmovn_high_u32(vget_low_u16(ug), ux)); PD(vqmovn_u64(ul)); put(qc());
    PQ(vaddl_u8(vget_low_u8(a), vget_low_u8(b))); PQ(vaddl_high_s16(h, g)); PQ(vaddw_s8(h, vget_low_s8(sa))); PQ(vsubw_high_u16(uw, ug));
    PQ(vsubl_u32(vget_low_u32(uw), vget_low_u32(ux))); PQ(vabdl_u8(vget_low_u8(a), vget_low_u8(b))); PQ(vabal_high_s16(w, h, g));
    PQ(vmull_u8(vget_low_u8(a), vget_low_u8(b))); PQ(vmull_high_s16(h, g)); PQ(vmlal_s32(l, vget_low_s32(w), vget_low_s32(x)));
    PQ(vmlsl_high_u32(ul, uw, ux)); PQ(vqdmull_s16(vget_low_s16(h), vget_low_s16(g))); PQ(vqdmlal_high_s32(l, w, x)); PQ(vqdmlsl_s16(w, vget_low_s16(h), vget_low_s16(g))); put(qc());
    PQ(vmull_p8(vget_low_p8(vreinterpretq_p8_u8(a)), vget_low_p8(vreinterpretq_p8_u8(b))));
    PD(vaddhn_u16(uh, ug)); PQ(vraddhn_high_s32(vget_low_s16(h), w, x)); PD(vsubhn_u64(ul, um)); PD(vrsubhn_s16(h, g));
    PQ(vshrq_n_s16(h, 5)); PQ(vshrq_n_u64(ul, 63)); PQ(vsraq_n_u8(a, b, 3)); PQ(vrshrq_n_s32(w, 31)); PQ(vrsraq_n_u16(uh, ug, 16));
    PQ(vshlq_n_s32(w, 7)); PQ(vsliq_n_u8(a, b, 5)); PQ(vsriq_n_u16(uh, ug, 9)); PQ(vqshlq_n_s8(sa, 4)); PQ(vqshluq_n_s16(h, 3)); PQ(vqshlq_n_u64(ul, 1)); put(qc());
    PD(vshrn_n_u16(uh, 4)); PQ(vrshrn_high_n_s32(vget_low_s16(h), w, 13)); PD(vqshrn_n_s16(h, 3)); PD(vqrshrun_n_s32(w, 16)); PQ(vqrshrn_high_n_u64(vget_low_u32(uw), ul, 29)); put(qc());
    PQ(vshll_n_u8(vget_low_u8(a), 3)); PQ(vshll_high_n_s16(h, 16)); PQ(vshll_n_u8(vget_high_u8(b), 8));
    PQ(vzip1q_u8(a, b)); PQ(vzip2q_u16(uh, ug)); PQ(vuzp1q_u32(uw, ux)); PQ(vuzp2q_u8(a, b)); PQ(vtrn1q_s16(h, g)); PQ(vtrn2q_u64(ul, um));
    PD(vzip1_u8(vget_low_u8(a), vget_low_u8(b))); PD(vuzp2_s16(vget_low_s16(h), vget_high_s16(g))); PD(vtrn1_u32(vget_low_u32(uw), vget_high_u32(ux)));
    PQ(vextq_u8(a, b, 5)); PQ(vextq_s16(h, g, 7)); PD(vext_u8(vget_low_u8(a), vget_high_u8(b), 3)); PQ(vextq_u64(ul, um, 1));
    uint8x16x2_t t2 = {{a, b}};
    uint8x16x4_t t4 = {{a, b, vaddq_u8(a, b), vsubq_u8(b, a)}};
    PQ(vqtbl1q_u8(a, vandq_u8(b, vdupq_n_u8(31)))); PQ(vqtbl2q_u8(t2, vandq_u8(a, vdupq_n_u8(63)))); PQ(vqtbx4q_u8(b, t4, a));
    PD(vqtbl1_u8(b, vget_low_u8(a))); PD(vqtbx2_u8(vget_high_u8(a), t2, vget_low_u8(b)));
    PQ(vdupq_n_u8(p[3])); PQ(vdupq_laneq_s16(h, 5)); PQ(vdupq_laneq_u32(ux, 2)); PQ(vdupq_n_s64(L64[k])); PD(vdup_lane_u8(vget_low_u8(b), 7));
    PQ(vsetq_lane_u8(q[1], a, 13)); PQ(vsetq_lane_s64(L64[k + 1], l, 1)); PQ(vcopyq_laneq_u32(uw, 3, ux, 1)); PQ(vcopyq_laneq_s16(h, 0, g, 7));
    put(vgetq_lane_u8(a, 15)); put((uint32_t)vgetq_lane_s16(h, 3)); put64((uint64_t)vgetq_lane_s64(m, 1)); put((uint32_t)(int32_t)vgetq_lane_s8(sb, 9));
    PQ(vmulq_lane_s16(h, vget_low_s16(g), 2)); PQ(vmlaq_laneq_u32(uw, ux, uw, 3)); PQ(vmlsq_laneq_s16(h, g, h, 6));
    PQ(vmull_laneq_s16(vget_low_s16(h), g, 4)); PQ(vmlal_high_laneq_u32(ul, uw, ux, 2)); PQ(vqdmulhq_laneq_s32(w, x, 1)); PQ(vqrdmulhq_lane_s16(h, vget_low_s16(g), 3));
    PQ(vqdmull_high_laneq_s16(h, g, 1)); PQ(vqdmlal_laneq_s32(l, vget_low_s32(w), x, 0)); put(qc());
    PQ(vmovq_n_u32(0x00FF00FFu)); PQ(vdupq_n_u16(0x1200)); PQ(vdupq_n_u64(0xFF00FF0000FFFF00ull)); PQ(vdupq_n_s32(-257)); PQ(vdupq_n_u8(0xA5));
    PQ(vorrq_u32(uw, vdupq_n_u32(0x5500))); PQ(vbicq_u16(uh, vdupq_n_u16(0x00F0))); PQ(vdupq_n_u32(0x1FFFF)); PQ(vdupq_n_u32(0xFFFF8000u));
  }
  // scalar forms
  for (int k = 0; k < 16; k++) {
    int64_t a = L64[k], b = M64[k];
    put64((uint64_t)vqaddd_s64(a, b)); put64(vqsubd_u64((uint64_t)a, (uint64_t)b)); put64((uint64_t)vshld_s64(a, b & 63));
    put64(vrshld_u64((uint64_t)a, -(b & 63))); put64((uint64_t)vqshld_n_s64(a, 2)); put64((uint64_t)vsrad_n_s64(a, b, 9)); put64(vrsrad_n_u64((uint64_t)a, (uint64_t)b, 64));
    put64((uint64_t)vabsd_s64(b)); put64((uint64_t)vnegd_s64(a)); put64(vceqd_s64(a, b)); put64(vcgtd_u64((uint64_t)a, (uint64_t)b)); put64(vtstd_s64(a, b));
    put((uint32_t)vqmovnd_s64(a)); put((uint32_t)vqmovund_s64(b)); put((uint32_t)vqmovnd_u64((uint64_t)b)); put(qc());
    put((uint32_t)vqdmulhs_s32((int32_t)a, (int32_t)b)); put((uint32_t)vqrdmulhh_s16((int16_t)a, (int16_t)b)); put64((uint64_t)vqdmulls_s32((int32_t)a, (int32_t)b));
    put((uint32_t)vqaddb_s8((int8_t)a, (int8_t)b)); put((uint32_t)vqsubh_u16((uint16_t)a, (uint16_t)b)); put(qc());
    put64((uint64_t)vpaddd_s64(vld1q_s64(L64 + k))); put64(vshrd_n_u64((uint64_t)a, 17)); put64((uint64_t)vslid_n_s64(a, b, 13)); put64(vsrid_n_u64((uint64_t)a, (uint64_t)b, 40));
    put((uint32_t)vqshrnd_n_s64(a, 20)); put((uint32_t)vqrshrund_n_s64(b, 31)); put(qc());
  }
}
NOINLINE static void t_neon_fp(void) {
  for (int k = 0; k < 16; k++) {
    float32x4_t a = vld1q_f32(F + 4 * (k % 16)), b = vld1q_f32(G + 4 * (k % 16));
    float64x2_t c = vld1q_f64(D + 2 * k), d = vld1q_f64(E + 2 * k);
    PQ(vaddq_f32(a, b)); PQ(vsubq_f32(a, b)); PQ(vmulq_f32(a, b)); PQ(vdivq_f32(a, b)); PQ(vmaxq_f32(a, b)); PQ(vminnmq_f32(a, b));
    PQ(vfmaq_f32(a, b, a)); PQ(vfmsq_f32(b, a, b)); PQ(vmulxq_f32(a, b)); PQ(vabdq_f32(a, b)); PQ(vabsq_f32(a)); PQ(vnegq_f32(b));
    PQ(vsqrtq_f32(vabsq_f32(a))); PQ(vrecpeq_f32(a)); PQ(vrsqrteq_f32(vabsq_f32(b))); PQ(vrecpsq_f32(a, b)); PQ(vrsqrtsq_f32(a, b));
    PQ(vrndq_f32(a)); PQ(vrndnq_f32(b)); PQ(vrndmq_f32(a)); PQ(vrndpq_f32(b)); PQ(vrndaq_f32(a)); PQ(vrndxq_f32(b)); PQ(vrndiq_f32(a));
    PQ(vcvtq_s32_f32(vmulq_n_f32(a, 1e8f))); PQ(vcvtq_u32_f32(b)); PQ(vcvtnq_s32_f32(a)); PQ(vcvtaq_u32_f32(b)); PQ(vcvtmq_s32_f32(a)); PQ(vcvtpq_s32_f32(b));
    PQ(vcvtq_n_s32_f32(a, 10)); PQ(vcvtq_n_f32_u32(vreinterpretq_u32_f32(b), 20)); PQ(vcvtq_f32_s32(vreinterpretq_s32_f32(a)));
    PQ(vcgtq_f32(a, b)); PQ(vcgeq_f32(a, a)); PQ(vceqq_f32(a, b)); PQ(vcaltq_f32(a, b)); PQ(vcageq_f32(b, a)); PQ(vcltzq_f32(a)); PQ(vceqzq_f32(b));
    PQ(vpaddq_f32(a, b)); PQ(vpmaxq_f32(a, b)); PQ(vpminnmq_f32(a, b));
    putf(vaddvq_f32(a)); putf(vmaxvq_f32(b)); putf(vminnmvq_f32(a)); putf(vmaxnmvq_f32(b)); putf(vminvq_f32(a));
    PQ(vmulq_laneq_f32(a, b, 3)); PQ(vfmaq_laneq_f32(a, b, a, 2)); PQ(vfmsq_lane_f32(b, a, vget_low_f32(b), 1)); PQ(vmulxq_laneq_f32(a, b, 0));
    PQ(vaddq_f64(c, d)); PQ(vmulq_f64(c, d)); PQ(vdivq_f64(c, d)); PQ(vfmaq_f64(c, d, c)); PQ(vmaxnmq_f64(c, d)); PQ(vsqrtq_f64(vabsq_f64(c)));
    PQ(vrecpeq_f64(c)); PQ(vrsqrteq_f64(vabsq_f64(d))); PQ(vrndaq_f64(c)); PQ(vcvtq_s64_f64(vmulq_n_f64(c, 1e5))); PQ(vcvtq_f64_u64(vreinterpretq_u64_f64(d)));
    PQ(vcvtq_n_u64_f64(d, 33)); PQ(vcgtq_f64(c, d)); PQ(vpaddq_f64(c, d)); putd(vaddvq_f64(c)); putd(vmaxnmvq_f64(d));
    PQ(vmulq_laneq_f64(c, d, 1)); PQ(vfmaq_laneq_f64(c, d, c, 0));
    PQ(vcvt_f64_f32(vget_low_f32(a))); PQ(vcvt_high_f64_f32(b)); PD(vcvt_f32_f64(c)); PQ(vcvt_high_f32_f64(vget_low_f32(a), d)); PD(vcvtx_f32_f64(d));
    PD(vcvt_f16_f32(a)); PQ(vcvt_f32_f16(vcvt_f16_f32(b))); PQ(vcvt_high_f16_f32(vcvt_f16_f32(a), b));
    putf(vmulxs_f32(F[k], G[k])); putd(vfmad_laneq_f64(D[k], E[k], c, 1)); putf(vrecpes_f32(F[k])); putf(vrsqrtes_f32(__builtin_fabsf(G[k])));
    putd(vrecpxd_f64(D[k])); putf(vrecpss_f32(F[k], G[k])); put(vcgts_f32(F[k], G[k])); put64(vcaled_f64(D[k], E[k]));
    put((uint32_t)vcvtns_s32_f32(F[k] * 3)); put64(vcvtad_u64_f64(D[k] * 1e3)); putf(vcvts_n_f32_s32(I32[k], 7)); put64((uint64_t)vcvtd_n_s64_f64(E[k], 40));
    putf(vpadds_f32(vget_low_f32(a))); putd(vpmaxnmqd_f64(c)); putf(vminnmvq_f32(b));
  }
  // special values through the vector unit
  for (int i = 0; i + 3 < NFS; i++) {
    float32x4_t a = {fbits(FS[i]), fbits(FS[i + 1]), fbits(FS[i + 2]), fbits(FS[i + 3])}, b = vrev64q_f32(a);
    PQ(vaddq_f32(a, b)); PQ(vmaxq_f32(a, b)); PQ(vminnmq_f32(a, b)); PQ(vfmaq_f32(b, a, b)); PQ(vrecpeq_f32(a)); PQ(vrsqrteq_f32(a));
    PQ(vcvtq_s32_f32(a)); PQ(vcvtnq_u32_f32(a)); PQ(vcgeq_f32(a, b)); PQ(vrndaq_f32(a)); PD(vcvt_f16_f32(a));
    putf(vmaxvq_f32(a)); putf(vminnmvq_f32(a));
  }
  for (int i = 0; i + 1 < NDS; i++) {
    float64x2_t a = {dbits(DS[i]), dbits(DS[i + 1])}, b = vextq_f64(a, a, 1);
    PQ(vsubq_f64(a, b)); PQ(vminq_f64(a, b)); PQ(vmaxnmq_f64(a, b)); PQ(vrecpeq_f64(a)); PQ(vcvtq_u64_f64(a)); PD(vcvt_f32_f64(a)); PD(vcvtx_f32_f64(a));
    PQ(vcvt_f64_f32(vcvt_f32_f64(a)));
  }
  uint32x4_t u = {0x80000000u, 0xC0000000u, 0x7FFFFFFFu, 0x4321FEDCu};
  PQ(vrecpeq_u32(u)); PQ(vrsqrteq_u32(u));
}
NOINLINE static void t_neon_ldst(void) {
  static uint8_t buf[512];
  for (int i = 0; i < 512; i++) buf[i] = (uint8_t)(i * 13 + 1);
  uint8x16x2_t a2 = vld2q_u8(buf); PQ(a2.val[0]); PQ(a2.val[1]);
  uint16x8x3_t a3 = vld3q_u16((uint16_t *)(buf + 32)); PQ(a3.val[0]); PQ(a3.val[1]); PQ(a3.val[2]);
  uint32x4x4_t a4 = vld4q_u32((uint32_t *)(buf + 128)); PQ(a4.val[0]); PQ(a4.val[3]);
  uint8x8x3_t d3 = vld3_u8(buf + 7); PD(d3.val[0]); PD(d3.val[2]);
  uint64x2x2_t q2 = vld1q_u64_x2((uint64_t *)(buf + 200)); PQ(q2.val[0]); PQ(q2.val[1]);
  uint8x16x3_t x3 = vld1q_u8_x3(buf + 3); PQ(x3.val[2]);
  uint16x4x4_t x4 = vld1_u16_x4((uint16_t *)(buf + 64)); PD(x4.val[3]);
  PQ(vld1q_dup_u16((uint16_t *)(buf + 11))); PD(vld1_dup_u8(buf + 99));
  uint32x4x2_t r2 = vld2q_dup_u32((uint32_t *)(buf + 52)); PQ(r2.val[1]);
  uint8x16x4_t r4 = vld4q_dup_u8(buf + 17); PQ(r4.val[3]);
  uint16x8_t lane = vld1q_lane_u16((uint16_t *)(buf + 6), vdupq_n_u16(7), 5); PQ(lane);
  uint32x4x3_t i3 = {{vdupq_n_u32(1), vdupq_n_u32(2), vdupq_n_u32(3)}};
  uint32x4x3_t l3 = vld3q_lane_u32((uint32_t *)(buf + 100), i3, 2); PQ(l3.val[0]); PQ(l3.val[2]);
  uint64x2x2_t i2 = {{vdupq_n_u64(9), vdupq_n_u64(8)}};
  uint64x2x2_t l2 = vld2q_lane_u64((uint64_t *)(buf + 40), i2, 1); PQ(l2.val[0]); PQ(l2.val[1]);
  static uint8_t out[256];
  uint8x8x4_t s4 = {{vget_low_u8(a2.val[0]), vget_high_u8(a2.val[1]), vget_low_u8(x3.val[2]), vget_high_u8(x3.val[2])}};
  uint16x8x4_t h4 = {{a3.val[0], a3.val[1], a3.val[2], lane}};
  uint8x8x3_t s3 = {{vget_low_u8(r4.val[3]), vget_high_u8(x3.val[0]), vget_low_u8(a2.val[1])}};
  vst2q_u8(out, a2); vst3q_u16((uint16_t *)(out + 32), a3); vst4_u8(out + 80, s4);
  vst1q_lane_u32((uint32_t *)(out + 120), a4.val[1], 3); vst4q_lane_u16((uint16_t *)(out + 130), h4, 6);
  vst1q_u64_x2((uint64_t *)(out + 160), q2); vst1_u8_x3(out + 200, s3);
  putv(out, 256);
  // post-index forms (register and immediate)
  const uint8_t *p = buf;
  uint64_t r = 32;
  uint8_t regs[64];
  __asm__ volatile("ld1 {v16.16b, v17.16b}, [%0], %2\n st1 {v16.16b, v17.16b}, [%1]" : "+r"(p) : "r"(regs), "r"(r) : "v16", "v17", "memory");
  putv(regs, 32); put64((uint64_t)(p - buf));
  __asm__ volatile("ld2 {v16.8h, v17.8h}, [%0], #32\n st1 {v16.16b, v17.16b}, [%1]" : "+r"(p) : "r"(regs) : "v16", "v17", "memory");
  putv(regs, 32); put64((uint64_t)(p - buf));
  __asm__ volatile("ld1r {v16.4s}, [%0], #4\n ld1 {v16.b}[9], [%0], %2\n st1 {v16.16b}, [%1]" : "+r"(p) : "r"(regs), "r"((uint64_t)3) : "v16", "memory");
  putv(regs, 16); put64((uint64_t)(p - buf));
  uint8_t *o = out;
  __asm__ volatile("ld1 {v18.16b, v19.16b}, [%1]\n st1 {v18.8b}, [%0], #8\n st2 {v18.s, v19.s}[1], [%0], #8\n st3 {v17.h, v18.h, v19.h}[5], [%0], %2" : "+r"(o) : "r"(buf + 77), "r"((uint64_t)5) : "v18", "v19", "memory");
  putv(out, 24); put64((uint64_t)(o - out));
}
__attribute__((target("aes,sha2"))) NOINLINE static void t_crypto(void) {
  for (int k = 0; k < 4; k++) {
    uint8x16_t s = vld1q_u8(B8 + 16 * k), key = vld1q_u8(C8 + 16 * k);
    PQ(vaeseq_u8(s, key)); PQ(vaesdq_u8(s, key)); PQ(vaesmcq_u8(s)); PQ(vaesimcq_u8(key));
    uint32x4_t a = vld1q_u32((uint32_t *)I32 + 4 * k), b = vld1q_u32((uint32_t *)J32 + 4 * k), c = vld1q_u32((uint32_t *)I32 + 16 + 4 * k);
    PQ(vsha1cq_u32(a, (uint32_t)J32[k], b)); PQ(vsha1pq_u32(a, (uint32_t)I32[k + 8], c)); PQ(vsha1mq_u32(b, (uint32_t)J32[k + 3], a));
    put(vsha1h_u32((uint32_t)I32[k])); PQ(vsha1su0q_u32(a, b, c)); PQ(vsha1su1q_u32(a, b));
    PQ(vsha256hq_u32(a, b, c)); PQ(vsha256h2q_u32(a, b, c)); PQ(vsha256su0q_u32(a, b)); PQ(vsha256su1q_u32(a, b, c));
    PQ(vmull_p64((poly64_t)L64[k], (poly64_t)M64[k])); PQ(vmull_high_p64(vreinterpretq_p64_s64(vld1q_s64(L64 + 2 * k)), vreinterpretq_p64_s64(vld1q_s64(M64 + 2 * k))));
  }
}

int run_all(uint32_t *out) {
  OUT = out; NOUT = 0;
  fill();
  mark(1); t_int64();
  mark(2); t_int32();
  mark(3); t_bitfields();
  mark(4); t_asm_int();
  mark(5); t_branches();
  mark(6); t_calls();
  mark(7); t_memory();
  mark(8); t_atomics();
  mark(9); t_lse();
  mark(10); t_crc();
  mark(11); t_sysregs();
  mark(12); t_fp_scalar();
  mark(13); t_fp_special();
  mark(14); t_vec_auto();
  mark(15); t_neon_int();
  mark(16); t_neon_fp();
  mark(17); t_neon_ldst();
  mark(18); t_crypto();
  mark(0x7FFF);
  return NOUT;
}

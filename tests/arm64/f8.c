// The AArch64 random-instruction test's driver: for every generated instruction (f8.S, from fuzzgen.py) it fills the
// registers with values from a seeded generator (random words, small and boundary integers, special and ordinary
// floating-point values), runs the instruction (f8_run.S) and writes the test's number, the number of changed words
// and each changed word (index, low, high). FPSR is compared only for QC: the emulator does not keep the cumulative
// floating-point exception flags (IOC, IXC, ...), and FPCR is varied only in DN and FZ (round-to-nearest arithmetic).
#include <stdint.h>
extern const uint64_t fz_table[];
extern const uint32_t fz_count;
void fz_run(uint64_t *state, uint64_t block);

static uint32_t *OUT;
static int NOUT;
static void put(uint32_t v) { OUT[NOUT++] = v; }
static uint64_t seed;
static uint64_t rnd(void) { seed ^= seed << 13; seed ^= seed >> 7; seed ^= seed << 17; return seed; }
static const uint32_t FS[] = {0x00000000, 0x80000000, 0x3F800000, 0xBF800000, 0x7F800000, 0xFF800000, 0x7FC00000, 0xFFC00001,
  0x7F800001, 0xFF812345, 0x00000001, 0x807FFFFF, 0x00800000, 0x7F7FFFFF, 0x4F000000, 0xCF000000, 0x4F800000, 0x5F000000,
  0x3F000000, 0x3FC00000, 0x40200000, 0xC0200000, 0x3EAAAAAB, 0x4B800001, 0x33800000, 0x40490FDB, 0x3C00, 0x7C00, 0xFC01};
static const uint64_t DS[] = {0, 0x8000000000000000ull, 0x3FF0000000000000ull, 0x7FF0000000000000ull, 0xFFF0000000000000ull,
  0x7FF8000000000000ull, 0xFFF8000000000123ull, 0x7FF0000000000001ull, 0x0000000000000001ull, 0x000FFFFFFFFFFFFFull,
  0x7FEFFFFFFFFFFFFFull, 0x43E0000000000000ull, 0xC3E0000000000000ull, 0x41DFFFFFFFC00000ull, 0x3FE0000000000000ull,
  0x3FF8000000000000ull, 0x4004000000000000ull, 0xC004000000000000ull, 0x3FB999999999999Aull, 0x47EFFFFFE0000000ull,
  0x36A0000000000000ull, 0x400921FB54442D18ull, 0x0010000000000000ull, 0x380FFFFFE0000000ull};
static const uint64_t IS[] = {0, 1, 2, 3, 7, 0xFF, 0x7FFF, 0x8000, 0xFFFF, 0x7FFFFFFF, 0x80000000ull, 0xFFFFFFFFull, 0x100000000ull,
  0x7FFFFFFFFFFFFFFFull, 0x8000000000000000ull, ~0ull, ~1ull, 0x8080808080808080ull, 0x7F7F7F7F7F7F7F7Full, 0x0001000100010001ull};
#define N(a) (sizeof a / sizeof a[0])
static uint64_t fword(void) {   // two singles
  uint32_t lo = (uint32_t)rnd(), hi = (uint32_t)rnd();
  if (rnd() & 1) lo = FS[rnd() % N(FS)];
  if (rnd() & 1) hi = FS[rnd() % N(FS)];
  if (rnd() % 3 == 0) lo = 0x3F000000u + (uint32_t)(rnd() % 0x02000000u);
  return lo | (uint64_t)hi << 32;
}
static uint64_t value(void) {
  uint64_t r = rnd() % 20;
  if (r < 8) return rnd();
  if (r < 11) return IS[rnd() % N(IS)];
  if (r < 13) return (uint64_t)((int64_t)(rnd() % 33) - 16);
  if (r < 15) return DS[rnd() % N(DS)];
  if (r < 17) return fword();
  if (r < 18) return 0x3FF0000000000000ull + (rnd() & 0x000FFFFFFFFFFFFFull) + ((rnd() % 64) << 52) - (32ull << 52);
  { uint64_t v = 0; for (int i = 0; i < 4; i++) v |= (uint64_t)((uint16_t)rnd() & (rnd() & 1 ? 0x83FF : 0xFFFF)) << (16 * i); return v; }
}
static uint64_t st[104] __attribute__((aligned(16))), init[104];

int run_all(uint32_t *out) {
  OUT = out; NOUT = 0;
  for (uint32_t t = 0; t < fz_count; t++) {
    seed = 0x9E3779B97F4A7C15ull * (t + 1) ^ 0xD1B54A32D192ED03ull;
    for (int i = 0; i < 4; i++) rnd();
    for (int i = 0; i < 31; i++) st[i] = value();
    st[31] = (rnd() & 0xF) << 28;
    for (int i = 32; i < 96; i++) st[i] = value();
    st[96] = rnd() % 4 == 0 ? 1u << 27 : 0;
    uint64_t fpcr = rnd() % 8;
    st[99] = fpcr < 5 ? 0 : (uint64_t)(fpcr - 4) << 24;   // FZ, DN or both
    for (int i = 0; i < 104; i++) init[i] = st[i];
    fz_run(st, fz_table[t]);
    st[96] &= 1u << 27;
    init[96] &= 1u << 27;
    int changed = 0;
    for (int i = 0; i < 97; i++) changed += st[i] != init[i];
    put(t); put((uint32_t)changed);
    for (int i = 0; i < 97; i++)
      if (st[i] != init[i]) { put((uint32_t)i); put((uint32_t)st[i]); put((uint32_t)(st[i] >> 32)); }
  }
  return NOUT;
}

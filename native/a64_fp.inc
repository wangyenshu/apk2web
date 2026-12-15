// AArch64 floating point (included by a64.c): values as bit patterns of 16, 32 or 64 bits, with the architecture's
// rules for NaNs (FPCR.DN = 0: the first signalling NaN operand quietened, else the first quiet NaN; invalid
// operations give the default NaN), flush-to-zero when FPCR.FZ is set, and rounding to nearest (FPCR.RMode is used
// by the instructions that round to an integral value; arithmetic always rounds to nearest).
#include <float.h>

#define FPCR_DN (1u << 25)
#define FPCR_FZ (1u << 24)
#define FPSR_QC (1u << 27)

static inline double asd(uint64_t a) { double d; memcpy(&d, &a, 8); return d; }
static inline float asf(uint64_t a) { uint32_t w = (uint32_t)a; float f; memcpy(&f, &w, 4); return f; }
static inline uint64_t bd(double d) { uint64_t u; memcpy(&u, &d, 8); return u; }
static inline uint64_t bf(float f) { uint32_t u; memcpy(&u, &f, 4); return u; }

static inline uint64_t fsign(int bits) { return 1ull << (bits - 1); }
static inline uint64_t fexpmask(int bits) { return bits == 64 ? 0x7FF0000000000000ull : bits == 32 ? 0x7F800000u : 0x7C00u; }
static inline uint64_t ffracmask(int bits) { return bits == 64 ? 0x000FFFFFFFFFFFFFull : bits == 32 ? 0x007FFFFFu : 0x03FFu; }
static inline uint64_t fqbit(int bits) { return bits == 64 ? 1ull << 51 : bits == 32 ? 1u << 22 : 1u << 9; }
static inline int fis_nan(uint64_t a, int bits) { return (a & fexpmask(bits)) == fexpmask(bits) && (a & ffracmask(bits)); }
static inline int fis_snan(uint64_t a, int bits) { return fis_nan(a, bits) && !(a & fqbit(bits)); }
static inline int fis_qnan(uint64_t a, int bits) { return fis_nan(a, bits) && (a & fqbit(bits)); }
static inline int fis_inf(uint64_t a, int bits) { return (a & ~fsign(bits)) == fexpmask(bits); }
static inline int fis_zero(uint64_t a, int bits) { return !(a & ~fsign(bits)); }
static inline int fis_denorm(uint64_t a, int bits) { return !(a & fexpmask(bits)) && (a & ffracmask(bits)); }
static inline uint64_t fdefault_nan(int bits) { return fexpmask(bits) | fqbit(bits); }
static inline uint64_t finf(int bits, int neg) { return fexpmask(bits) | (neg ? fsign(bits) : 0); }
static inline uint64_t fneg(uint64_t a, int bits) { return a ^ fsign(bits); }
static inline uint64_t fabs_(uint64_t a, int bits) { return a & ~fsign(bits); }

// half precision (IEEE, FPCR.AHP = 0)
static double h2d(uint64_t h) {
  int s = (h >> 15) & 1, e = (h >> 10) & 31, f = h & 0x3FF;
  double v;
  if (e == 0) v = ldexp((double)f, -24);
  else if (e == 31) v = f ? NAN : INFINITY;
  else v = ldexp((double)(f | 0x400), e - 25);
  return s ? -v : v;
}
// a double (not NaN) to half precision, rounding to nearest even
static uint64_t d2h(double v) {
  uint64_t u = bd(v), s = (u >> 48) & 0x8000;
  double a = fabs(v);
  if (isinf(a)) return s | 0x7C00;
  if (a >= 65520.0) return s | 0x7C00;   // rounds to infinity
  if (a < ldexp(1.0, -14)) {   // subnormal (or zero): units of 2^-24
    double q = nearbyint(ldexp(a, 24));
    return s | (uint64_t)q;   // 1024 becomes the smallest normal, as it should
  }
  int e;
  double m = frexp(a, &e);   // a = m * 2^e, 0.5 <= m < 1
  double q = nearbyint(ldexp(m, 11));   // 1024..2048
  if (q >= 2048) { q /= 2; e++; }
  uint64_t r = ((uint64_t)(e + 14) << 10) | ((uint64_t)q & 0x3FF);
  return s | r;
}

// NaN conversion between formats: quietened, the payload's top bits kept
static uint64_t fnan_convert(Cpu *c, uint64_t a, int from, int to) {
  if (c->fpcr & FPCR_DN) return fdefault_nan(to);
  uint64_t s = (a & fsign(from)) ? fsign(to) : 0;
  uint64_t frac = a & ffracmask(from);
  int fb = from == 64 ? 52 : from == 32 ? 23 : 10, tb = to == 64 ? 52 : to == 32 ? 23 : 10;
  frac = tb >= fb ? frac << (tb - fb) : frac >> (fb - tb);
  return s | fexpmask(to) | fqbit(to) | (frac & ffracmask(to));
}
// FPCR.FZ: denormal operands are zero (single and double precision)
static inline uint64_t fin(Cpu *c, uint64_t a, int bits) {
  if ((c->fpcr & FPCR_FZ) && bits != 16 && fis_denorm(a, bits)) return a & fsign(bits);
  return a;
}
// a computed result: NaN (from an invalid operation) is the default NaN; FZ flushes denormal results
static inline uint64_t fout(Cpu *c, uint64_t r, int bits) {
  if (fis_nan(r, bits)) return fdefault_nan(bits);
  if ((c->fpcr & FPCR_FZ) && bits != 16 && fis_denorm(r, bits)) return r & fsign(bits);
  return r;
}
// FZ flushes a result that is tiny before rounding, also when it rounds up to the smallest normal number: below
// reports that the exact value is smaller in magnitude than the rounded result r
static inline uint64_t ftiny(Cpu *c, uint64_t r, int bits, int below) {
  if (!(c->fpcr & FPCR_FZ) || !below) return r;
  uint64_t mag = r & ~fsign(bits);
  return mag == (bits == 64 ? 0x0010000000000000ull : 0x00800000u) ? r & fsign(bits) : r;
}
static inline uint64_t fquiet(Cpu *c, uint64_t a, int bits) { return (c->fpcr & FPCR_DN) ? fdefault_nan(bits) : a | fqbit(bits); }
// FPProcessNaNs: 1 (and *r) when an operand is a NaN
static inline int fnans2(Cpu *c, uint64_t a, uint64_t b, int bits, uint64_t *r) {
  if (!fis_nan(a, bits) && !fis_nan(b, bits)) return 0;
  if (fis_snan(a, bits)) *r = fquiet(c, a, bits);
  else if (fis_snan(b, bits)) *r = fquiet(c, b, bits);
  else if (fis_nan(a, bits)) *r = fquiet(c, a, bits);
  else *r = fquiet(c, b, bits);
  return 1;
}
static inline int fnans3(Cpu *c, uint64_t a, uint64_t b, uint64_t d, int bits, uint64_t *r) {
  if (!fis_nan(a, bits) && !fis_nan(b, bits) && !fis_nan(d, bits)) return 0;
  if (fis_snan(a, bits)) *r = fquiet(c, a, bits);
  else if (fis_snan(b, bits)) *r = fquiet(c, b, bits);
  else if (fis_snan(d, bits)) *r = fquiet(c, d, bits);
  else if (fis_nan(a, bits)) *r = fquiet(c, a, bits);
  else if (fis_nan(b, bits)) *r = fquiet(c, b, bits);
  else *r = fquiet(c, d, bits);
  return 1;
}
static inline uint64_t fnan1(Cpu *c, uint64_t a, int bits) { return fquiet(c, a, bits); }

enum { FADD, FSUB, FMUL, FDIV, FMAX, FMIN, FMAXNM, FMINNM, FMULX, FNMUL, FABD };
static uint64_t fp2(Cpu *c, int k, uint64_t a, uint64_t b, int bits) {
  uint64_t r;
  a = fin(c, a, bits); b = fin(c, b, bits);
  if (k == FMAXNM || k == FMINNM) {   // a quiet NaN against a number: the number
    uint64_t inf = finf(bits, k == FMAXNM);
    if (fis_qnan(a, bits) && !fis_qnan(b, bits)) a = inf;
    else if (!fis_qnan(a, bits) && fis_qnan(b, bits)) b = inf;
    k = k == FMAXNM ? FMAX : FMIN;
  }
  if (fnans2(c, a, b, bits, &r)) return k == FABD ? fabs_(r, bits) : k == FNMUL ? fneg(r, bits) : r;
  if (k == FMAX || k == FMIN) {
    if (fis_zero(a, bits) && fis_zero(b, bits)) {
      int na = (a & fsign(bits)) != 0, nb = (b & fsign(bits)) != 0;
      return (k == FMAX) == (na && nb) ? (a | b) : (a & b);   // max(+0,-0) = +0, min = -0
    }
    double x = bits == 64 ? asd(a) : asf(a), y = bits == 64 ? asd(b) : asf(b);
    return fout(c, (k == FMAX) == (x > y) ? a : b, bits);
  }
  if (k == FMULX && ((fis_inf(a, bits) && fis_zero(b, bits)) || (fis_zero(a, bits) && fis_inf(b, bits)))) {
    uint64_t two = bits == 64 ? 0x4000000000000000ull : 0x40000000u;
    return two | ((a ^ b) & fsign(bits));
  }
  if (bits == 64) {
    double x = asd(a), y = asd(b), z;
    int below = 0;
    switch (k) {
      case FADD: z = x + y; break;
      case FSUB: case FABD: z = x - y; break;
      case FDIV: z = x / y; below = (fma(-z, y, x) < 0) != ((y < 0) != (z < 0)) && fma(-z, y, x) != 0; break;
      default: z = x * y; below = fma(x, y, -z) != 0 && (fma(x, y, -z) < 0) != (z < 0); break;   // FMUL, FMULX, FNMUL
    }
    r = ftiny(c, fout(c, bd(z), 64), 64, below);
  } else {
    double x = asf(a), y = asf(b), z;   // in double precision (exact, or rounded twice harmlessly), then single
    switch (k) {
      case FADD: z = x + y; break;
      case FSUB: case FABD: z = x - y; break;
      case FDIV: z = x / y; break;
      default: z = x * y; break;
    }
    r = ftiny(c, fout(c, bf((float)z), 32), 32, fabs(z) < 0x1p-126);
  }
  if (k == FABD) r = fabs_(r, bits);
  if (k == FNMUL) r = fneg(r, bits);
  return r;
}
// FPMulAdd: addend + a * b with one rounding
static uint64_t fp_muladd(Cpu *c, uint64_t addend, uint64_t a, uint64_t b, int bits) {
  uint64_t r;
  addend = fin(c, addend, bits); a = fin(c, a, bits); b = fin(c, b, bits);
  int nan = fnans3(c, addend, a, b, bits, &r);
  if (fis_qnan(addend, bits) && ((fis_inf(a, bits) && fis_zero(b, bits)) || (fis_zero(a, bits) && fis_inf(b, bits)))) return fdefault_nan(bits);
  if (nan) return r;
  if (bits == 64) return fout(c, bd(fma(asd(a), asd(b), asd(addend))), 64);
  return ftiny(c, fout(c, bf(fmaf(asf(a), asf(b), asf(addend))), 32), 32, fabs(fma(asf(a), asf(b), asf(addend))) < 0x1p-126);
}
// FRECPS (2 - a*b) and FRSQRTS ((3 - a*b) / 2), fused
static uint64_t fp_step(Cpu *c, int rsqrt, uint64_t a, uint64_t b, int bits) {
  uint64_t r;
  a = fneg(fin(c, a, bits), bits); b = fin(c, b, bits);
  if (fnans2(c, a, b, bits, &r)) return r;
  if ((fis_inf(a, bits) && fis_zero(b, bits)) || (fis_zero(a, bits) && fis_inf(b, bits)))
    return bits == 64 ? bd(rsqrt ? 1.5 : 2.0) : bf(rsqrt ? 1.5f : 2.0f);
  // fully fused, the halving included: (3 + a*b) / 2 = a * (b/2) + 1.5 when b/2 is exact (b normal)
  if (bits == 64) {
    double x = asd(a), y = asd(b), z;
    if (!rsqrt) z = fma(x, y, 2.0);
    else if (fabs(y) >= 0x1p-1021) z = fma(x, y * 0.5, 1.5);
    else z = fma(x, y, 3.0) * 0.5;
    return fout(c, bd(z), 64);
  }
  double z = fma((double)asf(a), (double)asf(b), rsqrt ? 3.0 : 2.0);   // (the product is exact in double precision)
  return fout(c, bf((float)(rsqrt ? z * 0.5 : z)), 32);
}
static uint64_t fp_sqrt(Cpu *c, uint64_t a, int bits) {
  a = fin(c, a, bits);
  if (fis_nan(a, bits)) return fnan1(c, a, bits);
  if (bits == 64) { double z = sqrt(asd(a)); return ftiny(c, fout(c, bd(z), 64), 64, fma(-z, z, asd(a)) < 0); }
  double z = sqrt((double)asf(a));
  return ftiny(c, fout(c, bf((float)z), 32), 32, z < 0x1p-126);
}
// FPCompare: NZCV
static uint32_t fp_cmp(Cpu *c, uint64_t a, uint64_t b, int bits) {
  a = fin(c, a, bits); b = fin(c, b, bits);
  if (fis_nan(a, bits) || fis_nan(b, bits)) return 0x3;
  double x = bits == 64 ? asd(a) : bits == 32 ? asf(a) : h2d(a), y = bits == 64 ? asd(b) : bits == 32 ? asf(b) : h2d(b);
  return x == y ? 0x6 : x < y ? 0x8 : 0x2;
}
// vector compares: 0 EQ, 1 GE, 2 GT (all false on NaN)
static int fp_cmpk(Cpu *c, int k, uint64_t a, uint64_t b, int bits) {
  a = fin(c, a, bits); b = fin(c, b, bits);
  if (fis_nan(a, bits) || fis_nan(b, bits)) return 0;
  double x = bits == 64 ? asd(a) : asf(a), y = bits == 64 ? asd(b) : asf(b);
  return k == 0 ? x == y : k == 1 ? x >= y : x > y;
}
// rounding to an integral value: 0 nearest even, 1 toward +inf, 2 toward -inf, 3 toward zero, 4 nearest away
static double round_mode(double v, int mode) {
  switch (mode) {
    case 0: { double r = nearbyint(v); return r; }
    case 1: return ceil(v);
    case 2: return floor(v);
    case 3: return trunc(v);
    default: return round(v);
  }
}
static uint64_t fp_round_int(Cpu *c, uint64_t a, int bits, int mode) {
  a = fin(c, a, bits);
  if (fis_nan(a, bits)) return fnan1(c, a, bits);
  if (bits == 64) return bd(round_mode(asd(a), mode));
  if (bits == 32) { float f = (float)round_mode(asf(a), mode); return bf(copysignf(f, asf(a))); }
  double v = h2d(a), r = round_mode(v, mode);
  return d2h(copysign(r, v));
}
// float to integer (FCVT*): rounding mode, saturating; NaN gives 0
static uint64_t fp_to_int(Cpu *c, uint64_t a, int bits, int mode, int uns, int outbits, int fbits) {
  a = fin(c, a, bits);
  if (fis_nan(a, bits)) return 0;
  double v = bits == 64 ? asd(a) : bits == 32 ? asf(a) : h2d(a);
  if (fbits) v = ldexp(v, fbits);
  v = round_mode(v, mode);
  if (uns) {
    if (v <= 0) return 0;
    if (v >= ldexp(1.0, outbits)) return ones(outbits);
    return (uint64_t)v;
  }
  double lim = ldexp(1.0, outbits - 1);
  if (v >= lim) return ones(outbits - 1);
  if (v < -lim) return (1ull << (outbits - 1)) & ones(outbits);
  return (uint64_t)(int64_t)v & ones(outbits);
}
// integer (or fixed point) to float (SCVTF, UCVTF)
static uint64_t int_to_fp(Cpu *c, uint64_t v, int inbits, int sgn, int bits, int fbits) {
  if (bits == 32) {
    float f = sgn ? (float)sx(v, inbits) : (float)(v & ones(inbits));
    if (fbits) f = ldexpf(f, -fbits);
    return fout(c, bf(f), 32);
  }
  double d = sgn ? (double)sx(v, inbits) : (double)(v & ones(inbits));
  if (bits == 64) { if (fbits) d = ldexp(d, -fbits); return fout(c, bd(d), 64); }
  if (fbits) d = ldexp(d, -fbits);
  return d2h(d);
}
// format conversion (FCVT)
static uint64_t fp_convert(Cpu *c, uint64_t a, int from, int to) {
  if (from != 16) a = fin(c, a, from);
  if (fis_nan(a, from)) return fnan_convert(c, a, from, to);
  double v = from == 64 ? asd(a) : from == 32 ? asf(a) : h2d(a);
  if (to == 64) return bd(v);
  if (to == 32) return ftiny(c, fout(c, bf((float)v), 32), 32, fabs(v) < 0x1p-126);
  return d2h(v);   // (from double: rounded once, not through single precision)
}
// FCVTXN: double to single, rounding to odd (toward zero, then the last bit set when inexact)
static uint64_t fp_cvt_odd(Cpu *c, uint64_t a) {
  a = fin(c, a, 64);
  if (fis_nan(a, 64)) return fnan_convert(c, a, 64, 32);
  double v = asd(a);
  if ((c->fpcr & FPCR_FZ) && fabs(v) < 0x1p-126) return (a >> 32) & 0x80000000u;
  float f = (float)v;
  if (isinf(f) && !isinf(v)) f = copysignf(FLT_MAX, f);
  else if (fabs((double)f) > fabs(v)) f = nextafterf(f, 0.0f);
  uint32_t u = (uint32_t)bf(f);
  if ((double)f != v) u |= 1;
  return u;
}
// estimates (FRECPE, FRSQRTE, URECPE, URSQRTE): the architecture's tables
static uint32_t recip_estimate(uint32_t a) {   // 256 <= a < 512 -> 256..511
  a = a * 2 + 1;
  uint32_t b = (1u << 19) / a;
  return (b + 1) / 2;
}
static uint32_t rsqrt_estimate(uint32_t a) {   // 128 <= a < 512 -> 256..511
  if (a < 256) a = a * 2 + 1;
  else { a = (a >> 1) << 1; a = (a + 1) * 2; }
  uint32_t b = 512;
  while ((uint64_t)a * (b + 1) * (b + 1) < (1ull << 28)) b++;
  return (b + 1) / 2;
}
// FPRecipEstimate
static uint64_t fp_recpe(Cpu *c, uint64_t a, int bits) {
  a = fin(c, a, bits);
  uint64_t s = a & fsign(bits);
  if (fis_nan(a, bits)) return fnan1(c, a, bits);
  if (fis_inf(a, bits)) return s;
  if (fis_zero(a, bits)) return s | fexpmask(bits);
  double v = bits == 64 ? fabs(asd(a)) : fabs((double)asf(a));
  if ((bits == 32 && v < ldexp(1.0, -128)) || (bits == 64 && v < ldexp(1.0, -1024))) return s | fexpmask(bits);   // overflows
  if ((c->fpcr & FPCR_FZ) && ((bits == 32 && v >= ldexp(1.0, 126)) || (bits == 64 && v >= ldexp(1.0, 1022)))) return s;
  int fb = bits == 64 ? 52 : 23;
  uint64_t f = bits == 64 ? a & ffracmask(64) : (a & ffracmask(32)) << 29;   // fraction<51:0>
  int exp = (int)((a & fexpmask(bits)) >> fb);
  if (exp == 0) {
    if (!((f >> 51) & 1)) { exp = -1; f = (f << 2) & ffracmask(64); }
    else f = (f << 1) & ffracmask(64);
  }
  int rexp = (bits == 64 ? 2045 : 253) - exp;
  uint64_t est = recip_estimate((uint32_t)(0x100 | (f >> 44)));
  f = (est & 0xFF) << 44;
  if (rexp == 0) f = (1ull << 51) | (f >> 1);
  else if (rexp == -1) { f = (1ull << 50) | (f >> 2); rexp = 0; }
  return s | ((uint64_t)rexp << fb) | (bits == 64 ? f : f >> 29);
}
// FPRSqrtEstimate
static uint64_t fp_rsqrte(Cpu *c, uint64_t a, int bits) {
  a = fin(c, a, bits);
  uint64_t s = a & fsign(bits);
  if (fis_nan(a, bits)) return fnan1(c, a, bits);
  if (fis_zero(a, bits)) return s | fexpmask(bits);
  if (s) return fdefault_nan(bits);
  if (fis_inf(a, bits)) return 0;
  int fb = bits == 64 ? 52 : 23;
  uint64_t f = bits == 64 ? a & ffracmask(64) : (a & ffracmask(32)) << 29;
  int exp = (int)((a & fexpmask(bits)) >> fb);
  if (exp == 0) {
    while (!((f >> 51) & 1)) { f = (f << 1) & ffracmask(64); exp--; }
    f = (f << 1) & ffracmask(64);
  }
  uint32_t scaled = (exp & 1) == 0 ? (uint32_t)(0x100 | (f >> 44)) : (uint32_t)(0x80 | (f >> 45));
  int rexp = ((bits == 64 ? 3068 : 380) - exp) / 2;
  uint64_t est = rsqrt_estimate(scaled);
  f = (est & 0xFF) << 44;
  return ((uint64_t)rexp << fb) | (bits == 64 ? f : f >> 29);
}
static uint64_t fp_recpx(Cpu *c, uint64_t a, int bits) {
  a = fin(c, a, bits);
  if (fis_nan(a, bits)) return fnan1(c, a, bits);
  int fb = bits == 64 ? 52 : 23;
  uint64_t s = a & fsign(bits), e = (a & fexpmask(bits)) >> fb, emax = (fexpmask(bits) >> fb);
  if (e == 0) return s | ((emax - 1) << fb);
  return s | ((~e & emax) << fb);
}
static uint32_t u_recpe(uint32_t a) { return (a >> 31) ? recip_estimate(a >> 23) << 23 : 0xFFFFFFFFu; }
static uint32_t u_rsqrte(uint32_t a) { return (a >> 30) ? rsqrt_estimate(a >> 23) << 23 : 0xFFFFFFFFu; }

static inline uint64_t fexpand_imm(uint32_t imm8, int bits) {
  int b6 = (imm8 >> 6) & 1;
  if (bits == 64) return ((uint64_t)(imm8 >> 7) << 63) | ((uint64_t)(b6 ^ 1) << 62) | ((b6 ? 0xFFull : 0) << 54) | ((uint64_t)((imm8 >> 4) & 3) << 52) | ((uint64_t)(imm8 & 15) << 48);
  if (bits == 32) return ((uint64_t)(imm8 >> 7) << 31) | ((uint64_t)(b6 ^ 1) << 30) | ((b6 ? 0x1Full : 0) << 25) | ((uint64_t)((imm8 >> 4) & 3) << 23) | ((uint64_t)(imm8 & 15) << 19);
  return ((uint64_t)(imm8 >> 7) << 15) | ((uint64_t)(b6 ^ 1) << 14) | ((b6 ? 0x3ull : 0) << 12) | ((uint64_t)((imm8 >> 4) & 3) << 10) | ((uint64_t)(imm8 & 15) << 6);
}

// scalar register access: the low bits of V<n>; writes clear the rest of the register
static inline uint64_t vget(Cpu *c, int n, int bits) { return bits == 64 ? c->vr[n][0] : c->vr[n][0] & ones(bits); }
static inline void vset(Cpu *c, int n, int bits, uint64_t v) { c->vr[n][0] = bits == 64 ? v : v & ones(bits); c->vr[n][1] = 0; }

static int ftype_bits(int type) { return type == 0 ? 32 : type == 1 ? 64 : type == 3 ? 16 : 0; }

// ---------------------------------------------------------------------------- scalar floating point instructions
static void fp_scalar(Cpu *c, uint64_t pc, uint32_t op) {
  int type = (op >> 22) & 3, bits = ftype_bits(type), rd = op & 31, rn = (op >> 5) & 31, rm = (op >> 16) & 31;
  if ((op >> 24) & 1) {   // data processing (3 source): FMADD, FMSUB, FNMADD, FNMSUB
    if ((op >> 29) & 7 || !bits || bits == 16) UNDEF();
    int o1 = (op >> 21) & 1, o0 = (op >> 15) & 1, ra = (op >> 10) & 31;
    uint64_t a = vget(c, ra, bits), n = vget(c, rn, bits), m = vget(c, rm, bits);
    if (o0 != o1) n = fneg(n, bits);   // FMSUB: a - n*m; FNMADD: -a - n*m; FNMSUB: -a + n*m
    if (o1) a = fneg(a, bits);
    vset(c, rd, bits, fp_muladd(c, a, n, m, bits));
    return;
  }
  if (!bits && !(type == 2 && ((op >> 21) & 1) && !((op >> 10) & 63))) UNDEF();   // (type 2: FMOV to and from D[1])
  if (!((op >> 21) & 1)) {   // conversion between floating point and fixed point
    int sf = op >> 31, rmode = (op >> 19) & 3, opcode = (op >> 16) & 7, scale = (op >> 10) & 63;
    int fbits = 64 - scale, ib = sf ? 64 : 32;
    if (!sf && scale < 32) UNDEF();
    if (bits == 16) UNDEF();
    if (rmode == 3 && (opcode == 0 || opcode == 1)) {   // FCVTZS, FCVTZU (fixed point)
      wr(c, rd, sf, fp_to_int(c, vget(c, rn, bits), bits, 3, opcode & 1, ib, fbits));
      return;
    }
    if (rmode == 0 && (opcode == 2 || opcode == 3)) {   // SCVTF, UCVTF (fixed point)
      vset(c, rd, bits, int_to_fp(c, xr(c, rn), ib, opcode == 2, bits, fbits));
      return;
    }
    UNDEF();
  }
  int k = (op >> 10) & 3;
  if (k == 0 && ((op >> 10) & 63) == 0) {   // conversion between floating point and integer
    int sf = op >> 31, rmode = (op >> 19) & 3, opcode = (op >> 16) & 7, ib = sf ? 64 : 32;
    if (!bits && !(rmode == 1 && (opcode == 6 || opcode == 7))) UNDEF();
    if (opcode < 2 || opcode == 4 || opcode == 5) {   // FCVT[NPMZ][SU], FCVTA[SU]
      int mode = opcode >= 4 ? 4 : rmode == 0 ? 0 : rmode == 1 ? 1 : rmode == 2 ? 2 : 3;
      if (opcode >= 4 && rmode) UNDEF();
      wr(c, rd, sf, fp_to_int(c, vget(c, rn, bits), bits, mode, opcode & 1, ib, 0));
      return;
    }
    if (opcode == 2 || opcode == 3) {   // SCVTF, UCVTF
      if (rmode) UNDEF();
      vset(c, rd, bits, int_to_fp(c, xr(c, rn), ib, opcode == 2, bits, 0));
      return;
    }
    // FMOV between general and SIMD&FP registers
    if (rmode == 0) {
      if (bits == 16 || (bits == 32 && !sf) || (bits == 64 && sf)) {
        if (opcode == 6) wr(c, rd, sf, vget(c, rn, bits));
        else vset(c, rd, bits, xr(c, rn) & ones(bits));
        return;
      }
      UNDEF();
    }
    if (rmode == 1 && type == 2 && sf) {   // FMOV Xd, Vn.D[1] / Vd.D[1], Xn
      if (opcode == 6) xw(c, rd, c->vr[rn][1]);
      else c->vr[rd][1] = xr(c, rn);
      return;
    }
    if (rmode == 3 && opcode == 6 && type == 1 && !sf) {   // FJCVTZS (ARMv8.3): JavaScript's ToInt32
      uint64_t a = vget(c, rn, 64);
      double v = asd(a);
      uint32_t r = 0;
      int exact = 0;
      if (isfinite(v)) {
        double t = trunc(v);
        double m = fmod(t, 4294967296.0);
        if (m < 0) m += 4294967296.0;
        r = (uint32_t)m;
        exact = t == v && t >= -2147483648.0 && t <= 2147483647.0;
      }
      xw(c, rd, r);
      c->n = 0; c->z = exact; c->c = 0; c->v = 0;
      return;
    }
    UNDEF();
  }
  if (k == 0 && ((op >> 10) & 31) == 16) {   // data processing (1 source)
    int opcode = (op >> 15) & 63;
    uint64_t a = vget(c, rn, bits);
    switch (opcode) {
      case 0: vset(c, rd, bits, a); return;   // FMOV
      case 1: vset(c, rd, bits, fabs_(a, bits)); return;
      case 2: vset(c, rd, bits, fneg(a, bits)); return;
      case 3: if (bits == 16) UNDEF(); vset(c, rd, bits, fp_sqrt(c, a, bits)); return;
      case 4: case 5: case 7: {   // FCVT to single, double, half
        int to = opcode == 4 ? 32 : opcode == 5 ? 64 : 16;
        if (to == bits) UNDEF();
        vset(c, rd, to, fp_convert(c, a, bits, to));
        return;
      }
      case 8: case 9: case 10: case 11: case 12: case 14: case 15: {   // FRINTN P M Z A X I
        if (bits == 16) UNDEF();
        int mode = opcode == 8 ? 0 : opcode == 9 ? 1 : opcode == 10 ? 2 : opcode == 11 ? 3 : opcode == 12 ? 4 : (int)((c->fpcr >> 22) & 3);
        vset(c, rd, bits, fp_round_int(c, a, bits, mode));
        return;
      }
      default: UNDEF();
    }
  }
  if (k == 0 && ((op >> 10) & 15) == 8) {   // compare: FCMP, FCMPE (with zero)
    if ((op >> 14) & 3 || (op & 7)) UNDEF();
    uint64_t b = ((op >> 3) & 1) ? 0 : vget(c, rm, bits);
    if (bits == 16) UNDEF();
    set_nzcv(c, fp_cmp(c, vget(c, rn, bits), b, bits));
    return;
  }
  if (k == 0 && ((op >> 10) & 7) == 4) {   // FMOV (immediate)
    if ((op >> 5) & 31) UNDEF();
    vset(c, rd, bits, fexpand_imm((op >> 13) & 0xFF, bits));
    return;
  }
  if (bits == 16) UNDEF();
  if (k == 1) {   // conditional compare: FCCMP, FCCMPE
    if (cond_holds(c, (op >> 12) & 15)) set_nzcv(c, fp_cmp(c, vget(c, rn, bits), vget(c, rm, bits), bits));
    else set_nzcv(c, op & 15);
    return;
  }
  if (k == 2) {   // data processing (2 source)
    static const int kinds[9] = {FMUL, FDIV, FADD, FSUB, FMAX, FMIN, FMAXNM, FMINNM, FNMUL};
    int opcode = (op >> 12) & 15;
    if (opcode > 8) UNDEF();
    vset(c, rd, bits, fp2(c, kinds[opcode], vget(c, rn, bits), vget(c, rm, bits), bits));
    return;
  }
  // FCSEL
  vset(c, rd, bits, cond_holds(c, (op >> 12) & 15) ? vget(c, rn, bits) : vget(c, rm, bits));
}

// AArch64 Advanced SIMD (included by a64.c, after a64_fp.inc): vector and scalar forms of ARMv8.0, the structure
// loads and stores, and the dispatcher for the SIMD&FP encoding space. Registers hold their elements little-endian;
// an operation reads its sources whole before writing its destination (they may be the same register). A 64-bit
// (Q = 0) result clears the upper half of the destination; the "2" forms of narrowing instructions keep its lower half.
typedef __int128 i128;

static inline uint64_t ge(const uint8_t *p, int i, int eb) { uint64_t v = 0; memcpy(&v, p + i * eb, eb); return v; }
static inline void pe(uint8_t *p, int i, int eb, uint64_t v) { memcpy(p + i * eb, &v, eb); }
static inline i128 gse(const uint8_t *p, int i, int eb, int sgn) { uint64_t v = ge(p, i, eb); return sgn ? (i128)sx(v, eb * 8) : (i128)v; }
static inline void vrd(Cpu *c, int n, uint8_t *out) { memcpy(out, c->vr[n], 16); }
static inline void vwr(Cpu *c, int d, const uint8_t *in, int q) { memcpy(c->vr[d], in, 16); if (!q) c->vr[d][1] = 0; }

static uint64_t sat(Cpu *c, i128 v, int bits, int sgn) {
  i128 mx, mn;
  if (sgn) { mx = ((i128)1 << (bits - 1)) - 1; mn = -mx - 1; }
  else { mx = bits == 128 ? (i128)-1 : ((i128)1 << bits) - 1; mn = 0; }
  if (v > mx) { c->fpsr |= FPSR_QC; v = mx; }
  else if (v < mn) { c->fpsr |= FPSR_QC; v = mn; }
  return (uint64_t)v & ones(bits);
}
// one element shifted left (sh > 0) or right (sh < 0), optionally rounding, optionally saturating to out_sgn
static uint64_t eshift(Cpu *c, i128 v, int bits, int sh, int rnd, int satur, int out_sgn) {
  i128 r;
  if (sh >= 0) {
    if (sh >= bits) {
      if (!satur || v == 0) return 0;
      return sat(c, v > 0 ? (i128)1 << 100 : -((i128)1 << 100), bits, out_sgn);
    }
    r = v << sh;
  } else {
    int s = -sh;
    if (s > bits + 1) s = bits + 1;
    r = rnd ? (v + ((i128)1 << (s - 1))) >> s : v >> s;
  }
  return satur ? sat(c, r, bits, out_sgn) : (uint64_t)r & ones(bits);
}
static inline uint64_t poly_mul(uint64_t a, uint64_t b, int bits) {   // carry-less product (2*bits wide, as far as 64 bits)
  uint64_t r = 0;
  for (int i = 0; i < bits; i++) if ((b >> i) & 1) r ^= a << i;
  return r;
}
static inline unsigned __int128 poly_mul64(uint64_t a, uint64_t b) {
  unsigned __int128 r = 0;
  for (int i = 0; i < 64; i++) if ((b >> i) & 1) r ^= (unsigned __int128)a << i;
  return r;
}
static inline uint64_t cls_e(uint64_t v, int bits) {
  int64_t s = sx(v, bits);
  uint64_t t = (uint64_t)(s ^ (s >> 63)) & ones(bits);   // bits equal to the sign become zeros
  int n = 0;
  for (int i = bits - 2; i >= 0 && !((t >> i) & 1); i--) n++;
  return (uint64_t)n;
}
static inline uint64_t clz_e(uint64_t v, int bits) {
  int n = 0;
  for (int i = bits - 1; i >= 0 && !((v >> i) & 1); i--) n++;
  return (uint64_t)n;
}

// ---------------------------------------------------------------------------- three registers, same type
static int int_same(Cpu *c, int opc, int u, int eb, i128 a, i128 b, uint64_t *r, uint64_t d) {
  int bits = eb * 8;
  i128 m = (i128)ones(bits);
  switch (opc) {
    case 0x00: *r = (uint64_t)((a + b) >> 1) & ones(bits); return 1;   // SHADD UHADD
    case 0x01: *r = sat(c, a + b, bits, !u); return 1;                 // SQADD UQADD
    case 0x02: *r = (uint64_t)((a + b + 1) >> 1) & ones(bits); return 1;   // SRHADD URHADD
    case 0x04: *r = (uint64_t)((a - b) >> 1) & ones(bits); return 1;   // SHSUB UHSUB
    case 0x05: *r = sat(c, a - b, bits, !u); return 1;                 // SQSUB UQSUB
    case 0x06: *r = a > b ? ones(bits) : 0; return 1;                  // CMGT CMHI
    case 0x07: *r = a >= b ? ones(bits) : 0; return 1;                 // CMGE CMHS
    case 0x08: case 0x09: case 0x0A: case 0x0B: {   // SSHL SQSHL SRSHL SQRSHL (and the U forms)
      int sh = (int)sx((uint64_t)b & 0xFF, 8);
      *r = eshift(c, a, bits, sh, opc & 2, opc & 1, !u);
      return 1;
    }
    case 0x0C: *r = (uint64_t)(a > b ? a : b) & ones(bits); return 1;   // SMAX UMAX
    case 0x0D: *r = (uint64_t)(a < b ? a : b) & ones(bits); return 1;   // SMIN UMIN
    case 0x0E: *r = (uint64_t)(a > b ? a - b : b - a) & ones(bits); return 1;   // SABD UABD
    case 0x0F: *r = (d + (uint64_t)(a > b ? a - b : b - a)) & ones(bits); return 1;   // SABA UABA
    case 0x10: *r = (uint64_t)(u ? a - b : a + b) & ones(bits); return 1;   // ADD SUB
    case 0x11: *r = u ? (((uint64_t)a & ones(bits)) == ((uint64_t)b & ones(bits)) ? ones(bits) : 0) : (((uint64_t)a & (uint64_t)b & ones(bits)) ? ones(bits) : 0); return 1;   // CMTST CMEQ
    case 0x12: *r = (u ? d - (uint64_t)(a * b) : d + (uint64_t)(a * b)) & ones(bits); return 1;   // MLA MLS
    case 0x13: *r = u ? poly_mul((uint64_t)a, (uint64_t)b, bits) & ones(bits) : (uint64_t)(a * b) & ones(bits); return 1;   // MUL PMUL
    case 0x16: {   // SQDMULH SQRDMULH
      i128 p = 2 * a * b;
      if (u) p += (i128)1 << (bits - 1);
      *r = sat(c, p >> bits, bits, 1);
      return 1;
    }
    default: (void)m; return 0;
  }
}
static void fp_same(Cpu *c, uint64_t pc, uint32_t op, int scalar) {
  int q = (op >> 30) & 1, u = (op >> 29) & 1, a = (op >> 23) & 1, sz = (op >> 22) & 1, rm = (op >> 16) & 31, rn = (op >> 5) & 31, rd = op & 31;
  int opc = (op >> 11) & 7, bits = sz ? 64 : 32, eb = bits / 8, n = scalar ? 1 : (q ? 16 : 8) / eb;
  if (!scalar && sz && !q) UNDEF();
  uint8_t x[16], y[16], d[16], r[16] = {0};
  vrd(c, rn, x); vrd(c, rm, y); vrd(c, rd, d);
  int key = (u << 4) | (a << 3) | opc;
  int pairwise = u && !a ? (opc == 0 || opc == 2 || opc == 6) : u && a ? (opc == 0 || opc == 6) : 0;
  if (scalar && pairwise) UNDEF();
  for (int i = 0; i < n; i++) {
    uint64_t e1, e2;
    if (pairwise) {
      int k = 2 * i;
      const uint8_t *src = k < n ? x : y;
      if (k >= n) k -= n;
      e1 = ge(src, k, eb); e2 = ge(src, k + 1, eb);
    } else { e1 = ge(x, i, eb); e2 = ge(y, i, eb); }
    uint64_t v;
    switch (key) {
      case 0x00: case 0x10: v = fp2(c, FMAXNM, e1, e2, bits); break;   // FMAXNM, FMAXNMP
      case 0x08: case 0x18: v = fp2(c, FMINNM, e1, e2, bits); break;   // FMINNM, FMINNMP
      case 0x01: v = fp_muladd(c, ge(d, i, eb), e1, e2, bits); break;  // FMLA
      case 0x09: v = fp_muladd(c, ge(d, i, eb), fneg(e1, bits), e2, bits); break;   // FMLS
      case 0x02: case 0x12: v = fp2(c, FADD, e1, e2, bits); break;     // FADD, FADDP
      case 0x0A: v = fp2(c, FSUB, e1, e2, bits); break;
      case 0x1A: v = fp2(c, FABD, e1, e2, bits); break;
      case 0x03: v = fp2(c, FMULX, e1, e2, bits); break;
      case 0x13: v = fp2(c, FMUL, e1, e2, bits); break;
      case 0x04: v = fp_cmpk(c, 0, e1, e2, bits) ? ones(bits) : 0; break;   // FCMEQ
      case 0x14: v = fp_cmpk(c, 1, e1, e2, bits) ? ones(bits) : 0; break;   // FCMGE
      case 0x1C: v = fp_cmpk(c, 2, e1, e2, bits) ? ones(bits) : 0; break;   // FCMGT
      case 0x15: v = fp_cmpk(c, 1, fabs_(e1, bits), fabs_(e2, bits), bits) ? ones(bits) : 0; break;   // FACGE
      case 0x1D: v = fp_cmpk(c, 2, fabs_(e1, bits), fabs_(e2, bits), bits) ? ones(bits) : 0; break;   // FACGT
      case 0x06: case 0x16: v = fp2(c, FMAX, e1, e2, bits); break;     // FMAX, FMAXP
      case 0x0E: case 0x1E: v = fp2(c, FMIN, e1, e2, bits); break;     // FMIN, FMINP
      case 0x07: v = fp_step(c, 0, e1, e2, bits); break;               // FRECPS
      case 0x0F: v = fp_step(c, 1, e1, e2, bits); break;               // FRSQRTS
      case 0x17: v = fp2(c, FDIV, e1, e2, bits); break;
      default: UNDEF();
    }
    pe(r, i, eb, v);
  }
  if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; }
  else vwr(c, rd, r, q);
}
static void three_same(Cpu *c, uint64_t pc, uint32_t op, int scalar) {
  int q = (op >> 30) & 1, u = (op >> 29) & 1, size = (op >> 22) & 3, rm = (op >> 16) & 31, rn = (op >> 5) & 31, rd = op & 31;
  int opc = (op >> 11) & 31;
  if (opc >= 0x18) { fp_same(c, pc, op, scalar); return; }
  if (opc == 0x03) {   // logical
    if (scalar) UNDEF();
    uint64_t x0 = c->vr[rn][0], x1 = c->vr[rn][1], y0 = c->vr[rm][0], y1 = c->vr[rm][1], d0 = c->vr[rd][0], d1 = c->vr[rd][1], r0, r1;
    switch ((u << 2) | size) {
      case 0: r0 = x0 & y0; r1 = x1 & y1; break;                     // AND
      case 1: r0 = x0 & ~y0; r1 = x1 & ~y1; break;                   // BIC
      case 2: r0 = x0 | y0; r1 = x1 | y1; break;                     // ORR
      case 3: r0 = x0 | ~y0; r1 = x1 | ~y1; break;                   // ORN
      case 4: r0 = x0 ^ y0; r1 = x1 ^ y1; break;                     // EOR
      case 5: r0 = (d0 & x0) | (~d0 & y0); r1 = (d1 & x1) | (~d1 & y1); break;   // BSL
      case 6: r0 = (x0 & y0) | (d0 & ~y0); r1 = (x1 & y1) | (d1 & ~y1); break;   // BIT
      default: r0 = (x0 & ~y0) | (d0 & y0); r1 = (x1 & ~y1) | (d1 & y1); break;  // BIF
    }
    c->vr[rd][0] = r0; c->vr[rd][1] = q ? r1 : 0;
    return;
  }
  int eb = 1 << size, n = scalar ? 1 : (q ? 16 : 8) / eb;
  if (!scalar && size == 3 && !q) UNDEF();
  if (scalar) {   // the scalar forms that exist
    int ok;
    switch (opc) {
      case 0x01: case 0x05: case 0x09: case 0x0B: ok = 1; break;             // SQADD SQSUB SQSHL SQRSHL (all sizes)
      case 0x06: case 0x07: case 0x08: case 0x0A: case 0x10: case 0x11: ok = size == 3; break;
      case 0x16: ok = size == 1 || size == 2; break;
      default: ok = 0;
    }
    if (!ok) UNDEF();
  }
  if ((opc == 0x12 || opc == 0x13 || opc == 0x0C || opc == 0x0D || opc == 0x0E || opc == 0x0F || opc == 0x00 || opc == 0x02 || opc == 0x04 || opc == 0x14 || opc == 0x15) && size == 3) UNDEF();
  if (opc == 0x13 && u && size != 0) UNDEF();
  if (opc == 0x16 && (size == 0 || size == 3)) UNDEF();
  uint8_t x[16], y[16], d[16], r[16] = {0};
  vrd(c, rn, x); vrd(c, rm, y); vrd(c, rd, d);
  int sgn = !u;
  if (opc == 0x10 || opc == 0x11 || opc == 0x12 || opc == 0x13) sgn = 0;
  if (opc == 0x16) sgn = 1;
  if (opc == 0x14 || opc == 0x15 || opc == 0x17) {   // SMAXP UMAXP SMINP UMINP ADDP
    if (opc == 0x17 && u) UNDEF();
    for (int i = 0; i < n; i++) {
      int k = 2 * i;
      const uint8_t *src = k < n ? x : y;
      if (k >= n) k -= n;
      i128 e1 = gse(src, k, eb, !u), e2 = gse(src, k + 1, eb, !u), v;
      if (opc == 0x17) v = e1 + e2;
      else if (opc == 0x14) v = e1 > e2 ? e1 : e2;
      else v = e1 < e2 ? e1 : e2;
      pe(r, i, eb, (uint64_t)v & ones(8 * eb));
    }
    vwr(c, rd, r, q);
    return;
  }
  for (int i = 0; i < n; i++) {
    uint64_t v;
    i128 a = gse(x, i, eb, sgn), b = gse(y, i, eb, (opc >= 0x08 && opc <= 0x0B) ? 1 : sgn);
    if (!int_same(c, opc, u, eb, a, b, &v, ge(d, i, eb))) UNDEF();
    pe(r, i, eb, v);
  }
  if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; }
  else vwr(c, rd, r, q);
}

// ---------------------------------------------------------------------------- three registers, different types
static void three_diff(Cpu *c, uint64_t pc, uint32_t op, int scalar) {
  int q = (op >> 30) & 1, u = (op >> 29) & 1, size = (op >> 22) & 3, rm = (op >> 16) & 31, rn = (op >> 5) & 31, rd = op & 31;
  int opc = (op >> 12) & 15;
  int eb = 1 << size, wb = 2 * eb, bits = 8 * eb;
  uint8_t x[16], y[16], d[16], r[16] = {0};
  vrd(c, rn, x); vrd(c, rm, y); vrd(c, rd, d);
  if (scalar) {
    if (u || !(opc == 9 || opc == 11 || opc == 13) || (size != 1 && size != 2)) UNDEF();
    i128 a = gse(x, 0, eb, 1), b = gse(y, 0, eb, 1);
    uint64_t p = sat(c, 2 * a * b, 2 * bits, 1);
    if (opc != 13) p = sat(c, opc == 9 ? (i128)sx(ge(d, 0, wb), 2 * bits) + (i128)sx(p, 2 * bits) : (i128)sx(ge(d, 0, wb), 2 * bits) - (i128)sx(p, 2 * bits), 2 * bits, 1);
    c->vr[rd][0] = p; c->vr[rd][1] = 0;
    return;
  }
  if (opc == 14) {   // PMULL, PMULL2
    if (u) UNDEF();
    if (size == 0) {
      for (int i = 0; i < 8; i++) pe(r, i, 2, poly_mul(ge(x, i + 8 * q, 1), ge(y, i + 8 * q, 1), 8) & 0xFFFF);
    } else if (size == 3) {   // 64 x 64 -> 128 (the crypto extension's)
      unsigned __int128 p = poly_mul64(c->vr[rn][q], c->vr[rm][q]);
      memcpy(r, &p, 16);
    } else UNDEF();
    vwr(c, rd, r, 1);
    return;
  }
  if (size == 3) UNDEF();
  if (opc == 15) UNDEF();
  int n = 8 / eb, half = q ? n : 0;   // source elements of the narrow type: the upper half for the "2" forms
  int sgn = !u;
  if ((opc == 9 || opc == 11 || opc == 13) && (u || size == 0)) UNDEF();
  if (opc == 4 || opc == 6) {   // ADDHN SUBHN RADDHN RSUBHN: wide + wide -> narrow halves
    for (int i = 0; i < n; i++) {
      uint64_t a = ge(x, i, wb), b = ge(y, i, wb);
      uint64_t s = opc == 4 ? a + b : a - b;
      if (u) s += 1ull << (bits - 1);
      if (wb == 8) { unsigned __int128 t = opc == 4 ? (unsigned __int128)a + b : (unsigned __int128)a - b; if (u) t += (unsigned __int128)1 << (bits - 1); s = (uint64_t)(t >> bits); }
      else s >>= bits;
      pe(r, i, eb, s & ones(bits));
    }
    if (q) { memcpy(r + 8, r, 8); memcpy(r, d, 8); }
    vwr(c, rd, r, q);
    return;
  }
  for (int i = 0; i < n; i++) {
    i128 a, b = gse(y, i + half, eb, sgn), acc = gse(d, i, wb, (opc == 9 || opc == 11) ? 1 : sgn), v;
    if (opc == 1 || opc == 3) a = gse(x, i, wb, sgn);   // the wide forms: Vn has wide elements
    else a = gse(x, i + half, eb, sgn);
    int wbits = 2 * bits;
    switch (opc) {
      case 0: v = a + b; break;                       // SADDL UADDL
      case 1: v = a + b; break;                       // SADDW UADDW
      case 2: v = a - b; break;                       // SSUBL USUBL
      case 3: v = a - b; break;                       // SSUBW USUBW
      case 5: v = acc + (a > b ? a - b : b - a); break;   // SABAL UABAL
      case 7: v = a > b ? a - b : b - a; break;       // SABDL UABDL
      case 8: v = acc + a * b; break;                 // SMLAL UMLAL
      case 10: v = acc - a * b; break;                // SMLSL UMLSL
      case 12: v = a * b; break;                      // SMULL UMULL
      case 9: case 11: case 13: {                     // SQDMLAL SQDMLSL SQDMULL
        i128 p = (i128)sx(sat(c, 2 * a * b, wbits, 1), wbits);
        if (opc == 13) { pe(r, i, wb, (uint64_t)p & ones(wbits)); continue; }
        pe(r, i, wb, sat(c, opc == 9 ? acc + p : acc - p, wbits, 1));
        continue;
      }
      default: UNDEF();
    }
    pe(r, i, wb, (uint64_t)v & ones(wbits));
  }
  vwr(c, rd, r, 1);
}

// ---------------------------------------------------------------------------- two registers, miscellaneous
static void two_misc(Cpu *c, uint64_t pc, uint32_t op, int scalar) {
  int q = (op >> 30) & 1, u = (op >> 29) & 1, size = (op >> 22) & 3, rn = (op >> 5) & 31, rd = op & 31;
  int opc = (op >> 12) & 31, eb = 1 << size, bits = 8 * eb;
  int n = scalar ? 1 : (q ? 16 : 8) / eb;
  uint8_t x[16], d[16], r[16] = {0};
  vrd(c, rn, x); vrd(c, rd, d);
  // floating point (size<1>: a, size<0>: double)
  if (opc >= 0x0C && opc != 0x12 && opc != 0x13 && opc != 0x14) {
    int a = (size >> 1) & 1, fb = (size & 1) ? 64 : 32, feb = fb / 8, fn = scalar ? 1 : (q ? 16 : 8) / feb;
    int key = (u << 6) | (a << 5) | opc;
    if (opc == 0x16 || opc == 0x17) {   // FCVTN, FCVTXN (narrow), FCVTL (lengthen)
      if (a) UNDEF();
      if (opc == 0x17) {
        if (u || scalar) UNDEF();
        int from = (size & 1) ? 32 : 16, to = (size & 1) ? 64 : 32, k = 128 / to;
        for (int i = 0; i < k; i++) pe(r, i, to / 8, fp_convert(c, ge(x, i + k * q, from / 8), from, to));
        vwr(c, rd, r, 1);
        return;
      }
      int from = (size & 1) ? 64 : 32, to = from / 2, k = scalar ? 1 : 64 / to;
      if (u && !(size & 1)) UNDEF();
      for (int i = 0; i < k; i++) {
        uint64_t e = ge(x, i, from / 8);
        pe(r, i, to / 8, u ? fp_cvt_odd(c, e) : fp_convert(c, e, from, to));
      }
      if (scalar) { c->vr[rd][0] = ge(r, 0, to / 8); c->vr[rd][1] = 0; return; }
      if (q) { memcpy(r + 8, r, 8); memcpy(r, d, 8); }
      vwr(c, rd, r, q);
      return;
    }
    if (!scalar && fb == 64 && !q) UNDEF();
    for (int i = 0; i < fn; i++) {
      uint64_t e = ge(x, i, feb), v;
      switch (key) {
        case 0x2C: v = fp_cmpk(c, 2, e, 0, fb) ? ones(fb) : 0; break;   // FCMGT #0
        case 0x2D: v = fp_cmpk(c, 0, e, 0, fb) ? ones(fb) : 0; break;   // FCMEQ #0
        case 0x2E: v = fp_cmpk(c, 2, 0, e, fb) ? ones(fb) : 0; break;   // FCMLT #0
        case 0x6C: v = fp_cmpk(c, 1, e, 0, fb) ? ones(fb) : 0; break;   // FCMGE #0
        case 0x6D: v = fp_cmpk(c, 1, 0, e, fb) ? ones(fb) : 0; break;   // FCMLE #0
        case 0x2F: if (scalar) UNDEF(); v = fabs_(e, fb); break;        // FABS
        case 0x6F: if (scalar) UNDEF(); v = fneg(e, fb); break;         // FNEG
        case 0x7F: if (scalar) UNDEF(); v = fp_sqrt(c, e, fb); break;   // FSQRT
        case 0x18: if (scalar) UNDEF(); v = fp_round_int(c, e, fb, 0); break;   // FRINTN
        case 0x38: if (scalar) UNDEF(); v = fp_round_int(c, e, fb, 1); break;   // FRINTP
        case 0x19: if (scalar) UNDEF(); v = fp_round_int(c, e, fb, 2); break;   // FRINTM
        case 0x39: if (scalar) UNDEF(); v = fp_round_int(c, e, fb, 3); break;   // FRINTZ
        case 0x58: if (scalar) UNDEF(); v = fp_round_int(c, e, fb, 4); break;   // FRINTA
        case 0x59: case 0x79: if (scalar) UNDEF(); v = fp_round_int(c, e, fb, (int)((c->fpcr >> 22) & 3)); break;   // FRINTX FRINTI
        case 0x1A: case 0x5A: v = fp_to_int(c, e, fb, 0, u, fb, 0); break;   // FCVTNS FCVTNU
        case 0x3A: case 0x7A: v = fp_to_int(c, e, fb, 1, u, fb, 0); break;   // FCVTPS FCVTPU
        case 0x1B: case 0x5B: v = fp_to_int(c, e, fb, 2, u, fb, 0); break;   // FCVTMS FCVTMU
        case 0x3B: case 0x7B: v = fp_to_int(c, e, fb, 3, u, fb, 0); break;   // FCVTZS FCVTZU
        case 0x1C: case 0x5C: v = fp_to_int(c, e, fb, 4, u, fb, 0); break;   // FCVTAS FCVTAU
        case 0x1D: case 0x5D: v = int_to_fp(c, e, fb, !u, fb, 0); break;     // SCVTF UCVTF
        case 0x3C: if (fb != 32 || scalar) UNDEF(); v = u_recpe((uint32_t)e); break;    // URECPE
        case 0x7C: if (fb != 32 || scalar) UNDEF(); v = u_rsqrte((uint32_t)e); break;   // URSQRTE
        case 0x3D: v = fp_recpe(c, e, fb); break;      // FRECPE
        case 0x7D: v = fp_rsqrte(c, e, fb); break;     // FRSQRTE
        case 0x3F: if (!scalar) UNDEF(); v = fp_recpx(c, e, fb); break;   // FRECPX
        default: UNDEF();
      }
      pe(r, i, feb, v);
    }
    if (scalar) { c->vr[rd][0] = ge(r, 0, feb); c->vr[rd][1] = 0; }
    else vwr(c, rd, r, q);
    return;
  }
  if (!scalar && size == 3 && !q && !(opc == 0x12 || opc == 0x13 || opc == 0x14)) UNDEF();
  switch (opc) {
    case 0x00: case 0x01: {   // REV64, REV32, REV16: reverse elements within 64/32/16-bit groups
      int grp = opc == 1 ? 2 : u ? 4 : 8;
      if (scalar || eb >= grp) UNDEF();
      int per = grp / eb;
      for (int i = 0; i < n; i++) pe(r, i, eb, ge(x, (i / per) * per + (per - 1 - i % per), eb));
      vwr(c, rd, r, q);
      return;
    }
    case 0x02: case 0x06: {   // SADDLP UADDLP SADALP UADALP
      if (scalar || size == 3) UNDEF();
      for (int i = 0; i < n / 2; i++) {
        i128 v = gse(x, 2 * i, eb, !u) + gse(x, 2 * i + 1, eb, !u);
        if (opc == 6) v += (i128)ge(d, i, 2 * eb);
        pe(r, i, 2 * eb, (uint64_t)v & ones(2 * bits));
      }
      vwr(c, rd, r, q);
      return;
    }
    case 0x03: {   // SUQADD USQADD: accumulate the other signedness, saturating
      for (int i = 0; i < n; i++) {
        i128 v = u ? gse(d, i, eb, 0) + gse(x, i, eb, 1) : gse(d, i, eb, 1) + gse(x, i, eb, 0);
        pe(r, i, eb, sat(c, v, bits, !u));
      }
      break;
    }
    case 0x04:   // CLS CLZ
      if (scalar || size == 3) UNDEF();
      for (int i = 0; i < n; i++) pe(r, i, eb, u ? clz_e(ge(x, i, eb), bits) : cls_e(ge(x, i, eb), bits));
      break;
    case 0x05:   // CNT, NOT, RBIT
    {
      int nb = q ? 16 : 8;   // bytes, whatever the size field (it selects the operation)
      if (scalar) UNDEF();
      if (!u) { if (size) UNDEF(); for (int i = 0; i < nb; i++) pe(r, i, 1, (uint64_t)__builtin_popcount((unsigned)ge(x, i, 1))); }
      else if (size == 0) { for (int i = 0; i < nb; i++) pe(r, i, 1, ~ge(x, i, 1) & 0xFF); }
      else if (size == 1) { for (int i = 0; i < nb; i++) pe(r, i, 1, rbit64(ge(x, i, 1)) >> 56); }
      else UNDEF();
      break;
    }
    case 0x07:   // SQABS SQNEG
      for (int i = 0; i < n; i++) { i128 v = gse(x, i, eb, 1); pe(r, i, eb, sat(c, u ? -v : (v < 0 ? -v : v), bits, 1)); }
      break;
    case 0x08: case 0x09: case 0x0A: {   // CMGT CMGE / CMEQ CMLE / CMLT (with zero)
      if (scalar && size != 3) UNDEF();
      if (opc == 0x0A && u) UNDEF();
      for (int i = 0; i < n; i++) {
        i128 v = gse(x, i, eb, 1);
        int t = opc == 8 ? (u ? v >= 0 : v > 0) : opc == 9 ? (u ? v <= 0 : v == 0) : v < 0;
        pe(r, i, eb, t ? ones(bits) : 0);
      }
      break;
    }
    case 0x0B:   // ABS NEG
      if (scalar && size != 3) UNDEF();
      for (int i = 0; i < n; i++) { i128 v = gse(x, i, eb, 1); pe(r, i, eb, (uint64_t)(u ? -v : (v < 0 ? -v : v)) & ones(bits)); }
      break;
    case 0x12: case 0x14: {   // XTN SQXTUN / SQXTN UQXTN: narrow
      if (size == 3) UNDEF();
      int k = scalar ? 1 : 8 / eb;
      for (int i = 0; i < k; i++) {
        i128 v = gse(x, i, 2 * eb, opc == 0x12 ? 1 : !u);
        uint64_t e;
        if (opc == 0x12 && !u) { if (scalar) UNDEF(); e = (uint64_t)v & ones(bits); }   // XTN
        else e = sat(c, v, bits, opc == 0x14 && !u);   // SQXTUN (unsigned result), SQXTN, UQXTN
        pe(r, i, eb, e);
      }
      if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; return; }
      if (q) { memcpy(r + 8, r, 8); memcpy(r, d, 8); }
      vwr(c, rd, r, q);
      return;
    }
    case 0x13: {   // SHLL, SHLL2
      if (!u || scalar || size == 3) UNDEF();
      for (int i = 0; i < 8 / eb; i++) pe(r, i, 2 * eb, ge(x, i + q * (8 / eb), eb) << bits);
      vwr(c, rd, r, 1);
      return;
    }
    default: UNDEF();
  }
  if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; }
  else vwr(c, rd, r, q);
}

// ---------------------------------------------------------------------------- across lanes
static uint64_t fp_reduce(Cpu *c, int k, const uint8_t *x, int lo, int n, int bits) {
  if (n == 1) return ge(x, lo, bits / 8);
  uint64_t a = fp_reduce(c, k, x, lo, n / 2, bits), b = fp_reduce(c, k, x, lo + n / 2, n / 2, bits);
  return fp2(c, k, a, b, bits);
}
static void across(Cpu *c, uint64_t pc, uint32_t op) {
  int q = (op >> 30) & 1, u = (op >> 29) & 1, size = (op >> 22) & 3, rn = (op >> 5) & 31, rd = op & 31, opc = (op >> 12) & 31;
  uint8_t x[16];
  vrd(c, rn, x);
  if (opc == 0x0C || opc == 0x0F) {   // FMAXNMV FMINNMV FMAXV FMINV (single precision, 4 lanes)
    if (!u || !q || (size & 1)) UNDEF();
    int k = opc == 0x0C ? ((size >> 1) ? FMINNM : FMAXNM) : ((size >> 1) ? FMIN : FMAX);
    c->vr[rd][0] = fp_reduce(c, k, x, 0, 4, 32); c->vr[rd][1] = 0;
    return;
  }
  int eb = 1 << size, n = (q ? 16 : 8) / eb, bits = 8 * eb;
  if (size == 3 || (size == 2 && !q)) UNDEF();
  i128 acc;
  switch (opc) {
    case 0x03: acc = 0; for (int i = 0; i < n; i++) acc += gse(x, i, eb, !u); c->vr[rd][0] = (uint64_t)acc & ones(2 * bits); break;   // SADDLV UADDLV
    case 0x0A: acc = gse(x, 0, eb, !u); for (int i = 1; i < n; i++) { i128 v = gse(x, i, eb, !u); if (v > acc) acc = v; } c->vr[rd][0] = (uint64_t)acc & ones(bits); break;
    case 0x1A: acc = gse(x, 0, eb, !u); for (int i = 1; i < n; i++) { i128 v = gse(x, i, eb, !u); if (v < acc) acc = v; } c->vr[rd][0] = (uint64_t)acc & ones(bits); break;
    case 0x1B: if (u) UNDEF(); acc = 0; for (int i = 0; i < n; i++) acc += gse(x, i, eb, 0); c->vr[rd][0] = (uint64_t)acc & ones(bits); break;   // ADDV
    default: UNDEF();
  }
  c->vr[rd][1] = 0;
}

// ---------------------------------------------------------------------------- copy, permute, extract, table lookup
static void simd_copy(Cpu *c, uint64_t pc, uint32_t op, int scalar) {
  int q = (op >> 30) & 1, opbit = (op >> 29) & 1, imm5 = (op >> 16) & 31, imm4 = (op >> 11) & 15, rn = (op >> 5) & 31, rd = op & 31;
  int size = __builtin_ctz((unsigned)imm5 | 32);
  if (size > 3) UNDEF();
  int eb = 1 << size, idx = imm5 >> (size + 1);
  uint8_t x[16], r[16] = {0};
  vrd(c, rn, x);
  if (scalar) {   // DUP (element), scalar: MOV Bd/Hd/Sd/Dd, Vn.T[i]
    if (opbit || imm4) UNDEF();
    c->vr[rd][0] = ge(x, idx, eb); c->vr[rd][1] = 0;
    return;
  }
  if (opbit) {   // INS (element)
    if (!q) UNDEF();
    uint8_t d[16];
    vrd(c, rd, d);
    pe(d, idx, eb, ge(x, imm4 >> size, eb));
    vwr(c, rd, d, 1);
    return;
  }
  switch (imm4) {
    case 0: {   // DUP (element)
      if (size == 3 && !q) UNDEF();
      uint64_t e = ge(x, idx, eb);
      for (int i = 0; i < (q ? 16 : 8) / eb; i++) pe(r, i, eb, e);
      vwr(c, rd, r, q);
      return;
    }
    case 1: {   // DUP (general)
      if (size == 3 && !q) UNDEF();
      uint64_t e = xr(c, rn) & ones(8 * eb);
      for (int i = 0; i < (q ? 16 : 8) / eb; i++) pe(r, i, eb, e);
      vwr(c, rd, r, q);
      return;
    }
    case 3: {   // INS (general)
      if (!q) UNDEF();
      uint8_t d[16];
      vrd(c, rd, d);
      pe(d, idx, eb, xr(c, rn));
      vwr(c, rd, d, 1);
      return;
    }
    case 5: {   // SMOV
      if (size == 3 || (size == 2 && !q)) UNDEF();
      uint64_t v = (uint64_t)sx(ge(x, idx, eb), 8 * eb);
      xw(c, rd, q ? v : (uint32_t)v);
      return;
    }
    case 7: {   // UMOV
      if ((size == 3) != q) UNDEF();
      xw(c, rd, ge(x, idx, eb));
      return;
    }
    default: UNDEF();
  }
}
static void permute(Cpu *c, uint64_t pc, uint32_t op) {
  int q = (op >> 30) & 1, size = (op >> 22) & 3, rm = (op >> 16) & 31, rn = (op >> 5) & 31, rd = op & 31, opc = (op >> 12) & 7;
  if (size == 3 && !q) UNDEF();
  int eb = 1 << size, n = (q ? 16 : 8) / eb, part = (opc >> 2) & 1;
  uint8_t x[16], y[16], r[16] = {0};
  vrd(c, rn, x); vrd(c, rm, y);
  switch (opc & 3) {
    case 1:   // UZP1 UZP2
      for (int i = 0; i < n; i++) { int k = 2 * i + part; pe(r, i, eb, k < n ? ge(x, k, eb) : ge(y, k - n, eb)); }
      break;
    case 2:   // TRN1 TRN2
      for (int i = 0; i < n / 2; i++) { pe(r, 2 * i, eb, ge(x, 2 * i + part, eb)); pe(r, 2 * i + 1, eb, ge(y, 2 * i + part, eb)); }
      break;
    case 3: {   // ZIP1 ZIP2
      int base = part * n / 2;
      for (int i = 0; i < n / 2; i++) { pe(r, 2 * i, eb, ge(x, base + i, eb)); pe(r, 2 * i + 1, eb, ge(y, base + i, eb)); }
      break;
    }
    default: UNDEF();
  }
  vwr(c, rd, r, q);
}
static void ext_tbl(Cpu *c, uint64_t pc, uint32_t op) {
  int q = (op >> 30) & 1, rm = (op >> 16) & 31, rn = (op >> 5) & 31, rd = op & 31;
  uint8_t r[16] = {0};
  if ((op >> 29) & 1) {   // EXT
    int pos = (op >> 11) & 15;
    if (!q && pos >= 8) UNDEF();
    uint8_t cat[32];
    int nb = q ? 16 : 8;
    memcpy(cat, c->vr[rn], nb); memcpy(cat + nb, c->vr[rm], nb);
    memcpy(r, cat + pos, nb);
    vwr(c, rd, r, q);
    return;
  }
  // TBL, TBX
  int len = ((op >> 13) & 3) + 1, tbx = (op >> 12) & 1;
  uint8_t table[64], idx[16], d[16];
  for (int i = 0; i < len; i++) memcpy(table + 16 * i, c->vr[(rn + i) & 31], 16);
  vrd(c, rm, idx); vrd(c, rd, d);
  for (int i = 0; i < (q ? 16 : 8); i++) r[i] = idx[i] < 16 * len ? table[idx[i]] : tbx ? d[i] : 0;
  vwr(c, rd, r, q);
}

// ---------------------------------------------------------------------------- modified immediate
static void mod_imm(Cpu *c, uint64_t pc, uint32_t op) {
  int q = (op >> 30) & 1, opb = (op >> 29) & 1, cmode = (op >> 12) & 15, o2 = (op >> 11) & 1, rd = op & 31;
  uint32_t imm8 = ((op >> 16) & 7) << 5 | ((op >> 5) & 31);
  uint64_t imm;
  if (o2) UNDEF();   // (FMOV half precision: ARMv8.2)
  switch (cmode >> 1) {
    case 0: case 1: case 2: case 3: { uint64_t w = (uint64_t)imm8 << (8 * (cmode >> 1)); imm = w | (w << 32); break; }
    case 4: case 5: { uint64_t h = (uint64_t)imm8 << (8 * ((cmode >> 1) & 1)); imm = h | (h << 16) | (h << 32) | (h << 48); break; }
    case 6: { uint64_t w = (cmode & 1) ? ((uint64_t)imm8 << 16) | 0xFFFF : ((uint64_t)imm8 << 8) | 0xFF; imm = w | (w << 32); break; }
    default:
      if (!(cmode & 1)) {
        if (!opb) { imm = imm8 * 0x0101010101010101ull; }
        else { imm = 0; for (int i = 0; i < 8; i++) if ((imm8 >> i) & 1) imm |= 0xFFull << (8 * i); }
      } else {
        if (!opb) { uint64_t w = fexpand_imm(imm8, 32); imm = w | (w << 32); }
        else { if (!q) UNDEF(); imm = fexpand_imm(imm8, 64); }
        c->vr[rd][0] = imm; c->vr[rd][1] = q ? imm : 0;
        return;
      }
      c->vr[rd][0] = imm; c->vr[rd][1] = q ? imm : 0;   // MOVI (8-bit, 64-bit)
      return;
  }
  int orr_bic = (cmode < 12) && (cmode & 1);   // ORR/BIC: 0xx1, 10x1
  uint64_t lo = c->vr[rd][0], hi = c->vr[rd][1];
  if (orr_bic) {
    if (!opb) { lo |= imm; hi |= imm; } else { lo &= ~imm; hi &= ~imm; }
  } else { lo = opb ? ~imm : imm; hi = lo; }   // MOVI, MVNI
  c->vr[rd][0] = lo; c->vr[rd][1] = q ? hi : 0;
}

// ---------------------------------------------------------------------------- shift by immediate
static void shift_imm(Cpu *c, uint64_t pc, uint32_t op, int scalar) {
  int q = (op >> 30) & 1, u = (op >> 29) & 1, immh = (op >> 19) & 15, immb = (op >> 16) & 7, opc = (op >> 11) & 31, rn = (op >> 5) & 31, rd = op & 31;
  if (!immh) UNDEF();
  int size = 31 - __builtin_clz((unsigned)immh), eb = 1 << size, bits = 8 * eb;
  int immhb = (immh << 3) | immb, rsh = 2 * bits - immhb, lsh = immhb - bits;
  uint8_t x[16], d[16], r[16] = {0};
  vrd(c, rn, x); vrd(c, rd, d);
  int narrow = opc >= 0x10 && opc <= 0x13;
  if (opc == 0x14) {   // SSHLL USHLL (SXTL, UXTL)
    if (scalar || size == 3) UNDEF();
    for (int i = 0; i < 8 / eb; i++) pe(r, i, 2 * eb, (uint64_t)(gse(x, i + q * (8 / eb), eb, !u) << lsh) & ones(2 * bits));
    vwr(c, rd, r, 1);
    return;
  }
  if (narrow) {   // SHRN RSHRN SQSHRN SQRSHRN SQSHRUN SQRSHRUN UQSHRN UQRSHRN: double-width source elements
    if (size == 3) UNDEF();
    int k = scalar ? 1 : 8 / eb, rnd = opc & 1, sh = rsh;
    for (int i = 0; i < k; i++) {
      uint64_t e;
      if (opc <= 0x11 && !u) {   // SHRN RSHRN
        if (scalar) UNDEF();
        e = eshift(c, gse(x, i, 2 * eb, 0), 2 * bits, -sh, rnd, 0, 0) & ones(bits);
      } else if (opc <= 0x11) {   // SQSHRUN SQRSHRUN: signed in, unsigned out
        i128 v = gse(x, i, 2 * eb, 1), t = rnd ? (v + ((i128)1 << (sh - 1))) >> sh : v >> sh;
        e = sat(c, t, bits, 0);
      } else {   // SQSHRN SQRSHRN UQSHRN UQRSHRN
        i128 v = gse(x, i, 2 * eb, !u), t = rnd ? (v + ((i128)1 << (sh - 1))) >> sh : v >> sh;
        e = sat(c, t, bits, !u);
      }
      pe(r, i, eb, e);
    }
    if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; return; }
    if (q) { memcpy(r + 8, r, 8); memcpy(r, d, 8); }
    vwr(c, rd, r, q);
    return;
  }
  if (opc == 0x1C || opc == 0x1F) {   // SCVTF UCVTF FCVTZS FCVTZU (fixed point)
    if (size < 2) UNDEF();
    int n = scalar ? 1 : (q ? 16 : 8) / eb;
    if (!scalar && size == 3 && !q) UNDEF();
    for (int i = 0; i < n; i++) {
      uint64_t e = ge(x, i, eb);
      pe(r, i, eb, opc == 0x1C ? int_to_fp(c, e, bits, !u, bits, rsh) : fp_to_int(c, e, bits, 3, u, bits, rsh));
    }
    if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; } else vwr(c, rd, r, q);
    return;
  }
  if (scalar && size != 3 && !(opc == 0x0C || opc == 0x0E)) UNDEF();
  if (!scalar && size == 3 && !q) UNDEF();
  int n = scalar ? 1 : (q ? 16 : 8) / eb;
  for (int i = 0; i < n; i++) {
    i128 v = gse(x, i, eb, !u);
    uint64_t de = ge(d, i, eb), e;
    switch (opc) {
      case 0x00: e = eshift(c, v, bits, -rsh, 0, 0, 0); break;                     // SSHR USHR
      case 0x02: e = (de + eshift(c, v, bits, -rsh, 0, 0, 0)) & ones(bits); break;   // SSRA USRA
      case 0x04: e = eshift(c, v, bits, -rsh, 1, 0, 0); break;                     // SRSHR URSHR
      case 0x06: e = (de + eshift(c, v, bits, -rsh, 1, 0, 0)) & ones(bits); break;   // SRSRA URSRA
      case 0x08: {   // SRI
        if (!u) UNDEF();
        uint64_t m = rsh >= bits ? 0 : ones(bits) >> rsh;
        e = (de & ~m) | ((rsh >= bits ? 0 : ge(x, i, eb) >> rsh) & m);
        break;
      }
      case 0x0A: {   // SHL SLI
        uint64_t s = (ge(x, i, eb) << lsh) & ones(bits);
        e = u ? (de & ~(ones(bits) << lsh & ones(bits))) | s : s;
        break;
      }
      case 0x0C: if (!u) UNDEF(); e = eshift(c, gse(x, i, eb, 1), bits, lsh, 0, 1, 0); break;   // SQSHLU
      case 0x0E: e = eshift(c, v, bits, lsh, 0, 1, !u); break;                     // SQSHL UQSHL (immediate)
      default: UNDEF();
    }
    pe(r, i, eb, e);
  }
  if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; } else vwr(c, rd, r, q);
}

// ---------------------------------------------------------------------------- by element
static void by_elem(Cpu *c, uint64_t pc, uint32_t op, int scalar) {
  int q = (op >> 30) & 1, u = (op >> 29) & 1, size = (op >> 22) & 3, l = (op >> 21) & 1, m = (op >> 20) & 1;
  int rm = (op >> 16) & 15, opc = (op >> 12) & 15, h = (op >> 11) & 1, rn = (op >> 5) & 31, rd = op & 31;
  int fp = !u ? (opc == 1 || opc == 5 || opc == 9) : opc == 9;
  int idx, eb;
  if (fp) {
    if (size == 2) { idx = (h << 1) | l; rm |= m << 4; eb = 4; }
    else if (size == 3) { if (l) UNDEF(); idx = h; rm |= m << 4; eb = 8; }
    else UNDEF();   // (half precision: ARMv8.2)
  } else {
    if (size == 1) { idx = (h << 2) | (l << 1) | m; eb = 2; }
    else if (size == 2) { idx = (h << 1) | l; rm |= m << 4; eb = 4; }
    else UNDEF();
  }
  int bits = 8 * eb;
  uint8_t x[16], y[16], d[16], r[16] = {0};
  vrd(c, rn, x); vrd(c, rm, y); vrd(c, rd, d);
  if (fp) {
    int n = scalar ? 1 : (q ? 16 : 8) / eb;
    if (!scalar && eb == 8 && !q) UNDEF();
    uint64_t b = ge(y, idx, eb);
    for (int i = 0; i < n; i++) {
      uint64_t a = ge(x, i, eb), v;
      if (u) v = fp2(c, FMULX, a, b, bits);
      else if (opc == 9) v = fp2(c, FMUL, a, b, bits);
      else v = fp_muladd(c, ge(d, i, eb), opc == 5 ? fneg(a, bits) : a, b, bits);
      pe(r, i, eb, v);
    }
    if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; } else vwr(c, rd, r, q);
    return;
  }
  int longop = opc == 2 || opc == 3 || opc == 6 || opc == 7 || opc == 10 || opc == 11;
  if (longop) {
    if (u && (opc == 3 || opc == 7 || opc == 11)) UNDEF();
    int k = scalar ? 1 : 8 / eb, half = scalar ? 0 : q * k, wbits = 2 * bits;
    if (scalar && !(opc == 3 || opc == 7 || opc == 11)) UNDEF();
    int sgn = !u || opc == 3 || opc == 7 || opc == 11;
    i128 b = gse(y, idx, eb, sgn);
    for (int i = 0; i < k; i++) {
      i128 a = gse(x, i + half, eb, sgn), acc = gse(d, i, 2 * eb, sgn), v;
      switch (opc) {
        case 2: v = acc + a * b; break;     // SMLAL UMLAL
        case 6: v = acc - a * b; break;     // SMLSL UMLSL
        case 10: v = a * b; break;          // SMULL UMULL
        default: {                          // SQDMLAL SQDMLSL SQDMULL
          i128 p = (i128)sx(sat(c, 2 * a * b, wbits, 1), wbits);
          uint64_t e = opc == 11 ? (uint64_t)p & ones(wbits) : sat(c, opc == 3 ? acc + p : acc - p, wbits, 1);
          pe(r, i, 2 * eb, e);
          continue;
        }
      }
      pe(r, i, 2 * eb, (uint64_t)v & ones(wbits));
    }
    if (scalar) { c->vr[rd][0] = ge(r, 0, 2 * eb); c->vr[rd][1] = 0; } else vwr(c, rd, r, 1);
    return;
  }
  int n = scalar ? 1 : (q ? 16 : 8) / eb;
  if (scalar && opc != 12 && opc != 13) UNDEF();
  i128 b = gse(y, idx, eb, 1);
  for (int i = 0; i < n; i++) {
    i128 a = gse(x, i, eb, 1);
    uint64_t de = ge(d, i, eb), e;
    switch (opc) {
      case 0: if (!u) UNDEF(); e = (de + (uint64_t)(a * b)) & ones(bits); break;   // MLA
      case 4: if (!u) UNDEF(); e = (de - (uint64_t)(a * b)) & ones(bits); break;   // MLS
      case 8: if (u) UNDEF(); e = (uint64_t)(a * b) & ones(bits); break;           // MUL
      case 12: case 13: {   // SQDMULH SQRDMULH
        if (u) UNDEF();
        i128 p = 2 * a * b;
        if (opc == 13) p += (i128)1 << (bits - 1);
        e = sat(c, p >> bits, bits, 1);
        break;
      }
      default: UNDEF();
    }
    pe(r, i, eb, e);
  }
  if (scalar) { c->vr[rd][0] = ge(r, 0, eb); c->vr[rd][1] = 0; } else vwr(c, rd, r, q);
}

// scalar pairwise: ADDP (doubleword), FADDP FMAXP FMINP FMAXNMP FMINNMP (two elements)
static void scalar_pairwise(Cpu *c, uint64_t pc, uint32_t op) {
  int u = (op >> 29) & 1, size = (op >> 22) & 3, rn = (op >> 5) & 31, rd = op & 31, opc = (op >> 12) & 31;
  if (!u) {
    if (opc != 0x1B || size != 3) UNDEF();
    c->vr[rd][0] = c->vr[rn][0] + c->vr[rn][1]; c->vr[rd][1] = 0;
    return;
  }
  int bits = (size & 1) ? 64 : 32, a = size >> 1, k;
  uint64_t e1 = bits == 64 ? c->vr[rn][0] : c->vr[rn][0] & 0xFFFFFFFF, e2 = bits == 64 ? c->vr[rn][1] : c->vr[rn][0] >> 32;
  switch (opc) {
    case 0x0C: k = a ? FMINNM : FMAXNM; break;
    case 0x0D: if (a) UNDEF(); k = FADD; break;
    case 0x0F: k = a ? FMIN : FMAX; break;
    default: UNDEF();
  }
  c->vr[rd][0] = fp2(c, k, e1, e2, bits); c->vr[rd][1] = 0;
}

// ---------------------------------------------------------------------------- structure loads and stores
void a64_simd_ldst(Cpu *c, uint64_t pc, uint32_t op) {
  int q = (op >> 30) & 1, l = (op >> 22) & 1, post = (op >> 23) & 1, rm = (op >> 16) & 31, rn = (op >> 5) & 31, rt = op & 31;
  int size = (op >> 10) & 3;
  uint64_t addr = xs(c, rn), total = 0;
  if (!((op >> 24) & 1)) {   // multiple structures
    if ((op >> 21) & 1 || (!post && rm)) UNDEF();
    int opc = (op >> 12) & 15, rpt, selem;
    switch (opc) {
      case 0: rpt = 1; selem = 4; break;
      case 2: rpt = 4; selem = 1; break;
      case 4: rpt = 1; selem = 3; break;
      case 6: rpt = 3; selem = 1; break;
      case 7: rpt = 1; selem = 1; break;
      case 8: rpt = 1; selem = 2; break;
      case 10: rpt = 2; selem = 1; break;
      default: UNDEF();
    }
    if (size == 3 && !q && selem != 1) UNDEF();
    int eb = 1 << size, n = (q ? 16 : 8) / eb;
    uint64_t a = addr;
    for (int r = 0; r < rpt; r++)
      for (int e = 0; e < n; e++)
        for (int s = 0; s < selem; s++) {
          int t = (rt + r + s) & 31;
          uint8_t *p = (uint8_t *)c->vr[t] + e * eb;
          if (l) { uint64_t v = ldn(a, eb); memcpy(p, &v, eb); }
          else { uint64_t v = 0; memcpy(&v, p, eb); stn(a, eb, v); }
          a += eb;
        }
    if (l && !q) for (int r = 0; r < rpt * selem; r++) c->vr[(rt + r) & 31][1] = 0;
    total = a - addr;
  } else {   // single structure (one lane, or replicated to all lanes)
    int opc = (op >> 13) & 7, s = (op >> 12) & 1, r = (op >> 21) & 1;
    int selem = (((opc & 1) << 1) | r) + 1, scale = opc >> 1, idx, eb;
    if (!post && rm) UNDEF();
    if (scale == 3) {   // LD1R..LD4R
      if (!l || s) UNDEF();
      eb = 1 << size;
      uint64_t a = addr;
      for (int k = 0; k < selem; k++) {
        uint64_t v = ldn(a, eb);
        uint8_t buf[16];
        for (int i = 0; i < 16 / eb; i++) memcpy(buf + i * eb, &v, eb);
        vwr(c, (rt + k) & 31, buf, q);
        a += eb;
      }
      total = a - addr;
    } else {
      switch (scale) {
        case 0: eb = 1; idx = (q << 3) | (s << 2) | size; break;
        case 1: if (size & 1) UNDEF(); eb = 2; idx = (q << 2) | (s << 1) | (size >> 1); break;
        default:
          if (size == 0) { eb = 4; idx = (q << 1) | s; }
          else if (size == 1 && !s) { eb = 8; idx = q; }
          else UNDEF();
      }
      uint64_t a = addr;
      for (int k = 0; k < selem; k++) {
        uint8_t *p = (uint8_t *)c->vr[(rt + k) & 31] + idx * eb;
        if (l) { uint64_t v = ldn(a, eb); memcpy(p, &v, eb); }
        else { uint64_t v = 0; memcpy(&v, p, eb); stn(a, eb, v); }
        a += eb;
      }
      total = a - addr;
    }
  }
  if (post) xws(c, rn, addr + (rm == 31 ? total : xr(c, rm)));
}

// ---------------------------------------------------------------------------- crypto (AES, SHA-1, SHA-256)
static const uint8_t AES_SBOX[256] = {
  0x63,0x7c,0x77,0x7b,0xf2,0x6b,0x6f,0xc5,0x30,0x01,0x67,0x2b,0xfe,0xd7,0xab,0x76,0xca,0x82,0xc9,0x7d,0xfa,0x59,0x47,0xf0,0xad,0xd4,0xa2,0xaf,0x9c,0xa4,0x72,0xc0,
  0xb7,0xfd,0x93,0x26,0x36,0x3f,0xf7,0xcc,0x34,0xa5,0xe5,0xf1,0x71,0xd8,0x31,0x15,0x04,0xc7,0x23,0xc3,0x18,0x96,0x05,0x9a,0x07,0x12,0x80,0xe2,0xeb,0x27,0xb2,0x75,
  0x09,0x83,0x2c,0x1a,0x1b,0x6e,0x5a,0xa0,0x52,0x3b,0xd6,0xb3,0x29,0xe3,0x2f,0x84,0x53,0xd1,0x00,0xed,0x20,0xfc,0xb1,0x5b,0x6a,0xcb,0xbe,0x39,0x4a,0x4c,0x58,0xcf,
  0xd0,0xef,0xaa,0xfb,0x43,0x4d,0x33,0x85,0x45,0xf9,0x02,0x7f,0x50,0x3c,0x9f,0xa8,0x51,0xa3,0x40,0x8f,0x92,0x9d,0x38,0xf5,0xbc,0xb6,0xda,0x21,0x10,0xff,0xf3,0xd2,
  0xcd,0x0c,0x13,0xec,0x5f,0x97,0x44,0x17,0xc4,0xa7,0x7e,0x3d,0x64,0x5d,0x19,0x73,0x60,0x81,0x4f,0xdc,0x22,0x2a,0x90,0x88,0x46,0xee,0xb8,0x14,0xde,0x5e,0x0b,0xdb,
  0xe0,0x32,0x3a,0x0a,0x49,0x06,0x24,0x5c,0xc2,0xd3,0xac,0x62,0x91,0x95,0xe4,0x79,0xe7,0xc8,0x37,0x6d,0x8d,0xd5,0x4e,0xa9,0x6c,0x56,0xf4,0xea,0x65,0x7a,0xae,0x08,
  0xba,0x78,0x25,0x2e,0x1c,0xa6,0xb4,0xc6,0xe8,0xdd,0x74,0x1f,0x4b,0xbd,0x8b,0x8a,0x70,0x3e,0xb5,0x66,0x48,0x03,0xf6,0x0e,0x61,0x35,0x57,0xb9,0x86,0xc1,0x1d,0x9e,
  0xe1,0xf8,0x98,0x11,0x69,0xd9,0x8e,0x94,0x9b,0x1e,0x87,0xe9,0xce,0x55,0x28,0xdf,0x8c,0xa1,0x89,0x0d,0xbf,0xe6,0x42,0x68,0x41,0x99,0x2d,0x0f,0xb0,0x54,0xbb,0x16};
static uint8_t aes_inv_sbox[256];
static uint8_t gmul(uint8_t a, uint8_t b) {
  uint8_t p = 0;
  for (int i = 0; i < 8; i++) { if (b & 1) p ^= a; uint8_t hi = a & 0x80; a <<= 1; if (hi) a ^= 0x1B; b >>= 1; }
  return p;
}
static void aes_op(Cpu *c, uint64_t pc, uint32_t op) {
  int opc = (op >> 12) & 31, rn = (op >> 5) & 31, rd = op & 31;
  if ((op >> 22) & 3) UNDEF();
  static int inited;
  if (!inited) { for (int i = 0; i < 256; i++) aes_inv_sbox[AES_SBOX[i]] = (uint8_t)i; inited = 1; }
  uint8_t s[16], k[16], t[16];
  vrd(c, rd, s); vrd(c, rn, k);
  switch (opc) {
    case 4: case 5: {   // AESE, AESD: AddRoundKey, (Inv)ShiftRows, (Inv)SubBytes
      for (int i = 0; i < 16; i++) s[i] ^= k[i];
      for (int i = 0; i < 16; i++) {
        int col = i / 4, row = i % 4;
        int from = opc == 4 ? ((col + row) % 4) * 4 + row : ((col - row + 4) % 4) * 4 + row;
        t[i] = opc == 4 ? AES_SBOX[s[from]] : aes_inv_sbox[s[from]];
      }
      vwr(c, rd, t, 1);
      return;
    }
    case 6: case 7: {   // AESMC, AESIMC
      vrd(c, rn, s);
      for (int col = 0; col < 4; col++) {
        uint8_t *a = s + 4 * col;
        for (int row = 0; row < 4; row++) {
          if (opc == 6) t[4 * col + row] = gmul(a[row], 2) ^ gmul(a[(row + 1) % 4], 3) ^ a[(row + 2) % 4] ^ a[(row + 3) % 4];
          else t[4 * col + row] = gmul(a[row], 14) ^ gmul(a[(row + 1) % 4], 11) ^ gmul(a[(row + 2) % 4], 13) ^ gmul(a[(row + 3) % 4], 9);
        }
      }
      vwr(c, rd, t, 1);
      return;
    }
    default: UNDEF();
  }
}
static inline uint32_t ror32(uint32_t v, int n) { return (v >> n) | (v << (32 - n)); }
static inline uint32_t rol32(uint32_t v, int n) { return (v << n) | (v >> (32 - n)); }
static void sha_op(Cpu *c, uint64_t pc, uint32_t op) {
  int rd = op & 31, rn = (op >> 5) & 31, rm = (op >> 16) & 31;
  uint32_t d[4], n[4], m[4], r[4];
  memcpy(d, c->vr[rd], 16); memcpy(n, c->vr[rn], 16); memcpy(m, c->vr[rm], 16);
  if ((op & 0xFF208C00) == 0x5E000000) {   // three registers
    int opc = (op >> 12) & 7;
    if (opc <= 2) {   // SHA1C SHA1P SHA1M: Qd = abcd, Sn = e, Vm = four schedule words
      uint32_t x[4] = {d[0], d[1], d[2], d[3]}, y = n[0];
      for (int i = 0; i < 4; i++) {
        uint32_t f = opc == 0 ? ((x[1] & x[2]) | (~x[1] & x[3])) : opc == 1 ? (x[1] ^ x[2] ^ x[3]) : ((x[1] & x[2]) | (x[1] & x[3]) | (x[2] & x[3]));
        y = y + rol32(x[0], 5) + f + m[i];
        x[1] = rol32(x[1], 30);
        uint32_t t = y; y = x[3]; x[3] = x[2]; x[2] = x[1]; x[1] = x[0]; x[0] = t;
      }
      memcpy(c->vr[rd], x, 16);
      return;
    }
    if (opc == 3) {   // SHA1SU0: (Vn<63:0>:Vd<127:64>) ^ Vd ^ Vm
      uint32_t a[4] = {d[2], d[3], n[0], n[1]};
      for (int i = 0; i < 4; i++) r[i] = a[i] ^ d[i] ^ m[i];
      memcpy(c->vr[rd], r, 16);
      return;
    }
    if (opc == 4 || opc == 5) {   // SHA256H (X = Vd, Y = Vn: X), SHA256H2 (X = Vn, Y = Vd: Y)
      uint32_t x[4], y[4];
      if (opc == 4) { memcpy(x, d, 16); memcpy(y, n, 16); } else { memcpy(x, n, 16); memcpy(y, d, 16); }
      for (int i = 0; i < 4; i++) {
        uint32_t ch = (y[0] & y[1]) ^ (~y[0] & y[2]);
        uint32_t maj = (x[0] & x[1]) ^ (x[0] & x[2]) ^ (x[1] & x[2]);
        uint32_t t = y[3] + (ror32(y[0], 6) ^ ror32(y[0], 11) ^ ror32(y[0], 25)) + ch + m[i];
        x[3] = t + x[3];
        y[3] = t + (ror32(x[0], 2) ^ ror32(x[0], 13) ^ ror32(x[0], 22)) + maj;
        uint32_t ty = y[3];
        y[3] = y[2]; y[2] = y[1]; y[1] = y[0]; y[0] = x[3];
        x[3] = x[2]; x[2] = x[1]; x[1] = x[0]; x[0] = ty;
      }
      memcpy(c->vr[rd], opc == 4 ? x : y, 16);
      return;
    }
    if (opc == 6) {   // SHA256SU1
      uint32_t t0[4] = {n[1], n[2], n[3], m[0]};
      for (int i = 0; i < 4; i++) {
        uint32_t e = i < 2 ? m[2 + i] : r[i - 2];
        r[i] = (ror32(e, 17) ^ ror32(e, 19) ^ (e >> 10)) + d[i] + t0[i];
      }
      memcpy(c->vr[rd], r, 16);
      return;
    }
    UNDEF();
  }
  int opc = (op >> 12) & 31;   // two registers
  if (opc == 0) { r[0] = rol32(n[0], 30); r[1] = r[2] = r[3] = 0; memcpy(c->vr[rd], r, 16); return; }   // SHA1H
  if (opc == 1) {   // SHA1SU1
    uint32_t t[4] = {d[0] ^ n[1], d[1] ^ n[2], d[2] ^ n[3], d[3]};
    r[0] = rol32(t[0], 1); r[1] = rol32(t[1], 1); r[2] = rol32(t[2], 1); r[3] = rol32(t[3], 1) ^ rol32(t[0], 2);
    memcpy(c->vr[rd], r, 16);
    return;
  }
  if (opc == 2) {   // SHA256SU0
    uint32_t t[4] = {d[1], d[2], d[3], n[0]};
    for (int i = 0; i < 4; i++) r[i] = d[i] + (ror32(t[i], 7) ^ ror32(t[i], 18) ^ (t[i] >> 3));
    memcpy(c->vr[rd], r, 16);
    return;
  }
  UNDEF();
}

// ---------------------------------------------------------------------------- the SIMD&FP encoding space
static void fpsimd(Cpu *c, uint64_t pc, uint32_t op) {
  int b30 = (op >> 30) & 1, b29 = (op >> 29) & 1, b28 = (op >> 28) & 1, b24 = (op >> 24) & 1, b23 = (op >> 23) & 1;
  int b21 = (op >> 21) & 1, b15 = (op >> 15) & 1, b11 = (op >> 11) & 1, b10 = (op >> 10) & 1;
  if (b28 && !b30) {   // floating point (x0x1 1110, x0x1 1111): bit 31 is sf in the conversions
    if (b29) UNDEF();
    fp_scalar(c, pc, op);
    return;
  }
  if (op >> 31) UNDEF();
  if (b28) {   // scalar Advanced SIMD (01x1 111x)
    if ((op & 0xFF208C00) == 0x5E000000 || (op & 0xFF3E0C00) == 0x5E280800) { sha_op(c, pc, op); return; }
    if (!b24) {
      if ((op & 0xDFE08400) == 0x5E000400) { simd_copy(c, pc, op, 1); return; }
      if (b21) {
        if (b10) { three_same(c, pc, op, 1); return; }
        if (!b11) { three_diff(c, pc, op, 1); return; }
        int k = (op >> 17) & 15;
        if (k == 0) { two_misc(c, pc, op, 1); return; }
        if (k == 8) { scalar_pairwise(c, pc, op); return; }
      }
      UNDEF();
    }
    if (!b10) { by_elem(c, pc, op, 1); return; }
    if (b23 || ((op >> 19) & 15) == 0) UNDEF();
    shift_imm(c, pc, op, 1);
    return;
  }
  // vector (0xx0 111x)
  if (!b24) {
    if (!b21) {
      if ((op & 0x9FE08400) == 0x0E000400) { simd_copy(c, pc, op, 0); return; }
      if (!b15 && !b10) {
        if (b29) { if (b23 || ((op >> 22) & 1)) UNDEF(); ext_tbl(c, pc, op); return; }   // EXT
        if (b11) { permute(c, pc, op); return; }                                           // UZP TRN ZIP
        if (b23 || ((op >> 22) & 1)) UNDEF();
        ext_tbl(c, pc, op);                                                                // TBL TBX
        return;
      }
      UNDEF();
    }
    if (b10) { three_same(c, pc, op, 0); return; }
    if (!b11) { three_diff(c, pc, op, 0); return; }
    int k = (op >> 17) & 15;
    if (k == 0) { two_misc(c, pc, op, 0); return; }
    if (k == 8) { across(c, pc, op); return; }
    if ((op & 0xFF3E0C00) == 0x4E280800) { aes_op(c, pc, op); return; }
    UNDEF();
  }
  if (!b10) { by_elem(c, pc, op, 0); return; }
  if (b23) UNDEF();
  if (((op >> 19) & 15) == 0) { mod_imm(c, pc, op); return; }
  shift_imm(c, pc, op, 0);
}

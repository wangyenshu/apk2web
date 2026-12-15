// AArch64 (ARMv8.0-A, A64) interpreter for arm64-v8a libraries: the base instruction set, the ARMv8.1 atomics, the
// floating-point and Advanced SIMD instructions (a64_fp.inc, a64_simd.inc). Guest addresses are WebAssembly
// linear-memory addresses, as for 32-bit code: a 64-bit pointer's low 32 bits (memory ends below 4 GB; the top byte
// of an address is ignored, as on Linux).
// Reference: Arm Architecture Reference Manual for A-profile architecture (DDI 0487), C4 (A64 instruction set
// encoding) and the instructions' pseudocode.
#include "emu.h"
#include <emscripten.h>
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

// data accesses, checked (emu.h mem_chk: the full 64-bit address); instruction fetches (fetch32) are not
#define A(a, n) mem_chk((a), (n))
static inline uint8_t ld8(uint64_t a) { return *(uint8_t *)A(a, 1); }
static inline uint16_t ld16(uint64_t a) { uint16_t v; memcpy(&v, (void *)A(a, 2), 2); return v; }
static inline uint32_t ld32(uint64_t a) { uint32_t v; memcpy(&v, (void *)A(a, 4), 4); return v; }
static inline uint64_t ld64(uint64_t a) { uint64_t v; memcpy(&v, (void *)A(a, 8), 8); return v; }
static inline void st8(uint64_t a, uint8_t v) { *(uint8_t *)A(a, 1) = v; }
static inline void st16(uint64_t a, uint16_t v) { memcpy((void *)A(a, 2), &v, 2); }
static inline void st32(uint64_t a, uint32_t v) { memcpy((void *)A(a, 4), &v, 4); }
static inline void st64(uint64_t a, uint64_t v) { memcpy((void *)A(a, 8), &v, 8); }
static inline uint32_t fetch32(uint64_t a) { uint32_t v; memcpy(&v, (void *)(uintptr_t)(uint32_t)a, 4); return v; }
static inline uint64_t ldn(uint64_t a, int bytes) {
  switch (bytes) { case 1: return ld8(a); case 2: return ld16(a); case 4: return ld32(a); default: return ld64(a); }
}
static inline void stn(uint64_t a, int bytes, uint64_t v) {
  switch (bytes) { case 1: st8(a, (uint8_t)v); break; case 2: st16(a, (uint16_t)v); break; case 4: st32(a, (uint32_t)v); break; default: st64(a, v); }
}

// registers: 31 is the zero register (xr, xw) or the stack pointer (xs, xws), by instruction
static inline uint64_t xr(Cpu *c, int n) { return n == 31 ? 0 : c->x[n]; }
static inline uint64_t xs(Cpu *c, int n) { return c->x[n]; }
static inline void xw(Cpu *c, int n, uint64_t v) { if (n != 31) c->x[n] = v; }
static inline void xws(Cpu *c, int n, uint64_t v) { c->x[n] = v; }
// a result of the operand size: 32-bit results are zero-extended into the X register
static inline void wr(Cpu *c, int n, int sf, uint64_t v) { xw(c, n, sf ? v : (uint32_t)v); }
static inline void wrs(Cpu *c, int n, int sf, uint64_t v) { xws(c, n, sf ? v : (uint32_t)v); }

static inline int64_t sx(uint64_t v, int bits) { return bits >= 64 ? (int64_t)v : (int64_t)(v << (64 - bits)) >> (64 - bits); }
static inline uint64_t ones(int bits) { return bits >= 64 ? ~0ull : (1ull << bits) - 1; }

void a64_undefined(Cpu *c, uint64_t pc, uint32_t op) {
  if (host_fault(c, pc, FAULT_ILL, pc)) return;   // (the app's SIGILL handler runs)
  fatal("undefined instruction %08x at %s: not an ARMv8.0-A (A64) instruction the emulator knows", op, elf_where((uint32_t)pc));
}
#define UNDEF() do { a64_undefined(c, pc, op); return; } while (0)

static inline int cond_holds(Cpu *c, int cc) {
  int r;
  switch (cc >> 1) {
    case 0: r = c->z; break;
    case 1: r = c->c; break;
    case 2: r = c->n; break;
    case 3: r = c->v; break;
    case 4: r = c->c && !c->z; break;
    case 5: r = c->n == c->v; break;
    case 6: r = c->n == c->v && !c->z; break;
    default: return 1;   // AL, NV
  }
  return (cc & 1) ? !r : r;
}
static inline void set_nzcv(Cpu *c, uint32_t nzcv) { c->n = (nzcv >> 3) & 1; c->z = (nzcv >> 2) & 1; c->c = (nzcv >> 1) & 1; c->v = nzcv & 1; }
static inline uint32_t get_nzcv(Cpu *c) { return (c->n << 3) | (c->z << 2) | (c->c << 1) | c->v; }

// a + b + cin at the operand size, setting the flags when s
static inline uint64_t add_with(Cpu *c, int sf, uint64_t a, uint64_t b, uint64_t cin, int s) {
  if (sf) {
    unsigned __int128 t = (unsigned __int128)a + b + cin;
    uint64_t r = (uint64_t)t;
    if (s) { c->n = r >> 63; c->z = r == 0; c->c = (uint32_t)(t >> 64); c->v = (uint32_t)(((a ^ r) & (b ^ r)) >> 63); }
    return r;
  }
  uint32_t x = (uint32_t)a, y = (uint32_t)b;
  uint64_t t = (uint64_t)x + y + cin;
  uint32_t r = (uint32_t)t;
  if (s) { c->n = r >> 31; c->z = r == 0; c->c = (uint32_t)(t >> 32); c->v = ((x ^ r) & (y ^ r)) >> 31; }
  return r;
}
static inline void logic_flags(Cpu *c, int sf, uint64_t r) {
  c->n = sf ? (uint32_t)(r >> 63) : (uint32_t)(r >> 31) & 1;
  c->z = sf ? r == 0 : (uint32_t)r == 0;
  c->c = 0; c->v = 0;
}
static inline uint64_t shift_reg(uint64_t v, int type, int amt, int sf) {
  int size = sf ? 64 : 32;
  if (!sf) v = (uint32_t)v;
  amt &= size - 1;
  if (!amt) return v;
  switch (type) {
    case 0: return sf ? v << amt : (uint32_t)(v << amt);
    case 1: return v >> amt;
    case 2: return sf ? (uint64_t)((int64_t)v >> amt) : (uint32_t)((int32_t)v >> amt);
    default: return sf ? (v >> amt) | (v << (64 - amt)) : (uint32_t)((v >> amt) | (v << (32 - amt)));
  }
}
static inline uint64_t extend_reg(uint64_t v, int option, int shift) {
  switch (option) {
    case 0: v = (uint8_t)v; break;
    case 1: v = (uint16_t)v; break;
    case 2: v = (uint32_t)v; break;
    case 4: v = (uint64_t)(int64_t)(int8_t)v; break;
    case 5: v = (uint64_t)(int64_t)(int16_t)v; break;
    case 6: v = (uint64_t)(int64_t)(int32_t)v; break;
    default: break;
  }
  return v << shift;
}
// the logical immediate (DecodeBitMasks with immediate = TRUE); 0 when reserved
static int logic_imm(uint32_t n, uint32_t imms, uint32_t immr, int sf, uint64_t *out) {
  uint32_t comb = (n << 6) | (~imms & 0x3F);
  if (!comb || (!sf && n)) return 0;
  int len = 31 - __builtin_clz(comb);
  if (len < 1) return 0;
  uint32_t esize = 1u << len, levels = esize - 1, s = imms & levels, r = immr & levels;
  if (s == levels) return 0;
  uint64_t e = ones((int)s + 1), em = ones((int)esize);
  if (r) e = ((e >> r) | (e << (esize - r))) & em;
  uint64_t v = 0;
  for (uint32_t i = 0; i < 64; i += esize) v |= e << i;
  *out = sf ? v : (uint32_t)v;
  return 1;
}

// ---------------------------------------------------------------------------- data processing (immediate)
static void dp_imm(Cpu *c, uint64_t pc, uint32_t op) {
  int sf = op >> 31, rd = op & 31, rn = (op >> 5) & 31;
  switch ((op >> 23) & 7) {
    case 0: case 1: {   // ADR, ADRP
      int64_t imm = sx(((op >> 5) & 0x7FFFF) << 2 | ((op >> 29) & 3), 21);
      xw(c, rd, (op >> 31) ? (pc & ~0xFFFull) + ((uint64_t)imm << 12) : pc + (uint64_t)imm);
      return;
    }
    case 2: {   // ADD/ADDS/SUB/SUBS (immediate)
      uint64_t imm = (op >> 10) & 0xFFF;
      if ((op >> 22) & 1) imm <<= 12;
      int sub = (op >> 30) & 1, s = (op >> 29) & 1;
      uint64_t a = xs(c, rn);
      uint64_t r = sub ? add_with(c, sf, a, ~imm, 1, s) : add_with(c, sf, a, imm, 0, s);
      if (s) wr(c, rd, sf, r); else wrs(c, rd, sf, r);
      return;
    }
    case 3: UNDEF();   // (MTE: ADDG, SUBG)
    case 4: {   // AND/ORR/EOR/ANDS (immediate)
      uint64_t imm;
      if (!logic_imm((op >> 22) & 1, (op >> 10) & 63, (op >> 16) & 63, sf, &imm)) UNDEF();
      uint64_t a = xr(c, rn), r;
      switch ((op >> 29) & 3) {
        case 0: r = a & imm; wrs(c, rd, sf, r); return;
        case 1: r = a | imm; wrs(c, rd, sf, r); return;
        case 2: r = a ^ imm; wrs(c, rd, sf, r); return;
        default: r = a & imm; if (!sf) r = (uint32_t)r; logic_flags(c, sf, r); wr(c, rd, sf, r); return;
      }
    }
    case 5: {   // MOVN, MOVZ, MOVK
      int hw = (op >> 21) & 3, opc = (op >> 29) & 3;
      if (!sf && hw > 1) UNDEF();
      uint64_t imm = (uint64_t)((op >> 5) & 0xFFFF) << (16 * hw);
      if (opc == 0) wr(c, rd, sf, ~imm);
      else if (opc == 2) wr(c, rd, sf, imm);
      else if (opc == 3) wr(c, rd, sf, (xr(c, rd) & ~(0xFFFFull << (16 * hw))) | imm);
      else UNDEF();
      return;
    }
    case 6: {   // SBFM, BFM, UBFM
      int opc = (op >> 29) & 3, n = (op >> 22) & 1, immr = (op >> 16) & 63, imms = (op >> 10) & 63;
      int size = sf ? 64 : 32;
      if (n != sf || opc == 3 || immr >= size || imms >= size) UNDEF();
      uint64_t src = xr(c, rn), dst = xr(c, rd), r;
      if (!sf) { src = (uint32_t)src; dst = (uint32_t)dst; }
      if (imms >= immr) {   // field Rn<imms:immr> to the bottom
        int w = imms - immr + 1;
        uint64_t f = (src >> immr) & ones(w);
        if (opc == 0) r = (uint64_t)sx(f, w);
        else if (opc == 1) r = (dst & ~ones(w)) | f;
        else r = f;
      } else {   // Rn<imms:0> to bit size-immr
        int w = imms + 1, at = size - immr;
        uint64_t f = src & ones(w);
        if (opc == 0) r = (uint64_t)sx(f, w) << at;
        else if (opc == 1) r = (dst & ~(ones(w) << at)) | (f << at);
        else r = f << at;
      }
      wr(c, rd, sf, sf ? r : (uint32_t)r);
      return;
    }
    default: {   // EXTR
      int rm = (op >> 16) & 31, lsb = (op >> 10) & 63, n = (op >> 22) & 1;
      if (n != sf || ((op >> 29) & 3) || ((op >> 21) & 1) || (!sf && lsb >= 32)) UNDEF();
      uint64_t hi = xr(c, rn), lo = xr(c, rm), r;
      if (sf) r = lsb ? (lo >> lsb) | (hi << (64 - lsb)) : lo;
      else r = lsb ? (uint32_t)(((uint32_t)lo >> lsb) | ((uint32_t)hi << (32 - lsb))) : (uint32_t)lo;
      wr(c, rd, sf, r);
      return;
    }
  }
}

// ---------------------------------------------------------------------------- data processing (register)
static uint32_t crc32_update(uint32_t crc, uint64_t data, int bytes, uint32_t poly) {
  for (int i = 0; i < bytes; i++) {
    crc ^= (uint8_t)(data >> (8 * i));
    for (int k = 0; k < 8; k++) crc = (crc >> 1) ^ (poly & -(crc & 1));
  }
  return crc;
}
static inline uint64_t rbit64(uint64_t v) {
  v = ((v >> 1) & 0x5555555555555555ull) | ((v & 0x5555555555555555ull) << 1);
  v = ((v >> 2) & 0x3333333333333333ull) | ((v & 0x3333333333333333ull) << 2);
  v = ((v >> 4) & 0x0F0F0F0F0F0F0F0Full) | ((v & 0x0F0F0F0F0F0F0F0Full) << 4);
  return __builtin_bswap64(v);
}
static void dp_reg(Cpu *c, uint64_t pc, uint32_t op) {
  int sf = op >> 31, rd = op & 31, rn = (op >> 5) & 31, rm = (op >> 16) & 31;
  if (!((op >> 28) & 1)) {
    if (!((op >> 24) & 1)) {   // logical (shifted register)
      int amt = (op >> 10) & 63;
      if (!sf && amt >= 32) UNDEF();
      uint64_t b = shift_reg(xr(c, rm), (op >> 22) & 3, amt, sf);
      if ((op >> 21) & 1) b = ~b;
      uint64_t a = xr(c, rn), r;
      switch ((op >> 29) & 3) {
        case 0: r = a & b; break;
        case 1: r = a | b; break;
        case 2: r = a ^ b; break;
        default: r = a & b; if (!sf) r = (uint32_t)r; logic_flags(c, sf, r); break;
      }
      wr(c, rd, sf, r);
      return;
    }
    int sub = (op >> 30) & 1, s = (op >> 29) & 1;
    if (!((op >> 21) & 1)) {   // add/sub (shifted register)
      int type = (op >> 22) & 3, amt = (op >> 10) & 63;
      if (type == 3 || (!sf && amt >= 32)) UNDEF();
      uint64_t a = xr(c, rn), b = shift_reg(xr(c, rm), type, amt, sf);
      wr(c, rd, sf, sub ? add_with(c, sf, a, ~b, 1, s) : add_with(c, sf, a, b, 0, s));
      return;
    }
    // add/sub (extended register)
    int option = (op >> 13) & 7, amt = (op >> 10) & 7;
    if (amt > 4 || ((op >> 22) & 3)) UNDEF();
    uint64_t a = xs(c, rn), b = extend_reg(xr(c, rm), option, amt);
    uint64_t r = sub ? add_with(c, sf, a, ~b, 1, s) : add_with(c, sf, a, b, 0, s);
    if (s) wr(c, rd, sf, r); else wrs(c, rd, sf, r);
    return;
  }
  switch ((op >> 21) & 0xF) {
    case 0x0: {   // ADC, ADCS, SBC, SBCS (RMIF, SETF: ARMv8.4)
      if ((op >> 10) & 63) UNDEF();
      int sub = (op >> 30) & 1, s = (op >> 29) & 1;
      uint64_t a = xr(c, rn), b = xr(c, rm);
      wr(c, rd, sf, add_with(c, sf, a, sub ? ~b : b, c->c, s));
      return;
    }
    case 0x2: {   // CCMN, CCMP (register, immediate)
      if (!((op >> 29) & 1) || ((op >> 10) & 1) || ((op >> 4) & 1)) UNDEF();
      int cc = (op >> 12) & 15, sub = (op >> 30) & 1;
      if (cond_holds(c, cc)) {
        uint64_t a = xr(c, rn), b = ((op >> 11) & 1) ? (uint64_t)rm : xr(c, rm);
        if (sub) add_with(c, sf, a, ~b, 1, 1); else add_with(c, sf, a, b, 0, 1);
      } else set_nzcv(c, op & 15);
      return;
    }
    case 0x4: {   // CSEL, CSINC, CSINV, CSNEG
      if ((op >> 29) & 1 || ((op >> 11) & 1)) UNDEF();
      int cc = (op >> 12) & 15, o2 = (op >> 10) & 1, inv = (op >> 30) & 1;
      uint64_t r;
      if (cond_holds(c, cc)) r = xr(c, rn);
      else {
        r = xr(c, rm);
        if (inv) r = ~r;
        if (o2) r += 1;
      }
      wr(c, rd, sf, r);
      return;
    }
    case 0x6: {
      if ((op >> 30) & 1) {   // data processing (1 source)
        int opc = (op >> 10) & 63, opc2 = (op >> 16) & 31;
        if ((op >> 29) & 1) UNDEF();
        if (opc2 == 1) {   // pointer authentication: no keys here, so signing and authenticating change nothing
          if (opc <= 0x0F || opc == 0x10 || opc == 0x11) { /* PAC*, AUT*, XPAC*: the pointer as it is */ return; }
          UNDEF();
        }
        if (opc2) UNDEF();
        uint64_t v = xr(c, rn), r;
        switch (opc) {
          case 0: r = sf ? rbit64(v) : (uint32_t)(rbit64(v) >> 32); break;
          case 1: {   // REV16
            uint64_t m = 0x00FF00FF00FF00FFull;
            r = ((v >> 8) & m) | ((v & m) << 8);
            break;
          }
          case 2:   // REV (32-bit), REV32 (each word's bytes)
            if (sf) { uint64_t t = __builtin_bswap64(v); r = (t >> 32) | (t << 32); }
            else r = __builtin_bswap32((uint32_t)v);
            break;
          case 3: if (!sf) UNDEF(); r = __builtin_bswap64(v); break;
          case 4: r = sf ? (v ? (uint64_t)__builtin_clzll(v) : 64) : ((uint32_t)v ? (uint64_t)__builtin_clz((uint32_t)v) : 32); break;
          case 5:   // CLS: the bits after the sign bit that equal it
            if (sf) r = (uint64_t)__builtin_clzll((v ^ (uint64_t)((int64_t)v >> 63)) << 1 | 1);
            else { uint32_t w = (uint32_t)v; r = (uint64_t)__builtin_clz((w ^ (uint32_t)((int32_t)w >> 31)) << 1 | 1); }
            break;
          default: UNDEF();
        }
        wr(c, rd, sf, r);
        return;
      }
      // data processing (2 source)
      int opc = (op >> 10) & 63;
      if ((op >> 29) & 1) UNDEF();
      uint64_t a = xr(c, rn), b = xr(c, rm), r;
      switch (opc) {
        case 2:   // UDIV
          if (sf) r = b ? a / b : 0;
          else r = (uint32_t)b ? (uint32_t)a / (uint32_t)b : 0;
          break;
        case 3:   // SDIV
          if (sf) r = !b ? 0 : ((int64_t)a == INT64_MIN && (int64_t)b == -1) ? a : (uint64_t)((int64_t)a / (int64_t)b);
          else r = !(uint32_t)b ? 0 : ((int32_t)a == INT32_MIN && (int32_t)b == -1) ? (uint32_t)a : (uint32_t)((int32_t)a / (int32_t)b);
          break;
        case 8: case 9: case 10: case 11: r = shift_reg(a, opc - 8, (int)(b & (sf ? 63 : 31)), sf); break;   // LSLV LSRV ASRV RORV
        case 12: r = a; break;   // PACGA: (no keys)
        case 16: case 17: case 18: case 19: case 20: case 21: case 22: case 23: {   // CRC32B/H/W/X, CRC32CB/H/W/X
          int sz = opc & 3, cc = (opc >> 2) & 1;
          if ((sz == 3) != sf) UNDEF();
          r = crc32_update((uint32_t)a, b, 1 << sz, cc ? 0x82F63B78u : 0xEDB88320u);
          break;
        }
        default: UNDEF();
      }
      wr(c, rd, sf, r);
      return;
    }
    default: break;
  }
  if ((op >> 24) & 1) {   // data processing (3 source)
    int op31 = (op >> 21) & 7, o0 = (op >> 15) & 1, ra = (op >> 10) & 31;
    if ((op >> 29) & 3) UNDEF();
    uint64_t a = xr(c, rn), b = xr(c, rm), acc = xr(c, ra), r;
    switch (op31) {
      case 0: r = o0 ? acc - a * b : acc + a * b; break;   // MADD, MSUB
      case 1: if (!sf) UNDEF(); { int64_t p = (int64_t)(int32_t)a * (int32_t)b; r = o0 ? acc - (uint64_t)p : acc + (uint64_t)p; } break;   // SMADDL, SMSUBL
      case 5: if (!sf) UNDEF(); { uint64_t p = (uint64_t)(uint32_t)a * (uint32_t)b; r = o0 ? acc - p : acc + p; } break;   // UMADDL, UMSUBL
      case 2: if (!sf || o0) UNDEF(); r = (uint64_t)(((__int128)(int64_t)a * (int64_t)b) >> 64); break;   // SMULH
      case 6: if (!sf || o0) UNDEF(); r = (uint64_t)(((unsigned __int128)a * b) >> 64); break;   // UMULH
      default: UNDEF();
    }
    wr(c, rd, sf, r);
    return;
  }
  UNDEF();
}

// ---------------------------------------------------------------------------- loads and stores
// a SIMD&FP register load: the bytes, the rest of the register zero
static inline void vload(Cpu *c, int t, uint64_t a, int bytes) {
  uint64_t lo = 0, hi = 0;
  if (bytes == 16) { lo = ld64(a); hi = ld64(a + 8); } else lo = ldn(a, bytes);
  c->vr[t][0] = lo; c->vr[t][1] = hi;
}
static inline void vstore(Cpu *c, int t, uint64_t a, int bytes) {
  if (bytes == 16) { st64(a, c->vr[t][0]); st64(a + 8, c->vr[t][1]); } else stn(a, bytes, c->vr[t][0]);
}
// a general register load or store of one size and kind (opc: 0 store, 1 load, 2 signed load to 64, 3 signed to 32)
static void ldst_gp(Cpu *c, int size, int opc, int t, uint64_t a) {
  int bytes = 1 << size;
  switch (opc) {
    case 0: stn(a, bytes, xr(c, t)); return;
    case 1: xw(c, t, ldn(a, bytes)); return;
    case 2: xw(c, t, (uint64_t)sx(ldn(a, bytes), 8 * bytes)); return;
    default: xw(c, t, (uint32_t)sx(ldn(a, bytes), 8 * bytes)); return;
  }
}
// size, V and opc of a register load/store -> (bytes, kind): kind 0..3 as ldst_gp, 4 SIMD store, 5 SIMD load, 6 prefetch
static int ldst_kind(int size, int v, int opc, int *bytes) {
  if (v) {
    if (size == 0 && (opc & 2)) { *bytes = 16; return opc & 1 ? 5 : 4; }
    if (opc & 2) return -1;
    *bytes = 1 << size;
    return opc & 1 ? 5 : 4;
  }
  *bytes = 1 << size;
  if (opc == 2 && size == 3) return 6;   // PRFM
  if (opc == 3 && size >= 2) return -1;
  return opc;
}
static void ldst_do(Cpu *c, int kind, int size, int bytes, int t, uint64_t a) {
  if (kind == 6) return;
  if (kind == 4) vstore(c, t, a, bytes);
  else if (kind == 5) vload(c, t, a, bytes);
  else ldst_gp(c, size, kind, t, a);
}

extern void a64_simd_ldst(Cpu *c, uint64_t pc, uint32_t op);

static inline uint64_t atomic_op(int opc, uint64_t old, uint64_t s, int bytes) {
  int bits = 8 * bytes;
  switch (opc) {
    case 0: return old + s;            // LDADD
    case 1: return old & ~s;           // LDCLR
    case 2: return old ^ s;            // LDEOR
    case 3: return old | s;            // LDSET
    case 4: return sx(old, bits) > sx(s, bits) ? old : s;   // LDSMAX
    case 5: return sx(old, bits) < sx(s, bits) ? old : s;   // LDSMIN
    case 6: return (old & ones(bits)) > (s & ones(bits)) ? old : s;   // LDUMAX
    default: return (old & ones(bits)) < (s & ones(bits)) ? old : s;  // LDUMIN
  }
}

static void ldst(Cpu *c, uint64_t pc, uint32_t op) {
  int rt = op & 31, rn = (op >> 5) & 31;
  // Advanced SIMD structure loads and stores
  if ((op & 0xBE000000) == 0x0C000000 && !((op >> 31) & 1)) { a64_simd_ldst(c, pc, op); return; }
  if ((op & 0x3F000000) == 0x08000000) {   // load/store exclusive, load-acquire/store-release, compare and swap
    int size = op >> 30, o2 = (op >> 23) & 1, l = (op >> 22) & 1, o1 = (op >> 21) & 1, rs = (op >> 16) & 31, o0 = (op >> 15) & 1;
    int rt2 = (op >> 10) & 31;
    uint64_t a = xs(c, rn);
    int bytes = 1 << size;
    if (o2 && o1) {   // CAS, CASA, CASL, CASAL (byte to doubleword)
      if (rt2 != 31) UNDEF();
      uint64_t m = ones(8 * bytes), old = ldn(a, bytes);
      if (old == (xr(c, rs) & m)) stn(a, bytes, xr(c, rt));
      xw(c, rs, old);
      return;
    }
    if (!o2 && o1 && size < 2) {   // CASP, CASPA, CASPL, CASPAL
      if (rt2 != 31 || (rs & 1) || (rt & 1)) UNDEF();
      int b = size ? 8 : 4;
      uint64_t m = ones(8 * b), o0v = ldn(a, b), o1v = ldn(a + b, b);
      if (o0v == (xr(c, rs) & m) && o1v == (xr(c, rs + 1) & m)) { stn(a, b, xr(c, rt)); stn(a + b, b, xr(c, rt + 1)); }
      xw(c, rs, o0v); xw(c, rs + 1, o1v);
      return;
    }
    if (o2) {   // LDAR/STLR, LDLAR/STLLR (no exclusivity)
      if (l) xw(c, rt, ldn(a, bytes)); else stn(a, bytes, xr(c, rt));
      (void)o0;
      return;
    }
    // LDXR/STXR, LDAXR/STLXR (o0: ordering), LDXP/STXP (o1: pair, 32/64-bit)
    if (o1 && size < 2) UNDEF();
    if (l) {
      c->excl = (uint32_t)a;
      if (o1) { xw(c, rt, ldn(a, bytes)); xw(c, rt2, ldn(a + bytes, bytes)); }
      else xw(c, rt, ldn(a, bytes));
    } else {
      int ok = c->excl == (uint32_t)a;
      c->excl = 1;
      if (ok) {
        if (o1) { stn(a, bytes, xr(c, rt)); stn(a + bytes, bytes, xr(c, rt2)); }
        else stn(a, bytes, xr(c, rt));
      }
      xw(c, rs, ok ? 0 : 1);
    }
    return;
  }
  if ((op & 0x3B000000) == 0x18000000) {   // load register (literal)
    int opc = op >> 30, v = (op >> 26) & 1;
    uint64_t a = pc + (uint64_t)(sx((op >> 5) & 0x7FFFF, 19) << 2);
    if (v) {
      if (opc == 3) UNDEF();
      vload(c, rt, a, 4 << opc);
    } else if (opc == 0) xw(c, rt, ld32(a));
    else if (opc == 1) xw(c, rt, ld64(a));
    else if (opc == 2) xw(c, rt, (uint64_t)(int64_t)(int32_t)ld32(a));   // LDRSW
    // opc 3: PRFM (literal)
    return;
  }
  if ((op & 0x3A000000) == 0x28000000) {   // load/store pair (no-allocate, post-index, offset, pre-index)
    int opc = op >> 30, v = (op >> 26) & 1, type = (op >> 23) & 3, l = (op >> 22) & 1, rt2 = (op >> 10) & 31;
    int scale, bytes;
    if (v) { if (opc == 3) UNDEF(); scale = 2 + opc; }
    else {
      if (opc == 3 || (opc == 1 && (!l || type == 0))) UNDEF();   // (STGP: MTE)
      scale = opc == 2 ? 3 : 2;
    }
    bytes = 1 << scale;
    int64_t off = sx((op >> 15) & 0x7F, 7) << scale;
    uint64_t base = xs(c, rn), a = type == 1 ? base : base + (uint64_t)off;
    if (v) {
      if (l) { vload(c, rt, a, bytes); vload(c, rt2, a + bytes, bytes); }
      else { vstore(c, rt, a, bytes); vstore(c, rt2, a + bytes, bytes); }
    } else if (l) {
      uint64_t x0, x1;
      if (opc == 1) { x0 = (uint64_t)(int64_t)(int32_t)ld32(a); x1 = (uint64_t)(int64_t)(int32_t)ld32(a + 4); }   // LDPSW
      else { x0 = ldn(a, bytes); x1 = ldn(a + bytes, bytes); }
      xw(c, rt, x0); xw(c, rt2, x1);
    } else { stn(a, bytes, xr(c, rt)); stn(a + bytes, bytes, xr(c, rt2)); }
    if (type == 1 || type == 3) xws(c, rn, base + (uint64_t)off);
    return;
  }
  if ((op & 0x3B000000) == 0x39000000) {   // load/store register (unsigned immediate)
    int size = op >> 30, v = (op >> 26) & 1, opc = (op >> 22) & 3, bytes;
    int kind = ldst_kind(size, v, opc, &bytes);
    if (kind < 0) UNDEF();
    uint64_t a = xs(c, rn) + (((op >> 10) & 0xFFF) * (uint64_t)bytes);
    ldst_do(c, kind, size, bytes, rt, a);
    return;
  }
  if ((op & 0x3B000000) == 0x38000000) {
    int size = op >> 30, v = (op >> 26) & 1, opc = (op >> 22) & 3, bytes;
    if ((op >> 21) & 1) {
      int k = (op >> 10) & 3;
      if (k == 2) {   // register offset
        int kind = ldst_kind(size, v, opc, &bytes);
        if (kind < 0) UNDEF();
        int option = (op >> 13) & 7, s = (op >> 12) & 1;
        if (!(option & 2)) UNDEF();
        int scale = 31 - __builtin_clz((unsigned)bytes);
        uint64_t a = xs(c, rn) + extend_reg(xr(c, (op >> 16) & 31), option, s ? scale : 0);
        ldst_do(c, kind, size, bytes, rt, a);
        return;
      }
      if (k == 0 && !v) {   // atomic memory operations (ARMv8.1 LSE), LDAPR
        int o3 = (op >> 15) & 1, aopc = (op >> 12) & 7, rs = (op >> 16) & 31;
        bytes = 1 << size;
        uint64_t a = xs(c, rn), old = ldn(a, bytes);
        if (o3) {
          if (aopc == 0) stn(a, bytes, xr(c, rs));   // SWP
          else if (aopc == 4) { xw(c, rt, old); return; }   // LDAPR
          else UNDEF();
        } else stn(a, bytes, atomic_op(aopc, old, xr(c, rs), bytes));
        xw(c, rt, old);
        return;
      }
      if (k & 1 && !v && size == 3) {   // LDRAA, LDRAB: no keys, a plain 64-bit load
        int64_t off = sx(((op >> 22) & 1) << 9 | ((op >> 12) & 0x1FF), 10) << 3;
        uint64_t a = xs(c, rn) + (uint64_t)off;
        xw(c, rt, ld64(a));
        if ((op >> 11) & 1) xws(c, rn, a);
        return;
      }
      UNDEF();
    }
    // unscaled immediate, post-index, unprivileged, pre-index
    int kind = ldst_kind(size, v, opc, &bytes);
    int k = (op >> 10) & 3;
    if (kind < 0 || (kind == 6 && k != 0)) UNDEF();
    int64_t off = sx((op >> 12) & 0x1FF, 9);
    uint64_t base = xs(c, rn), a = k == 1 ? base : base + (uint64_t)off;
    ldst_do(c, kind, size, bytes, rt, a);
    if (k == 1 || k == 3) xws(c, rn, base + (uint64_t)off);
    return;
  }
  if ((op & 0x3F000000) == 0x19000000 && !((op >> 26) & 1) && !((op >> 21) & 1)) {   // LDAPUR/STLUR (ARMv8.4)
    int size = op >> 30, opc = (op >> 22) & 3, bytes = 1 << size;
    if (opc == 3 && size >= 2) UNDEF();
    uint64_t a = xs(c, rn) + (uint64_t)sx((op >> 12) & 0x1FF, 9);
    ldst_gp(c, size, opc, rt, a);
    (void)bytes;
    return;
  }
  UNDEF();
}

// ---------------------------------------------------------------------------- system registers, branches
extern uint64_t a64_counter(void);
// MRS: the registers EL0 reads (and the ID registers Linux emulates for it)
static int sysreg_read(Cpu *c, uint32_t reg, uint64_t *v) {
  switch (reg) {
    case 0xDE82: *v = c->tpidr; return 1;                 // TPIDR_EL0
    case 0xDE83: *v = 0; return 1;                        // TPIDRRO_EL0
    case 0xDA10: *v = (uint64_t)get_nzcv(c) << 28; return 1;   // NZCV
    case 0xDA20: *v = c->fpcr; return 1;                  // FPCR
    case 0xDA21: *v = c->fpsr; return 1;                  // FPSR
    case 0xDF00: *v = 25000000; return 1;                 // CNTFRQ_EL0
    case 0xDF01: case 0xDF02: case 0xDF05: case 0xDF06: *v = a64_counter(); return 1;   // CNTPCT, CNTVCT (and SS)
    case 0xD801: *v = 0x8444C004ull; return 1;            // CTR_EL0: 64-byte lines, no I/D coherence promise
    case 0xD807: *v = 4; return 1;                        // DCZID_EL0: DC ZVA zeroes 64 bytes
    case 0xDA15: *v = 0; return 1;                        // DIT
    case 0xC000: *v = 0x410FD034ull; return 1;            // MIDR_EL1: Cortex-A53 r0p4
    case 0xC005: *v = 0x80000000ull; return 1;            // MPIDR_EL1
    case 0xC006: *v = 0; return 1;                        // REVIDR_EL1
    case 0xC020: *v = 0x0000000000000011ull; return 1;    // ID_AA64PFR0_EL1: EL0/EL1 AArch64, FP and AdvSIMD present
    case 0xC030: *v = 0x0000000000211120ull; return 1;    // ID_AA64ISAR0_EL1: AES+PMULL, SHA1, SHA2, CRC32, atomics
    default:
      if ((reg & 0xFFC0) == 0xC000) { *v = 0; return 1; }   // the other ID registers: features not present
      return 0;
  }
}
static int sysreg_write(Cpu *c, uint32_t reg, uint64_t v) {
  switch (reg) {
    case 0xDE82: c->tpidr = v; return 1;
    case 0xDA10: set_nzcv(c, (uint32_t)(v >> 28) & 15); return 1;
    case 0xDA20: c->fpcr = (uint32_t)v; return 1;
    case 0xDA21: c->fpsr = (uint32_t)v; return 1;
    case 0xDA15: return 1;
    default: return 0;
  }
}

extern void a64_svc(Cpu *c, uint64_t pc);
extern void hook_dispatch(Cpu *c, int id, uint32_t at);

static void branch_sys(Cpu *c, uint64_t pc, uint32_t op) {
  if ((op & 0x7C000000) == 0x14000000) {   // B, BL
    if (op >> 31) c->x[30] = pc + 4;
    c->pc = pc + (uint64_t)(sx(op & 0x3FFFFFF, 26) << 2);
    return;
  }
  if ((op & 0x7E000000) == 0x34000000) {   // CBZ, CBNZ
    int sf = op >> 31;
    uint64_t v = xr(c, op & 31);
    if (!sf) v = (uint32_t)v;
    if ((v == 0) != ((op >> 24) & 1)) c->pc = pc + (uint64_t)(sx((op >> 5) & 0x7FFFF, 19) << 2);
    return;
  }
  if ((op & 0x7E000000) == 0x36000000) {   // TBZ, TBNZ
    int bit = ((op >> 31) << 5) | ((op >> 19) & 31);
    if (((xr(c, op & 31) >> bit) & 1) == ((op >> 24) & 1)) c->pc = pc + (uint64_t)(sx((op >> 5) & 0x3FFF, 14) << 2);
    return;
  }
  if ((op & 0xFF000010) == 0x54000000) {   // B.cond (BC.cond: ARMv8.8, bit 4)
    if (cond_holds(c, op & 15)) c->pc = pc + (uint64_t)(sx((op >> 5) & 0x7FFFF, 19) << 2);
    return;
  }
  if ((op & 0xFE000000) == 0xD6000000) {   // unconditional branch (register)
    int opc = (op >> 21) & 15, op2 = (op >> 16) & 31, op3 = (op >> 10) & 63, rn = (op >> 5) & 31, op4 = op & 31;
    if (op2 != 31) UNDEF();
    uint64_t target = xr(c, rn);
    switch (opc) {
      case 0: case 1: case 2:   // BR, BLR, RET (and BRAAZ, BLRAAZ, RETAA: no keys, so as plain branches)
        if (op3 == 0) { if (op4) UNDEF(); }
        else if (op3 == 2 || op3 == 3) {
          if (op4 != 31) UNDEF();
          if (opc == 2) { if (rn != 31) UNDEF(); target = c->x[30]; }
        } else UNDEF();
        if (opc == 1) c->x[30] = pc + 4;
        c->pc = target;
        return;
      case 8: case 9:   // BRAA, BRAB, BLRAA, BLRAB (with a modifier register)
        if (op3 != 2 && op3 != 3) UNDEF();
        if (opc == 9) c->x[30] = pc + 4;
        c->pc = target;
        return;
      default: UNDEF();
    }
  }
  if ((op & 0xFF000000) == 0xD4000000) {   // exception generation
    int opc = (op >> 21) & 7, ll = op & 3;
    if (opc == 0 && ll == 1) { a64_svc(c, pc); return; }
    if (opc == 1 && ll == 0) fatal("BRK #0x%x (a trap: __builtin_trap, an assertion) at %s, called from %s",
                                   (op >> 5) & 0xFFFF, elf_where((uint32_t)pc), elf_where((uint32_t)c->x[30]));
    if (opc == 2 && ll == 0) fatal("HLT #0x%x at %s", (op >> 5) & 0xFFFF, elf_where((uint32_t)pc));
    UNDEF();
  }
  if ((op & 0xFFC00000) == 0xD5000000) {   // system
    int l = (op >> 21) & 1, o0 = (op >> 19) & 3, rt = op & 31;
    uint32_t reg = (op >> 5) & 0xFFFF;   // op0:op1:CRn:CRm:op2 (for MRS, MSR)
    if (o0 == 0) {
      if (l) UNDEF();
      int crn = (op >> 12) & 15, crm = (op >> 8) & 15, op1 = (op >> 16) & 7, op2 = (op >> 5) & 7;
      if (crn == 2) return;   // hints: NOP, YIELD, WFE, WFI, SEV, pointer authentication, BTI, ...
      if (crn == 3) {   // barriers: CLREX, DSB, DMB, ISB, SB
        if (op2 == 2) c->excl = 1;
        return;
      }
      if (crn == 4) {   // MSR (immediate): PSTATE fields
        if (op1 == 0 && op2 == 0 && crm == 0) { c->c ^= 1; return; }   // CFINV
        return;   // SPSel, DAIF, UAO, PAN, SSBS, DIT, TCO: nothing to do at EL0 here
      }
      UNDEF();
    }
    if (o0 == 1) {   // SYS, SYSL: cache maintenance
      if (l) UNDEF();
      int op1 = (op >> 16) & 7, crn = (op >> 12) & 15, crm = (op >> 8) & 15, op2 = (op >> 5) & 7;
      if (op1 == 3 && crn == 7 && crm == 4 && op2 == 1) {   // DC ZVA
        uint64_t a = xr(c, rt) & ~63ull;
        memset((void *)A(a, 64), 0, 64);
        return;
      }
      if (crn == 7) return;   // DC CVAU, CIVAC, CVAC, CVAP, IC IVAU, ...: the interpreter always sees memory as it is
      UNDEF();
    }
    uint64_t v;
    if (l) {
      if (!sysreg_read(c, reg, &v)) UNDEF();
      xw(c, rt, v);
    } else if (!sysreg_write(c, reg, xr(c, rt))) UNDEF();
    return;
  }
  UNDEF();
}

#include "a64_fp.inc"
#include "a64_simd.inc"

// ---------------------------------------------------------------------------- the run loop
static inline void step(Cpu *c, uint64_t pc, uint32_t op) {
  switch ((op >> 25) & 15) {
    case 0x8: case 0x9: dp_imm(c, pc, op); return;
    case 0xA: case 0xB: branch_sys(c, pc, op); return;
    case 0x4: case 0x6: case 0xC: case 0xE: ldst(c, pc, op); return;
    case 0x5: case 0xD: dp_reg(c, pc, op); return;
    case 0x7: case 0xF: fpsimd(c, pc, op); return;
    case 0x0:
      if ((op & 0xFFFFC000u) == A64_HOOK_BASE) { hook_dispatch(c, (int)(op & 0x3FFF), (uint32_t)pc); return; }
      UNDEF();
    default: UNDEF();
  }
}

#ifdef EMU_TRACE
extern uint32_t trace_pc[256], trace_pos;
#define TRACE64(pc) (trace_pc[trace_pos++ & 255] = (uint32_t)(pc))
#else
#define TRACE64(pc) ((void)0)
#endif

void a64_run(Cpu *c, uint64_t budget) {
  c->stop = 0;
  Cpu *outer = mem_cpu;
  mem_cpu = c;
  uint64_t end = c->icount + budget;
  while (!c->stop && !c->blocked && c->icount < end) {
    for (int i = 0; i < 64; i++) {
      uint64_t pc = c->pc;
      TRACE64(pc);
      if (__builtin_expect((pc & 3) || pc < 1024 || pc >= 0x80000000u, 0)) {   // (memory is at most 2 GB)
        if (!host_fault(c, pc, FAULT_FETCH, pc)) fatal("jump to 0x%llx (not code) from %s", (unsigned long long)pc, elf_where((uint32_t)c->x[30]));
        continue;
      }
      uint32_t op = fetch32(pc);
      c->pc = pc + 4;
      step(c, pc, op);
      if (c->stop | c->blocked) {
        if (c->stop & 2) {   // a bad load or store (mem_bad)
          c->stop &= ~2; mem_faulted = 0;
          host_fault(c, pc, FAULT_DATA, mem_fault_addr);
          if (!(c->stop | c->blocked)) continue;
        }
        c->icount += i + 1; mem_cpu = outer;
        return;
      }
    }
    c->icount += 64;
  }
  mem_cpu = outer;
}

// ---------------------------------------------------------------------------- what the core needs from the host
uint64_t a64_counter(void) { return (uint64_t)(emscripten_get_now() * 25000.0); }   // CNTVCT_EL0 at CNTFRQ_EL0 = 25 MHz

// supervisor calls that libraries make directly (Linux's generic numbers; the rest of the system is the host's libc)
void a64_svc(Cpu *c, uint64_t pc) {
  uint64_t nr = c->x[8];
  switch (nr) {
    case 172: c->x[0] = 4242; return;                                                      // getpid (as getpid())
    case 178: c->x[0] = 4242 + (uint64_t)(c->thread ? c->thread->id : 0); return;          // gettid (as gettid())
    case 124: c->x[0] = 0; return;                                                         // sched_yield
    case 174: case 175: case 176: case 177: c->x[0] = 10000; return;                       // getuid, geteuid, getgid, getegid
  }
  fatal("system call %llu at %s", (unsigned long long)nr, elf_where((uint32_t)pc));
}

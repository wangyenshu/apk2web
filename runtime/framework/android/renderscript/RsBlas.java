package android.renderscript;

/**
 * BLAS for ScriptIntrinsicBLAS, with CBLAS's row-major conventions (as the CPU driver calls it): a matrix's rows are
 * its allocation's rows (leading dimension: the allocation's X), band matrices store each row's diagonals from the
 * lowest, packed triangles store rows one after another. Arithmetic is in double precision, stored as the element's
 * type; real types use the same routines with zero imaginary parts.
 */
final class RsBlas {
  private RsBlas() {}
  static final int NO_TRANSPOSE = 111, TRANSPOSE = 112, CONJ_TRANSPOSE = 113, UPPER = 121, LOWER = 122, NON_UNIT = 131, UNIT = 132,
      LEFT = 141, RIGHT = 142;

  /** a vector or matrix of one of the four element types: 0 float, 1 double, 2 float2, 3 double2 */
  static final class V {
    final Allocation a;
    final int kind, ld;
    V(Allocation a, int kind) { this.a = a; this.kind = kind; ld = Math.max(1, a.mType.getX()); }
    private int off(int i) {
      int size = kind == 0 ? 4 : kind == 3 ? 16 : 8;
      return a.offset(0, 0, 0) + i * size;
    }
    double re(int i) {
      int o = off(i);
      return kind == 0 || kind == 2 ? Float.intBitsToFloat(Allocation.getInt(a.mData, o)) : Double.longBitsToDouble(Allocation.getLong(a.mData, o));
    }
    double im(int i) {
      if (kind < 2) return 0;
      int o = off(i);
      return kind == 2 ? Float.intBitsToFloat(Allocation.getInt(a.mData, o + 4)) : Double.longBitsToDouble(Allocation.getLong(a.mData, o + 8));
    }
    void set(int i, double re, double im) {
      int o = off(i);
      switch (kind) {
        case 0: Allocation.putInt(a.mData, o, Float.floatToRawIntBits((float) re)); break;
        case 1: Allocation.putLong(a.mData, o, Double.doubleToRawLongBits(re)); break;
        case 2: Allocation.putInt(a.mData, o, Float.floatToRawIntBits((float) re)); Allocation.putInt(a.mData, o + 4, Float.floatToRawIntBits((float) im)); break;
        default: Allocation.putLong(a.mData, o, Double.doubleToRawLongBits(re)); Allocation.putLong(a.mData, o + 8, Double.doubleToRawLongBits(im)); break;
      }
    }
  }

  /** the kind (0 s, 1 d, 2 c, 3 z) and the operation of a function code */
  static void run(int func, int TransA, int TransB, int Side, int Uplo, int Diag, int M, int N, int K, double alphaX, double alphaY,
      Allocation A, Allocation B, double betaX, double betaY, Allocation C, int incX, int incY, int KL, int KU) {
    int kind, op;
    if (func >= 47 && func <= 78) { kind = (func - 47) / 8; op = (func - 47) % 8; }                 // gemv gbmv trmv tbmv tpmv trsv tbsv tpsv
    else if (func >= 79 && func <= 94) { kind = (func - 79) / 8; op = 8 + (func - 79) % 8; }        // symv sbmv spmv ger syr spr syr2 spr2
    else if (func >= 95 && func <= 112) { kind = 2 + (func - 95) / 9; op = 16 + (func - 95) % 9; }  // hemv hbmv hpmv geru gerc her hpr her2 hpr2
    else if (func >= 113 && func <= 136) { kind = (func - 113) / 6; op = 32 + (func - 113) % 6; }   // gemm symm syrk syr2k trmm trsm
    else if (func >= 137 && func <= 142) { kind = 2 + (func - 137) / 3; op = 40 + (func - 137) % 3; } // hemm herk her2k
    else throw new RSRuntimeException("Unsupported BLAS function " + func);
    switch (op) {
      case 0: gemv(TransA, M, N, 0, 0, false, alphaX, alphaY, new V(A, kind), new V(B, kind), incX, betaX, betaY, new V(C, kind), incY); break;
      case 1: gemv(TransA, M, N, KL, KU, true, alphaX, alphaY, new V(A, kind), new V(B, kind), incX, betaX, betaY, new V(C, kind), incY); break;
      case 2: tr(Uplo, TransA, Diag, N, 0, 0, new V(A, kind), new V(B, kind), incX, false); break;
      case 3: tr(Uplo, TransA, Diag, N, K, 1, new V(A, kind), new V(B, kind), incX, false); break;
      case 4: tr(Uplo, TransA, Diag, N, 0, 2, new V(A, kind), new V(B, kind), incX, false); break;
      case 5: tr(Uplo, TransA, Diag, N, 0, 0, new V(A, kind), new V(B, kind), incX, true); break;
      case 6: tr(Uplo, TransA, Diag, N, K, 1, new V(A, kind), new V(B, kind), incX, true); break;
      case 7: tr(Uplo, TransA, Diag, N, 0, 2, new V(A, kind), new V(B, kind), incX, true); break;
      case 8: case 16: symv(Uplo, N, 0, 0, op == 16, alphaX, alphaY, new V(A, kind), new V(B, kind), incX, betaX, betaY, new V(C, kind), incY); break;
      case 9: case 17: symv(Uplo, N, K, 1, op == 17, alphaX, alphaY, new V(A, kind), new V(B, kind), incX, betaX, betaY, new V(C, kind), incY); break;
      case 10: case 18: symv(Uplo, N, 0, 2, op == 18, alphaX, alphaY, new V(A, kind), new V(B, kind), incX, betaX, betaY, new V(C, kind), incY); break;
      case 11: case 19: ger(M, N, alphaX, alphaY, new V(A, kind), incX, new V(B, kind), incY, new V(C, kind), false); break;
      case 20: ger(M, N, alphaX, alphaY, new V(A, kind), incX, new V(B, kind), incY, new V(C, kind), true); break;
      case 12: syr(Uplo, N, alphaX, new V(A, kind), incX, new V(B, kind), false, false); break;
      case 13: syr(Uplo, N, alphaX, new V(A, kind), incX, new V(B, kind), true, false); break;
      case 21: syr(Uplo, N, alphaX, new V(A, kind), incX, new V(B, kind), false, true); break;
      case 22: syr(Uplo, N, alphaX, new V(A, kind), incX, new V(B, kind), true, true); break;
      case 14: syr2(Uplo, N, alphaX, alphaY, new V(A, kind), incX, new V(B, kind), incY, new V(C, kind), false, false); break;
      case 15: syr2(Uplo, N, alphaX, alphaY, new V(A, kind), incX, new V(B, kind), incY, new V(C, kind), true, false); break;
      case 23: syr2(Uplo, N, alphaX, alphaY, new V(A, kind), incX, new V(B, kind), incY, new V(C, kind), false, true); break;
      case 24: syr2(Uplo, N, alphaX, alphaY, new V(A, kind), incX, new V(B, kind), incY, new V(C, kind), true, true); break;
      case 32: gemm(TransA, TransB, M, N, K, alphaX, alphaY, new V(A, kind), new V(B, kind), betaX, betaY, new V(C, kind)); break;
      case 33: case 40: symm(Side, Uplo, M, N, op == 40, alphaX, alphaY, new V(A, kind), new V(B, kind), betaX, betaY, new V(C, kind)); break;
      case 34: syrk(Uplo, TransA, N, K, false, alphaX, alphaY, new V(A, kind), betaX, betaY, new V(C, kind)); break;
      case 41: syrk(Uplo, TransA, N, K, true, alphaX, 0, new V(A, kind), betaX, 0, new V(C, kind)); break;
      case 35: syr2k(Uplo, TransA, N, K, false, alphaX, alphaY, new V(A, kind), new V(B, kind), betaX, betaY, new V(C, kind)); break;
      case 42: syr2k(Uplo, TransA, N, K, true, alphaX, alphaY, new V(A, kind), new V(B, kind), betaX, 0, new V(C, kind)); break;
      case 36: trmm(Side, Uplo, TransA, Diag, M, N, alphaX, alphaY, new V(A, kind), new V(B, kind), false); break;
      case 37: trmm(Side, Uplo, TransA, Diag, M, N, alphaX, alphaY, new V(A, kind), new V(B, kind), true); break;
      default: throw new RSRuntimeException("Unsupported BLAS function " + func);
    }
  }

  // ---------------------------------------------------------------- storage of special matrices
  /** element (i, j) of a band matrix with kl sub- and ku super-diagonals (row-major band storage), or 0 outside */
  private static int band(V a, int i, int j, int kl, int ku) { return j < i - kl || j > i + ku ? -1 : i * a.ld + (kl + j - i); }
  /** index of (i, j), i, j inside the stored triangle of an n x n matrix: full (0), band with k diagonals (1), packed (2) */
  private static int tri(V a, boolean upper, int i, int j, int n, int k, int storage) {
    switch (storage) {
      case 0: return i * a.ld + j;
      case 1: return upper ? (j - i > k ? -1 : i * a.ld + (j - i)) : (i - j > k ? -1 : i * a.ld + (k + j - i));
      default: return upper ? i * (2 * n - i + 1) / 2 + (j - i) : i * (i + 1) / 2 + j;
    }
  }
  /** element (i, j) of a symmetric or Hermitian matrix from its stored triangle: re, im */
  private static void sym(V a, boolean upper, int i, int j, int n, int k, int storage, boolean herm, double[] out) {
    boolean stored = upper ? j >= i : j <= i;
    int r = stored ? i : j, c = stored ? j : i;
    int idx = tri(a, upper, r, c, n, k, storage);
    if (idx < 0) { out[0] = out[1] = 0; return; }
    out[0] = a.re(idx);
    out[1] = herm ? (r == c ? 0 : (stored ? a.im(idx) : -a.im(idx))) : a.im(idx);
  }

  // ---------------------------------------------------------------- level 2
  static void gemv(int trans, int M, int N, int kl, int ku, boolean banded, double ar, double ai, V A, V x, int incX, double br, double bi, V y, int incY) {
    int leny = trans == NO_TRANSPOSE ? M : N, lenx = trans == NO_TRANSPOSE ? N : M;
    boolean conj = trans == CONJ_TRANSPOSE;
    double[] t = new double[2 * leny];
    for (int i = 0; i < M; i++) {
      for (int j = 0; j < N; j++) {
        int idx = banded ? band(A, i, j, kl, ku) : i * A.ld + j;
        if (idx < 0) continue;
        double re = A.re(idx), im = conj ? -A.im(idx) : A.im(idx);
        int xi = trans == NO_TRANSPOSE ? j : i, yi = trans == NO_TRANSPOSE ? i : j;
        double xr = x.re(xi * incX), xm = x.im(xi * incX);
        t[2 * yi] += re * xr - im * xm;
        t[2 * yi + 1] += re * xm + im * xr;
      }
    }
    for (int i = 0; i < leny; i++) {
      double yr = 0, ym = 0;
      if (br != 0 || bi != 0) { double or = y.re(i * incY), om = y.im(i * incY); yr = br * or - bi * om; ym = br * om + bi * or; }
      y.set(i * incY, yr + ar * t[2 * i] - ai * t[2 * i + 1], ym + ar * t[2 * i + 1] + ai * t[2 * i]);
    }
  }
  /** x = op(A) x, or the solution of op(A) x = b in place (triangular A: full, band or packed) */
  static void tr(int uplo, int trans, int diag, int N, int K, int storage, V A, V x, int incX, boolean solve) {
    boolean upper = uplo == UPPER, unit = diag == UNIT, conj = trans == CONJ_TRANSPOSE, tr = trans != NO_TRANSPOSE;
    // the effective matrix T = op(A) is lower triangular when (upper and transposed) or (lower and not)
    double[][] T = new double[N][];
    double[] xr = new double[N], xm = new double[N];
    for (int i = 0; i < N; i++) { xr[i] = x.re(i * incX); xm[i] = x.im(i * incX); }
    boolean lowerT = upper == tr;
    double[] rr = new double[N], ri = new double[N];
    // element (i, j) of op(A)
    java.util.function.BiFunction<Integer, Integer, double[]> op = (i, j) -> {
      int r = tr ? j : i, c = tr ? i : j;
      if (r == c && unit) return new double[] {1, 0};
      if (upper ? c < r : c > r) return new double[] {0, 0};
      int idx = tri(A, upper, r, c, N, K, storage);
      if (idx < 0) return new double[] {0, 0};
      return new double[] {A.re(idx), conj ? -A.im(idx) : A.im(idx)};
    };
    if (!solve) {
      for (int i = 0; i < N; i++) {
        double sr = 0, si = 0;
        for (int j = 0; j < N; j++) {
          if (lowerT ? j > i : j < i) continue;
          double[] e = op.apply(i, j);
          sr += e[0] * xr[j] - e[1] * xm[j];
          si += e[0] * xm[j] + e[1] * xr[j];
        }
        rr[i] = sr; ri[i] = si;
      }
    } else {
      for (int s = 0; s < N; s++) {
        int i = lowerT ? s : N - 1 - s;
        double sr = xr[i], si = xm[i];
        for (int j = 0; j < N; j++) {
          if (j == i || (lowerT ? j > i : j < i)) continue;
          double[] e = op.apply(i, j);
          sr -= e[0] * rr[j] - e[1] * ri[j];
          si -= e[0] * ri[j] + e[1] * rr[j];
        }
        double[] d = op.apply(i, i);
        double den = d[0] * d[0] + d[1] * d[1];
        rr[i] = (sr * d[0] + si * d[1]) / den;
        ri[i] = (si * d[0] - sr * d[1]) / den;
      }
    }
    for (int i = 0; i < N; i++) x.set(i * incX, rr[i], ri[i]);
  }
  static void symv(int uplo, int N, int K, int storage, boolean herm, double ar, double ai, V A, V x, int incX, double br, double bi, V y, int incY) {
    boolean upper = uplo == UPPER;
    double[] e = new double[2];
    for (int i = 0; i < N; i++) {
      double sr = 0, si = 0;
      for (int j = 0; j < N; j++) {
        if (storage == 1 && Math.abs(i - j) > K) continue;
        sym(A, upper, i, j, N, K, storage, herm, e);
        double xr = x.re(j * incX), xm = x.im(j * incX);
        sr += e[0] * xr - e[1] * xm;
        si += e[0] * xm + e[1] * xr;
      }
      double yr = 0, ym = 0;
      if (br != 0 || bi != 0) { double or = y.re(i * incY), om = y.im(i * incY); yr = br * or - bi * om; ym = br * om + bi * or; }
      y.set(i * incY, yr + ar * sr - ai * si, ym + ar * si + ai * sr);
    }
  }
  static void ger(int M, int N, double ar, double ai, V x, int incX, V y, int incY, V A, boolean conjY) {
    for (int i = 0; i < M; i++) {
      double xr = x.re(i * incX), xm = x.im(i * incX), tr = ar * xr - ai * xm, tm = ar * xm + ai * xr;
      for (int j = 0; j < N; j++) {
        double yr = y.re(j * incY), ym = conjY ? -y.im(j * incY) : y.im(j * incY);
        int idx = i * A.ld + j;
        A.set(idx, A.re(idx) + tr * yr - tm * ym, A.im(idx) + tr * ym + tm * yr);
      }
    }
  }
  /** A += alpha x x^T (x x^H with a real alpha for Hermitian), on the stored triangle */
  static void syr(int uplo, int N, double alpha, V x, int incX, V A, boolean packed, boolean herm) {
    boolean upper = uplo == UPPER;
    for (int i = 0; i < N; i++) {
      for (int j = upper ? i : 0; j <= (upper ? N - 1 : i); j++) {
        double xr = x.re(i * incX), xm = x.im(i * incX), yr = x.re(j * incX), ym = herm ? -x.im(j * incX) : x.im(j * incX);
        int idx = tri(A, upper, i, j, N, 0, packed ? 2 : 0);
        double nr = A.re(idx) + alpha * (xr * yr - xm * ym), ni = A.im(idx) + alpha * (xr * ym + xm * yr);
        if (herm && i == j) ni = 0;
        A.set(idx, nr, ni);
      }
    }
  }
  /** A += alpha x y^T + alpha y x^T (Hermitian: alpha x y^H + conj(alpha) y x^H) */
  static void syr2(int uplo, int N, double ar, double ai, V x, int incX, V y, int incY, V A, boolean packed, boolean herm) {
    boolean upper = uplo == UPPER;
    for (int i = 0; i < N; i++) {
      for (int j = upper ? i : 0; j <= (upper ? N - 1 : i); j++) {
        double xir = x.re(i * incX), xim = x.im(i * incX), yjr = y.re(j * incY), yjm = herm ? -y.im(j * incY) : y.im(j * incY);
        double yir = y.re(i * incY), yim = y.im(i * incY), xjr = x.re(j * incX), xjm = herm ? -x.im(j * incX) : x.im(j * incX);
        double p1r = xir * yjr - xim * yjm, p1i = xir * yjm + xim * yjr, p2r = yir * xjr - yim * xjm, p2i = yir * xjm + yim * xjr;
        double a2r = ar, a2i = herm ? -ai : ai;
        int idx = tri(A, upper, i, j, N, 0, packed ? 2 : 0);
        double nr = A.re(idx) + (ar * p1r - ai * p1i) + (a2r * p2r - a2i * p2i);
        double ni = A.im(idx) + (ar * p1i + ai * p1r) + (a2r * p2i + a2i * p2r);
        if (herm && i == j) ni = 0;
        A.set(idx, nr, ni);
      }
    }
  }

  // ---------------------------------------------------------------- level 3
  /** element (i, j) of op(X) for a dense row-major X */
  private static void opEl(V X, int trans, int i, int j, double[] out) {
    int idx = trans == NO_TRANSPOSE ? i * X.ld + j : j * X.ld + i;
    out[0] = X.re(idx);
    out[1] = trans == CONJ_TRANSPOSE ? -X.im(idx) : X.im(idx);
  }
  private static void store(V C, int idx, double sr, double si, double ar, double ai, double br, double bi, boolean zeroIm) {
    double cr = 0, ci = 0;
    if (br != 0 || bi != 0) { double or = C.re(idx), om = C.im(idx); cr = br * or - bi * om; ci = br * om + bi * or; }
    C.set(idx, cr + ar * sr - ai * si, zeroIm ? 0 : ci + ar * si + ai * sr);
  }
  static void gemm(int ta, int tb, int M, int N, int K, double ar, double ai, V A, V B, double br, double bi, V C) {
    double[] a = new double[2], b = new double[2];
    for (int i = 0; i < M; i++) for (int j = 0; j < N; j++) {
      double sr = 0, si = 0;
      for (int l = 0; l < K; l++) {
        opEl(A, ta, i, l, a);
        opEl(B, tb, l, j, b);
        sr += a[0] * b[0] - a[1] * b[1];
        si += a[0] * b[1] + a[1] * b[0];
      }
      store(C, i * C.ld + j, sr, si, ar, ai, br, bi, false);
    }
  }
  static void symm(int side, int uplo, int M, int N, boolean herm, double ar, double ai, V A, V B, double br, double bi, V C) {
    boolean left = side == LEFT, upper = uplo == UPPER;
    int n = left ? M : N;
    double[] a = new double[2];
    double[] res = new double[2 * M * N];
    for (int i = 0; i < M; i++) for (int j = 0; j < N; j++) {
      double sr = 0, si = 0;
      for (int l = 0; l < n; l++) {
        double br2, bi2;
        if (left) { sym(A, upper, i, l, n, 0, 0, herm, a); br2 = B.re(l * B.ld + j); bi2 = B.im(l * B.ld + j); }
        else { sym(A, upper, l, j, n, 0, 0, herm, a); br2 = B.re(i * B.ld + l); bi2 = B.im(i * B.ld + l); }
        sr += a[0] * br2 - a[1] * bi2;
        si += a[0] * bi2 + a[1] * br2;
      }
      res[2 * (i * N + j)] = sr;
      res[2 * (i * N + j) + 1] = si;
    }
    for (int i = 0; i < M; i++) for (int j = 0; j < N; j++) store(C, i * C.ld + j, res[2 * (i * N + j)], res[2 * (i * N + j) + 1], ar, ai, br, bi, false);
  }
  /** C = alpha op(A) op(A)^T + beta C on C's stored triangle (Hermitian: op(A) op(A)^H, real alpha and beta) */
  static void syrk(int uplo, int trans, int N, int K, boolean herm, double ar, double ai, V A, double br, double bi, V C) {
    boolean upper = uplo == UPPER, t = trans != NO_TRANSPOSE;
    for (int i = 0; i < N; i++) for (int j = upper ? i : 0; j <= (upper ? N - 1 : i); j++) {
      double sr = 0, si = 0;
      for (int l = 0; l < K; l++) {
        int ia = t ? l * A.ld + i : i * A.ld + l, ja = t ? l * A.ld + j : j * A.ld + l;
        double xr = A.re(ia), xm = A.im(ia), yr = A.re(ja), ym = A.im(ja);
        if (herm) {
          if (t) xm = -xm; else ym = -ym;
        }
        sr += xr * yr - xm * ym;
        si += xr * ym + xm * yr;
      }
      store(C, i * C.ld + j, sr, si, ar, ai, br, bi, herm && i == j);
    }
  }
  /** C = alpha op(A) op(B)^T + alpha op(B) op(A)^T + beta C (Hermitian: alpha A B^H + conj(alpha) B A^H, real beta) */
  static void syr2k(int uplo, int trans, int N, int K, boolean herm, double ar, double ai, V A, V B, double br, double bi, V C) {
    boolean upper = uplo == UPPER, t = trans != NO_TRANSPOSE;
    for (int i = 0; i < N; i++) for (int j = upper ? i : 0; j <= (upper ? N - 1 : i); j++) {
      double s1r = 0, s1i = 0, s2r = 0, s2i = 0;
      for (int l = 0; l < K; l++) {
        int ai_ = t ? l * A.ld + i : i * A.ld + l, bj = t ? l * B.ld + j : j * B.ld + l;
        int bi_ = t ? l * B.ld + i : i * B.ld + l, aj = t ? l * A.ld + j : j * A.ld + l;
        double xr = A.re(ai_), xm = A.im(ai_), yr = B.re(bj), ym = B.im(bj);
        double ur = B.re(bi_), um = B.im(bi_), vr = A.re(aj), vm = A.im(aj);
        if (herm) {
          if (t) { xm = -xm; um = -um; } else { ym = -ym; vm = -vm; }
        }
        s1r += xr * yr - xm * ym; s1i += xr * ym + xm * yr;
        s2r += ur * vr - um * vm; s2i += ur * vm + um * vr;
      }
      double a2r = ar, a2i = herm ? -ai : ai;
      double sr = ar * s1r - ai * s1i + a2r * s2r - a2i * s2i, si = ar * s1i + ai * s1r + a2r * s2i + a2i * s2r;
      store(C, i * C.ld + j, sr, si, 1, 0, br, bi, herm && i == j);
    }
  }
  /** B = alpha op(A) B (left) or alpha B op(A) (right), or the solution X of op(A) X = alpha B (or X op(A) = alpha B) */
  static void trmm(int side, int uplo, int trans, int diag, int M, int N, double ar, double ai, V A, V B, boolean solve) {
    boolean left = side == LEFT;
    int n = left ? M : N;
    // work on columns (left) or rows (right) of B as vectors through the level-2 routine on a scratch allocation
    for (int v = 0; v < (left ? N : M); v++) {
      double[] re = new double[n], im = new double[n];
      for (int k = 0; k < n; k++) {
        int idx = left ? k * B.ld + v : v * B.ld + k;
        double r = B.re(idx), m = B.im(idx);
        if (solve) { re[k] = ar * r - ai * m; im[k] = ar * m + ai * r; } else { re[k] = r; im[k] = m; }
      }
      // X op(A) = B  <=>  op(A)^T X^T = B^T: transpose the operation for the right side
      int t = trans;
      if (!left) t = trans == NO_TRANSPOSE ? TRANSPOSE : NO_TRANSPOSE;
      boolean conjExtra = !left && trans == CONJ_TRANSPOSE;
      double[] outR = new double[n], outI = new double[n];
      triApply(uplo, t, conjExtra || (left && trans == CONJ_TRANSPOSE), diag, n, A, re, im, outR, outI, solve);
      for (int k = 0; k < n; k++) {
        int idx = left ? k * B.ld + v : v * B.ld + k;
        if (solve) B.set(idx, outR[k], outI[k]);
        else B.set(idx, ar * outR[k] - ai * outI[k], ar * outI[k] + ai * outR[k]);
      }
    }
  }
  /** out = T x or T out = x for T = A or A^T (conjugated when asked), A triangular dense */
  private static void triApply(int uplo, int trans, boolean conj, int diag, int n, V A, double[] xr, double[] xm, double[] or, double[] om, boolean solve) {
    boolean upper = uplo == UPPER, tr = trans != NO_TRANSPOSE, unit = diag == UNIT, lowerT = upper == tr;
    double[][] e = new double[n][];
    for (int i = 0; i < n; i++) {
      if (!solve) {
        double sr = 0, si = 0;
        for (int j = 0; j < n; j++) {
          if (lowerT ? j > i : j < i) continue;
          double[] v = el(A, upper, tr, conj, unit, i, j);
          sr += v[0] * xr[j] - v[1] * xm[j];
          si += v[0] * xm[j] + v[1] * xr[j];
        }
        or[i] = sr; om[i] = si;
      }
    }
    if (solve) {
      for (int s = 0; s < n; s++) {
        int i = lowerT ? s : n - 1 - s;
        double sr = xr[i], si = xm[i];
        for (int j = 0; j < n; j++) {
          if (j == i || (lowerT ? j > i : j < i)) continue;
          double[] v = el(A, upper, tr, conj, unit, i, j);
          sr -= v[0] * or[j] - v[1] * om[j];
          si -= v[0] * om[j] + v[1] * or[j];
        }
        double[] d = el(A, upper, tr, conj, unit, i, i);
        double den = d[0] * d[0] + d[1] * d[1];
        or[i] = (sr * d[0] + si * d[1]) / den;
        om[i] = (si * d[0] - sr * d[1]) / den;
      }
    }
  }
  private static double[] el(V A, boolean upper, boolean tr, boolean conj, boolean unit, int i, int j) {
    int r = tr ? j : i, c = tr ? i : j;
    if (r == c && unit) return new double[] {1, 0};
    if (upper ? c < r : c > r) return new double[] {0, 0};
    int idx = r * A.ld + c;
    return new double[] {A.re(idx), conj ? -A.im(idx) : A.im(idx)};
  }

  // ---------------------------------------------------------------- 8-bit matrix multiply with offsets (gemmlowp's arithmetic)
  static void bnnm(int M, int N, int K, Allocation A, int aOffset, Allocation B, int bOffset, Allocation C, int cOffset, int cMult) {
    int lda = Math.max(1, A.mType.getX()), ldb = Math.max(1, B.mType.getX()), ldc = Math.max(1, C.mType.getX());
    byte[] a = A.mData, b = B.mData, c = C.mData;
    int a0 = A.offset(0, 0, 0), b0 = B.offset(0, 0, 0), c0 = C.offset(0, 0, 0);
    for (int j = 0; j < N; j++) {
      for (int i = 0; i < M; i++) {
        int total = 0;
        for (int l = 0; l < K; l++) total += ((a[a0 + i * lda + l] & 0xff) - aOffset) * ((b[b0 + j * ldb + l] & 0xff) - bOffset);
        long output = (((long) (total + cOffset) * cMult) + (1 << 20)) >> 21;
        c[c0 + ldc * i + j] = (byte) Math.max(0, Math.min(255, output));
      }
    }
  }
}

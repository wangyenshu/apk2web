package android.renderscript;

/**
 * The intrinsics' kernels on the CPU, with the arithmetic of AOSP's reference CPU driver (frameworks/rs/cpu_ref:
 * rsCpuIntrinsic*.cpp, the portable C paths): the same weights, fixed-point steps, rounding and clamping.
 */
final class RsCpu {
  private RsCpu() {}
  static final int CONVOLVE_3X3 = 1, COLOR_MATRIX = 2, LUT = 3, CONVOLVE_5X5 = 4, BLUR = 5, YUV_TO_RGB = 6, BLEND = 7, LUT_3D = 8,
      HISTOGRAM = 9, RESIZE = 12, BLAS = 13;

  // ---------------------------------------------------------------- cells
  /** component c of the cell at byte offset o, as a float (8, 16 and 32-bit integers, 16, 32 and 64-bit floats) */
  static float get(byte[] d, int o, Element.DataType t, int c) {
    int p = o + c * t.mSize;
    switch (t) {
      case UNSIGNED_8: case BOOLEAN: return d[p] & 0xff;
      case SIGNED_8: return d[p];
      case UNSIGNED_16: return (d[p] & 0xff) | (d[p + 1] & 0xff) << 8;
      case SIGNED_16: return (short) ((d[p] & 0xff) | (d[p + 1] & 0xff) << 8);
      case FLOAT_16: return halfToFloat((short) ((d[p] & 0xff) | (d[p + 1] & 0xff) << 8));
      case UNSIGNED_32: return Allocation.getInt(d, p) & 0xffffffffL;
      case SIGNED_32: return Allocation.getInt(d, p);
      case FLOAT_32: return Float.intBitsToFloat(Allocation.getInt(d, p));
      case FLOAT_64: return (float) Double.longBitsToDouble(Allocation.getLong(d, p));
      case UNSIGNED_64: case SIGNED_64: return Allocation.getLong(d, p);
      default: return 0;
    }
  }
  /** stores v (already rounded for integer types) into component c, converting as C's casts do */
  static void set(byte[] d, int o, Element.DataType t, int c, float v) {
    int p = o + c * t.mSize;
    switch (t) {
      case UNSIGNED_8: case SIGNED_8: case BOOLEAN: d[p] = (byte) (int) v; break;
      case UNSIGNED_16: case SIGNED_16: { int i = (int) v; d[p] = (byte) i; d[p + 1] = (byte) (i >> 8); break; }
      case FLOAT_16: { short h = floatToHalf(v); d[p] = (byte) h; d[p + 1] = (byte) (h >> 8); break; }
      case UNSIGNED_32: Allocation.putInt(d, p, (int) (long) v); break;
      case SIGNED_32: Allocation.putInt(d, p, (int) v); break;
      case FLOAT_32: Allocation.putInt(d, p, Float.floatToRawIntBits(v)); break;
      case FLOAT_64: Allocation.putLong(d, p, Double.doubleToRawLongBits(v)); break;
      case UNSIGNED_64: case SIGNED_64: Allocation.putLong(d, p, (long) v); break;
      default: break;
    }
  }
  static float halfToFloat(short h) {
    int s = (h >> 15) & 1, e = (h >> 10) & 0x1f, m = h & 0x3ff;
    float v = e == 0 ? m * (1f / (1 << 24)) : e == 31 ? (m == 0 ? Float.POSITIVE_INFINITY : Float.NaN) : (float) ((1024 + m) * Math.pow(2, e - 25));
    return s != 0 ? -v : v;
  }
  static short floatToHalf(float f) {
    int bits = Float.floatToIntBits(f), s = (bits >>> 16) & 0x8000, e = ((bits >>> 23) & 0xff) - 127 + 15, m = bits & 0x7fffff;
    if (e <= 0) return (short) s;
    if (e >= 31) return (short) (s | 0x7c00 | (Float.isNaN(f) ? 0x200 : 0));
    return (short) (s | e << 10 | (m + 0x1000) >> 13);
  }
  static boolean isFloat(Element.DataType t) { return t == Element.DataType.FLOAT_16 || t == Element.DataType.FLOAT_32 || t == Element.DataType.FLOAT_64; }
  /** the largest value of an unsigned integer component */
  static float max(Element.DataType t) { return t == Element.DataType.UNSIGNED_16 ? 65535f : 255f; }
  /** components stored per cell: vectors of 3 take 4 */
  static int stored(Element e) { return e.mVectorSize == 3 ? 4 : e.mVectorSize; }
  static float[] floats(byte[] b, int n, float[] def) {
    if (b == null) return def;
    float[] f = new float[n];
    for (int i = 0; i < n && 4 * i + 3 < b.length; i++) f[i] = Float.intBitsToFloat(Allocation.getInt(b, 4 * i));
    return f;
  }

  /** the launch: cells of the output (or of the first input), limited by the options */
  static int[] range(Allocation a, Script.LaunchOptions sc) {
    int dx = Math.max(1, a.mCurrentDimX), dy = Math.max(1, a.mCurrentDimY), dz = Math.max(1, a.mCurrentDimZ);
    int x0 = 0, x1 = dx, y0 = 0, y1 = dy, z0 = 0, z1 = dz;
    if (sc != null) {
      if (sc.getXEnd() > 0) { x0 = sc.getXStart(); x1 = Math.min(dx, sc.getXEnd()); }
      if (sc.getYEnd() > 0) { y0 = sc.getYStart(); y1 = Math.min(dy, sc.getYEnd()); }
      if (sc.getZEnd() > 0) { z0 = sc.getZStart(); z1 = Math.min(dz, sc.getZEnd()); }
    }
    return new int[] {x0, x1, y0, y1, z0, z1};
  }
  private static Allocation input(Script s, int slot) {
    Object o = s.varObject(slot);
    if (!(o instanceof Allocation)) throw new RSInvalidStateException("The intrinsic's input allocation is not set.");
    return (Allocation) o;
  }

  static void forEach(Script s, int slot, Allocation[] ains, Allocation aout, Script.LaunchOptions sc) {
    Allocation ain = ains == null || ains.length == 0 ? null : ains[0];
    switch (s.mIntrinsic) {
      case BLUR: blur(s, aout, sc); break;
      case COLOR_MATRIX: colorMatrix(s, ain, aout, sc); break;
      case CONVOLVE_3X3: convolve(s, aout, sc, 3); break;
      case CONVOLVE_5X5: convolve(s, aout, sc, 5); break;
      case LUT: lut(s, ain, aout, sc); break;
      case LUT_3D: lut3d(s, ain, aout, sc); break;
      case HISTOGRAM: histogram(s, slot, ain, sc); break;
      case RESIZE: resize(s, aout, sc); break;
      case YUV_TO_RGB: yuvToRgb(s, aout, sc); break;
      case BLEND: blend(slot, ain, aout, sc); break;
      default: throw new RSRuntimeException("Intrinsic " + s.mIntrinsic + " has no kernel " + slot);
    }
  }

  // ---------------------------------------------------------------- blur: separable gaussian, sigma = 0.4 r + 0.6
  static void blur(Script s, Allocation aout, Script.LaunchOptions sc) {
    Allocation in = input(s, 1);
    float radius = s.varBytes(0) == null ? 5f : s.getVarF(0);
    float sigma = 0.4f * radius + 0.6f, coeff1 = 1.0f / ((float) Math.sqrt(2.0f * (float) Math.PI) * sigma), coeff2 = -1.0f / (2.0f * sigma * sigma);
    int iradius = (int) ((float) Math.ceil(radius) + 0.5f);
    float[] fp = new float[2 * iradius + 1];
    float normalize = 0;
    for (int r = -iradius; r <= iradius; r++) {
      fp[r + iradius] = coeff1 * (float) Math.pow(2.718281828459045f, (float) r * r * coeff2);
      normalize += fp[r + iradius];
    }
    for (int i = 0; i < fp.length; i++) fp[i] *= 1.0f / normalize;
    int[] rg = range(aout, sc);
    int dimX = Math.max(1, aout.mCurrentDimX), dimY = Math.max(1, aout.mCurrentDimY);
    int vs = in.mType.mElement.mVectorSize == 1 ? 1 : 4;
    float[] buf = new float[dimX * vs];
    byte[] src = in.mData, dst = aout.mData;
    for (int y = rg[2]; y < rg[3]; y++) {
      for (int x = 0; x < dimX; x++) {
        for (int c = 0; c < vs; c++) {
          float sum = 0;
          for (int r = -iradius; r <= iradius; r++) {
            int vy = Math.min(Math.max(y + r, 0), dimY - 1);
            sum += (src[in.offset(x, vy, 0) + c] & 0xff) * fp[r + iradius];
          }
          buf[x * vs + c] = sum;
        }
      }
      for (int x = rg[0]; x < rg[1]; x++) {
        int o = aout.offset(x, y, 0);
        for (int c = 0; c < vs; c++) {
          float sum = 0;
          for (int r = -iradius; r <= iradius; r++) sum += buf[Math.min(Math.max(x + r, 0), dimX - 1) * vs + c] * fp[r + iradius];
          dst[o + c] = (byte) (int) Math.min(255f, Math.max(0f, sum));
        }
      }
    }
  }

  // ---------------------------------------------------------------- color matrix: out = in * M + add, scaled between 8-bit and float
  static final float[] IDENTITY = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
  static void colorMatrix(Script s, Allocation ain, Allocation aout, Script.LaunchOptions sc) {
    float[] fp = floats(s.varBytes(0), 16, IDENTITY), fpa = floats(s.varBytes(1), 4, new float[4]);
    Element ein = ain.mType.mElement, eout = aout.mType.mElement;
    boolean fin = isFloat(ein.mType), fout = isFloat(eout.mType);
    float fpMul, addMul;
    if (ein.mType == eout.mType) { fpMul = 1; addMul = eout.mType == Element.DataType.UNSIGNED_8 ? 255 : 1; }
    else if (eout.mType == Element.DataType.UNSIGNED_8) { fpMul = 255; addMul = 255; }
    else { fpMul = 1f / 255f; addMul = 1; }
    float[] coeff = new float[16], add = new float[4];
    for (int i = 0; i < 16; i++) coeff[i] = fp[i] * fpMul;
    float half = fpMul > 254f ? 0.5f : 0f;
    for (int i = 0; i < 4; i++) add[i] = fpa[i] * addMul + half;
    int vin = ein.mVectorSize, vout = eout.mVectorSize;
    int[] rg = range(aout, sc);
    float[] f = new float[4];
    for (int z = rg[4]; z < rg[5]; z++) for (int y = rg[2]; y < rg[3]; y++) for (int x = rg[0]; x < rg[1]; x++) {
      int io = ain.offset(x, y, z), oo = aout.offset(x, y, z);
      for (int c = 0; c < 4; c++) f[c] = c < vin ? get(ain.mData, io, ein.mType, c) : 0;
      if (vin == 3) f[3] = 0;
      for (int j = 0; j < 4; j++) {
        float sum = f[0] * coeff[j] + f[1] * coeff[4 + j] + f[2] * coeff[8 + j] + f[3] * coeff[12 + j] + add[j];
        if (!fout) sum = sum < 0 ? 0 : (sum > 255.5f ? 255.5f : sum);
        if (j < stored(eout)) set(aout.mData, oo, eout.mType, j, fout ? sum : (float) Math.floor(sum));
      }
    }
  }

  // ---------------------------------------------------------------- convolutions (edges clamped)
  static void convolve(Script s, Allocation aout, Script.LaunchOptions sc, int n) {
    Allocation in = input(s, 1);
    float[] coeff = floats(s.varBytes(0), n * n, null);
    if (coeff == null) { coeff = new float[n * n]; coeff[n * n / 2] = 1; }
    Element e = aout.mType.mElement;
    boolean fl = isFloat(e.mType);
    float top = max(e.mType);
    int vs = stored(e), dimX = Math.max(1, aout.mCurrentDimX), dimY = Math.max(1, aout.mCurrentDimY), h = n / 2;
    int[] rg = range(aout, sc);
    for (int y = rg[2]; y < rg[3]; y++) for (int x = rg[0]; x < rg[1]; x++) {
      int oo = aout.offset(x, y, 0);
      for (int c = 0; c < vs; c++) {
        float px = 0;
        for (int j = 0; j < n; j++) {
          int sy = Math.min(Math.max(y + j - h, 0), dimY - 1);
          for (int i = 0; i < n; i++) {
            int sx = Math.min(Math.max(x + i - h, 0), dimX - 1);
            px += get(in.mData, in.offset(sx, sy, 0), e.mType, c) * coeff[j * n + i];
          }
        }
        set(aout.mData, oo, e.mType, c, fl ? px : (float) Math.floor(Math.min(top, Math.max(0f, px + 0.5f))));
      }
    }
  }

  // ---------------------------------------------------------------- lookup tables
  static void lut(Script s, Allocation ain, Allocation aout, Script.LaunchOptions sc) {
    Allocation t = (Allocation) s.varObject(0);
    byte[] tab = t.mData;
    int[] rg = range(aout, sc);
    for (int z = rg[4]; z < rg[5]; z++) for (int y = rg[2]; y < rg[3]; y++) for (int x = rg[0]; x < rg[1]; x++) {
      int io = ain.offset(x, y, z), oo = aout.offset(x, y, z);
      for (int c = 0; c < 4; c++) aout.mData[oo + c] = tab[256 * c + (ain.mData[io + c] & 0xff)];
    }
  }
  static void lut3d(Script s, Allocation ain, Allocation aout, Script.LaunchOptions sc) {
    Allocation l = (Allocation) s.varObject(0);
    if (l == null) throw new RSInvalidStateException("The 3D lookup table is not set.");
    int dx = l.mType.mDimX - 1, dy = l.mType.mDimY - 1, dz = l.mType.mDimZ - 1;
    int mx = (int) ((1f / 255f) * dx * 0x8000), my = (int) ((1f / 255f) * dy * 0x8000), mz = (int) ((1f / 255f) * dz * 0x8000);
    byte[] lt = l.mData;
    int[] rg = range(aout, sc);
    for (int z = rg[4]; z < rg[5]; z++) for (int y = rg[2]; y < rg[3]; y++) for (int x = rg[0]; x < rg[1]; x++) {
      int io = ain.offset(x, y, z), oo = aout.offset(x, y, z);
      int bx = (ain.mData[io] & 0xff) * mx, by = (ain.mData[io + 1] & 0xff) * my, bz = (ain.mData[io + 2] & 0xff) * mz;
      int cx = bx >> 15, cy = by >> 15, cz = bz >> 15;
      int w2x = bx & 0x7fff, w2y = by & 0x7fff, w2z = bz & 0x7fff, w1x = 0x8000 - w2x, w1y = 0x8000 - w2y, w1z = 0x8000 - w2z;
      int cx1 = Math.min(cx + 1, dx), cy1 = Math.min(cy + 1, dy), cz1 = Math.min(cz + 1, dz);
      for (int c = 0; c < 3; c++) {
        long v000 = lt[l.offset(cx, cy, cz) + c] & 0xff, v100 = lt[l.offset(cx1, cy, cz) + c] & 0xff;
        long v010 = lt[l.offset(cx, cy1, cz) + c] & 0xff, v110 = lt[l.offset(cx1, cy1, cz) + c] & 0xff;
        long v001 = lt[l.offset(cx, cy, cz1) + c] & 0xff, v101 = lt[l.offset(cx1, cy, cz1) + c] & 0xff;
        long v011 = lt[l.offset(cx, cy1, cz1) + c] & 0xff, v111 = lt[l.offset(cx1, cy1, cz1) + c] & 0xff;
        long yz00 = (v000 * w1x + v100 * w2x) >> 7, yz10 = (v010 * w1x + v110 * w2x) >> 7;
        long yz01 = (v001 * w1x + v101 * w2x) >> 7, yz11 = (v011 * w1x + v111 * w2x) >> 7;
        long z0 = (yz00 * w1y + yz10 * w2y) >> 15, z1 = (yz01 * w1y + yz11 * w2y) >> 15;
        long v = (z0 * w1z + z1 * w2z) >> 15;
        aout.mData[oo + c] = (byte) ((v + 0x7f) >> 8);
      }
      aout.mData[oo + 3] = ain.mData[io + 3];
    }
  }

  // ---------------------------------------------------------------- histogram: per channel (kernel 0) or of a dot product (kernel 1)
  static void histogram(Script s, int slot, Allocation ain, Script.LaunchOptions sc) {
    Allocation out = (Allocation) s.varObject(1);
    if (out == null) throw new RSInvalidStateException("The histogram's output is not set.");
    float[] dot = floats(s.varBytes(0), 4, new float[] {0.299f, 0.587f, 0.114f, 0});
    int[] doti = new int[4];
    for (int i = 0; i < 4; i++) doti[i] = (int) (dot[i] * 256.f + 0.5f);
    int vOut = out.mType.mElement.mVectorSize, vSize = slot == 0 ? (vOut == 3 ? 4 : vOut) : 1;
    int vIn = ain.mType.mElement.mVectorSize;
    int[] sums = new int[256 * vSize];
    int[] rg = range(ain, sc);
    for (int z = rg[4]; z < rg[5]; z++) for (int y = rg[2]; y < rg[3]; y++) for (int x = rg[0]; x < rg[1]; x++) {
      int io = ain.offset(x, y, z);
      if (slot == 0) {
        for (int c = 0; c < Math.min(vOut, 4); c++) sums[((ain.mData[io + c] & 0xff) * vSize) + c]++;
      } else {
        int t = 0;
        for (int c = 0; c < Math.min(vIn, 4); c++) t += doti[c] * (ain.mData[io + c] & 0xff);
        sums[(t + 0x7f) >> 8]++;
      }
    }
    for (int i = 0; i < sums.length; i++) Allocation.putInt(out.mData, i * 4, sums[i]);
  }

  // ---------------------------------------------------------------- bicubic resize
  private static float cubic(float p0, float p1, float p2, float p3, float x) {
    return p1 + 0.5f * x * (p2 - p0 + x * (2.f * p0 - 5.f * p1 + 4.f * p2 - p3 + x * (3.f * (p1 - p2) + p3 - p0)));
  }
  static void resize(Script s, Allocation aout, Script.LaunchOptions sc) {
    Allocation in = input(s, 0);
    Element e = aout.mType.mElement;
    boolean fl = isFloat(e.mType);
    int srcW = Math.max(1, in.mCurrentDimX), srcH = Math.max(1, in.mCurrentDimY);
    float scaleX = (float) srcW / Math.max(1, aout.mCurrentDimX), scaleY = (float) srcH / Math.max(1, aout.mCurrentDimY);
    int vs = stored(e);
    int[] rg = range(aout, sc);
    float[] p = new float[4];
    for (int y = rg[2]; y < rg[3]; y++) {
      float yf = (y + 0.5f) * scaleY - 0.5f;
      int starty = (int) Math.floor(yf - 1);
      yf = yf - (float) Math.floor(yf);
      int[] ys = {Math.max(0, starty), Math.max(0, starty + 1), Math.min(srcH - 1, starty + 2), Math.min(srcH - 1, starty + 3)};
      for (int x = rg[0]; x < rg[1]; x++) {
        float xf = (x + 0.5f) * scaleX - 0.5f;
        int startx = (int) Math.floor(xf - 1);
        xf = xf - (float) Math.floor(xf);
        int[] xs = {Math.max(0, startx), Math.max(0, startx + 1), Math.min(srcW - 1, startx + 2), Math.min(srcW - 1, startx + 3)};
        int oo = aout.offset(x, y, 0);
        for (int c = 0; c < vs; c++) {
          for (int j = 0; j < 4; j++) {
            p[j] = cubic(get(in.mData, in.offset(xs[0], ys[j], 0), e.mType, c), get(in.mData, in.offset(xs[1], ys[j], 0), e.mType, c),
                get(in.mData, in.offset(xs[2], ys[j], 0), e.mType, c), get(in.mData, in.offset(xs[3], ys[j], 0), e.mType, c), xf);
          }
          float v = cubic(p[0], p[1], p[2], p[3], yf);
          set(aout.mData, oo, e.mType, c, fl ? v : (float) Math.floor(Math.min(255f, Math.max(0f, v + 0.5f))));
        }
      }
    }
  }

  // ---------------------------------------------------------------- YUV (NV21, YV12, or a plain buffer holding NV21) to RGBA
  static void yuvToRgb(Script s, Allocation aout, Script.LaunchOptions sc) {
    Allocation in = input(s, 0);
    byte[] d = in.mData;
    int w = Math.max(1, aout.mCurrentDimX), h = Math.max(1, aout.mCurrentDimY);
    int yuv = in.mType.mDimYuv;
    int yStride = yuv != 0 ? Math.max(1, in.mType.mDimX) : w, ySize = yStride * (yuv != 0 ? Math.max(1, in.mType.mDimY) : h);
    int[] rg = range(aout, sc);
    for (int y = rg[2]; y < rg[3]; y++) {
      for (int x = rg[0]; x < rg[1]; x++) {
        int Y = d[y * yStride + x] & 0xff, U, V;
        if (yuv == android.graphics.ImageFormat.YV12) {
          int cw = (yStride + 1) / 2, ch = (Math.max(1, in.mType.mDimY) + 1) / 2;
          V = d[ySize + (y >> 1) * cw + (x >> 1)] & 0xff;
          U = d[ySize + cw * ch + (y >> 1) * cw + (x >> 1)] & 0xff;
        } else {
          int vo = ySize + (y >> 1) * yStride + (x >> 1) * 2;
          V = d[vo] & 0xff;
          U = d[vo + 1] & 0xff;
        }
        int yy = Y - 16, u = U - 128, v = V - 128;
        int r = (yy * 298 + v * 409 + 128) >> 8, g = (yy * 298 - u * 100 - v * 208 + 128) >> 8, b = (yy * 298 + u * 516 + 128) >> 8;
        int o = aout.offset(x, y, 0);
        aout.mData[o] = (byte) Math.min(255, Math.max(0, r));
        aout.mData[o + 1] = (byte) Math.min(255, Math.max(0, g));
        aout.mData[o + 2] = (byte) Math.min(255, Math.max(0, b));
        aout.mData[o + 3] = (byte) 255;
      }
    }
  }

  // ---------------------------------------------------------------- Porter-Duff and arithmetic blending: dst = f(src, dst)
  static void blend(int mode, Allocation ain, Allocation aout, Script.LaunchOptions sc) {
    int[] rg = range(aout, sc);
    byte[] s = ain.mData, d = aout.mData;
    int[] in = new int[4], out = new int[4];
    for (int z = rg[4]; z < rg[5]; z++) for (int y = rg[2]; y < rg[3]; y++) for (int x = rg[0]; x < rg[1]; x++) {
      int io = ain.offset(x, y, z), oo = aout.offset(x, y, z);
      for (int c = 0; c < 4; c++) { in[c] = s[io + c] & 0xff; out[c] = d[oo + c] & 0xff; }
      int[] r = new int[4];
      switch (mode) {
        case 0: break;                                                                     // clear
        case 1: System.arraycopy(in, 0, r, 0, 4); break;                                   // src
        case 2: continue;                                                                  // dst: unchanged
        case 3: for (int c = 0; c < 4; c++) r[c] = Math.min(255, (in[c] + ((out[c] * (255 - in[3])) >> 8)) & 0xffff); break;
        case 4: for (int c = 0; c < 4; c++) r[c] = Math.min(255, (out[c] + ((in[c] * (255 - out[3])) >> 8)) & 0xffff); break;
        case 5: for (int c = 0; c < 4; c++) r[c] = ((in[c] * out[3]) >> 8) & 0xff; break;
        case 6: for (int c = 0; c < 4; c++) r[c] = ((out[c] * in[3]) >> 8) & 0xff; break;
        case 7: for (int c = 0; c < 4; c++) r[c] = ((in[c] * (255 - out[3])) >> 8) & 0xff; break;
        case 8: for (int c = 0; c < 4; c++) r[c] = ((out[c] * (255 - in[3])) >> 8) & 0xff; break;
        case 9:
          for (int c = 0; c < 3; c++) r[c] = Math.min(255, (in[c] * out[3] + out[c] * (255 - in[3])) >> 8);
          r[3] = out[3];
          break;
        case 10:
          for (int c = 0; c < 3; c++) r[c] = Math.min(255, (out[c] * in[3] + in[c] * (255 - out[3])) >> 8);
          r[3] = in[3];
          break;
        case 11: for (int c = 0; c < 4; c++) r[c] = in[c] ^ out[c]; break;
        case 14: for (int c = 0; c < 4; c++) r[c] = ((in[c] * out[c]) >> 8) & 0xff; break;
        case 34: for (int c = 0; c < 4; c++) r[c] = Math.min(255, out[c] + in[c]); break;
        case 35: for (int c = 0; c < 4; c++) r[c] = Math.max(0, out[c] - in[c]); break;
        default: throw new RSIllegalArgumentException("Blend mode " + mode + " is not implemented");
      }
      for (int c = 0; c < 4; c++) d[oo + c] = (byte) r[c];
    }
  }
}

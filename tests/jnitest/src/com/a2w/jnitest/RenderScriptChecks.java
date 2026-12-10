package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.renderscript.Allocation;
import android.renderscript.Element;
import android.renderscript.FieldPacker;
import android.renderscript.Float2;
import android.renderscript.Matrix4f;
import android.renderscript.RSIllegalArgumentException;
import android.renderscript.RSRuntimeException;
import android.renderscript.RenderScript;
import android.renderscript.Script;
import android.renderscript.ScriptGroup;
import android.renderscript.ScriptIntrinsicBLAS;
import android.renderscript.ScriptIntrinsicBlend;
import android.renderscript.ScriptIntrinsicBlur;
import android.renderscript.ScriptIntrinsicColorMatrix;
import android.renderscript.ScriptIntrinsicConvolve3x3;
import android.renderscript.ScriptIntrinsicHistogram;
import android.renderscript.ScriptIntrinsicLUT;
import android.renderscript.ScriptIntrinsicResize;
import android.renderscript.ScriptIntrinsicYuvToRGB;
import android.renderscript.Type;

/** RenderScript's allocations and intrinsics, run on the CPU; expected values follow the reference driver's arithmetic. */
@SuppressWarnings("deprecation")
final class RenderScriptChecks {
  private RenderScriptChecks() {}

  static void run(MainActivity t) {
    RenderScript rs = RenderScript.create(t);
    try {
      allocations(t, rs);
      imageIntrinsics(t, rs);
      blas(t, rs);
      groups(t, rs);
    } finally {
      rs.destroy();
    }
  }

  static void allocations(MainActivity t, RenderScript rs) {
    try {
      StringBuilder b = new StringBuilder();
      Allocation a = Allocation.createSized(rs, Element.I32(rs), 5);
      a.copyFrom(new int[] {1, 2, 3, 4, 5});
      a.copy1DRangeFrom(1, 2, new int[] {20, 30});
      int[] back = new int[5];
      a.copyTo(back);
      boolean oneD = java.util.Arrays.equals(back, new int[] {1, 20, 30, 4, 5}) && a.getBytesSize() == 20;
      boolean typed = false;
      try { a.copyFrom(new float[5]); } catch (RSIllegalArgumentException e) { typed = true; }
      b.append(oneD).append(typed).append(' ');
      Type t2 = new Type.Builder(rs, Element.F32(rs)).setX(3).setY(2).create();
      Allocation m = Allocation.createTyped(rs, t2);
      m.copyFrom(new float[] {1, 2, 3, 4, 5, 6});
      float[] row = new float[2];
      m.copy2DRangeTo(1, 1, 2, 1, row);
      Allocation m2 = Allocation.createTyped(rs, new Type.Builder(rs, Element.F32(rs)).setX(3).setY(2).create());
      m2.copyFrom(m);
      float[] all = new float[6];
      m2.copyTo(all);
      boolean twoD = row[0] == 5 && row[1] == 6 && all[5] == 6 && t2.getCount() == 6 && m.getType().equals(m2.getType());
      b.append(twoD).append(' ');
      Element s = new Element.Builder(rs).add(Element.I32(rs), "id").add(Element.F32_2(rs), "pos").create();
      Allocation st = Allocation.createSized(rs, s, 2);
      FieldPacker fp = new FieldPacker(12);
      fp.addI32(7);
      fp.addF32(new Float2(1.5f, 2.5f));
      st.setFromFieldPacker(1, fp);
      byte[] raw = new byte[24];
      st.copy1DRangeToUnchecked(0, 2, raw);
      java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(raw).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      boolean struct = s.getBytesSize() == 12 && s.getSubElementCount() == 2 && s.getSubElementOffsetBytes(1) == 4 && bb.getInt(12) == 7
          && bb.getFloat(16) == 1.5f && bb.getFloat(20) == 2.5f && Element.U8_4(rs).isCompatible(Element.RGBA_8888(rs))
          && Element.F32_3(rs).getBytesSize() == 16;
      b.append(struct);
      Bitmap bmp = Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888);
      bmp.eraseColor(0xff336699);
      Allocation ba = Allocation.createFromBitmap(rs, bmp);
      byte[] px = new byte[4 * 4 * 3];
      ba.copyTo(px);
      boolean bitmap = ba.getElement().getDataKind() == Element.DataKind.PIXEL_RGBA && (px[0] & 0xff) == 0x33 && (px[1] & 0xff) == 0x66
          && (px[2] & 0xff) == 0x99 && (px[3] & 0xff) == 0xff;
      boolean scriptC = false;
      try {
        new android.renderscript.ScriptC(rs, t.getResources(), R.string.app_name) {};
      } catch (RSRuntimeException e) { scriptC = true; } catch (Throwable e) { scriptC = e instanceof RuntimeException; }
      t.check("RenderScript allocations: 1D, 2D, typed checks, structures and field packers, bitmaps; ScriptC fails to load",
          oneD && typed && twoD && struct && bitmap && scriptC, b + " " + bitmap + scriptC);
    } catch (Throwable e) { t.check("RenderScript allocations", false, String.valueOf(e)); }
  }

  static Allocation rgba(RenderScript rs, int w, int h, int... px) {
    Allocation a = Allocation.createTyped(rs, new Type.Builder(rs, Element.U8_4(rs)).setX(w).setY(h).create());
    byte[] b = new byte[px.length * 4];
    for (int i = 0; i < px.length; i++) { b[4 * i] = (byte) (px[i] >> 16); b[4 * i + 1] = (byte) (px[i] >> 8); b[4 * i + 2] = (byte) px[i]; b[4 * i + 3] = (byte) (px[i] >>> 24); }
    a.copyFrom(b);
    return a;
  }
  static int[] bytes(Allocation a) {
    byte[] b = new byte[a.getBytesSize()];
    a.copyTo(b);
    int[] r = new int[b.length];
    for (int i = 0; i < b.length; i++) r[i] = b[i] & 0xff;
    return r;
  }

  static void imageIntrinsics(MainActivity t, RenderScript rs) {
    try {
      StringBuilder b = new StringBuilder();
      // blur: a uniform image stays uniform; an impulse spreads symmetrically and keeps (nearly) its sum
      int[] uni = new int[25];
      java.util.Arrays.fill(uni, 0xff808080);
      Allocation in = rgba(rs, 5, 5, uni), out = Allocation.createTyped(rs, in.getType());
      ScriptIntrinsicBlur blur = ScriptIntrinsicBlur.create(rs, Element.U8_4(rs));
      blur.setRadius(2f);
      blur.setInput(in);
      blur.forEach(out);
      int[] o = bytes(out);
      boolean uniform = o[0] == 0x7f || o[0] == 0x80;
      int[] imp = new int[49];
      imp[24] = 0xffffffff;
      Allocation in2 = rgba(rs, 7, 7, imp), out2 = Allocation.createTyped(rs, in2.getType());
      blur.setInput(in2);
      blur.forEach(out2);
      int[] o2 = bytes(out2);
      boolean spread = o2[24 * 4] > 0 && o2[24 * 4] < 255 && o2[23 * 4] == o2[25 * 4] && o2[17 * 4] == o2[31 * 4] && o2[23 * 4] > o2[22 * 4];
      boolean radius = false;
      try { blur.setRadius(30f); } catch (RSIllegalArgumentException e) { radius = true; }
      b.append(uniform).append(spread).append(radius).append(' ');
      // color matrix: greyscale of (200, 100, 50)
      Allocation c1 = rgba(rs, 1, 1, 0xffc86432), c2 = Allocation.createTyped(rs, c1.getType());
      ScriptIntrinsicColorMatrix cm = ScriptIntrinsicColorMatrix.create(rs);
      cm.setGreyscale();
      cm.forEach(c1, c2);
      int[] g = bytes(c2);
      int grey = (int) (200 * 0.299f + 100 * 0.587f + 50 * 0.114f);
      Matrix4f swap = new Matrix4f(new float[] {0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1});
      cm.setColorMatrix(swap);
      cm.setAdd(0.1f, 0, 0, 0);
      cm.forEach(c1, c2);
      int[] sw = bytes(c2);
      boolean matrix = g[0] == grey && g[1] == grey && g[2] == grey && g[3] == 255 && sw[0] == 50 + 25 && sw[1] == 100 && sw[2] == 200;
      b.append(matrix).append(' ').append(g[0]).append(',').append(sw[0]).append(' ');
      // 3x3 convolution: identity and box
      Allocation k1 = rgba(rs, 3, 3, 0xff000000, 0xff000000, 0xff000000, 0xff000000, 0xff090909, 0xff000000, 0xff000000, 0xff000000, 0xff000000);
      Allocation k2 = Allocation.createTyped(rs, k1.getType());
      ScriptIntrinsicConvolve3x3 conv = ScriptIntrinsicConvolve3x3.create(rs, Element.U8_4(rs));
      float n = 1f / 9f;
      conv.setCoefficients(new float[] {n, n, n, n, n, n, n, n, n});
      conv.setInput(k1);
      conv.forEach(k2);
      int[] cv = bytes(k2);
      boolean convolve = cv[4 * 4] == 1 && cv[0] == 1 && cv[3] == 255;
      b.append(convolve).append(' ');
      // lookup table: invert red
      ScriptIntrinsicLUT lut = ScriptIntrinsicLUT.create(rs, Element.U8_4(rs));
      for (int i = 0; i < 256; i++) lut.setRed(i, 255 - i);
      lut.forEach(c1, c2);
      int[] lu = bytes(c2);
      boolean table = lu[0] == 55 && lu[1] == 100 && lu[2] == 50;
      // histogram of 4 pixels
      Allocation h1 = rgba(rs, 4, 1, 0xff000000, 0xff000000, 0xff0000ff, 0xffffffff);
      Allocation hist = Allocation.createSized(rs, Element.I32_4(rs), 256);
      ScriptIntrinsicHistogram hg = ScriptIntrinsicHistogram.create(rs, Element.U8_4(rs));
      hg.setOutput(hist);
      hg.forEach(h1);
      int[] hv = new int[1024];
      hist.copyTo(hv);
      boolean histogram = hv[0] == 3 && hv[255 * 4] == 1 && hv[2] == 2 && hv[255 * 4 + 2] == 2 && hv[255 * 4 + 3] == 4;
      b.append(table).append(histogram).append(' ');
      // blend: src over a half transparent source
      Allocation src = rgba(rs, 1, 1, 0x80800000), dst = rgba(rs, 1, 1, 0xff0000ff);
      ScriptIntrinsicBlend bl = ScriptIntrinsicBlend.create(rs, Element.U8_4(rs));
      bl.forEachSrcOver(src, dst);
      int[] bo = bytes(dst);
      boolean blend = bo[0] == 0x80 && bo[2] == (255 * 127) >> 8 && bo[3] == 128 + ((255 * 127) >> 8);
      // resize 2x2 -> 4x4 keeps corners' colors close
      Allocation r1 = rgba(rs, 2, 2, 0xff000000, 0xffffffff, 0xff000000, 0xffffffff);
      Allocation r2 = Allocation.createTyped(rs, new Type.Builder(rs, Element.U8_4(rs)).setX(4).setY(4).create());
      ScriptIntrinsicResize rz = ScriptIntrinsicResize.create(rs);
      rz.setInput(r1);
      rz.forEach_bicubic(r2);
      int[] ro = bytes(r2);
      boolean resize = ro[0] == 0 && ro[3 * 4] == 255 && ro[4] < ro[2 * 4];
      // NV21 of a 2x2 grey frame
      byte[] nv21 = {(byte) 126, (byte) 126, (byte) 126, (byte) 126, (byte) 128, (byte) 128};
      Allocation yuv = Allocation.createSized(rs, Element.U8(rs), nv21.length);
      yuv.copyFrom(nv21);
      Allocation rgb = Allocation.createTyped(rs, new Type.Builder(rs, Element.U8_4(rs)).setX(2).setY(2).create());
      ScriptIntrinsicYuvToRGB y2r = ScriptIntrinsicYuvToRGB.create(rs, Element.U8_4(rs));
      y2r.setInput(yuv);
      y2r.forEach(rgb);
      int[] yo = bytes(rgb);
      int expect = ((126 - 16) * 298 + 128) >> 8;
      boolean yuvOk = yo[0] == expect && yo[1] == expect && yo[2] == expect && yo[3] == 255;
      b.append(blend).append(resize).append(yuvOk).append(' ').append(bo[0]).append(',').append(bo[2]).append(' ').append(yo[0]);
      t.check("RenderScript image intrinsics: blur, color matrix, convolution, LUT, histogram, blend, bicubic resize, YUV",
          uniform && spread && radius && matrix && convolve && table && histogram && blend && resize && yuvOk, b.toString());
    } catch (Throwable e) { t.check("RenderScript intrinsics", false, String.valueOf(e)); }
  }

  static Allocation mat(RenderScript rs, Element e, int rows, int cols, float... v) {
    Allocation a = Allocation.createTyped(rs, new Type.Builder(rs, e).setX(cols).setY(rows).create());
    a.copyFrom(v);
    return a;
  }

  static void blas(MainActivity t, RenderScript rs) {
    try {
      ScriptIntrinsicBLAS blas = ScriptIntrinsicBLAS.create(rs);
      // C = A B for A 2x3, B 3x2 (row-major)
      Allocation A = mat(rs, Element.F32(rs), 2, 3, 1, 2, 3, 4, 5, 6);
      Allocation B = mat(rs, Element.F32(rs), 3, 2, 7, 8, 9, 10, 11, 12);
      Allocation C = mat(rs, Element.F32(rs), 2, 2, 1, 1, 1, 1);
      blas.SGEMM(ScriptIntrinsicBLAS.NO_TRANSPOSE, ScriptIntrinsicBLAS.NO_TRANSPOSE, 1f, A, B, 2f, C);
      float[] c = new float[4];
      C.copyTo(c);
      boolean gemm = c[0] == 60 && c[1] == 66 && c[2] == 141 && c[3] == 156;
      // y = A^T x
      Allocation x = Allocation.createSized(rs, Element.F32(rs), 2), y = Allocation.createSized(rs, Element.F32(rs), 3);
      x.copyFrom(new float[] {1, -1});
      blas.SGEMV(ScriptIntrinsicBLAS.TRANSPOSE, 1f, A, x, 1, 0f, y, 1);
      float[] yv = new float[3];
      y.copyTo(yv);
      boolean gemv = yv[0] == -3 && yv[1] == -3 && yv[2] == -3;
      // solve an upper triangular system: [[2, 1], [0, 4]] x = [5, 8]
      Allocation T = mat(rs, Element.F32(rs), 2, 2, 2, 1, 99, 4);
      Allocation bx = Allocation.createSized(rs, Element.F32(rs), 2);
      bx.copyFrom(new float[] {5, 8});
      blas.STRSV(ScriptIntrinsicBLAS.UPPER, ScriptIntrinsicBLAS.NO_TRANSPOSE, ScriptIntrinsicBLAS.NON_UNIT, T, bx, 1);
      float[] sv = new float[2];
      bx.copyTo(sv);
      boolean trsv = sv[0] == 1.5f && sv[1] == 2f;
      // complex: (1+2i) * (3+4i) as 1x1 matrices
      Allocation ca = Allocation.createTyped(rs, new Type.Builder(rs, Element.F32_2(rs)).setX(1).setY(1).create());
      Allocation cb = Allocation.createTyped(rs, ca.getType()), cc = Allocation.createTyped(rs, ca.getType());
      ca.copyFrom(new float[] {1, 2});
      cb.copyFrom(new float[] {3, 4});
      blas.CGEMM(ScriptIntrinsicBLAS.NO_TRANSPOSE, ScriptIntrinsicBLAS.CONJ_TRANSPOSE, new Float2(1, 0), ca, cb, new Float2(0, 0), cc);
      float[] cz = new float[2];
      cc.copyTo(cz);
      boolean complex = cz[0] == 11 && cz[1] == 2;   // (1+2i)(3-4i)
      // 8-bit: C = ((A - 1)(B - 2)^T + 0) * 2^21 >> 21
      Allocation a8 = Allocation.createTyped(rs, new Type.Builder(rs, Element.U8(rs)).setX(2).setY(1).create());
      Allocation b8 = Allocation.createTyped(rs, new Type.Builder(rs, Element.U8(rs)).setX(2).setY(1).create());
      Allocation c8 = Allocation.createTyped(rs, new Type.Builder(rs, Element.U8(rs)).setX(1).setY(1).create());
      a8.copyFrom(new byte[] {3, 5});
      b8.copyFrom(new byte[] {4, 6});
      blas.BNNM(a8, 1, b8, 2, c8, 0, 1 << 21);
      byte[] r8 = new byte[1];
      c8.copyTo(r8);
      boolean bnnm = r8[0] == 2 * 2 + 4 * 4;
      boolean wrongType = false;
      try { blas.DGEMM(ScriptIntrinsicBLAS.NO_TRANSPOSE, ScriptIntrinsicBLAS.NO_TRANSPOSE, 1, A, B, 0, C); } catch (RSRuntimeException e) { wrongType = true; }
      t.check("RenderScript BLAS: GEMM, GEMV, TRSV, complex GEMM, BNNM, element checks", gemm && gemv && trsv && complex && bnnm && wrongType,
          java.util.Arrays.toString(c) + " " + java.util.Arrays.toString(yv) + " " + java.util.Arrays.toString(sv) + " " + java.util.Arrays.toString(cz) + " " + r8[0]);
    } catch (Throwable e) { t.check("RenderScript BLAS", false, String.valueOf(e)); }
  }

  static void groups(MainActivity t, RenderScript rs) {
    try {
      // a color matrix feeding a LUT, as a script group
      Allocation in = rgba(rs, 1, 1, 0xffc86432), out = Allocation.createTyped(rs, in.getType());
      ScriptIntrinsicColorMatrix cm = ScriptIntrinsicColorMatrix.create(rs);
      cm.setGreyscale();
      ScriptIntrinsicLUT lut = ScriptIntrinsicLUT.create(rs, Element.U8_4(rs));
      for (int i = 0; i < 256; i++) lut.setRed(i, 255 - i);
      lut.forEach(in, out);   // uploads the table (script groups run the kernel only)
      ScriptGroup.Builder b = new ScriptGroup.Builder(rs);
      b.addKernel(cm.getKernelID());
      b.addKernel(lut.getKernelID());
      b.addConnection(in.getType(), cm.getKernelID(), lut.getKernelID());
      ScriptGroup g = b.create();
      g.setInput(cm.getKernelID(), in);
      g.setOutput(lut.getKernelID(), out);
      g.execute();
      int[] o = bytes(out);
      int grey = (int) (200 * 0.299f + 100 * 0.587f + 50 * 0.114f);
      boolean first = o[0] == 255 - grey && o[1] == grey;
      // the same with the second API
      ScriptGroup.Builder2 b2 = new ScriptGroup.Builder2(rs);
      ScriptGroup.Input input = b2.addInput();
      ScriptGroup.Closure c1 = b2.addKernel(cm.getKernelID(), in.getType(), input);
      ScriptGroup.Closure c2 = b2.addKernel(lut.getKernelID(), in.getType(), c1.getReturn());
      ScriptGroup g2 = b2.create("greyInvert", c2.getReturn());
      Object[] res = g2.execute(in);
      int[] o2 = bytes((Allocation) res[0]);
      boolean second = o2[0] == 255 - grey && o2[2] == grey;
      Script.LaunchOptions lo = new Script.LaunchOptions().setX(1, 2);
      Allocation wide = rgba(rs, 3, 1, 0xff010101, 0xff020202, 0xff030303), wout = rgba(rs, 3, 1, 0, 0, 0);
      cm.forEach(wide, wout, lo);
      int[] w = bytes(wout);
      boolean launch = w[0] == 0 && w[4] >= 1 && w[4] <= 2 && w[7] == 255 && w[8] == 0;
      t.check("RenderScript script groups (both APIs) and launch options", first && second && launch,
          o[0] + "," + o[1] + " " + o2[0] + " " + w[4]);
    } catch (Throwable e) { t.check("RenderScript script groups", false, String.valueOf(e)); }
  }
}

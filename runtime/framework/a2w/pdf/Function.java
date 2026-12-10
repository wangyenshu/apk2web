package a2w.pdf;

import java.util.ArrayList;
import java.util.List;

/**
 * (not API) PDF functions (ISO 32000-1 7.10): sampled (type 0), exponential (type 2), stitching (type 3) and PostScript
 * calculator (type 4) functions, an array of single-output functions acting as one.
 */
abstract class Function {
  double[] domain = {0, 1}, range;

  abstract double[] call(double[] in);

  static Function make(PdfFile f, Object o) {
    o = f.resolve(o);
    if (o instanceof List) {
      final ArrayList<Function> fs = new ArrayList<>();
      for (Object x : (List<?>) o) { Function g = make(f, x); if (g != null) fs.add(g); }
      return new Function() {
        @Override double[] call(double[] in) {
          double[] out = new double[fs.size()];
          for (int i = 0; i < fs.size(); i++) out[i] = fs.get(i).call(in)[0];
          return out;
        }
      };
    }
    Obj.Dict d = o instanceof Obj.Stream ? ((Obj.Stream) o).dict : o instanceof Obj.Dict ? (Obj.Dict) o : null;
    if (d == null) return null;
    int type = Obj.integer(f.resolve(d.get("FunctionType")), -1);
    Function fn;
    switch (type) {
      case 0: fn = o instanceof Obj.Stream ? new Sampled(f, (Obj.Stream) o) : null; break;
      case 2: fn = new Exponential(f, d); break;
      case 3: fn = new Stitching(f, d); break;
      case 4: fn = o instanceof Obj.Stream ? new Calculator(Filters.decode(f, (Obj.Stream) o, null)) : null; break;
      default: fn = null;
    }
    if (fn == null) return null;
    double[] dom = nums(f, d.get("Domain"));
    if (dom != null) fn.domain = dom;
    fn.range = nums(f, d.get("Range"));
    return fn;
  }
  static double[] nums(PdfFile f, Object o) {
    List<Object> a = f.array(o);
    if (a == null) return null;
    double[] r = new double[a.size()];
    for (int i = 0; i < r.length; i++) r[i] = Obj.num(f.resolve(a.get(i)), 0);
    return r;
  }
  double[] eval(double... in) {
    double[] x = in.clone();
    for (int i = 0; i < x.length && 2 * i + 1 < domain.length; i++) x[i] = clamp(x[i], domain[2 * i], domain[2 * i + 1]);
    double[] y = call(x);
    if (range != null) for (int i = 0; i < y.length && 2 * i + 1 < range.length; i++) y[i] = clamp(y[i], range[2 * i], range[2 * i + 1]);
    return y;
  }
  static double clamp(double v, double lo, double hi) { return v < lo ? lo : v > hi ? hi : v; }

  static final class Exponential extends Function {
    final double[] c0, c1;
    final double n;
    Exponential(PdfFile f, Obj.Dict d) {
      double[] a = nums(f, d.get("C0")), b = nums(f, d.get("C1"));
      c0 = a != null ? a : new double[] {0};
      c1 = b != null ? b : new double[] {1};
      n = Obj.num(f.resolve(d.get("N")), 1);
    }
    @Override double[] call(double[] in) {
      double x = Math.pow(in[0], n);
      double[] out = new double[c0.length];
      for (int i = 0; i < out.length; i++) out[i] = c0[i] + x * ((i < c1.length ? c1[i] : 1) - c0[i]);
      return out;
    }
  }
  static final class Stitching extends Function {
    final ArrayList<Function> fns = new ArrayList<>();
    final double[] bounds, encode;
    Stitching(PdfFile f, Obj.Dict d) {
      List<Object> fs = f.array(d.get("Functions"));
      if (fs != null) for (Object x : fs) fns.add(make(f, x));
      double[] b = nums(f, d.get("Bounds")), e = nums(f, d.get("Encode"));
      bounds = b != null ? b : new double[0];
      encode = e != null ? e : new double[0];
    }
    @Override double[] call(double[] in) {
      double x = in[0];
      int k = 0;
      while (k < bounds.length && x >= bounds[k]) k++;
      if (k >= fns.size() || fns.get(k) == null) return new double[] {0};
      double lo = k == 0 ? domain[0] : bounds[k - 1], hi = k == bounds.length ? domain[1] : bounds[k];
      double e0 = 2 * k < encode.length ? encode[2 * k] : 0, e1 = 2 * k + 1 < encode.length ? encode[2 * k + 1] : 1;
      double t = hi == lo ? e0 : e0 + (x - lo) * (e1 - e0) / (hi - lo);
      return fns.get(k).eval(t);
    }
  }
  static final class Sampled extends Function {
    final int[] size;
    final int bps, outs;
    final double[] encode, decode;
    final byte[] data;
    Sampled(PdfFile f, Obj.Stream s) {
      Obj.Dict d = s.dict;
      double[] sz = nums(f, d.get("Size"));
      size = new int[sz == null ? 1 : sz.length];
      for (int i = 0; i < size.length; i++) size[i] = sz == null ? 2 : (int) sz[i];
      bps = Obj.integer(f.resolve(d.get("BitsPerSample")), 8);
      double[] r = nums(f, d.get("Range"));
      outs = r == null ? 1 : r.length / 2;
      double[] e = nums(f, d.get("Encode"));
      if (e == null) { e = new double[size.length * 2]; for (int i = 0; i < size.length; i++) e[2 * i + 1] = size[i] - 1; }
      encode = e;
      double[] dc = nums(f, d.get("Decode"));
      decode = dc != null ? dc : r;
      data = Filters.decode(f, s, null);
    }
    private double sample(int index, int out) {
      long bit = ((long) index * outs + out) * bps;
      long v = 0;
      for (int b = 0; b < bps; b++) {
        long p = bit + b;
        int byteIdx = (int) (p >> 3);
        int bitv = byteIdx < data.length ? (data[byteIdx] >> (7 - (int) (p & 7))) & 1 : 0;
        v = (v << 1) | bitv;
      }
      return v;
    }
    @Override double[] call(double[] in) {
      // multilinear in the first input, nearest for the others
      int[] idx = new int[size.length];
      double frac = 0;
      for (int i = 0; i < size.length && i < in.length; i++) {
        double e = encode[2 * i] + (in[i] - domain[2 * i]) * (encode[2 * i + 1] - encode[2 * i]) / Math.max(1e-12, domain[2 * i + 1] - domain[2 * i]);
        e = clamp(e, 0, size[i] - 1);
        idx[i] = (int) Math.floor(e);
        if (i == 0) frac = e - idx[i];
        else idx[i] = (int) Math.round(e);
      }
      double max = Math.pow(2, bps) - 1;
      double[] out = new double[outs];
      for (int o = 0; o < outs; o++) {
        int lin = 0, mul = 1;
        for (int i = 0; i < size.length; i++) { lin += idx[i] * mul; mul *= size[i]; }
        double v = sample(lin, o);
        if (frac > 0 && idx[0] + 1 < size[0]) v = v + frac * (sample(lin + 1, o) - v);
        double d0 = decode != null && 2 * o + 1 < decode.length ? decode[2 * o] : 0, d1 = decode != null && 2 * o + 1 < decode.length ? decode[2 * o + 1] : 1;
        out[o] = d0 + v * (d1 - d0) / max;
      }
      return out;
    }
  }
  /** a PostScript calculator function: its procedure parsed once, run on a stack */
  static final class Calculator extends Function {
    final List<Object> proc;
    Calculator(byte[] code) {
      Lexer l = new Lexer(code);
      l.refs = false;
      Object first = l.next();
      proc = first instanceof Obj.Op && ((Obj.Op) first).op.equals("{") ? block(l) : new ArrayList<>();
    }
    private static List<Object> block(Lexer l) {
      ArrayList<Object> out = new ArrayList<>();
      while (true) {
        Object o = l.next();
        if (o == null) return out;
        if (o instanceof Obj.Op) {
          String op = ((Obj.Op) o).op;
          if (op.equals("}")) return out;
          if (op.equals("{")) { out.add(block(l)); continue; }
        }
        out.add(o);
      }
    }
    @Override double[] call(double[] in) {
      double[] st = new double[100];
      int[] sp = {0};
      for (double v : in) st[sp[0]++] = v;
      run(proc, st, sp);
      int n = range == null ? sp[0] : Math.min(sp[0], range.length / 2);
      double[] out = new double[n];
      System.arraycopy(st, sp[0] - n, out, 0, n);
      return out;
    }
    private static void run(List<Object> proc, double[] s, int[] sp) {
      for (int i = 0; i < proc.size(); i++) {
        Object o = proc.get(i);
        if (o instanceof Number) { if (sp[0] < s.length) s[sp[0]++] = ((Number) o).doubleValue(); continue; }
        if (o instanceof Boolean) { if (sp[0] < s.length) s[sp[0]++] = (Boolean) o ? 1 : 0; continue; }
        if (o instanceof List) {
          // {proc} if, {a} {b} ifelse
          Object next = i + 1 < proc.size() ? proc.get(i + 1) : null;
          if (next instanceof Obj.Op && ((Obj.Op) next).op.equals("if")) {
            boolean c = sp[0] > 0 && s[--sp[0]] != 0;
            if (c) run((List<Object>) o, s, sp);
            i++;
          } else if (next instanceof List && i + 2 < proc.size() && proc.get(i + 2) instanceof Obj.Op && ((Obj.Op) proc.get(i + 2)).op.equals("ifelse")) {
            boolean c = sp[0] > 0 && s[--sp[0]] != 0;
            run(c ? (List<Object>) o : (List<Object>) next, s, sp);
            i += 2;
          }
          continue;
        }
        if (!(o instanceof Obj.Op)) continue;
        String op = ((Obj.Op) o).op;
        int n = sp[0];
        double a = n > 0 ? s[n - 1] : 0, b = n > 1 ? s[n - 2] : 0;
        switch (op) {
          case "add": s[n - 2] = b + a; sp[0]--; break;
          case "sub": s[n - 2] = b - a; sp[0]--; break;
          case "mul": s[n - 2] = b * a; sp[0]--; break;
          case "div": s[n - 2] = a == 0 ? 0 : b / a; sp[0]--; break;
          case "idiv": s[n - 2] = a == 0 ? 0 : (long) b / (long) a; sp[0]--; break;
          case "mod": s[n - 2] = a == 0 ? 0 : (long) b % (long) a; sp[0]--; break;
          case "neg": s[n - 1] = -a; break;
          case "abs": s[n - 1] = Math.abs(a); break;
          case "ceiling": s[n - 1] = Math.ceil(a); break;
          case "floor": s[n - 1] = Math.floor(a); break;
          case "round": s[n - 1] = Math.floor(a + 0.5); break;
          case "truncate": s[n - 1] = (long) a; break;
          case "sqrt": s[n - 1] = Math.sqrt(Math.max(0, a)); break;
          case "sin": s[n - 1] = Math.sin(Math.toRadians(a)); break;
          case "cos": s[n - 1] = Math.cos(Math.toRadians(a)); break;
          case "atan": { double r = Math.toDegrees(Math.atan2(b, a)); s[n - 2] = r < 0 ? r + 360 : r; sp[0]--; break; }
          case "exp": s[n - 2] = Math.pow(b, a); sp[0]--; break;
          case "ln": s[n - 1] = Math.log(a); break;
          case "log": s[n - 1] = Math.log10(a); break;
          case "cvi": s[n - 1] = (long) a; break;
          case "cvr": break;
          case "eq": s[n - 2] = b == a ? 1 : 0; sp[0]--; break;
          case "ne": s[n - 2] = b != a ? 1 : 0; sp[0]--; break;
          case "gt": s[n - 2] = b > a ? 1 : 0; sp[0]--; break;
          case "ge": s[n - 2] = b >= a ? 1 : 0; sp[0]--; break;
          case "lt": s[n - 2] = b < a ? 1 : 0; sp[0]--; break;
          case "le": s[n - 2] = b <= a ? 1 : 0; sp[0]--; break;
          case "and": s[n - 2] = (long) b & (long) a; sp[0]--; break;
          case "or": s[n - 2] = (long) b | (long) a; sp[0]--; break;
          case "xor": s[n - 2] = (long) b ^ (long) a; sp[0]--; break;
          case "not": s[n - 1] = a == 0 ? 1 : a == 1 ? 0 : ~(long) a; break;
          case "bitshift": s[n - 2] = a >= 0 ? (long) b << (long) a : (long) b >> (long) -a; sp[0]--; break;
          case "true": s[sp[0]++] = 1; break;
          case "false": s[sp[0]++] = 0; break;
          case "pop": sp[0]--; break;
          case "exch": s[n - 1] = b; s[n - 2] = a; break;
          case "dup": s[sp[0]++] = a; break;
          case "copy": { int k = (int) a; sp[0]--; for (int j = 0; j < k; j++) s[sp[0] + j] = s[sp[0] - k + j]; sp[0] += k; break; }
          case "index": { int k = (int) a; s[n - 1] = s[n - 2 - k]; break; }
          case "roll": {
            int j = (int) a, k = (int) b;
            sp[0] -= 2;
            if (k > 0) {
              j = ((j % k) + k) % k;
              double[] t = new double[k];
              for (int m = 0; m < k; m++) t[(m + j) % k] = s[sp[0] - k + m];
              System.arraycopy(t, 0, s, sp[0] - k, k);
            }
            break;
          }
          default: break;
        }
        if (sp[0] < 0) sp[0] = 0;
      }
    }
  }
}

package android.util;

import android.graphics.Path;
import java.util.ArrayList;

/** SVG path data ("M10,10 L20,20 A5,5 0 0 1 30,30 Z"), as vector drawables write it, to a Path (hidden platform API). */
public class PathParser {
  public static Path createPathFromPathData(String pathData) {
    Path p = new Path();
    if (pathData != null) parse(pathData, p);
    return p;
  }
  /** whether the two can be interpolated: the same commands, each with as many numbers */
  public static boolean canMorph(PathData a, PathData b) {
    if (a == null || b == null || a.nodes.length != b.nodes.length) return false;
    for (int i = 0; i < a.nodes.length; i++) {
      if (a.nodes[i].verb != b.nodes[i].verb || a.nodes[i].params.length != b.nodes[i].params.length) return false;
    }
    return true;
  }
  /** out = from + (to - from) * fraction, number by number; false when the two cannot morph */
  public static boolean interpolatePathData(PathData out, PathData from, PathData to, float fraction) {
    if (!canMorph(from, to)) return false;
    Node[] nodes = out.nodes.length == from.nodes.length && canMorph(out, from) ? out.nodes : new Node[from.nodes.length];
    for (int i = 0; i < nodes.length; i++) {
      Node a = from.nodes[i], b = to.nodes[i];
      if (nodes[i] == null) nodes[i] = new Node(a.verb, new float[a.params.length]);
      float[] o = nodes[i].params;
      for (int k = 0; k < o.length; k++) o[k] = a.params[k] + (b.params[k] - a.params[k]) * fraction;
    }
    out.nodes = nodes;
    out.string = null;
    return true;
  }

  /** a command and its numbers (one use of the command: implicit repeats are nodes of their own) */
  static final class Node {
    final char verb;
    final float[] params;
    Node(char verb, float[] params) { this.verb = verb; this.params = params; }
  }
  /** parsed path data, which animations interpolate */
  public static class PathData {
    Node[] nodes = new Node[0];
    String string = "";
    public PathData() {}
    public PathData(String s) { string = s == null ? "" : s; nodes = nodes(string); }
    public PathData(PathData o) { setPathData(o); }
    public void setPathData(PathData o) {
      nodes = new Node[o.nodes.length];
      for (int i = 0; i < nodes.length; i++) nodes[i] = new Node(o.nodes[i].verb, o.nodes[i].params.clone());
      string = o.string;
    }
    @Override public String toString() {
      if (string == null) {
        StringBuilder b = new StringBuilder();
        for (Node n : nodes) {
          b.append(n.verb);
          for (int i = 0; i < n.params.length; i++) b.append(i == 0 ? "" : ",").append(n.params[i]);
          b.append(' ');
        }
        string = b.toString().trim();
      }
      return string;
    }
  }
  public static void createPathFromPathData(Path out, PathData data) { out.reset(); toPath(data.nodes, out); }

  /** parses d into p */
  public static void parse(String d, Path p) { toPath(nodes(d), p); }

  private static int arity(char verb) {
    switch (Character.toLowerCase(verb)) {
      case 'm': case 'l': case 't': return 2;
      case 'h': case 'v': return 1;
      case 'c': return 6;
      case 's': case 'q': return 4;
      case 'a': return 7;
      case 'z': return 0;
      default: return -1;
    }
  }
  /** the commands of path data, each use on its own (further pairs after a move are lines) */
  static Node[] nodes(String d) {
    ArrayList<Node> out = new ArrayList<>();
    int n = d.length(), i = 0;
    char cmd = 0;
    float[] a = new float[7];
    while (i < n) {
      char c = d.charAt(i);
      if (Character.isWhitespace(c) || c == ',') { i++; continue; }
      if (Character.isLetter(c) && c != 'e' && c != 'E') {
        cmd = c;
        i++;
        if (cmd == 'z' || cmd == 'Z') out.add(new Node(cmd, new float[0]));
        continue;
      } else if (cmd == 0 || cmd == 'z' || cmd == 'Z') { i++; continue; }
      int need = arity(cmd);
      if (need <= 0) { i++; continue; }
      int got = 0;
      while (got < need) {
        while (i < n && (Character.isWhitespace(d.charAt(i)) || d.charAt(i) == ',')) i++;
        if (i >= n) break;
        if (Character.toLowerCase(cmd) == 'a' && (got == 3 || got == 4) && (d.charAt(i) == '0' || d.charAt(i) == '1')) {
          a[got++] = d.charAt(i) - '0'; i++; continue;   // arc flags may be written without separators
        }
        int start = i;
        if (i < n && (d.charAt(i) == '-' || d.charAt(i) == '+')) i++;
        boolean dot = false, exp = false;
        while (i < n) {
          char ch = d.charAt(i);
          if (Character.isDigit(ch)) i++;
          else if (ch == '.' && !dot && !exp) { dot = true; i++; }
          else if ((ch == 'e' || ch == 'E') && !exp) { exp = true; i++; if (i < n && (d.charAt(i) == '-' || d.charAt(i) == '+')) i++; }
          else break;
        }
        if (i == start) { i++; break; }
        try { a[got++] = Float.parseFloat(d.substring(start, i)); } catch (NumberFormatException e) { got = -1; break; }
      }
      if (got != need) break;
      out.add(new Node(cmd, java.util.Arrays.copyOf(a, need)));
      if (cmd == 'm') cmd = 'l'; else if (cmd == 'M') cmd = 'L';   // further pairs are lines
    }
    return out.toArray(new Node[0]);
  }
  /** draws the commands into p */
  static void toPath(Node[] nodes, Path p) {
    float cx = 0, cy = 0, sx = 0, sy = 0, lcx = 0, lcy = 0;   // current point, subpath start, last control point
    char prev = 0;
    for (Node node : nodes) {
      char cmd = node.verb;
      float[] a = node.params;
      if (cmd == 'z' || cmd == 'Z') { p.close(); cx = sx; cy = sy; prev = cmd; continue; }
      boolean rel = Character.isLowerCase(cmd);
      float ox = rel ? cx : 0, oy = rel ? cy : 0;
      switch (Character.toLowerCase(cmd)) {
        case 'm':
          cx = a[0] + ox; cy = a[1] + oy; sx = cx; sy = cy; p.moveTo(cx, cy);
          break;
        case 'l': cx = a[0] + ox; cy = a[1] + oy; p.lineTo(cx, cy); break;
        case 'h': cx = a[0] + ox; p.lineTo(cx, cy); break;
        case 'v': cy = a[0] + oy; p.lineTo(cx, cy); break;
        case 'c':
          p.cubicTo(a[0] + ox, a[1] + oy, a[2] + ox, a[3] + oy, a[4] + ox, a[5] + oy);
          lcx = a[2] + ox; lcy = a[3] + oy; cx = a[4] + ox; cy = a[5] + oy; break;
        case 's': {
          char pl = Character.toLowerCase(prev);
          float x1 = pl == 'c' || pl == 's' ? 2 * cx - lcx : cx, y1 = pl == 'c' || pl == 's' ? 2 * cy - lcy : cy;
          p.cubicTo(x1, y1, a[0] + ox, a[1] + oy, a[2] + ox, a[3] + oy);
          lcx = a[0] + ox; lcy = a[1] + oy; cx = a[2] + ox; cy = a[3] + oy; break;
        }
        case 'q':
          p.quadTo(a[0] + ox, a[1] + oy, a[2] + ox, a[3] + oy);
          lcx = a[0] + ox; lcy = a[1] + oy; cx = a[2] + ox; cy = a[3] + oy; break;
        case 't': {
          char pl = Character.toLowerCase(prev);
          float x1 = pl == 'q' || pl == 't' ? 2 * cx - lcx : cx, y1 = pl == 'q' || pl == 't' ? 2 * cy - lcy : cy;
          p.quadTo(x1, y1, a[0] + ox, a[1] + oy);
          lcx = x1; lcy = y1; cx = a[0] + ox; cy = a[1] + oy; break;
        }
        case 'a': {
          float x = a[5] + ox, y = a[6] + oy;
          arc(p, cx, cy, x, y, a[0], a[1], a[2], a[3] != 0, a[4] != 0);
          cx = x; cy = y; break;
        }
        default: break;
      }
      prev = cmd;
    }
  }

  /** an SVG elliptical arc as cubic Béziers */
  static void arc(Path p, float x0, float y0, float x1, float y1, float rx, float ry, float angle, boolean large, boolean sweep) {
    if (rx == 0 || ry == 0) { p.lineTo(x1, y1); return; }
    if (x0 == x1 && y0 == y1) return;
    rx = Math.abs(rx); ry = Math.abs(ry);
    double phi = Math.toRadians(angle), cos = Math.cos(phi), sin = Math.sin(phi);
    double dx = (x0 - x1) / 2.0, dy = (y0 - y1) / 2.0;
    double x1p = cos * dx + sin * dy, y1p = -sin * dx + cos * dy;
    double lambda = x1p * x1p / (rx * rx) + y1p * y1p / (ry * ry);
    if (lambda > 1) { double s = Math.sqrt(lambda); rx = (float) (rx * s); ry = (float) (ry * s); }
    double num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p;
    double den = rx * rx * y1p * y1p + ry * ry * x1p * x1p;
    double coef = den == 0 ? 0 : Math.sqrt(Math.max(0, num / den));
    if (large == sweep) coef = -coef;
    double cxp = coef * rx * y1p / ry, cyp = -coef * ry * x1p / rx;
    double cx = cos * cxp - sin * cyp + (x0 + x1) / 2.0, cy = sin * cxp + cos * cyp + (y0 + y1) / 2.0;
    double t1 = Math.atan2((y1p - cyp) / ry, (x1p - cxp) / rx);
    double t2 = Math.atan2((-y1p - cyp) / ry, (-x1p - cxp) / rx);
    double dt = t2 - t1;
    if (sweep && dt < 0) dt += 2 * Math.PI;
    else if (!sweep && dt > 0) dt -= 2 * Math.PI;
    int segs = (int) Math.ceil(Math.abs(dt) / (Math.PI / 2) - 1e-7);
    if (segs < 1) segs = 1;
    double step = dt / segs, k = 4.0 / 3.0 * Math.tan(step / 4);
    double t = t1;
    for (int s = 0; s < segs; s++) {
      double c1 = Math.cos(t), s1 = Math.sin(t), c2 = Math.cos(t + step), s2 = Math.sin(t + step);
      double ax = c1 - k * s1, ay = s1 + k * c1, bx = c2 + k * s2, by = s2 - k * c2;
      p.cubicTo((float) (cx + rx * ax * cos - ry * ay * sin), (float) (cy + rx * ax * sin + ry * ay * cos),
          (float) (cx + rx * bx * cos - ry * by * sin), (float) (cy + rx * bx * sin + ry * by * cos),
          (float) (cx + rx * c2 * cos - ry * s2 * sin), (float) (cy + rx * c2 * sin + ry * s2 * cos));
      t += step;
    }
  }
}

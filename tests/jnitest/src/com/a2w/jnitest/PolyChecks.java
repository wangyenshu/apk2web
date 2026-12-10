package com.a2w.jnitest;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandleInfo;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.MutableCallSite;
import java.lang.invoke.VarHandle;
import java.lang.invoke.WrongMethodTypeException;
import java.util.Arrays;

/**
 * java.lang.invoke with signature-polymorphic call sites (invoke-polymorphic: built with javac --release 11 and d8
 * --min-api 26 into classes2.dex): lookups over the page's reflection, invokeExact and invoke with their conversions,
 * combinators, VarHandles on a field and an array, call sites.
 */
public final class PolyChecks {
  int counter = 5;
  private String label = "L";

  public PolyChecks() {}
  PolyChecks(String label) { this.label = label; }

  static int twice(int x) { return 2 * x; }
  String greet(String who, int n) { return label + ":" + who + n; }

  public static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      MethodHandles.Lookup l = MethodHandles.lookup();
      MethodHandle tw = l.findStatic(PolyChecks.class, "twice", MethodType.methodType(int.class, int.class));
      int r = (int) tw.invokeExact(21);
      Object boxed = tw.invoke(Integer.valueOf(4));
      long widened = (long) tw.invoke((short) 5);
      String wrong;
      try {
        long bad = (long) tw.invokeExact(1);
        wrong = "none " + bad;
      } catch (WrongMethodTypeException e) {
        wrong = "wmte";
      }
      MethodHandle g = l.findVirtual(PolyChecks.class, "greet", MethodType.methodType(String.class, String.class, int.class));
      String s = (String) g.invokeExact(new PolyChecks(), "x", 3);
      String s2 = (String) g.bindTo(new PolyChecks("B")).invoke("y", (byte) 2);
      MethodHandle len = l.findVirtual(String.class, "length", MethodType.methodType(int.class));
      int n = (int) len.invokeExact("abcd");
      MethodHandle ctor = l.findConstructor(PolyChecks.class, MethodType.methodType(void.class, String.class));
      PolyChecks made = (PolyChecks) ctor.invokeExact("C");
      MethodHandleInfo info = l.revealDirect(tw);
      boolean calls = r == 42 && Integer.valueOf(8).equals(boxed) && widened == 10L && "wmte".equals(wrong) && "L:x3".equals(s) && "B:y2".equals(s2)
          && n == 4 && "C".equals(made.label) && "twice".equals(info.getName()) && info.getReferenceKind() == MethodHandleInfo.REF_invokeStatic
          && MethodType.methodType(int.class, int.class).equals(info.getMethodType()) && "(int)int".equals(tw.type().toString())
          && l.lookupClass() == PolyChecks.class;
      b.append(" calls=").append(calls).append(calls ? "" : "(" + r + "," + boxed + "," + widened + "," + wrong + "," + s + "," + s2 + "," + n + "," + info.getName() + "," + l.lookupClass() + ")");

      // combinators
      MethodHandle add = l.findStatic(PolyChecks.class, "twice", MethodType.methodType(int.class, int.class));
      MethodHandle chain = MethodHandles.filterReturnValue(add, add);
      MethodHandle guard = MethodHandles.guardWithTest(MethodHandles.dropArguments(MethodHandles.constant(boolean.class, true), 0, int.class), chain,
          MethodHandles.dropArguments(MethodHandles.constant(int.class, -1), 0, int.class));
      MethodHandle sum = MethodHandles.countedLoop(MethodHandles.constant(int.class, 4), MethodHandles.constant(int.class, 0),
          MethodHandles.dropArguments(MethodHandles.identity(int.class), 1, int.class));
      MethodHandle spread = MethodHandles.arrayElementGetter(String[].class).asSpreader(Object[].class, 2);
      MutableCallSite site = new MutableCallSite(MethodType.methodType(int.class, int.class));
      site.setTarget(chain);
      MethodHandle dyn = site.dynamicInvoker();
      int viaSite = (int) dyn.invokeExact(3);
      site.setTarget(add);
      int viaSite2 = (int) dyn.invokeExact(3);
      boolean combinators = (int) guard.invokeExact(5) == 20 && (int) sum.invokeExact() == 0 && "b".equals(spread.invoke(new Object[] {new String[] {"a", "b"}, 1}))
          && viaSite == 12 && viaSite2 == 6 && (int) MethodHandles.insertArguments(add, 0, 7).invokeExact() == 14;
      b.append(" combinators=").append(combinators);

      // VarHandles
      PolyChecks p = new PolyChecks();
      VarHandle vh = l.findVarHandle(PolyChecks.class, "counter", int.class);
      boolean cas = vh.compareAndSet(p, 5, 9);
      boolean casFail = vh.compareAndSet(p, 5, 1);
      int old = (int) vh.getAndAdd(p, 1);
      VarHandle av = MethodHandles.arrayElementVarHandle(long[].class);
      long[] arr = {1, 2};
      av.set(arr, 1, 7L);
      long got = (long) av.getVolatile(arr, 1);
      long prev = (long) av.getAndBitwiseOr(arr, 0, 6L);
      boolean vars = cas && !casFail && old == 9 && p.counter == 10 && got == 7L && prev == 1L && Arrays.equals(arr, new long[] {7, 7})
          && vh.varType() == int.class && vh.coordinateTypes().get(0) == PolyChecks.class;
      b.append(" vars=").append(vars).append(vars ? "" : "(" + cas + "," + casFail + "," + old + "," + p.counter + "," + got + "," + prev + "," + Arrays.toString(arr) + ")");
      ok = calls && combinators && vars;
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "method handles", e);
      b.append(" ").append(e);
      ok = false;
    }
    t.check("method handles: lookups, invokeExact/invoke conversions, combinators, VarHandles, call sites", ok, b.toString());
  }
}

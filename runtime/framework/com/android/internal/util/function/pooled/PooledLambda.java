package com.android.internal.util.function.pooled;

import android.os.Message;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * PooledLambda's obtainMessage (AOSP frameworks/base, Apache License 2.0) for ported framework code: a message that
 * runs the function with its arguments (nothing is pooled here; the message is an ordinary callback message).
 */
public final class PooledLambda {
  private PooledLambda() {}

  public interface TriConsumer<A, B, C> { void accept(A a, B b, C c); }
  public interface QuadConsumer<A, B, C, D> { void accept(A a, B b, C c, D d); }
  public interface QuintConsumer<A, B, C, D, E> { void accept(A a, B b, C c, D d, E e); }
  public interface HexConsumer<A, B, C, D, E, F> { void accept(A a, B b, C c, D d, E e, F f); }

  public static <A> Message obtainMessage(Consumer<? super A> f, A a) { return Message.obtain(null, () -> f.accept(a)); }
  public static <A, B> Message obtainMessage(BiConsumer<? super A, ? super B> f, A a, B b) { return Message.obtain(null, () -> f.accept(a, b)); }
  public static <A, B, C> Message obtainMessage(TriConsumer<? super A, ? super B, ? super C> f, A a, B b, C c) {
    return Message.obtain(null, () -> f.accept(a, b, c));
  }
  public static <A, B, C, D> Message obtainMessage(QuadConsumer<? super A, ? super B, ? super C, ? super D> f, A a, B b, C c, D d) {
    return Message.obtain(null, () -> f.accept(a, b, c, d));
  }
  public static <A, B, C, D, E> Message obtainMessage(QuintConsumer<? super A, ? super B, ? super C, ? super D, ? super E> f, A a, B b, C c, D d, E e) {
    return Message.obtain(null, () -> f.accept(a, b, c, d, e));
  }
  public static <A, B, C, D, E, F> Message obtainMessage(HexConsumer<? super A, ? super B, ? super C, ? super D, ? super E, ? super F> f,
      A a, B b, C c, D d, E e, F g) {
    return Message.obtain(null, () -> f.accept(a, b, c, d, e, g));
  }
}

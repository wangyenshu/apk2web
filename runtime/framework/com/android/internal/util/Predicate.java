// As AOSP's com.android.internal.util.Predicate (platform/frameworks/base@cc8bb19595c6, Apache License 2.0).
package com.android.internal.util;

/**
 * A Predicate can determine a true or false value for any input of its parameterized type.
 *
 * @deprecated Use {@code java.util.function.Predicate} instead. This must not be used outside
 *             frameworks/base/test-runner.
 */
@Deprecated
public interface Predicate<T> {
    boolean apply(T t);
}

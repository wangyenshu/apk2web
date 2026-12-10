package a2w.jdk.reflect;

/** java.lang.reflect.InvocationHandler: what a proxy instance's calls go to (with the page's Method objects) */
public interface InvocationHandler {
  Object invoke(Object proxy, Method method, Object[] args) throws Throwable;
}

package com.a2w.jnitest;

import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Dynamic proxies (a Retrofit-style service interface): the handler's Method objects with their annotations,
 * parameter annotations, generic types, modifiers and declared exceptions; unboxing, undeclared exceptions; Executable
 * and Parameter.
 */
final class ProxyChecks {
  private ProxyChecks() {}

  @Retention(RetentionPolicy.RUNTIME)
  @Target({ElementType.METHOD, ElementType.PARAMETER, ElementType.CONSTRUCTOR})
  @interface Tag {
    String value() default "none";
  }

  interface Api {
    @Tag("greet") String greet(@Tag("who") String name, int times) throws IOException;
    int add(int a, int b);
    List<String> names(Map<String, Integer> counts);
    void ping();
  }

  static final class Thing {
    @Tag("ctor") Thing(String s) throws IOException {}
  }

  static void run(final MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      final List<String> calls = new ArrayList<>();
      final Method[] greetMethod = new Method[1];
      InvocationHandler h = new InvocationHandler() {
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
          calls.add(method.getName() + "/" + (args == null ? 0 : args.length));
          switch (method.getName()) {
            case "greet":
              greetMethod[0] = method;
              if ("fail".equals(args[0])) throw new IOException("declared");
              return "hi " + args[0] + " x" + args[1];
            case "add":
              if ((Integer) args[0] < 0) throw new Exception("undeclared");
              return (Integer) args[0] + (Integer) args[1];
            case "names": return Collections.singletonList("n");
            case "hashCode": return 42;
            case "toString": return "ApiProxy";
            case "equals": return proxy == args[0];
            default: return null;
          }
        }
      };
      Api api = (Api) Proxy.newProxyInstance(Api.class.getClassLoader(), new Class<?>[] {Api.class}, h);
      String greeting = api.greet("bob", 2);
      int sum = api.add(2, 3);
      api.ping();
      boolean objects = api.hashCode() == 42 && "ApiProxy".equals(api.toString()) && api.equals(api);
      String declared, undeclared;
      try { api.greet("fail", 0); declared = "none"; } catch (IOException e) { declared = e.getMessage(); }
      try { api.add(-1, 0); undeclared = "none"; } catch (UndeclaredThrowableException e) { undeclared = e.getCause().getMessage(); }
      boolean dispatch = "hi bob x2".equals(greeting) && sum == 5 && objects && "declared".equals(declared) && "undeclared".equals(undeclared)
          && calls.contains("ping/0") && Proxy.isProxyClass(api.getClass()) && Proxy.getInvocationHandler(api) == h
          && !Proxy.isProxyClass(String.class) && "n".equals(api.names(null).get(0));
      b.append(" dispatch=").append(dispatch).append(dispatch ? "" : "(" + greeting + "," + sum + "," + objects + "," + declared + "," + undeclared + "," + calls + ")");

      Method m = greetMethod[0];
      Tag tag = m.getAnnotation(Tag.class);
      java.lang.annotation.Annotation[][] pa = m.getParameterAnnotations();
      String str = m.toString();
      boolean methods = m.getDeclaringClass() == Api.class && m.getReturnType() == String.class && tag != null && "greet".equals(tag.value())
          && pa.length == 2 && pa[0].length == 1 && "who".equals(((Tag) pa[0][0]).value()) && pa[1].length == 0
          && m.getExceptionTypes().length == 1 && m.getExceptionTypes()[0] == IOException.class
          && java.lang.reflect.Modifier.isAbstract(m.getModifiers()) && java.lang.reflect.Modifier.isPublic(m.getModifiers())
          && "public abstract java.lang.String com.a2w.jnitest.ProxyChecks$Api.greet(java.lang.String,int) throws java.io.IOException".equals(str);
      b.append(" methods=").append(methods).append(methods ? "" : "(" + str + "," + m.getReturnType() + "," + tag + "," + pa.length + ")");

      Method names = Api.class.getMethod("names", Map.class);
      String generic = names.toGenericString();
      java.lang.reflect.Type ret = names.getGenericReturnType();
      boolean generics = ret instanceof java.lang.reflect.ParameterizedType && ((java.lang.reflect.ParameterizedType) ret).getActualTypeArguments()[0] == String.class
          && "public abstract java.util.List<java.lang.String> com.a2w.jnitest.ProxyChecks$Api.names(java.util.Map<java.lang.String, java.lang.Integer>)".equals(generic)
          && "none".equals(Tag.class.getMethod("value").getDefaultValue());
      b.append(" generics=").append(generics).append(generics ? "" : "(" + generic + ")");

      java.lang.reflect.Constructor<Thing> k = Thing.class.getDeclaredConstructor(String.class);
      java.lang.reflect.Parameter[] ps = m.getParameters();
      java.lang.reflect.Executable e = k;
      boolean executables = k.getExceptionTypes().length == 1 && k.getAnnotation(Tag.class) != null && e.getParameterCount() == 1
          && ps.length == 2 && "arg0".equals(ps[0].getName()) && ps[1].getType() == int.class && "java.lang.String arg0".equals(ps[0].toString())
          && ps[0].getAnnotation(Tag.class) != null && !ps[0].isNamePresent() && ps[0].getDeclaringExecutable() == m;
      java.lang.reflect.AccessibleObject.setAccessible(new java.lang.reflect.AccessibleObject[] {k, m}, true);
      executables &= k.isAccessible() && m.isAccessible();
      b.append(" executables=").append(executables).append(executables ? "" : "(" + k.getExceptionTypes().length + "," + k.getAnnotation(Tag.class) + "," + ps.length + ")");
      ok = dispatch && methods && generics && executables;
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "proxies", e);
      b.append(" ").append(e);
      ok = false;
    }
    t.check("dynamic proxies: handler Methods, annotations, generic types, undeclared exceptions, Parameter", ok, b.toString());
  }
}

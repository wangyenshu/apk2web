package com.a2w.jnitest;

/** a class resource bundle (JdkChecks): the base one */
public class Msgs extends java.util.ListResourceBundle {
  @Override protected Object[][] getContents() {
    return new Object[][] {{"hello", "Hello"}, {"only", "base"}};
  }
}

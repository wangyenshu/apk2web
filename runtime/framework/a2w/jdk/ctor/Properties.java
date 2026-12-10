package a2w.jdk.ctor;

/** new Properties(initialCapacity): TeaVM's has no capacity constructor (the capacity is only a hint) */
public class Properties extends java.util.Properties {
  public Properties() { }
  public Properties(int initialCapacity) {
    if (initialCapacity < 0) throw new IllegalArgumentException();
  }
}

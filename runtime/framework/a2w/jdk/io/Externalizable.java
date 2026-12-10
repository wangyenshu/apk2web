package a2w.jdk.io;

/** java.io.Externalizable: a class that writes and reads all of its own state. */
public interface Externalizable extends java.io.Serializable {
  void writeExternal(ObjectOutput out) throws java.io.IOException;
  void readExternal(ObjectInput in) throws java.io.IOException, ClassNotFoundException;
}

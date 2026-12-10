package android.hardware.camera2.utils;

/**
 * (hidden) A metadata key's generic value type, as AOSP's TypeReference names it. The runtime keeps metadata values as
 * the objects they are, so the type is only a label here (TeaVM has no generic type reflection).
 */
public abstract class TypeReference<T> {
    protected TypeReference() { }
    @Override public boolean equals(Object o) { return o != null && o.getClass() == getClass(); }
    @Override public int hashCode() { return getClass().hashCode(); }
}

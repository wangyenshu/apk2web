package a2w.jdk.beans;

/** java.beans.IndexedPropertyChangeEvent (TeaVM has none): a change of one element of an indexed property. */
public class IndexedPropertyChangeEvent extends PropertyChangeEvent {
    private final int index;

    public IndexedPropertyChangeEvent(Object source, String propertyName, Object oldValue, Object newValue, int index) {
        super(source, propertyName, oldValue, newValue);
        this.index = index;
    }

    public int getIndex() { return index; }

    @Override
    void appendTo(StringBuilder sb) {
        sb.append("; index=").append(getIndex());
    }
}

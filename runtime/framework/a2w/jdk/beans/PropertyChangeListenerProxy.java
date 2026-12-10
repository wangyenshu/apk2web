package a2w.jdk.beans;

import a2w.jdk.util.EventListenerProxy;

/** java.beans.PropertyChangeListenerProxy (TeaVM has none): a listener of one named property. */
public class PropertyChangeListenerProxy extends EventListenerProxy<PropertyChangeListener> implements PropertyChangeListener {
    private final String propertyName;

    public PropertyChangeListenerProxy(String propertyName, PropertyChangeListener listener) {
        super(listener);
        this.propertyName = propertyName;
    }

    @Override
    public void propertyChange(PropertyChangeEvent event) {
        getListener().propertyChange(event);
    }

    public String getPropertyName() { return propertyName; }
}

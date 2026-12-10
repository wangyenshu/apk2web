package a2w.jdk.beans;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * java.beans.PropertyChangeSupport (TeaVM has none): the listeners of a bean's properties, all and by name, and the
 * firing of changes (not when the old and new values are equal and not null).
 */
public class PropertyChangeSupport implements java.io.Serializable {
    private final Object source;
    private final List<PropertyChangeListener> all = new ArrayList<>();
    private final Map<String, List<PropertyChangeListener>> named = new LinkedHashMap<>();

    public PropertyChangeSupport(Object sourceBean) {
        if (sourceBean == null) throw new NullPointerException();
        source = sourceBean;
    }

    public synchronized void addPropertyChangeListener(PropertyChangeListener listener) {
        if (listener == null) return;
        if (listener instanceof PropertyChangeListenerProxy) {
            PropertyChangeListenerProxy proxy = (PropertyChangeListenerProxy) listener;
            addPropertyChangeListener(proxy.getPropertyName(), proxy.getListener());
        } else {
            all.add(listener);
        }
    }

    public synchronized void removePropertyChangeListener(PropertyChangeListener listener) {
        if (listener == null) return;
        if (listener instanceof PropertyChangeListenerProxy) {
            PropertyChangeListenerProxy proxy = (PropertyChangeListenerProxy) listener;
            removePropertyChangeListener(proxy.getPropertyName(), proxy.getListener());
        } else {
            all.remove(listener);
        }
    }

    public synchronized PropertyChangeListener[] getPropertyChangeListeners() {
        List<PropertyChangeListener> l = new ArrayList<>(all);
        for (Map.Entry<String, List<PropertyChangeListener>> e : named.entrySet()) {
            for (PropertyChangeListener p : e.getValue()) l.add(new PropertyChangeListenerProxy(e.getKey(), p));
        }
        return l.toArray(new PropertyChangeListener[0]);
    }

    public synchronized void addPropertyChangeListener(String propertyName, PropertyChangeListener listener) {
        if (listener == null || propertyName == null) return;
        named.computeIfAbsent(propertyName, k -> new ArrayList<>()).add(listener);
    }

    public synchronized void removePropertyChangeListener(String propertyName, PropertyChangeListener listener) {
        if (listener == null || propertyName == null) return;
        List<PropertyChangeListener> l = named.get(propertyName);
        if (l != null) {
            l.remove(listener);
            if (l.isEmpty()) named.remove(propertyName);
        }
    }

    public synchronized PropertyChangeListener[] getPropertyChangeListeners(String propertyName) {
        List<PropertyChangeListener> l = propertyName == null ? null : named.get(propertyName);
        return l == null ? new PropertyChangeListener[0] : l.toArray(new PropertyChangeListener[0]);
    }

    public void firePropertyChange(String propertyName, Object oldValue, Object newValue) {
        if (oldValue == null || newValue == null || !oldValue.equals(newValue)) {
            firePropertyChange(new PropertyChangeEvent(source, propertyName, oldValue, newValue));
        }
    }

    public void firePropertyChange(String propertyName, int oldValue, int newValue) {
        if (oldValue != newValue) firePropertyChange(propertyName, Integer.valueOf(oldValue), Integer.valueOf(newValue));
    }

    public void firePropertyChange(String propertyName, boolean oldValue, boolean newValue) {
        if (oldValue != newValue) firePropertyChange(propertyName, Boolean.valueOf(oldValue), Boolean.valueOf(newValue));
    }

    public void firePropertyChange(PropertyChangeEvent event) {
        Object oldValue = event.getOldValue(), newValue = event.getNewValue();
        if (oldValue != null && newValue != null && oldValue.equals(newValue)) return;
        PropertyChangeListener[] common, specific;
        synchronized (this) {
            common = all.toArray(new PropertyChangeListener[0]);
            List<PropertyChangeListener> l = event.getPropertyName() == null ? null : named.get(event.getPropertyName());
            specific = l == null ? new PropertyChangeListener[0] : l.toArray(new PropertyChangeListener[0]);
        }
        for (PropertyChangeListener p : common) p.propertyChange(event);
        for (PropertyChangeListener p : specific) p.propertyChange(event);
    }

    public void fireIndexedPropertyChange(String propertyName, int index, Object oldValue, Object newValue) {
        if (oldValue == null || newValue == null || !oldValue.equals(newValue)) {
            firePropertyChange(new IndexedPropertyChangeEvent(source, propertyName, oldValue, newValue, index));
        }
    }

    public void fireIndexedPropertyChange(String propertyName, int index, int oldValue, int newValue) {
        if (oldValue != newValue) fireIndexedPropertyChange(propertyName, index, Integer.valueOf(oldValue), Integer.valueOf(newValue));
    }

    public void fireIndexedPropertyChange(String propertyName, int index, boolean oldValue, boolean newValue) {
        if (oldValue != newValue) fireIndexedPropertyChange(propertyName, index, Boolean.valueOf(oldValue), Boolean.valueOf(newValue));
    }

    public synchronized boolean hasListeners(String propertyName) {
        return !all.isEmpty() || (propertyName != null && named.containsKey(propertyName));
    }
}

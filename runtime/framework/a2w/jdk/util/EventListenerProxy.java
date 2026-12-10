package a2w.jdk.util;

import java.util.EventListener;

/** java.util.EventListenerProxy (TeaVM has none): a listener wrapped with extra information. */
public abstract class EventListenerProxy<T extends EventListener> implements EventListener {
    private final T listener;

    public EventListenerProxy(T listener) {
        this.listener = listener;
    }

    public T getListener() {
        return listener;
    }
}

package android.os;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/** (hidden) An adapter Executor that posts all executed tasks onto the given Handler. */
public class HandlerExecutor implements Executor {
    private final Handler mHandler;

    public HandlerExecutor(Handler handler) {
        if (handler == null) throw new NullPointerException("handler");
        mHandler = handler;
    }

    @Override
    public void execute(Runnable command) {
        if (!mHandler.post(command)) {
            throw new RejectedExecutionException(mHandler + " is shutting down");
        }
    }
}

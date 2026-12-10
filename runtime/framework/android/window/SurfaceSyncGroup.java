// From the Android SDK's declaration (tools/genapi.sh), moved here and written for the runtime after AOSP's
// SurfaceSyncGroup (platform/frameworks/base@cc8bb19595c6, Apache License 2.0): the page draws every window in one
// frame, so a window or embedded window added is ready once the next frame has been drawn.
package android.window;

import android.util.Log;
import android.view.AttachedSurfaceControl;
import android.view.SurfaceControl;
import android.view.SurfaceControlViewHost;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Applies a transaction with the frames of the windows added to it: once marked ready and once every window added
 * has drawn its next frame, the transactions added are applied together.
 */
public final class SurfaceSyncGroup {
  private static final String TAG = "SurfaceSyncGroup";
  private static final AtomicInteger sCounter = new AtomicInteger();

  private final Object mLock = new Object();
  private final String mName;
  private final SurfaceControl.Transaction mTransaction = new SurfaceControl.Transaction();
  private int mPending;
  private boolean mSyncReady, mFinished;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SurfaceSyncGroup(a2w.Hidden hidden) { this("SurfaceSyncGroup"); }

  public SurfaceSyncGroup(String name) {
    if (sCounter.get() >= 100) sCounter.set(0);
    mName = name + "#" + sCounter.getAndIncrement();
  }

  /** no more surfaces will be added: the transactions apply once those added have drawn */
  public void markSyncReady() {
    synchronized (mLock) {
      mSyncReady = true;
    }
    checkComplete();
  }

  /** the window's next frame joins the sync; the runnable runs once it has been added (to change what it draws) */
  public boolean add(AttachedSurfaceControl attachedSurfaceControl, Runnable runnable) {
    if (attachedSurfaceControl == null) return false;
    return addFrame(runnable);
  }

  /** the embedded window's next frame joins the sync */
  public boolean add(SurfaceControlViewHost.SurfacePackage surfacePackage, Runnable runnable) {
    if (surfacePackage == null || surfacePackage.getSurfaceControl() == null || !surfacePackage.getSurfaceControl().isValid()) {
      Log.e(TAG, "Failed to add SurfaceControlViewHost to SurfaceSyncGroup");
      return false;
    }
    return addFrame(runnable);
  }

  private boolean addFrame(Runnable runnable) {
    synchronized (mLock) {
      if (mSyncReady || mFinished) {
        Log.w(TAG, "Trying to add to sync when already marked as ready " + mName);
        return false;
      }
      mPending++;
    }
    if (runnable != null) runnable.run();
    a2w.Windows.afterNextFrame(() -> {
      synchronized (mLock) { mPending--; }
      checkComplete();
    });
    return true;
  }

  /** the transaction applies with the others (at once, if the sync is already complete) */
  public void addTransaction(SurfaceControl.Transaction transaction) {
    synchronized (mLock) {
      if (mFinished) {
        Log.w(TAG, "Adding transaction to a completed SurfaceSyncGroup(" + mName + ").  Applying immediately");
        transaction.apply();
        return;
      }
      mTransaction.merge(transaction);
    }
  }

  private void checkComplete() {
    synchronized (mLock) {
      if (!mSyncReady || mPending > 0 || mFinished) return;
      mFinished = true;
    }
    mTransaction.apply();
  }

  @Override public String toString() { return "SurfaceSyncGroup{" + mName + "}"; }
}

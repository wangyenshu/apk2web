package android.view.contentcapture;

import android.content.ComponentName;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.IBinder;
import android.util.SparseArray;
import android.view.autofill.AutofillId;
import android.view.contentcapture.ViewNode.ViewStructureImpl;
import java.util.ArrayList;

/**
 * (hidden) The main session of an app with no content capture service (AOSP's sends its events to the service): it
 * is disabled from the start (STATE_NO_SERVICE), so nothing reaches it, and its children forward to it as AOSP's do.
 */
final class MainContentCaptureSession extends ContentCaptureSession {
  private boolean mDisabled = true;

  MainContentCaptureSession() { super(); }

  @Override ContentCaptureSession getMainCaptureSession() { return this; }
  @Override void start(IBinder token, IBinder shareableActivityToken, ComponentName component, int flags) {}
  @Override boolean isDisabled() { return mDisabled; }
  /** there is no service to enable it for */
  @Override boolean setDisabled(boolean disabled) { mDisabled = true; return true; }
  @Override boolean isContentCaptureEnabled() { return false; }
  @Override ContentCaptureSession newChild(ContentCaptureContext context) { return new ChildContentCaptureSession(this, context); }
  @Override void flush(int reason) {}
  @Override void updateContentCaptureContext(ContentCaptureContext context) {}
  @Override void onDestroy() {}
  @Override void internalNotifyViewAppeared(int sessionId, ViewStructureImpl node) {}
  @Override void internalNotifyViewDisappeared(int sessionId, AutofillId id) {}
  @Override void internalNotifyViewTextChanged(int sessionId, AutofillId id, CharSequence text) {}
  @Override void internalNotifyViewInsetsChanged(int sessionId, Insets viewInsets) {}
  @Override public void internalNotifyViewTreeEvent(int sessionId, boolean started) {}
  @Override void internalNotifySessionResumed() {}
  @Override void internalNotifySessionPaused() {}
  @Override void internalNotifyChildSessionStarted(int parentSessionId, int childSessionId, ContentCaptureContext clientContext) {}
  @Override void internalNotifyChildSessionFinished(int parentSessionId, int childSessionId) {}
  @Override void internalNotifyContextUpdated(int sessionId, ContentCaptureContext context) {}
  @Override public void notifyWindowBoundsChanged(int sessionId, Rect bounds) {}
  @Override public void notifyContentCaptureEvents(SparseArray<ArrayList<Object>> contentCaptureEvents) {}
}

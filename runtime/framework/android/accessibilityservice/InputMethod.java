// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.accessibilityservice;

import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;
import android.view.inputmethod.TextAttribute;

/**
 * An accessibility service's input method (FLAG_INPUT_METHOD_EDITOR): the runtime starts input on it when an editor
 * of the app takes the page's text input, with a connection to that editor's own InputConnection, tells it of
 * selection changes, and finishes input when the editor lets go.
 */
public class InputMethod {
  private final AccessibilityService mService;
  private InputConnection mConnection;
  private AccessibilityInputConnection mInputConnection;
  private EditorInfo mEditorInfo;
  private boolean mStarted;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public InputMethod(a2w.Hidden hidden) { this((AccessibilityService) null); }
  public InputMethod(AccessibilityService service) { mService = service; }

  public final AccessibilityInputConnection getCurrentInputConnection() { return mStarted ? mInputConnection : null; }
  public final EditorInfo getCurrentInputEditorInfo() { return mStarted ? mEditorInfo : null; }
  public final boolean getCurrentInputStarted() { return mStarted; }

  public void onStartInput(EditorInfo attribute, boolean restarting) { }
  public void onFinishInput() { }
  public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd, int candidatesStart, int candidatesEnd) { }

  /** (hidden) the runtime starts input on an editor */
  public final void a2w$startInput(InputConnection ic, EditorInfo info, boolean restarting) {
    if (mStarted && !restarting) a2w$finishInput();
    mConnection = ic;
    mEditorInfo = info;
    mInputConnection = new AccessibilityInputConnection((a2w.Hidden) null);
    mStarted = true;
    onStartInput(info, restarting);
  }
  /** (hidden) the editor let go */
  public final void a2w$finishInput() {
    if (!mStarted) return;
    onFinishInput();
    mStarted = false;
    mConnection = null;
    mInputConnection = null;
    mEditorInfo = null;
  }

  /** what the service may do to the editor, through its InputConnection */
  public final class AccessibilityInputConnection {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public AccessibilityInputConnection(a2w.Hidden hidden) { }
    private InputConnection ic() { return mStarted ? mConnection : null; }
    public void commitText(CharSequence text, int newCursorPosition, TextAttribute textAttribute) {
      InputConnection ic = ic();
      if (ic != null) ic.commitText(text, newCursorPosition, textAttribute);
    }
    public void setSelection(int start, int end) {
      InputConnection ic = ic();
      if (ic != null) ic.setSelection(start, end);
    }
    public SurroundingText getSurroundingText(int beforeLength, int afterLength, int flags) {
      if (beforeLength < 0) throw new IllegalArgumentException("beforeLength must be non-negative");
      if (afterLength < 0) throw new IllegalArgumentException("afterLength must be non-negative");
      InputConnection ic = ic();
      return ic != null ? ic.getSurroundingText(beforeLength, afterLength, flags) : null;
    }
    public void deleteSurroundingText(int beforeLength, int afterLength) {
      InputConnection ic = ic();
      if (ic != null) ic.deleteSurroundingText(beforeLength, afterLength);
    }
    public void sendKeyEvent(KeyEvent event) {
      InputConnection ic = ic();
      if (ic != null) ic.sendKeyEvent(event);
    }
    public void performEditorAction(int editorAction) {
      InputConnection ic = ic();
      if (ic != null) ic.performEditorAction(editorAction);
    }
    public void performContextMenuAction(int id) {
      InputConnection ic = ic();
      if (ic != null) ic.performContextMenuAction(id);
    }
    public int getCursorCapsMode(int reqModes) {
      InputConnection ic = ic();
      return ic != null ? ic.getCursorCapsMode(reqModes) : 0;
    }
    public void clearMetaKeyStates(int states) {
      InputConnection ic = ic();
      if (ic != null) ic.clearMetaKeyStates(states);
    }
  }
}

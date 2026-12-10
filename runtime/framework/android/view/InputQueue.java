// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public final class InputQueue {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public InputQueue(a2w.Hidden hidden) { }
  protected void finalize() throws java.lang.Throwable { super.finalize(); }

    public interface Callback {
    void onInputQueueCreated(android.view.InputQueue p0);
    void onInputQueueDestroyed(android.view.InputQueue p0);
  }
}

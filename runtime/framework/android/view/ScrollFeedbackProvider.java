// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

/** Feedback for scrolling (haptics on a device): the page's provider gives none. */
public interface ScrollFeedbackProvider {
  /** a provider for the view: the page has no haptic scroll feedback, so its callbacks do nothing */
  static ScrollFeedbackProvider createProvider(View view) {
    java.util.Objects.requireNonNull(view);
    return new ScrollFeedbackProvider() {
      public void onScrollLimit(int inputDeviceId, int source, int axis, boolean isStart) { }
      public void onScrollProgress(int inputDeviceId, int source, int axis, int deltaInPixels) { }
      public void onSnapToItem(int inputDeviceId, int source, int axis) { }
    };
  }
  void onScrollLimit(int inputDeviceId, int source, int axis, boolean isStart);
  void onScrollProgress(int inputDeviceId, int source, int axis, int deltaInPixels);
  void onSnapToItem(int inputDeviceId, int source, int axis);
}

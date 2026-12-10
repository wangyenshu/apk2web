package a2w;

import android.content.Context;
import android.content.ContextWrapper;
import android.view.Display;

/**
 * A context for a display (Context.createDisplayContext, createWindowContext): its display is the given one, and its
 * window manager puts windows on that display (a virtual display's windows are drawn into its surface). Resources
 * stay the app's (one configuration for all displays).
 */
public final class DisplayContext extends ContextWrapper {
  private final Display mDisplay;
  private final int mWindowType;
  public DisplayContext(Context base, Display display, int windowType) {
    super(base);
    mDisplay = display;
    mWindowType = windowType;
  }
  @Override public Display getDisplay() { return mDisplay; }
  /** the window type a window context was made for (-1: none) */
  public int windowType() { return mWindowType; }
  @Override public Object getSystemService(String name) {
    if (Context.WINDOW_SERVICE.equals(name)) return Windows.managerFor(mDisplay);
    return super.getSystemService(name);
  }
  @Override public Context createDisplayContext(Display display) {
    if (display == null) throw new IllegalArgumentException("display must not be null");
    return new DisplayContext(getBaseContext(), display, -1);
  }
  @Override public Context createWindowContext(int type, android.os.Bundle options) { return new DisplayContext(getBaseContext(), mDisplay, type); }
  @Override public Context createWindowContext(Display display, int type, android.os.Bundle options) {
    if (display == null) throw new IllegalArgumentException("Display must not be null");
    return new DisplayContext(getBaseContext(), display, type);
  }
}

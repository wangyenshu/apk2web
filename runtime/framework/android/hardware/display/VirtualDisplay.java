// Ported from AOSP platform/frameworks/base core/java/android/hardware/display/VirtualDisplay.java (Apache License 2.0),
// over the runtime's virtual displays (a2w.Displays) in place of DisplayManagerGlobal's binder calls.
package android.hardware.display;

import android.view.Display;
import android.view.Surface;

/**
 * Represents a virtual display. The content of a virtual display is rendered to a {@link android.view.Surface} that
 * you must provide to {@link DisplayManager#createVirtualDisplay createVirtualDisplay()}.
 */
public final class VirtualDisplay {
    private final Display mDisplay;
    private a2w.Displays.Virtual mToken;
    private Surface mSurface;

    VirtualDisplay(a2w.Displays.Virtual token, Surface surface) {
        mDisplay = token.display;
        mToken = token;
        mSurface = surface;
    }

    /** Gets the virtual display. */
    public Display getDisplay() {
        return mDisplay;
    }

    /** Gets the surface that backs the virtual display. */
    public Surface getSurface() {
        return mSurface;
    }

    /** Sets the surface that backs the virtual display (null to turn the display off). */
    public void setSurface(Surface surface) {
        if (mSurface != surface) {
            if (mToken != null) a2w.Displays.setSurface(mToken, surface);
            mSurface = surface;
        }
    }

    /** Asks the virtual display to resize. */
    public void resize(int width, int height, int densityDpi) {
        if (mToken != null) a2w.Displays.resize(mToken, width, height, densityDpi);
    }

    /** Releases the virtual display and destroys its underlying surface. */
    public void release() {
        if (mToken != null) {
            a2w.Displays.release(mToken);
            mToken = null;
        }
    }

    /** @hide */
    public void setDisplayState(boolean isOn) {
    }

    @Override
    public String toString() {
        return "VirtualDisplay{display=" + mDisplay + ", token=" + mToken + ", surface=" + mSurface + "}";
    }

    /** Interface for receiving information about a {@link VirtualDisplay}'s state changes. */
    public static abstract class Callback {
        /** Called when the virtual display video projection has been paused by the system or when the surface has been detached. */
        public void onPaused() { }
        /** Called when the virtual display video projection has been resumed. */
        public void onResumed() { }
        /** Called when the virtual display video projection has been successfully stopped by the system. */
        public void onStopped() { }
    }
}

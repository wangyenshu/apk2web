package a2w;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.hardware.display.VirtualDisplayConfig;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.Surface;
import java.util.ArrayList;
import java.util.List;

/**
 * The app's virtual displays: the display manager service's and its virtual display adapter's side for one process.
 * A virtual display's windows (presentations, windows added through a display context's window manager) are laid
 * out at its size and drawn into its surface each frame the screen is redrawn, scaled to fit the surface; a mirroring
 * display (AUTO_MIRROR, as a media projection's are) with no windows of its own shows the screen instead. A display
 * is on while it has a surface (onResumed, onPaused), and stops (onStopped) when released or when its projection
 * stops. The display listeners hear of displays being added, changed and removed.
 */
public final class Displays {
    private Displays() {}

    /** a virtual display: its Display, flags, surface and callback */
    public static final class Virtual {
        public final Display display;
        final int flags;
        final boolean mirror;
        public final Object projection;
        Surface surface;
        boolean stopped, released;
        int state = Display.STATE_UNKNOWN;
        final VirtualDisplay.Callback callback;
        final Handler handler;
        Virtual(Display display, int flags, Object projection, Surface surface, VirtualDisplay.Callback callback, Handler handler) {
            this.display = display; this.flags = flags; this.projection = projection; this.surface = surface;
            this.callback = callback; this.handler = handler;
            mirror = (flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR) != 0 && (flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) == 0;
        }
        public Surface surface() { return surface; }
        public boolean mirrors() { return mirror; }
        void post(Runnable r) { if (callback != null) handler.post(r); }
        /** the display is on while it has a surface: resumed or paused when that changes */
        void updateState() {
            int s = surface != null && !stopped ? Display.STATE_ON : Display.STATE_OFF;
            if (s == state) return;
            state = s;
            display.a2w$setState(s);
            if (s == Display.STATE_OFF) post(callback::onPaused); else post(callback::onResumed);
        }
    }

    private static final ArrayList<Virtual> sDisplays = new ArrayList<>();
    private static int sNextId = 2;

    /** the virtual displays, oldest first */
    public static List<Virtual> all() { synchronized (sDisplays) { return new ArrayList<>(sDisplays); } }
    public static Virtual byId(int id) {
        synchronized (sDisplays) { for (Virtual v : sDisplays) if (v.display.getDisplayId() == id) return v; }
        return null;
    }
    public static Virtual of(Display d) { return d == null ? null : byId(d.getDisplayId()); }

    /**
     * creates a virtual display (DisplayManagerService.createVirtualDisplayInternal and VirtualDisplayAdapter): the flags
     * as the service settles them; mirroring needs a projection that may capture the screen
     */
    public static Virtual create(VirtualDisplayConfig config, Object projection, int projectionFlags, VirtualDisplay.Callback callback, Handler handler,
            String ownerPackage) {
        if (config == null) throw new IllegalArgumentException("virtualDisplayConfig must not be null");
        Surface surface = config.getSurface();
        int flags = config.getFlags();
        if (surface != null && surface.isSingleBuffered()) throw new IllegalArgumentException("Surface can't be single-buffered");
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC) != 0) {
            flags |= DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR;
            if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD) != 0) {
                throw new IllegalArgumentException("Public display must not be marked as SHOW_WHEN_LOCKED_INSECURE");
            }
        }
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) != 0) flags &= ~DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR;
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR) != 0) flags &= ~DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP;
        if (projection != null) flags = projectionFlags;
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR) != 0 && projection == null) {
            throw new SecurityException("Requires CAPTURE_VIDEO_OUTPUT or CAPTURE_SECURE_VIDEO_OUTPUT permission, or an appropriate MediaProjection "
                    + "token in order to create a screen sharing virtual display. In order to create a virtual display that does not perform "
                    + "screen sharing (mirroring), please use the flag VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY.");
        }
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_SECURE) != 0) {
            throw new SecurityException("Requires CAPTURE_SECURE_VIDEO_OUTPUT or an appropriate MediaProjection token to create a secure virtual display.");
        }
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_TRUSTED) != 0) {
            throw new SecurityException("Requires ADD_TRUSTED_DISPLAY permission to create a trusted virtual display.");
        }
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP) != 0) {
            throw new SecurityException("Requires ADD_TRUSTED_DISPLAY permission to create a virtual display which is not in the default DisplayGroup.");
        }
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_ALWAYS_UNLOCKED) != 0) {
            throw new SecurityException("Requires ADD_ALWAYS_UNLOCKED_DISPLAY permission to create an always unlocked virtual display.");
        }
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_TRUSTED) == 0) flags &= ~DisplayManager.VIRTUAL_DISPLAY_FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS;
        // the display's flags (VirtualDisplayAdapter's device info)
        int dflags = 0;
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC) == 0) dflags |= Display.FLAG_PRIVATE;
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_SECURE) != 0) dflags |= Display.FLAG_SECURE;
        if ((flags & DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION) != 0) dflags |= Display.FLAG_PRESENTATION;
        int id;
        synchronized (sDisplays) { id = sNextId++; }
        Display d = Display.a2w$virtual(id, config.getName(), dflags, ownerPackage, config.getWidth(), config.getHeight(), config.getDensityDpi(),
                config.getRequestedRefreshRate());
        Handler h = handler != null ? handler : new Handler(Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper());
        Virtual v = new Virtual(d, flags, projection, surface, callback, h);
        synchronized (sDisplays) { sDisplays.add(v); }
        v.updateState();
        DisplayManager.a2w$displayEvent(id, DisplayManager.a2w$ADDED);
        onMain(() -> Windows.scheduleFrame(true));
        return v;
    }

    public static void setSurface(Virtual v, Surface surface) {
        if (v.stopped || v.released || v.surface == surface) return;
        boolean changed = (v.surface != null) != (surface != null);
        v.surface = surface;
        v.updateState();
        if (changed) DisplayManager.a2w$displayEvent(v.display.getDisplayId(), DisplayManager.a2w$CHANGED);
        onMain(() -> Windows.scheduleFrame(true));
    }
    public static void resize(Virtual v, int width, int height, int densityDpi) {
        if (v.released) return;
        if (v.display.getWidth() == width && v.display.getHeight() == height && v.display.a2w$dpi() == densityDpi) return;
        v.display.a2w$resize(width, height, densityDpi);
        DisplayManager.a2w$displayEvent(v.display.getDisplayId(), DisplayManager.a2w$CHANGED);
        final int id = v.display.getDisplayId();
        onMain(() -> Windows.relayoutDisplay(id));
    }
    public static void release(Virtual v) {
        synchronized (sDisplays) { if (v.released) return; v.released = true; sDisplays.remove(v); }
        v.surface = null;
        v.display.a2w$invalidate();
        final int id = v.display.getDisplayId();
        onMain(() -> Windows.removeDisplay(id));
        DisplayManager.a2w$displayEvent(v.display.getDisplayId(), DisplayManager.a2w$REMOVED);
        v.post(v.callback::onStopped);
    }
    /** the projection stopped: its displays stop (no surface; they stay until released) */
    public static void projectionStopped(Object projection) {
        for (Virtual v : all()) {
            if (v.projection != projection || v.stopped) continue;
            v.surface = null;
            v.updateState();
            v.stopped = true;
            v.post(v.callback::onStopped);
            DisplayManager.a2w$displayEvent(v.display.getDisplayId(), DisplayManager.a2w$CHANGED);
        }
    }

    /** the window manager's work, on the main thread */
    private static void onMain(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else new Handler(Looper.getMainLooper()).post(r);
    }
    /** a display's size ({width, height}): the screen's for the default display */
    static int[] size(int displayId) {
        if (displayId == Display.DEFAULT_DISPLAY) return new int[] {Screen.W, Screen.H};
        Virtual v = byId(displayId);
        return v == null ? new int[] {Screen.W, Screen.H} : new int[] {v.display.getWidth(), v.display.getHeight()};
    }

    private static final Paint FILTER = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** the virtual displays' frames: their windows, or the screen for a mirroring display without windows */
    static void frame(List<ViewRoot> roots, long now, org.teavm.jso.JSObject screenElement) {
        for (Virtual v : all()) {
            Surface s = v.surface;
            if (s == null || v.stopped || !s.isValid()) continue;
            int id = v.display.getDisplayId();
            ArrayList<ViewRoot> own = new ArrayList<>();
            for (ViewRoot r : roots) if (r.displayId == id && r.visible) own.add(r);
            if (own.isEmpty() && !v.mirror) continue;
            int dw = v.display.getWidth(), dh = v.display.getHeight();
            try {
                Canvas c = s.a2w$lockCanvas(dw, dh);
                if (c == null) continue;
                int cw = c.getWidth() > 0 ? c.getWidth() : dw, ch = c.getHeight() > 0 ? c.getHeight() : dh;
                c.drawColor(Color.BLACK, android.graphics.PorterDuff.Mode.SRC);
                int save = c.save();
                if (!own.isEmpty()) {
                    // the display's content at its size, scaled to fit the surface (letterboxed, as the display's projection)
                    fit(c, dw, dh, cw, ch);
                    c.clipRect(0, 0, dw, dh);
                    int base = 0;
                    for (int i = own.size() - 1; i >= 0; i--) if (own.get(i).isFullscreenOpaque()) { base = i; break; }
                    for (int i = base; i < own.size(); i++) {
                        try { own.get(i).draw(c, now); } catch (Throwable t) { Host.uncaught(t); }
                    }
                } else {
                    // the screen, mirrored
                    fit(c, Screen.W, Screen.H, cw, ch);
                    int ew = elementWidth(screenElement), eh = elementHeight(screenElement);
                    c.drawBitmap(Bitmap.wrap(screenElement, ew, eh), new Rect(0, 0, ew, eh), new Rect(0, 0, Screen.W, Screen.H), FILTER);
                }
                c.restoreToCount(save);
                s.unlockCanvasAndPost(c);
            } catch (RuntimeException e) {
                Host.log(5, "W/VirtualDisplay: cannot draw display " + id + ": " + e);
            }
        }
    }
    @org.teavm.jso.JSBody(params = "e", script = "return e.width;")
    private static native int elementWidth(org.teavm.jso.JSObject e);
    @org.teavm.jso.JSBody(params = "e", script = "return e.height;")
    private static native int elementHeight(org.teavm.jso.JSObject e);
    private static void fit(Canvas c, int w, int h, int cw, int ch) {
        float scale = Math.min(cw / (float) w, ch / (float) h);
        c.translate((cw - w * scale) / 2, (ch - h * scale) / 2);
        c.scale(scale, scale);
    }
}

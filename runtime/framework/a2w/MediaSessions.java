package a2w;

import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaSessionRecord;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.util.ArrayList;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * The app's media sessions as MediaSessionService sees them: the media key session (the active session that is
 * playing, else the one most recently made active) gets the media keys the app's windows do not handle, and is shown
 * to the browser through its Media Session API (title, artist, album, artwork, playing state, position), whose
 * actions (play, pause, next and previous track, stop, seeking) reach the session as media buttons and transport
 * controls do on a device.
 */
public final class MediaSessions {
    private MediaSessions() {}

    private static final ArrayList<MediaSessionRecord> records = new ArrayList<>();
    private static MediaSessionRecord shown;
    private static boolean actionsInstalled, updatePosted;
    private static final Handler handler = new Handler(Looper.getMainLooper());

    @JSFunctor public interface Action extends JSObject { void call(String action, double seekTime); }

    public static void add(MediaSessionRecord r) {
        synchronized (records) {
            records.add(r);
        }
    }

    public static void onSessionDestroyed(MediaSessionRecord r) {
        synchronized (records) {
            records.remove(r);
        }
        scheduleUpdate();
    }

    public static void onSessionChanged(MediaSessionRecord r, boolean activeChanged) {
        scheduleUpdate();
    }

    /** the session that gets media keys */
    public static MediaSessionRecord mediaKeySession() {
        MediaSessionRecord best = null;
        synchronized (records) {
            for (MediaSessionRecord r : records) {
                if (!isActive(r)) continue;
                if (best == null) { best = r; continue; }
                boolean rp = isPlaying(r), bp = isPlaying(best);
                if (rp != bp ? rp : lastActive(r) > lastActive(best)) best = r;
            }
        }
        return best;
    }

    private static boolean isActive(MediaSessionRecord r) {
        return r.isActive();
    }

    private static boolean isPlaying(MediaSessionRecord r) {
        PlaybackState s = r.getControllerState();
        return s != null && s.isActive();
    }

    private static long lastActive(MediaSessionRecord r) { return r.lastActiveTime(); }

    /** a media key no window handled (PhoneWindow hands these to MediaSessionManager) */
    public static boolean dispatchMediaKey(KeyEvent e) {
        MediaSessionRecord r = mediaKeySession();
        if (r == null) return false;
        return r.sendMediaButtonAsSystem(e);
    }

    private static void scheduleUpdate() {
        if (updatePosted) return;
        updatePosted = true;
        handler.post(() -> {
            updatePosted = false;
            update();
        });
    }

    private static void update() {
        MediaSessionRecord r = mediaKeySession();
        if (!supported()) return;
        if (!actionsInstalled) {
            actionsInstalled = true;
            installActions(MediaSessions::onAction);
        }
        shown = r;
        if (r == null) {
            setState("none", -1, -1, 1);
            setMetadata(null, null, null, null);
            return;
        }
        MediaMetadata m = r.getControllerMetadata();
        String title = null, artist = null, album = null, art = null;
        long duration = -1;
        if (m != null) {
            title = text(m, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
            artist = text(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            album = text(m, MediaMetadata.METADATA_KEY_ALBUM, null);
            art = m.getString(MediaMetadata.METADATA_KEY_ART_URI);
            if (art == null) art = m.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI);
            if (art == null) art = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
            if (art != null && !(art.startsWith("http:") || art.startsWith("https:") || art.startsWith("data:"))) art = null;
            if (art == null) {
                Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                if (b != null) art = dataUrl(b);
            }
            if (m.containsKey(MediaMetadata.METADATA_KEY_DURATION)) duration = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        }
        setMetadata(title, artist, album, art);
        PlaybackState s = r.getControllerState();
        String state = s == null ? "none" : s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING
            || s.getState() == PlaybackState.STATE_FAST_FORWARDING || s.getState() == PlaybackState.STATE_REWINDING ? "playing"
            : s.getState() == PlaybackState.STATE_NONE || s.getState() == PlaybackState.STATE_STOPPED ? "none" : "paused";
        long position = s == null ? -1 : s.getPosition();
        float speed = s == null || s.getPlaybackSpeed() == 0 ? 1 : s.getPlaybackSpeed();
        setState(state, duration, position, speed);
    }

    /** the artwork as a PNG data URL */
    private static String dataUrl(Bitmap b) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        if (!b.compress(Bitmap.CompressFormat.PNG, 100, out)) return null;
        return "data:image/png;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
    }

    private static String text(MediaMetadata m, String key, String fallback) {
        CharSequence t = m.getText(key);
        if (t == null && fallback != null) t = m.getText(fallback);
        return t == null ? null : t.toString();
    }

    private static void onAction(String action, double seekTime) {
        handler.post(() -> {
            MediaSessionRecord r = mediaKeySession();
            if (r == null) return;
            int code;
            switch (action) {
                case "play": code = KeyEvent.KEYCODE_MEDIA_PLAY; break;
                case "pause": code = KeyEvent.KEYCODE_MEDIA_PAUSE; break;
                case "nexttrack": code = KeyEvent.KEYCODE_MEDIA_NEXT; break;
                case "previoustrack": code = KeyEvent.KEYCODE_MEDIA_PREVIOUS; break;
                case "stop": code = KeyEvent.KEYCODE_MEDIA_STOP; break;
                case "seekforward": code = KeyEvent.KEYCODE_MEDIA_FAST_FORWARD; break;
                case "seekbackward": code = KeyEvent.KEYCODE_MEDIA_REWIND; break;
                case "seekto": r.seekToAsSystem((long) (seekTime * 1000)); return;
                default: return;
            }
            long t = SystemClock.uptimeMillis();
            r.sendMediaButtonAsSystem(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0));
            r.sendMediaButtonAsSystem(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0));
        });
    }

    @JSBody(script = "return !!(navigator.mediaSession && window.MediaMetadata);")
    private static native boolean supported();

    @JSBody(params = {"cb"}, script = "for (const a of ['play', 'pause', 'nexttrack', 'previoustrack', 'stop', 'seekforward', 'seekbackward', 'seekto'])"
        + " try { navigator.mediaSession.setActionHandler(a, (d) => cb(a, d && d.seekTime != null ? d.seekTime : -1)); } catch (e) {}")
    private static native void installActions(Action cb);

    @JSBody(params = {"title", "artist", "album", "art"}, script = "navigator.mediaSession.metadata = title == null && artist == null && album == null && art == null ? null"
        + " : new MediaMetadata({ title: title || '', artist: artist || '', album: album || '', artwork: art ? [{ src: art }] : [] });")
    private static native void setMetadata(String title, String artist, String album, String art);

    @JSBody(params = {"state", "duration", "position", "speed"}, script = "navigator.mediaSession.playbackState = state;"
        + " try { if (duration > 0 && position >= 0) navigator.mediaSession.setPositionState({ duration: duration / 1000,"
        + " position: Math.min(position, duration) / 1000, playbackRate: speed }); else navigator.mediaSession.setPositionState(); } catch (e) {}")
    private static native void setState(String state, double duration, double position, double speed);
}

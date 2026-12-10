package android.media.session;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ParceledListSlice;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.Rating;
import android.media.VolumeProvider;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import android.os.RemoteException;
import android.os.ResultReceiver;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * The system's side of a media session (AOSP's MediaSessionRecord in system_server), in the app's process: it keeps
 * what the session publishes (metadata, playback state, queue, extras, volume handling), hands controllers' commands
 * to the session's callback stub, and tells registered controller callbacks of changes, as the record does. The
 * playback state a controller reads has its position brought up to now while playing.
 * @hide
 */
public final class MediaSessionRecord {
    private static final String TAG = "MediaSessionRecord";
    private static final int OPTIMISTIC_VOLUME_TIMEOUT = 1000;

    final Context mContext;
    final ISessionCallback mCb;
    final String mTag;
    final Bundle mSessionInfo;
    final String mPackageName;
    private final Object mLock = new Object();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final ArrayList<ISessionControllerCallback> mControllerCallbacks = new ArrayList<>();
    private final SessionStub mSession = new SessionStub();
    private final ControllerStub mController = new ControllerStub();

    private long mFlags;
    private PendingIntent mMediaButtonReceiver;
    private ComponentName mMediaButtonBroadcastReceiver;
    private PendingIntent mLaunchIntent;
    private Bundle mExtras;
    private MediaMetadata mMetadata;
    private long mDuration = -1;
    private PlaybackState mPlaybackState;
    private List<MediaSession.QueueItem> mQueue;
    private CharSequence mQueueTitle;
    private int mRatingType;
    private int mVolumeType = MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL;
    private int mVolumeControlType = VolumeProvider.VOLUME_CONTROL_ABSOLUTE;
    private int mMaxVolume, mCurrentVolume, mOptimisticVolume = -1;
    private String mVolumeControlId;
    private AudioAttributes mAudioAttrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();
    private boolean mIsActive, mDestroyed;
    long mLastActiveTime;

    MediaSessionRecord(Context context, ISessionCallback cb, String tag, Bundle sessionInfo) {
        mContext = context;
        mCb = cb;
        mTag = tag;
        mSessionInfo = sessionInfo;
        mPackageName = context.getPackageName();
    }

    ISession getSessionBinder() { return mSession; }
    ISessionController getControllerBinder() { return mController; }
    public boolean isActive() { return mIsActive && !mDestroyed; }
    public boolean isDestroyed() { return mDestroyed; }
    /** the playback state, its position brought up to now */
    public PlaybackState getControllerState() { return getStateWithUpdatedPosition(); }
    public MediaMetadata getControllerMetadata() { return mMetadata; }
    public long lastActiveTime() { return mLastActiveTime; }
    public long getFlags() { return mFlags; }

    /** a seek from the system (the page's media session) */
    public void seekToAsSystem(long pos) {
        try {
            mCb.onSeekTo(mContext.getPackageName(), Process.myPid(), Process.SYSTEM_UID, pos);
        } catch (RemoteException e) {
            Log.e(TAG, "Remote failure in seekTo.", e);
        }
    }

    /** whether the session is playing (or buffering, connecting, seeking) */
    boolean isPlaybackActive() {
        PlaybackState s = mPlaybackState;
        return s != null && s.isActive();
    }

    private static Intent createMediaButtonIntent(KeyEvent keyEvent) {
        Intent mediaButtonIntent = new Intent(Intent.ACTION_MEDIA_BUTTON);
        mediaButtonIntent.putExtra(Intent.EXTRA_KEY_EVENT, keyEvent);
        return mediaButtonIntent;
    }

    /** a media key from the system (the page's media keys and its media session actions) */
    public boolean sendMediaButtonAsSystem(KeyEvent keyEvent) {
        try {
            mCb.onMediaButton(mContext.getPackageName(), Process.myPid(), Process.SYSTEM_UID, createMediaButtonIntent(keyEvent), 0, null);
            return true;
        } catch (RemoteException e) {
            Log.e(TAG, "Remote failure in sendMediaRequest.", e);
            return false;
        }
    }

    private PlaybackState getStateWithUpdatedPosition() {
        PlaybackState state;
        long duration;
        synchronized (mLock) {
            if (mDestroyed) return null;
            state = mPlaybackState;
            duration = mDuration;
        }
        PlaybackState result = null;
        if (state != null) {
            if (state.getState() == PlaybackState.STATE_PLAYING || state.getState() == PlaybackState.STATE_FAST_FORWARDING
                    || state.getState() == PlaybackState.STATE_REWINDING) {
                long updateTime = state.getLastPositionUpdateTime();
                long currentTime = SystemClock.elapsedRealtime();
                if (updateTime > 0) {
                    long position = (long) (state.getPlaybackSpeed() * (currentTime - updateTime)) + state.getPosition();
                    if (duration >= 0 && position > duration) position = duration;
                    else if (position < 0) position = 0;
                    PlaybackState.Builder builder = new PlaybackState.Builder(state);
                    builder.setState(state.getState(), position, state.getPlaybackSpeed(), currentTime);
                    result = builder.build();
                }
            }
        }
        return result == null ? state : result;
    }

    private MediaController.PlaybackInfo getVolumeAttributes() {
        synchronized (mLock) {
            if (mVolumeType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) {
                int current = mOptimisticVolume != -1 ? mOptimisticVolume : mCurrentVolume;
                return new MediaController.PlaybackInfo(mVolumeType, mVolumeControlType, mMaxVolume, current, mAudioAttrs, mVolumeControlId);
            }
        }
        AudioManager am = (AudioManager) mContext.getSystemService(Context.AUDIO_SERVICE);
        int stream = mAudioAttrs.getVolumeControlStream();
        return new MediaController.PlaybackInfo(mVolumeType, VolumeProvider.VOLUME_CONTROL_ABSOLUTE,
            am.getStreamMaxVolume(stream), am.getStreamVolume(stream), mAudioAttrs, null);
    }

    private final Runnable mClearOptimisticVolumeRunnable = () -> {
        boolean needUpdate = mOptimisticVolume != mCurrentVolume;
        mOptimisticVolume = -1;
        if (needUpdate) pushVolumeUpdate();
    };

    private interface Call { void on(ISessionControllerCallback cb) throws RemoteException; }

    private void push(Call call) {
        ArrayList<ISessionControllerCallback> cbs;
        synchronized (mLock) {
            if (mDestroyed) return;
            cbs = new ArrayList<>(mControllerCallbacks);
        }
        for (ISessionControllerCallback cb : cbs) {
            try {
                call.on(cb);
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "Exception in a controller callback", e);
            }
        }
    }

    private void pushPlaybackStateUpdate() { PlaybackState s = mPlaybackState; push(cb -> cb.onPlaybackStateChanged(s)); }
    private void pushMetadataUpdate() { MediaMetadata m = mMetadata; push(cb -> cb.onMetadataChanged(m)); }

    private void pushQueueUpdate() {
        List<MediaSession.QueueItem> q = mQueue == null ? null : new ArrayList<>(mQueue);
        push(cb -> cb.onQueueChanged(q == null ? null : new ParceledListSlice<>(q)));
    }

    private void pushQueueTitleUpdate() { CharSequence t = mQueueTitle; push(cb -> cb.onQueueTitleChanged(t)); }
    private void pushExtrasUpdate() { Bundle e = mExtras; push(cb -> cb.onExtrasChanged(e)); }
    private void pushVolumeUpdate() { MediaController.PlaybackInfo i = getVolumeAttributes(); push(cb -> cb.onVolumeInfoChanged(i)); }
    private void pushEvent(String event, Bundle data) { push(cb -> cb.onEvent(event, data)); }

    private void adjustVolume(String packageName, int direction, int flags) {
        if (mVolumeType == MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL) {
            AudioManager am = (AudioManager) mContext.getSystemService(Context.AUDIO_SERVICE);
            am.adjustStreamVolume(mAudioAttrs.getVolumeControlStream(), direction, flags);
            return;
        }
        if (mVolumeControlType == VolumeProvider.VOLUME_CONTROL_FIXED) return;
        if (direction == AudioManager.ADJUST_TOGGLE_MUTE || direction == AudioManager.ADJUST_MUTE
                || direction == AudioManager.ADJUST_UNMUTE) {
            Log.w(TAG, "Muting remote playback is not supported");
            return;
        }
        try {
            mCb.onAdjustVolume(packageName, Process.myPid(), Process.myUid(), direction);
        } catch (RemoteException e) {
            Log.e(TAG, "Remote failure in adjustVolume.", e);
        }
        int volumeBefore = mOptimisticVolume < 0 ? mCurrentVolume : mOptimisticVolume;
        mOptimisticVolume = Math.max(0, Math.min(volumeBefore + direction, mMaxVolume));
        mHandler.removeCallbacks(mClearOptimisticVolumeRunnable);
        mHandler.postDelayed(mClearOptimisticVolumeRunnable, OPTIMISTIC_VOLUME_TIMEOUT);
        if (volumeBefore != mOptimisticVolume) pushVolumeUpdate();
    }

    private void setVolumeTo(String packageName, int value, int flags) {
        if (mVolumeType == MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL) {
            AudioManager am = (AudioManager) mContext.getSystemService(Context.AUDIO_SERVICE);
            am.setStreamVolume(mAudioAttrs.getVolumeControlStream(), value, flags);
            return;
        }
        if (mVolumeControlType != VolumeProvider.VOLUME_CONTROL_ABSOLUTE) return;
        value = Math.max(0, Math.min(value, mMaxVolume));
        try {
            mCb.onSetVolumeTo(packageName, Process.myPid(), Process.myUid(), value);
        } catch (RemoteException e) {
            Log.e(TAG, "Remote failure in setVolumeTo.", e);
        }
        int volumeBefore = mOptimisticVolume < 0 ? mCurrentVolume : mOptimisticVolume;
        mOptimisticVolume = value;
        mHandler.removeCallbacks(mClearOptimisticVolumeRunnable);
        mHandler.postDelayed(mClearOptimisticVolumeRunnable, OPTIMISTIC_VOLUME_TIMEOUT);
        if (volumeBefore != mOptimisticVolume) pushVolumeUpdate();
    }

    /** the session's binder (AOSP's SessionStub) */
    private final class SessionStub extends ISession.Stub {
        @Override public void sendEvent(String event, Bundle data) { pushEvent(event, data == null ? null : new Bundle(data)); }
        @Override public ISessionController getController() { return mController; }

        @Override
        public void setActive(boolean active) {
            if (active == mIsActive) return;
            mIsActive = active;
            mLastActiveTime = SystemClock.elapsedRealtime();
            a2w.MediaSessions.onSessionChanged(MediaSessionRecord.this, true);
        }

        @Override public void setFlags(int flags) { mFlags = flags; a2w.MediaSessions.onSessionChanged(MediaSessionRecord.this, false); }
        @Override public void setMediaButtonReceiver(PendingIntent pi) { mMediaButtonReceiver = pi; }
        @Override public void setMediaButtonBroadcastReceiver(ComponentName receiver) { mMediaButtonBroadcastReceiver = receiver; }
        @Override public void setLaunchPendingIntent(PendingIntent pi) { mLaunchIntent = pi; }

        @Override
        public void destroySession() {
            synchronized (mLock) {
                if (mDestroyed) return;
                mDestroyed = true;
            }
            ArrayList<ISessionControllerCallback> cbs;
            synchronized (mLock) {
                cbs = new ArrayList<>(mControllerCallbacks);
                mControllerCallbacks.clear();
            }
            for (ISessionControllerCallback cb : cbs) {
                try {
                    cb.onSessionDestroyed();
                } catch (RemoteException | RuntimeException e) {
                    Log.w(TAG, "Exception in a controller callback", e);
                }
            }
            a2w.MediaSessions.onSessionDestroyed(MediaSessionRecord.this);
        }

        @Override
        public void setMetadata(MediaMetadata metadata, long duration, String metadataDescription) {
            synchronized (mLock) {
                mDuration = duration;
                mMetadata = metadata == null ? null : new MediaMetadata.Builder(metadata).build();
            }
            mHandler.post(MediaSessionRecord.this::pushMetadataUpdate);
            a2w.MediaSessions.onSessionChanged(MediaSessionRecord.this, false);
        }

        @Override
        public void setPlaybackState(PlaybackState state) {
            synchronized (mLock) {
                mPlaybackState = state;
            }
            mHandler.post(MediaSessionRecord.this::pushPlaybackStateUpdate);
            a2w.MediaSessions.onSessionChanged(MediaSessionRecord.this, false);
        }

        @Override
        public void resetQueue() {
            synchronized (mLock) {
                mQueue = null;
            }
            mHandler.post(MediaSessionRecord.this::pushQueueUpdate);
        }

        @Override
        public void setQueue(List<MediaSession.QueueItem> queue) {
            synchronized (mLock) {
                mQueue = new ArrayList<>(queue);
            }
            mHandler.post(MediaSessionRecord.this::pushQueueUpdate);
        }

        @Override public IBinder getBinderForSetQueue() { return null; }

        @Override
        public void setQueueTitle(CharSequence title) {
            mQueueTitle = title;
            mHandler.post(MediaSessionRecord.this::pushQueueTitleUpdate);
        }

        @Override
        public void setExtras(Bundle extras) {
            synchronized (mLock) {
                mExtras = extras == null ? null : new Bundle(extras);
            }
            mHandler.post(MediaSessionRecord.this::pushExtrasUpdate);
        }

        @Override public void setRatingType(int type) { mRatingType = type; }

        @Override
        public void setPlaybackToLocal(AudioAttributes attributes) {
            boolean typeChanged;
            synchronized (mLock) {
                typeChanged = mVolumeType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE;
                mVolumeType = MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL;
                mVolumeControlId = null;
                if (attributes != null) mAudioAttrs = attributes;
                else Log.e(TAG, "Received null audio attributes, using existing attributes");
            }
            if (typeChanged) mHandler.post(MediaSessionRecord.this::pushVolumeUpdate);
        }

        @Override
        public void setPlaybackToRemote(int control, int max, String controlId) {
            boolean typeChanged;
            synchronized (mLock) {
                typeChanged = mVolumeType == MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL;
                mVolumeType = MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE;
                mVolumeControlType = control;
                mMaxVolume = max;
                mVolumeControlId = controlId;
            }
            if (typeChanged) mHandler.post(MediaSessionRecord.this::pushVolumeUpdate);
        }

        @Override
        public void setCurrentVolume(int volume) {
            mCurrentVolume = volume;
            mHandler.post(MediaSessionRecord.this::pushVolumeUpdate);
        }
    }

    /** the controllers' binder (AOSP's ControllerStub) */
    private final class ControllerStub extends ISessionController.Stub {
        private final int pid = Process.myPid(), uid = Process.myUid();

        @Override public void sendCommand(String packageName, String command, Bundle args, ResultReceiver cb) throws RemoteException {
            mCb.onCommand(packageName, pid, uid, command, args, cb);
        }

        @Override
        public boolean sendMediaButton(String packageName, KeyEvent keyEvent) {
            try {
                mCb.onMediaButtonFromController(packageName, pid, uid, createMediaButtonIntent(keyEvent));
                return true;
            } catch (RemoteException e) {
                Log.e(TAG, "Remote failure in sendMediaRequest.", e);
                return false;
            }
        }

        @Override
        public void registerCallback(String packageName, ISessionControllerCallback cb) {
            synchronized (mLock) {
                if (mDestroyed) {
                    try {
                        cb.onSessionDestroyed();
                    } catch (Exception e) {
                        // ignored
                    }
                    return;
                }
                for (ISessionControllerCallback c : mControllerCallbacks) if (c.asBinder() == cb.asBinder()) return;
                mControllerCallbacks.add(cb);
            }
        }

        @Override
        public void unregisterCallback(ISessionControllerCallback cb) {
            synchronized (mLock) {
                for (int i = mControllerCallbacks.size() - 1; i >= 0; i--) {
                    if (mControllerCallbacks.get(i).asBinder() == cb.asBinder()) mControllerCallbacks.remove(i);
                }
            }
        }

        @Override public String getPackageName() { return mPackageName; }
        @Override public String getTag() { return mTag; }
        @Override public Bundle getSessionInfo() { return mSessionInfo; }
        @Override public PendingIntent getLaunchPendingIntent() { return mLaunchIntent; }
        @Override public long getFlags() { return mFlags; }
        @Override public MediaController.PlaybackInfo getVolumeAttributes() { return MediaSessionRecord.this.getVolumeAttributes(); }

        @Override public void adjustVolume(String packageName, String opPackageName, int direction, int flags) {
            MediaSessionRecord.this.adjustVolume(packageName, direction, flags);
        }

        @Override public void setVolumeTo(String packageName, String opPackageName, int value, int flags) {
            MediaSessionRecord.this.setVolumeTo(packageName, value, flags);
        }

        @Override public void prepare(String packageName) throws RemoteException { mCb.onPrepare(packageName, pid, uid); }
        @Override public void prepareFromMediaId(String packageName, String mediaId, Bundle extras) throws RemoteException { mCb.onPrepareFromMediaId(packageName, pid, uid, mediaId, extras); }
        @Override public void prepareFromSearch(String packageName, String query, Bundle extras) throws RemoteException { mCb.onPrepareFromSearch(packageName, pid, uid, query, extras); }
        @Override public void prepareFromUri(String packageName, Uri uri, Bundle extras) throws RemoteException { mCb.onPrepareFromUri(packageName, pid, uid, uri, extras); }
        @Override public void play(String packageName) throws RemoteException { mCb.onPlay(packageName, pid, uid); }
        @Override public void playFromMediaId(String packageName, String mediaId, Bundle extras) throws RemoteException { mCb.onPlayFromMediaId(packageName, pid, uid, mediaId, extras); }
        @Override public void playFromSearch(String packageName, String query, Bundle extras) throws RemoteException { mCb.onPlayFromSearch(packageName, pid, uid, query, extras); }
        @Override public void playFromUri(String packageName, Uri uri, Bundle extras) throws RemoteException { mCb.onPlayFromUri(packageName, pid, uid, uri, extras); }
        @Override public void skipToQueueItem(String packageName, long id) throws RemoteException { mCb.onSkipToTrack(packageName, pid, uid, id); }
        @Override public void pause(String packageName) throws RemoteException { mCb.onPause(packageName, pid, uid); }
        @Override public void stop(String packageName) throws RemoteException { mCb.onStop(packageName, pid, uid); }
        @Override public void next(String packageName) throws RemoteException { mCb.onNext(packageName, pid, uid); }
        @Override public void previous(String packageName) throws RemoteException { mCb.onPrevious(packageName, pid, uid); }
        @Override public void fastForward(String packageName) throws RemoteException { mCb.onFastForward(packageName, pid, uid); }
        @Override public void rewind(String packageName) throws RemoteException { mCb.onRewind(packageName, pid, uid); }
        @Override public void seekTo(String packageName, long pos) throws RemoteException { mCb.onSeekTo(packageName, pid, uid, pos); }
        @Override public void rate(String packageName, Rating rating) throws RemoteException { mCb.onRate(packageName, pid, uid, rating); }
        @Override public void setPlaybackSpeed(String packageName, float speed) throws RemoteException { mCb.onSetPlaybackSpeed(packageName, pid, uid, speed); }
        @Override public void sendCustomAction(String packageName, String action, Bundle args) throws RemoteException { mCb.onCustomAction(packageName, pid, uid, action, args); }
        @Override public MediaMetadata getMetadata() { synchronized (mLock) { return mMetadata; } }
        @Override public PlaybackState getPlaybackState() { return getStateWithUpdatedPosition(); }

        @Override
        public ParceledListSlice getQueue() {
            synchronized (mLock) {
                return mQueue == null ? null : new ParceledListSlice<>(new ArrayList<>(mQueue));
            }
        }

        @Override public CharSequence getQueueTitle() { return mQueueTitle; }
        @Override public Bundle getExtras() { synchronized (mLock) { return mExtras; } }
        @Override public int getRatingType() { return mRatingType; }
    }
}

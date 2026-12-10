package android.widget;

import android.app.AlertDialog;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.net.Uri;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * Plays a video file or stream in a SurfaceView with a MediaPlayer (the platform's VideoView): it prepares when its
 * surface exists, sizes itself to the video's aspect ratio, takes audio focus, and shows a MediaController on touch.
 * Subtitle sources are kept but not drawn.
 */
public class VideoView extends SurfaceView implements MediaController.MediaPlayerControl {
  private static final String TAG = "VideoView";
  private static final int STATE_ERROR = -1, STATE_IDLE = 0, STATE_PREPARING = 1, STATE_PREPARED = 2, STATE_PLAYING = 3, STATE_PAUSED = 4,
      STATE_PLAYBACK_COMPLETED = 5;
  private Uri mUri;
  private Map<String, String> mHeaders;
  private int mCurrentState = STATE_IDLE, mTargetState = STATE_IDLE;
  private SurfaceHolder mSurfaceHolder;
  private MediaPlayer mMediaPlayer;
  private int mAudioSession, mVideoWidth, mVideoHeight, mSurfaceWidth, mSurfaceHeight, mCurrentBufferPercentage, mSeekWhenPrepared;
  private MediaController mMediaController;
  private MediaPlayer.OnCompletionListener mOnCompletionListener;
  private MediaPlayer.OnPreparedListener mOnPreparedListener;
  private MediaPlayer.OnErrorListener mOnErrorListener;
  private MediaPlayer.OnInfoListener mOnInfoListener;
  private boolean mCanPause, mCanSeekBack, mCanSeekForward;
  private AudioManager mAudioManager;
  private int mAudioFocusType = AudioManager.AUDIOFOCUS_GAIN;
  private AudioAttributes mAudioAttributes;
  private AudioFocusRequest mFocusRequest;
  private final java.util.ArrayList<InputStream> mSubtitleSources = new java.util.ArrayList<>();

  public VideoView(Context context) { this(context, null); }
  public VideoView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
  public VideoView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }
  public VideoView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    mAudioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
    mAudioAttributes = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build();
    getHolder().addCallback(mSHCallback);
    setFocusable(true);
    setFocusableInTouchMode(true);
    requestFocus();
  }

  @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int width = getDefaultSize(mVideoWidth, widthMeasureSpec), height = getDefaultSize(mVideoHeight, heightMeasureSpec);
    if (mVideoWidth > 0 && mVideoHeight > 0) {
      int widthSpecMode = MeasureSpec.getMode(widthMeasureSpec), widthSpecSize = MeasureSpec.getSize(widthMeasureSpec);
      int heightSpecMode = MeasureSpec.getMode(heightMeasureSpec), heightSpecSize = MeasureSpec.getSize(heightMeasureSpec);
      if (widthSpecMode == MeasureSpec.EXACTLY && heightSpecMode == MeasureSpec.EXACTLY) {
        width = widthSpecSize;
        height = heightSpecSize;
        if (mVideoWidth * height < width * mVideoHeight) width = height * mVideoWidth / mVideoHeight;
        else if (mVideoWidth * height > width * mVideoHeight) height = width * mVideoHeight / mVideoWidth;
      } else if (widthSpecMode == MeasureSpec.EXACTLY) {
        width = widthSpecSize;
        height = width * mVideoHeight / mVideoWidth;
        if (heightSpecMode == MeasureSpec.AT_MOST && height > heightSpecSize) height = heightSpecSize;
      } else if (heightSpecMode == MeasureSpec.EXACTLY) {
        height = heightSpecSize;
        width = height * mVideoWidth / mVideoHeight;
        if (widthSpecMode == MeasureSpec.AT_MOST && width > widthSpecSize) width = widthSpecSize;
      } else {
        width = mVideoWidth;
        height = mVideoHeight;
        if (heightSpecMode == MeasureSpec.AT_MOST && height > heightSpecSize) {
          height = heightSpecSize;
          width = height * mVideoWidth / mVideoHeight;
        }
        if (widthSpecMode == MeasureSpec.AT_MOST && width > widthSpecSize) {
          width = widthSpecSize;
          height = width * mVideoHeight / mVideoWidth;
        }
      }
    }
    setMeasuredDimension(width, height);
  }
  @Override public CharSequence getAccessibilityClassName() { return VideoView.class.getName(); }
  public int resolveAdjustedSize(int desiredSize, int measureSpec) { return getDefaultSize(desiredSize, measureSpec); }

  public void setVideoPath(String path) { setVideoURI(Uri.parse(path)); }
  public void setVideoURI(Uri uri) { setVideoURI(uri, null); }
  public void setVideoURI(Uri uri, Map<String, String> headers) {
    mUri = uri;
    mHeaders = headers;
    mSeekWhenPrepared = 0;
    openVideo();
    requestLayout();
    invalidate();
  }
  public void setAudioFocusRequest(int focusGain) {
    if (focusGain != AudioManager.AUDIOFOCUS_NONE && focusGain != AudioManager.AUDIOFOCUS_GAIN && focusGain != AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
        && focusGain != AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK && focusGain != AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE) {
      throw new IllegalArgumentException("Illegal audio focus type " + focusGain);
    }
    mAudioFocusType = focusGain;
  }
  public void setAudioAttributes(AudioAttributes attributes) {
    if (attributes == null) throw new IllegalArgumentException("Illegal null AudioAttributes");
    mAudioAttributes = attributes;
  }
  /** timed text for the video: kept (subtitles are not drawn) */
  public void addSubtitleSource(InputStream is, MediaFormat format) { mSubtitleSources.add(is); }
  public void stopPlayback() {
    if (mMediaPlayer != null) {
      mMediaPlayer.stop();
      mMediaPlayer.release();
      mMediaPlayer = null;
      mCurrentState = STATE_IDLE;
      mTargetState = STATE_IDLE;
      abandonFocus();
    }
  }
  private void abandonFocus() {
    if (mFocusRequest != null) { mAudioManager.abandonAudioFocusRequest(mFocusRequest); mFocusRequest = null; }
  }
  private void openVideo() {
    if (mUri == null || mSurfaceHolder == null) return;
    release(false);
    if (mAudioFocusType != AudioManager.AUDIOFOCUS_NONE) {
      mFocusRequest = new AudioFocusRequest.Builder(mAudioFocusType).setAudioAttributes(mAudioAttributes).build();
      mAudioManager.requestAudioFocus(mFocusRequest);
    }
    try {
      mMediaPlayer = new MediaPlayer();
      if (mAudioSession != 0) mMediaPlayer.setAudioSessionId(mAudioSession);
      else mAudioSession = mMediaPlayer.getAudioSessionId();
      mMediaPlayer.setOnPreparedListener(mPreparedListener);
      mMediaPlayer.setOnVideoSizeChangedListener(mSizeChangedListener);
      mMediaPlayer.setOnCompletionListener(mCompletionListener);
      mMediaPlayer.setOnErrorListener(mErrorListener);
      mMediaPlayer.setOnInfoListener(mInfoListener);
      mMediaPlayer.setOnBufferingUpdateListener(mBufferingUpdateListener);
      mCurrentBufferPercentage = 0;
      mMediaPlayer.setDataSource(getContext(), mUri, mHeaders);
      mMediaPlayer.setDisplay(mSurfaceHolder);
      mMediaPlayer.setAudioAttributes(mAudioAttributes);
      mMediaPlayer.setScreenOnWhilePlaying(true);
      mMediaPlayer.prepareAsync();
      mCurrentState = STATE_PREPARING;
      attachMediaController();
    } catch (IOException | IllegalArgumentException ex) {
      android.util.Log.w(TAG, "Unable to open content: " + mUri, ex);
      mCurrentState = STATE_ERROR;
      mTargetState = STATE_ERROR;
      mErrorListener.onError(mMediaPlayer, MediaPlayer.MEDIA_ERROR_UNKNOWN, 0);
    }
  }
  public void setMediaController(MediaController controller) {
    if (mMediaController != null) mMediaController.hide();
    mMediaController = controller;
    attachMediaController();
  }
  private void attachMediaController() {
    if (mMediaPlayer != null && mMediaController != null) {
      mMediaController.setMediaPlayer(this);
      View anchorView = getParent() instanceof View ? (View) getParent() : this;
      mMediaController.setAnchorView(anchorView);
      mMediaController.setEnabled(isInPlaybackState());
    }
  }

  private final MediaPlayer.OnVideoSizeChangedListener mSizeChangedListener = (mp, width, height) -> {
    mVideoWidth = mp.getVideoWidth();
    mVideoHeight = mp.getVideoHeight();
    if (mVideoWidth != 0 && mVideoHeight != 0) {
      getHolder().setFixedSize(mVideoWidth, mVideoHeight);
      requestLayout();
    }
  };
  private final MediaPlayer.OnPreparedListener mPreparedListener = new MediaPlayer.OnPreparedListener() {
    @Override public void onPrepared(MediaPlayer mp) {
      mCurrentState = STATE_PREPARED;
      mCanPause = mCanSeekBack = mCanSeekForward = true;
      if (mOnPreparedListener != null) mOnPreparedListener.onPrepared(mMediaPlayer);
      if (mMediaController != null) mMediaController.setEnabled(true);
      mVideoWidth = mp.getVideoWidth();
      mVideoHeight = mp.getVideoHeight();
      int seekToPosition = mSeekWhenPrepared;
      if (seekToPosition != 0) seekTo(seekToPosition);
      if (mVideoWidth != 0 && mVideoHeight != 0) {
        getHolder().setFixedSize(mVideoWidth, mVideoHeight);
        requestLayout();
      }
      if (mTargetState == STATE_PLAYING) {
        start();
        if (mMediaController != null) mMediaController.show();
      } else if (!isPlaying() && (seekToPosition != 0 || getCurrentPosition() > 0) && mMediaController != null) {
        mMediaController.show(0);
      }
    }
  };
  private final MediaPlayer.OnCompletionListener mCompletionListener = mp -> {
    mCurrentState = STATE_PLAYBACK_COMPLETED;
    mTargetState = STATE_PLAYBACK_COMPLETED;
    if (mMediaController != null) mMediaController.hide();
    if (mOnCompletionListener != null) mOnCompletionListener.onCompletion(mMediaPlayer);
    if (mAudioFocusType != AudioManager.AUDIOFOCUS_NONE) abandonFocus();
  };
  private final MediaPlayer.OnInfoListener mInfoListener = (mp, arg1, arg2) -> {
    if (mOnInfoListener != null) mOnInfoListener.onInfo(mp, arg1, arg2);
    return true;
  };
  private final MediaPlayer.OnErrorListener mErrorListener = new MediaPlayer.OnErrorListener() {
    @Override public boolean onError(MediaPlayer mp, int frameworkErr, int implErr) {
      android.util.Log.d(TAG, "Error: " + frameworkErr + "," + implErr);
      mCurrentState = STATE_ERROR;
      mTargetState = STATE_ERROR;
      if (mMediaController != null) mMediaController.hide();
      if (mOnErrorListener != null && mOnErrorListener.onError(mMediaPlayer, frameworkErr, implErr)) return true;
      if (getWindowToken() != null) {
        String message = frameworkErr == MediaPlayer.MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK
            ? "This video isn't valid for streaming to this device." : "Can't play this video.";
        new AlertDialog.Builder(getContext()).setTitle("Can't play video").setMessage(message)
            .setPositiveButton("OK", (dialog, whichButton) -> {
              if (mOnCompletionListener != null) mOnCompletionListener.onCompletion(mMediaPlayer);
            })
            .setCancelable(false).show();
      }
      return true;
    }
  };
  private final MediaPlayer.OnBufferingUpdateListener mBufferingUpdateListener = (mp, percent) -> mCurrentBufferPercentage = percent;

  public void setOnPreparedListener(MediaPlayer.OnPreparedListener l) { mOnPreparedListener = l; }
  public void setOnCompletionListener(MediaPlayer.OnCompletionListener l) { mOnCompletionListener = l; }
  public void setOnErrorListener(MediaPlayer.OnErrorListener l) { mOnErrorListener = l; }
  public void setOnInfoListener(MediaPlayer.OnInfoListener l) { mOnInfoListener = l; }

  private final SurfaceHolder.Callback mSHCallback = new SurfaceHolder.Callback() {
    @Override public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
      mSurfaceWidth = w;
      mSurfaceHeight = h;
      boolean isValidState = mTargetState == STATE_PLAYING;
      boolean hasValidSize = mVideoWidth == w && mVideoHeight == h;
      if (mMediaPlayer != null && isValidState && hasValidSize) {
        if (mSeekWhenPrepared != 0) seekTo(mSeekWhenPrepared);
        start();
      }
    }
    @Override public void surfaceCreated(SurfaceHolder holder) {
      mSurfaceHolder = holder;
      openVideo();
    }
    @Override public void surfaceDestroyed(SurfaceHolder holder) {
      mSurfaceHolder = null;
      if (mMediaController != null) mMediaController.hide();
      release(true);
    }
  };
  private void release(boolean cleartargetstate) {
    if (mMediaPlayer != null) {
      mMediaPlayer.reset();
      mMediaPlayer.release();
      mMediaPlayer = null;
      mCurrentState = STATE_IDLE;
      if (cleartargetstate) mTargetState = STATE_IDLE;
      if (mAudioFocusType != AudioManager.AUDIOFOCUS_NONE) abandonFocus();
    }
  }

  @Override public boolean onTouchEvent(MotionEvent ev) {
    if (ev.getAction() == MotionEvent.ACTION_DOWN && isInPlaybackState() && mMediaController != null) toggleMediaControlsVisiblity();
    return super.onTouchEvent(ev);
  }
  @Override public boolean onTrackballEvent(MotionEvent ev) {
    if (ev.getAction() == MotionEvent.ACTION_DOWN && isInPlaybackState() && mMediaController != null) toggleMediaControlsVisiblity();
    return super.onTrackballEvent(ev);
  }
  @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
    boolean isKeyCodeSupported = keyCode != KeyEvent.KEYCODE_BACK && keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN
        && keyCode != KeyEvent.KEYCODE_VOLUME_MUTE && keyCode != KeyEvent.KEYCODE_MENU && keyCode != KeyEvent.KEYCODE_CALL
        && keyCode != KeyEvent.KEYCODE_ENDCALL;
    if (isInPlaybackState() && isKeyCodeSupported && mMediaController != null) {
      if (keyCode == KeyEvent.KEYCODE_HEADSETHOOK || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
        if (mMediaPlayer.isPlaying()) { pause(); mMediaController.show(); } else { start(); mMediaController.hide(); }
        return true;
      } else if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY) {
        if (!mMediaPlayer.isPlaying()) { start(); mMediaController.hide(); }
        return true;
      } else if (keyCode == KeyEvent.KEYCODE_MEDIA_STOP || keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
        if (mMediaPlayer.isPlaying()) { pause(); mMediaController.show(); }
        return true;
      } else {
        toggleMediaControlsVisiblity();
      }
    }
    return super.onKeyDown(keyCode, event);
  }
  private void toggleMediaControlsVisiblity() {
    if (mMediaController.isShowing()) mMediaController.hide(); else mMediaController.show();
  }

  @Override public void start() {
    if (isInPlaybackState()) {
      mMediaPlayer.start();
      mCurrentState = STATE_PLAYING;
    }
    mTargetState = STATE_PLAYING;
  }
  @Override public void pause() {
    if (isInPlaybackState() && mMediaPlayer.isPlaying()) {
      mMediaPlayer.pause();
      mCurrentState = STATE_PAUSED;
    }
    mTargetState = STATE_PAUSED;
  }
  public void suspend() { release(false); }
  public void resume() { openVideo(); }
  @Override public int getDuration() { return isInPlaybackState() ? mMediaPlayer.getDuration() : -1; }
  @Override public int getCurrentPosition() { return isInPlaybackState() ? mMediaPlayer.getCurrentPosition() : 0; }
  @Override public void seekTo(int msec) {
    if (isInPlaybackState()) {
      mMediaPlayer.seekTo(msec);
      mSeekWhenPrepared = 0;
    } else {
      mSeekWhenPrepared = msec;
    }
  }
  @Override public boolean isPlaying() { return isInPlaybackState() && mMediaPlayer.isPlaying(); }
  @Override public int getBufferPercentage() { return mMediaPlayer != null ? mCurrentBufferPercentage : 0; }
  private boolean isInPlaybackState() {
    return mMediaPlayer != null && mCurrentState != STATE_ERROR && mCurrentState != STATE_IDLE && mCurrentState != STATE_PREPARING;
  }
  @Override public boolean canPause() { return mCanPause; }
  @Override public boolean canSeekBackward() { return mCanSeekBack; }
  @Override public boolean canSeekForward() { return mCanSeekForward; }
  @Override public int getAudioSessionId() {
    if (mAudioSession == 0) {
      MediaPlayer foo = new MediaPlayer();
      mAudioSession = foo.getAudioSessionId();
      foo.release();
    }
    return mAudioSession;
  }
  @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); }
  @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); }
  @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) { super.onLayout(changed, left, top, right, bottom); }
  @Override public void draw(android.graphics.Canvas canvas) { super.draw(canvas); }
}

package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

/**
 * Media controls (previous, rewind, play/pause, fast forward, next, a seek bar and the times) in a panel at the
 * bottom of an anchor view, shown for three seconds at a time, as the platform's.
 */
public class MediaController extends FrameLayout {
  public interface MediaPlayerControl {
    void start();
    void pause();
    int getDuration();
    int getCurrentPosition();
    void seekTo(int pos);
    boolean isPlaying();
    int getBufferPercentage();
    boolean canPause();
    boolean canSeekBackward();
    boolean canSeekForward();
    int getAudioSessionId();
  }
  private static final int DEFAULT_TIMEOUT = 3000;
  private MediaPlayerControl mPlayer;
  private final Context mContext;
  private View mAnchor, mRoot;
  private PopupWindow mWindow;
  private ProgressBar mProgress;
  private TextView mEndTime, mCurrentTime;
  private boolean mShowing, mDragging, mListenersSet;
  private final boolean mUseFastForward, mFromXml;
  private View.OnClickListener mNextListener, mPrevListener;
  private ImageButton mPauseButton, mFfwdButton, mRewButton, mNextButton, mPrevButton;
  private final Runnable mFadeOut = this::hide;
  private final Runnable mShowProgress = new Runnable() {
    @Override public void run() {
      int pos = setProgress();
      if (!mDragging && mShowing && mPlayer != null && mPlayer.isPlaying()) postDelayed(this, 1000 - (pos % 1000));
    }
  };

  public MediaController(Context context, AttributeSet attrs) {
    super(context, attrs);
    mRoot = this;
    mContext = context;
    mUseFastForward = true;
    mFromXml = true;
  }
  public MediaController(Context context, boolean useFastForward) {
    super(context);
    mContext = context;
    mUseFastForward = useFastForward;
    mFromXml = false;
  }
  public MediaController(Context context) { this(context, true); }

  @Override public void onFinishInflate() {
    super.onFinishInflate();
    if (mRoot != null) initControllerView(mRoot);
  }
  public void setMediaPlayer(MediaPlayerControl player) {
    mPlayer = player;
    updatePausePlay();
  }
  /** the controls go in a panel at the bottom of the view */
  public void setAnchorView(View view) {
    mAnchor = view;
    if (!mFromXml) {
      removeAllViews();
      mRoot = makeControllerView();
      addView(mRoot, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }
  }
  private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
  protected View makeControllerView() {
    LinearLayout root = new LinearLayout(mContext);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(0xcc000000);
    LinearLayout buttons = new LinearLayout(mContext);
    buttons.setGravity(Gravity.CENTER);
    buttons.setPadding(0, (int) dp(4), 0, 0);
    mPrevButton = button(android.R.drawable.ic_media_previous, "Previous");
    mRewButton = button(android.R.drawable.ic_media_rew, "Rewind");
    mPauseButton = button(android.R.drawable.ic_media_pause, "Pause");
    mFfwdButton = button(android.R.drawable.ic_media_ff, "Fast forward");
    mNextButton = button(android.R.drawable.ic_media_next, "Next");
    for (View b : new View[] {mPrevButton, mRewButton, mPauseButton, mFfwdButton, mNextButton}) {
      buttons.addView(b, new LinearLayout.LayoutParams((int) dp(64), (int) dp(48)));
    }
    root.addView(buttons);
    LinearLayout bar = new LinearLayout(mContext);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    mCurrentTime = time();
    mEndTime = time();
    SeekBar seek = new SeekBar(mContext);
    seek.setMax(1000);
    bar.addView(mCurrentTime);
    bar.addView(seek, new LinearLayout.LayoutParams(0, (int) dp(32), 1));
    bar.addView(mEndTime);
    root.addView(bar);
    mProgress = seek;
    initControllerView(root);
    return root;
  }
  private ImageButton button(int icon, String description) {
    ImageButton b = new ImageButton(mContext);
    b.setImageResource(icon);
    b.setBackgroundColor(0);
    b.setContentDescription(description);
    return b;
  }
  private TextView time() {
    TextView t = new TextView(mContext);
    t.setTextColor(0xffbebebe);
    t.setTextSize(14);
    t.setPadding((int) dp(4), (int) dp(4), (int) dp(4), (int) dp(4));
    return t;
  }
  private void initControllerView(View v) {
    if (mPauseButton != null) {
      mPauseButton.requestFocus();
      mPauseButton.setOnClickListener(x -> { doPauseResume(); show(DEFAULT_TIMEOUT); });
    }
    if (mFfwdButton != null) {
      mFfwdButton.setOnClickListener(x -> {
        if (mPlayer == null) return;
        mPlayer.seekTo(mPlayer.getCurrentPosition() + 15000);
        setProgress();
        show(DEFAULT_TIMEOUT);
      });
      if (!mFromXml) mFfwdButton.setVisibility(mUseFastForward ? View.VISIBLE : View.GONE);
    }
    if (mRewButton != null) {
      mRewButton.setOnClickListener(x -> {
        if (mPlayer == null) return;
        mPlayer.seekTo(mPlayer.getCurrentPosition() - 5000);
        setProgress();
        show(DEFAULT_TIMEOUT);
      });
      if (!mFromXml) mRewButton.setVisibility(mUseFastForward ? View.VISIBLE : View.GONE);
    }
    if (mNextButton != null && !mFromXml && !mListenersSet) mNextButton.setVisibility(View.GONE);
    if (mPrevButton != null && !mFromXml && !mListenersSet) mPrevButton.setVisibility(View.GONE);
    if (mProgress instanceof SeekBar seeker) {
      seeker.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
        @Override public void onStartTrackingTouch(SeekBar bar) {
          show(3600000);
          mDragging = true;
          removeCallbacks(mShowProgress);
        }
        @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromuser) {
          if (!fromuser || mPlayer == null) return;
          long newposition = (long) mPlayer.getDuration() * progress / 1000L;
          mPlayer.seekTo((int) newposition);
          if (mCurrentTime != null) mCurrentTime.setText(stringForTime((int) newposition));
        }
        @Override public void onStopTrackingTouch(SeekBar bar) {
          mDragging = false;
          setProgress();
          updatePausePlay();
          show(DEFAULT_TIMEOUT);
          post(mShowProgress);
        }
      });
    }
    installPrevNextListeners();
  }
  public void show() { show(DEFAULT_TIMEOUT); }
  /** timeout: ms until the controls hide (0: until hide()) */
  public void show(int timeout) {
    if (!mShowing && mAnchor != null && mAnchor.getWindowToken() != null) {
      setProgress();
      if (mPauseButton != null) mPauseButton.requestFocus();
      disableUnsupportedButtons();
      if (!mFromXml) {
        if (mWindow == null) {
          mWindow = new PopupWindow(this, mAnchor.getWidth(), ViewGroup.LayoutParams.WRAP_CONTENT, false);
          mWindow.setTouchable(true);
        }
        measure(MeasureSpec.makeMeasureSpec(mAnchor.getWidth(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int[] at = new int[2];
        mAnchor.getLocationInWindow(at);
        mWindow.setWidth(mAnchor.getWidth());
        mWindow.showAtLocation(mAnchor, Gravity.TOP | Gravity.LEFT, at[0], at[1] + mAnchor.getHeight() - getMeasuredHeight());
      } else {
        setVisibility(View.VISIBLE);
      }
      mShowing = true;
    }
    updatePausePlay();
    post(mShowProgress);
    if (timeout != 0 && !isTouchExplorationOn()) {
      removeCallbacks(mFadeOut);
      postDelayed(mFadeOut, timeout);
    }
  }
  private boolean isTouchExplorationOn() { return false; }
  public boolean isShowing() { return mShowing; }
  public void hide() {
    if (mAnchor == null || !mShowing) return;
    removeCallbacks(mShowProgress);
    if (mWindow != null) mWindow.dismiss();
    else if (mFromXml) setVisibility(View.GONE);
    mShowing = false;
  }
  private void disableUnsupportedButtons() {
    if (mPlayer == null) return;
    if (mPauseButton != null && !mPlayer.canPause()) mPauseButton.setEnabled(false);
    if (mRewButton != null && !mPlayer.canSeekBackward()) mRewButton.setEnabled(false);
    if (mFfwdButton != null && !mPlayer.canSeekForward()) mFfwdButton.setEnabled(false);
    if (mProgress != null && !mPlayer.canSeekBackward() && !mPlayer.canSeekForward()) mProgress.setEnabled(false);
  }
  static String stringForTime(int timeMs) {
    int totalSeconds = timeMs / 1000;
    int seconds = totalSeconds % 60, minutes = (totalSeconds / 60) % 60, hours = totalSeconds / 3600;
    return hours > 0 ? String.format(java.util.Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        : String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes, seconds);
  }
  private int setProgress() {
    if (mPlayer == null || mDragging) return 0;
    int position = mPlayer.getCurrentPosition(), duration = mPlayer.getDuration();
    if (mProgress != null) {
      if (duration > 0) mProgress.setProgress((int) (1000L * position / duration));
      mProgress.setSecondaryProgress(mPlayer.getBufferPercentage() * 10);
    }
    if (mEndTime != null) mEndTime.setText(stringForTime(duration));
    if (mCurrentTime != null) mCurrentTime.setText(stringForTime(position));
    return position;
  }
  @Override public boolean onTouchEvent(MotionEvent event) {
    switch (event.getAction()) {
      case MotionEvent.ACTION_DOWN: show(0); break;
      case MotionEvent.ACTION_UP: show(DEFAULT_TIMEOUT); break;
      case MotionEvent.ACTION_CANCEL: hide(); break;
      default: break;
    }
    return true;
  }
  @Override public boolean onTrackballEvent(MotionEvent ev) {
    show(DEFAULT_TIMEOUT);
    return false;
  }
  @Override public boolean dispatchKeyEvent(KeyEvent event) {
    int keyCode = event.getKeyCode();
    boolean uniqueDown = event.getRepeatCount() == 0 && event.getAction() == KeyEvent.ACTION_DOWN;
    if (keyCode == KeyEvent.KEYCODE_HEADSETHOOK || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_SPACE) {
      if (uniqueDown) {
        doPauseResume();
        show(DEFAULT_TIMEOUT);
        if (mPauseButton != null) mPauseButton.requestFocus();
      }
      return true;
    } else if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY) {
      if (uniqueDown && mPlayer != null && !mPlayer.isPlaying()) { mPlayer.start(); updatePausePlay(); show(DEFAULT_TIMEOUT); }
      return true;
    } else if (keyCode == KeyEvent.KEYCODE_MEDIA_STOP || keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
      if (uniqueDown && mPlayer != null && mPlayer.isPlaying()) { mPlayer.pause(); updatePausePlay(); show(DEFAULT_TIMEOUT); }
      return true;
    } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        || keyCode == KeyEvent.KEYCODE_CAMERA) {
      return super.dispatchKeyEvent(event);
    } else if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_MENU) {
      if (uniqueDown) hide();
      return true;
    }
    show(DEFAULT_TIMEOUT);
    return super.dispatchKeyEvent(event);
  }
  private void updatePausePlay() {
    if (mRoot == null || mPauseButton == null || mPlayer == null) return;
    boolean playing = mPlayer.isPlaying();
    mPauseButton.setImageResource(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
    mPauseButton.setContentDescription(playing ? "Pause" : "Play");
  }
  private void doPauseResume() {
    if (mPlayer == null) return;
    if (mPlayer.isPlaying()) mPlayer.pause(); else mPlayer.start();
    updatePausePlay();
  }
  @Override public void setEnabled(boolean enabled) {
    if (mPauseButton != null) mPauseButton.setEnabled(enabled);
    if (mFfwdButton != null) mFfwdButton.setEnabled(enabled);
    if (mRewButton != null) mRewButton.setEnabled(enabled);
    if (mNextButton != null) mNextButton.setEnabled(enabled && mNextListener != null);
    if (mPrevButton != null) mPrevButton.setEnabled(enabled && mPrevListener != null);
    if (mProgress != null) mProgress.setEnabled(enabled);
    disableUnsupportedButtons();
    super.setEnabled(enabled);
  }
  @Override public CharSequence getAccessibilityClassName() { return MediaController.class.getName(); }
  private void installPrevNextListeners() {
    if (mNextButton != null) {
      mNextButton.setOnClickListener(mNextListener);
      mNextButton.setEnabled(mNextListener != null);
    }
    if (mPrevButton != null) {
      mPrevButton.setOnClickListener(mPrevListener);
      mPrevButton.setEnabled(mPrevListener != null);
    }
  }
  public void setPrevNextListeners(View.OnClickListener next, View.OnClickListener prev) {
    mNextListener = next;
    mPrevListener = prev;
    mListenersSet = true;
    if (mRoot != null) {
      installPrevNextListeners();
      if (mNextButton != null && !mFromXml) mNextButton.setVisibility(View.VISIBLE);
      if (mPrevButton != null && !mFromXml) mPrevButton.setVisibility(View.VISIBLE);
    }
  }
}

// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the page has no sound trigger
// hardware, so a detector's state is STATE_HARDWARE_UNAVAILABLE and it answers as AOSP's does in that state.
package android.service.voice;

/** A class that lets a VoiceInteractionService implementation interact with always-on keyphrase detection APIs. */
public class AlwaysOnHotwordDetector {
  public static final int AUDIO_CAPABILITY_ECHO_CANCELLATION = 1;
  public static final int AUDIO_CAPABILITY_NOISE_SUPPRESSION = 2;
  public static final int MODEL_PARAM_THRESHOLD_FACTOR = 0;
  public static final int RECOGNITION_FLAG_ALLOW_MULTIPLE_TRIGGERS = 2;
  public static final int RECOGNITION_FLAG_CAPTURE_TRIGGER_AUDIO = 1;
  public static final int RECOGNITION_FLAG_ENABLE_AUDIO_ECHO_CANCELLATION = 4;
  public static final int RECOGNITION_FLAG_ENABLE_AUDIO_NOISE_SUPPRESSION = 8;
  public static final int RECOGNITION_MODE_USER_IDENTIFICATION = 2;
  public static final int RECOGNITION_MODE_VOICE_TRIGGER = 1;
  public static final int STATE_HARDWARE_UNAVAILABLE = -2;
  public static final int STATE_KEYPHRASE_ENROLLED = 2;
  public static final int STATE_KEYPHRASE_UNENROLLED = 1;
  public static final int STATE_KEYPHRASE_UNSUPPORTED = -1;
  /** (hidden) the detector was destroyed, or failed */
  private static final int STATE_INVALID = -3, STATE_ERROR = 3;

  private int mAvailability = STATE_HARDWARE_UNAVAILABLE;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AlwaysOnHotwordDetector(a2w.Hidden hidden) { }

  private void checkValid(String what) {
    if (mAvailability == STATE_INVALID || mAvailability == STATE_ERROR) throw new IllegalStateException(what + " called on an invalid detector or error state");
  }
  private Object manageIntent() {
    if (mAvailability == STATE_HARDWARE_UNAVAILABLE || mAvailability == STATE_KEYPHRASE_UNSUPPORTED) {
      throw new UnsupportedOperationException("Managing the given keyphrase is not supported");
    }
    return null;
  }

  public android.content.Intent createEnrollIntent() { checkValid("createEnrollIntent"); manageIntent(); return null; }
  public android.content.Intent createReEnrollIntent() { checkValid("createReEnrollIntent"); manageIntent(); return null; }
  public android.content.Intent createUnEnrollIntent() { checkValid("createUnEnrollIntent"); manageIntent(); return null; }
  public int getParameter(int modelParam) {
    checkValid("getParameter");
    throw new UnsupportedOperationException("Getting a model parameter is not supported");
  }
  /** the module's audio capabilities: none without a module */
  public int getSupportedAudioCapabilities() { checkValid("getSupportedAudioCapabilities"); return 0; }
  public int getSupportedRecognitionModes() {
    checkValid("getSupportedRecognitionModes");
    if (mAvailability != STATE_KEYPHRASE_ENROLLED && mAvailability != STATE_KEYPHRASE_UNENROLLED) {
      throw new UnsupportedOperationException("Getting supported recognition modes for the keyphrase is not supported");
    }
    return 0;
  }
  /** the range of a model parameter: none without a model */
  public ModelParamRange queryParameter(int modelParam) { checkValid("queryParameter"); return null; }
  /** (SoundTrigger.STATUS_INVALID_OPERATION: there is no model to set it on) */
  public int setParameter(int modelParam, int value) { checkValid("setParameter"); return -38; }
  public boolean startRecognition(int recognitionFlags) {
    checkValid("startRecognition");
    if (mAvailability != STATE_KEYPHRASE_ENROLLED) throw new UnsupportedOperationException("Recognition for the given keyphrase is not supported");
    return false;
  }
  public boolean stopRecognition() {
    checkValid("stopRecognition");
    if (mAvailability != STATE_KEYPHRASE_ENROLLED) throw new UnsupportedOperationException("Recognition for the given keyphrase is not supported");
    return false;
  }

  /** Callbacks for always-on hotword detection. */
  public static abstract class Callback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Callback(a2w.Hidden hidden) { }
    public Callback() { this((a2w.Hidden) null); }
    public abstract void onAvailabilityChanged(int status);
    public abstract void onDetected(AlwaysOnHotwordDetector.EventPayload eventPayload);
    public abstract void onError();
    public abstract void onRecognitionPaused();
    public abstract void onRecognitionResumed();
  }

  /** Additional payload for Callback#onDetected. */
  public static class EventPayload {
    private final android.media.AudioFormat mAudioFormat;
    private final byte[] mData;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public EventPayload(a2w.Hidden hidden) { this(null, null); }
    EventPayload(android.media.AudioFormat format, byte[] data) { mAudioFormat = format; mData = data; }
    public android.media.AudioFormat getCaptureAudioFormat() { return mAudioFormat; }
    public byte[] getTriggerAudio() { return mData; }
  }

  /** A range of values a model parameter takes. */
  public static final class ModelParamRange {
    private final int mStart, mEnd;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ModelParamRange(a2w.Hidden hidden) { this(0, 0); }
    ModelParamRange(int start, int end) { mStart = start; mEnd = end; }
    public int getEnd() { return mEnd; }
    public int getStart() { return mStart; }
  }
}

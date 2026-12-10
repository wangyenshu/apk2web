// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as AOSP's ConsumerIrManager behaves
// without a consumer IR service (no IR emitter on the page).
package android.hardware;

/** Class that operates consumer infrared on the device. The page has no IR emitter (no consumer IR service). */
public final class ConsumerIrManager {
  private static final String TAG = "ConsumerIr";

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ConsumerIrManager(a2w.Hidden hidden) { }

  /** Check whether the device has an infrared emitter. */
  public boolean hasIrEmitter() {
    android.util.Log.w(TAG, "no consumer ir service.");
    return false;
  }

  /** Transmit an infrared pattern (with no consumer IR service, nothing is sent). */
  public void transmit(int carrierFrequency, int[] pattern) {
    android.util.Log.w(TAG, "failed to transmit; no consumer ir service.");
  }

  /** Query the infrared transmitter's supported carrier frequencies: null without a consumer IR service. */
  public CarrierFrequencyRange[] getCarrierFrequencies() {
    android.util.Log.w(TAG, "no consumer ir service.");
    return null;
  }

  /** Represents a range of carrier frequencies (inclusive) on which the infrared transmitter can transmit. */
  public final class CarrierFrequencyRange {
    private final int mMinFrequency;
    private final int mMaxFrequency;

    /** Create a segment of a carrier frequency range. */
    public CarrierFrequencyRange(int min, int max) {
      mMinFrequency = min;
      mMaxFrequency = max;
    }
    /** Get the minimum (inclusive) frequency in this range segment. */
    public int getMinFrequency() { return mMinFrequency; }
    /** Get the maximum (inclusive) frequency in this range segment. */
    public int getMaxFrequency() { return mMaxFrequency; }
  }
}

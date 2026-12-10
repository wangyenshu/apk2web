// From AOSP platform/hardware/interfaces wifi/1.0/types.hal (Apache License 2.0): the constants the Wi-Fi module's
// framework reads, as the HIDL compiler writes them in Java.
package android.hardware.wifi.V1_0;

/** (hidden) Wi-Fi HAL 1.0 constants. */
public final class Constants {
  private Constants() {}
  /** Size limits of NAN (Wi-Fi Aware) parameters */
  public static final class NanParamSizeLimits {
    private NanParamSizeLimits() {}
    public static final int MIN_PASSPHRASE_LENGTH = 8;
    public static final int MAX_PASSPHRASE_LENGTH = 63;
  }
}

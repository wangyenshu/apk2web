package a2w;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.View;
import android.view.displayhash.DisplayHash;
import android.view.displayhash.DisplayHashResultCallback;
import android.view.displayhash.VerifiedDisplayHash;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * Display hashes (the system's DisplayHashController): a perceptual hash ("PHASH": the 8x8 lowest frequencies of
 * the DCT of a 32x32 grayscale image, each bit set when above their median) of what a window shows in the bounds,
 * with the time and bounds, signed by an HMAC-SHA256 under a key of this page's run; verifying recomputes the HMAC.
 */
public final class DisplayHashes {
  private DisplayHashes() {}

  public static final String PHASH = "PHASH";
  private static byte[] sKey;

  public static Set<String> algorithms() {
    return Collections.singleton(PHASH);
  }

  private static synchronized byte[] key() {
    if (sKey == null) {
      sKey = new byte[32];
      new java.security.SecureRandom().nextBytes(sKey);
    }
    return sKey;
  }

  /** the view's bounds (its coordinates) hashed as its window shows them; the callback hears the hash or an error */
  public static void generate(View view, String algorithm, Rect bounds, Executor executor, DisplayHashResultCallback callback) {
    java.util.Objects.requireNonNull(executor);
    java.util.Objects.requireNonNull(callback);
    if (!view.isAttachedToWindow() || view.getRootView() == null) {
      executor.execute(() -> callback.onDisplayHashError(DisplayHashResultCallback.DISPLAY_HASH_ERROR_MISSING_WINDOW));
      return;
    }
    if (algorithm == null || !algorithms().contains(algorithm)) {
      executor.execute(() -> callback.onDisplayHashError(DisplayHashResultCallback.DISPLAY_HASH_ERROR_INVALID_HASH_ALGORITHM));
      return;
    }
    if (bounds == null || bounds.isEmpty()) {
      executor.execute(() -> callback.onDisplayHashError(DisplayHashResultCallback.DISPLAY_HASH_ERROR_INVALID_BOUNDS));
      return;
    }
    // the bounds in the window, within what of the view is visible
    Rect visible = new Rect();
    int[] at = new int[2];
    view.getLocationInWindow(at);
    Rect inWindow = new Rect(bounds);
    inWindow.offset(at[0], at[1]);
    if (!view.isShown() || !view.getGlobalVisibleRect(visible) || !inWindow.intersect(visible)) {
      executor.execute(() -> callback.onDisplayHashError(DisplayHashResultCallback.DISPLAY_HASH_ERROR_NOT_VISIBLE_ON_SCREEN));
      return;
    }
    View root = view.getRootView();
    final Rect region = new Rect(inWindow);
    if (!region.intersect(0, 0, root.getWidth(), root.getHeight())) {
      executor.execute(() -> callback.onDisplayHashError(DisplayHashResultCallback.DISPLAY_HASH_ERROR_NOT_VISIBLE_ON_SCREEN));
      return;
    }
    Bitmap shot = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(shot);
    c.translate(-region.left, -region.top);
    root.draw(c);
    long time = System.currentTimeMillis();
    byte[] image = phash(shot);
    DisplayHash hash = new DisplayHash(time, region, algorithm, image, hmac(time, region, algorithm, image));
    executor.execute(() -> callback.onDisplayHashResult(hash));
  }

  /** the hash's content if its HMAC is the runtime's, else null */
  public static VerifiedDisplayHash verify(DisplayHash hash) {
    if (hash == null || hash.getHmac() == null || hash.getBoundsInWindow() == null || hash.getHashAlgorithm() == null) return null;
    byte[] want = hmac(hash.getTimeMillis(), hash.getBoundsInWindow(), hash.getHashAlgorithm(), hash.getImageHash());
    if (!a2w.jdk.MessageDigest.isEqual(want, hash.getHmac())) return null;
    return new VerifiedDisplayHash(hash.getTimeMillis(), new Rect(hash.getBoundsInWindow()), hash.getHashAlgorithm(), hash.getImageHash().clone());
  }

  private static byte[] hmac(long time, Rect r, String algorithm, byte[] image) {
    try {
      a2w.jdk.crypto.Mac mac = a2w.jdk.crypto.Mac.getInstance("HmacSHA256");
      mac.init(new a2w.jdk.crypto.spec.SecretKeySpec(key(), "HmacSHA256"));
      java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(8 + 16);
      b.putLong(time).putInt(r.left).putInt(r.top).putInt(r.right).putInt(r.bottom);
      mac.update(b.array());
      mac.update(algorithm.getBytes(StandardCharsets.UTF_8));
      mac.update(image == null ? new byte[0] : image);
      return mac.doFinal();
    } catch (java.security.GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  /** the perceptual hash: 64 bits, the 8x8 low frequencies of the 32x32 grayscale image's DCT against their median */
  static byte[] phash(Bitmap b) {
    final int n = 32;
    Bitmap small = Bitmap.createScaledBitmap(b, n, n, true);
    double[][] g = new double[n][n];
    for (int y = 0; y < n; y++) {
      for (int x = 0; x < n; x++) {
        int p = small.getPixel(x, y);
        g[y][x] = 0.299 * Color.red(p) + 0.587 * Color.green(p) + 0.114 * Color.blue(p);
      }
    }
    double[] dct = new double[64];
    for (int v = 0; v < 8; v++) {
      for (int u = 0; u < 8; u++) {
        double sum = 0;
        for (int y = 0; y < n; y++) {
          double cy = Math.cos((2 * y + 1) * v * Math.PI / (2 * n));
          for (int x = 0; x < n; x++) sum += g[y][x] * Math.cos((2 * x + 1) * u * Math.PI / (2 * n)) * cy;
        }
        dct[v * 8 + u] = sum;
      }
    }
    // the median of the 63 values other than the DC term
    double[] ac = java.util.Arrays.copyOfRange(dct, 1, 64);
    java.util.Arrays.sort(ac);
    double median = ac[ac.length / 2];
    byte[] out = new byte[8];
    for (int i = 0; i < 64; i++) if (dct[i] > median) out[i / 8] |= (byte) (0x80 >>> (i % 8));
    return out;
  }
}

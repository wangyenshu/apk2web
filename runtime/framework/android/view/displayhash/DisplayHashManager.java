// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service.
package android.view.displayhash;

/** Display hashes: the runtime's algorithms, and verification of the hashes it signed (a2w.DisplayHashes). */
public final class DisplayHashManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DisplayHashManager(a2w.Hidden hidden) { }

  public java.util.Set<String> getSupportedHashAlgorithms() {
    return a2w.DisplayHashes.algorithms();
  }

  /** the hash's content, if the runtime signed it (its HMAC checks out); else null */
  public VerifiedDisplayHash verifyDisplayHash(DisplayHash displayHash) {
    return a2w.DisplayHashes.verify(displayHash);
  }
}

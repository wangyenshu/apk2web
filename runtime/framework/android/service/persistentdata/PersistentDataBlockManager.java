// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service;
// the page has no persistent data block.
package android.service.persistentdata;

public class PersistentDataBlockManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PersistentDataBlockManager(a2w.Hidden hidden) { }
  /** the page keeps no factory reset protection (no account binds the device), so it is never active */
  public boolean isFactoryResetProtectionActive() { return false; }
}

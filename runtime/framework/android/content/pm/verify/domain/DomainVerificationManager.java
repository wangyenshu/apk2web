// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service.
package android.content.pm.verify.domain;

import android.content.pm.PackageManager;

/**
 * The app's link verification state: the hosts of its activities' web link filters (VIEW, BROWSABLE, http or https).
 * A host a filter asks to verify (autoVerify) is verified when it is the page's own host (the site that serves the
 * app is the one whose Digital Asset Links would name it); the others are not selected. Link handling is allowed.
 */
public final class DomainVerificationManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DomainVerificationManager(a2w.Hidden hidden) { }

  public DomainVerificationUserState getDomainVerificationUserState(String packageName) throws PackageManager.NameNotFoundException {
    if (packageName == null || !packageName.equals(a2w.Res.pkg())) throw new PackageManager.NameNotFoundException(packageName);
    java.util.Map<String, Integer> hosts = new android.util.ArrayMap<>();
    String joined = a2w.Res.webHostsJoined();
    String page = a2w.Res.pageHost();
    if (joined != null && !joined.isEmpty()) {
      for (String e : a2w.Res.split(joined)) {
        int i = e.indexOf('\u0002');
        String host = i < 0 ? e : e.substring(0, i);
        boolean verify = i >= 0 && e.endsWith("1");
        boolean verified = verify && (host.equalsIgnoreCase(page) || host.startsWith("*.") && page.toLowerCase(java.util.Locale.ROOT).endsWith(host.substring(1).toLowerCase(java.util.Locale.ROOT)));
        hosts.put(host, verified ? DomainVerificationUserState.DOMAIN_STATE_VERIFIED : DomainVerificationUserState.DOMAIN_STATE_NONE);
      }
    }
    a2w.jdk.util.UUID id = new a2w.jdk.util.UUID(packageName.hashCode() * 0x9e3779b97f4a7c15L, (long) packageName.length() << 32 | 0x4000L);
    return new DomainVerificationUserState(id, packageName, android.os.Process.myUserHandle(), true, hosts);
  }
}

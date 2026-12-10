// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the page has one user and no
// profiles, so there is no profile to interact with or start an activity in.
package android.content.pm;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.UserHandle;
import java.util.Collections;
import java.util.List;

/** Class for handling cross profile operations. */
public class CrossProfileApps {
  public static final String ACTION_CAN_INTERACT_ACROSS_PROFILES_CHANGED = "android.content.pm.action.CAN_INTERACT_ACROSS_PROFILES_CHANGED";
  private final android.content.Context mContext;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CrossProfileApps(a2w.Hidden hidden) { mContext = a2w.ActivityThread.baseContext(); }

  private void checkTarget(UserHandle targetUser) {
    if (targetUser == null) throw new NullPointerException("targetUser");
    if (!getTargetUserProfiles().contains(targetUser)) {
      throw new SecurityException(mContext.getPackageName() + " cannot access unrelated user " + targetUser.getIdentifier());
    }
  }

  /** Starts the specified main activity of the caller package in the specified profile. */
  public void startMainActivity(ComponentName component, UserHandle targetUser) { checkTarget(targetUser); }
  public void startMainActivity(ComponentName component, UserHandle targetUser, Activity callingActivity, Bundle options) { checkTarget(targetUser); }
  /** Starts the specified activity of the caller package in the specified profile. */
  public void startActivity(Intent intent, UserHandle targetUser, Activity callingActivity) { startActivity(intent, targetUser, callingActivity, null); }
  public void startActivity(Intent intent, UserHandle targetUser, Activity callingActivity, Bundle options) { checkTarget(targetUser); }
  /** @hide */
  public void startActivity(ComponentName component, UserHandle targetUser, Activity callingActivity, Bundle options) { checkTarget(targetUser); }
  /** @hide */
  public void startActivity(ComponentName component, UserHandle targetUser) { checkTarget(targetUser); }
  /** The profiles the caller can interact with: none (one user, no profiles). */
  public List<UserHandle> getTargetUserProfiles() { return Collections.emptyList(); }
  /** A label for switching to the profile: only for target profiles. */
  public CharSequence getProfileSwitchingLabel(UserHandle userHandle) {
    checkTarget(userHandle);
    return null;
  }
  /** An icon for switching to the profile: only for target profiles. */
  public android.graphics.drawable.Drawable getProfileSwitchingIconDrawable(UserHandle userHandle) {
    checkTarget(userHandle);
    return null;
  }
  /** Whether the calling package can request to interact across profiles: never without another profile. */
  public boolean canRequestInteractAcrossProfiles() { return false; }
  /** Whether the calling package can interact across profiles: there are none. */
  public boolean canInteractAcrossProfiles() { return false; }
  /** The intent of the settings screen for the cross-profile permission. */
  public Intent createRequestInteractAcrossProfilesIntent() {
    if (!canRequestInteractAcrossProfiles()) {
      throw new SecurityException("The calling package can not request to interact across profiles.");
    }
    return null;
  }
  /** Whether the user is a profile (the page's one user is the main user). */
  public boolean isProfile(UserHandle userHandle) {
    if (userHandle == null) throw new NullPointerException("userHandle");
    return false;
  }
  /** Whether the user is a managed profile. */
  public boolean isManagedProfile(UserHandle userHandle) {
    if (userHandle == null) throw new NullPointerException("userHandle");
    return false;
  }
}

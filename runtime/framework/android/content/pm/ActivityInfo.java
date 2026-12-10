package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Collections;
import java.util.Set;

/** An &lt;activity&gt; or &lt;receiver&gt; of the manifest. */
public class ActivityInfo extends ComponentInfo implements Parcelable {
  public static final int COLOR_MODE_DEFAULT = 0;
  public static final int COLOR_MODE_HDR = 2;
  public static final int COLOR_MODE_WIDE_COLOR_GAMUT = 1;
  public static final int CONFIG_COLOR_MODE = 16384;
  public static final int CONFIG_DENSITY = 4096;
  public static final int CONFIG_FONT_SCALE = 1073741824;
  public static final int CONFIG_FONT_WEIGHT_ADJUSTMENT = 268435456;
  public static final int CONFIG_GRAMMATICAL_GENDER = 32768;
  public static final int CONFIG_KEYBOARD = 16;
  public static final int CONFIG_KEYBOARD_HIDDEN = 32;
  public static final int CONFIG_LAYOUT_DIRECTION = 8192;
  public static final int CONFIG_LOCALE = 4;
  public static final int CONFIG_MCC = 1;
  public static final int CONFIG_MNC = 2;
  public static final int CONFIG_NAVIGATION = 64;
  public static final int CONFIG_ORIENTATION = 128;
  public static final int CONFIG_SCREEN_LAYOUT = 256;
  public static final int CONFIG_SCREEN_SIZE = 1024;
  public static final int CONFIG_SMALLEST_SCREEN_SIZE = 2048;
  public static final int CONFIG_TOUCHSCREEN = 8;
  public static final int CONFIG_UI_MODE = 512;
  public static final int DOCUMENT_LAUNCH_ALWAYS = 2;
  public static final int DOCUMENT_LAUNCH_INTO_EXISTING = 1;
  public static final int DOCUMENT_LAUNCH_NEVER = 3;
  public static final int DOCUMENT_LAUNCH_NONE = 0;
  public static final int FLAG_ALLOW_TASK_REPARENTING = 64;
  public static final int FLAG_ALLOW_UNTRUSTED_ACTIVITY_EMBEDDING = 268435456;
  public static final int FLAG_ALWAYS_RETAIN_TASK_STATE = 8;
  public static final int FLAG_AUTO_REMOVE_FROM_RECENTS = 8192;
  public static final int FLAG_CLEAR_TASK_ON_LAUNCH = 4;
  public static final int FLAG_ENABLE_VR_MODE = 32768;
  public static final int FLAG_EXCLUDE_FROM_RECENTS = 32;
  public static final int FLAG_FINISH_ON_CLOSE_SYSTEM_DIALOGS = 256;
  public static final int FLAG_FINISH_ON_TASK_LAUNCH = 2;
  public static final int FLAG_HARDWARE_ACCELERATED = 512;
  public static final int FLAG_IMMERSIVE = 2048;
  public static final int FLAG_MULTIPROCESS = 1;
  public static final int FLAG_NO_HISTORY = 128;
  public static final int FLAG_PREFER_MINIMAL_POST_PROCESSING = 33554432;
  public static final int FLAG_RELINQUISH_TASK_IDENTITY = 4096;
  public static final int FLAG_RESUME_WHILE_PAUSING = 16384;
  public static final int FLAG_SINGLE_USER = 1073741824;
  public static final int FLAG_STATE_NOT_NEEDED = 16;
  public static final int LAUNCH_MULTIPLE = 0;
  public static final int LAUNCH_SINGLE_INSTANCE = 3;
  public static final int LAUNCH_SINGLE_INSTANCE_PER_TASK = 4;
  public static final int LAUNCH_SINGLE_TASK = 2;
  public static final int LAUNCH_SINGLE_TOP = 1;
  public static final int PERSIST_ACROSS_REBOOTS = 2;
  public static final int PERSIST_NEVER = 1;
  public static final int PERSIST_ROOT_ONLY = 0;
  public static final int SCREEN_ORIENTATION_BEHIND = 3;
  public static final int SCREEN_ORIENTATION_FULL_SENSOR = 10;
  public static final int SCREEN_ORIENTATION_FULL_USER = 13;
  public static final int SCREEN_ORIENTATION_LANDSCAPE = 0;
  public static final int SCREEN_ORIENTATION_LOCKED = 14;
  public static final int SCREEN_ORIENTATION_NOSENSOR = 5;
  public static final int SCREEN_ORIENTATION_PORTRAIT = 1;
  public static final int SCREEN_ORIENTATION_REVERSE_LANDSCAPE = 8;
  public static final int SCREEN_ORIENTATION_REVERSE_PORTRAIT = 9;
  public static final int SCREEN_ORIENTATION_SENSOR = 4;
  public static final int SCREEN_ORIENTATION_SENSOR_LANDSCAPE = 6;
  public static final int SCREEN_ORIENTATION_SENSOR_PORTRAIT = 7;
  public static final int SCREEN_ORIENTATION_UNSPECIFIED = -1;
  public static final int SCREEN_ORIENTATION_USER = 2;
  public static final int SCREEN_ORIENTATION_USER_LANDSCAPE = 11;
  public static final int SCREEN_ORIENTATION_USER_PORTRAIT = 12;
  public static final int UIOPTION_SPLIT_ACTION_BAR_WHEN_NARROW = 1;
  public int theme, launchMode, documentLaunchMode, persistableMode, maxRecents, flags, screenOrientation = SCREEN_ORIENTATION_UNSPECIFIED,
      configChanges, softInputMode, uiOptions, colorMode = COLOR_MODE_DEFAULT;
  public String permission, taskAffinity, targetActivity, parentActivityName, requiredDisplayCategory;
  public WindowLayout windowLayout;
  public ActivityInfo() {}
  public ActivityInfo(ActivityInfo orig) {
    super(orig);
    theme = orig.theme; launchMode = orig.launchMode; documentLaunchMode = orig.documentLaunchMode; persistableMode = orig.persistableMode;
    maxRecents = orig.maxRecents; flags = orig.flags; screenOrientation = orig.screenOrientation; configChanges = orig.configChanges;
    softInputMode = orig.softInputMode; uiOptions = orig.uiOptions; colorMode = orig.colorMode; permission = orig.permission;
    taskAffinity = orig.taskAffinity; targetActivity = orig.targetActivity; parentActivityName = orig.parentActivityName;
    requiredDisplayCategory = orig.requiredDisplayCategory; windowLayout = orig.windowLayout;
  }
  private ActivityInfo(Parcel source) {
    super(source);
    theme = source.readInt(); launchMode = source.readInt(); documentLaunchMode = source.readInt(); persistableMode = source.readInt();
    maxRecents = source.readInt(); flags = source.readInt(); screenOrientation = source.readInt(); configChanges = source.readInt();
    softInputMode = source.readInt(); uiOptions = source.readInt(); colorMode = source.readInt(); permission = source.readString();
    taskAffinity = source.readString(); targetActivity = source.readString(); parentActivityName = source.readString();
    requiredDisplayCategory = source.readString();
    if (source.readInt() != 0) {
      windowLayout = new WindowLayout(source.readInt(), source.readFloat(), source.readInt(), source.readFloat(), source.readInt(), source.readInt(), source.readInt());
    }
  }
  /** the activity's theme, else the application's */
  public final int getThemeResource() { return theme != 0 ? theme : applicationInfo != null ? applicationInfo.theme : 0; }
  public Set<String> getKnownActivityEmbeddingCerts() { return Collections.emptySet(); }
  public void dump(android.util.Printer pw, String prefix) {
    dumpFront(pw, prefix);
    if (permission != null) pw.println(prefix + "permission=" + permission);
    pw.println(prefix + "taskAffinity=" + taskAffinity + " targetActivity=" + targetActivity);
    pw.println(prefix + "flags=0x" + Integer.toHexString(flags) + " theme=0x" + Integer.toHexString(theme));
    pw.println(prefix + "screenOrientation=" + screenOrientation + " configChanges=0x" + Integer.toHexString(configChanges)
        + " softInputMode=0x" + Integer.toHexString(softInputMode));
    if (parentActivityName != null) pw.println(prefix + "parentActivityName=" + parentActivityName);
    dumpBack(pw, prefix);
  }
  @Override public String toString() { return "ActivityInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + name + "}"; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    super.writeToParcel(dest, parcelableFlags);
    dest.writeInt(theme); dest.writeInt(launchMode); dest.writeInt(documentLaunchMode); dest.writeInt(persistableMode); dest.writeInt(maxRecents);
    dest.writeInt(flags); dest.writeInt(screenOrientation); dest.writeInt(configChanges); dest.writeInt(softInputMode); dest.writeInt(uiOptions);
    dest.writeInt(colorMode); dest.writeString(permission); dest.writeString(taskAffinity); dest.writeString(targetActivity);
    dest.writeString(parentActivityName); dest.writeString(requiredDisplayCategory);
    if (windowLayout != null) {
      dest.writeInt(1); dest.writeInt(windowLayout.width); dest.writeFloat(windowLayout.widthFraction); dest.writeInt(windowLayout.height);
      dest.writeFloat(windowLayout.heightFraction); dest.writeInt(windowLayout.gravity); dest.writeInt(windowLayout.minWidth); dest.writeInt(windowLayout.minHeight);
    } else dest.writeInt(0);
  }
  public static final Parcelable.Creator<ActivityInfo> CREATOR = new Parcelable.Creator<ActivityInfo>() {
    @Override public ActivityInfo createFromParcel(Parcel source) { return new ActivityInfo(source); }
    @Override public ActivityInfo[] newArray(int size) { return new ActivityInfo[size]; }
  };

  /** the &lt;layout&gt; of an activity: its size and gravity in a free-form window */
  public static final class WindowLayout {
    public final int width, height, gravity, minWidth, minHeight;
    public final float widthFraction, heightFraction;
    public WindowLayout(int width, float widthFraction, int height, float heightFraction, int gravity, int minWidth, int minHeight) {
      this.width = width; this.widthFraction = widthFraction; this.height = height; this.heightFraction = heightFraction;
      this.gravity = gravity; this.minWidth = minWidth; this.minHeight = minHeight;
    }
  }
}

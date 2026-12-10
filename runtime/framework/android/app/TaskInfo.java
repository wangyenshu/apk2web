package android.app;

import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Parcel;

/**
 * android.app.TaskInfo: what a task reports of itself (the base of RunningTaskInfo and RecentTaskInfo). The fields
 * are AOSP's public ones and those its subclasses and the runtime set; the window-organizer state of AOSP's class
 * (tokens, display areas, compat UI) has no counterpart here.
 */
public class TaskInfo {
  /** @hide */
  public int userId;
  public int taskId;
  public boolean isRunning;
  public Intent baseIntent;
  public ComponentName baseActivity;
  public ComponentName topActivity;
  public ComponentName origActivity;
  /** @hide */
  public ComponentName realActivity;
  public int numActivities;
  /** @hide */
  public long lastActiveTime;
  /** @hide */
  public int displayId;
  public ActivityManager.TaskDescription taskDescription;
  /** @hide */
  public boolean isFocused;
  /** @hide */
  public boolean isVisible;
  /** @hide */
  public boolean isVisibleRequested;
  /** @hide */
  public boolean isSleeping;
  /** @hide */
  public boolean supportsMultiWindow;
  /** @hide */
  public int resizeMode;
  /** @hide */
  public int parentTaskId = -1;
  /** @hide */
  public final Configuration configuration = new Configuration();
  /** @hide */
  public int topActivityType = 1;   // WindowConfiguration.ACTIVITY_TYPE_STANDARD

  TaskInfo() {}

  TaskInfo(Parcel source) { readFromParcel(source); }

  /** whether the task is visible */
  public boolean isVisible() { return isVisible; }
  /** @hide */
  public Configuration getConfiguration() { return configuration; }
  /** @hide */
  public int getWindowingMode() { return 1; }   // WINDOWING_MODE_FULLSCREEN
  /** @hide */
  public int getActivityType() { return topActivityType; }
  /** @hide */
  public int getParentTaskId() { return parentTaskId; }
  /** @hide */
  public boolean hasParentTask() { return parentTaskId != -1; }
  /** @hide */
  public int getDisplayId() { return displayId; }

  /** @hide */
  void readFromParcel(Parcel source) {
    userId = source.readInt();
    taskId = source.readInt();
    displayId = source.readInt();
    isRunning = source.readBoolean();
    baseIntent = source.readTypedObject(Intent.CREATOR);
    baseActivity = ComponentName.readFromParcel(source);
    topActivity = ComponentName.readFromParcel(source);
    origActivity = ComponentName.readFromParcel(source);
    realActivity = ComponentName.readFromParcel(source);
    numActivities = source.readInt();
    lastActiveTime = source.readLong();
    taskDescription = source.readTypedObject(ActivityManager.TaskDescription.CREATOR);
    isFocused = source.readBoolean();
    isVisible = source.readBoolean();
    isVisibleRequested = source.readBoolean();
    isSleeping = source.readBoolean();
    supportsMultiWindow = source.readBoolean();
    resizeMode = source.readInt();
    parentTaskId = source.readInt();
    topActivityType = source.readInt();
    configuration.readFromParcel(source);
  }

  /** @hide */
  void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(userId);
    dest.writeInt(taskId);
    dest.writeInt(displayId);
    dest.writeBoolean(isRunning);
    dest.writeTypedObject(baseIntent, 0);
    ComponentName.writeToParcel(baseActivity, dest);
    ComponentName.writeToParcel(topActivity, dest);
    ComponentName.writeToParcel(origActivity, dest);
    ComponentName.writeToParcel(realActivity, dest);
    dest.writeInt(numActivities);
    dest.writeLong(lastActiveTime);
    dest.writeTypedObject(taskDescription, flags);
    dest.writeBoolean(isFocused);
    dest.writeBoolean(isVisible);
    dest.writeBoolean(isVisibleRequested);
    dest.writeBoolean(isSleeping);
    dest.writeBoolean(supportsMultiWindow);
    dest.writeInt(resizeMode);
    dest.writeInt(parentTaskId);
    dest.writeInt(topActivityType);
    configuration.writeToParcel(dest, flags);
  }

  @Override public String toString() {
    return "TaskInfo{userId=" + userId + " taskId=" + taskId + " displayId=" + displayId + " isRunning=" + isRunning
        + " baseIntent=" + baseIntent + " baseActivity=" + baseActivity + " topActivity=" + topActivity
        + " origActivity=" + origActivity + " realActivity=" + realActivity + " numActivities=" + numActivities
        + " lastActiveTime=" + lastActiveTime + " supportsMultiWindow=" + supportsMultiWindow + " resizeMode=" + resizeMode
        + " isVisible=" + isVisible + " isFocused=" + isFocused + " isSleeping=" + isSleeping
        + " topActivityType=" + topActivityType + " parentTaskId=" + parentTaskId + " taskDescription=" + taskDescription + "}";
  }
}

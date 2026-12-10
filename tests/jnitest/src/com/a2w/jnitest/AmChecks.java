package com.a2w.jnitest;

import android.app.ActivityManager;
import android.app.ApplicationStartInfo;
import android.content.Intent;
import java.util.List;

/** ActivityManager: the task, its description, the process, its start history, launcher sizes, lock task mode. */
final class AmChecks {
  private AmChecks() {}

  static void run(final MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      ActivityManager am = t.getSystemService(ActivityManager.class);
      t.setTaskDescription(new ActivityManager.TaskDescription.Builder().setLabel("jni task").setPrimaryColor(0xff112233).build());
      List<ActivityManager.AppTask> tasks = am.getAppTasks();
      ActivityManager.RecentTaskInfo info = tasks.size() == 1 ? tasks.get(0).getTaskInfo() : null;
      boolean task = info != null && info.numActivities >= 1 && info.topActivity != null && info.baseActivity != null
          && info.taskDescription != null && "jni task".equals(String.valueOf(info.taskDescription.getLabel()))
          && info.taskDescription.getPrimaryColor() == 0xff112233 && am.getRunningTasks(3).size() == 1 && am.getRecentTasks(3, 0).size() == 1
          && am.getRunningTasks(3).get(0).isRunning;
      b.append("task=").append(task);
      if (!task) b.append(" (").append(tasks.size()).append(" ").append(info).append(")");
      ActivityManager.RunningAppProcessInfo me = new ActivityManager.RunningAppProcessInfo();
      ActivityManager.getMyMemoryState(me);
      boolean process = me.pid == android.os.Process.myPid() && me.uid == android.os.Process.myUid()
          && me.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND && t.getPackageName().equals(me.pkgList[0])
          && am.getRunningAppProcesses().size() == 1 && am.getProcessesInErrorState() == null;
      b.append(" process=").append(process);
      // this start: a cold start from the launcher, complete once the first frame was drawn
      List<ApplicationStartInfo> starts = am.getHistoricalProcessStartReasons(5);
      ApplicationStartInfo s = starts.isEmpty() ? null : starts.get(0);
      am.addStartInfoTimestamp(ApplicationStartInfo.START_TIMESTAMP_RESERVED_RANGE_DEVELOPER_START, 12345L);
      boolean badKey = false;
      try { am.addStartInfoTimestamp(3, 1); } catch (IllegalArgumentException e) { badKey = true; }
      final ApplicationStartInfo[] heard = {null};
      am.addApplicationStartInfoCompletionListener(Runnable::run, i -> heard[0] = i);
      ApplicationStartInfo again = am.getHistoricalProcessStartReasons(1).get(0);
      boolean start = s != null && s.getPid() == android.os.Process.myPid() && s.getReason() == ApplicationStartInfo.START_REASON_LAUNCHER
          && s.getStartType() == ApplicationStartInfo.START_TYPE_COLD && s.getStartupState() == ApplicationStartInfo.STARTUP_STATE_FIRST_FRAME_DRAWN
          && s.getStartupTimestamps().containsKey(ApplicationStartInfo.START_TIMESTAMP_FIRST_FRAME)
          && s.getStartupTimestamps().containsKey(ApplicationStartInfo.START_TIMESTAMP_BIND_APPLICATION)
          && Long.valueOf(12345L).equals(again.getStartupTimestamps().get(ApplicationStartInfo.START_TIMESTAMP_RESERVED_RANGE_DEVELOPER_START))
          && badKey && heard[0] != null && t.getPackageName().equals(s.getProcessName());
      b.append(" start=").append(start).append(s == null ? "" : " state=" + s.getStartupState() + " ts=" + s.getStartupTimestamps().keySet());
      // the exits of earlier processes (none in a fresh profile), with this process's state summary for the next
      am.setProcessStateSummary(new byte[] {1, 2, 3});
      boolean tooBig = false;
      try { am.setProcessStateSummary(new byte[200]); } catch (IllegalArgumentException e) { tooBig = true; }
      boolean exits = am.getHistoricalProcessExitReasons(null, 0, 0) != null && am.getHistoricalProcessExitReasons("other.package", 0, 0).isEmpty() && tooBig;
      b.append(" exits=").append(exits).append(am.getHistoricalProcessExitReasons(null, 0, 0).size());
      // the launcher's sizes, the display, lock task mode
      boolean sizes = am.getLauncherLargeIconSize() > 0 && am.getLauncherLargeIconDensity() > 0 && am.getAppTaskThumbnailSize().getWidth() > 0
          && am.isActivityStartAllowedOnDisplay(t, 0, new Intent(t, MainActivity.class))
          && !am.isActivityStartAllowedOnDisplay(t, 7, new Intent(t, MainActivity.class));
      t.startLockTask();
      int locked = am.getLockTaskModeState();
      t.stopLockTask();
      boolean lock = locked == ActivityManager.LOCK_TASK_MODE_PINNED && am.getLockTaskModeState() == ActivityManager.LOCK_TASK_MODE_NONE;
      b.append(" sizes=").append(sizes).append(" lock=").append(lock);
      t.check("ActivityManager: the task and its description, this process, its start history and completion listeners, exit records, "
          + "launcher icon sizes, displays, lock task mode", task && process && start && exits && sizes && lock, b.toString());
    } catch (Throwable e) { t.check("ActivityManager", false, b + " " + e); android.util.Log.e("JNITEST", "am", e); }
  }
}

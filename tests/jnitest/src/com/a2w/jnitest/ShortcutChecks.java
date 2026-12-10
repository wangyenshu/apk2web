package com.a2w.jnitest;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.net.Uri;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** ShortcutManager: the manifest's shortcuts and dynamic ones. */
final class ShortcutChecks {
  private ShortcutChecks() {}

  private static ShortcutInfo si(MainActivity t, String id, int rank) {
    ShortcutInfo.Builder b = new ShortcutInfo.Builder(t, id).setShortLabel("Label " + id)
        .setIntent(new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/" + id)));
    if (rank >= 0) b.setRank(rank);
    return b.build();
  }

  private static String ranks(List<ShortcutInfo> l) {
    ArrayList<ShortcutInfo> s = new ArrayList<>(l);
    Collections.sort(s, (a, b) -> Integer.compare(a.getRank(), b.getRank()));
    StringBuilder b = new StringBuilder();
    for (ShortcutInfo i : s) b.append(i.getId()).append(':').append(i.getRank()).append(',');
    return b.toString();
  }

  static void run(MainActivity t) {
    try {
      ShortcutManager sm = t.getSystemService(ShortcutManager.class);
      StringBuilder b = new StringBuilder();
      sm.removeAllDynamicShortcuts();
      // the manifest's
      List<ShortcutInfo> manifest = sm.getManifestShortcuts();
      ShortcutInfo m1 = manifest.size() == 1 ? manifest.get(0) : null;
      boolean man = m1 != null && "m1".equals(m1.getId()) && m1.isImmutable() && m1.isDeclaredInManifest()
          && "Manifest one".contentEquals(m1.getShortLabel()) && "The manifest shortcut".contentEquals(m1.getLongLabel())
          && m1.getCategories() != null && m1.getCategories().contains("android.shortcut.conversation")
          && Intent.ACTION_VIEW.equals(m1.getIntent().getAction()) && (m1.getIntent().getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0
          && new ComponentName(t, MainActivity.class).equals(m1.getActivity());
      b.append(man ? "manifest " : "manifest? " + manifest + ' ');
      // dynamic: ranks, push, update
      boolean set = sm.setDynamicShortcuts(Arrays.asList(si(t, "d1", 2), si(t, "d2", 0)));
      String r1 = ranks(sm.getDynamicShortcuts());
      sm.addDynamicShortcuts(Collections.singletonList(si(t, "d3", -1)));
      sm.pushDynamicShortcut(si(t, "d4", -1));
      String r2 = ranks(sm.getDynamicShortcuts());
      sm.updateShortcuts(Collections.singletonList(new ShortcutInfo.Builder(t, "d1").setLongLabel("Updated").build()));
      ShortcutInfo d1 = null;
      for (ShortcutInfo i : sm.getDynamicShortcuts()) if (i.getId().equals("d1")) d1 = i;
      boolean dyn = set && r1.equals("d2:0,d1:1,") && r2.equals("d4:0,d2:1,d1:2,d3:3,") && d1 != null && "Updated".contentEquals(d1.getLongLabel())
          && "Label d1".contentEquals(d1.getShortLabel()) && d1.isDynamic() && !d1.isImmutable()
          && sm.getShortcuts(ShortcutManager.FLAG_MATCH_DYNAMIC | ShortcutManager.FLAG_MATCH_MANIFEST).size() == 5;
      b.append(dyn ? "dynamic " : "dynamic? " + r1 + ' ' + r2 + ' ' + d1 + ' ');
      // the service's checks
      boolean immutable = false, notMain = false, tooMany = false;
      try { sm.addDynamicShortcuts(Collections.singletonList(si(t, "m1", -1))); } catch (IllegalArgumentException e) { immutable = true; }
      try {
        sm.addDynamicShortcuts(Collections.singletonList(new ShortcutInfo.Builder(t, "x").setShortLabel("x")
            .setIntent(new Intent(Intent.ACTION_VIEW)).setActivity(new ComponentName(t, GLActivity.class)).build()));
      } catch (IllegalStateException e) { notMain = true; }
      ArrayList<ShortcutInfo> fifteen = new ArrayList<>();
      for (int i = 0; i < 15; i++) fifteen.add(si(t, "f" + i, -1));
      try { sm.setDynamicShortcuts(fifteen); } catch (IllegalArgumentException e) { tooMany = true; }
      fifteen.remove(14);
      boolean fourteen = sm.setDynamicShortcuts(fifteen) && sm.getDynamicShortcuts().size() == 14;
      sm.removeDynamicShortcuts(Arrays.asList("f0", "f1"));
      sm.disableShortcuts(Collections.singletonList("f2"), "gone");
      int left = sm.getDynamicShortcuts().size();
      boolean checks = immutable && notMain && tooMany && fourteen && left == 11 && sm.getMaxShortcutCountPerActivity() == 15
          && !sm.isRateLimitingActive() && sm.getIconMaxWidth() > 0 && !sm.isRequestPinShortcutSupported()
          && !sm.requestPinShortcut(si(t, "p", -1), null) && sm.getPinnedShortcuts().isEmpty();
      b.append(checks ? "checks" : "checks? " + immutable + notMain + tooMany + fourteen + left);
      sm.removeAllDynamicShortcuts();
      // LauncherApps: the app's launcher activities
      android.content.pm.LauncherApps la = t.getSystemService(android.content.pm.LauncherApps.class);
      android.os.UserHandle me = android.os.Process.myUserHandle();
      List<android.content.pm.LauncherActivityInfo> acts = la.getActivityList(null, me);
      ComponentName main = new ComponentName(t, MainActivity.class);
      boolean noHost = false, noPkg = false;
      try { la.getShortcuts(new android.content.pm.LauncherApps.ShortcutQuery().setQueryFlags(1), me); } catch (SecurityException e) { noHost = true; }
      try { la.getApplicationInfo("com.example.other", 0, me); } catch (android.content.pm.PackageManager.NameNotFoundException e) { noPkg = true; }
      boolean launcher = acts.size() == 1 && main.equals(acts.get(0).getComponentName()) && "apk2web JNI test".contentEquals(acts.get(0).getLabel())
          && acts.get(0).getIcon(0) != null && la.isPackageEnabled(t.getPackageName(), me) && la.isActivityEnabled(main, me)
          && la.getProfiles().size() == 1 && !la.hasShortcutHostPermission() && noHost && noPkg
          && la.resolveActivity(new Intent().setComponent(main), me) != null && la.getShortcutConfigActivityList(null, me).isEmpty()
          && la.getActivityList("com.example.other", me).isEmpty();
      b.append(launcher ? " launcher" : " launcher? " + acts.size() + noHost + noPkg);
      t.check("ShortcutManager: manifest shortcuts, dynamic shortcuts (ranks, push, update, remove, disable), the service's checks; LauncherApps",
          man && dyn && checks && launcher, b.toString());
    } catch (Throwable e) { t.check("ShortcutManager", false, String.valueOf(e)); android.util.Log.e("JNITEST", "shortcuts", e); }
  }
}

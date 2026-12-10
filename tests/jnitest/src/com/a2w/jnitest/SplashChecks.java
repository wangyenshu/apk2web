package com.a2w.jnitest;

import android.app.people.ConversationStatus;
import android.app.people.PeopleManager;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.Log;
import android.window.SplashScreen;
import android.window.SplashScreenView;
import java.util.Collections;
import java.util.List;

/**
 * The starting window handed to MainActivity's exit animation listener (a copy on its decor view, which it removes),
 * the splash screen's other calls, and PeopleManager's conversation statuses (a long-lived shortcut's).
 */
final class SplashChecks {
  private SplashChecks() {}
  static final String TITLE = "splash screen exit animation, conversation statuses";
  static volatile String exited;   // what MainActivity's listener saw

  /** MainActivity's exit animation listener */
  static void exited(MainActivity a, SplashScreenView v) {
    boolean onDecor = v.getParent() == a.getWindow().getDecorView();
    boolean icon = v.getIconView() != null && v.getIconView().getParent() == v;
    boolean background = v.getBackground() instanceof ColorDrawable && Color.alpha(((ColorDrawable) v.getBackground()).getColor()) == 255;
    boolean still = v.getIconAnimationStart() == null && v.getIconAnimationDuration() == null;   // (its icon is not animated)
    v.animate().alpha(0f).setDuration(100).withEndAction(() -> {
      v.remove();
      exited = "decor=" + onDecor + " icon=" + icon + " background=" + background + " still=" + still + " removed=" + (v.getParent() == null);
    }).start();
  }

  /** after the checks with dialogs and keyboards (the last of them) */
  static void run(MainActivity t) {
    new Thread(() -> {
      try {
        CredentialChecks.DONE.await(400, java.util.concurrent.TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      t.runOnUiThread(() -> runChecks(t));
    }).start();
  }

  static void runChecks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      // ---- the splash screen: handed over once at start; its other calls
      SplashScreen s = t.getSplashScreen();
      s.clearOnExitAnimationListener();
      s.setSplashScreenTheme(android.R.style.Theme_Material_Light);
      s.setSplashScreenTheme(Resources.ID_NULL);
      boolean splash = s == t.getSplashScreen() && "decor=true icon=true background=true still=true removed=true".equals(exited);
      b.append(splash ? " splash" : " splash?" + exited);

      // ---- conversation statuses: a long-lived shortcut's, by ID; expired ones are gone; another ID is no conversation
      ShortcutManager sm = t.getSystemService(ShortcutManager.class);
      sm.addDynamicShortcuts(Collections.singletonList(new ShortcutInfo.Builder(t, "chat-1").setShortLabel("Chat")
          .setLongLived(true).setIntent(new Intent(Intent.ACTION_VIEW).setClass(t, MainActivity.class)).build()));
      PeopleManager pm = t.getSystemService(PeopleManager.class);
      pm.clearStatuses("chat-1");
      pm.addOrUpdateStatus("chat-1", new ConversationStatus.Builder("s1", ConversationStatus.ACTIVITY_GAME).setDescription("Playing").build());
      pm.addOrUpdateStatus("chat-1", new ConversationStatus.Builder("s2", ConversationStatus.ACTIVITY_BIRTHDAY)
          .setEndTimeMillis(System.currentTimeMillis() - 1000).build());
      pm.addOrUpdateStatus("chat-1", new ConversationStatus.Builder("s1", ConversationStatus.ACTIVITY_GAME).setDescription("Winning").build());
      List<ConversationStatus> l = pm.getStatuses("chat-1");
      boolean updated = l.size() == 1 && "s1".equals(l.get(0).getId()) && "Winning".contentEquals(l.get(0).getDescription());
      pm.addOrUpdateStatus("chat-1", new ConversationStatus.Builder("s3", ConversationStatus.ACTIVITY_ANNIVERSARY).build());
      pm.clearStatus("chat-1", "s1");
      boolean cleared = pm.getStatuses("chat-1").size() == 1 && "s3".equals(pm.getStatuses("chat-1").get(0).getId());
      pm.clearStatuses("chat-1");
      boolean empty = pm.getStatuses("chat-1").isEmpty();
      String unknown = null;
      try { pm.getStatuses("no-such-chat"); } catch (IllegalArgumentException e) { unknown = e.getMessage(); }
      sm.removeDynamicShortcuts(Collections.singletonList("chat-1"));
      boolean people = updated && cleared && empty && "Conversation does not exist".equals(unknown);
      b.append(people ? " people" : " people?" + l + cleared + empty + unknown);
      t.check(TITLE, splash && people, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "splash", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}

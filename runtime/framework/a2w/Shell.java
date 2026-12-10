package a2w;

import android.content.ContentResolver;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * The shell a test runs commands in (UiAutomation.executeShellCommand): the commands that concern the app itself
 * (echo, getprop, settings, appops, pm grant/revoke/list packages, bmgr, input, wm size/density, id); any other is not found.
 * Returns {stdout, stderr}.
 */
public final class Shell {
  private Shell() {}

  public static String[] run(String command) {
    List<String> a = split(command == null ? "" : command.trim());
    if (a.isEmpty()) return new String[] {"", ""};
    StringBuilder out = new StringBuilder(), err = new StringBuilder();
    try {
      switch (a.get(0)) {
        case "echo": out.append(String.join(" ", a.subList(1, a.size()))).append('\n'); break;
        case "getprop":
          if (a.size() > 1) out.append(android.os.SystemProperties.get(a.get(1))).append('\n');
          break;
        case "settings": settings(a, out, err); break;
        case "appops": appops(a, out, err); break;
        case "pm": pm(a, out, err); break;
        case "bmgr": out.append(BackupManagerService.get().bmgr(a, err)); break;
        case "input": input(a, err); break;
        case "cmd":
          if (a.size() > 1 && a.get(1).equals("statusbar")) statusbar(a, out, err);
          else if (a.size() > 2 && a.get(1).equals("dreams") && a.get(2).equals("start-dreaming")) Dreams.startDreaming(false);
          else if (a.size() > 2 && a.get(1).equals("dreams") && a.get(2).equals("stop-dreaming")) Dreams.stopDreaming();
          else err.append("Can't find service: ").append(a.size() > 1 ? a.get(1) : "").append('\n');
          break;
        case "wm":
          if (a.size() > 1 && a.get(1).equals("size")) out.append("Physical size: ").append(Screen.W).append('x').append(Screen.H).append('\n');
          else if (a.size() > 1 && a.get(1).equals("density")) out.append("Physical density: ").append(Values.METRICS.densityDpi).append('\n');
          else err.append("Unknown command: ").append(a.size() > 1 ? a.get(1) : "").append('\n');
          break;
        case "id": {
          int uid = android.os.Process.myUid();
          out.append("uid=").append(uid).append('(').append(pkg()).append(") gid=").append(uid).append('(').append(pkg()).append(")\n");
          break;
        }
        default: err.append("/system/bin/sh: ").append(a.get(0)).append(": inaccessible or not found\n");
      }
    } catch (RuntimeException e) {
      err.append(e.getClass().getName()).append(": ").append(e.getMessage()).append('\n');
    }
    return new String[] {out.toString(), err.toString()};
  }

  private static String pkg() { return ActivityThread.baseContext().getPackageName(); }

  /** the words of a command line (quotes group, a backslash escapes) */
  static List<String> split(String s) {
    ArrayList<String> l = new ArrayList<>();
    StringBuilder cur = null;
    char quote = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (quote != 0) { if (c == quote) quote = 0; else cur.append(c); continue; }
      if (c == '"' || c == '\'') { quote = c; if (cur == null) cur = new StringBuilder(); continue; }
      if (c == '\\' && i + 1 < s.length()) { if (cur == null) cur = new StringBuilder(); cur.append(s.charAt(++i)); continue; }
      if (Character.isWhitespace(c)) { if (cur != null) { l.add(cur.toString()); cur = null; } continue; }
      if (cur == null) cur = new StringBuilder();
      cur.append(c);
    }
    if (cur != null) l.add(cur.toString());
    return l;
  }

  private static void settings(List<String> a, StringBuilder out, StringBuilder err) {
    if (a.size() < 3) { err.append("Invalid command: settings needs a verb and a namespace\n"); return; }
    String verb = a.get(1), ns = a.get(2);
    ContentResolver cr = ActivityThread.baseContext().getContentResolver();
    if (!ns.equals("global") && !ns.equals("secure") && !ns.equals("system")) { err.append("Invalid namespace '").append(ns).append("'\n"); return; }
    switch (verb) {
      case "get": {
        if (a.size() < 4) { err.append("Invalid command: get needs a key\n"); return; }
        String v = ns.equals("global") ? Settings.Global.getString(cr, a.get(3)) : ns.equals("secure") ? Settings.Secure.getString(cr, a.get(3))
            : Settings.System.getString(cr, a.get(3));
        out.append(v == null ? "null" : v).append('\n');
        break;
      }
      case "put": case "delete": {
        if (a.size() < 4 || (verb.equals("put") && a.size() < 5)) { err.append("Invalid command: ").append(verb).append(" needs a key").append(verb.equals("put") ? " and a value" : "").append('\n'); return; }
        final String key = a.get(3), value = verb.equals("put") ? a.get(4) : null;
        Settings.runAsSystem(() -> {
          if (ns.equals("global")) Settings.Global.putString(cr, key, value);
          else if (ns.equals("secure")) Settings.Secure.putString(cr, key, value);
          else Settings.System.putString(cr, key, value);
        });
        if (verb.equals("delete")) out.append("Deleted 1 rows\n");
        break;
      }
      default: err.append("Invalid command: ").append(verb).append('\n');
    }
  }

  private static final String[] MODES = {"allow", "ignore", "deny", "default", "foreground"};
  private static void appops(List<String> a, StringBuilder out, StringBuilder err) {
    ArrayList<String> args = new ArrayList<>(a);
    args.removeIf(s -> s.equals("--uid") || s.startsWith("--user"));
    if (args.size() >= 5 && args.get(1).equals("set")) {
      String op = op(args.get(3));
      if (op == null) { err.append("Error: Unknown operation string: ").append(args.get(3)).append('\n'); return; }
      int mode = -1;
      for (int i = 0; i < MODES.length; i++) if (MODES[i].equals(args.get(4))) mode = i;
      if (mode < 0) { try { mode = Integer.parseInt(args.get(4)); } catch (NumberFormatException e) { err.append("Error: Mode ").append(args.get(4)).append(" is not valid\n"); return; } }
      if (!pkg().equals(args.get(2)) && !args.get(2).equals(Integer.toString(android.os.Process.myUid()))) { err.append("Error: Unknown package: ").append(args.get(2)).append('\n'); return; }
      android.app.AppOpsManager.a2w$setMode(op, mode);
    } else if (args.size() >= 3 && args.get(1).equals("get")) {
      android.app.AppOpsManager ops = ActivityThread.baseContext().getSystemService(android.app.AppOpsManager.class);
      String op = args.size() > 3 ? op(args.get(3)) : null;
      if (args.size() > 3 && op == null) { err.append("Error: Unknown operation string: ").append(args.get(3)).append('\n'); return; }
      if (op != null) {
        int mode = ops.unsafeCheckOpRawNoThrow(op, android.os.Process.myUid(), pkg());
        out.append(android.app.AppOpsManager.opToName(android.app.AppOpsManager.strOpToOp(op))).append(": ").append(mode >= 0 && mode < MODES.length ? MODES[mode] : Integer.toString(mode)).append('\n');
      }
    } else if (args.size() >= 2 && args.get(1).equals("reset")) {
      android.app.AppOpsManager.a2w$resetModes();
    } else {
      err.append("Error: Invalid appops command\n");
    }
  }
  /** an op by its public name (android:camera), its debug name (CAMERA) or its number */
  private static String op(String s) {
    return android.app.AppOpsManager.a2w$opName(s);
  }

  private static void pm(List<String> a, StringBuilder out, StringBuilder err) {
    if (a.size() >= 4 && (a.get(1).equals("grant") || a.get(1).equals("revoke"))) {
      if (!pkg().equals(a.get(2))) { err.append("Exception occurred while executing '").append(a.get(1)).append("':\njava.lang.IllegalArgumentException: Unknown package: ").append(a.get(2)).append('\n'); return; }
      android.app.UiAutomation ui = android.app.Instrumentation.a2w$uiAutomation();
      if (a.get(1).equals("grant")) ui.grantRuntimePermission(a.get(2), a.get(3)); else ui.revokeRuntimePermission(a.get(2), a.get(3));
    } else if (a.size() >= 3 && a.get(1).equals("list") && a.get(2).equals("packages")) {
      out.append("package:").append(pkg()).append('\n');
    } else {
      err.append("Unknown command: ").append(a.size() > 1 ? a.get(1) : "").append('\n');
    }
  }

  /** StatusBarShellCommand: expand-notifications, expand-settings, collapse, add-tile, remove-tile, click-tile */
  private static void statusbar(List<String> a, StringBuilder out, StringBuilder err) {
    String sub = a.size() > 2 ? a.get(2) : "";
    switch (sub) {
      case "expand-notifications": case "expand-settings": Shade.expand(); break;
      case "collapse": Shade.collapse(); break;
      case "add-tile": case "remove-tile": case "click-tile": {
        android.content.ComponentName c = a.size() > 3 ? android.content.ComponentName.unflattenFromString(a.get(3)) : null;
        if (c == null) { err.append("Error: no tile component\n"); return; }
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        if (sub.equals("add-tile")) h.post(() -> QsService.get().add(c));
        else if (sub.equals("remove-tile")) h.post(() -> QsService.get().remove(c));
        else h.post(() -> {
          QsService.Record r = QsService.get().isAdded(c) ? QsService.get().record(c) : null;
          if (r != null) QsService.get().click(r, new android.os.Binder());
        });
        break;
      }
      default: err.append("Unknown command: ").append(sub).append('\n');
    }
  }

  private static void input(List<String> a, StringBuilder err) {
    android.app.UiAutomation ui = android.app.Instrumentation.a2w$uiAutomation();
    long now = android.os.SystemClock.uptimeMillis();
    if (a.size() >= 3 && a.get(1).equals("keyevent")) {
      for (String k : a.subList(2, a.size())) {
        int code = KeyEvent.keyCodeFromString(k.startsWith("KEYCODE_") ? k : "KEYCODE_" + k);
        if (code == KeyEvent.KEYCODE_UNKNOWN) { try { code = Integer.parseInt(k); } catch (NumberFormatException e) { err.append("Error: Unknown keycode ").append(k).append('\n'); return; } }
        ui.injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0), true);
        ui.injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0), true);
      }
    } else if (a.size() >= 4 && a.get(1).equals("tap")) {
      float x = Float.parseFloat(a.get(2)), y = Float.parseFloat(a.get(3));
      ui.injectInputEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0), true);
      ui.injectInputEvent(MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_UP, x, y, 0), true);
    } else if (a.size() >= 6 && a.get(1).equals("swipe")) {
      float x1 = Float.parseFloat(a.get(2)), y1 = Float.parseFloat(a.get(3)), x2 = Float.parseFloat(a.get(4)), y2 = Float.parseFloat(a.get(5));
      int steps = 10;
      ui.injectInputEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x1, y1, 0), true);
      for (int i = 1; i <= steps; i++) {
        ui.injectInputEvent(MotionEvent.obtain(now, now + i * 10, MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * i / steps, y1 + (y2 - y1) * i / steps, 0), true);
      }
      ui.injectInputEvent(MotionEvent.obtain(now, now + steps * 10 + 10, MotionEvent.ACTION_UP, x2, y2, 0), true);
    } else if (a.size() >= 3 && a.get(1).equals("text")) {
      android.view.KeyCharacterMap map = android.view.KeyCharacterMap.load(android.view.KeyCharacterMap.VIRTUAL_KEYBOARD);
      KeyEvent[] events = map.getEvents(String.join(" ", a.subList(2, a.size())).replace("%s", " ").toCharArray());
      if (events != null) for (KeyEvent e : events) ui.injectInputEvent(e, true);
    } else {
      err.append("Error: Unknown command: ").append(a.size() > 1 ? a.get(1) : "").append('\n');
    }
  }
}

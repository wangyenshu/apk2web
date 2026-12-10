package a2w;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;

/**
 * (not API) The sound picker (SoundPicker's RingtonePickerActivity) for {@link RingtoneManager#ACTION_RINGTONE_PICKER}:
 * a dialog listing the default sound, silence and the sounds of the type, as the intent's extras ask; OK answers
 * with the picked sound's URI (null for silence).
 */
public final class RingtonePicker {
  private RingtonePicker() {}

  public static boolean isRequest(Intent intent) {
    return RingtoneManager.ACTION_RINGTONE_PICKER.equals(intent.getAction()) && intent.getComponent() == null;
  }

  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ActivityThread.baseContext();
    int type = intent.getIntExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, -1);
    boolean showDefault = intent.getBooleanExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
    boolean showSilent = intent.getBooleanExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true);
    Uri defaultUri = intent.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI);
    if (defaultUri == null) defaultUri = RingtoneManager.getDefaultUri(type == -1 ? RingtoneManager.TYPE_RINGTONE : type);
    Uri existing = intent.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI);
    CharSequence title = intent.getCharSequenceExtra(RingtoneManager.EXTRA_RINGTONE_TITLE);
    if (title == null) {
      title = type == RingtoneManager.TYPE_NOTIFICATION ? "Notification sound" : type == RingtoneManager.TYPE_ALARM ? "Alarm sound" : "Ringtone";
    }

    final ArrayList<CharSequence> labels = new ArrayList<>();
    final ArrayList<Uri> uris = new ArrayList<>();
    if (showDefault) {
      labels.add(type == RingtoneManager.TYPE_NOTIFICATION ? "Default notification sound"
          : type == RingtoneManager.TYPE_ALARM ? "Default alarm sound" : "Default ringtone");
      uris.add(defaultUri);
    }
    if (showSilent) {
      labels.add("None");
      uris.add(null);
    }
    RingtoneManager rm = new RingtoneManager(c);
    if (type != -1) rm.setType(type);
    try {
      Cursor cur = rm.getCursor();
      for (int i = 0; cur != null && cur.moveToPosition(i); i++) {
        labels.add(cur.getString(RingtoneManager.TITLE_COLUMN_INDEX));
        uris.add(rm.getRingtoneUri(i));
      }
    } catch (RuntimeException e) {
      android.util.Log.w("RingtonePicker", "Unable to list the sounds", e);
    }
    // the existing pick: the default sound, silence, or one of the sounds
    int checked = -1;
    for (int i = 0; i < uris.size(); i++) {
      Uri u = uris.get(i);
      if (existing == null ? u == null && showSilent : existing.equals(u)) { checked = i; break; }
    }
    final int[] pick = {checked};
    final boolean[] answered = {false};
    final java.util.function.BiConsumer<Integer, Uri> done = (code, uri) -> {
      if (answered[0]) return;
      answered[0] = true;
      if (from == null || requestCode < 0) return;
      Intent data = null;
      if (code == Activity.RESULT_OK) data = new Intent().putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, uri);
      final Intent d = data;
      new Handler(Looper.getMainLooper()).post(() -> android.app.ActivityHooks.result(from, requestCode, code, d));
    };
    Context dc = new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    new AlertDialog.Builder(dc)
        .setTitle(title)
        .setSingleChoiceItems(labels.toArray(new CharSequence[0]), checked, (d, which) -> pick[0] = which)
        .setPositiveButton(android.R.string.ok, (d, w) -> {
          if (pick[0] < 0) done.accept(Activity.RESULT_CANCELED, null);
          else done.accept(Activity.RESULT_OK, uris.get(pick[0]));
        })
        .setNegativeButton(android.R.string.cancel, (d, w) -> done.accept(Activity.RESULT_CANCELED, null))
        .setOnCancelListener(d -> done.accept(Activity.RESULT_CANCELED, null))
        .show();
  }
}

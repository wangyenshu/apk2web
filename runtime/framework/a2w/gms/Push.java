package a2w.gms;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.util.Log;

/**
 * Push registration (GCM, Firebase Cloud Messaging), as microG's PushRegisterService answers it without a device
 * check-in: SERVICE_NOT_AVAILABLE (the app's getToken task fails with that IOException, and the client retries
 * later). The requests come as messages to the messenger bound with com.google.android.c2dm.intent.REGISTER (what
 * 1: register; 2: acknowledge; others: "unsupported"), or as intents (startService with REGISTER or UNREGISTER, or
 * the broadcast com.google.iid.TOKEN_REQUEST): the answer then is a REGISTRATION intent with the request's id, to
 * the request's messenger (google.messenger) or broadcast to the app.
 */
final class Push {
  private Push() {}
  static final String ERROR = "SERVICE_NOT_AVAILABLE";
  private static Messenger messenger;

  static synchronized IBinder messenger() {
    if (messenger == null) {
      messenger = new Messenger(new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message msg) { Gms.asGms(() -> onMessage(msg)); }
      });
    }
    return messenger.getBinder();
  }

  static void onMessage(Message msg) {
    Messenger replyTo = msg.replyTo;
    if (replyTo == null) { Log.w(Gms.TAG, "push: replyTo is null"); return; }
    Bundle data = msg.getData();
    String pkg = data.getString("pkg");
    Log.i(Gms.TAG, "push: request " + msg.what + " for " + pkg + ": " + ERROR);
    Message r = Message.obtain();
    r.what = msg.what;
    r.arg1 = msg.arg1;
    Bundle b = new Bundle();
    if (msg.what == 0 && msg.obj instanceof Intent) {
      Intent out = new Intent(Gms.C2DM_REGISTRATION);
      out.putExtra("error", ERROR);
      r.obj = out;
    } else if (msg.what == 1) {
      Bundle err = new Bundle();
      err.putString("error", ERROR);
      b.putBundle("data", err);
    } else if (msg.what == 2) {
      return;   // an acknowledgement
    } else {
      b.putBoolean("unsupported", true);
    }
    r.setData(b);
    try { replyTo.send(r); } catch (RemoteException e) { Log.w(Gms.TAG, "push: reply failed", e); }
  }

  /** a registration intent: the answer goes to its messenger, else as a broadcast to the app */
  static void onIntent(Context c, Intent in) {
    String id = requestId(in);
    Intent out = new Intent(Gms.C2DM_REGISTRATION);
    out.putExtra("error", id != null ? "|ID|" + id + "|" + ERROR : ERROR);
    Log.i(Gms.TAG, "push: " + in.getAction() + ": " + ERROR);
    Messenger m = null;
    try { m = in.getParcelableExtra("google.messenger"); } catch (RuntimeException e) { m = null; }
    Messenger to = m;
    Gms.post(() -> {
      if (to != null) {
        Message r = Message.obtain();
        r.obj = out;
        try { to.send(r); return; } catch (RemoteException e) { Log.w(Gms.TAG, "push: reply failed", e); }
      }
      out.setPackage(c.getPackageName());
      c.sendBroadcast(out);
    });
  }
  /** the request id in the kid extra ("|ID|<id>|") */
  static String requestId(Intent in) {
    String kid = in.getStringExtra("kid");
    if (kid == null || !kid.startsWith("|")) return null;
    String[] p = kid.split("\\|");
    return p.length >= 3 && "ID".equals(p[1]) ? p[2] : null;
  }
}

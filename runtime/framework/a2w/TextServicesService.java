package a2w;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.provider.Settings;
import android.service.textservice.SpellCheckerService;
import android.text.TextUtils;
import android.util.Log;
import android.view.textservice.SpellCheckerInfo;
import android.view.textservice.SpellCheckerSubtype;
import com.android.internal.textservice.ISpellCheckerService;
import com.android.internal.textservice.ISpellCheckerServiceCallback;
import com.android.internal.textservice.ISpellCheckerSession;
import com.android.internal.textservice.ISpellCheckerSessionListener;
import com.android.internal.textservice.ITextServicesManager;
import com.android.internal.textservice.ITextServicesSessionListener;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * (not API) The text services (AOSP's TextServicesManagerService) for the app: its spell checkers are the app's
 * SpellCheckerServices (BIND_TEXT_SERVICE, their android.view.textservice.scs metadata). The current one is the one
 * Settings names (selected_spell_checker, as on a device; there is no system spell checker to fall back on), with
 * its subtype as AOSP picks it; sessions bind the spell checker's service once for all its sessions and unbind it
 * when the last one finishes.
 */
public final class TextServicesService extends ITextServicesManager.Stub {
  private static final String TAG = "TextServicesService";
  private static final String SELECTED = "selected_spell_checker", SELECTED_SUBTYPE = "selected_spell_checker_subtype",
      ENABLED = "spell_checker_enabled";
  private static TextServicesService sInstance;
  public static synchronized TextServicesService get() {
    if (sInstance == null) sInstance = new TextServicesService();
    return sInstance;
  }
  private TextServicesService() {}

  /** a spell checker's binding and its sessions' listeners */
  private static final class BindGroup {
    final SpellCheckerInfo info;
    ServiceConnection conn;
    ISpellCheckerService service;
    final ArrayList<Request> pending = new ArrayList<>();
    final ArrayList<ISpellCheckerSessionListener> listeners = new ArrayList<>();
    BindGroup(SpellCheckerInfo info) { this.info = info; }
  }
  private static final class Request {
    final String locale; final ITextServicesSessionListener tsListener; final ISpellCheckerSessionListener scListener;
    final Bundle bundle; final int attrs;
    Request(String locale, ITextServicesSessionListener tsListener, ISpellCheckerSessionListener scListener, Bundle bundle, int attrs) {
      this.locale = locale; this.tsListener = tsListener; this.scListener = scListener; this.bundle = bundle; this.attrs = attrs;
    }
  }
  private final LinkedHashMap<String, BindGroup> mGroups = new LinkedHashMap<>();

  private static Context ctx() { return ActivityThread.baseContext(); }

  /** the app's spell checkers by id */
  private static LinkedHashMap<String, SpellCheckerInfo> spellCheckers() {
    LinkedHashMap<String, SpellCheckerInfo> out = new LinkedHashMap<>();
    Context c = ctx();
    for (ResolveInfo ri : c.getPackageManager().queryIntentServices(new Intent(SpellCheckerService.SERVICE_INTERFACE).setPackage(c.getPackageName()),
        PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo == null) continue;
      if (!android.Manifest.permission.BIND_TEXT_SERVICE.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Skipping text service " + new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name)
            + ": it does not require the permission " + android.Manifest.permission.BIND_TEXT_SERVICE);
        continue;
      }
      try {
        SpellCheckerInfo sci = new SpellCheckerInfo(c, ri);
        if (sci.getSubtypeCount() <= 0) {
          Log.w(TAG, "Skipping text service " + sci.getComponent() + ": it does not contain subtypes.");
          continue;
        }
        out.put(sci.getId(), sci);
      } catch (org.xmlpull.v1.XmlPullParserException | java.io.IOException | RuntimeException e) {
        Log.w(TAG, "Unable to load the spell checker " + ri.serviceInfo.name, e);
      }
    }
    return out;
  }
  private static SpellCheckerInfo current() {
    String id = Settings.Secure.getString(ctx().getContentResolver(), SELECTED);
    return TextUtils.isEmpty(id) ? null : spellCheckers().get(id);
  }

  @Override public SpellCheckerInfo getCurrentSpellChecker(int userId, String locale) { return current(); }

  @Override public SpellCheckerSubtype getCurrentSpellCheckerSubtype(int userId, boolean allowImplicitlySelectedSubtype) {
    int subtypeHashCode = Settings.Secure.getInt(ctx().getContentResolver(), SELECTED_SUBTYPE, SpellCheckerSubtype.SUBTYPE_ID_NONE);
    SpellCheckerInfo sci = current();
    Locale systemLocale = ctx().getResources().getConfiguration().locale;
    if (sci == null || sci.getSubtypeCount() == 0) return null;
    if (subtypeHashCode == SpellCheckerSubtype.SUBTYPE_ID_NONE && !allowImplicitlySelectedSubtype) return null;
    int numSubtypes = sci.getSubtypeCount();
    if (subtypeHashCode != 0) {
      for (int i = 0; i < numSubtypes; ++i) {
        SpellCheckerSubtype scs = sci.getSubtypeAt(i);
        if (scs.hashCode() == subtypeHashCode) return scs;
      }
      return null;
    }
    // "auto": the system locale's subtype, else the first of its language
    if (systemLocale == null) return null;
    SpellCheckerSubtype firstLanguageMatchingSubtype = null;
    for (int i = 0; i < numSubtypes; ++i) {
      SpellCheckerSubtype scs = sci.getSubtypeAt(i);
      Locale scsLocale = scs.getLocaleObject();
      if (Objects.equals(scsLocale, systemLocale)) return scs;
      if (firstLanguageMatchingSubtype == null && scsLocale != null && TextUtils.equals(systemLocale.getLanguage(), scsLocale.getLanguage())) {
        firstLanguageMatchingSubtype = scs;
      }
    }
    return firstLanguageMatchingSubtype;
  }

  @Override public boolean isSpellCheckerEnabled(int userId) {
    return Settings.Secure.getInt(ctx().getContentResolver(), ENABLED, 1) != 0;
  }

  @Override public SpellCheckerInfo[] getEnabledSpellCheckers(int userId) {
    return spellCheckers().values().toArray(new SpellCheckerInfo[0]);
  }

  @Override public void getSpellCheckerService(int userId, String sciId, String locale, ITextServicesSessionListener tsListener,
      ISpellCheckerSessionListener scListener, Bundle bundle, int supportedAttributes) {
    if (TextUtils.isEmpty(sciId) || tsListener == null || scListener == null) {
      Log.e(TAG, "getSpellCheckerService: Invalid input.");
      return;
    }
    SpellCheckerInfo sci = spellCheckers().get(sciId);
    if (sci == null) return;
    BindGroup g;
    synchronized (this) {
      g = mGroups.get(sciId);
      if (g == null) {
        g = new BindGroup(sci);
        mGroups.put(sciId, g);
        bind(g);
      }
      g.listeners.add(scListener);
      Request r = new Request(locale, tsListener, scListener, bundle, supportedAttributes);
      if (g.service == null) {
        g.pending.add(r);
        return;
      }
    }
    request(g, new Request(locale, tsListener, scListener, bundle, supportedAttributes));
  }

  private void bind(BindGroup g) {
    g.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        ArrayList<Request> pending;
        synchronized (TextServicesService.this) {
          if (mGroups.get(g.info.getId()) != g) return;
          g.service = ISpellCheckerService.Stub.asInterface(binder);
          pending = new ArrayList<>(g.pending);
          g.pending.clear();
        }
        for (Request r : pending) request(g, r);
      }
      @Override public void onServiceDisconnected(ComponentName name) {
        synchronized (TextServicesService.this) { g.service = null; }
      }
    };
    ActivityThread.bindService(ctx(), new Intent(SpellCheckerService.SERVICE_INTERFACE).setComponent(g.info.getComponent()), g.conn);
  }

  private static void request(BindGroup g, Request r) {
    try {
      g.service.getISpellCheckerSession(r.locale, r.scListener, r.bundle, r.attrs, new ISpellCheckerServiceCallback.Stub() {
        @Override public void onSessionCreated(ISpellCheckerSession newSession) {
          try { r.tsListener.onServiceConnected(newSession); } catch (RemoteException e) { Log.w(TAG, "session", e); }
        }
      });
    } catch (RemoteException | RuntimeException e) {
      Log.w(TAG, "getISpellCheckerSession failed", e);
    }
  }

  @Override public void finishSpellCheckerService(int userId, ISpellCheckerSessionListener listener) {
    ArrayList<BindGroup> drop = new ArrayList<>();
    synchronized (this) {
      for (BindGroup g : mGroups.values()) {
        g.listeners.removeIf(l -> l.asBinder() == listener.asBinder());
        g.pending.removeIf(r -> r.scListener.asBinder() == listener.asBinder());
        if (g.listeners.isEmpty()) drop.add(g);
      }
      for (BindGroup g : drop) mGroups.remove(g.info.getId());
    }
    for (BindGroup g : drop) if (g.conn != null) ActivityThread.unbindService(g.conn);
  }

  /** (runtime) the spell checker services bound, for the checks */
  public synchronized List<String> boundIds() { return new ArrayList<>(mGroups.keySet()); }
}

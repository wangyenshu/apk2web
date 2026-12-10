package a2w;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.service.controls.Control;
import android.service.controls.ControlsProviderService;
import android.service.controls.IControlsActionCallback;
import android.service.controls.IControlsProvider;
import android.service.controls.IControlsSubscriber;
import android.service.controls.IControlsSubscription;
import android.service.controls.actions.BooleanAction;
import android.service.controls.actions.CommandAction;
import android.service.controls.actions.ControlAction;
import android.service.controls.actions.ControlActionWrapper;
import android.service.controls.actions.FloatAction;
import android.service.controls.actions.ModeAction;
import android.service.controls.templates.ControlTemplate;
import android.service.controls.templates.RangeTemplate;
import android.service.controls.templates.StatelessTemplate;
import android.service.controls.templates.TemperatureControlTemplate;
import android.service.controls.templates.ToggleRangeTemplate;
import android.service.controls.templates.ToggleTemplate;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;

/**
 * (not API) SystemUI's device controls for the app: the providers (the app's ControlsProviderServices that require
 * BIND_CONTROLS), the favorites the user picked (kept in /data/system_ce/0/controls), the "Add to device controls"
 * prompt for {@link ControlsProviderService#requestAddControl}, and the controls panel (SystemUI's ControlsActivity):
 * the favorites with their live state from the provider's publisher, taps and slider moves sent as actions, the
 * provider's challenges (PIN, passphrase, confirmation) asked and the action sent again with the answer, and an
 * editor listing the provider's controls to pick favorites from. A provider that names a panel activity
 * (META_DATA_PANEL_ACTIVITY) has it started for the panel instead.
 */
public final class ControlsService {
  private static final String TAG = "ControlsService";
  private static final String PANEL = "com.android.systemui/com.android.systemui.controls.ui.ControlsActivity";
  /** as many controls as SystemUI asks a publisher for */
  private static final long MAX_CONTROLS_REQUEST = 100000L;
  private ControlsService() {}

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static Handler main() { return new Handler(Looper.getMainLooper()); }

  // ---------------------------------------------------------------- providers and favorites

  /** the app's controls providers (SystemUI lists the services that require BIND_CONTROLS) */
  public static List<ComponentName> providers() {
    ArrayList<ComponentName> out = new ArrayList<>();
    PackageManager pm = ctx().getPackageManager();
    for (ResolveInfo ri : pm.queryIntentServices(new Intent(ControlsProviderService.SERVICE_CONTROLS).setPackage(ctx().getPackageName()), 0)) {
      if (!android.Manifest.permission.BIND_CONTROLS.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Skipping controls provider " + ri.serviceInfo.name + ": it does not require " + android.Manifest.permission.BIND_CONTROLS);
        continue;
      }
      out.add(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name));
    }
    return out;
  }

  /** a favorite: what SystemUI keeps of a control (its ControlInfo) */
  static final class Favorite {
    final ComponentName component;
    final String id;
    CharSequence title, subtitle, structure;
    int deviceType;
    Favorite(ComponentName component, String id) { this.component = component; this.id = id; }
  }
  private static final ArrayList<Favorite> sFavorites = new ArrayList<>();
  private static boolean sLoaded;

  private static synchronized List<Favorite> favorites() {
    if (!sLoaded) { sLoaded = true; load(); }
    return sFavorites;
  }
  private static synchronized Favorite favorite(ComponentName c, String id) {
    for (Favorite f : favorites()) if (f.component.equals(c) && f.id.equals(id)) return f;
    return null;
  }
  /** (runtime) the favorite control ids of a provider, in order */
  public static synchronized List<String> favoriteIds(ComponentName c) {
    ArrayList<String> out = new ArrayList<>();
    for (Favorite f : favorites()) if (f.component.equals(c)) out.add(f.id);
    return out;
  }
  private static synchronized void addFavorite(ComponentName c, Control control) {
    Favorite f = favorite(c, control.getControlId());
    if (f == null) { f = new Favorite(c, control.getControlId()); sFavorites.add(f); }
    f.title = control.getTitle();
    f.subtitle = control.getSubtitle();
    f.structure = control.getStructure();
    f.deviceType = control.getDeviceType();
    save();
  }
  private static synchronized void setFavorites(ComponentName c, List<Control> picked) {
    sFavorites.removeIf(f -> f.component.equals(c) && picked.stream().noneMatch(p -> p.getControlId().equals(f.id)));
    for (Control p : picked) addFavorite(c, p);
    save();
  }

  private static File file() { return new File(new File(android.os.Environment.getDataDirectory(), "system_ce/0/controls"), "favorites"); }
  private static void load() {
    File f = file();
    if (!f.exists()) return;
    Parcel p = Parcel.obtain();
    try (FileInputStream in = new FileInputStream(f)) {
      byte[] b = in.readAllBytes();
      p.unmarshall(b, 0, b.length);
      p.setDataPosition(0);
      if (p.readInt() != 1) return;
      int n = p.readInt();
      for (int i = 0; i < n; i++) {
        Favorite fav = new Favorite(ComponentName.unflattenFromString(p.readString()), p.readString());
        fav.title = p.readCharSequence();
        fav.subtitle = p.readCharSequence();
        fav.structure = p.readCharSequence();
        fav.deviceType = p.readInt();
        sFavorites.add(fav);
      }
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "Unable to read the controls favorites", e);
    } finally {
      p.recycle();
    }
  }
  private static void save() {
    Parcel p = Parcel.obtain();
    try {
      p.writeInt(1);
      p.writeInt(sFavorites.size());
      for (Favorite f : sFavorites) {
        p.writeString(f.component.flattenToString());
        p.writeString(f.id);
        p.writeCharSequence(f.title);
        p.writeCharSequence(f.subtitle);
        p.writeCharSequence(f.structure);
        p.writeInt(f.deviceType);
      }
      File f = file();
      File dir = f.getParentFile();
      if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
      try (FileOutputStream out = new FileOutputStream(f)) { out.write(p.marshall()); }
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "Unable to write the controls favorites", e);
    } finally {
      p.recycle();
    }
  }

  // ---------------------------------------------------------------- binding a provider (ControlsProviderLifecycleManager)

  /** a bound provider: its binder, the token its callbacks carry, its subscriptions */
  static final class Provider {
    final ComponentName component;
    final IBinder token = new Binder();
    IControlsProvider binder;
    ServiceConnection conn;
    final ArrayList<Consumer<IControlsProvider>> pending = new ArrayList<>();
    final ArrayList<IControlsSubscription> subscriptions = new ArrayList<>();
    Provider(ComponentName component) { this.component = component; }

    /** runs once bound */
    void with(Consumer<IControlsProvider> r) {
      if (binder != null) { r.accept(binder); return; }
      pending.add(r);
      if (conn != null) return;
      conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder b) {
          binder = IControlsProvider.Stub.asInterface(b);
          ArrayList<Consumer<IControlsProvider>> run = new ArrayList<>(pending);
          pending.clear();
          for (Consumer<IControlsProvider> p : run) p.accept(binder);
        }
        @Override public void onServiceDisconnected(ComponentName name) { binder = null; }
      };
      Bundle bundle = new Bundle();
      bundle.putBinder(ControlsProviderService.CALLBACK_TOKEN, token);
      Intent intent = new Intent(ControlsProviderService.SERVICE_CONTROLS).setComponent(component)
          .putExtra(ControlsProviderService.CALLBACK_BUNDLE, bundle);
      Binder.a2w$asSystem(() -> ActivityThread.bindService(ctx(), intent, conn));
    }
    void unbind() {
      for (IControlsSubscription s : subscriptions) {
        try { s.cancel(); } catch (RemoteException | RuntimeException ignored) { }
      }
      subscriptions.clear();
      if (conn != null) ActivityThread.unbindService(conn);
      conn = null;
      binder = null;
      pending.clear();
    }
  }

  /** what a subscription delivers, on the main thread */
  interface Listener {
    void onNext(Control control);
    default void onDone(String error) {}
  }

  /** a subscriber for the provider's publisher: everything it sends, asking for as many as SystemUI does */
  private static IControlsSubscriber subscriber(final Provider p, final Listener l) {
    return new IControlsSubscriber.Stub() {
      @Override public void onSubscribe(IBinder token, IControlsSubscription subscription) {
        p.subscriptions.add(subscription);
        try { subscription.request(MAX_CONTROLS_REQUEST); } catch (RemoteException e) { Log.w(TAG, "request", e); }
      }
      @Override public void onNext(IBinder token, Control control) { main().post(() -> l.onNext(control)); }
      @Override public void onError(IBinder token, String s) {
        Log.e(TAG, "Controls provider " + p.component.flattenToShortString() + " failed: " + s);
        main().post(() -> l.onDone(s));
      }
      @Override public void onComplete(IBinder token) { main().post(() -> l.onDone(null)); }
    };
  }

  /** all the provider's controls (for the editor) */
  static void loadAll(Provider p, Listener l) {
    p.with(b -> {
      try { b.load(subscriber(p, l)); } catch (RemoteException e) { l.onDone(e.toString()); }
    });
  }
  /** the live state of these controls */
  static void subscribe(Provider p, List<String> ids, Listener l) {
    p.with(b -> {
      try { b.subscribe(ids, subscriber(p, l)); } catch (RemoteException e) { l.onDone(e.toString()); }
    });
  }
  /** sends an action; the response comes back on the main thread */
  static void action(Provider p, String controlId, ControlAction action, Consumer<Integer> response) {
    p.with(b -> {
      try {
        b.action(controlId, new ControlActionWrapper(action), new IControlsActionCallback.Stub() {
          @Override public void accept(IBinder token, String id, int r) { main().post(() -> response.accept(r)); }
        });
      } catch (RemoteException e) {
        Log.w(TAG, "action", e);
      }
    });
  }

  // ---------------------------------------------------------------- requestAddControl: ControlsRequestReceiver and its dialog

  /** the broadcast ControlsProviderService.requestAddControl sends SystemUI */
  public static boolean isAddRequest(Intent intent) {
    if (!ControlsProviderService.ACTION_ADD_CONTROL.equals(intent.getAction())) return false;
    String pkg = ctx().getResources().getString(Values.frameworkId("string/config_controlsPackage"));
    return pkg.equals(intent.getPackage());
  }

  /** "Add to device controls": for a provider of the app in the foreground, a control not already a favorite */
  public static void requestAdd(Intent intent) {
    final ComponentName component = intent.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName.class);
    final Control control = intent.getParcelableExtra(ControlsProviderService.EXTRA_CONTROL, Control.class);
    if (component == null || control == null) return;
    final Activity top = ActivityThread.top();
    if (top == null || top.mStopped || top.isFinishing() || !component.getPackageName().equals(ctx().getPackageName())) {
      Log.w(TAG, "Not asking to add a control: " + component.getPackageName() + " is not in the foreground");
      return;
    }
    if (!providers().contains(component)) {
      Log.w(TAG, "Not asking to add a control: " + component.flattenToShortString() + " is not a controls provider");
      return;
    }
    if (favorite(component, control.getControlId()) != null) {
      Log.i(TAG, "Not asking to add a control: " + control.getControlId() + " is already a favorite");
      return;
    }
    main().post(() -> {
      Context c = dialogContext(top);
      PackageManager pm = c.getPackageManager();
      CharSequence label = ctx().getApplicationInfo().loadLabel(pm);
      LinearLayout box = box(c);
      box.addView(text(c, control.getTitle(), 18));
      if (control.getSubtitle() != null && control.getSubtitle().length() > 0) box.addView(text(c, control.getSubtitle(), 14));
      new AlertDialog.Builder(c)
          .setTitle("Add to device controls")
          .setMessage("Suggested by " + label)
          .setView(box)
          .setPositiveButton("Add", (d, w) -> addFavorite(component, control))
          .setNegativeButton(android.R.string.cancel, null)
          .show();
    });
  }

  // ---------------------------------------------------------------- the panel (SystemUI's ControlsActivity)

  public static boolean isPanelRequest(Intent intent) {
    ComponentName c = intent.getComponent();
    return c != null && c.equals(ComponentName.unflattenFromString(PANEL));
  }

  /** the favorites and their state; or the provider's panel activity */
  public static void showPanel(Activity from, Intent intent) {
    List<ComponentName> providers = providers();
    for (ComponentName c : providers) {
      ComponentName panel = panelActivity(c);
      if (panel != null) {
        Intent i = new Intent().setComponent(panel).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(ControlsProviderService.EXTRA_LOCKSCREEN_ALLOW_TRIVIAL_CONTROLS, false)
            .putExtra(ControlsProviderService.EXTRA_CONTROLS_SURFACE, ControlsProviderService.CONTROLS_SURFACE_ACTIVITY_PANEL);
        ctx().startActivity(i);
        return;
      }
    }
    main().post(() -> new Panel(from != null ? from : ActivityThread.top(), providers).show());
  }

  /** the provider's META_DATA_PANEL_ACTIVITY, when it names an activity of the app */
  private static ComponentName panelActivity(ComponentName provider) {
    try {
      android.content.pm.ServiceInfo si = ctx().getPackageManager().getServiceInfo(provider, PackageManager.GET_META_DATA);
      String name = si.metaData == null ? null : si.metaData.getString(ControlsProviderService.META_DATA_PANEL_ACTIVITY);
      if (name == null) return null;
      ComponentName cn = ComponentName.unflattenFromString(name);
      if (cn == null || !cn.getPackageName().equals(provider.getPackageName())) return null;
      ctx().getPackageManager().getActivityInfo(cn, 0);
      return cn;
    } catch (PackageManager.NameNotFoundException e) {
      return null;
    }
  }

  private static Context dialogContext(Context c) {
    return new android.view.ContextThemeWrapper((c != null ? c : ctx()).getApplicationContext(),
        Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
  }
  private static LinearLayout box(Context c) {
    LinearLayout box = new LinearLayout(c);
    box.setOrientation(LinearLayout.VERTICAL);
    int pad = Math.round(24 * c.getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad / 2, pad, 0);
    return box;
  }
  private static TextView text(Context c, CharSequence s, int sp) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(sp);
    return t;
  }

  /** the open panel: a row per favorite, kept up to date by the providers' publishers */
  static final class Panel {
    final Context c;
    final List<ComponentName> providers;
    final LinkedHashMap<ComponentName, Provider> bound = new LinkedHashMap<>();
    final LinkedHashMap<String, Row> rows = new LinkedHashMap<>();
    AlertDialog dialog;
    LinearLayout list;

    Panel(Activity from, List<ComponentName> providers) {
      this.c = dialogContext(from);
      this.providers = providers;
    }
    Provider provider(ComponentName cn) {
      Provider p = bound.get(cn);
      if (p == null) { p = new Provider(cn); bound.put(cn, p); }
      return p;
    }

    void show() {
      ScrollView scroll = new ScrollView(c);
      list = box(c);
      scroll.addView(list);
      dialog = new AlertDialog.Builder(c)
          .setTitle("Device controls")
          .setView(scroll)
          .setPositiveButton("Done", null)
          .setNeutralButton("Edit controls", (d, w) -> edit())
          .setOnDismissListener(d -> close())
          .create();
      dialog.show();
      fill();
    }

    void fill() {
      list.removeAllViews();
      rows.clear();
      List<Favorite> favs;
      synchronized (ControlsService.class) { favs = new ArrayList<>(favorites()); }
      if (favs.isEmpty()) {
        list.addView(text(c, "No controls added yet", 16));
        return;
      }
      LinkedHashMap<ComponentName, List<String>> ids = new LinkedHashMap<>();
      for (Favorite f : favs) {
        if (!providers.contains(f.component)) continue;
        Row r = new Row(this, f);
        rows.put(key(f.component, f.id), r);
        list.addView(r.view);
        ids.computeIfAbsent(f.component, k -> new ArrayList<>()).add(f.id);
      }
      for (java.util.Map.Entry<ComponentName, List<String>> e : ids.entrySet()) {
        final ComponentName cn = e.getKey();
        subscribe(provider(cn), e.getValue(), control -> {
          Row r = rows.get(key(cn, control.getControlId()));
          if (r != null) r.update(control);
        });
      }
    }

    /** the editor: the providers' controls (loaded by bindings of its own: the panel's go when it closes), the
     *  favorites checked */
    void edit() {
      final Panel loader = new Panel(null, providers);
      final LinkedHashMap<String, Control> all = new LinkedHashMap<>();
      final int[] left = {providers.size()};
      if (left[0] == 0) return;
      for (final ComponentName cn : providers) {
        loadAll(loader.provider(cn), new Listener() {
          @Override public void onNext(Control control) { all.put(key(cn, control.getControlId()), control); }
          @Override public void onDone(String error) { if (--left[0] == 0) loader.picker(all); }
        });
      }
    }
    void picker(final LinkedHashMap<String, Control> all) {
      final String[] keys = all.keySet().toArray(new String[0]);
      CharSequence[] labels = new CharSequence[keys.length];
      final boolean[] checked = new boolean[keys.length];
      for (int i = 0; i < keys.length; i++) {
        Control ctl = all.get(keys[i]);
        labels[i] = ctl.getSubtitle() != null && ctl.getSubtitle().length() > 0 ? ctl.getTitle() + " (" + ctl.getSubtitle() + ")" : ctl.getTitle();
        checked[i] = favorite(component(keys[i]), ctl.getControlId()) != null;
      }
      new AlertDialog.Builder(c)
          .setTitle("Choose controls")
          .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
          .setPositiveButton("Save", (d, w) -> {
            for (ComponentName cn : providers) {
              ArrayList<Control> picked = new ArrayList<>();
              for (int i = 0; i < keys.length; i++) if (checked[i] && component(keys[i]).equals(cn)) picked.add(all.get(keys[i]));
              setFavorites(cn, picked);
            }
            closeProviders();
            new Panel(null, providers).show();
          })
          .setNegativeButton(android.R.string.cancel, (d, w) -> { closeProviders(); new Panel(null, providers).show(); })
          .show();
    }

    void close() { closeProviders(); }
    void closeProviders() {
      for (Provider p : bound.values()) p.unbind();
      bound.clear();
    }
  }

  private static String key(ComponentName c, String id) { return c.flattenToString() + "\u0000" + id; }
  private static ComponentName component(String key) { return ComponentName.unflattenFromString(key.substring(0, key.indexOf('\u0000'))); }

  /** a favorite's row: title, subtitle, status; a tap (or the slider) sends the template's action */
  static final class Row {
    final Panel panel;
    final Favorite fav;
    final LinearLayout view;
    final TextView title, subtitle, status;
    final SeekBar slider;
    Control control;
    boolean tracking;

    Row(Panel panel, Favorite fav) {
      this.panel = panel;
      this.fav = fav;
      Context c = panel.c;
      view = new LinearLayout(c);
      view.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(8 * c.getResources().getDisplayMetrics().density);
      view.setPadding(0, pad, 0, pad);
      title = text(c, fav.title, 16);
      subtitle = text(c, fav.subtitle, 13);
      status = text(c, "Loading…", 13);
      slider = new SeekBar(c);
      slider.setVisibility(View.GONE);
      slider.setMax(1000);
      view.addView(title);
      view.addView(subtitle);
      view.addView(status);
      view.addView(slider);
      view.setClickable(true);
      view.setOnClickListener(v -> tap());
      view.setOnLongClickListener(v -> { open(); return true; });
      slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
        @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {}
        @Override public void onStartTrackingTouch(SeekBar s) { tracking = true; }
        @Override public void onStopTrackingTouch(SeekBar s) {
          tracking = false;
          RangeTemplate r = range(control == null ? null : control.getControlTemplate());
          if (r == null) return;
          float v = r.getMinValue() + (r.getMaxValue() - r.getMinValue()) * s.getProgress() / 1000f;
          if (r.getStepValue() > 0) v = r.getMinValue() + Math.round((v - r.getMinValue()) / r.getStepValue()) * r.getStepValue();
          send(new FloatAction(r.getTemplateId(), Math.max(r.getMinValue(), Math.min(r.getMaxValue(), v))));
        }
      });
      view.setContentDescription(fav.title);
    }

    void update(Control ctl) {
      control = ctl;
      title.setText(ctl.getTitle());
      subtitle.setText(ctl.getSubtitle());
      fav.title = ctl.getTitle();
      fav.subtitle = ctl.getSubtitle();
      status.setText(statusText(ctl));
      RangeTemplate r = range(ctl.getControlTemplate());
      slider.setVisibility(r != null ? View.VISIBLE : View.GONE);
      if (r != null && !tracking && r.getMaxValue() > r.getMinValue()) {
        slider.setProgress(Math.round(1000 * (r.getCurrentValue() - r.getMinValue()) / (r.getMaxValue() - r.getMinValue())));
      }
    }

    /** a tap: ControlActionCoordinator's toggle or touch for the template */
    void tap() {
      if (control == null || control.getStatus() != Control.STATUS_OK) return;
      ControlTemplate t = control.getControlTemplate();
      if (t instanceof TemperatureControlTemplate) t = ((TemperatureControlTemplate) t).getTemplate();
      if (t instanceof ToggleTemplate) {
        send(new BooleanAction(t.getTemplateId(), !((ToggleTemplate) t).isChecked()));
      } else if (t instanceof ToggleRangeTemplate) {
        send(new BooleanAction(t.getTemplateId(), !((ToggleRangeTemplate) t).isChecked()));
      } else if (t instanceof StatelessTemplate) {
        send(new CommandAction(t.getTemplateId()));
      } else {
        open();
      }
    }
    /** a long press: the control's app intent */
    void open() {
      PendingIntent pi = control != null ? control.getAppIntent() : null;
      if (pi == null) return;
      try { pi.send(); } catch (PendingIntent.CanceledException e) { Log.w(TAG, "app intent", e); }
    }

    void send(ControlAction action) {
      Provider p = panel.provider(fav.component);
      action(p, fav.id, action, response -> respond(action, response));
    }
    /** the provider's answer: done, failed, or a challenge to ask and answer */
    void respond(ControlAction action, int response) {
      switch (response) {
        case ControlAction.RESPONSE_OK:
        case ControlAction.RESPONSE_UNKNOWN:
          break;
        case ControlAction.RESPONSE_FAIL:
          status.setText("Error, try again");
          break;
        case ControlAction.RESPONSE_CHALLENGE_ACK:
          new AlertDialog.Builder(panel.c)
              .setTitle(fav.title)
              .setMessage("Confirm change for " + fav.title)
              .setPositiveButton(android.R.string.ok, (d, w) -> send(withChallenge(action, "true")))
              .setNegativeButton(android.R.string.cancel, null)
              .show();
          break;
        case ControlAction.RESPONSE_CHALLENGE_PIN:
        case ControlAction.RESPONSE_CHALLENGE_PASSPHRASE: {
          final boolean pin = response == ControlAction.RESPONSE_CHALLENGE_PIN;
          final EditText input = new EditText(panel.c);
          input.setInputType(pin ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD
              : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
          input.setHint(pin ? "PIN" : "Password");
          LinearLayout box = box(panel.c);
          box.addView(input);
          new AlertDialog.Builder(panel.c)
              .setTitle("Enter " + (pin ? "PIN" : "password") + " for " + fav.title)
              .setView(box)
              .setPositiveButton(android.R.string.ok, (d, w) -> send(withChallenge(action, input.getText().toString())))
              .setNegativeButton(android.R.string.cancel, null)
              .show();
          break;
        }
        default:
          break;
      }
    }
  }

  /** the action again, with the challenge's answer */
  static ControlAction withChallenge(ControlAction a, String value) {
    if (a instanceof BooleanAction) return new BooleanAction(a.getTemplateId(), ((BooleanAction) a).getNewState(), value);
    if (a instanceof FloatAction) return new FloatAction(a.getTemplateId(), ((FloatAction) a).getNewValue(), value);
    if (a instanceof ModeAction) return new ModeAction(a.getTemplateId(), ((ModeAction) a).getNewMode(), value);
    if (a instanceof CommandAction) return new CommandAction(a.getTemplateId(), value);
    return a;
  }

  private static RangeTemplate range(ControlTemplate t) {
    if (t instanceof TemperatureControlTemplate) t = ((TemperatureControlTemplate) t).getTemplate();
    if (t instanceof RangeTemplate) return (RangeTemplate) t;
    if (t instanceof ToggleRangeTemplate) return ((ToggleRangeTemplate) t).getRange();
    return null;
  }

  /** what the tile shows under the title: the status, or the template's state */
  static CharSequence statusText(Control ctl) {
    switch (ctl.getStatus()) {
      case Control.STATUS_NOT_FOUND: return "Not found";
      case Control.STATUS_ERROR: return "Error";
      case Control.STATUS_DISABLED: return "Disabled";
      case Control.STATUS_UNKNOWN: return "Loading…";
      default: break;
    }
    if (ctl.getStatusText() != null && ctl.getStatusText().length() > 0) return ctl.getStatusText();
    ControlTemplate t = ctl.getControlTemplate();
    if (t instanceof TemperatureControlTemplate) t = ((TemperatureControlTemplate) t).getTemplate();
    if (t instanceof ToggleTemplate) return ((ToggleTemplate) t).isChecked() ? "On" : "Off";
    RangeTemplate r = range(t);
    if (r != null) {
      try {
        return String.format(java.util.Locale.getDefault(), r.getFormatString().toString(), r.getCurrentValue());
      } catch (RuntimeException e) {
        return String.valueOf(r.getCurrentValue());
      }
    }
    return "";
  }
}

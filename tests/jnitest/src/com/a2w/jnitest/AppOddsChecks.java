package com.a2w.jnitest;

import android.app.AutomaticZenRule;
import android.app.GameManager;
import android.app.GrammaticalInflectionManager;
import android.app.MediaRouteActionProvider;
import android.app.MediaRouteButton;
import android.app.StatusBarManager;
import android.app.WallpaperInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.ConsumerIrManager;
import android.hardware.DataSpace;
import android.hardware.SensorAdditionalInfo;
import android.media.MediaRouter;
import android.net.Uri;
import android.os.Parcel;
import java.util.List;

/** DataSpace, sensor info, consumer IR, zen rules, grammatical gender, games, tiles, wallpaper info, media route buttons. */
final class AppOddsChecks {
  private AppOddsChecks() {}

  static final String TITLE = "app odds: DataSpace, ConsumerIrManager, AutomaticZenRule, grammatical gender, GameManager, tiles, WallpaperInfo, MediaRouteButton";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok = true;
    try { ok &= values(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "app odds", e); b.append(" values=").append(e); ok = false; }
    try { ok &= managers(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "app odds", e); b.append(" managers=").append(e); ok = false; }
    try { ok &= wallpaper(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "app odds", e); b.append(" wallpaper=").append(e); ok = false; }
    try { ok &= routeButton(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "app odds", e); b.append(" route=").append(e); ok = false; }
    final boolean pass = ok;
    t.check(TITLE, pass, b.toString());
  }

  static boolean values(MainActivity t, StringBuilder b) {
    int srgb = DataSpace.pack(DataSpace.STANDARD_BT709, DataSpace.TRANSFER_SRGB, DataSpace.RANGE_FULL);
    boolean data = srgb == DataSpace.DATASPACE_SRGB && DataSpace.getStandard(DataSpace.DATASPACE_BT2020_PQ) == DataSpace.STANDARD_BT2020
        && DataSpace.getTransfer(DataSpace.DATASPACE_BT2020_PQ) == DataSpace.TRANSFER_ST2084 && DataSpace.getRange(DataSpace.DATASPACE_JFIF) == DataSpace.RANGE_FULL;
    boolean sensor = SensorAdditionalInfo.TYPE_INTERNAL_TEMPERATURE == 0x10001;
    ConsumerIrManager ir = t.getSystemService(ConsumerIrManager.class);
    ConsumerIrManager.CarrierFrequencyRange range = ir.new CarrierFrequencyRange(30000, 60000);
    boolean irOk = !ir.hasIrEmitter() && ir.getCarrierFrequencies() == null && range.getMinFrequency() == 30000 && range.getMaxFrequency() == 60000;
    ir.transmit(38000, new int[] {100, 200});
    AutomaticZenRule rule = new AutomaticZenRule("focus", new ComponentName(t, MainActivity.class), null, Uri.parse("condition://a2w/focus"),
        new android.service.notification.ZenPolicy.Builder().allowAlarms(true).build(), android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY, true);
    Parcel p = Parcel.obtain();
    rule.writeToParcel(p, 0);
    p.setDataPosition(0);
    AutomaticZenRule back = new AutomaticZenRule(p);
    p.recycle();
    AutomaticZenRule built = new AutomaticZenRule.Builder("bedtime", Uri.parse("condition://a2w/bed")).setType(AutomaticZenRule.TYPE_BEDTIME)
        .setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS).build();
    boolean zen = "focus".equals(back.getName()) && back.isEnabled() && rule.equals(back) && back.getZenPolicy() != null
        && back.getInterruptionFilter() == android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
        && built.getType() == AutomaticZenRule.TYPE_BEDTIME && "bedtime".equals(built.getName());
    b.append(data && sensor && irOk && zen ? " values" : " values?" + data + sensor + irOk + zen);
    return data && sensor && irOk && zen;
  }

  static boolean managers(MainActivity t, StringBuilder b) {
    GrammaticalInflectionManager gim = t.getSystemService(GrammaticalInflectionManager.class);
    boolean badGender = false;
    try { gim.setRequestedApplicationGrammaticalGender(9); } catch (IllegalArgumentException e) { badGender = true; }
    // (the same gender: no configuration change)
    gim.setRequestedApplicationGrammaticalGender(gim.getApplicationGrammaticalGender());
    boolean gender = badGender && gim.getApplicationGrammaticalGender() == android.content.res.Configuration.GRAMMATICAL_GENDER_NOT_SPECIFIED
        && gim.getSystemGrammaticalGender() == android.content.res.Configuration.GRAMMATICAL_GENDER_NOT_SPECIFIED;
    GameManager gm = t.getSystemService(GameManager.class);
    gm.setGameState(new android.app.GameState(false, android.app.GameState.MODE_CONTENT));
    boolean game = gm.getGameMode() == GameManager.GAME_MODE_UNSUPPORTED;
    StatusBarManager sbm = t.getSystemService(StatusBarManager.class);
    final int[] results = {-1, -1};
    android.graphics.drawable.Icon icon = android.graphics.drawable.Icon.createWithResource(t, android.R.drawable.ic_dialog_info);
    sbm.requestAddTileService(new ComponentName("com.example.other", "com.example.other.Tile"), "Tile", icon, Runnable::run, r -> results[0] = r);
    sbm.requestAddTileService(new ComponentName(t, TestJobService.class), "Tile", icon, Runnable::run, r -> results[1] = r);
    boolean tiles = results[0] == StatusBarManager.TILE_ADD_REQUEST_ERROR_MISMATCHED_PACKAGE && results[1] == StatusBarManager.TILE_ADD_REQUEST_ERROR_BAD_COMPONENT
        && !sbm.canLaunchCaptureContentActivityForNote(t);
    b.append(gender && game && tiles ? " managers" : " managers?" + gender + game + tiles + results[0] + "," + results[1]);
    return gender && game && tiles;
  }

  static boolean wallpaper(MainActivity t, StringBuilder b) throws Exception {
    PackageManager pm = t.getPackageManager();
    List<ResolveInfo> l = pm.queryIntentServices(new Intent(android.service.wallpaper.WallpaperService.SERVICE_INTERFACE).setPackage(t.getPackageName()),
        PackageManager.GET_META_DATA);
    if (l.isEmpty()) { b.append(" wallpaper?none"); return false; }
    WallpaperInfo wi = new WallpaperInfo(t, l.get(0));
    Parcel p = Parcel.obtain();
    wi.writeToParcel(p, 0);
    p.setDataPosition(0);
    WallpaperInfo back = WallpaperInfo.CREATOR.createFromParcel(p);
    p.recycle();
    boolean ok = wi.getComponent().equals(new ComponentName(t, TestWallpaperService.class)) && "a2w tests".equals(wi.loadAuthor(pm).toString())
        && wi.loadDescription(pm).toString().startsWith("A wallpaper") && "com.a2w.jnitest.MainActivity".equals(wi.getSettingsActivity())
        && wi.getShowMetadataInPreview() && wi.supportsMultipleDisplays() && t.getPackageName().equals(back.getPackageName())
        && "a2w tests".equals(back.loadAuthor(pm).toString());
    boolean bad = false;
    ResolveInfo none = new ResolveInfo();
    none.serviceInfo = new android.content.pm.ServiceInfo(l.get(0).serviceInfo);
    none.serviceInfo.metaData = null;
    try { new WallpaperInfo(t, none); } catch (org.xmlpull.v1.XmlPullParserException e) { bad = true; }
    b.append(ok && bad ? " wallpaper" : " wallpaper?" + ok + bad + "[" + wi.getSettingsActivity() + "]");
    return ok && bad;
  }

  static boolean routeButton(MainActivity t, StringBuilder b) {
    MediaRouteButton button = new MediaRouteButton(t);
    boolean types = button.getRouteTypes() == MediaRouter.ROUTE_TYPE_LIVE_AUDIO;
    button.setRouteTypes(MediaRouter.ROUTE_TYPE_USER);
    types &= button.getRouteTypes() == MediaRouter.ROUTE_TYPE_USER;
    button.setRouteTypes(MediaRouter.ROUTE_TYPE_LIVE_AUDIO);
    MediaRouteActionProvider provider = new MediaRouteActionProvider(t);
    provider.setRouteTypes(MediaRouter.ROUTE_TYPE_LIVE_AUDIO);
    android.view.View v = provider.onCreateActionView(null);
    boolean action = v instanceof MediaRouteButton && provider.overridesItemVisibility();
    // the button in a window: its click shows the route chooser (the default route is selected)
    ((android.view.ViewGroup) t.getWindow().getDecorView()).addView(button, new android.view.ViewGroup.LayoutParams(1, 1));
    button.performClick();
    t.getFragmentManager().executePendingTransactions();
    android.app.Fragment f = t.getFragmentManager().findFragmentByTag("android.app.MediaRouteButton:MediaRouteChooserDialogFragment");
    // (the dialog shows while the activity is started; another activity may be over it now)
    android.app.Dialog d = f instanceof android.app.DialogFragment ? ((android.app.DialogFragment) f).getDialog() : null;
    boolean chooser = d instanceof android.app.AlertDialog && f.isAdded();
    if (f instanceof android.app.DialogFragment) ((android.app.DialogFragment) f).dismiss();
    ((android.view.ViewGroup) t.getWindow().getDecorView()).removeView(button);
    b.append(types && action && chooser ? " route" : " route?" + types + action + chooser + "[" + (f == null ? "nofragment" : f.getClass().getSimpleName()) + "]");
    return types && action && chooser;
  }
}

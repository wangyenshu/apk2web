package com.a2w.jnitest;

import android.app.Activity;
import android.companion.AssociationInfo;
import android.companion.AssociationRequest;
import android.companion.BluetoothDeviceFilter;
import android.companion.BluetoothLeDeviceFilter;
import android.companion.CompanionDeviceManager;
import android.companion.CompanionDeviceService;
import android.companion.CompanionException;
import android.companion.DeviceNotAssociatedException;
import android.companion.WifiDeviceFilter;
import android.content.ContentValues;
import android.content.Intent;
import android.content.IntentSender;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteQueryBuilder;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.OutcomeReceiver;
import android.os.Parcel;
import android.os.Parcelable;
import android.view.View;
import android.view.inspector.InspectionCompanion;
import android.view.inspector.IntFlagMapping;
import android.view.inspector.PropertyMapper;
import android.view.inspector.PropertyReader;
import android.view.inspector.StaticInspectionCompanionProvider;
import android.view.inspector.WindowInspector;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Network service discovery in the page, the strict query builder, view inspection, companion device associations. */
@SuppressWarnings("deprecation")
final class NsdCompanionChecks {
  private NsdCompanionChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        DreamChecks.DONE.await(250, TimeUnit.SECONDS);   // after its dialogs
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "nsd companion", e);
        b.append(' ').append(e);
        pass = false;
      } finally {
        DONE.countDown();
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Service discovery, strict query builder, view inspection, companion associations", ok, b.toString()));
    }).start();
  }

  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static <T extends Parcelable> T copy(T in, Parcelable.Creator<T> c) {
    Parcel p = Parcel.obtain();
    in.writeToParcel(p, 0);
    p.setDataPosition(0);
    T out = c.createFromParcel(p);
    p.recycle();
    return out;
  }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    boolean ok = nsd(t, b);
    ok &= queryBuilder(b);
    ok &= inspector(t, b);
    ok &= companion(t, b);
    return ok;
  }

  // ---------------------------------------------------------------- NSD
  static boolean nsd(MainActivity t, StringBuilder b) throws Exception {
    final NsdManager nm = (NsdManager) t.getSystemService(android.content.Context.NSD_SERVICE);
    final BlockingQueue<String> ev = new LinkedBlockingQueue<>();
    NsdManager.DiscoveryListener disc = new NsdManager.DiscoveryListener() {
      @Override public void onStartDiscoveryFailed(String type, int err) { ev.add("startFailed:" + err); }
      @Override public void onStopDiscoveryFailed(String type, int err) { ev.add("stopFailed:" + err); }
      @Override public void onDiscoveryStarted(String type) { ev.add("started:" + type); }
      @Override public void onDiscoveryStopped(String type) { ev.add("stopped:" + type); }
      @Override public void onServiceFound(NsdServiceInfo i) { ev.add("found:" + i.getServiceName() + "|" + i.getServiceType()); }
      @Override public void onServiceLost(NsdServiceInfo i) { ev.add("lost:" + i.getServiceName()); }
    };
    nm.discoverServices("_jnitest._tcp", NsdManager.PROTOCOL_DNS_SD, disc);
    boolean started = "started:_jnitest._tcp".equals(ev.poll(3, TimeUnit.SECONDS));

    final BlockingQueue<String> reg = new LinkedBlockingQueue<>();
    class Reg implements NsdManager.RegistrationListener {
      @Override public void onRegistrationFailed(NsdServiceInfo i, int err) { reg.add("regFailed:" + err); }
      @Override public void onUnregistrationFailed(NsdServiceInfo i, int err) { reg.add("unregFailed:" + err); }
      @Override public void onServiceRegistered(NsdServiceInfo i) { reg.add("registered:" + i.getServiceName()); }
      @Override public void onServiceUnregistered(NsdServiceInfo i) { reg.add("unregistered:" + i.getServiceName()); }
    }
    NsdServiceInfo a = new NsdServiceInfo();
    a.setServiceName("Test printer");
    a.setServiceType("_jnitest._tcp");
    a.setPort(8123);
    a.setAttribute("path", "/queue");
    Reg ra = new Reg(), rb = new Reg();
    nm.registerService(a, NsdManager.PROTOCOL_DNS_SD, ra);
    String r1 = reg.poll(3, TimeUnit.SECONDS);
    NsdServiceInfo bInfo = new NsdServiceInfo();
    bInfo.setServiceName("Test printer");
    bInfo.setServiceType("_jnitest._tcp");
    bInfo.setPort(8124);
    nm.registerService(bInfo, NsdManager.PROTOCOL_DNS_SD, rb);
    String r2 = reg.poll(3, TimeUnit.SECONDS);
    boolean registered = "registered:Test printer".equals(r1) && "registered:Test printer (2)".equals(r2);
    String f1 = ev.poll(3, TimeUnit.SECONDS), f2 = ev.poll(3, TimeUnit.SECONDS);
    boolean found = "found:Test printer|_jnitest._tcp.".equals(f1) && "found:Test printer (2)|_jnitest._tcp.".equals(f2);
    b.append(" nsd:").append(started).append(registered).append(found);
    if (!registered || !found) b.append('[').append(r1).append(',').append(r2).append(',').append(f1).append(',').append(f2).append(']');

    // resolution: the loopback host, the port and the attributes
    final BlockingQueue<Object> res = new LinkedBlockingQueue<>();
    NsdServiceInfo q = new NsdServiceInfo();
    q.setServiceName("Test printer");
    q.setServiceType("_jnitest._tcp.");
    nm.resolveService(q, new NsdManager.ResolveListener() {
      @Override public void onResolveFailed(NsdServiceInfo i, int err) { res.add("failed:" + err); }
      @Override public void onServiceResolved(NsdServiceInfo i) { res.add(i); }
    });
    Object r = res.poll(3, TimeUnit.SECONDS);
    boolean resolved = r instanceof NsdServiceInfo && ((NsdServiceInfo) r).getPort() == 8123 && ((NsdServiceInfo) r).getHost() != null
        && ((NsdServiceInfo) r).getHost().isLoopbackAddress()
        && Arrays.equals("/queue".getBytes("UTF-8"), ((NsdServiceInfo) r).getAttributes().get("path"));
    NsdServiceInfo none = new NsdServiceInfo();
    none.setServiceName("Nobody");
    none.setServiceType("_jnitest._tcp");
    nm.resolveService(none, new NsdManager.ResolveListener() {
      @Override public void onResolveFailed(NsdServiceInfo i, int err) { res.add("failed:" + err); }
      @Override public void onServiceResolved(NsdServiceInfo i) { res.add(i); }
    });
    boolean unresolved = ("failed:" + NsdManager.FAILURE_INTERNAL_ERROR).equals(res.poll(3, TimeUnit.SECONDS));
    b.append(" resolve:").append(resolved).append(unresolved);
    if (!resolved) b.append('[').append(r).append(']');

    // unregistering: discovery loses it; stopping the discovery
    nm.unregisterService(ra);
    boolean unreg = "unregistered:Test printer".equals(reg.poll(3, TimeUnit.SECONDS));
    String lost = ev.poll(3, TimeUnit.SECONDS);
    nm.stopServiceDiscovery(disc);
    String stopped = ev.poll(3, TimeUnit.SECONDS);
    nm.unregisterService(rb);
    reg.poll(3, TimeUnit.SECONDS);
    boolean lostOk = "lost:Test printer".equals(lost) && "stopped:_jnitest._tcp".equals(stopped);
    b.append(" lost:").append(lostOk);
    if (!lostOk) b.append('[').append(lost).append(',').append(stopped).append(']');

    // bad arguments, the info's parcel
    boolean badPort = false;
    try {
      NsdServiceInfo bad = new NsdServiceInfo();
      bad.setServiceName("x");
      bad.setServiceType("_jnitest._tcp");
      nm.registerService(bad, NsdManager.PROTOCOL_DNS_SD, new Reg());
    } catch (IllegalArgumentException e) { badPort = true; }
    boolean badProtocol = false;
    try { nm.discoverServices("_jnitest._tcp", 7, disc); } catch (IllegalArgumentException e) { badProtocol = true; }
    NsdServiceInfo c = copy(a, NsdServiceInfo.CREATOR);
    boolean parcel = "Test printer".equals(c.getServiceName()) && c.getPort() == 8123 && c.getAttributes().containsKey("path")
        && c.toString().contains("Test printer");
    a.removeAttribute("path");
    parcel &= a.getAttributes().isEmpty();
    b.append(" nsdMisc:").append(badPort).append(badProtocol).append(parcel);
    return started && registered && found && resolved && unresolved && unreg && lostOk && badPort && badProtocol && parcel;
  }

  // ---------------------------------------------------------------- SQLiteQueryBuilder
  static boolean queryBuilder(StringBuilder b) {
    SQLiteDatabase db = SQLiteDatabase.create(null);
    db.execSQL("CREATE TABLE t (_id INTEGER PRIMARY KEY, name TEXT, secret TEXT)");
    db.execSQL("INSERT INTO t (name, secret) VALUES ('a', 's1'), ('b', 's2')");
    SQLiteQueryBuilder qb = new SQLiteQueryBuilder();
    qb.setTables("t");
    Map<String, String> map = new HashMap<>();
    map.put("_id", "_id");
    map.put("name", "name");
    qb.setProjectionMap(map);
    qb.setStrict(true);
    qb.setStrictColumns(true);
    qb.setStrictGrammar(true);
    boolean flags = qb.isStrict() && qb.isStrictColumns() && qb.isStrictGrammar();
    String sql = qb.buildQuery(new String[] {"name"}, "name = ?", null, null, null, null);
    boolean build = "SELECT name FROM t WHERE (name = ?)".equals(sql);
    Cursor cur = qb.query(db, new String[] {"name"}, "name = ?", new String[] {"b"}, null, null, null);
    boolean query = cur.getCount() == 1 && cur.moveToFirst() && "b".equals(cur.getString(0));
    cur.close();
    boolean badColumn = false;
    try { qb.query(db, new String[] {"secret"}, null, null, null, null, null); } catch (IllegalArgumentException e) { badColumn = true; }
    boolean badToken = false;
    try { qb.query(db, new String[] {"name"}, "secret = 's1'", null, null, null, null); } catch (IllegalArgumentException e) { badToken = true; }
    boolean badSyntax = false;
    try { qb.query(db, new String[] {"name"}, "name = 'a')", null, null, null, null).close(); } catch (SQLiteException | IllegalArgumentException e) { badSyntax = true; }
    List<Pattern> grey = Collections.singletonList(Pattern.compile("secret"));
    qb.setProjectionGreylist(grey);
    boolean greylist = qb.getProjectionGreylist() == grey;
    ContentValues v = new ContentValues();
    v.put("name", "c");
    int updated = qb.update(db, v, "name = ?", new String[] {"a"});
    int deleted = qb.delete(db, "name = ?", new String[] {"c"});
    db.close();
    boolean ok = flags && build && query && badColumn && badToken && badSyntax && greylist && updated == 1 && deleted == 1;
    b.append(" queryBuilder:").append(flags).append(build).append(query).append(badColumn).append(badToken).append(badSyntax)
        .append(greylist).append(updated).append(deleted);
    if (!build) b.append('[').append(sql).append(']');
    return ok;
  }

  // ---------------------------------------------------------------- view inspection
  static boolean inspector(MainActivity t, StringBuilder b) throws Exception {
    IntFlagMapping m = new IntFlagMapping();
    m.add(0x3, 0x1, "ONE");
    m.add(0x3, 0x2, "TWO");
    m.add(0x4, 0x4, "FOUR");
    Set<String> got = m.get(0x5);
    boolean flags = got.size() == 2 && got.contains("ONE") && got.contains("FOUR") && m.get(0).isEmpty();
    String mismatch = new PropertyReader.PropertyTypeMismatchException(3, "int", "boolean", "level").getMessage();
    String conflict = new PropertyMapper.PropertyConflictException("level", "int", "boolean").getMessage();
    boolean exceptions = mismatch != null && mismatch.contains("level") && conflict != null && conflict.contains("level");
    StaticInspectionCompanionProvider provider = new StaticInspectionCompanionProvider();
    InspectionCompanion<InspectedView> companion = provider.provide(InspectedView.class);
    boolean provided = companion instanceof InspectedView.InspectionCompanion && provider.provide(TextView.class) == null;
    final int[] read = {-1};
    if (companion != null) {
      final Map<String, Integer> ids = new HashMap<>();
      companion.mapProperties(new MapperStub(ids));
      companion.readProperties(new InspectedView(t), new ReaderStub(read));
    }
    final List<View>[] views = new List[1];
    AccessibilityServiceChecks.onMain(() -> views[0] = WindowInspector.getGlobalWindowViews());
    boolean windows = views[0] != null && views[0].contains(t.getWindow().getDecorView());
    b.append(" inspector:").append(flags).append(exceptions).append(provided).append(read[0] == 7).append(windows);
    return flags && exceptions && provided && read[0] == 7 && windows;
  }

  static final class MapperStub implements PropertyMapper {
    final Map<String, Integer> ids;
    MapperStub(Map<String, Integer> ids) { this.ids = ids; }
    int id(String n) { ids.put(n, ids.size() + 1); return ids.size(); }
    public int mapBoolean(String n, int a) { return id(n); }
    public int mapByte(String n, int a) { return id(n); }
    public int mapChar(String n, int a) { return id(n); }
    public int mapDouble(String n, int a) { return id(n); }
    public int mapFloat(String n, int a) { return id(n); }
    public int mapInt(String n, int a) { return id(n); }
    public int mapLong(String n, int a) { return id(n); }
    public int mapShort(String n, int a) { return id(n); }
    public int mapObject(String n, int a) { return id(n); }
    public int mapColor(String n, int a) { return id(n); }
    public int mapGravity(String n, int a) { return id(n); }
    public int mapIntEnum(String n, int a, java.util.function.IntFunction<String> f) { return id(n); }
    public int mapResourceId(String n, int a) { return id(n); }
    public int mapIntFlag(String n, int a, java.util.function.IntFunction<Set<String>> f) { return id(n); }
  }
  static final class ReaderStub implements PropertyReader {
    final int[] out;
    ReaderStub(int[] out) { this.out = out; }
    public void readBoolean(int id, boolean v) {}
    public void readByte(int id, byte v) {}
    public void readChar(int id, char v) {}
    public void readDouble(int id, double v) {}
    public void readFloat(int id, float v) {}
    public void readInt(int id, int v) { if (id == 1) out[0] = v; }
    public void readLong(int id, long v) {}
    public void readShort(int id, short v) {}
    public void readObject(int id, Object v) {}
    public void readColor(int id, int v) {}
    public void readColor(int id, long v) {}
    public void readColor(int id, android.graphics.Color v) {}
    public void readGravity(int id, int v) {}
    public void readIntEnum(int id, int v) {}
    public void readIntFlag(int id, int v) {}
    public void readResourceId(int id, int v) {}
  }

  // ---------------------------------------------------------------- companion devices
  static final class Cb extends CompanionDeviceManager.Callback {
    final BlockingQueue<Object> q = new LinkedBlockingQueue<>();
    @Override public void onAssociationPending(IntentSender s) { q.add(s); }
    @Override public void onAssociationCreated(AssociationInfo i) { q.add(i); }
    @Override public void onFailure(CharSequence error) { q.add("failure:" + error); }
  }

  static boolean companion(final MainActivity t, StringBuilder b) throws Exception {
    final CompanionDeviceManager cdm = (CompanionDeviceManager) t.getSystemService(android.content.Context.COMPANION_DEVICE_SERVICE);
    for (AssociationInfo old : cdm.getMyAssociations()) cdm.disassociate(old.getId());
    boolean feature = t.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_COMPANION_DEVICE_SETUP);

    // the filters and requests: builders and parcels
    BluetoothDeviceFilter bf = new BluetoothDeviceFilter.Builder().setNamePattern(Pattern.compile("Watch.*")).build();
    BluetoothLeDeviceFilter lf = new BluetoothLeDeviceFilter.Builder().setNamePattern(Pattern.compile("Band")).build();
    WifiDeviceFilter wf = new WifiDeviceFilter.Builder().setNamePattern(Pattern.compile("Cam")).build();
    // (equal only in their strings, where they have them: the patterns read back are new Pattern objects, and Pattern
    // has no equals)
    boolean filters = copy(bf, BluetoothDeviceFilter.CREATOR).toString().equals(bf.toString()) && bf.toString().contains("Watch.*")
        && copy(lf, BluetoothLeDeviceFilter.CREATOR).toString().contains("mNamePattern=Band") && copy(wf, WifiDeviceFilter.CREATOR) != null;
    AssociationRequest self = new AssociationRequest.Builder().setDisplayName("Test watch").setSelfManaged(true)
        .setDeviceProfile(AssociationRequest.DEVICE_PROFILE_WATCH).build();
    boolean request = copy(self, AssociationRequest.CREATOR).equals(self) && self.isSelfManaged()
        && AssociationRequest.DEVICE_PROFILE_WATCH.equals(self.getDeviceProfile());
    boolean noAssociation = false;
    try { cdm.hasNotificationAccess(new android.content.ComponentName(t, TestNotificationListener.class)); }
    catch (IllegalStateException e) { noAssociation = true; }
    b.append(" companionData:").append(feature).append(filters).append(request).append(noAssociation);

    // a self-managed association, approved
    Cb cb = new Cb();
    cdm.associate(self, AccessibilityServiceChecks.MAIN_EXECUTOR, cb);
    Object pending = cb.q.poll(3, TimeUnit.SECONDS);
    final int[] code = {-99};
    final Intent[] data = {null};
    final java.util.concurrent.CountDownLatch got = new java.util.concurrent.CountDownLatch(1);
    if (pending instanceof IntentSender) {
      AccessibilityServiceChecks.onMain(() -> t.startSenderForResult((IntentSender) pending, (c, d) -> { code[0] = c; data[0] = d; got.countDown(); }));
    }
    boolean dialog = ControlsChecks.waitText("Test watch?") && AppWidgetChecks.clickExact("Allow");
    Object created = cb.q.poll(3, TimeUnit.SECONDS);
    got.await(3, TimeUnit.SECONDS);
    AssociationInfo info = created instanceof AssociationInfo ? (AssociationInfo) created : null;
    AssociationInfo fromResult = data[0] == null ? null : (AssociationInfo) data[0].getParcelableExtra(CompanionDeviceManager.EXTRA_ASSOCIATION);
    boolean approved = info != null && "Test watch".contentEquals(info.getDisplayName()) && info.isSelfManaged() && info.getId() > 0
        && AssociationRequest.DEVICE_PROFILE_WATCH.equals(info.getDeviceProfile()) && code[0] == Activity.RESULT_OK
        && info.equals(fromResult) && cdm.getMyAssociations().contains(info) && cdm.getAssociations().isEmpty();
    b.append(" approve:").append(dialog).append(approved);
    if (!approved) b.append('[').append(created).append(',').append(code[0]).append(']');

    // rejected; canceled while looking for devices
    Cb cb2 = new Cb();
    cdm.associate(new AssociationRequest.Builder().setDisplayName("Other watch").setSelfManaged(true).build(), AccessibilityServiceChecks.MAIN_EXECUTOR, cb2);
    Object p2 = cb2.q.poll(3, TimeUnit.SECONDS);
    final int[] code2 = {-99};
    if (p2 instanceof IntentSender) AccessibilityServiceChecks.onMain(() -> t.startSenderForResult((IntentSender) p2, (c, d) -> code2[0] = c));
    boolean rejectDialog = ControlsChecks.waitText("Other watch?") && AppWidgetChecks.clickExact("Don’t allow");
    boolean rejected = "failure:user_rejected".equals(cb2.q.poll(3, TimeUnit.SECONDS));
    Thread.sleep(300);
    rejected &= code2[0] == CompanionDeviceManager.RESULT_USER_REJECTED;
    Cb cb3 = new Cb();
    cdm.associate(new AssociationRequest.Builder().addDeviceFilter(bf).setSingleDevice(true).build(), AccessibilityServiceChecks.MAIN_EXECUTOR, cb3);
    Object p3 = cb3.q.poll(3, TimeUnit.SECONDS);
    final int[] code3 = {-99};
    if (p3 instanceof IntentSender) AccessibilityServiceChecks.onMain(() -> t.startSenderForResult((IntentSender) p3, (c, d) -> code3[0] = c));
    boolean looking = ControlsChecks.waitText("Looking for devices");
    final IntentSender cancel = cdm.buildAssociationCancellationIntent();
    AccessibilityServiceChecks.onMain(() -> {
      try { t.startIntentSender(cancel, null, 0, 0, 0); } catch (IntentSender.SendIntentException e) { throw new RuntimeException(e); }
    });
    boolean canceled = "failure:canceled".equals(cb3.q.poll(3, TimeUnit.SECONDS))
        && ControlsChecks.waitGone("Looking for devices");
    Thread.sleep(300);
    canceled &= code3[0] == Activity.RESULT_CANCELED;
    b.append(" reject:").append(rejectDialog).append(rejected).append(" cancel:").append(looking).append(canceled);

    if (info == null) return false;
    int id = info.getId();
    // presence, notification access, data transfer
    boolean presence = false;
    try { cdm.startObservingDevicePresence("00:11:22:33:44:55"); } catch (DeviceNotAssociatedException e) { presence = true; }
    android.content.ComponentName listener = new android.content.ComponentName(t, TestNotificationListener.class);
    boolean access = cdm.hasNotificationAccess(listener)
        == ((android.app.NotificationManager) t.getSystemService(android.content.Context.NOTIFICATION_SERVICE)).isNotificationListenerAccessGranted(listener);
    boolean consentBefore = cdm.isPermissionTransferUserConsented(id);
    final IntentSender consent = cdm.buildPermissionTransferUserConsentIntent(id);
    final int[] code4 = {-99};
    AccessibilityServiceChecks.onMain(() -> t.startSenderForResult(consent, (c, d) -> code4[0] = c));
    boolean consentDialog = ControlsChecks.waitText("same permissions") && AppWidgetChecks.clickExact("Allow");
    Thread.sleep(300);
    boolean consented = !consentBefore && cdm.isPermissionTransferUserConsented(id) && code4[0] == Activity.RESULT_OK;
    final BlockingQueue<Object> tr = new LinkedBlockingQueue<>();
    cdm.startSystemDataTransfer(id, AccessibilityServiceChecks.MAIN_EXECUTOR, new OutcomeReceiver<Void, CompanionException>() {
      @Override public void onResult(Void v) { tr.add("ok"); }
      @Override public void onError(CompanionException e) { tr.add(e); }
    });
    boolean transfer = tr.poll(3, TimeUnit.SECONDS) instanceof CompanionException;
    cdm.enableSystemDataSyncForTypes(id, CompanionDeviceManager.FLAG_CALL_METADATA);
    boolean sync = cdm.getMyAssociations().get(0).getSystemDataSyncFlags() == CompanionDeviceManager.FLAG_CALL_METADATA;
    cdm.disableSystemDataSyncForTypes(id, CompanionDeviceManager.FLAG_CALL_METADATA);
    sync &= cdm.getMyAssociations().get(0).getSystemDataSyncFlags() == 0;
    boolean noDevice = false;
    try { cdm.buildPermissionTransferUserConsentIntent(id + 100); } catch (DeviceNotAssociatedException e) { noDevice = true; }
    b.append(" device:").append(presence).append(access).append(consentDialog).append(consented).append(transfer).append(sync).append(noDevice);

    // the service: bound for its interface only
    TestCompanionService svc = new TestCompanionService();
    boolean service = svc.onBind(new Intent(CompanionDeviceService.SERVICE_INTERFACE)) != null && svc.onBind(new Intent("other")) == null
        && svc.bound;

    cdm.disassociate(id);
    boolean gone = cdm.getMyAssociations().isEmpty();
    boolean again = false;
    try { cdm.disassociate(id); } catch (IllegalArgumentException e) { again = true; }
    b.append(" disassociate:").append(service).append(gone).append(again);
    return feature && filters && request && noAssociation && dialog && approved && rejectDialog && rejected && looking && canceled
        && presence && access && consentDialog && consented && transfer && sync && noDevice && service && gone && again;
  }

  /** a companion app's service */
  static final class TestCompanionService extends CompanionDeviceService {
    boolean bound;
    public void onBindCompanionDeviceService(Intent intent) { bound = true; }   // (hidden in the SDK: overrides at run time)
  }
}

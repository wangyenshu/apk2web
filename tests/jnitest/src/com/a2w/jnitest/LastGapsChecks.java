package com.a2w.jnitest;

import android.content.ComponentName;
import android.content.Intent;
import android.media.tv.TvInputInfo;
import android.os.Bundle;
import android.os.Parcel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.SequencedCollection;
import java.util.SequencedMap;
import java.util.SequencedSet;
import java.util.concurrent.TimeUnit;
import org.apache.http.HttpHost;
import org.apache.http.conn.ClientConnectionRequest;
import org.apache.http.conn.ManagedClientConnection;
import org.apache.http.conn.params.ConnManagerParams;
import org.apache.http.conn.params.ConnPerRouteBean;
import org.apache.http.conn.routing.HttpRoute;
import org.apache.http.conn.scheme.PlainSocketFactory;
import org.apache.http.conn.scheme.Scheme;
import org.apache.http.conn.scheme.SchemeRegistry;
import org.apache.http.impl.conn.DefaultClientConnectionOperator;
import org.apache.http.impl.conn.tsccm.BasicPoolEntry;
import org.apache.http.impl.conn.tsccm.ConnPoolByRoute;
import org.apache.http.impl.conn.tsccm.ThreadSafeClientConnManager;
import org.apache.http.params.BasicHttpParams;

/**
 * The last gaps (in classes2.dex: Java 21 API): Collections' unmodifiable sequenced views, a TvInputInfo built from
 * the app's TV input service (its meta-data, setup intent, parcel), and the Apache client's connection pool
 * (ConnPoolByRoute's maxTotalConnections, entries reused and dropped, ThreadSafeClientConnManager).
 */
final class LastGapsChecks {
  static final String TITLE = "Last gaps: unmodifiable sequenced views, TvInputInfo from a TV input service, the Apache connection pool";

  public static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      String s = "?", tv = "?", pool = "?";
      try { s = sequenced(); } catch (Throwable e) { s = " " + e; }
      try { tv = tv(t); } catch (Throwable e) { tv = " " + e; }
      try { pool = pool(); } catch (Throwable e) { pool = " " + e; }
      b.append(s.isEmpty() ? " sequenced" : " sequenced?" + s).append(tv.isEmpty() ? " tv" : " tv?" + tv)
          .append(pool.isEmpty() ? " pool" : " pool?" + pool);
      t.check(TITLE, s.isEmpty() && tv.isEmpty() && pool.isEmpty(), b.toString());
    }).start();
  }

  static boolean uoe(Runnable r) {
    try { r.run(); return false; } catch (UnsupportedOperationException e) { return true; }
  }

  static String sequenced() {
    StringBuilder p = new StringBuilder();
    LinkedHashSet<String> lhs = new LinkedHashSet<>(List.of("a", "b", "c"));
    SequencedSet<String> us = Collections.unmodifiableSequencedSet(lhs);
    if (!"a".equals(us.getFirst()) || !"c".equals(us.getLast()) || !"c".equals(us.reversed().getFirst())) p.append(" ends");
    if (!uoe(() -> us.addFirst("z")) || !uoe(() -> us.reversed().removeLast()) || !uoe(() -> us.add("q"))
        || !uoe(() -> { Iterator<String> i = us.iterator(); i.next(); i.remove(); })) p.append(" set-writes");
    lhs.add("d");
    if (!"d".equals(us.getLast()) || us.size() != 4) p.append(" view");
    if (Collections.unmodifiableSequencedSet(us) != us || !us.equals(lhs) || us.hashCode() != lhs.hashCode()) p.append(" same");
    ArrayList<Integer> list = new ArrayList<>(List.of(1, 2, 3));
    SequencedCollection<Integer> uc = Collections.unmodifiableSequencedCollection(list);
    if (uc.getLast() != 3 || uc.reversed().getFirst() != 3 || !uoe(() -> uc.removeFirst()) || !uoe(() -> uc.clear())
        || !"[3, 2, 1]".equals(uc.reversed().toString())) p.append(" coll");
    LinkedHashMap<String, Integer> lhm = new LinkedHashMap<>();
    lhm.put("x", 1);
    lhm.put("y", 2);
    SequencedMap<String, Integer> um = Collections.unmodifiableSequencedMap(lhm);
    if (!"x".equals(um.firstEntry().getKey()) || um.lastEntry().getValue() != 2 || !"y".equals(um.reversed().firstEntry().getKey())
        || !"y".equals(um.sequencedKeySet().reversed().getFirst()) || um.sequencedValues().getFirst() != 1) p.append(" map");
    if (!uoe(() -> um.put("z", 3)) || !uoe(() -> um.pollFirstEntry()) || !uoe(() -> um.putLast("z", 3))
        || !uoe(() -> um.firstEntry().setValue(5)) || !uoe(() -> um.entrySet().iterator().next().setValue(5))
        || !uoe(() -> um.sequencedEntrySet().getFirst().setValue(5)) || !uoe(() -> um.keySet().remove("x"))) p.append(" map-writes");
    if (!um.equals(lhm) || um.get("y") != 2 || lhm.get("x") != 1 || !"{x=1, y=2}".equals(um.toString())) p.append(" map-view");
    return p.toString();
  }

  static String tv(MainActivity t) {
    StringBuilder p = new StringBuilder();
    ComponentName cn = new ComponentName(t, TestTvInputService.class);
    Bundle extras = new Bundle();
    extras.putString("com.a2w.jnitest.k", "v");
    TvInputInfo info = new TvInputInfo.Builder(t, cn).setExtras(extras).build();
    if (!cn.flattenToShortString().equals(info.getId())) p.append(" id:").append(info.getId());
    if (info.getType() != TvInputInfo.TYPE_TUNER || info.getTunerCount() != 2 || !info.canRecord() || info.canPauseRecording()
        || info.isPassthroughInput()) p.append(" meta");
    Intent setup = info.createSetupIntent();
    if (setup == null || setup.getComponent() == null || !MainActivity.class.getName().equals(setup.getComponent().getClassName())
        || !info.getId().equals(setup.getStringExtra(TvInputInfo.EXTRA_INPUT_ID))) p.append(" setup");
    if (info.getServiceInfo() == null || !TestTvInputService.class.getName().equals(info.getServiceInfo().name)) p.append(" service");
    CharSequence label = info.loadLabel(t);
    if (label == null || label.length() == 0 || info.isHidden(t) || info.loadCustomLabel(t) != null) p.append(" label");
    Parcel pc = Parcel.obtain();
    info.writeToParcel(pc, 0);
    pc.setDataPosition(0);
    TvInputInfo back = TvInputInfo.CREATOR.createFromParcel(pc);
    pc.recycle();
    if (!info.getId().equals(back.getId()) || back.hashCode() != info.hashCode() || back.getTunerCount() != 2 || !back.canRecord()
        || back.getExtras() == null || !"v".equals(back.getExtras().getString("com.a2w.jnitest.k"))
        || !TestTvInputService.class.getName().equals(back.getServiceInfo().name) || back.createSetupIntent() == null) p.append(" parcel");
    if (TvInputInfo.CREATOR.newArray(2).length != 2) p.append(" array");
    try {
      new TvInputInfo.Builder(t, new ComponentName(t, MainActivity.class));
      p.append(" not-a-service");
    } catch (IllegalArgumentException expected) {}
    return p.toString();
  }

  static String pool() throws Exception {
    StringBuilder p = new StringBuilder();
    SchemeRegistry reg = new SchemeRegistry();
    reg.register(new Scheme("http", PlainSocketFactory.getSocketFactory(), 80));
    BasicHttpParams params = new BasicHttpParams();
    ConnManagerParams.setMaxTotalConnections(params, 7);
    ConnManagerParams.setMaxConnectionsPerRoute(params, new ConnPerRouteBean(3));
    class Pool extends ConnPoolByRoute {
      Pool() { super(new DefaultClientConnectionOperator(reg), params); }
      int max() { return maxTotalConnections; }
    }
    Pool pool = new Pool();
    if (pool.max() != 7) p.append(" max:").append(pool.max());
    HttpRoute route = new HttpRoute(new HttpHost("127.0.0.1", 9));
    BasicPoolEntry e = pool.requestPoolEntry(route, null).getPoolEntry(1000, TimeUnit.MILLISECONDS);
    if (e == null || pool.getConnectionsInPool(route) != 1) p.append(" entry");
    // a reusable entry is kept free, and the next request for its route gets it back
    pool.freeEntry(e, true, 0, TimeUnit.MILLISECONDS);
    BasicPoolEntry[] three = new BasicPoolEntry[3];
    for (int i = 0; i < 3; i++) three[i] = pool.requestPoolEntry(route, null).getPoolEntry(1000, TimeUnit.MILLISECONDS);
    if (three[0] != e) p.append(" reuse");
    if (pool.getConnectionsInPool(route) != 3) p.append(" per-route:").append(pool.getConnectionsInPool(route));
    try {
      pool.requestPoolEntry(route, null).getPoolEntry(50, TimeUnit.MILLISECONDS);
      p.append(" no-timeout");
    } catch (org.apache.http.conn.ConnectionPoolTimeoutException expected) {}
    for (BasicPoolEntry x : three) pool.freeEntry(x, false, 0, TimeUnit.MILLISECONDS);
    if (pool.getConnectionsInPool(route) != 0) p.append(" dropped:").append(pool.getConnectionsInPool(route));
    pool.shutdown();
    ThreadSafeClientConnManager m = new ThreadSafeClientConnManager(params, reg);
    ClientConnectionRequest r = m.requestConnection(route, null);
    ManagedClientConnection c = r.getConnection(1000, TimeUnit.MILLISECONDS);
    if (c == null || c.isOpen() || m.getConnectionsInPool() != 1 || m.getSchemeRegistry() != reg) p.append(" manager");
    m.releaseConnection(c, 0, TimeUnit.MILLISECONDS);
    m.closeIdleConnections(0, TimeUnit.MILLISECONDS);
    if (m.getConnectionsInPool() != 0) p.append(" released:").append(m.getConnectionsInPool());
    m.shutdown();
    return p.toString();
  }
}

// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: queries built and answered as DNS
// messages by the page's resolver, which knows the localhost names (RFC 6761: 127.0.0.1 and ::1) and answers
// NXDOMAIN for every other name, as InetAddress finds no other host (the browser resolves its own requests' hosts
// and does not show the page their addresses).
package android.net;

import android.os.CancellationSignal;
import android.system.ErrnoException;
import android.system.OsConstants;
import a2w.jdk.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;

/** Dns resolver class for asynchronous dns querying. */
public final class DnsResolver {
  public static final int CLASS_IN = 1;
  public static final int TYPE_A = 1;
  public static final int TYPE_AAAA = 28;
  public static final int FLAG_EMPTY = 0;
  public static final int FLAG_NO_RETRY = 1;
  public static final int FLAG_NO_CACHE_STORE = 1 << 1;
  public static final int FLAG_NO_CACHE_LOOKUP = 1 << 2;
  public static final int ERROR_PARSE = 0;
  public static final int ERROR_SYSTEM = 1;

  private static final int NOERROR = 0, FORMERR = 1, NXDOMAIN = 3, NOTIMP = 4;
  private static final DnsResolver sInstance = new DnsResolver();
  private static final java.util.Random sIds = new java.util.Random();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DnsResolver(a2w.Hidden hidden) { }
  private DnsResolver() { }

  /** Get instance for DnsResolver */
  public static DnsResolver getInstance() { return sInstance; }

  /** Base interface for answer callbacks */
  public interface Callback<T> {
    /** Success response to a query; rcode is the response code of the DNS answer */
    void onAnswer(T answer, int rcode);
    /** Error response to a query */
    void onError(DnsException error);
  }

  /** Class to represent DNS error */
  public static class DnsException extends Exception {
    /** DNS error code as one of the ERROR_* constants */
    public final int code;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public DnsException(a2w.Hidden hidden) { super(); code = ERROR_SYSTEM; }
    public DnsException(int code, Throwable cause) {
      super(cause);
      this.code = code;
    }
  }

  // ---------------------------------------------------------------- raw queries

  /** Send a raw DNS query; the answer is the response message and its rcode. */
  public void rawQuery(Network network, byte[] query, int flags, Executor executor, CancellationSignal cancellationSignal,
      Callback<? super byte[]> callback) {
    if (cancellationSignal != null && cancellationSignal.isCanceled()) return;
    byte[] answer;
    try {
      checkNetwork(network, "resNetworkSend");
      if (query == null || query.length < 12) throw new ErrnoException("resNetworkSend", OsConstants.EINVAL);
      answer = respond(query);
    } catch (ErrnoException e) {
      post(executor, cancellationSignal, () -> callback.onError(new DnsException(ERROR_SYSTEM, e)));
      return;
    }
    final byte[] a = answer;
    post(executor, cancellationSignal, () -> callback.onAnswer(a, a[3] & 0x0f));
  }

  /** Send a DNS query with the specified name, class and query type. */
  public void rawQuery(Network network, String domain, int nsClass, int nsType, int flags, Executor executor,
      CancellationSignal cancellationSignal, Callback<? super byte[]> callback) {
    if (cancellationSignal != null && cancellationSignal.isCanceled()) return;
    byte[] query;
    try {
      query = buildQuery(domain, nsClass, nsType);
    } catch (IllegalArgumentException e) {
      post(executor, cancellationSignal, () -> callback.onError(
          new DnsException(ERROR_SYSTEM, new ErrnoException("resNetworkQuery", OsConstants.EINVAL))));
      return;
    }
    rawQuery(network, query, flags, executor, cancellationSignal, callback);
  }

  // ---------------------------------------------------------------- address queries

  /** Send a DNS query of both A and AAAA types; the answer is the addresses found (IPv6 first, as RFC 6724 orders loopback). */
  public void query(Network network, String domain, int flags, Executor executor, CancellationSignal cancellationSignal,
      Callback<? super List<InetAddress>> callback) {
    queryAddresses(network, domain, new int[] {TYPE_AAAA, TYPE_A}, executor, cancellationSignal, callback);
  }

  /** Send a DNS query with the specified name and query type (TYPE_A or TYPE_AAAA). */
  public void query(Network network, String domain, int nsType, int flags, Executor executor,
      CancellationSignal cancellationSignal, Callback<? super List<InetAddress>> callback) {
    queryAddresses(network, domain, new int[] {nsType}, executor, cancellationSignal, callback);
  }

  private void queryAddresses(Network network, String domain, int[] types, Executor executor,
      CancellationSignal cancellationSignal, Callback<? super List<InetAddress>> callback) {
    if (cancellationSignal != null && cancellationSignal.isCanceled()) return;
    List<InetAddress> all = new ArrayList<>();
    int rcode = -1;
    DnsException failure = null;
    for (int type : types) {
      try {
        checkNetwork(network, "resNetworkQuery");
        byte[] answer = respond(buildQuery(domain, CLASS_IN, type));
        int rc = answer[3] & 0x0f;
        if (rcode == -1 || rc == NOERROR) rcode = rc;
        all.addAll(parseAddresses(answer));
      } catch (ErrnoException e) {
        failure = new DnsException(ERROR_SYSTEM, e);
      } catch (IllegalArgumentException e) {
        failure = new DnsException(ERROR_SYSTEM, new ErrnoException("resNetworkQuery", OsConstants.EINVAL));
      } catch (ParseException e) {
        failure = new DnsException(ERROR_PARSE, e);
      }
    }
    if (all.isEmpty() && failure != null) {
      final DnsException f = failure;
      post(executor, cancellationSignal, () -> callback.onError(f));
      return;
    }
    final int rc = Math.max(rcode, 0);
    post(executor, cancellationSignal, () -> callback.onAnswer(all, rc));
  }

  private static void post(Executor executor, CancellationSignal signal, Runnable r) {
    executor.execute(() -> {
      if (signal != null && signal.isCanceled()) return;
      r.run();
    });
  }

  /** the page has one network (and none when it is offline) */
  private static void checkNetwork(Network network, String call) throws ErrnoException {
    Network active = android.app.ActivityThread.currentApplication() == null ? null
        : android.app.ActivityThread.currentApplication().getSystemService(ConnectivityManager.class).getActiveNetwork();
    if (active == null || (network != null && !network.equals(active))) throw new ErrnoException(call, OsConstants.ENONET);
  }

  // ---------------------------------------------------------------- DNS messages

  private static byte[] buildQuery(String domain, int nsClass, int nsType) {
    if (domain == null) throw new IllegalArgumentException("domain");
    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
    int id = sIds.nextInt(0x10000);
    b.write(id >> 8);
    b.write(id);
    b.write(0x01);   // RD
    b.write(0x00);
    b.write(0); b.write(1);   // one question
    for (int i = 0; i < 6; i++) b.write(0);
    String d = domain.endsWith(".") ? domain.substring(0, domain.length() - 1) : domain;
    if (!d.isEmpty()) {
      for (String label : d.split("\\.", -1)) {
        byte[] l = label.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        if (l.length == 0 || l.length > 63) throw new IllegalArgumentException("label");
        b.write(l.length);
        b.write(l, 0, l.length);
      }
    }
    b.write(0);
    if (b.size() - 12 > 255) throw new IllegalArgumentException("name too long");
    b.write(nsType >> 8); b.write(nsType);
    b.write(nsClass >> 8); b.write(nsClass);
    return b.toByteArray();
  }

  /** the page resolver's response to a query message */
  private static byte[] respond(byte[] q) {
    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
    int opcode = (q[2] >> 3) & 0x0f;
    int qd = ((q[4] & 0xff) << 8) | (q[5] & 0xff);
    int end = -1;
    String name = null;
    int type = 0, cls = 0;
    if (qd == 1) {
      StringBuilder n = new StringBuilder();
      int p = 12;
      while (p < q.length) {
        int len = q[p] & 0xff;
        if (len == 0) { p++; break; }
        if (len > 63 || p + 1 + len > q.length) { p = q.length + 1; break; }
        if (n.length() > 0) n.append('.');
        n.append(new String(q, p + 1, len, java.nio.charset.StandardCharsets.ISO_8859_1));
        p += 1 + len;
      }
      if (p + 4 <= q.length) {
        name = n.toString().toLowerCase(Locale.ROOT);
        type = ((q[p] & 0xff) << 8) | (q[p + 1] & 0xff);
        cls = ((q[p + 2] & 0xff) << 8) | (q[p + 3] & 0xff);
        end = p + 4;
      }
    }
    int rcode;
    List<byte[]> rdata = new ArrayList<>();
    if (opcode != 0) {
      rcode = NOTIMP;
    } else if (name == null) {
      rcode = FORMERR;
    } else if (name.equals("localhost") || name.endsWith(".localhost")) {
      rcode = NOERROR;
      if (cls == CLASS_IN && type == TYPE_A) rdata.add(new byte[] {127, 0, 0, 1});
      if (cls == CLASS_IN && type == TYPE_AAAA) {
        byte[] v6 = new byte[16];
        v6[15] = 1;
        rdata.add(v6);
      }
    } else {
      rcode = NXDOMAIN;
    }
    // header: the query's id, QR, its opcode and RD, RA, the rcode
    b.write(q[0]);
    b.write(q[1]);
    b.write(0x80 | (opcode << 3) | (q[2] & 0x01));
    b.write(0x80 | rcode);
    b.write(0); b.write(end > 0 ? 1 : 0);
    b.write(0); b.write(rdata.size());
    for (int i = 0; i < 4; i++) b.write(0);
    if (end > 0) {
      b.write(q, 12, end - 12);
      for (byte[] r : rdata) {
        b.write(0xc0); b.write(12);   // the question's name
        b.write(type >> 8); b.write(type);
        b.write(cls >> 8); b.write(cls);
        int ttl = 3600;
        b.write(ttl >>> 24); b.write(ttl >> 16); b.write(ttl >> 8); b.write(ttl);
        b.write(r.length >> 8); b.write(r.length);
        b.write(r, 0, r.length);
      }
    }
    return b.toByteArray();
  }

  static final class ParseException extends Exception {
    ParseException(String reason) { super(reason); }
  }

  /** the A and AAAA records of an answer section */
  private static List<InetAddress> parseAddresses(byte[] m) throws ParseException {
    List<InetAddress> r = new ArrayList<>();
    if (m.length < 12) throw new ParseException("short header");
    int qd = ((m[4] & 0xff) << 8) | (m[5] & 0xff), an = ((m[6] & 0xff) << 8) | (m[7] & 0xff);
    int p = 12;
    for (int i = 0; i < qd; i++) p = skipName(m, p) + 4;
    for (int i = 0; i < an; i++) {
      p = skipName(m, p);
      if (p + 10 > m.length) throw new ParseException("short record");
      int type = ((m[p] & 0xff) << 8) | (m[p + 1] & 0xff);
      int len = ((m[p + 8] & 0xff) << 8) | (m[p + 9] & 0xff);
      p += 10;
      if (p + len > m.length) throw new ParseException("short rdata");
      if ((type == TYPE_A && len == 4) || (type == TYPE_AAAA && len == 16)) {
        byte[] a = new byte[len];
        System.arraycopy(m, p, a, 0, len);
        try {
          r.add(InetAddress.getByAddress(a));
        } catch (a2w.jdk.net.UnknownHostException e) {
          throw new ParseException(e.getMessage());
        }
      }
      p += len;
    }
    return r;
  }

  private static int skipName(byte[] m, int p) throws ParseException {
    while (true) {
      if (p >= m.length) throw new ParseException("name past the end");
      int len = m[p] & 0xff;
      if ((len & 0xc0) == 0xc0) return p + 2;
      if (len == 0) return p + 1;
      p += 1 + len;
    }
  }
}

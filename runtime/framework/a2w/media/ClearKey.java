package a2w.media;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The ClearKey DRM plugin (frameworks/av's drm/mediadrm/plugins/clearkey, as MediaDrm reaches it): sessions, key
 * requests from 'cenc' (version 1 PSSH boxes naming key ids) and 'webm' (a key id) init data as the plugin's JSON,
 * JSON Web Key responses, offline licenses kept in the app's files (as the plugin's DeviceFiles), secure stops, the
 * plugin's properties. Keys decrypt MediaCodec's secure buffers through MediaCrypto.
 */
public final class ClearKey {
  private ClearKey() {}

  public static final byte[] CLEARKEY_UUID = {(byte) 0xE2, 0x71, (byte) 0x9D, 0x58, (byte) 0xA9, (byte) 0x85, (byte) 0xB3, (byte) 0xC9,
      0x78, 0x1A, (byte) 0xB0, 0x30, (byte) 0xAF, 0x78, (byte) 0xD3, 0x0E};
  public static final byte[] COMMON_PSSH_UUID = {0x10, 0x77, (byte) 0xEF, (byte) 0xEC, (byte) 0xC0, (byte) 0xB2, 0x4D, 0x02,
      (byte) 0xAC, (byte) 0xE3, 0x3C, 0x1E, 0x52, (byte) 0xE2, (byte) 0xFB, 0x4B};
  public static boolean isClearKey(byte[] uuid) { return Arrays.equals(uuid, CLEARKEY_UUID) || Arrays.equals(uuid, COMMON_PSSH_UUID); }

  /** the plugin's status codes as MediaDrm's natives report them */
  public static final int OK = 0, BAD_VALUE = 1, CANNOT_HANDLE = 2, SESSION_NOT_OPENED = 3, INVALID_STATE = 4, UNKNOWN = 5, NO_LICENSE = 6;
  public static final class Error extends RuntimeException {
    public final int status;
    Error(int status, String msg) { super(msg); this.status = status; }
  }

  static final String OFFLINE = "persistent-license", KEYSET_PREFIX = "ckid";
  static final int MAX_SESSIONS = 10;

  /** all sessions of all instances: MediaCrypto finds keys by session id */
  static final HashMap<String, Session> sessions = new HashMap<>();
  static int nextSession = 1;

  public static final class Session {
    public final byte[] id;
    final Plugin owner;
    final LinkedHashMap<String, byte[]> keys = new LinkedHashMap<>();
    Session(byte[] id, Plugin owner) { this.id = id; this.owner = owner; }
  }

  /** one MediaDrm's plugin instance */
  public static final class Plugin {
    final ArrayList<Session> mine = new ArrayList<>();
    public final LinkedHashMap<String, String> strings = new LinkedHashMap<>();
    public final LinkedHashMap<String, byte[]> bytes = new LinkedHashMap<>();
    final LinkedHashMap<String, byte[]> secureStops = new LinkedHashMap<>();
    final HashMap<String, byte[]> releaseSessions = new HashMap<>();
    int nextStop, openOk, closeOk, closeNotOpened;
    final String filesDir;

    public Plugin(String filesDir) {
      this.filesDir = filesDir;
      strings.put("vendor", "Google");
      strings.put("version", "1.0");
      strings.put("description", "ClearKey CDM");
      strings.put("algorithms", "");
      strings.put("listenerTestSupport", "true");
      strings.put("drmErrorTest", "");
      strings.put("aidlVersion", "1");
      strings.put("oemError", "0");
      strings.put("errorContext", "0");
      bytes.put("deviceUniqueId", "0123456789abcdef".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
      bytes.put("metrics", new byte[] {0x08, (byte) 0x92, 0x01, 0x12, 0x00});
    }

    public int a2w$openOk() { return openOk; }
    public int a2w$closeOk() { return closeOk; }
    public int a2w$closeNotOpened() { return closeNotOpened; }

    public byte[] openSession() {
      synchronized (sessions) {
        int count = 0;
        for (Session s : sessions.values()) if (s.owner == this) count++;
        if (count >= MAX_SESSIONS) throw new Error(INVALID_STATE, "too many sessions");
        int n = nextSession++;
        byte[] id = String.valueOf(n).getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        Session s = new Session(id, this);
        sessions.put(key(id), s);
        mine.add(s);
        openOk++;
        return id;
      }
    }
    public void closeSession(byte[] id) {
      synchronized (sessions) {
        Session s = id == null ? null : sessions.get(key(id));
        if (s == null || s.owner != this) { closeNotOpened++; throw new Error(SESSION_NOT_OPENED, "session not opened"); }
        sessions.remove(key(id));
        mine.remove(s);
        closeOk++;
        installSecureStop(id);
      }
    }
    Session session(byte[] id) {
      synchronized (sessions) {
        Session s = id == null || id.length == 0 ? null : sessions.get(key(id));
        if (s == null || s.owner != this) throw new Error(SESSION_NOT_OPENED, "session not opened");
        return s;
      }
    }
    public int openCount() { synchronized (sessions) { int n = 0; for (Session s : sessions.values()) if (s.owner == this) n++; return n; } }
    public void release() { synchronized (sessions) { for (Session s : mine) sessions.remove(key(s.id)); mine.clear(); } }

    void installSecureStop(byte[] sessionId) {
      byte[] id = new byte[4];
      int n = ++nextStop;
      id[0] = (byte) (n >> 24); id[1] = (byte) (n >> 16); id[2] = (byte) (n >> 8); id[3] = (byte) n;
      secureStops.put(key(id), Demux.concat(id, sessionId));
    }
    public List<byte[]> secureStops() { return new ArrayList<>(secureStops.values()); }
    public List<byte[]> secureStopIds() { ArrayList<byte[]> r = new ArrayList<>(); for (byte[] s : secureStops.values()) r.add(Arrays.copyOf(s, 4)); return r; }
    public byte[] secureStop(byte[] id) {
      byte[] s = secureStops.get(key(id));
      if (s == null) throw new Error(BAD_VALUE, "secure stop not found");
      return s;
    }
    public void removeSecureStop(byte[] id) { if (secureStops.remove(key(id)) == null) throw new Error(BAD_VALUE, "secure stop not found"); }
    public void removeAllSecureStops() { secureStops.clear(); }
    /** the plugin's release message: a count, then each stop's id */
    public void releaseSecureStops(byte[] msg) {
      if (msg == null || msg.length < 4) throw new Error(BAD_VALUE, "bad release message");
      int count = Demux.s32(msg, 0);
      if (msg.length != 4 + count * 4 && msg.length != 4) throw new Error(BAD_VALUE, "bad release message");
      if (msg.length == 4) { secureStops.clear(); return; }
      for (int i = 0; i < count; i++) secureStops.remove(key(Arrays.copyOfRange(msg, 4 + i * 4, 8 + i * 4)));
    }

    /** a license request for the session (STREAMING 1 or OFFLINE 2) or, for RELEASE 3, a key set's release */
    public byte[] keyRequest(byte[] scope, byte[] init, String mime, int keyType) {
      if (scope == null || scope.length == 0 || keyType < 1 || keyType > 3) throw new Error(BAD_VALUE, "bad scope or key type");
      if (keyType == 3) {
        String ks = new String(scope, java.nio.charset.StandardCharsets.ISO_8859_1);
        String lic = readLicense(ks);
        if (lic == null) throw new Error(CANNOT_HANDLE, "offline license not found");
        writeLicense(ks, "releasing", lic);
        if (!releaseSessions.containsKey(ks)) releaseSessions.put(ks, openSession());
        return request(keyIdsOf(lic), true);
      }
      session(scope);
      List<byte[]> kids = parseInit(init, mime);
      return request(kids, keyType == 2);
    }
    static List<byte[]> parseInit(byte[] init, String mime) {
      ArrayList<byte[]> kids = new ArrayList<>();
      if (mime == null) mime = "";
      if (mime.equals("video/mp4") || mime.equals("audio/mp4") || mime.equals("cenc")) {
        // a version 1 ClearKey (or common) PSSH box with no data
        if (init == null || init.length < 32 || Demux.s32(init, 0) != init.length || Demux.tag(init, 4) != Demux.fourcc("pssh")
            || Demux.s32(init, 8) != 0x01000000 || !isClearKey(Arrays.copyOfRange(init, 12, 28))) throw new Error(CANNOT_HANDLE, "bad pssh");
        int n = Demux.s32(init, 28);
        if (n < 0 || 32 + n * 16L + 4 != init.length) throw new Error(CANNOT_HANDLE, "bad pssh");
        for (int i = 0; i < n; i++) kids.add(Arrays.copyOfRange(init, 32 + i * 16, 48 + i * 16));
      } else if (mime.equals("video/webm") || mime.equals("audio/webm") || mime.equals("webm")) {
        if (init == null || init.length != 16) throw new Error(CANNOT_HANDLE, "bad key id");
        kids.add(init.clone());
      } else throw new Error(CANNOT_HANDLE, "unknown init data type " + mime);
      return kids;
    }
    static byte[] request(List<byte[]> kids, boolean offline) {
      StringBuilder b = new StringBuilder("{\"kids\":[");
      for (int i = 0; i < kids.size(); i++) {
        if (i > 0) b.append(',');
        b.append('"').append(b64url(kids.get(i))).append('"');
      }
      b.append("],\"type\":\"").append(offline ? OFFLINE : "temporary").append("\"}");
      return b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    /** a JSON Web Key set: the session's keys; an offline license's key set id */
    public byte[] keyResponse(byte[] scope, byte[] response, List<byte[]> newKeyIds) {
      if (scope == null || scope.length == 0 || response == null || response.length == 0) throw new Error(BAD_VALUE, "empty scope or response");
      String json = new String(response, java.nio.charset.StandardCharsets.UTF_8);
      boolean offline = json.contains(OFFLINE);
      String scopeStr = new String(scope, java.nio.charset.StandardCharsets.ISO_8859_1);
      boolean release = scopeStr.startsWith(KEYSET_PREFIX);
      Session s;
      if (release) {
        byte[] sid = releaseSessions.remove(scopeStr);
        if (sid == null) throw new Error(SESSION_NOT_OPENED, "session not opened");
        s = session(sid);
      } else s = session(scope);
      if (release) {
        deleteLicense(scopeStr);
        try { closeSession(s.id); } catch (Error e) { }
        return new byte[0];
      }
      Map<byte[], byte[]> keys = parseKeys(json);
      if (keys.isEmpty()) throw new Error(CANNOT_HANDLE, "no keys in the response");
      for (Map.Entry<byte[], byte[]> e : keys.entrySet()) { s.keys.put(key(e.getKey()), e.getValue()); newKeyIds.add(e.getKey()); }
      if (!offline) return new byte[0];
      String ks = KEYSET_PREFIX + (System.currentTimeMillis() % 100000000L) + "_" + (int) (Math.random() * 1000000);
      writeLicense(ks, "active", json);
      return ks.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    }
    public void restoreKeys(byte[] sessionId, byte[] keySetId) {
      if (keySetId == null || keySetId.length == 0) throw new Error(BAD_VALUE, "empty key set id");
      Session s = session(sessionId);
      String lic = readLicense(new String(keySetId, java.nio.charset.StandardCharsets.ISO_8859_1));
      if (lic == null || lic.isEmpty()) throw new Error(CANNOT_HANDLE, "license not found");
      for (Map.Entry<byte[], byte[]> e : parseKeys(lic).entrySet()) s.keys.put(key(e.getKey()), e.getValue());
    }
    public void removeKeys(byte[] sessionId) { session(sessionId).keys.clear(); }
    public LinkedHashMap<String, String> queryKeyStatus(byte[] sessionId) {
      session(sessionId);
      LinkedHashMap<String, String> m = new LinkedHashMap<>();
      m.put("PlayLicense", "true");   // the plugin's play policy
      m.put("PersistLicense", "false");
      m.put("RenewLicense", "false");
      m.put("RenewalServerUrl", "https://www.google.com/");
      m.put("LicenseType", "STREAMING");
      m.put("LicenseDurationRemaining", "1000");
      m.put("PlaybackDurationRemaining", "1000");
      return m;
    }
    public List<byte[]> offlineLicenses() {
      ArrayList<byte[]> r = new ArrayList<>();
      java.io.File[] fs = new java.io.File(filesDir).listFiles();
      if (fs != null) for (java.io.File f : fs) if (f.getName().startsWith(KEYSET_PREFIX)) r.add(f.getName().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
      return r;
    }
    /** OfflineLicenseState: USABLE 1, RELEASED (inactive) 2, UNKNOWN 0 */
    public int licenseState(byte[] keySetId) {
      String ks = new String(keySetId, java.nio.charset.StandardCharsets.ISO_8859_1);
      java.io.File f = new java.io.File(filesDir, ks);
      if (!f.isFile()) throw new Error(BAD_VALUE, "license not found");
      String st = readState(ks);
      return "active".equals(st) ? 1 : "releasing".equals(st) ? 2 : 0;
    }
    public void removeLicense(byte[] keySetId) {
      if (!deleteLicense(new String(keySetId, java.nio.charset.StandardCharsets.ISO_8859_1))) throw new Error(BAD_VALUE, "license not found");
    }

    void writeLicense(String ks, String state, String json) {
      new java.io.File(filesDir).mkdirs();
      try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(filesDir, ks))) {
        o.write((state + "\n" + json).getBytes(java.nio.charset.StandardCharsets.UTF_8));
      } catch (java.io.IOException e) {
        throw new Error(UNKNOWN, "cannot store the license");
      }
    }
    String readAll(String ks) {
      java.io.File f = new java.io.File(filesDir, ks);
      if (!f.isFile()) return null;
      try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[4096];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        return new String(o.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
      } catch (java.io.IOException e) { return null; }
    }
    String readLicense(String ks) { String a = readAll(ks); return a == null ? null : a.substring(a.indexOf('\n') + 1); }
    String readState(String ks) { String a = readAll(ks); return a == null ? null : a.substring(0, Math.max(0, a.indexOf('\n'))); }
    boolean deleteLicense(String ks) { return new java.io.File(filesDir, ks).delete(); }
  }

  /** the key of a session's key id (as MediaCrypto asks for it) */
  public static byte[] keyFor(byte[] sessionId, byte[] keyId) {
    synchronized (sessions) {
      Session s = sessionId == null ? null : sessions.get(key(sessionId));
      if (s == null) return null;
      if (keyId != null) { byte[] k = s.keys.get(key(keyId)); if (k != null) return k; }
      return s.keys.size() == 1 ? s.keys.values().iterator().next() : null;
    }
  }
  public static boolean sessionOpen(byte[] sessionId) { synchronized (sessions) { return sessionId != null && sessions.containsKey(key(sessionId)); } }

  static String key(byte[] b) { return new String(b, java.nio.charset.StandardCharsets.ISO_8859_1); }

  // ------------------------------------------------------------------ JSON Web Keys
  /** the "keys" array's octet keys: kid -> k */
  static LinkedHashMap<byte[], byte[]> parseKeys(String json) {
    LinkedHashMap<byte[], byte[]> r = new LinkedHashMap<>();
    try {
      org.json.JSONObject o = new org.json.JSONObject(json);
      org.json.JSONArray keys = o.getJSONArray("keys");
      for (int i = 0; i < keys.length(); i++) {
        org.json.JSONObject k = keys.getJSONObject(i);
        if (!"oct".equals(k.optString("kty"))) continue;
        byte[] kid = unb64url(k.getString("kid")), key = unb64url(k.getString("k"));
        if (key.length != 16) continue;
        r.put(kid, key);
      }
    } catch (org.json.JSONException | IllegalArgumentException e) {
      throw new Error(CANNOT_HANDLE, "bad key response: " + e.getMessage());
    }
    return r;
  }
  static List<byte[]> keyIdsOf(String json) { return new ArrayList<>(parseKeys(json).keySet()); }
  static String b64url(byte[] b) {
    return android.util.Base64.encodeToString(b, android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
  }
  static byte[] unb64url(String s) { return android.util.Base64.decode(s, android.util.Base64.URL_SAFE); }
}

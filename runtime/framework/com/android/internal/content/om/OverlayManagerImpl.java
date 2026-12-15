package com.android.internal.content.om;

import static android.content.Context.MODE_PRIVATE;
import static android.content.om.OverlayManagerTransaction.Request.BUNDLE_FABRICATED_OVERLAY;
import static android.content.om.OverlayManagerTransaction.Request.TYPE_REGISTER_FABRICATED;
import static android.content.om.OverlayManagerTransaction.Request.TYPE_UNREGISTER_FABRICATED;

import android.content.Context;
import android.content.om.OverlayIdentifier;
import android.content.om.OverlayInfo;
import android.content.om.OverlayManagerTransaction;
import android.content.om.OverlayManagerTransaction.Request;
import android.content.pm.PackageManager;
import android.os.FabricatedOverlayInternal;
import android.os.FabricatedOverlayInternalEntry;
import android.os.UserHandle;
import android.text.TextUtils;
import android.util.Log;
import java.io.File;
import a2w.jdk.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * AOSP's OverlayManagerImpl: an app's self-targeting fabricated overlays, kept in its .self_target directory. AOSP
 * writes each as an frro file (the overlay) and an idmap (its entries mapped onto the target's resource ids) with
 * libidmap2; here both are JSON: the overlay's entries (file values inline), and the ids the app's resources give
 * their names, resolved when the overlay is registered as idmap2 resolves them.
 */
public class OverlayManagerImpl {
  private static final String TAG = "OverlayManagerImpl";
  private static final String FRRO_EXTENSION = ".frro";
  private static final String IDMAP_EXTENSION = ".idmap";
  public static final String SELF_TARGET = ".self_target";
  /** OverlayConfig.DEFAULT_PRIORITY */
  private static final int DEFAULT_PRIORITY = Integer.MAX_VALUE;

  private final Context mContext;
  private File mBase;

  public OverlayManagerImpl(Context context) {
    mContext = Objects.requireNonNull(context);
  }

  public void ensureBaseDir() {
    if (mBase == null) mBase = mContext.getDir(SELF_TARGET, MODE_PRIVATE);
    if (!mBase.isDirectory() && !mBase.mkdirs()) throw new IllegalStateException("Can't create base directory " + mBase);
  }

  /** FrameworkParsingPackageUtils.validateName (a name of letters, digits and '_' segments, a valid file name) */
  public static String checkOverlayNameValid(String name) {
    if (name == null || name.isEmpty()) throw new IllegalArgumentException("overlayName should be neither empty nor null string");
    String err = null;
    boolean front = true;
    for (int i = 0; i < name.length(); i++) {
      char c = name.charAt(i);
      if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) { front = false; continue; }
      if (!front && ((c >= '0' && c <= '9') || c == '_')) continue;
      if (c == '.') { front = true; continue; }
      err = "bad character '" + c + "'";
      break;
    }
    if (err == null && name.length() > 255) err = "Invalid filename";
    if (err != null) {
      throw new IllegalArgumentException(TextUtils.formatSimple("Invalid overlayName \"%s\". The check result is %s.", name, err));
    }
    return name;
  }

  private void checkPackageName(String packageName) {
    if (TextUtils.isEmpty(packageName)) throw new IllegalArgumentException();
    if (!TextUtils.equals(mContext.getPackageName(), packageName)) {
      throw new IllegalArgumentException(TextUtils.formatSimple("UID %d doesn't own the package %s", android.os.Process.myUid(), packageName));
    }
  }

  public void registerFabricatedOverlay(FabricatedOverlayInternal overlayInternal) throws IOException, PackageManager.NameNotFoundException {
    ensureBaseDir();
    Objects.requireNonNull(overlayInternal);
    List<FabricatedOverlayInternalEntry> entryList = Objects.requireNonNull(overlayInternal.entries);
    if (entryList.isEmpty()) throw new IllegalArgumentException("overlay entries shouldn't be empty");
    String overlayName = checkOverlayNameValid(overlayInternal.overlayName);
    checkPackageName(overlayInternal.packageName);
    checkPackageName(overlayInternal.targetPackageName);
    if (TextUtils.isEmpty(overlayInternal.targetOverlayable)) {
      throw new IllegalArgumentException("Target overlayable should be neither null nor empty string.");
    }
    File frro = new File(mBase, overlayName + FRRO_EXTENSION), idmap = new File(mBase, overlayName + IDMAP_EXTENSION);
    try {
      JSONObject o = new JSONObject();
      o.put("packageName", overlayInternal.packageName).put("overlayName", overlayName)
          .put("targetPackageName", overlayInternal.targetPackageName).put("targetOverlayable", overlayInternal.targetOverlayable);
      JSONArray es = new JSONArray();
      JSONObject ids = new JSONObject();
      android.content.res.Resources res = mContext.getResources();
      for (FabricatedOverlayInternalEntry e : entryList) {
        JSONObject j = new JSONObject();
        j.put("name", e.resourceName).put("type", e.dataType).put("data", e.data).put("config", e.configuration == null ? "" : e.configuration)
            .put("ninePatch", e.isNinePatch);
        if (e.stringData != null) j.put("string", e.stringData);
        if (e.binaryData != null) {
          byte[] all;
          try (InputStream in = new android.os.ParcelFileDescriptor.AutoCloseInputStream(e.binaryData.dup())) { all = readAll(in); }
          int from = (int) Math.max(0, e.binaryDataOffset);
          int to = e.binaryDataSize > 0 ? (int) Math.min(all.length, from + e.binaryDataSize) : all.length;
          j.put("file", android.util.Base64.encodeToString(java.util.Arrays.copyOfRange(all, from, to), android.util.Base64.NO_WRAP));
        }
        es.put(j);
        // the idmap: the target's resource of that name
        int id = res.getIdentifier(e.resourceName, null, overlayInternal.targetPackageName);
        if (id == 0) throw new IOException("failed to create idmap: resource " + e.resourceName + " not found in " + overlayInternal.targetPackageName);
        ids.put(e.resourceName, id);
      }
      o.put("entries", es);
      write(frro, o.toString());
      write(idmap, new JSONObject().put("frro", frro.getAbsolutePath()).put("ids", ids).toString());
    } catch (JSONException ex) {
      throw new IOException(ex);
    } catch (IOException ex) {
      if (frro.exists() && !frro.delete()) Log.w(TAG, "Failed to delete file " + frro);
      throw ex;
    }
  }

  public void unregisterFabricatedOverlay(String overlayName) {
    ensureBaseDir();
    checkOverlayNameValid(overlayName);
    File frro = new File(mBase, overlayName + FRRO_EXTENSION), idmap = new File(mBase, overlayName + IDMAP_EXTENSION);
    if (!frro.delete()) Log.w(TAG, "Failed to delete file " + frro);
    if (!idmap.delete()) Log.w(TAG, "Failed to delete file " + idmap);
  }

  public void commit(OverlayManagerTransaction transaction) throws PackageManager.NameNotFoundException, IOException {
    Objects.requireNonNull(transaction);
    for (Iterator<Request> it = transaction.getRequests(); it.hasNext(); ) {
      Request request = it.next();
      if (request.type == TYPE_REGISTER_FABRICATED) {
        FabricatedOverlayInternal fo = Objects.requireNonNull(request.extras.getParcelable(BUNDLE_FABRICATED_OVERLAY, FabricatedOverlayInternal.class));
        if (TextUtils.isEmpty(fo.packageName)) fo.packageName = mContext.getPackageName();
        else if (!TextUtils.equals(fo.packageName, mContext.getPackageName())) {
          throw new IllegalArgumentException("Unknown package name in transaction");
        }
        registerFabricatedOverlay(fo);
      } else if (request.type == TYPE_UNREGISTER_FABRICATED) {
        OverlayIdentifier id = Objects.requireNonNull(request.overlay);
        unregisterFabricatedOverlay(id.getOverlayName());
      } else {
        throw new IllegalArgumentException("Unknown request in transaction " + request);
      }
    }
  }

  public List<OverlayInfo> getOverlayInfosForTarget(String targetPackage) {
    ensureBaseDir();
    File[] frros = mBase.listFiles((dir, name) -> name.endsWith(FRRO_EXTENSION)
        && new File(dir, name.substring(0, name.length() - FRRO_EXTENSION.length()) + IDMAP_EXTENSION).exists());
    ArrayList<OverlayInfo> out = new ArrayList<>();
    if (frros == null) return out;
    java.util.Arrays.sort(frros);
    for (File f : frros) {
      JSONObject o;
      try { o = new JSONObject(read(f)); } catch (IOException | JSONException e) { Log.w(TAG, "can't load " + f); continue; }
      if (!TextUtils.equals(targetPackage, o.optString("targetPackageName"))) continue;
      out.add(new OverlayInfo(o.optString("packageName"), o.optString("overlayName"), o.optString("targetPackageName"),
          o.optString("targetOverlayable"), null, f.getAbsolutePath(), OverlayInfo.STATE_ENABLED, UserHandle.myUserId(),
          DEFAULT_PRIORITY, true, true));
    }
    return out;
  }

  /** an overlay's values, by the ids its idmap resolved, for ApkAssets.loadOverlayFromPath */
  public static void readOverlay(String idmapPath, a2w.ResTable table, Map<String, byte[]> files) throws IOException {
    try {
      JSONObject idmap = new JSONObject(read(new File(idmapPath)));
      JSONObject frro = new JSONObject(read(new File(idmap.getString("frro"))));
      JSONObject ids = idmap.getJSONObject("ids");
      JSONArray es = frro.getJSONArray("entries");
      for (int i = 0; i < es.length(); i++) {
        JSONObject e = es.getJSONObject(i);
        int id = ids.optInt(e.getString("name"), 0);
        if (id == 0) continue;
        a2w.ResTable.Config cfg = a2w.ResTable.Config.parse(e.optString("config"));
        String s = e.has("string") ? e.getString("string") : null;
        int type = e.getInt("type");
        if (e.has("file")) {
          String ext = e.optBoolean("ninePatch") ? ".9.png" : "";
          String path = "frro/" + i + ext;
          files.put(path, android.util.Base64.decode(e.getString("file"), android.util.Base64.NO_WRAP));
          s = path;
          type = android.util.TypedValue.TYPE_STRING;
        }
        table.put(id, new a2w.ResTable.Value(cfg, type, e.optInt("data"), s));
      }
    } catch (JSONException e) {
      throw new IOException("Failed to load overlay " + idmapPath, e);
    }
  }

  private static String read(File f) throws IOException {
    try (FileInputStream in = new FileInputStream(f)) { return new String(readAll(in), StandardCharsets.UTF_8); }
  }
  private static byte[] readAll(InputStream in) throws IOException {
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    return out.toByteArray();
  }
  private static void write(File f, String s) throws IOException {
    try (FileOutputStream out = new FileOutputStream(f)) { out.write(s.getBytes(StandardCharsets.UTF_8)); }
  }
}

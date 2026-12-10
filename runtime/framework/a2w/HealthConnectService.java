package a2w;

import android.content.AttributionSource;
import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.AggregateResult;
import android.health.connect.Constants;
import android.health.connect.FetchDataOriginsPriorityOrderResponse;
import android.health.connect.HealthConnectDataState;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthPermissions;
import android.health.connect.PageTokenWrapper;
import android.health.connect.RecordIdFilter;
import android.health.connect.accesslog.AccessLog;
import android.health.connect.accesslog.AccessLogsResponseParcel;
import android.health.connect.aidl.*;
import android.health.connect.changelog.ChangeLogTokenRequest;
import android.health.connect.changelog.ChangeLogTokenResponse;
import android.health.connect.changelog.ChangeLogsRequest;
import android.health.connect.changelog.ChangeLogsResponse;
import android.health.connect.datatypes.AggregationType;
import android.health.connect.datatypes.AppInfo;
import android.health.connect.datatypes.DataOrigin;
import android.health.connect.datatypes.Record;
import android.health.connect.exportimport.IImportStatusCallback;
import android.health.connect.exportimport.IQueryDocumentProvidersCallback;
import android.health.connect.exportimport.IScheduledExportStatusCallback;
import android.health.connect.exportimport.ImportStatus;
import android.health.connect.exportimport.ScheduledExportSettings;
import android.health.connect.exportimport.ScheduledExportStatus;
import android.health.connect.internal.datatypes.InstantRecordInternal;
import android.health.connect.internal.datatypes.IntervalRecordInternal;
import android.health.connect.internal.datatypes.RecordInternal;
import android.health.connect.internal.datatypes.utils.AggregationTypeIdMapper;
import android.health.connect.internal.datatypes.utils.InternalExternalRecordConverter;
import android.health.connect.internal.datatypes.utils.RecordMapper;
import android.health.connect.internal.datatypes.utils.RecordTypePermissionCategoryMapper;
import android.health.connect.internal.datatypes.utils.RecordTypeRecordCategoryMapper;
import android.health.connect.migration.HealthConnectMigrationUiState;
import android.health.connect.migration.MigrationEntityParcel;
import android.health.connect.migration.MigrationException;
import android.health.connect.restore.BackupFileNamesSet;
import android.health.connect.restore.StageRemoteDataRequest;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.UserHandle;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import a2w.jdk.util.UUID;

/**
 * (not API) The Health Connect service (AOSP's HealthConnectServiceImpl over its SQLite tables) in process: records
 * kept by UUID (a client record id gives a name-based one, and a newer client version replaces the record), reads by
 * ids or by type, time and data origins with page tokens as AOSP encodes them, updates and deletions of the
 * caller's own records, aggregations (a2w.HealthAggregator), change logs, activity dates, priorities, retention and
 * access logs. Writing a type takes its write permission; reading other apps' data takes the read permission (an app
 * reads its own data without one). The store is kept in the system's user data.
 */
public final class HealthConnectService extends IHealthConnectService.Stub {
  static final String TAG = "HealthConnectService";
  private static HealthConnectService sInstance;
  public static synchronized HealthConnectService get() {
    if (sInstance == null) sInstance = new HealthConnectService();
    return sInstance;
  }
  private HealthConnectService() {}

  /** a record kept: the internal record (as written), its row (insertion order) and its last change */
  private static final class Row {
    RecordInternal<?> r; int rowId; long changeSeq;
  }
  /** a change: an upsert or a deletion of a record */
  private static final class Change {
    final long seq; final int type; final UUID uuid; final String pkg; final boolean deleted; final long time;
    Change(long seq, int type, UUID uuid, String pkg, boolean deleted, long time) {
      this.seq = seq; this.type = type; this.uuid = uuid; this.pkg = pkg; this.deleted = deleted; this.time = time;
    }
  }
  private static final class TokenRequest {
    final List<Integer> types; final List<String> packages; final long seq;
    TokenRequest(List<Integer> types, List<String> packages, long seq) { this.types = types; this.packages = packages; this.seq = seq; }
  }

  private final LinkedHashMap<UUID, Row> rows = new LinkedHashMap<>();
  private final ArrayList<Change> changes = new ArrayList<>();
  private final HashMap<String, TokenRequest> tokens = new HashMap<>();
  private final HashMap<Integer, List<String>> priorities = new HashMap<>();
  private final ArrayList<AccessLog> accessLogs = new ArrayList<>();
  private long seq = 1;
  private int nextRow = 1, nextToken = 1, retentionDays = 0, exportPeriodDays = 0, downloadState;
  private boolean loaded;
  private Handler handler;
  private boolean saveQueued;

  private static Context ctx() { return ActivityThread.baseContext(); }
  private synchronized Handler handler() {
    if (handler == null) {
      HandlerThread t = new HandlerThread(TAG);
      t.start();
      handler = new Handler(t.getLooper());
    }
    return handler;
  }
  private File file() {
    return new File(new File(android.os.Environment.getDataDirectory(), "system_ce/0/healthconnect"), "records");
  }

  // ---------------------------------------------------------------- errors and permissions

  private interface Op { void run() throws Exception; }
  private interface Fail { void onError(HealthConnectExceptionParcel e) throws RemoteException; }
  private void run(Fail fail, Op op) {
    handler().post(() -> {
      load();
      try {
        op.run();
      } catch (HealthConnectException e) {
        try { fail.onError(new HealthConnectExceptionParcel(e)); } catch (RemoteException ignored) { }
      } catch (SecurityException e) {
        try { fail.onError(new HealthConnectExceptionParcel(new HealthConnectException(HealthConnectException.ERROR_SECURITY, e.getMessage()))); } catch (RemoteException ignored) { }
      } catch (IllegalArgumentException e) {
        try { fail.onError(new HealthConnectExceptionParcel(new HealthConnectException(HealthConnectException.ERROR_INVALID_ARGUMENT, e.getMessage()))); } catch (RemoteException ignored) { }
      } catch (Throwable e) {
        android.util.Log.w(TAG, "Health Connect call failed", e);
        try { fail.onError(new HealthConnectExceptionParcel(new HealthConnectException(HealthConnectException.ERROR_INTERNAL, String.valueOf(e)))); } catch (RemoteException ignored) { }
      }
      queueSave();
    });
  }
  private static boolean granted(String permission) {
    return ctx().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
  }
  private static String readPermission(int recordType) {
    return HealthPermissions.getHealthReadPermission(RecordTypePermissionCategoryMapper.getHealthPermissionCategoryForRecordType(recordType));
  }
  private static String writePermission(int recordType) {
    return HealthPermissions.getHealthWritePermission(RecordTypePermissionCategoryMapper.getHealthPermissionCategoryForRecordType(recordType));
  }
  private static void enforceWrite(int recordType) {
    String p = writePermission(recordType);
    if (!granted(p)) throw new SecurityException("Caller doesn't have " + p + " to write to record type " + RecordMapper.getInstance().getRecordIdToExternalRecordClassMap().get(recordType));
  }
  private static void enforceManage() {
    if (!granted(HealthPermissions.MANAGE_HEALTH_DATA_PERMISSION)) throw new SecurityException("Requires " + HealthPermissions.MANAGE_HEALTH_DATA_PERMISSION);
  }
  private static String caller(AttributionSource source) {
    String p = source == null ? null : source.getPackageName();
    return p != null ? p : ctx().getPackageName();
  }

  // ---------------------------------------------------------------- records

  private static long timeOf(RecordInternal<?> r) {
    if (r instanceof IntervalRecordInternal) return ((IntervalRecordInternal<?>) r).getStartTimeInMillis();
    return ((InstantRecordInternal<?>) r).getTimeInMillis();
  }
  private static long localTimeOf(RecordInternal<?> r) {
    if (r instanceof IntervalRecordInternal) {
      IntervalRecordInternal<?> i = (IntervalRecordInternal<?>) r;
      return i.getStartTimeInMillis() + 1000L * i.getStartZoneOffsetInSeconds();
    }
    InstantRecordInternal<?> i = (InstantRecordInternal<?>) r;
    return i.getTimeInMillis() + 1000L * i.getZoneOffsetInSeconds();
  }
  /** AOSP's id of a record with a client record id: a name-based UUID of the package, the client id and the type */
  private static UUID uuidFor(String pkg, String clientId, int type) {
    if (clientId == null || clientId.isEmpty()) return UUID.randomUUID();
    byte[] a = pkg.getBytes(StandardCharsets.UTF_8), b = clientId.getBytes(StandardCharsets.UTF_8);
    byte[] all = new byte[a.length + b.length + 4];
    System.arraycopy(a, 0, all, 0, a.length);
    System.arraycopy(b, 0, all, a.length, b.length);
    for (int i = 0; i < 4; i++) all[a.length + b.length + i] = (byte) (type >>> (24 - 8 * i));
    return UUID.nameUUIDFromBytes(all);
  }
  private void logChange(RecordInternal<?> r, boolean deleted) {
    changes.add(new Change(seq++, r.getRecordType(), r.getUuid(), r.getPackageName(), deleted, System.currentTimeMillis()));
  }
  private Record external(RecordInternal<?> r) { return r.toExternalRecord(); }

  @Override public void insertRecords(AttributionSource source, RecordsParcel parcel, IInsertRecordsResponseCallback cb) {
    String pkg = caller(source);
    run(cb::onError, () -> {
      List<RecordInternal<?>> in = parcel.getRecords();
      for (RecordInternal<?> r : in) enforceWrite(r.getRecordType());
      ArrayList<String> ids = new ArrayList<>();
      long now = System.currentTimeMillis();
      HashSet<Integer> types = new HashSet<>();
      for (RecordInternal<?> r : in) {
        r.setPackageName(pkg);
        r.setLastModifiedTime(now);
        UUID id = uuidFor(pkg, r.getClientRecordId(), r.getRecordType());
        Row old = rows.get(id);
        if (old != null && old.r.getClientRecordVersion() > r.getClientRecordVersion()) { ids.add(id.toString()); continue; }
        r.setUuid(id);
        Row row = old != null ? old : new Row();
        if (old == null) row.rowId = nextRow++;
        row.r = r;
        rows.put(id, row);
        logChange(r, false);
        row.changeSeq = seq - 1;
        ids.add(id.toString());
        types.add(r.getRecordType());
      }
      access(pkg, types, 1);
      cb.onResult(new InsertRecordsResponseParcel(ids));
    });
  }

  @Override public void updateRecords(AttributionSource source, RecordsParcel parcel, IEmptyResponseCallback cb) {
    String pkg = caller(source);
    run(cb::onError, () -> {
      List<RecordInternal<?>> in = parcel.getRecords();
      for (RecordInternal<?> r : in) enforceWrite(r.getRecordType());
      // all or none: each must be the caller's existing record of its type
      ArrayList<UUID> ids = new ArrayList<>();
      for (RecordInternal<?> r : in) {
        UUID id = r.getUuid() != null ? r.getUuid() : r.getClientRecordId() != null ? uuidFor(pkg, r.getClientRecordId(), r.getRecordType()) : null;
        Row row = id == null ? null : rows.get(id);
        if (row == null || !row.r.getPackageName().equals(pkg) || row.r.getRecordType() != r.getRecordType()) {
          throw new HealthConnectException(HealthConnectException.ERROR_INVALID_ARGUMENT, "Record with id " + id + " not found or owned by another app");
        }
        ids.add(id);
      }
      long now = System.currentTimeMillis();
      for (int i = 0; i < in.size(); i++) {
        RecordInternal<?> r = in.get(i);
        Row row = rows.get(ids.get(i));
        r.setUuid(ids.get(i));
        r.setPackageName(pkg);
        r.setLastModifiedTime(now);
        row.r = r;
        logChange(r, false);
        row.changeSeq = seq - 1;
      }
      cb.onResult();
    });
  }

  /** the rows a read may see: the type's, of the packages (the caller's alone without the read permission) */
  private List<Row> readable(int type, List<String> packages, String pkg) {
    boolean self = !granted(readPermission(type));
    ArrayList<Row> out = new ArrayList<>();
    for (Row row : rows.values()) {
      if (row.r.getRecordType() != type) continue;
      String p = row.r.getPackageName();
      if (self ? !p.equals(pkg) : !packages.isEmpty() && !packages.contains(p)) continue;
      out.add(row);
    }
    return out;
  }

  @Override public void readRecords(AttributionSource source, ReadRecordsRequestParcel request, IReadRecordsResponseCallback cb) {
    String pkg = caller(source);
    run(cb::onError, () -> {
      int type = request.getRecordType();
      ArrayList<RecordInternal<?>> out = new ArrayList<>();
      long next = PageTokenWrapper.EMPTY_PAGE_TOKEN.encode();
      RecordIdFiltersParcel ids = request.getRecordIdFiltersParcel();
      if (ids != null) {
        boolean self = !granted(readPermission(type));
        for (RecordIdFilter f : ids.getRecordIdFilters()) {
          UUID id = f.getId() != null ? UUID.fromString(f.getId()) : uuidFor(pkg, f.getClientRecordId(), type);
          Row row = rows.get(id);
          if (row == null || row.r.getRecordType() != type || self && !row.r.getPackageName().equals(pkg)) continue;
          out.add(row.r);
        }
      } else {
        PageTokenWrapper token = PageTokenWrapper.from(request.getPageToken(), request.isAscending());
        boolean asc = token.isAscending();
        ArrayList<Row> list = new ArrayList<>();
        long start = request.getStartTime(), end = request.getEndTime();
        for (Row row : readable(type, request.getPackageFilters(), pkg)) {
          long t = request.usesLocalTimeFilter() ? localTimeOf(row.r) : timeOf(row.r);
          if (start != Constants.DEFAULT_LONG && t < start) continue;
          if (end != Constants.DEFAULT_LONG && t >= end) continue;
          list.add(row);
        }
        list.sort((a, b) -> {
          int c = Long.compare(timeOf(a.r), timeOf(b.r));
          return c != 0 ? (asc ? c : -c) : Integer.compare(a.rowId, b.rowId);
        });
        // the page token: the time of the next record, and how many of the records at that time were read
        int from = 0;
        if (token.isTimestampSet()) {
          while (from < list.size() && (asc ? timeOf(list.get(from).r) < token.timeMillis() : timeOf(list.get(from).r) > token.timeMillis())) from++;
          from += token.offset();
        }
        int size = request.getPageSize();
        int to = Math.min(list.size(), from + size);
        for (int i = from; i < to; i++) out.add(list.get(i).r);
        if (to < list.size()) {
          long t = timeOf(list.get(to).r);
          int offset = 0;
          for (int i = to - 1; i >= 0 && timeOf(list.get(i).r) == t; i--) offset++;
          next = PageTokenWrapper.of(asc, t, offset).encode();
        }
      }
      access(pkg, Collections.singleton(type), 0);
      cb.onResult(new ReadRecordsResponseParcel(new RecordsParcel(out), next));
    });
  }

  private void deleteMatching(DeleteUsingFiltersRequestParcel request, String pkg) {
    ArrayList<Row> gone = new ArrayList<>();
    if (request.usesIdFilters()) {
      for (RecordIdFilter f : request.getRecordIdFiltersParcel().getRecordIdFilters()) {
        int type = RecordMapper.getInstance().getRecordType(f.getRecordType());
        UUID id = f.getId() != null ? UUID.fromString(f.getId()) : uuidFor(pkg != null ? pkg : "", f.getClientRecordId(), type);
        Row row = rows.get(id);
        if (row != null && row.r.getRecordType() == type && (pkg == null || row.r.getPackageName().equals(pkg))) gone.add(row);
      }
    } else {
      List<Integer> types = request.getRecordTypeFilters();
      List<String> packages = request.getPackageNameFilters();
      long start = request.getStartTime(), end = request.getEndTime();
      for (Row row : rows.values()) {
        if (!types.isEmpty() && !types.contains(row.r.getRecordType())) continue;
        String p = row.r.getPackageName();
        if (pkg != null ? !p.equals(pkg) : !packages.isEmpty() && !packages.contains(p)) continue;
        long t = request.isLocalTimeFilter() ? localTimeOf(row.r) : timeOf(row.r);
        if (start != Constants.DEFAULT_LONG && t < start) continue;
        if (end != Constants.DEFAULT_LONG && t >= end) continue;
        gone.add(row);
      }
    }
    for (Row row : gone) {
      rows.remove(row.r.getUuid());
      logChange(row.r, true);
    }
  }
  @Override public void deleteUsingFiltersForSelf(AttributionSource source, DeleteUsingFiltersRequestParcel request, IEmptyResponseCallback cb) {
    String pkg = caller(source);
    run(cb::onError, () -> {
      if (request.usesIdFilters()) {
        for (RecordIdFilter f : request.getRecordIdFiltersParcel().getRecordIdFilters()) enforceWrite(RecordMapper.getInstance().getRecordType(f.getRecordType()));
      } else {
        for (int t : request.getRecordTypeFilters()) enforceWrite(t);
      }
      deleteMatching(request, pkg);
      access(pkg, new HashSet<>(request.getRecordTypeFilters()), 2);
      cb.onResult();
    });
  }
  @Override public void deleteUsingFilters(AttributionSource source, DeleteUsingFiltersRequestParcel request, IEmptyResponseCallback cb) {
    run(cb::onError, () -> {
      enforceManage();
      deleteMatching(request, null);
      cb.onResult();
    });
  }

  // ---------------------------------------------------------------- aggregations

  @Override public void aggregateRecords(AttributionSource source, AggregateDataRequestParcel request, IAggregateRecordsResponseCallback cb) {
    String pkg = caller(source);
    run(cb::onError, () -> {
      AggregationTypeIdMapper mapper = AggregationTypeIdMapper.getInstance();
      ArrayList<AggregationType<?>> types = new ArrayList<>();
      for (int id : request.getAggregateIds()) types.add(mapper.getAggregationTypeFor(id));
      // the records of the types the aggregations read, from their data origins
      HashMap<AggregationType<?>, List<Record>> recordsOf = new HashMap<>();
      for (AggregationType<?> t : types) {
        ArrayList<Record> recs = new ArrayList<>();
        for (int recordType : t.getApplicableRecordTypeIds()) {
          if (!granted(readPermission(recordType))) throw new SecurityException("Caller doesn't have " + readPermission(recordType) + " to read record type " + recordType);
          for (Row row : readable(recordType, request.getPackageFilters(), pkg)) recs.add(external(row.r));
        }
        recordsOf.put(t, recs);
      }
      boolean local = request.useLocalTimeFilter();
      long start = request.getStartTime(), end = request.getEndTime();
      ArrayList<long[]> windows = new ArrayList<>();
      if (request.getDuration() != null) {
        long step = request.getDuration().toMillis();
        for (long s = start; s < end; s += step) windows.add(new long[] {s, Math.min(end, s + step)});
      } else if (request.getPeriod() != null) {
        Period p = request.getPeriod();
        LocalDateTime s = LocalDateTime.ofEpochSecond(Math.floorDiv(start, 1000L), 0, ZoneOffset.UTC);
        LocalDateTime e = LocalDateTime.ofEpochSecond(Math.floorDiv(end, 1000L), 0, ZoneOffset.UTC);
        while (s.isBefore(e)) {
          LocalDateTime n = s.plus(p);
          if (n.isAfter(e)) n = e;
          windows.add(new long[] {s.toInstant(ZoneOffset.UTC).toEpochMilli(), n.toInstant(ZoneOffset.UTC).toEpochMilli()});
          s = n;
        }
      } else {
        windows.add(new long[] {start, end});
      }
      ArrayList<AggregateRecordsResponse<?>> responses = new ArrayList<>();
      for (long[] w : windows) {
        HashMap<Integer, AggregateResult<?>> results = new HashMap<>();
        for (AggregationType<?> t : types) {
          List<Record> recs = recordsOf.get(t);
          long ws = w[0], we = w[1];
          ZoneOffset offset = null;
          if (local) {
            // a local window: each record's own offset (AOSP filters on local times); the first record's offset is the result's
            offset = recs.isEmpty() ? ZoneOffset.UTC : offsetOf(recs.get(0));
            ws -= offset.getTotalSeconds() * 1000L;
            we -= offset.getTotalSeconds() * 1000L;
          }
          LinkedHashSet<String> origins = new LinkedHashSet<>();
          Object value = HealthAggregator.aggregate(t, recs, ws, we, origins);
          if (value == null) { results.put(mapper.getIdFor(t), null); continue; }
          @SuppressWarnings({"rawtypes", "unchecked"}) AggregateResult<?> r = new AggregateResult(value);
          r.setZoneOffset(offset != null ? offset : recs.isEmpty() ? ZoneOffset.UTC : offsetOf(recs.get(0)));
          r.setDataOrigins(new ArrayList<>(origins));
          results.put(mapper.getIdFor(t), r);
        }
        responses.add(new AggregateRecordsResponse<>(results));
      }
      AggregateDataResponseParcel p = new AggregateDataResponseParcel(responses);
      if (request.getDuration() != null) p.setDuration(request.getDuration(), request.getTimeRangeFilter());
      else if (request.getPeriod() != null) p.setPeriod(request.getPeriod(), request.getTimeRangeFilter());
      cb.onResult(p);
    });
  }
  private static ZoneOffset offsetOf(Record r) {
    if (r instanceof android.health.connect.datatypes.IntervalRecord) return ((android.health.connect.datatypes.IntervalRecord) r).getStartZoneOffset();
    if (r instanceof android.health.connect.datatypes.InstantRecord) return ((android.health.connect.datatypes.InstantRecord) r).getZoneOffset();
    return ZoneOffset.UTC;
  }

  // ---------------------------------------------------------------- change logs

  @Override public void getChangeLogToken(AttributionSource source, ChangeLogTokenRequest request, IGetChangeLogTokenCallback cb) {
    run(cb::onError, () -> {
      for (int t : request.getRecordTypesArray()) {
        if (!granted(readPermission(t))) throw new SecurityException("Caller doesn't have " + readPermission(t) + " to read record type " + t);
      }
      String token = String.valueOf(nextToken++);
      tokens.put(token, new TokenRequest(request.getRecordTypesList(), request.getPackageNamesToFilter(), seq));
      cb.onResult(new ChangeLogTokenResponse(token));
    });
  }

  @Override public void getChangeLogs(AttributionSource source, ChangeLogsRequest request, IChangeLogsResponseCallback cb) {
    run(cb::onError, () -> {
      TokenRequest t = tokens.get(request.getToken());
      if (t == null) throw new HealthConnectException(HealthConnectException.ERROR_INVALID_ARGUMENT, "Invalid token");
      ArrayList<RecordInternal<?>> upserted = new ArrayList<>();
      ArrayList<ChangeLogsResponse.DeletedLog> deleted = new ArrayList<>();
      LinkedHashSet<UUID> seen = new LinkedHashSet<>();
      long last = t.seq;
      int count = 0;
      boolean more = false;
      for (Change c : changes) {
        if (c.seq < t.seq) continue;
        if (!t.types.isEmpty() && !t.types.contains(c.type)) { last = c.seq + 1; continue; }
        if (!t.packages.isEmpty() && !t.packages.contains(c.pkg)) { last = c.seq + 1; continue; }
        if (count >= request.getPageSize()) { more = true; break; }
        last = c.seq + 1;
        count++;
        if (c.deleted) { deleted.add(new ChangeLogsResponse.DeletedLog(c.uuid.toString(), c.time)); seen.remove(c.uuid); continue; }
        seen.add(c.uuid);
      }
      for (UUID id : seen) {
        Row row = rows.get(id);
        if (row != null) upserted.add(row.r);
      }
      String next = String.valueOf(nextToken++);
      tokens.put(next, new TokenRequest(t.types, t.packages, last));
      cb.onResult(new ChangeLogsResponse(new RecordsParcel(upserted), deleted, next, more));
    });
  }

  @Override public void getActivityDates(ActivityDatesRequestParcel request, IActivityDatesResponseCallback cb) {
    run(cb::onError, () -> {
      TreeSet<LocalDate> dates = new TreeSet<>();
      HashSet<Integer> types = new HashSet<>();
      for (Class<? extends Record> c : request.getRecordTypes()) types.add(RecordMapper.getInstance().getRecordType(c));
      for (Row row : rows.values()) if (types.contains(row.r.getRecordType())) dates.add(row.r.getLocalDate());
      cb.onResult(new ActivityDatesResponseParcel(new ArrayList<>(dates)));
    });
  }

  // ---------------------------------------------------------------- apps, priorities, access logs, retention

  private void access(String pkg, Set<Integer> types, int operation) {
    if (types.isEmpty()) return;
    accessLogs.add(new AccessLog(pkg, new ArrayList<>(types), System.currentTimeMillis(), operation));
    if (accessLogs.size() > 1000) accessLogs.remove(0);
  }
  private List<String> contributors() {
    LinkedHashSet<String> s = new LinkedHashSet<>();
    for (Row row : rows.values()) s.add(row.r.getPackageName());
    return new ArrayList<>(s);
  }
  @Override public void getContributorApplicationsInfo(IApplicationInfoResponseCallback cb) {
    run(cb::onError, () -> {
      enforceManage();
      ArrayList<AppInfo> apps = new ArrayList<>();
      for (String p : contributors()) {
        CharSequence label = p;
        try { label = ctx().getPackageManager().getApplicationLabel(ctx().getPackageManager().getApplicationInfo(p, 0)); } catch (PackageManager.NameNotFoundException ignored) { }
        apps.add(new AppInfo.Builder(p, String.valueOf(label), null).build());
      }
      cb.onResult(new ApplicationInfoResponseParcel(apps));
    });
  }
  @Override public void queryAllRecordTypesInfo(IRecordTypeInfoResponseCallback cb) {
    run(cb::onError, () -> {
      enforceManage();
      HashMap<Integer, List<DataOrigin>> info = new HashMap<>();
      for (int type : RecordMapper.getInstance().getRecordIdToExternalRecordClassMap().keySet()) {
        LinkedHashSet<String> pk = new LinkedHashSet<>();
        for (Row row : rows.values()) if (row.r.getRecordType() == type) pk.add(row.r.getPackageName());
        ArrayList<DataOrigin> origins = new ArrayList<>();
        for (String p : pk) origins.add(new DataOrigin.Builder().setPackageName(p).build());
        info.put(type, origins);
      }
      cb.onResult(new RecordTypeInfoResponseParcel(info));
    });
  }
  @Override public void queryAccessLogs(String packageName, IAccessLogsResponseCallback cb) {
    run(cb::onError, () -> {
      enforceManage();
      cb.onResult(new AccessLogsResponseParcel(new ArrayList<>(accessLogs)));
    });
  }
  @Override public void getCurrentPriority(String packageName, int category, IGetPriorityResponseCallback cb) {
    run(cb::onError, () -> {
      enforceManage();
      List<String> order = priorities.get(category);
      if (order == null) order = contributors();
      ArrayList<DataOrigin> origins = new ArrayList<>();
      for (String p : order) origins.add(new DataOrigin.Builder().setPackageName(p).build());
      cb.onResult(new GetPriorityResponseParcel(new FetchDataOriginsPriorityOrderResponse(origins)));
    });
  }
  @Override public void updatePriority(String packageName, UpdatePriorityRequestParcel request, IEmptyResponseCallback cb) {
    run(cb::onError, () -> {
      enforceManage();
      priorities.put(request.getDataCategory(), new ArrayList<>(request.getPackagePriorityOrder()));
      cb.onResult();
    });
  }
  @Override public void setRecordRetentionPeriodInDays(int days, UserHandle user, IEmptyResponseCallback cb) {
    run(cb::onError, () -> {
      enforceManage();
      retentionDays = days;
      cb.onResult();
    });
  }
  @Override public int getRecordRetentionPeriodInDays(UserHandle user) {
    enforceManage();
    return retentionDays;
  }

  // ---------------------------------------------------------------- permissions (the runtime's grants)

  private static List<String> declaredHealthPermissions(String pkg) {
    ArrayList<String> out = new ArrayList<>();
    try {
      android.content.pm.PackageInfo pi = ctx().getPackageManager().getPackageInfo(pkg, PackageManager.GET_PERMISSIONS);
      if (pi.requestedPermissions != null) for (String p : pi.requestedPermissions) if (p.startsWith("android.permission.health.")) out.add(p);
    } catch (PackageManager.NameNotFoundException ignored) { }
    return out;
  }
  @Override public void grantHealthPermission(String packageName, String permissionName, UserHandle user) {
    if (!granted(HealthPermissions.MANAGE_HEALTH_PERMISSIONS)) throw new SecurityException("Requires " + HealthPermissions.MANAGE_HEALTH_PERMISSIONS);
    android.app.UiAutomation.a2w$grant(permissionName);
  }
  @Override public void revokeHealthPermission(String packageName, String permissionName, String reason, UserHandle user) {
    if (!granted(HealthPermissions.MANAGE_HEALTH_PERMISSIONS)) throw new SecurityException("Requires " + HealthPermissions.MANAGE_HEALTH_PERMISSIONS);
    android.app.UiAutomation.a2w$revoke(permissionName);
  }
  @Override public void revokeAllHealthPermissions(String packageName, String reason, UserHandle user) {
    for (String p : declaredHealthPermissions(packageName)) revokeHealthPermission(packageName, p, reason, user);
  }
  @Override public List<String> getGrantedHealthPermissions(String packageName, UserHandle user) {
    ArrayList<String> out = new ArrayList<>();
    for (String p : declaredHealthPermissions(packageName)) if (granted(p)) out.add(p);
    return out;
  }
  @Override public Map getHealthPermissionsFlags(String packageName, UserHandle user, List<String> permissions) {
    HashMap<String, Integer> out = new HashMap<>();
    for (String p : permissions) out.put(p, 0);
    return out;
  }
  @Override public void setHealthPermissionsUserFixedFlagValue(String packageName, UserHandle user, List<String> permissions, boolean value) { }
  @Override public long getHistoricalAccessStartDateInMilliseconds(String packageName, UserHandle user) {
    try {
      long installed = ctx().getPackageManager().getPackageInfo(packageName, 0).firstInstallTime;
      return installed - Duration.ofDays(30).toMillis();
    } catch (PackageManager.NameNotFoundException e) {
      return Constants.DEFAULT_LONG;
    }
  }

  // ---------------------------------------------------------------- migration, backup, export (the system's)

  private void migration(IMigrationCallback cb) {
    handler().post(() -> {
      try {
        if (!granted("android.permission.MIGRATE_HEALTH_CONNECT_DATA")) {
          cb.onError(new MigrationException("Caller doesn't have the permission to migrate", MigrationException.ERROR_INTERNAL, null));
        } else {
          cb.onSuccess();
        }
      } catch (RemoteException ignored) { }
    });
  }
  @Override public void startMigration(String packageName, IMigrationCallback cb) { migration(cb); }
  @Override public void finishMigration(String packageName, IMigrationCallback cb) { migration(cb); }
  @Override public void writeMigrationData(String packageName, MigrationEntityParcel parcel, IMigrationCallback cb) { migration(cb); }
  @Override public void insertMinDataMigrationSdkExtensionVersion(String packageName, int requiredSdkExtension, IMigrationCallback cb) { migration(cb); }
  @Override public void stageAllHealthConnectRemoteData(StageRemoteDataRequest request, UserHandle user, IDataStagingFinishedCallback cb) {
    handler().post(() -> { try { cb.onResult(); } catch (RemoteException ignored) { } });
  }
  @Override public void getAllDataForBackup(StageRemoteDataRequest request, UserHandle user) { }
  @Override public BackupFileNamesSet getAllBackupFileNames(boolean forDeviceToDevice) { return new BackupFileNamesSet(new HashSet<>()); }
  @Override public void deleteAllStagedRemoteData(UserHandle user) { }
  @Override public void updateDataDownloadState(int state) { downloadState = state; }
  @Override public void getHealthConnectDataState(IGetHealthConnectDataStateCallback cb) {
    run(cb::onError, () -> cb.onResult(new HealthConnectDataState(HealthConnectDataState.RESTORE_STATE_IDLE, HealthConnectDataState.RESTORE_ERROR_NONE,
        HealthConnectDataState.MIGRATION_STATE_IDLE)));
  }
  @Override public void getHealthConnectMigrationUiState(IGetHealthConnectMigrationUiStateCallback cb) {
    run(cb::onError, () -> cb.onResult(new HealthConnectMigrationUiState(HealthConnectMigrationUiState.MIGRATION_UI_STATE_IDLE)));
  }
  @Override public void configureScheduledExport(ScheduledExportSettings settings, UserHandle user) {
    enforceManage();
    if (settings != null) exportPeriodDays = settings.getPeriodInDays();
  }
  @Override public int getScheduledExportPeriodInDays(UserHandle user) { enforceManage(); return exportPeriodDays; }
  @Override public void queryDocumentProviders(UserHandle user, IQueryDocumentProvidersCallback cb) {
    run(cb::onError, () -> cb.onResult(new ArrayList<>()));
  }
  @Override public void getScheduledExportStatus(UserHandle user, IScheduledExportStatusCallback cb) {
    run(cb::onError, () -> cb.onResult(new ScheduledExportStatus(null, android.health.connect.HealthConnectManager.DATA_EXPORT_ERROR_NONE, exportPeriodDays)));
  }
  @Override public void setLowerRateLimitsForTesting(boolean enabled) { }
  @Override public void getImportStatus(UserHandle user, IImportStatusCallback cb) {
    run(cb::onError, () -> cb.onResult(new ImportStatus(ImportStatus.DATA_IMPORT_ERROR_NONE, false)));
  }
  @Override public void runImport(UserHandle user, Uri file) { enforceManage(); }
  /** personal health records came after Android 15 */
  @Override public void readMedicalResources(AttributionSource source, MedicalIdFiltersParcel filters, IReadMedicalResourcesResponseCallback cb) {
    run(cb::onError, () -> { throw new HealthConnectException(HealthConnectException.ERROR_UNSUPPORTED_OPERATION, "Medical resources are not supported"); });
  }

  // ---------------------------------------------------------------- persistence

  private void queueSave() {
    if (saveQueued) return;
    saveQueued = true;
    handler().postDelayed(() -> { saveQueued = false; save(); }, 1000);
  }
  private void load() {
    if (loaded) return;
    loaded = true;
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
        int type = p.readInt();
        Row row = new Row();
        row.rowId = p.readInt();
        row.changeSeq = p.readLong();
        RecordInternal<?> r = InternalExternalRecordConverter.getInstance().newInternalRecord(type);
        r.populateUsing(p);
        row.r = r;
        rows.put(r.getUuid(), row);
        nextRow = Math.max(nextRow, row.rowId + 1);
        seq = Math.max(seq, row.changeSeq + 1);
      }
    } catch (IOException | RuntimeException e) {
      android.util.Log.w(TAG, "Unable to read the Health Connect records", e);
    } finally {
      p.recycle();
    }
  }
  private void save() {
    File f = file();
    Parcel p = Parcel.obtain();
    try {
      p.writeInt(1);
      p.writeInt(rows.size());
      for (Row row : rows.values()) {
        p.writeInt(row.r.getRecordType());
        p.writeInt(row.rowId);
        p.writeLong(row.changeSeq);
        row.r.writeToParcel(p);
      }
      File dir = f.getParentFile();
      if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
      try (FileOutputStream out = new FileOutputStream(f)) { out.write(p.marshall()); }
    } catch (IOException | RuntimeException e) {
      android.util.Log.w(TAG, "Unable to write the Health Connect records", e);
    } finally {
      p.recycle();
    }
  }
}

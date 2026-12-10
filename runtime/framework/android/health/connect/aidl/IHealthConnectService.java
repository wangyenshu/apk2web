// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/aidl/IHealthConnectService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.health.connect.aidl;

import android.content.AttributionSource;
import android.health.connect.aidl.ActivityDatesRequestParcel;
import android.health.connect.aidl.AggregateDataRequestParcel;
import android.health.connect.aidl.DeleteUsingFiltersRequestParcel;
import android.health.connect.aidl.IAccessLogsResponseCallback;
import android.health.connect.aidl.IActivityDatesResponseCallback;
import android.health.connect.aidl.IAggregateRecordsResponseCallback;
import android.health.connect.aidl.IApplicationInfoResponseCallback;
import android.health.connect.aidl.IChangeLogsResponseCallback;
import android.health.connect.aidl.IDataStagingFinishedCallback;
import android.health.connect.aidl.IEmptyResponseCallback;
import android.health.connect.aidl.IGetChangeLogTokenCallback;
import android.health.connect.aidl.IGetHealthConnectDataStateCallback;
import android.health.connect.aidl.IGetHealthConnectMigrationUiStateCallback;
import android.health.connect.aidl.IGetPriorityResponseCallback;
import android.health.connect.aidl.IInsertRecordsResponseCallback;
import android.health.connect.aidl.IMigrationCallback;
import android.health.connect.aidl.IReadMedicalResourcesResponseCallback;
import android.health.connect.aidl.IReadRecordsResponseCallback;
import android.health.connect.aidl.IRecordTypeInfoResponseCallback;
import android.health.connect.aidl.MedicalIdFiltersParcel;
import android.health.connect.aidl.ReadRecordsRequestParcel;
import android.health.connect.aidl.RecordsParcel;
import android.health.connect.aidl.UpdatePriorityRequestParcel;
import android.health.connect.changelog.ChangeLogTokenRequest;
import android.health.connect.changelog.ChangeLogsRequest;
import android.health.connect.exportimport.IImportStatusCallback;
import android.health.connect.exportimport.IQueryDocumentProvidersCallback;
import android.health.connect.exportimport.IScheduledExportStatusCallback;
import android.health.connect.exportimport.ScheduledExportSettings;
import android.health.connect.migration.MigrationEntity;
import android.health.connect.migration.MigrationEntityParcel;
import android.health.connect.restore.BackupFileNamesSet;
import android.health.connect.restore.StageRemoteDataRequest;
import android.net.Uri;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.UserHandle;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IHealthConnectService extends android.os.IInterface {
  void grantHealthPermission(String packageName, String permissionName, UserHandle user) throws RemoteException;
  void revokeHealthPermission(String packageName, String permissionName, String reason, UserHandle user) throws RemoteException;
  void revokeAllHealthPermissions(String packageName, String reason, UserHandle user) throws RemoteException;
  List<String> getGrantedHealthPermissions(String packageName, UserHandle user) throws RemoteException;
  Map getHealthPermissionsFlags(String packageName, UserHandle user, List<String> permissions) throws RemoteException;
  void setHealthPermissionsUserFixedFlagValue(String packageName, UserHandle user, List<String> permissions, boolean value) throws RemoteException;
  long getHistoricalAccessStartDateInMilliseconds(String packageName, UserHandle user) throws RemoteException;
  void insertRecords(AttributionSource attributionSource, RecordsParcel recordsParcel, IInsertRecordsResponseCallback callback) throws RemoteException;
  void aggregateRecords(AttributionSource attributionSource, AggregateDataRequestParcel request, IAggregateRecordsResponseCallback callback) throws RemoteException;
  void readRecords(AttributionSource attributionSource, ReadRecordsRequestParcel request, IReadRecordsResponseCallback callback) throws RemoteException;
  void updateRecords(AttributionSource attributionSource, RecordsParcel recordsParcel, IEmptyResponseCallback callback) throws RemoteException;
  void getChangeLogToken(AttributionSource attributionSource, ChangeLogTokenRequest request, IGetChangeLogTokenCallback callback) throws RemoteException;
  void getChangeLogs(AttributionSource attributionSource, ChangeLogsRequest token, IChangeLogsResponseCallback callback) throws RemoteException;
  void deleteUsingFilters(AttributionSource attributionSource, DeleteUsingFiltersRequestParcel request, IEmptyResponseCallback callback) throws RemoteException;
  void deleteUsingFiltersForSelf(AttributionSource attributionSource, DeleteUsingFiltersRequestParcel request, IEmptyResponseCallback callback) throws RemoteException;
  void getCurrentPriority(String packageName, int permissionCategory, IGetPriorityResponseCallback callback) throws RemoteException;
  void updatePriority(String packageName, UpdatePriorityRequestParcel request, IEmptyResponseCallback callback) throws RemoteException;
  void setRecordRetentionPeriodInDays(int days, UserHandle userHandle, IEmptyResponseCallback callback) throws RemoteException;
  int getRecordRetentionPeriodInDays(UserHandle userHandle) throws RemoteException;
  void getContributorApplicationsInfo(IApplicationInfoResponseCallback callback) throws RemoteException;
  void queryAllRecordTypesInfo(IRecordTypeInfoResponseCallback callback) throws RemoteException;
  void queryAccessLogs(String packageName, IAccessLogsResponseCallback callback) throws RemoteException;
  void getActivityDates(ActivityDatesRequestParcel recordTypes, IActivityDatesResponseCallback callback) throws RemoteException;
  void startMigration(String packageName, IMigrationCallback callback) throws RemoteException;
  void finishMigration(String packageName, IMigrationCallback callback) throws RemoteException;
  void writeMigrationData(String packageName, MigrationEntityParcel parcel, IMigrationCallback callback) throws RemoteException;
  void insertMinDataMigrationSdkExtensionVersion(String packageName, int requiredSdkExtension, IMigrationCallback callback) throws RemoteException;
  void stageAllHealthConnectRemoteData(StageRemoteDataRequest stageRemoteDataRequest, UserHandle userHandle, IDataStagingFinishedCallback callback) throws RemoteException;
  void getAllDataForBackup(StageRemoteDataRequest stageRemoteDataRequest, UserHandle userHandle) throws RemoteException;
  BackupFileNamesSet getAllBackupFileNames(boolean forDeviceToDevice) throws RemoteException;
  void deleteAllStagedRemoteData(UserHandle userHandle) throws RemoteException;
  void updateDataDownloadState(int downloadState) throws RemoteException;
  void getHealthConnectDataState(IGetHealthConnectDataStateCallback callback) throws RemoteException;
  void getHealthConnectMigrationUiState(IGetHealthConnectMigrationUiStateCallback callback) throws RemoteException;
  void configureScheduledExport(ScheduledExportSettings settings, UserHandle userHandle) throws RemoteException;
  int getScheduledExportPeriodInDays(UserHandle userHandle) throws RemoteException;
  void queryDocumentProviders(UserHandle userHandle, IQueryDocumentProvidersCallback callback) throws RemoteException;
  void getScheduledExportStatus(UserHandle userHandle, IScheduledExportStatusCallback callback) throws RemoteException;
  void setLowerRateLimitsForTesting(boolean enabled) throws RemoteException;
  void getImportStatus(UserHandle userHandle, IImportStatusCallback callback) throws RemoteException;
  void runImport(UserHandle userHandle, Uri file) throws RemoteException;
  void readMedicalResources(AttributionSource attributionSource, MedicalIdFiltersParcel medicalIdFiltersParcel, IReadMedicalResourcesResponseCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IHealthConnectService {
    public static final String DESCRIPTOR = "android.health.connect.aidl.IHealthConnectService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IHealthConnectService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IHealthConnectService ? (IHealthConnectService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/aidl/IAppSearchManager.aidl (Apache License 2.0):
// the AIDL interface as Java, for in-process binders (Stub.asInterface returns the local object).

package android.app.appsearch.aidl;

import android.os.RemoteException;

/** @hide */
public interface IAppSearchManager extends android.os.IInterface {
  void initialize(InitializeAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void setSchema(SetSchemaAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void getSchema(GetSchemaAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void getNamespaces(GetNamespacesAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void putDocuments(PutDocumentsAidlRequest request, IAppSearchBatchResultCallback callback) throws RemoteException;
  void getDocuments(GetDocumentsAidlRequest request, IAppSearchBatchResultCallback callback) throws RemoteException;
  void search(SearchAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void globalSearch(GlobalSearchAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void getNextPage(GetNextPageAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void invalidateNextPageToken(InvalidateNextPageTokenAidlRequest request) throws RemoteException;
  void writeSearchResultsToFile(WriteSearchResultsToFileAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void putDocumentsFromFile(PutDocumentsFromFileAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void searchSuggestion(SearchSuggestionAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void reportUsage(ReportUsageAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void removeByDocumentId(RemoveByDocumentIdAidlRequest request, IAppSearchBatchResultCallback callback) throws RemoteException;
  void removeByQuery(RemoveByQueryAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void getStorageInfo(GetStorageInfoAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;
  void persistToDisk(PersistToDiskAidlRequest request) throws RemoteException;
  AppSearchResultParcel registerObserverCallback(RegisterObserverCallbackAidlRequest request, IAppSearchObserverProxy observerProxy) throws RemoteException;
  AppSearchResultParcel unregisterObserverCallback(UnregisterObserverCallbackAidlRequest request, IAppSearchObserverProxy observerProxy) throws RemoteException;
  void executeAppFunction(ExecuteAppFunctionAidlRequest request, IAppSearchResultCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IAppSearchManager {
    public static final String DESCRIPTOR = "android.app.appsearch.aidl.IAppSearchManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IAppSearchManager asInterface(android.os.IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IAppSearchManager ? (IAppSearchManager) i : null;
    }
    @Override public android.os.IBinder asBinder() { return this; }
  }
}

# android.app.sdksandbox

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## AppOwnedSdkSandboxInterface — framework; API 35+ (5 +, 0 *, 1 ~, 0 -)

```
+ AppOwnedSdkSandboxInterface(String, long, IBinder)  [API 35+]
+ CREATOR [field]  [API 35+]
~ describeContents(): int  [API 35+]
+ getInterface(): IBinder  [API 35+]
+ getName(): String  [API 35+]
+ getVersion(): long  [API 35+]
+ writeToParcel(Parcel, int): void  [API 35+]
```

## LoadSdkException — framework; API 34+ (4 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 34+]
+ LoadSdkException(Throwable, Bundle)  [API 34+]
~ describeContents(): int  [API 34+]
+ getExtraInformation(): Bundle  [API 34+]
+ getLoadSdkErrorCode(): int  [API 34+]
+ writeToParcel(Parcel, int): void  [API 34+]
```

## RequestSurfacePackageException — framework; API 34+, deprecated in 35 (5 +, 0 *, 0 ~, 0 -)

```
+ RequestSurfacePackageException(int, String)  [API 34+, deprecated in 35]
+ RequestSurfacePackageException(int, String, Throwable)  [API 34+, deprecated in 35]
+ RequestSurfacePackageException(int, String, Throwable, Bundle)  [API 34+, deprecated in 35]
+ getExtraErrorInformation(): Bundle  [API 34+, deprecated in 35]
+ getRequestSurfacePackageErrorCode(): int  [API 34+, deprecated in 35]
```

## SandboxedSdk — framework; API 34+ (4 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 34+]
+ SandboxedSdk(IBinder)  [API 34+]
~ describeContents(): int  [API 34+]
+ getInterface(): IBinder  [API 34+]
+ getSharedLibraryInfo(): SharedLibraryInfo  [API 34+]
+ writeToParcel(Parcel, int): void  [API 34+]
```

## SandboxedSdkProvider — framework; API 34+ (5 +, 0 *, 1 ~, 0 -)

```
+ SandboxedSdkProvider()  [API 34+]
+ attachContext(Context): void  [API 34+]
~ beforeUnloadSdk(): void  [API 34+]
+ getContext(): Context  [API 34+]
+ getView(Context, Bundle, int, int): View  [API 34+, deprecated in 35]
+ onLoadSdk(Bundle): SandboxedSdk  [API 34+]
```

## SdkSandboxManager — framework; API 33+ (13 +, 0 *, 1 ~, 0 -)

```
+ addSdkSandboxProcessDeathCallback(Executor, SdkSandboxManager.SdkSandboxProcessDeathCallback): void  [API 34+]
+ addSyncedSharedPreferencesKeys(Set): void  [API 34+]
+ getAppOwnedSdkSandboxInterfaces(): List  [API 35+]
+ getSandboxedSdks(): List  [API 34+]
~ getSdkSandboxState(): int [static]  [API 33+]
+ getSyncedSharedPreferencesKeys(): Set  [API 34+]
+ loadSdk(String, Bundle, Executor, OutcomeReceiver): void  [API 34+]
+ registerAppOwnedSdkSandboxInterface(AppOwnedSdkSandboxInterface): void  [API 35+]
+ removeSdkSandboxProcessDeathCallback(SdkSandboxManager.SdkSandboxProcessDeathCallback): void  [API 34+]
+ removeSyncedSharedPreferencesKeys(Set): void  [API 34+]
+ requestSurfacePackage(String, Bundle, Executor, OutcomeReceiver): void  [API 34+, deprecated in 35]
+ startSdkSandboxActivity(Activity, IBinder): void  [API 34+]
+ unloadSdk(String): void  [API 34+]
+ unregisterAppOwnedSdkSandboxInterface(String): void  [API 35+]
```

## SdkSandboxManager.SdkSandboxProcessDeathCallback — framework; API 34+ (1 +, 0 *, 0 ~, 0 -)

```
+ onSdkSandboxDied(): void  [API 34+]
```


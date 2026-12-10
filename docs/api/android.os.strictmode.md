# android.os.strictmode

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## CleartextNetworkViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## ContentUriWithoutPermissionViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## CredentialProtectedWhileLockedViolation — framework; API 29+ (0 +, 0 *, 0 ~, 0 -)

## CustomViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## DiskReadViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## DiskWriteViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## ExplicitGcViolation — framework; API 34+ (0 +, 0 *, 0 ~, 0 -)

## FileUriExposedViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## ImplicitDirectBootViolation — framework; API 29+ (0 +, 0 *, 0 ~, 0 -)

## IncorrectContextUseViolation — framework; API 31+ (1 +, 0 *, 0 ~, 0 -)

```
+ IncorrectContextUseViolation(String, Throwable)  [API 31+]
```

## InstanceCountViolation — framework; API 28+ (1 +, 0 *, 0 ~, 0 -)

```
+ getNumberOfInstances(): long  [API 28+]
```

## IntentReceiverLeakedViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## LeakedClosableViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## NetworkViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## NonSdkApiUsedViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## ResourceMismatchViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## ServiceConnectionLeakedViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## SqliteObjectLeakedViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## UnbufferedIoViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## UnsafeIntentLaunchViolation — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ UnsafeIntentLaunchViolation(Intent)  [API 31+]
+ getIntent(): Intent  [API 31+]
```

## UntaggedSocketViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

## Violation — framework; API 28+ (4 +, 0 *, 0 ~, 0 -)

```
+ fillInStackTrace(): Throwable  [API 28+]
+ hashCode(): int  [API 28+]
+ initCause(Throwable): Throwable  [API 28+]
+ setStackTrace(StackTraceElement[]): void  [API 28+]
```

## WebViewMethodCalledOnWrongThreadViolation — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)


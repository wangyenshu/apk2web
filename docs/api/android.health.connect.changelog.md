# android.health.connect.changelog

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## ChangeLogTokenRequest — framework; API 34+ (3 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 34+]
~ describeContents(): int  [API 34+]
+ getDataOriginFilters(): Set  [API 34+]
+ getRecordTypes(): Set  [API 34+]
+ writeToParcel(Parcel, int): void  [API 34+]
```

## ChangeLogTokenRequest.Builder — framework; API 34+ (4 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 34+]
+ addDataOriginFilter(DataOrigin): ChangeLogTokenRequest.Builder  [API 34+]
+ addRecordType(Class): ChangeLogTokenRequest.Builder  [API 34+]
+ build(): ChangeLogTokenRequest  [API 34+]
```

## ChangeLogTokenResponse — framework; API 34+ (2 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 34+]
~ describeContents(): int  [API 34+]
+ getToken(): String  [API 34+]
+ writeToParcel(Parcel, int): void  [API 34+]
```

## ChangeLogsRequest — framework; API 34+ (3 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 34+]
~ describeContents(): int  [API 34+]
+ getPageSize(): int  [API 34+]
+ getToken(): String  [API 34+]
+ writeToParcel(Parcel, int): void  [API 34+]
```

## ChangeLogsRequest.Builder — framework; API 34+ (3 +, 0 *, 0 ~, 0 -)

```
+ Builder(String)  [API 34+]
+ build(): ChangeLogsRequest  [API 34+]
+ setPageSize(int): ChangeLogsRequest.Builder  [API 34+]
```

## ChangeLogsResponse — framework; API 34+ (5 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 34+]
~ describeContents(): int  [API 34+]
+ getDeletedLogs(): List  [API 34+]
+ getNextChangesToken(): String  [API 34+]
+ getUpsertedRecords(): List  [API 34+]
+ hasMorePages(): boolean  [API 34+]
+ writeToParcel(Parcel, int): void  [API 34+]
```

## ChangeLogsResponse.DeletedLog — framework; API 34+ (3 +, 0 *, 0 ~, 0 -)

```
+ DeletedLog(String, long)  [API 34+]
+ getDeletedRecordId(): String  [API 34+]
+ getDeletedTime(): Instant  [API 34+]
```


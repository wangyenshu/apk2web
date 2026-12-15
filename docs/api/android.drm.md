# android.drm

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## DrmConvertedStatus — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ DrmConvertedStatus(int, byte[], int)  [API 11+, deprecated in 30]
+ convertedData [field]  [API 11+, deprecated in 30]
+ offset [field]  [API 11+, deprecated in 30]
+ statusCode [field]  [API 11+, deprecated in 30]
```

## DrmErrorEvent — framework; API 11+, deprecated in 30 (2 +, 0 *, 0 ~, 0 -)

```
+ DrmErrorEvent(int, int, String)  [API 11+, deprecated in 30]
+ DrmErrorEvent(int, int, String, HashMap)  [API 12+, deprecated in 30]
```

## DrmEvent — framework; API 11+, deprecated in 30 (6 +, 0 *, 0 ~, 0 -)

```
+ DrmEvent(int, int, String)  [API 11+, deprecated in 30]
+ DrmEvent(int, int, String, HashMap)  [API 12+, deprecated in 30]
+ getAttribute(String): Object  [API 12+, deprecated in 30]
+ getMessage(): String  [API 11+, deprecated in 30]
+ getType(): int  [API 11+, deprecated in 30]
+ getUniqueId(): int  [API 11+, deprecated in 30]
```

## DrmInfo — framework; API 11+, deprecated in 30 (9 +, 0 *, 0 ~, 0 -)

```
+ DrmInfo(int, String, String)  [API 11+, deprecated in 30]
+ DrmInfo(int, byte[], String)  [API 11+, deprecated in 30]
+ get(String): Object  [API 11+, deprecated in 30]
+ getData(): byte[]  [API 11+, deprecated in 30]
+ getInfoType(): int  [API 11+, deprecated in 30]
+ getMimeType(): String  [API 11+, deprecated in 30]
+ iterator(): Iterator  [API 11+, deprecated in 30]
+ keyIterator(): Iterator  [API 11+, deprecated in 30]
+ put(String, Object): void  [API 11+, deprecated in 30]
```

## DrmInfoEvent — framework; API 11+, deprecated in 30 (2 +, 0 *, 0 ~, 0 -)

```
+ DrmInfoEvent(int, int, String)  [API 11+, deprecated in 30]
+ DrmInfoEvent(int, int, String, HashMap)  [API 12+, deprecated in 30]
```

## DrmInfoRequest — framework; API 11+, deprecated in 30 (7 +, 0 *, 0 ~, 0 -)

```
+ DrmInfoRequest(int, String)  [API 11+, deprecated in 30]
+ get(String): Object  [API 11+, deprecated in 30]
+ getInfoType(): int  [API 11+, deprecated in 30]
+ getMimeType(): String  [API 11+, deprecated in 30]
+ iterator(): Iterator  [API 11+, deprecated in 30]
+ keyIterator(): Iterator  [API 11+, deprecated in 30]
+ put(String, Object): void  [API 11+, deprecated in 30]
```

## DrmInfoStatus — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ DrmInfoStatus(int, int, ProcessedData, String)  [API 11+, deprecated in 30]
+ data [field]  [API 11+, deprecated in 30]
+ infoType [field]  [API 11+, deprecated in 30]
+ mimeType [field]  [API 11+, deprecated in 30]
+ statusCode [field]  [API 11+, deprecated in 30]
```

## DrmManagerClient — framework; API 11+, deprecated in 30 (33 +, 0 *, 0 ~, 0 -)

```
+ DrmManagerClient(Context)  [API 11+, deprecated in 30]
+ acquireDrmInfo(DrmInfoRequest): DrmInfo  [API 11+, deprecated in 30]
+ acquireRights(DrmInfoRequest): int  [API 11+, deprecated in 30]
+ canHandle(String, String): boolean  [API 11+, deprecated in 30]
+ canHandle(Uri, String): boolean  [API 11+, deprecated in 30]
+ checkRightsStatus(String): int  [API 11+, deprecated in 30]
+ checkRightsStatus(String, int): int  [API 11+, deprecated in 30]
+ checkRightsStatus(Uri): int  [API 11+, deprecated in 30]
+ checkRightsStatus(Uri, int): int  [API 11+, deprecated in 30]
+ close(): void  [API 11+]
+ closeConvertSession(int): DrmConvertedStatus  [API 11+, deprecated in 30]
+ convertData(int, byte[]): DrmConvertedStatus  [API 11+, deprecated in 30]
+ finalize(): void  [API 11+]
+ getAvailableDrmEngines(): String[]  [API 11+, deprecated in 30]
+ getAvailableDrmSupportInfo(): Collection  [API 30+, deprecated in 30]
+ getConstraints(String, int): ContentValues  [API 11+, deprecated in 30]
+ getConstraints(Uri, int): ContentValues  [API 11+, deprecated in 30]
+ getDrmObjectType(String, String): int  [API 11+, deprecated in 30]
+ getDrmObjectType(Uri, String): int  [API 11+, deprecated in 30]
+ getMetadata(String): ContentValues  [API 11+, deprecated in 30]
+ getMetadata(Uri): ContentValues  [API 11+, deprecated in 30]
+ getOriginalMimeType(String): String  [API 11+, deprecated in 30]
+ getOriginalMimeType(Uri): String  [API 11+, deprecated in 30]
+ openConvertSession(String): int  [API 11+, deprecated in 30]
+ processDrmInfo(DrmInfo): int  [API 11+, deprecated in 30]
+ release(): void  [API 16+, deprecated in 24]
+ removeAllRights(): int  [API 11+, deprecated in 30]
+ removeRights(String): int  [API 11+, deprecated in 30]
+ removeRights(Uri): int  [API 11+, deprecated in 30]
+ saveRights(DrmRights, String, String): int  [API 11+, deprecated in 30]
+ setOnErrorListener(DrmManagerClient.OnErrorListener): void  [API 11+, deprecated in 30]
+ setOnEventListener(DrmManagerClient.OnEventListener): void  [API 11+, deprecated in 30]
+ setOnInfoListener(DrmManagerClient.OnInfoListener): void  [API 11+, deprecated in 30]
```

## DrmManagerClient.OnErrorListener — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ onError(DrmManagerClient, DrmErrorEvent): void  [API 11+, deprecated in 30]
```

## DrmManagerClient.OnEventListener — framework; API 11+, deprecated in 30 (2 +, 0 *, 0 ~, 0 -)

```
+ onEvent(DrmManagerClient, DrmEvent): void  [API 12+, deprecated in 30]
+ onEvent(DrmManagerClient, DrmEvent, HashMap): void  [API 11-11, removed in 12]
```

## DrmManagerClient.OnInfoListener — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ onInfo(DrmManagerClient, DrmInfoEvent): void  [API 11+, deprecated in 30]
```

## DrmRights — framework; API 11+, deprecated in 30 (9 +, 0 *, 0 ~, 0 -)

```
+ DrmRights(File, String)  [API 11+, deprecated in 30]
+ DrmRights(ProcessedData, String)  [API 11+, deprecated in 30]
+ DrmRights(String, String)  [API 11+, deprecated in 30]
+ DrmRights(String, String, String)  [API 11+, deprecated in 30]
+ DrmRights(String, String, String, String)  [API 11+, deprecated in 30]
+ getAccountId(): String  [API 11+, deprecated in 30]
+ getData(): byte[]  [API 11+, deprecated in 30]
+ getMimeType(): String  [API 11+, deprecated in 30]
+ getSubscriptionId(): String  [API 11+, deprecated in 30]
```

## DrmStore — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ DrmStore()  [API 11+, deprecated in 16]
```

## DrmStore.Action — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ Action()  [API 11+, deprecated in 16]
```

## DrmStore.ConstraintsColumns — framework; API 11+, deprecated in 30 (0 +, 0 *, 0 ~, 0 -)

## DrmStore.DrmObjectType — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ DrmObjectType()  [API 11+, deprecated in 16]
```

## DrmStore.Playback — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ Playback()  [API 11+, deprecated in 16]
```

## DrmStore.RightsStatus — framework; API 11+, deprecated in 30 (1 +, 0 *, 0 ~, 0 -)

```
+ RightsStatus()  [API 11+, deprecated in 16]
```

## DrmSupportInfo — framework; API 11+, deprecated in 30 (10 +, 0 *, 0 ~, 0 -)

```
+ DrmSupportInfo()  [API 11+, deprecated in 30]
+ addFileSuffix(String): void  [API 11+, deprecated in 30]
+ addMimeType(String): void  [API 11+, deprecated in 30]
+ equals(Object): boolean  [API 11+]
+ getDescriprition(): String  [API 11+, deprecated in 16]
+ getDescription(): String  [API 16+, deprecated in 30]
+ getFileSuffixIterator(): Iterator  [API 11+, deprecated in 30]
+ getMimeTypeIterator(): Iterator  [API 11+, deprecated in 30]
+ hashCode(): int  [API 11+]
+ setDescription(String): void  [API 11+, deprecated in 30]
```

## DrmUtils — framework; API 11+, deprecated in 30 (2 +, 0 *, 0 ~, 0 -)

```
+ DrmUtils()  [API 11+, deprecated in 30]
+ getExtendedMetadataParser(byte[]): DrmUtils.ExtendedMetadataParser [static]  [API 11+, deprecated in 30]
```

## DrmUtils.ExtendedMetadataParser — framework; API 11+, deprecated in 30 (3 +, 0 *, 0 ~, 0 -)

```
+ get(String): String  [API 11+, deprecated in 30]
+ iterator(): Iterator  [API 11+, deprecated in 30]
+ keyIterator(): Iterator  [API 11+, deprecated in 30]
```

## ProcessedData — framework; API 11+, deprecated in 30 (3 +, 0 *, 0 ~, 0 -)

```
+ getAccountId(): String  [API 11+, deprecated in 30]
+ getData(): byte[]  [API 11+, deprecated in 30]
+ getSubscriptionId(): String  [API 11+, deprecated in 30]
```


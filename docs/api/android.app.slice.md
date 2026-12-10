# android.app.slice

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## Slice — framework; API 28+, deprecated in 35 (8 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 28+, deprecated in 35]
+ Slice(Parcel)  [API 28+, deprecated in 35]
~ describeContents(): int  [API 28+]
+ getHints(): List  [API 28+, deprecated in 35]
+ getItems(): List  [API 28+, deprecated in 35]
+ getSpec(): SliceSpec  [API 28+, deprecated in 35]
+ getUri(): Uri  [API 28+, deprecated in 35]
+ isCallerNeeded(): boolean  [API 28+, deprecated in 35]
+ toString(): String  [API 28+]
+ writeToParcel(Parcel, int): void  [API 28+]
```

## Slice.Builder — framework; API 28+, deprecated in 35 (13 +, 0 *, 0 ~, 0 -)

```
+ Builder(Slice.Builder)  [API 28+, deprecated in 35]
+ Builder(Uri, SliceSpec)  [API 28+, deprecated in 35]
+ addAction(PendingIntent, Slice, String): Slice.Builder  [API 28+, deprecated in 35]
+ addBundle(Bundle, String, List): Slice.Builder  [API 28+, deprecated in 35]
+ addHints(List): Slice.Builder  [API 28+, deprecated in 35]
+ addIcon(Icon, String, List): Slice.Builder  [API 28+, deprecated in 35]
+ addInt(int, String, List): Slice.Builder  [API 28+, deprecated in 35]
+ addLong(long, String, List): Slice.Builder  [API 28+, deprecated in 35]
+ addRemoteInput(RemoteInput, String, List): Slice.Builder  [API 28+, deprecated in 35]
+ addSubSlice(Slice, String): Slice.Builder  [API 28+, deprecated in 35]
+ addText(CharSequence, String, List): Slice.Builder  [API 28+, deprecated in 35]
+ build(): Slice  [API 28+, deprecated in 35]
+ setCallerNeeded(boolean): Slice.Builder  [API 28+, deprecated in 35]
```

## SliceItem — framework; API 28+, deprecated in 35 (13 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 28+, deprecated in 35]
~ describeContents(): int  [API 28+]
+ getAction(): PendingIntent  [API 28+, deprecated in 35]
+ getBundle(): Bundle  [API 28+, deprecated in 35]
+ getFormat(): String  [API 28+, deprecated in 35]
+ getHints(): List  [API 28+, deprecated in 35]
+ getIcon(): Icon  [API 28+, deprecated in 35]
+ getInt(): int  [API 28+, deprecated in 35]
+ getLong(): long  [API 28+, deprecated in 35]
+ getRemoteInput(): RemoteInput  [API 28+, deprecated in 35]
+ getSlice(): Slice  [API 28+, deprecated in 35]
+ getSubType(): String  [API 28+, deprecated in 35]
+ getText(): CharSequence  [API 28+, deprecated in 35]
+ hasHint(String): boolean  [API 28+, deprecated in 35]
+ writeToParcel(Parcel, int): void  [API 28+]
```

## SliceManager — framework; API 28+, deprecated in 35 (11 +, 0 *, 0 ~, 0 -)

```
+ bindSlice(Intent, Set): Slice  [API 28+, deprecated in 35]
+ bindSlice(Uri, Set): Slice  [API 28+, deprecated in 35]
+ checkSlicePermission(Uri, int, int): int  [API 28+, deprecated in 35]
+ getPinnedSlices(): List  [API 28+, deprecated in 35]
+ getPinnedSpecs(Uri): Set  [API 28+, deprecated in 35]
+ getSliceDescendants(Uri): Collection  [API 28+, deprecated in 35]
+ grantSlicePermission(String, Uri): void  [API 28+, deprecated in 35]
+ mapIntentToUri(Intent): Uri  [API 28+, deprecated in 35]
+ pinSlice(Uri, Set): void  [API 28+, deprecated in 35]
+ revokeSlicePermission(String, Uri): void  [API 28+, deprecated in 35]
+ unpinSlice(Uri): void  [API 28+, deprecated in 35]
```

## SliceMetrics — framework; API 28+, deprecated in 35 (4 +, 0 *, 0 ~, 0 -)

```
+ SliceMetrics(Context, Uri)  [API 28+, deprecated in 35]
+ logHidden(): void  [API 28+, deprecated in 35]
+ logTouch(int, Uri): void  [API 28+, deprecated in 35]
+ logVisible(): void  [API 28+, deprecated in 35]
```

## SliceProvider — framework; API 28+, deprecated in 35 (10 +, 0 *, 7 ~, 0 -)

```
+ SliceProvider()  [API 28+, deprecated in 35]
+ SliceProvider(String[])  [API 28+, deprecated in 35]
+ attachInfo(Context, ProviderInfo): void  [API 28+]
+ call(String, String, Bundle): Bundle  [API 28+]
~ delete(Uri, String, String[]): int  [API 28+]
~ getType(Uri): String  [API 28+]
~ insert(Uri, ContentValues): Uri  [API 28+]
+ onBindSlice(Uri, Set): Slice  [API 28+, deprecated in 35]
+ onCreatePermissionRequest(Uri): PendingIntent  [API 28+, deprecated in 35]
+ onGetSliceDescendants(Uri): Collection  [API 28+, deprecated in 35]
+ onMapIntentToUri(Intent): Uri  [API 28+, deprecated in 35]
+ onSlicePinned(Uri): void  [API 28+, deprecated in 35]
+ onSliceUnpinned(Uri): void  [API 28+, deprecated in 35]
~ query(Uri, String[], Bundle, CancellationSignal): Cursor  [API 28+]
~ query(Uri, String[], String, String[], String): Cursor  [API 28+]
~ query(Uri, String[], String, String[], String, CancellationSignal): Cursor  [API 28+]
~ update(Uri, ContentValues, String, String[]): int  [API 28+]
```

## SliceSpec — framework; API 28+, deprecated in 35 (7 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 28+, deprecated in 35]
+ SliceSpec(String, int)  [API 28+, deprecated in 35]
+ canRender(SliceSpec): boolean  [API 28+, deprecated in 35]
~ describeContents(): int  [API 28+]
+ equals(Object): boolean  [API 28+]
+ getRevision(): int  [API 28+, deprecated in 35]
+ getType(): String  [API 28+, deprecated in 35]
+ toString(): String  [API 28+]
+ writeToParcel(Parcel, int): void  [API 28+]
```


# android.test.mock

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## MockApplication — framework; API 1-27, removed in 28, deprecated in 24 (1 +, 0 *, 0 ~, 0 -)

```
+ MockApplication()  [API 1-27, removed in 28]
```

## MockContentProvider — framework; API 8-27, removed in 28 (3 +, 0 *, 0 ~, 0 -)

```
+ MockContentProvider()  [API 8-27, removed in 28]
+ MockContentProvider(Context)  [API 8-27, removed in 28]
+ MockContentProvider(Context, String, String, PathPermission[])  [API 8-27, removed in 28]
```

## MockContentResolver — framework; API 1-27, removed in 28 (3 +, 0 *, 0 ~, 0 -)

```
+ MockContentResolver()  [API 1-27, removed in 28]
+ MockContentResolver(Context)  [API 18-27, removed in 28]
+ addProvider(String, ContentProvider): void  [API 1-27, removed in 28]
```

## MockContext — framework; API 1-27, removed in 28 (1 +, 0 *, 2 ~, 0 -)

```
+ MockContext()  [API 1-27, removed in 28]
~ getPackageCodePath(): String  [API 1-27, removed in 28]
~ getPackageResourcePath(): String  [API 1-27, removed in 28]
```

## MockCursor — framework; API 8-27, removed in 28, deprecated in 24 (1 +, 0 *, 14 ~, 0 -)

```
+ MockCursor()  [API 8-27, removed in 28]
~ abortUpdates(): void  [API 8-10, removed in 11]
~ commitUpdates(): boolean  [API 8-10, removed in 11]
~ commitUpdates(Map): boolean  [API 8-10, removed in 11]
~ deleteRow(): boolean  [API 8-10, removed in 11]
~ hasUpdates(): boolean  [API 8-10, removed in 11]
~ supportsUpdates(): boolean  [API 8-10, removed in 11]
~ updateBlob(int, byte[]): boolean  [API 8-10, removed in 11]
~ updateDouble(int, double): boolean  [API 8-10, removed in 11]
~ updateFloat(int, float): boolean  [API 8-10, removed in 11]
~ updateInt(int, int): boolean  [API 8-10, removed in 11]
~ updateLong(int, long): boolean  [API 8-10, removed in 11]
~ updateShort(int, short): boolean  [API 8-10, removed in 11]
~ updateString(int, String): boolean  [API 8-10, removed in 11]
~ updateToNull(int): boolean  [API 8-10, removed in 11]
```

## MockDialogInterface — framework; API 1-27, removed in 28, deprecated in 24 (1 +, 0 *, 0 ~, 0 -)

```
+ MockDialogInterface()  [API 1-27, removed in 28]
```

## MockPackageManager — framework; API 1-27, removed in 28, deprecated in 24 (1 +, 0 *, 2 ~, 2 -)

```
+ MockPackageManager()  [API 1-27, removed in 28]
- getAllIntentFilters(String): List  [API 23-27, removed in 28]
~ getDefaultBrowserPackageName(int): String  [API 23-23, removed in 24]
~ setDefaultBrowserPackageName(String, int): boolean  [API 23-23, removed in 24]
- setPackageObbPath(String, String): void  [API 9-9, removed in 10]
```

## MockResources — framework; API 1-27, removed in 28, deprecated in 24 (1 +, 0 *, 0 ~, 0 -)

```
+ MockResources()  [API 1-27, removed in 28]
```


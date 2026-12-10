# junit.runner

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## BaseTestRunner — framework; API 1-27, removed in 28 (23 +, 0 *, 2 ~, 0 -)

```
+ BaseTestRunner()  [API 1-27, removed in 28]
~ clearStatus(): void  [API 1-27, removed in 28]
+ elapsedTimeAsString(long): String  [API 1-27, removed in 28]
+ extractClassName(String): String  [API 1-27, removed in 28]
+ getFilteredTrace(String): String  [API 1-27, removed in 28]
+ getFilteredTrace(Throwable): String  [API 1-27, removed in 28]
+ getLoader(): TestSuiteLoader  [API 1-27, removed in 28, deprecated in 16]
+ getPreference(String): String  [API 1-27, removed in 28]
+ getPreference(String, int): int  [API 1-27, removed in 28]
+ getPreferences(): Properties  [API 1-27, removed in 28]
+ getTest(String): Test  [API 1-27, removed in 28]
~ inVAJava(): boolean  [API 1-27, removed in 28, deprecated in 16]
+ loadSuiteClass(String): Class  [API 1-27, removed in 28]
+ processArguments(String[]): String  [API 1-27, removed in 28]
+ runFailed(String): void  [API 1-27, removed in 28]
+ savePreferences(): void  [API 1-27, removed in 28]
+ setLoading(boolean): void  [API 1-27, removed in 28]
+ setPreference(String, String): void  [API 1-27, removed in 28]
+ setPreferences(Properties): void  [API 1-27, removed in 28]
+ showStackRaw(): boolean  [API 1-27, removed in 28]
+ testEnded(String): void  [API 1-27, removed in 28]
+ testFailed(int, Test, Throwable): void  [API 1-27, removed in 28]
+ testStarted(String): void  [API 1-27, removed in 28]
+ truncate(String): String  [API 1-27, removed in 28]
+ useReloadingTestSuiteLoader(): boolean  [API 1-27, removed in 28]
```

## TestSuiteLoader — framework; API 1-27, removed in 28 (2 +, 0 *, 0 ~, 0 -)

```
+ load(String): Class  [API 1-27, removed in 28]
+ reload(Class): Class  [API 1-27, removed in 28]
```

## Version — framework; API 1-27, removed in 28 (0 +, 0 *, 1 ~, 0 -)

```
~ id(): String  [API 1-27, removed in 28]
```


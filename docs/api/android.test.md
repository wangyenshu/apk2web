# android.test

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## ActivityInstrumentationTestCase — framework; API 1-27, removed in 28, deprecated in 3 (3 +, 0 *, 0 ~, 0 -)

```
+ ActivityInstrumentationTestCase(String, Class)  [API 1-27, removed in 28]
+ ActivityInstrumentationTestCase(String, Class, boolean)  [API 1-27, removed in 28]
+ testActivityTestCaseSetUpProperly(): void  [API 1-27, removed in 28]
```

## ActivityInstrumentationTestCase2 — framework; API 3-27, removed in 28, deprecated in 24 (4 +, 0 *, 0 ~, 0 -)

```
+ ActivityInstrumentationTestCase2(Class)  [API 8-27, removed in 28]
+ ActivityInstrumentationTestCase2(String, Class)  [API 3-27, removed in 28, deprecated in 15]
+ setActivityInitialTouchMode(boolean): void  [API 3-27, removed in 28]
+ setActivityIntent(Intent): void  [API 3-27, removed in 28]
```

## ActivityTestCase — framework; API 1-27, removed in 28, deprecated in 24 (4 +, 0 *, 0 ~, 0 -)

```
+ ActivityTestCase()  [API 1-27, removed in 28]
+ getActivity(): Activity  [API 1-27, removed in 28]
+ scrubClass(Class): void  [API 1-27, removed in 28]
+ setActivity(Activity): void  [API 1-27, removed in 28]
```

## ActivityUnitTestCase — framework; API 1-27, removed in 28, deprecated in 24 (9 +, 0 *, 0 ~, 0 -)

```
+ ActivityUnitTestCase(Class)  [API 1-27, removed in 28]
+ getFinishedActivityRequest(): int  [API 1-27, removed in 28]
+ getRequestedOrientation(): int  [API 1-27, removed in 28]
+ getStartedActivityIntent(): Intent  [API 1-27, removed in 28]
+ getStartedActivityRequest(): int  [API 1-27, removed in 28]
+ isFinishCalled(): boolean  [API 1-27, removed in 28]
+ setActivityContext(Context): void  [API 1-27, removed in 28]
+ setApplication(Application): void  [API 1-27, removed in 28]
+ startActivity(Intent, Bundle, Object): Activity  [API 1-27, removed in 28]
```

## AndroidTestCase — framework; API 1-27, removed in 28, deprecated in 24 (8 +, 0 *, 0 ~, 0 -)

```
+ AndroidTestCase()  [API 1-27, removed in 28]
+ assertActivityRequiresPermission(String, String, String): void  [API 4-27, removed in 28]
+ assertReadingContentUriRequiresPermission(Uri, String): void  [API 4-27, removed in 28]
+ assertWritingContentUriRequiresPermission(Uri, String): void  [API 4-27, removed in 28]
+ getContext(): Context  [API 1-27, removed in 28]
+ mContext [field]  [API 1-27, removed in 28]
+ scrubClass(Class): void  [API 1-27, removed in 28]
+ setContext(Context): void  [API 1-27, removed in 28]
+ testAndroidTestCaseSetupProperly(): void  [API 1-27, removed in 28]
```

## AndroidTestRunner — framework; API 1-27, removed in 28, deprecated in 24 (14 +, 0 *, 0 ~, 0 -)

```
+ AndroidTestRunner()  [API 1-27, removed in 28]
+ addTestListener(TestListener): void  [API 1-27, removed in 28]
+ clearTestListeners(): void  [API 1-27, removed in 28]
+ createTestResult(): TestResult  [API 1-27, removed in 28]
+ getTestCases(): List  [API 1-27, removed in 28]
+ getTestClassName(): String  [API 1-27, removed in 28]
+ getTestResult(): TestResult  [API 1-27, removed in 28]
+ runTest(): void  [API 1-27, removed in 28]
+ runTest(TestResult): void  [API 1-27, removed in 28]
+ setContext(Context): void  [API 1-27, removed in 28]
+ setInstrumentaiton(Instrumentation): void  [API 1-27, removed in 28, deprecated in 15]
+ setInstrumentation(Instrumentation): void  [API 5-27, removed in 28]
+ setTest(Test): void  [API 1-27, removed in 28]
+ setTestClassName(String, String): void  [API 1-27, removed in 28]
```

## ApplicationTestCase — framework; API 1-27, removed in 28, deprecated in 24 (6 +, 0 *, 0 ~, 0 -)

```
+ ApplicationTestCase(Class)  [API 1-27, removed in 28]
+ createApplication(): void  [API 1-27, removed in 28]
+ getApplication(): Application  [API 1-27, removed in 28]
+ getSystemContext(): Context  [API 1-27, removed in 28]
+ terminateApplication(): void  [API 1-27, removed in 28]
+ testApplicationTestCaseSetUpProperly(): void  [API 1-27, removed in 28]
```

## AssertionFailedError — framework; API 1-27, removed in 28, deprecated in 16 (2 +, 0 *, 0 ~, 0 -)

```
+ AssertionFailedError()  [API 1-27, removed in 28]
+ AssertionFailedError(String)  [API 1-27, removed in 28]
```

## ComparisonFailure — framework; API 1-27, removed in 28, deprecated in 16 (1 +, 0 *, 0 ~, 0 -)

```
+ ComparisonFailure(String, String, String)  [API 1-27, removed in 28]
```

## FlakyTest — framework; API 1-27, removed in 28, deprecated in 24 (1 +, 0 *, 0 ~, 0 -)

```
+ tolerance(): int  [API 1-27, removed in 28]
```

## InstrumentationTestCase — framework; API 1-27, removed in 28, deprecated in 24 (10 +, 0 *, 0 ~, 0 -)

```
+ InstrumentationTestCase()  [API 1-27, removed in 28]
+ getInstrumentation(): Instrumentation  [API 1-27, removed in 28]
+ injectInsrumentation(Instrumentation): void  [API 1-27, removed in 28, deprecated in 15]
+ injectInstrumentation(Instrumentation): void  [API 5-27, removed in 28]
+ launchActivity(String, Class, Bundle): Activity  [API 1-27, removed in 28]
+ launchActivityWithIntent(String, Class, Intent): Activity  [API 3-27, removed in 28]
+ runTestOnUiThread(Runnable): void  [API 3-27, removed in 28]
+ sendKeys(String): void  [API 1-27, removed in 28]
+ sendKeys(int[]): void  [API 1-27, removed in 28]
+ sendRepeatedKeys(int[]): void  [API 1-27, removed in 28]
```

## InstrumentationTestRunner — framework; API 1-27, removed in 28, deprecated in 24 (3 +, 0 *, 2 ~, 0 -)

```
+ InstrumentationTestRunner()  [API 1-27, removed in 28]
~ getAllTests(): TestSuite  [API 1-27, removed in 28]
+ getAndroidTestRunner(): AndroidTestRunner  [API 1-27, removed in 28]
+ getArguments(): Bundle  [API 18-27, removed in 28]
~ getLoader(): ClassLoader  [API 1-27, removed in 28]
```

## InstrumentationTestSuite — framework; API 1-27, removed in 28, deprecated in 24 (3 +, 0 *, 0 ~, 0 -)

```
+ InstrumentationTestSuite(Class, Instrumentation)  [API 1-27, removed in 28]
+ InstrumentationTestSuite(Instrumentation)  [API 1-27, removed in 28]
+ InstrumentationTestSuite(String, Instrumentation)  [API 1-27, removed in 28]
```

## IsolatedContext — framework; API 1-27, removed in 28, deprecated in 24 (2 +, 0 *, 0 ~, 0 -)

```
+ IsolatedContext(ContentResolver, Context)  [API 1-27, removed in 28]
+ getAndClearBroadcastIntents(): List  [API 1-27, removed in 28]
```

## LoaderTestCase — framework; API 11-27, removed in 28 (2 +, 0 *, 0 ~, 0 -)

```
+ LoaderTestCase()  [API 11-27, removed in 28]
+ getLoaderResultSynchronously(Loader): Object  [API 11-27, removed in 28]
```

## MoreAsserts — framework; API 1-27, removed in 28, deprecated in 24 (36 +, 0 *, 0 ~, 0 -)

```
+ assertAssignableFrom(Class, Class): void  [API 1-27, removed in 28]
+ assertAssignableFrom(Class, Object): void  [API 1-27, removed in 28]
+ assertContainsRegex(String, String): MatchResult  [API 1-27, removed in 28]
+ assertContainsRegex(String, String, String): MatchResult  [API 1-27, removed in 28]
+ assertContentsInAnyOrder(Iterable, Object[]): void  [API 1-27, removed in 28]
+ assertContentsInAnyOrder(String, Iterable, Object[]): void  [API 1-27, removed in 28]
+ assertContentsInOrder(Iterable, Object[]): void  [API 1-27, removed in 28]
+ assertContentsInOrder(String, Iterable, Object[]): void  [API 1-27, removed in 28]
+ assertEmpty(Iterable): void  [API 1-27, removed in 28]
+ assertEmpty(Map): void  [API 1-27, removed in 28]
+ assertEmpty(String, Iterable): void  [API 1-27, removed in 28]
+ assertEmpty(String, Map): void  [API 1-27, removed in 28]
+ assertEquals(Object[], Object[]): void  [API 1-27, removed in 28]
+ assertEquals(Set, Set): void  [API 1-27, removed in 28]
+ assertEquals(String, Object[], Object[]): void  [API 1-27, removed in 28]
+ assertEquals(String, Set, Set): void  [API 1-27, removed in 28]
+ assertEquals(String, byte[], byte[]): void  [API 1-27, removed in 28]
+ assertEquals(String, double[], double[]): void  [API 1-27, removed in 28]
+ assertEquals(String, int[], int[]): void  [API 1-27, removed in 28]
+ assertEquals(byte[], byte[]): void  [API 1-27, removed in 28]
+ assertEquals(double[], double[]): void  [API 1-27, removed in 28]
+ assertEquals(int[], int[]): void  [API 1-27, removed in 28]
+ assertMatchesRegex(String, String): MatchResult  [API 1-27, removed in 28]
+ assertMatchesRegex(String, String, String): MatchResult  [API 1-27, removed in 28]
+ assertNotContainsRegex(String, String): void  [API 1-27, removed in 28]
+ assertNotContainsRegex(String, String, String): void  [API 1-27, removed in 28]
+ assertNotEmpty(Iterable): void  [API 1-27, removed in 28]
+ assertNotEmpty(Map): void  [API 1-27, removed in 28]
+ assertNotEmpty(String, Iterable): void  [API 1-27, removed in 28]
+ assertNotEmpty(String, Map): void  [API 1-27, removed in 28]
+ assertNotEqual(Object, Object): void  [API 1-27, removed in 28]
+ assertNotEqual(String, Object, Object): void  [API 1-27, removed in 28]
+ assertNotMatchesRegex(String, String): void  [API 1-27, removed in 28]
+ assertNotMatchesRegex(String, String, String): void  [API 1-27, removed in 28]
+ checkEqualsAndHashCodeMethods(Object, Object, boolean): void  [API 1-27, removed in 28]
+ checkEqualsAndHashCodeMethods(String, Object, Object, boolean): void  [API 1-27, removed in 28]
```

## PerformanceTestCase — framework; API 1-27, removed in 28, deprecated in 24 (2 +, 0 *, 0 ~, 0 -)

```
+ isPerformanceOnly(): boolean  [API 1-27, removed in 28]
+ startPerformance(PerformanceTestCase.Intermediates): int  [API 1-27, removed in 28]
```

## PerformanceTestCase.Intermediates — framework; API 1-27, removed in 28 (5 +, 0 *, 0 ~, 0 -)

```
+ addIntermediate(String): void  [API 1-27, removed in 28]
+ addIntermediate(String, long): void  [API 1-27, removed in 28]
+ finishTiming(boolean): void  [API 1-27, removed in 28]
+ setInternalIterations(int): void  [API 1-27, removed in 28]
+ startTiming(boolean): void  [API 1-27, removed in 28]
```

## ProviderTestCase — framework; API 1-27, removed in 28, deprecated in 5 (5 +, 0 *, 0 ~, 0 -)

```
+ ProviderTestCase(Class, String)  [API 1-27, removed in 28]
+ getMockContentResolver(): MockContentResolver  [API 1-27, removed in 28]
+ getMockContext(): IsolatedContext  [API 1-27, removed in 28]
+ getProvider(): ContentProvider  [API 1-27, removed in 28]
+ newResolverWithContentProviderFromSql(Context, Class, String, String, int, String): ContentResolver  [API 1-27, removed in 28]
```

## ProviderTestCase2 — framework; API 3-27, removed in 28 (5 +, 0 *, 0 ~, 0 -)

```
+ ProviderTestCase2(Class, String)  [API 3-27, removed in 28]
+ getMockContentResolver(): MockContentResolver  [API 3-27, removed in 28]
+ getMockContext(): IsolatedContext  [API 3-27, removed in 28]
+ getProvider(): ContentProvider  [API 3-27, removed in 28]
+ newResolverWithContentProviderFromSql(Context, String, Class, String, String, int, String): ContentResolver  [API 3-27, removed in 28]
```

## RenamingDelegatingContext — framework; API 1-27, removed in 28, deprecated in 24 (6 +, 0 *, 0 ~, 0 -)

```
+ RenamingDelegatingContext(Context, Context, String)  [API 1-27, removed in 28]
+ RenamingDelegatingContext(Context, String)  [API 1-27, removed in 28]
+ getDatabasePrefix(): String  [API 1-27, removed in 28]
+ makeExistingFilesAndDbsAccessible(): void  [API 1-27, removed in 28]
+ providerWithRenamedContext(Class, Context, String): ContentProvider  [API 1-27, removed in 28]
+ providerWithRenamedContext(Class, Context, String, boolean): ContentProvider  [API 1-27, removed in 28]
```

## ServiceTestCase — framework; API 1-27, removed in 28, deprecated in 24 (10 +, 0 *, 0 ~, 0 -)

```
+ ServiceTestCase(Class)  [API 1-27, removed in 28]
+ bindService(Intent): IBinder  [API 1-27, removed in 28]
+ getApplication(): Application  [API 1-27, removed in 28]
+ getService(): Service  [API 1-27, removed in 28]
+ getSystemContext(): Context  [API 1-27, removed in 28]
+ setApplication(Application): void  [API 1-27, removed in 28]
+ setupService(): void  [API 1-27, removed in 28]
+ shutdownService(): void  [API 1-27, removed in 28]
+ startService(Intent): void  [API 1-27, removed in 28]
+ testServiceTestCaseSetUpProperly(): void  [API 1-27, removed in 28]
```

## SingleLaunchActivityTestCase — framework; API 1-27, removed in 28, deprecated in 24 (3 +, 0 *, 0 ~, 0 -)

```
+ SingleLaunchActivityTestCase(String, Class)  [API 1-27, removed in 28]
+ getActivity(): Activity  [API 1-27, removed in 28]
+ testActivityTestCaseSetUpProperly(): void  [API 1-27, removed in 28]
```

## SyncBaseInstrumentation — framework; API 1-27, removed in 28, deprecated in 24 (3 +, 0 *, 0 ~, 0 -)

```
+ SyncBaseInstrumentation()  [API 1-27, removed in 28]
+ cancelSyncsandDisableAutoSync(): void  [API 1-27, removed in 28]
+ syncProvider(Uri, String, String): void  [API 1-27, removed in 28]
```

## TestSuiteProvider — framework; API 1-27, removed in 28, deprecated in 24 (1 +, 0 *, 0 ~, 0 -)

```
+ getTestSuite(): TestSuite  [API 1-27, removed in 28]
```

## TouchUtils — framework; API 1-27, removed in 28, deprecated in 24 (32 +, 0 *, 0 ~, 0 -)

```
+ TouchUtils()  [API 1-27, removed in 28]
+ clickView(InstrumentationTestCase, View): void  [API 1-27, removed in 28]
+ drag(ActivityInstrumentationTestCase, float, float, float, float, int): void  [API 1-27, removed in 28, deprecated in 15]
+ drag(InstrumentationTestCase, float, float, float, float, int): void  [API 3-27, removed in 28]
+ dragQuarterScreenDown(ActivityInstrumentationTestCase): void  [API 1-27, removed in 28, deprecated in 15]
+ dragQuarterScreenDown(InstrumentationTestCase, Activity): void  [API 3-27, removed in 28]
+ dragQuarterScreenUp(ActivityInstrumentationTestCase): void  [API 1-27, removed in 28, deprecated in 15]
+ dragQuarterScreenUp(InstrumentationTestCase, Activity): void  [API 3-27, removed in 28]
+ dragViewBy(ActivityInstrumentationTestCase, View, int, int, int): int  [API 1-27, removed in 28, deprecated in 15]
+ dragViewBy(InstrumentationTestCase, View, int, int, int): int  [API 3-27, removed in 28, deprecated in 15]
+ dragViewTo(ActivityInstrumentationTestCase, View, int, int, int): int  [API 1-27, removed in 28, deprecated in 15]
+ dragViewTo(InstrumentationTestCase, View, int, int, int): int  [API 3-27, removed in 28]
+ dragViewToBottom(ActivityInstrumentationTestCase, View): void  [API 1-27, removed in 28, deprecated in 15]
+ dragViewToBottom(ActivityInstrumentationTestCase, View, int): void  [API 1-27, removed in 28, deprecated in 15]
+ dragViewToBottom(InstrumentationTestCase, Activity, View): void  [API 3-27, removed in 28]
+ dragViewToBottom(InstrumentationTestCase, Activity, View, int): void  [API 3-27, removed in 28]
+ dragViewToTop(ActivityInstrumentationTestCase, View): void  [API 1-27, removed in 28, deprecated in 15]
+ dragViewToTop(ActivityInstrumentationTestCase, View, int): void  [API 1-27, removed in 28, deprecated in 15]
+ dragViewToTop(InstrumentationTestCase, View): void  [API 3-27, removed in 28]
+ dragViewToTop(InstrumentationTestCase, View, int): void  [API 3-27, removed in 28]
+ dragViewToX(ActivityInstrumentationTestCase, View, int, int): int  [API 1-27, removed in 28, deprecated in 15]
+ dragViewToX(InstrumentationTestCase, View, int, int): int  [API 3-27, removed in 28]
+ dragViewToY(ActivityInstrumentationTestCase, View, int, int): int  [API 1-27, removed in 28, deprecated in 15]
+ dragViewToY(InstrumentationTestCase, View, int, int): int  [API 3-27, removed in 28]
+ longClickView(ActivityInstrumentationTestCase, View): void  [API 1-27, removed in 28, deprecated in 15]
+ longClickView(InstrumentationTestCase, View): void  [API 3-27, removed in 28]
+ scrollToBottom(ActivityInstrumentationTestCase, ViewGroup): void  [API 1-27, removed in 28, deprecated in 15]
+ scrollToBottom(InstrumentationTestCase, Activity, ViewGroup): void  [API 3-27, removed in 28]
+ scrollToTop(ActivityInstrumentationTestCase, ViewGroup): void  [API 1-27, removed in 28, deprecated in 15]
+ scrollToTop(InstrumentationTestCase, Activity, ViewGroup): void  [API 3-27, removed in 28]
+ tapView(InstrumentationTestCase, View): void  [API 1-27, removed in 28]
+ touchAndCancelView(InstrumentationTestCase, View): void  [API 1-27, removed in 28]
```

## UiThreadTest — framework; API 1-27, removed in 28, deprecated in 24 (0 +, 0 *, 0 ~, 0 -)

## ViewAsserts — framework; API 1-27, removed in 28, deprecated in 24 (18 +, 0 *, 0 ~, 0 -)

```
+ assertBaselineAligned(View, View): void  [API 1-27, removed in 28]
+ assertBottomAligned(View, View): void  [API 1-27, removed in 28]
+ assertBottomAligned(View, View, int): void  [API 1-27, removed in 28]
+ assertGroupContains(ViewGroup, View): void  [API 1-27, removed in 28]
+ assertGroupIntegrity(ViewGroup): void  [API 1-27, removed in 28]
+ assertGroupNotContains(ViewGroup, View): void  [API 1-27, removed in 28]
+ assertHasScreenCoordinates(View, View, int, int): void  [API 1-27, removed in 28]
+ assertHorizontalCenterAligned(View, View): void  [API 1-27, removed in 28]
+ assertLeftAligned(View, View): void  [API 1-27, removed in 28]
+ assertLeftAligned(View, View, int): void  [API 1-27, removed in 28]
+ assertOffScreenAbove(View, View): void  [API 1-27, removed in 28]
+ assertOffScreenBelow(View, View): void  [API 1-27, removed in 28]
+ assertOnScreen(View, View): void  [API 1-27, removed in 28]
+ assertRightAligned(View, View): void  [API 1-27, removed in 28]
+ assertRightAligned(View, View, int): void  [API 1-27, removed in 28]
+ assertTopAligned(View, View): void  [API 1-27, removed in 28]
+ assertTopAligned(View, View, int): void  [API 1-27, removed in 28]
+ assertVerticalCenterAligned(View, View): void  [API 1-27, removed in 28]
```


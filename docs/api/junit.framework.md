# junit.framework

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## Assert — framework; API 1-27, removed in 28 (39 +, 0 *, 0 ~, 0 -)

```
+ Assert()  [API 1-27, removed in 28]
+ assertEquals(Object, Object): void  [API 1-27, removed in 28]
+ assertEquals(String, Object, Object): void  [API 1-27, removed in 28]
+ assertEquals(String, String): void  [API 1-27, removed in 28]
+ assertEquals(String, String, String): void  [API 1-27, removed in 28]
+ assertEquals(String, boolean, boolean): void  [API 1-27, removed in 28]
+ assertEquals(String, byte, byte): void  [API 1-27, removed in 28]
+ assertEquals(String, char, char): void  [API 1-27, removed in 28]
+ assertEquals(String, double, double, double): void  [API 1-27, removed in 28]
+ assertEquals(String, float, float, float): void  [API 1-27, removed in 28]
+ assertEquals(String, int, int): void  [API 1-27, removed in 28]
+ assertEquals(String, long, long): void  [API 1-27, removed in 28]
+ assertEquals(String, short, short): void  [API 1-27, removed in 28]
+ assertEquals(boolean, boolean): void  [API 1-27, removed in 28]
+ assertEquals(byte, byte): void  [API 1-27, removed in 28]
+ assertEquals(char, char): void  [API 1-27, removed in 28]
+ assertEquals(double, double, double): void  [API 1-27, removed in 28]
+ assertEquals(float, float, float): void  [API 1-27, removed in 28]
+ assertEquals(int, int): void  [API 1-27, removed in 28]
+ assertEquals(long, long): void  [API 1-27, removed in 28]
+ assertEquals(short, short): void  [API 1-27, removed in 28]
+ assertFalse(String, boolean): void  [API 1-27, removed in 28]
+ assertFalse(boolean): void  [API 1-27, removed in 28]
+ assertNotNull(Object): void  [API 1-27, removed in 28]
+ assertNotNull(String, Object): void  [API 1-27, removed in 28]
+ assertNotSame(Object, Object): void  [API 1-27, removed in 28]
+ assertNotSame(String, Object, Object): void  [API 1-27, removed in 28]
+ assertNull(Object): void  [API 1-27, removed in 28]
+ assertNull(String, Object): void  [API 1-27, removed in 28]
+ assertSame(Object, Object): void  [API 1-27, removed in 28]
+ assertSame(String, Object, Object): void  [API 1-27, removed in 28]
+ assertTrue(String, boolean): void  [API 1-27, removed in 28]
+ assertTrue(boolean): void  [API 1-27, removed in 28]
+ fail(): void  [API 1-27, removed in 28]
+ fail(String): void  [API 1-27, removed in 28]
+ failNotEquals(String, Object, Object): void  [API 16-27, removed in 28]
+ failNotSame(String, Object, Object): void  [API 16-27, removed in 28]
+ failSame(String): void  [API 16-27, removed in 28]
+ format(String, Object, Object): String  [API 16-27, removed in 28]
```

## AssertionFailedError — framework; API 1-27, removed in 28 (2 +, 0 *, 0 ~, 0 -)

```
+ AssertionFailedError()  [API 1-27, removed in 28]
+ AssertionFailedError(String)  [API 1-27, removed in 28]
```

## ComparisonFailure — framework; API 1-27, removed in 28 (3 +, 0 *, 0 ~, 0 -)

```
+ ComparisonFailure(String, String, String)  [API 1-27, removed in 28]
+ getActual(): String  [API 16-27, removed in 28]
+ getExpected(): String  [API 16-27, removed in 28]
```

## Protectable — framework; API 1-27, removed in 28 (1 +, 0 *, 0 ~, 0 -)

```
+ protect(): void  [API 1-27, removed in 28]
```

## Test — framework; API 1-27, removed in 28 (2 +, 0 *, 0 ~, 0 -)

```
+ countTestCases(): int  [API 1-27, removed in 28]
+ run(TestResult): void  [API 1-27, removed in 28]
```

## TestCase — framework; API 1-27, removed in 28 (8 +, 0 *, 2 ~, 0 -)

```
+ TestCase()  [API 1-27, removed in 28]
+ TestCase(String)  [API 1-27, removed in 28]
+ createResult(): TestResult  [API 1-27, removed in 28]
+ getName(): String  [API 1-27, removed in 28]
+ run(): TestResult  [API 1-27, removed in 28]
+ runBare(): void  [API 1-27, removed in 28]
+ runTest(): void  [API 1-27, removed in 28]
+ setName(String): void  [API 1-27, removed in 28]
~ setUp(): void  [API 1-27, removed in 28]
~ tearDown(): void  [API 1-27, removed in 28]
```

## TestFailure — framework; API 1-27, removed in 28 (6 +, 0 *, 0 ~, 0 -)

```
+ TestFailure(Test, Throwable)  [API 1-27, removed in 28]
+ exceptionMessage(): String  [API 1-27, removed in 28]
+ fFailedTest [field]  [API 1-27, removed in 28]
+ fThrownException [field]  [API 1-27, removed in 28]
+ failedTest(): Test  [API 1-27, removed in 28]
+ isFailure(): boolean  [API 1-27, removed in 28]
+ thrownException(): Throwable  [API 1-27, removed in 28]
+ trace(): String  [API 1-27, removed in 28]
```

## TestListener — framework; API 1-27, removed in 28 (4 +, 0 *, 0 ~, 0 -)

```
+ addError(Test, Throwable): void  [API 1-27, removed in 28]
+ addFailure(Test, AssertionFailedError): void  [API 1-27, removed in 28]
+ endTest(Test): void  [API 1-27, removed in 28]
+ startTest(Test): void  [API 1-27, removed in 28]
```

## TestResult — framework; API 1-27, removed in 28 (17 +, 0 *, 0 ~, 0 -)

```
+ TestResult()  [API 1-27, removed in 28]
+ addError(Test, Throwable): void  [API 1-27, removed in 28]
+ addFailure(Test, AssertionFailedError): void  [API 1-27, removed in 28]
+ addListener(TestListener): void  [API 1-27, removed in 28]
+ endTest(Test): void  [API 1-27, removed in 28]
+ errorCount(): int  [API 1-27, removed in 28]
+ errors(): Enumeration  [API 1-27, removed in 28]
+ fErrors [field]  [API 1-27, removed in 28]
+ fFailures [field]  [API 1-27, removed in 28]
+ fListeners [field]  [API 1-27, removed in 28]
+ fRunTests [field]  [API 1-27, removed in 28]
+ failureCount(): int  [API 1-27, removed in 28]
+ failures(): Enumeration  [API 1-27, removed in 28]
+ removeListener(TestListener): void  [API 1-27, removed in 28]
+ run(TestCase): void  [API 1-27, removed in 28]
+ runCount(): int  [API 1-27, removed in 28]
+ runProtected(Test, Protectable): void  [API 1-27, removed in 28]
+ shouldStop(): boolean  [API 1-27, removed in 28]
+ startTest(Test): void  [API 1-27, removed in 28]
+ stop(): void  [API 1-27, removed in 28]
+ wasSuccessful(): boolean  [API 1-27, removed in 28]
```

## TestSuite — framework; API 1-27, removed in 28 (17 +, 0 *, 0 ~, 0 -)

```
+ TestSuite()  [API 1-27, removed in 28]
+ TestSuite(Class)  [API 1-27, removed in 28]
+ TestSuite(Class, String)  [API 1-27, removed in 28]
+ TestSuite(Class[])  [API 16-27, removed in 28]
+ TestSuite(Class[], String)  [API 16-27, removed in 28]
+ TestSuite(String)  [API 1-27, removed in 28]
+ addTest(Test): void  [API 1-27, removed in 28]
+ addTestSuite(Class): void  [API 1-27, removed in 28]
+ createTest(Class, String): Test  [API 1-27, removed in 28]
+ getName(): String  [API 1-27, removed in 28]
+ getTestConstructor(Class): Constructor  [API 1-27, removed in 28]
+ runTest(Test, TestResult): void  [API 1-27, removed in 28]
+ setName(String): void  [API 1-27, removed in 28]
+ testAt(int): Test  [API 1-27, removed in 28]
+ testCount(): int  [API 1-27, removed in 28]
+ tests(): Enumeration  [API 1-27, removed in 28]
+ warning(String): Test  [API 16-27, removed in 28]
```


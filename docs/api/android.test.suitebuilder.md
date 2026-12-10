# android.test.suitebuilder

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## TestMethod — framework; API 1-27, removed in 28, deprecated in 26 (8 +, 0 *, 0 ~, 0 -)

```
+ TestMethod(Method, Class)  [API 1-27, removed in 28]
+ TestMethod(String, Class)  [API 3-27, removed in 28]
+ TestMethod(TestCase)  [API 3-27, removed in 28]
+ createTest(): TestCase  [API 1-27, removed in 28]
+ getAnnotation(Class): Annotation  [API 1-27, removed in 28]
+ getEnclosingClass(): Class  [API 1-27, removed in 28]
+ getEnclosingClassname(): String  [API 1-27, removed in 28]
+ getName(): String  [API 1-27, removed in 28]
```

## TestSuiteBuilder — framework; API 1-27, removed in 28, deprecated in 26 (10 +, 0 *, 0 ~, 0 -)

```
+ TestSuiteBuilder(Class)  [API 1-27, removed in 28]
+ TestSuiteBuilder(String, ClassLoader)  [API 1-27, removed in 28]
+ addRequirements(List): TestSuiteBuilder  [API 1-27, removed in 28]
+ addRequirements(Predicate[]): TestSuiteBuilder  [API 1-27, removed in 28]
+ build(): TestSuite  [API 1-27, removed in 28]
+ excludePackages(String[]): TestSuiteBuilder  [API 1-27, removed in 28]
+ getSuiteName(): String  [API 1-27, removed in 28]
+ includeAllPackagesUnderHere(): TestSuiteBuilder  [API 1-27, removed in 28]
+ includePackages(String[]): TestSuiteBuilder  [API 1-27, removed in 28]
+ named(String): TestSuiteBuilder  [API 1-27, removed in 28]
```

## TestSuiteBuilder.FailedToCreateTests — framework; API 1-27, removed in 28, deprecated in 26 (2 +, 0 *, 0 ~, 0 -)

```
+ FailedToCreateTests(Exception)  [API 1-27, removed in 28]
+ testSuiteConstructionFailed(): void  [API 1-27, removed in 28]
```


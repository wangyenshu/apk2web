# android.service.controls.actions

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## BooleanAction — framework; API 30+ (3 +, 0 *, 1 ~, 0 -)

```
+ BooleanAction(String, boolean)  [API 30+]
+ BooleanAction(String, boolean, String)  [API 30+]
~ getActionType(): int  [API 30+]
+ getNewState(): boolean  [API 30+]
```

## CommandAction — framework; API 30+ (2 +, 0 *, 1 ~, 0 -)

```
+ CommandAction(String)  [API 30+]
+ CommandAction(String, String)  [API 30+]
~ getActionType(): int  [API 30+]
```

## ControlAction — framework; API 30+ (5 +, 0 *, 0 ~, 0 -)

```
+ getActionType(): int  [API 30+]
+ getChallengeValue(): String  [API 30+]
+ getErrorAction(): ControlAction [static]  [API 30+]
+ getTemplateId(): String  [API 30+]
+ isValidResponse(int): boolean [static]  [API 30+]
```

## FloatAction — framework; API 30+ (3 +, 0 *, 1 ~, 0 -)

```
+ FloatAction(String, float)  [API 30+]
+ FloatAction(String, float, String)  [API 30+]
~ getActionType(): int  [API 30+]
+ getNewValue(): float  [API 30+]
```

## ModeAction — framework; API 30+ (3 +, 0 *, 1 ~, 0 -)

```
+ ModeAction(String, int)  [API 30+]
+ ModeAction(String, int, String)  [API 30+]
~ getActionType(): int  [API 30+]
+ getNewMode(): int  [API 30+]
```


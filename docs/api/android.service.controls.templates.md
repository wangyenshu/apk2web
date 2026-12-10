# android.service.controls.templates

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## ControlButton — framework; API 30+ (4 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 30+]
+ ControlButton(boolean, CharSequence)  [API 30+]
~ describeContents(): int  [API 30+]
+ getActionDescription(): CharSequence  [API 30+]
+ isChecked(): boolean  [API 30+]
+ writeToParcel(Parcel, int): void  [API 30+]
```

## ControlTemplate — framework; API 30+ (4 +, 0 *, 0 ~, 0 -)

```
+ getErrorTemplate(): ControlTemplate [static]  [API 30+]
+ getNoTemplateObject(): ControlTemplate [static]  [API 30+]
+ getTemplateId(): String  [API 30+]
+ getTemplateType(): int  [API 30+]
```

## RangeTemplate — framework; API 30+ (6 +, 0 *, 1 ~, 0 -)

```
+ RangeTemplate(String, float, float, float, float, CharSequence)  [API 30+]
+ getCurrentValue(): float  [API 30+]
+ getFormatString(): CharSequence  [API 30+]
+ getMaxValue(): float  [API 30+]
+ getMinValue(): float  [API 30+]
+ getStepValue(): float  [API 30+]
~ getTemplateType(): int  [API 30+]
```

## StatelessTemplate — framework; API 30+ (1 +, 0 *, 1 ~, 0 -)

```
+ StatelessTemplate(String)  [API 30+]
~ getTemplateType(): int  [API 30+]
```

## TemperatureControlTemplate — framework; API 30+ (5 +, 0 *, 1 ~, 0 -)

```
+ TemperatureControlTemplate(String, ControlTemplate, int, int, int)  [API 30+]
+ getCurrentActiveMode(): int  [API 30+]
+ getCurrentMode(): int  [API 30+]
+ getModes(): int  [API 30+]
+ getTemplate(): ControlTemplate  [API 30+]
~ getTemplateType(): int  [API 30+]
```

## ThumbnailTemplate — framework; API 31+ (4 +, 0 *, 1 ~, 0 -)

```
+ ThumbnailTemplate(String, boolean, Icon, CharSequence)  [API 31+]
+ getContentDescription(): CharSequence  [API 31+]
~ getTemplateType(): int  [API 31+]
+ getThumbnail(): Icon  [API 31+]
+ isActive(): boolean  [API 31+]
```

## ToggleRangeTemplate — framework; API 30+ (5 +, 0 *, 1 ~, 0 -)

```
+ ToggleRangeTemplate(String, ControlButton, RangeTemplate)  [API 30+]
+ ToggleRangeTemplate(String, boolean, CharSequence, RangeTemplate)  [API 30+]
+ getActionDescription(): CharSequence  [API 30+]
+ getRange(): RangeTemplate  [API 30+]
~ getTemplateType(): int  [API 30+]
+ isChecked(): boolean  [API 30+]
```

## ToggleTemplate — framework; API 30+ (3 +, 0 *, 1 ~, 0 -)

```
+ ToggleTemplate(String, ControlButton)  [API 30+]
+ getContentDescription(): CharSequence  [API 30+]
~ getTemplateType(): int  [API 30+]
+ isChecked(): boolean  [API 30+]
```


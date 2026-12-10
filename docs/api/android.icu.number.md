# android.icu.number

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## CompactNotation — framework; API 30+ (0 +, 0 *, 0 ~, 0 -)

## CurrencyPrecision — framework; API 30+ (1 +, 0 *, 0 ~, 0 -)

```
+ withCurrency(Currency): Precision  [API 30+]
```

## FormattedNumber — framework; API 30+ (10 +, 0 *, 0 ~, 0 -)

```
+ appendTo(Appendable): Appendable  [API 30+]
+ charAt(int): char  [API 30+]
+ getNounClass(): DisplayOptions.NounClass  [API 35+]
+ getOutputUnit(): MeasureUnit  [API 33+]
+ length(): int  [API 30+]
+ nextPosition(ConstrainedFieldPosition): boolean  [API 30+]
+ subSequence(int, int): CharSequence  [API 30+]
+ toBigDecimal(): BigDecimal  [API 30+]
+ toCharacterIterator(): AttributedCharacterIterator  [API 30+]
+ toString(): String  [API 30+]
```

## FormattedNumberRange — framework; API 30+ (12 +, 0 *, 0 ~, 0 -)

```
+ appendTo(Appendable): Appendable  [API 30+]
+ charAt(int): char  [API 30+]
+ equals(Object): boolean  [API 30+]
+ getFirstBigDecimal(): BigDecimal  [API 30+]
+ getIdentityResult(): NumberRangeFormatter.RangeIdentityResult  [API 30+]
+ getSecondBigDecimal(): BigDecimal  [API 30+]
+ hashCode(): int  [API 30+]
+ length(): int  [API 30+]
+ nextPosition(ConstrainedFieldPosition): boolean  [API 30+]
+ subSequence(int, int): CharSequence  [API 30+]
+ toCharacterIterator(): AttributedCharacterIterator  [API 30+]
+ toString(): String  [API 30+]
```

## FractionPrecision — framework; API 30+ (3 +, 0 *, 0 ~, 0 -)

```
+ withMaxDigits(int): Precision  [API 30+]
+ withMinDigits(int): Precision  [API 30+]
+ withSignificantDigits(int, int, NumberFormatter.RoundingPriority): Precision  [API 34+]
```

## IntegerWidth — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ truncateAt(int): IntegerWidth  [API 30+]
+ zeroFillTo(int): IntegerWidth [static]  [API 30+]
```

## LocalizedNumberFormatter — framework; API 30+ (5 +, 0 *, 0 ~, 0 -)

```
+ format(Measure): FormattedNumber  [API 30+]
+ format(Number): FormattedNumber  [API 30+]
+ format(double): FormattedNumber  [API 30+]
+ format(long): FormattedNumber  [API 30+]
+ toFormat(): Format  [API 30+]
```

## LocalizedNumberRangeFormatter — framework; API 30+ (3 +, 0 *, 0 ~, 0 -)

```
+ formatRange(Number, Number): FormattedNumberRange  [API 30+]
+ formatRange(double, double): FormattedNumberRange  [API 30+]
+ formatRange(int, int): FormattedNumberRange  [API 30+]
```

## Notation — framework; API 30+ (5 +, 0 *, 0 ~, 0 -)

```
+ compactLong(): CompactNotation [static]  [API 30+]
+ compactShort(): CompactNotation [static]  [API 30+]
+ engineering(): ScientificNotation [static]  [API 30+]
+ scientific(): ScientificNotation [static]  [API 30+]
+ simple(): SimpleNotation [static]  [API 30+]
```

## NumberFormatter — framework; API 30+ (3 +, 0 *, 0 ~, 0 -)

```
+ with(): UnlocalizedNumberFormatter [static]  [API 30+]
+ withLocale(Locale): LocalizedNumberFormatter [static]  [API 30+]
+ withLocale(ULocale): LocalizedNumberFormatter [static]  [API 30+]
```

## NumberFormatter.DecimalSeparatorDisplay — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ ALWAYS [field]  [API 30+]
+ AUTO [field]  [API 30+]
+ valueOf(String): NumberFormatter.DecimalSeparatorDisplay [static]  [API 30+]
+ values(): NumberFormatter.DecimalSeparatorDisplay[] [static]  [API 30+]
```

## NumberFormatter.GroupingStrategy — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ AUTO [field]  [API 30+]
+ MIN2 [field]  [API 30+]
+ OFF [field]  [API 30+]
+ ON_ALIGNED [field]  [API 30+]
+ THOUSANDS [field]  [API 30+]
+ valueOf(String): NumberFormatter.GroupingStrategy [static]  [API 30+]
+ values(): NumberFormatter.GroupingStrategy[] [static]  [API 30+]
```

## NumberFormatter.RoundingPriority — framework; API 34+ (2 +, 0 *, 0 ~, 0 -)

```
+ RELAXED [field]  [API 34+]
+ STRICT [field]  [API 34+]
+ valueOf(String): NumberFormatter.RoundingPriority [static]  [API 34+]
+ values(): NumberFormatter.RoundingPriority[] [static]  [API 34+]
```

## NumberFormatter.SignDisplay — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ ACCOUNTING [field]  [API 30+]
+ ACCOUNTING_ALWAYS [field]  [API 30+]
+ ACCOUNTING_EXCEPT_ZERO [field]  [API 30+]
+ ACCOUNTING_NEGATIVE [field]  [API 34+]
+ ALWAYS [field]  [API 30+]
+ AUTO [field]  [API 30+]
+ EXCEPT_ZERO [field]  [API 30+]
+ NEGATIVE [field]  [API 34+]
+ NEVER [field]  [API 30+]
+ valueOf(String): NumberFormatter.SignDisplay [static]  [API 30+]
+ values(): NumberFormatter.SignDisplay[] [static]  [API 30+]
```

## NumberFormatter.TrailingZeroDisplay — framework; API 34+ (2 +, 0 *, 0 ~, 0 -)

```
+ AUTO [field]  [API 34+]
+ HIDE_IF_WHOLE [field]  [API 34+]
+ valueOf(String): NumberFormatter.TrailingZeroDisplay [static]  [API 34+]
+ values(): NumberFormatter.TrailingZeroDisplay[] [static]  [API 34+]
```

## NumberFormatter.UnitWidth — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ FORMAL [field]  [API 33+]
+ FULL_NAME [field]  [API 30+]
+ HIDDEN [field]  [API 30+]
+ ISO_CODE [field]  [API 30+]
+ NARROW [field]  [API 30+]
+ SHORT [field]  [API 30+]
+ VARIANT [field]  [API 33+]
+ valueOf(String): NumberFormatter.UnitWidth [static]  [API 30+]
+ values(): NumberFormatter.UnitWidth[] [static]  [API 30+]
```

## NumberFormatterSettings — framework; API 30+ (17 +, 0 *, 0 ~, 0 -)

```
+ decimal(NumberFormatter.DecimalSeparatorDisplay): NumberFormatterSettings  [API 30+]
+ displayOptions(DisplayOptions): NumberFormatterSettings  [API 35+]
+ equals(Object): boolean  [API 30+]
+ grouping(NumberFormatter.GroupingStrategy): NumberFormatterSettings  [API 30+]
+ hashCode(): int  [API 30+]
+ integerWidth(IntegerWidth): NumberFormatterSettings  [API 30+]
+ notation(Notation): NumberFormatterSettings  [API 30+]
+ perUnit(MeasureUnit): NumberFormatterSettings  [API 30+]
+ precision(Precision): NumberFormatterSettings  [API 30+]
+ roundingMode(RoundingMode): NumberFormatterSettings  [API 30+]
+ scale(Scale): NumberFormatterSettings  [API 30+]
+ sign(NumberFormatter.SignDisplay): NumberFormatterSettings  [API 30+]
+ symbols(DecimalFormatSymbols): NumberFormatterSettings  [API 30+]
+ symbols(NumberingSystem): NumberFormatterSettings  [API 30+]
+ unit(MeasureUnit): NumberFormatterSettings  [API 30+]
+ unitWidth(NumberFormatter.UnitWidth): NumberFormatterSettings  [API 30+]
+ usage(String): NumberFormatterSettings  [API 33+]
```

## NumberRangeFormatter — framework; API 30+ (3 +, 0 *, 0 ~, 0 -)

```
+ with(): UnlocalizedNumberRangeFormatter [static]  [API 30+]
+ withLocale(Locale): LocalizedNumberRangeFormatter [static]  [API 30+]
+ withLocale(ULocale): LocalizedNumberRangeFormatter [static]  [API 30+]
```

## NumberRangeFormatter.RangeCollapse — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ ALL [field]  [API 30+]
+ AUTO [field]  [API 30+]
+ NONE [field]  [API 30+]
+ UNIT [field]  [API 30+]
+ valueOf(String): NumberRangeFormatter.RangeCollapse [static]  [API 30+]
+ values(): NumberRangeFormatter.RangeCollapse[] [static]  [API 30+]
```

## NumberRangeFormatter.RangeIdentityFallback — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ APPROXIMATELY [field]  [API 30+]
+ APPROXIMATELY_OR_SINGLE_VALUE [field]  [API 30+]
+ RANGE [field]  [API 30+]
+ SINGLE_VALUE [field]  [API 30+]
+ valueOf(String): NumberRangeFormatter.RangeIdentityFallback [static]  [API 30+]
+ values(): NumberRangeFormatter.RangeIdentityFallback[] [static]  [API 30+]
```

## NumberRangeFormatter.RangeIdentityResult — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ EQUAL_AFTER_ROUNDING [field]  [API 30+]
+ EQUAL_BEFORE_ROUNDING [field]  [API 30+]
+ NOT_EQUAL [field]  [API 30+]
+ valueOf(String): NumberRangeFormatter.RangeIdentityResult [static]  [API 30+]
+ values(): NumberRangeFormatter.RangeIdentityResult[] [static]  [API 30+]
```

## NumberRangeFormatterSettings — framework; API 30+ (7 +, 0 *, 0 ~, 0 -)

```
+ collapse(NumberRangeFormatter.RangeCollapse): NumberRangeFormatterSettings  [API 30+]
+ equals(Object): boolean  [API 30+]
+ hashCode(): int  [API 30+]
+ identityFallback(NumberRangeFormatter.RangeIdentityFallback): NumberRangeFormatterSettings  [API 30+]
+ numberFormatterBoth(UnlocalizedNumberFormatter): NumberRangeFormatterSettings  [API 30+]
+ numberFormatterFirst(UnlocalizedNumberFormatter): NumberRangeFormatterSettings  [API 30+]
+ numberFormatterSecond(UnlocalizedNumberFormatter): NumberRangeFormatterSettings  [API 30+]
```

## Precision — framework; API 30+ (13 +, 0 *, 0 ~, 0 -)

```
+ currency(Currency.CurrencyUsage): CurrencyPrecision [static]  [API 30+]
+ fixedFraction(int): FractionPrecision [static]  [API 30+]
+ fixedSignificantDigits(int): Precision [static]  [API 30+]
+ increment(BigDecimal): Precision [static]  [API 30+]
+ integer(): FractionPrecision [static]  [API 30+]
+ maxFraction(int): FractionPrecision [static]  [API 30+]
+ maxSignificantDigits(int): Precision [static]  [API 30+]
+ minFraction(int): FractionPrecision [static]  [API 30+]
+ minMaxFraction(int, int): FractionPrecision [static]  [API 30+]
+ minMaxSignificantDigits(int, int): Precision [static]  [API 30+]
+ minSignificantDigits(int): Precision [static]  [API 30+]
+ trailingZeroDisplay(NumberFormatter.TrailingZeroDisplay): Precision  [API 34+]
+ unlimited(): Precision [static]  [API 30+]
```

## Scale — framework; API 30+ (5 +, 0 *, 0 ~, 0 -)

```
+ byBigDecimal(BigDecimal): Scale [static]  [API 30+]
+ byDouble(double): Scale [static]  [API 30+]
+ byDoubleAndPowerOfTen(double, int): Scale [static]  [API 30+]
+ none(): Scale [static]  [API 30+]
+ powerOfTen(int): Scale [static]  [API 30+]
```

## ScientificNotation — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ withExponentSignDisplay(NumberFormatter.SignDisplay): ScientificNotation  [API 30+]
+ withMinExponentDigits(int): ScientificNotation  [API 30+]
```

## SimpleNotation — framework; API 30+ (0 +, 0 *, 0 ~, 0 -)

## UnlocalizedNumberFormatter — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ locale(Locale): LocalizedNumberFormatter  [API 30+]
+ locale(ULocale): LocalizedNumberFormatter  [API 30+]
```

## UnlocalizedNumberRangeFormatter — framework; API 30+ (2 +, 0 *, 0 ~, 0 -)

```
+ locale(Locale): LocalizedNumberRangeFormatter  [API 30+]
+ locale(ULocale): LocalizedNumberRangeFormatter  [API 30+]
```


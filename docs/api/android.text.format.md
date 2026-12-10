# android.text.format

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## DateFormat — framework; API 3+ (11 +, 0 *, 0 ~, 0 -)

```
+ DateFormat()  [API 3+]
+ format(CharSequence, Calendar): CharSequence [static]  [API 3+]
+ format(CharSequence, Date): CharSequence [static]  [API 3+]
+ format(CharSequence, long): CharSequence [static]  [API 3+]
+ getBestDateTimePattern(Locale, String): String [static]  [API 18+]
+ getDateFormat(Context): DateFormat [static]  [API 3+]
+ getDateFormatOrder(Context): char[] [static]  [API 3+]
+ getLongDateFormat(Context): DateFormat [static]  [API 3+]
+ getMediumDateFormat(Context): DateFormat [static]  [API 3+]
+ getTimeFormat(Context): DateFormat [static]  [API 3+]
+ is24HourFormat(Context): boolean [static]  [API 3+]
```

## DateUtils — framework; API 3+ (18 +, 0 *, 0 ~, 0 -)

```
+ DateUtils()  [API 3+]
+ formatDateRange(Context, Formatter, long, long, int): Formatter [static]  [API 5+]
+ formatDateRange(Context, Formatter, long, long, int, String): Formatter [static]  [API 9+]
+ formatDateRange(Context, long, long, int): String [static]  [API 3+]
+ formatDateTime(Context, long, int): String [static]  [API 3+]
+ formatElapsedTime(StringBuilder, long): String [static]  [API 3+]
+ formatElapsedTime(long): String [static]  [API 3+]
+ formatSameDayTime(long, long, int, int): CharSequence [static]  [API 3+]
+ getAMPMString(int): String [static]  [API 3+, deprecated in 17]
+ getDayOfWeekString(int, int): String [static]  [API 3+, deprecated in 17]
+ getMonthString(int, int): String [static]  [API 3+, deprecated in 17]
+ getRelativeDateTimeString(Context, long, long, long, int): CharSequence [static]  [API 3+]
+ getRelativeTimeSpanString(Context, long): CharSequence [static]  [API 3+]
+ getRelativeTimeSpanString(Context, long, boolean): CharSequence [static]  [API 3+]
+ getRelativeTimeSpanString(long): CharSequence [static]  [API 3+]
+ getRelativeTimeSpanString(long, long, long): CharSequence [static]  [API 3+]
+ getRelativeTimeSpanString(long, long, long, int): CharSequence [static]  [API 3+]
+ isToday(long): boolean [static]  [API 3+]
+ sameMonthTable [field]  [API 3+, deprecated in 17]
+ sameYearTable [field]  [API 3+, deprecated in 17]
```

## Formatter — framework; API 3+ (4 +, 0 *, 0 ~, 0 -)

```
+ Formatter()  [API 3+]
+ formatFileSize(Context, long): String [static]  [API 3+]
+ formatIpAddress(int): String [static]  [API 3+, deprecated in 15]
+ formatShortFileSize(Context, long): String [static]  [API 5+]
```

## Time — framework; API 3+, deprecated in 22 (29 +, 0 *, 0 ~, 0 -)

```
+ Time()  [API 3+, deprecated in 29]
+ Time(String)  [API 3+, deprecated in 29]
+ Time(Time)  [API 3+, deprecated in 29]
+ after(Time): boolean  [API 3+, deprecated in 29]
+ allDay [field]  [API 3+, deprecated in 29]
+ before(Time): boolean  [API 3+, deprecated in 29]
+ clear(String): void  [API 3+, deprecated in 29]
+ compare(Time, Time): int [static]  [API 3+, deprecated in 29]
+ format(String): String  [API 3+, deprecated in 29]
+ format2445(): String  [API 3+, deprecated in 29]
+ format3339(boolean): String  [API 3+, deprecated in 29]
+ getActualMaximum(int): int  [API 3+, deprecated in 29]
+ getCurrentTimezone(): String [static]  [API 3+, deprecated in 29]
+ getJulianDay(long, long): int [static]  [API 3+, deprecated in 29]
+ getJulianMondayFromWeeksSinceEpoch(int): int [static]  [API 11+, deprecated in 29]
+ getWeekNumber(): int  [API 3+, deprecated in 29]
+ getWeeksSinceEpochFromJulianDay(int, int): int [static]  [API 11+, deprecated in 29]
+ gmtoff [field]  [API 3+, deprecated in 29]
+ hour [field]  [API 3+, deprecated in 29]
+ isDst [field]  [API 3+, deprecated in 29]
+ isEpoch(Time): boolean [static]  [API 3+, deprecated in 29]
+ minute [field]  [API 3+, deprecated in 29]
+ month [field]  [API 3+, deprecated in 29]
+ monthDay [field]  [API 3+, deprecated in 29]
+ normalize(boolean): long  [API 3+, deprecated in 29]
+ parse(String): boolean  [API 3+, deprecated in 29]
+ parse3339(String): boolean  [API 3+, deprecated in 29]
+ second [field]  [API 3+, deprecated in 29]
+ set(Time): void  [API 3+, deprecated in 29]
+ set(int, int, int): void  [API 3+, deprecated in 29]
+ set(int, int, int, int, int, int): void  [API 3+, deprecated in 29]
+ set(long): void  [API 3+, deprecated in 29]
+ setJulianDay(int): long  [API 3+, deprecated in 29]
+ setToNow(): void  [API 3+, deprecated in 29]
+ switchTimezone(String): void  [API 3+, deprecated in 29]
+ timezone [field]  [API 3+, deprecated in 29]
+ toMillis(boolean): long  [API 3+, deprecated in 29]
+ toString(): String  [API 3+]
+ weekDay [field]  [API 3+, deprecated in 29]
+ year [field]  [API 3+, deprecated in 29]
+ yearDay [field]  [API 3+, deprecated in 29]
```


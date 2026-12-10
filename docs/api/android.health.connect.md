# android.health.connect

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## AggregateRecordsGroupedByDurationResponse — framework; API 34+ (5 +, 0 *, 0 ~, 0 -)

```
+ get(AggregationType): Object  [API 34+]
+ getDataOrigins(AggregationType): Set  [API 35+]
+ getEndTime(): Instant  [API 34+]
+ getStartTime(): Instant  [API 34+]
+ getZoneOffset(AggregationType): ZoneOffset  [API 34+]
```

## AggregateRecordsGroupedByPeriodResponse — framework; API 34+ (5 +, 0 *, 0 ~, 0 -)

```
+ get(AggregationType): Object  [API 34+]
+ getDataOrigins(AggregationType): Set  [API 35+]
+ getEndTime(): LocalDateTime  [API 34+]
+ getStartTime(): LocalDateTime  [API 34+]
+ getZoneOffset(AggregationType): ZoneOffset  [API 34+]
```

## AggregateRecordsRequest — framework; API 34+ (3 +, 0 *, 0 ~, 0 -)

```
+ getAggregationTypes(): Set  [API 34+]
+ getDataOriginsFilters(): Set  [API 34+]
+ getTimeRangeFilter(): TimeRangeFilter  [API 34+]
```

## AggregateRecordsRequest.Builder — framework; API 34+ (4 +, 0 *, 0 ~, 0 -)

```
+ Builder(TimeRangeFilter)  [API 34+]
+ addAggregationType(AggregationType): AggregateRecordsRequest.Builder  [API 34+]
+ addDataOriginsFilter(DataOrigin): AggregateRecordsRequest.Builder  [API 34+]
+ build(): AggregateRecordsRequest  [API 34+]
```

## AggregateRecordsResponse — framework; API 34+ (3 +, 0 *, 0 ~, 0 -)

```
+ get(AggregationType): Object  [API 34+]
+ getDataOrigins(AggregationType): Set  [API 34+]
+ getZoneOffset(AggregationType): ZoneOffset  [API 34+]
```

## HealthConnectException — framework; API 34+ (1 +, 0 *, 0 ~, 0 -)

```
+ getErrorCode(): int  [API 34+]
```

## HealthConnectManager — framework; API 34+ (10 +, 0 *, 0 ~, 0 -)

```
+ aggregate(AggregateRecordsRequest, Executor, OutcomeReceiver): void  [API 34+]
+ aggregateGroupByDuration(AggregateRecordsRequest, Duration, Executor, OutcomeReceiver): void  [API 34+]
+ aggregateGroupByPeriod(AggregateRecordsRequest, Period, Executor, OutcomeReceiver): void  [API 34+]
+ deleteRecords(Class, TimeRangeFilter, Executor, OutcomeReceiver): void  [API 34+]
+ deleteRecords(List, Executor, OutcomeReceiver): void  [API 34+]
+ getChangeLogToken(ChangeLogTokenRequest, Executor, OutcomeReceiver): void  [API 34+]
+ getChangeLogs(ChangeLogsRequest, Executor, OutcomeReceiver): void  [API 34+]
+ insertRecords(List, Executor, OutcomeReceiver): void  [API 34+]
+ readRecords(ReadRecordsRequest, Executor, OutcomeReceiver): void  [API 34+]
+ updateRecords(List, Executor, OutcomeReceiver): void  [API 34+]
```

## HealthPermissions — framework; API 34+ (0 +, 0 *, 0 ~, 0 -)

## InsertRecordsResponse — framework; API 34+ (1 +, 0 *, 0 ~, 0 -)

```
+ getRecords(): List  [API 34+]
```

## LocalTimeRangeFilter — framework; API 34+ (5 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 34+]
+ getEndTime(): LocalDateTime  [API 34+]
+ getStartTime(): LocalDateTime  [API 34+]
+ hashCode(): int  [API 34+]
+ isBounded(): boolean  [API 34+]
```

## LocalTimeRangeFilter.Builder — framework; API 34+ (4 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 34+]
+ build(): LocalTimeRangeFilter  [API 34+]
+ setEndTime(LocalDateTime): LocalTimeRangeFilter.Builder  [API 34+]
+ setStartTime(LocalDateTime): LocalTimeRangeFilter.Builder  [API 34+]
```

## ReadRecordsRequest — framework; API 34+ (1 +, 0 *, 0 ~, 0 -)

```
+ getRecordType(): Class  [API 34+]
```

## ReadRecordsRequestUsingFilters — framework; API 34+ (5 +, 0 *, 0 ~, 0 -)

```
+ getDataOrigins(): Set  [API 34+]
+ getPageSize(): int  [API 34+]
+ getPageToken(): long  [API 34+]
+ getTimeRangeFilter(): TimeRangeFilter  [API 34+]
+ isAscending(): boolean  [API 34+]
```

## ReadRecordsRequestUsingFilters.Builder — framework; API 34+ (7 +, 0 *, 0 ~, 0 -)

```
+ Builder(Class)  [API 34+]
+ addDataOrigins(DataOrigin): ReadRecordsRequestUsingFilters.Builder  [API 34+]
+ build(): ReadRecordsRequestUsingFilters  [API 34+]
+ setAscending(boolean): ReadRecordsRequestUsingFilters.Builder  [API 34+]
+ setPageSize(int): ReadRecordsRequestUsingFilters.Builder  [API 34+]
+ setPageToken(long): ReadRecordsRequestUsingFilters.Builder  [API 34+]
+ setTimeRangeFilter(TimeRangeFilter): ReadRecordsRequestUsingFilters.Builder  [API 34+]
```

## ReadRecordsRequestUsingIds — framework; API 34+ (1 +, 0 *, 0 ~, 0 -)

```
+ getRecordIdFilters(): List  [API 34+]
```

## ReadRecordsRequestUsingIds.Builder — framework; API 34+ (4 +, 0 *, 0 ~, 0 -)

```
+ Builder(Class)  [API 34+]
+ addClientRecordId(String): ReadRecordsRequestUsingIds.Builder  [API 34+]
+ addId(String): ReadRecordsRequestUsingIds.Builder  [API 34+]
+ build(): ReadRecordsRequestUsingIds  [API 34+]
```

## ReadRecordsResponse — framework; API 34+ (2 +, 0 *, 0 ~, 0 -)

```
+ getNextPageToken(): long  [API 34+]
+ getRecords(): List  [API 34+]
```

## RecordIdFilter — framework; API 34+ (5 +, 0 *, 0 ~, 0 -)

```
+ fromClientRecordId(Class, String): RecordIdFilter [static]  [API 34+]
+ fromId(Class, String): RecordIdFilter [static]  [API 34+]
+ getClientRecordId(): String  [API 34+]
+ getId(): String  [API 34+]
+ getRecordType(): Class  [API 34+]
```

## TimeInstantRangeFilter — framework; API 34+ (5 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 34+]
+ getEndTime(): Instant  [API 34+]
+ getStartTime(): Instant  [API 34+]
+ hashCode(): int  [API 34+]
+ isBounded(): boolean  [API 34+]
```

## TimeInstantRangeFilter.Builder — framework; API 34+ (4 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 34+]
+ build(): TimeInstantRangeFilter  [API 34+]
+ setEndTime(Instant): TimeInstantRangeFilter.Builder  [API 34+]
+ setStartTime(Instant): TimeInstantRangeFilter.Builder  [API 34+]
```

## TimeRangeFilter — framework; API 34+ (0 +, 0 *, 0 ~, 0 -)


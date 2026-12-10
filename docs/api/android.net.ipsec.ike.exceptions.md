# android.net.ipsec.ike.exceptions

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## IkeException — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## IkeIOException — framework; API 33+ (2 +, 0 *, 1 ~, 0 -)

```
+ IkeIOException(IOException)  [API 33+]
+ getCause(): IOException  [API 33+]
~ initCause(Throwable): Throwable  [API 33+]
```

## IkeInternalException — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ IkeInternalException(String, Throwable)  [API 31+]
+ IkeInternalException(Throwable)  [API 31+]
```

## IkeNetworkLostException — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ IkeNetworkLostException(Network)  [API 31+]
+ getNetwork(): Network  [API 31+]
```

## IkeNonProtocolException — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## IkeProtocolException — framework; API 31+ (1 +, 0 *, 0 ~, 0 -)

```
+ getErrorType(): int  [API 31+]
```

## IkeTimeoutException — framework; API 33+ (1 +, 0 *, 0 ~, 0 -)

```
+ IkeTimeoutException(String)  [API 33+]
```

## InvalidKeException — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ InvalidKeException(int)  [API 31+]
+ getDhGroup(): int  [API 31+]
```

## InvalidMajorVersionException — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ InvalidMajorVersionException(byte)  [API 31+]
+ getMajorVersion(): byte  [API 31+]
```

## InvalidSelectorsException — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ InvalidSelectorsException(int, byte[])  [API 31+]
+ getIpSecPacketInfo(): byte[]  [API 31+]
+ getIpSecSpi(): int  [API 31+]
```


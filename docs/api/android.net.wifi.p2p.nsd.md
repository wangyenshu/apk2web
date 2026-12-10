# android.net.wifi.p2p.nsd

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## WifiP2pDnsSdServiceInfo — framework; API 16+ (1 +, 0 *, 0 ~, 0 -)

```
+ newInstance(String, String, Map): WifiP2pDnsSdServiceInfo [static]  [API 16+]
```

## WifiP2pDnsSdServiceRequest — framework; API 16+ (3 +, 0 *, 0 ~, 0 -)

```
+ newInstance(): WifiP2pDnsSdServiceRequest [static]  [API 16+]
+ newInstance(String): WifiP2pDnsSdServiceRequest [static]  [API 16+]
+ newInstance(String, String): WifiP2pDnsSdServiceRequest [static]  [API 16+]
```

## WifiP2pServiceInfo — framework; API 16+ (3 +, 0 *, 1 ~, 0 -)

```
~ describeContents(): int  [API 16+]
+ equals(Object): boolean  [API 16+]
+ hashCode(): int  [API 16+]
+ writeToParcel(Parcel, int): void  [API 16+]
```

## WifiP2pServiceRequest — framework; API 16+ (5 +, 0 *, 1 ~, 0 -)

```
~ describeContents(): int  [API 16+]
+ equals(Object): boolean  [API 16+]
+ hashCode(): int  [API 16+]
+ newInstance(int): WifiP2pServiceRequest [static]  [API 16+]
+ newInstance(int, String): WifiP2pServiceRequest [static]  [API 16+]
+ writeToParcel(Parcel, int): void  [API 16+]
```

## WifiP2pUpnpServiceInfo — framework; API 16+ (1 +, 0 *, 0 ~, 0 -)

```
+ newInstance(String, String, List): WifiP2pUpnpServiceInfo [static]  [API 16+]
```

## WifiP2pUpnpServiceRequest — framework; API 16+ (2 +, 0 *, 0 ~, 0 -)

```
+ newInstance(): WifiP2pUpnpServiceRequest [static]  [API 16+]
+ newInstance(String): WifiP2pUpnpServiceRequest [static]  [API 16+]
```


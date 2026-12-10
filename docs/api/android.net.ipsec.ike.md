# android.net.ipsec.ike

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## ChildSaProposal — framework; API 31+ (4 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getSupportedEncryptionAlgorithms(): Set [static]  [API 31+]
+ getSupportedIntegrityAlgorithms(): Set [static]  [API 31+]
+ hashCode(): int  [API 31+]
```

## ChildSaProposal.Builder — framework; API 31+ (5 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 31+]
+ addDhGroup(int): ChildSaProposal.Builder  [API 31+]
+ addEncryptionAlgorithm(int, int): ChildSaProposal.Builder  [API 31+]
+ addIntegrityAlgorithm(int): ChildSaProposal.Builder  [API 31+]
+ build(): ChildSaProposal  [API 31+]
```

## ChildSessionCallback — framework; API 31+ (5 +, 0 *, 0 ~, 0 -)

```
+ onClosed(): void  [API 31+]
+ onClosedWithException(IkeException): void  [API 31+]
+ onIpSecTransformCreated(IpSecTransform, int): void  [API 31+]
+ onIpSecTransformDeleted(IpSecTransform, int): void  [API 31+]
+ onOpened(ChildSessionConfiguration): void  [API 31+]
```

## ChildSessionConfiguration — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ getInboundTrafficSelectors(): List  [API 31+]
+ getOutboundTrafficSelectors(): List  [API 31+]
```

## ChildSessionConfiguration.Builder — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ Builder(List, List)  [API 31+]
+ build(): ChildSessionConfiguration  [API 31+]
```

## ChildSessionParams — framework; API 31+ (7 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getChildSaProposals(): List  [API 31+]
+ getHardLifetimeSeconds(): int  [API 31+]
+ getInboundTrafficSelectors(): List  [API 31+]
+ getOutboundTrafficSelectors(): List  [API 31+]
+ getSoftLifetimeSeconds(): int  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeDerAsn1DnIdentification — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ IkeDerAsn1DnIdentification(X500Principal)  [API 31+]
+ derAsn1Dn [field]  [API 31+]
+ equals(Object): boolean  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeFqdnIdentification — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ IkeFqdnIdentification(String)  [API 31+]
+ equals(Object): boolean  [API 31+]
+ fqdn [field]  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeIdentification — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## IkeIpv4AddrIdentification — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ IkeIpv4AddrIdentification(Inet4Address)  [API 31+]
+ equals(Object): boolean  [API 31+]
+ hashCode(): int  [API 31+]
+ ipv4Address [field]  [API 31+]
```

## IkeIpv6AddrIdentification — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ IkeIpv6AddrIdentification(Inet6Address)  [API 31+]
+ equals(Object): boolean  [API 31+]
+ hashCode(): int  [API 31+]
+ ipv6Address [field]  [API 31+]
```

## IkeKeyIdIdentification — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ IkeKeyIdIdentification(byte[])  [API 31+]
+ equals(Object): boolean  [API 31+]
+ hashCode(): int  [API 31+]
+ keyId [field]  [API 31+]
```

## IkeRfc822AddrIdentification — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ IkeRfc822AddrIdentification(String)  [API 31+]
+ equals(Object): boolean  [API 31+]
+ hashCode(): int  [API 31+]
+ rfc822Name [field]  [API 31+]
```

## IkeSaProposal — framework; API 31+ (6 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getPseudorandomFunctions(): List  [API 31+]
+ getSupportedEncryptionAlgorithms(): Set [static]  [API 31+]
+ getSupportedIntegrityAlgorithms(): Set [static]  [API 31+]
+ getSupportedPseudorandomFunctions(): Set [static]  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeSaProposal.Builder — framework; API 31+ (6 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 31+]
+ addDhGroup(int): IkeSaProposal.Builder  [API 31+]
+ addEncryptionAlgorithm(int, int): IkeSaProposal.Builder  [API 31+]
+ addIntegrityAlgorithm(int): IkeSaProposal.Builder  [API 31+]
+ addPseudorandomFunction(int): IkeSaProposal.Builder  [API 31+]
+ build(): IkeSaProposal  [API 31+]
```

## IkeSession — framework; API 31+ (7 +, 0 *, 0 ~, 0 -)

```
+ IkeSession(Context, IkeSessionParams, ChildSessionParams, Executor, IkeSessionCallback, ChildSessionCallback)  [API 31+]
+ close(): void  [API 31+]
+ closeChildSession(ChildSessionCallback): void  [API 31+]
+ dump(PrintWriter): void  [API 35+]
+ finalize(): void  [API 31+]
+ kill(): void  [API 31+]
+ openChildSession(ChildSessionParams, ChildSessionCallback): void  [API 31+]
```

## IkeSessionCallback — framework; API 31+ (4 +, 0 *, 0 ~, 0 -)

```
+ onClosed(): void  [API 31+]
+ onClosedWithException(IkeException): void  [API 31+]
+ onError(IkeException): void  [API 31+]
+ onOpened(IkeSessionConfiguration): void  [API 31+]
```

## IkeSessionConfiguration — framework; API 31+ (5 +, 0 *, 0 ~, 0 -)

```
+ getEapInfo(): EapInfo  [API 33+]
+ getIkeSessionConnectionInfo(): IkeSessionConnectionInfo  [API 31+]
+ getRemoteApplicationVersion(): String  [API 31+]
+ getRemoteVendorIds(): List  [API 31+]
+ isIkeExtensionEnabled(int): boolean  [API 31+]
```

## IkeSessionConfiguration.Builder — framework; API 31+ (9 +, 0 *, 0 ~, 0 -)

```
+ Builder(IkeSessionConnectionInfo)  [API 31+]
+ addIkeExtension(int): IkeSessionConfiguration.Builder  [API 31+]
+ addRemoteVendorId(byte[]): IkeSessionConfiguration.Builder  [API 31+]
+ build(): IkeSessionConfiguration  [API 31+]
+ clearIkeExtensions(): IkeSessionConfiguration.Builder  [API 31+]
+ clearRemoteApplicationVersion(): IkeSessionConfiguration.Builder  [API 31+]
+ clearRemoteVendorIds(): IkeSessionConfiguration.Builder  [API 31+]
+ setEapInfo(EapInfo): IkeSessionConfiguration.Builder  [API 33+]
+ setRemoteApplicationVersion(String): IkeSessionConfiguration.Builder  [API 31+]
```

## IkeSessionConnectionInfo — framework; API 31+ (4 +, 0 *, 0 ~, 0 -)

```
+ IkeSessionConnectionInfo(InetAddress, InetAddress, Network)  [API 31+]
+ getLocalAddress(): InetAddress  [API 31+]
+ getNetwork(): Network  [API 31+]
+ getRemoteAddress(): InetAddress  [API 31+]
```

## IkeSessionParams — framework; API 31+ (16 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getDpdDelaySeconds(): int  [API 31+]
+ getHardLifetimeSeconds(): int  [API 31+]
+ getIkeOptions(): Set  [API 35+]
+ getIkeSaProposals(): List  [API 31+]
+ getLocalAuthConfig(): IkeSessionParams.IkeAuthConfig  [API 31+]
+ getLocalIdentification(): IkeIdentification  [API 31+]
+ getNattKeepAliveDelaySeconds(): int  [API 31+]
+ getNetwork(): Network  [API 31+]
+ getRemoteAuthConfig(): IkeSessionParams.IkeAuthConfig  [API 31+]
+ getRemoteIdentification(): IkeIdentification  [API 31+]
+ getRetransmissionTimeoutsMillis(): int[]  [API 31+]
+ getServerHostname(): String  [API 31+]
+ getSoftLifetimeSeconds(): int  [API 31+]
+ hasIkeOption(int): boolean  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeSessionParams.Builder — framework; API 31+ (18 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 31+]
+ Builder(IkeSessionParams)  [API 31+]
+ addIkeOption(int): IkeSessionParams.Builder  [API 31+]
+ addIkeSaProposal(IkeSaProposal): IkeSessionParams.Builder  [API 31+]
+ build(): IkeSessionParams  [API 31+]
+ removeIkeOption(int): IkeSessionParams.Builder  [API 31+]
+ setAuthDigitalSignature(X509Certificate, X509Certificate, List, PrivateKey): IkeSessionParams.Builder  [API 31+]
+ setAuthDigitalSignature(X509Certificate, X509Certificate, PrivateKey): IkeSessionParams.Builder  [API 31+]
+ setAuthEap(X509Certificate, EapSessionConfig): IkeSessionParams.Builder  [API 31+]
+ setAuthPsk(byte[]): IkeSessionParams.Builder  [API 31+]
+ setDpdDelaySeconds(int): IkeSessionParams.Builder  [API 31+]
+ setLifetimeSeconds(int, int): IkeSessionParams.Builder  [API 31+]
+ setLocalIdentification(IkeIdentification): IkeSessionParams.Builder  [API 31+]
+ setNattKeepAliveDelaySeconds(int): IkeSessionParams.Builder  [API 31+]
+ setNetwork(Network): IkeSessionParams.Builder  [API 31+]
+ setRemoteIdentification(IkeIdentification): IkeSessionParams.Builder  [API 31+]
+ setRetransmissionTimeoutsMillis(int[]): IkeSessionParams.Builder  [API 31+]
+ setServerHostname(String): IkeSessionParams.Builder  [API 31+]
```

## IkeSessionParams.IkeAuthConfig — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeSessionParams.IkeAuthDigitalSignLocalConfig — framework; API 31+ (5 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getClientEndCertificate(): X509Certificate  [API 31+]
+ getIntermediateCertificates(): List  [API 31+]
+ getPrivateKey(): PrivateKey  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeSessionParams.IkeAuthDigitalSignRemoteConfig — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getRemoteCaCert(): X509Certificate  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeSessionParams.IkeAuthEapConfig — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getEapConfig(): EapSessionConfig  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeSessionParams.IkeAuthPskConfig — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getPsk(): byte[]  [API 31+]
+ hashCode(): int  [API 31+]
```

## IkeTrafficSelector — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ IkeTrafficSelector(int, int, InetAddress, InetAddress)  [API 31+]
+ endPort [field]  [API 31+]
+ endingAddress [field]  [API 31+]
+ equals(Object): boolean  [API 31+]
+ hashCode(): int  [API 31+]
+ startPort [field]  [API 31+]
+ startingAddress [field]  [API 31+]
```

## IkeTunnelConnectionParams — framework; API 31+ (5 +, 0 *, 0 ~, 0 -)

```
+ IkeTunnelConnectionParams(IkeSessionParams, TunnelModeChildSessionParams)  [API 31+]
+ equals(Object): boolean  [API 31+]
+ getIkeSessionParams(): IkeSessionParams  [API 31+]
+ getTunnelModeChildSessionParams(): TunnelModeChildSessionParams  [API 31+]
+ hashCode(): int  [API 31+]
```

## SaProposal — framework; API 31+ (7 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getDhGroups(): List  [API 31+]
+ getEncryptionAlgorithms(): List  [API 31+]
+ getIntegrityAlgorithms(): List  [API 31+]
+ getSupportedDhGroups(): Set [static]  [API 31+]
+ hashCode(): int  [API 31+]
+ toString(): String  [API 31+]
```

## TransportModeChildSessionParams — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## TransportModeChildSessionParams.Builder — framework; API 31+ (7 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 31+]
+ Builder(TransportModeChildSessionParams)  [API 31+]
+ addChildSaProposal(ChildSaProposal): TransportModeChildSessionParams.Builder  [API 31+]
+ addInboundTrafficSelectors(IkeTrafficSelector): TransportModeChildSessionParams.Builder  [API 31+]
+ addOutboundTrafficSelectors(IkeTrafficSelector): TransportModeChildSessionParams.Builder  [API 31+]
+ build(): TransportModeChildSessionParams  [API 31+]
+ setLifetimeSeconds(int, int): TransportModeChildSessionParams.Builder  [API 31+]
```

## TunnelModeChildSessionParams — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ equals(Object): boolean  [API 31+]
+ getConfigurationRequests(): List  [API 31+]
+ hashCode(): int  [API 31+]
```

## TunnelModeChildSessionParams.Builder — framework; API 31+ (12 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 31+]
+ Builder(TunnelModeChildSessionParams)  [API 31+]
+ addChildSaProposal(ChildSaProposal): TunnelModeChildSessionParams.Builder  [API 31+]
+ addInboundTrafficSelectors(IkeTrafficSelector): TunnelModeChildSessionParams.Builder  [API 31+]
+ addInternalAddressRequest(Inet4Address): TunnelModeChildSessionParams.Builder  [API 31+]
+ addInternalAddressRequest(Inet6Address, int): TunnelModeChildSessionParams.Builder  [API 31+]
+ addInternalAddressRequest(int): TunnelModeChildSessionParams.Builder  [API 31+]
+ addInternalDhcpServerRequest(int): TunnelModeChildSessionParams.Builder  [API 31+]
+ addInternalDnsServerRequest(int): TunnelModeChildSessionParams.Builder  [API 31+]
+ addOutboundTrafficSelectors(IkeTrafficSelector): TunnelModeChildSessionParams.Builder  [API 31+]
+ build(): TunnelModeChildSessionParams  [API 31+]
+ setLifetimeSeconds(int, int): TunnelModeChildSessionParams.Builder  [API 31+]
```

## TunnelModeChildSessionParams.ConfigRequestIpv4Address — framework; API 31+ (1 +, 0 *, 0 ~, 0 -)

```
+ getAddress(): Inet4Address  [API 31+]
```

## TunnelModeChildSessionParams.ConfigRequestIpv4DhcpServer — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## TunnelModeChildSessionParams.ConfigRequestIpv4DnsServer — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## TunnelModeChildSessionParams.ConfigRequestIpv4Netmask — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## TunnelModeChildSessionParams.ConfigRequestIpv6Address — framework; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ getAddress(): Inet6Address  [API 31+]
+ getPrefixLength(): int  [API 31+]
```

## TunnelModeChildSessionParams.ConfigRequestIpv6DnsServer — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

## TunnelModeChildSessionParams.TunnelModeChildConfigRequest — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)


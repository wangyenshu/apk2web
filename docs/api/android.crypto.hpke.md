# android.crypto.hpke

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## HpkeSpi — framework; API 35+ (7 +, 0 *, 0 ~, 0 -)

```
+ engineExport(int, byte[]): byte[]  [API 35+]
+ engineInitRecipient(byte[], PrivateKey, byte[], PublicKey, byte[], byte[]): void  [API 35+]
+ engineInitSender(PublicKey, byte[], PrivateKey, byte[], byte[]): void  [API 35+]
+ engineInitSenderWithSeed(PublicKey, byte[], PrivateKey, byte[], byte[], byte[]): void  [API 35+]
+ engineOpen(byte[], byte[]): byte[]  [API 35+]
+ engineSeal(byte[], byte[]): byte[]  [API 35+]
+ getEncapsulated(): byte[]  [API 35+]
```

## XdhKeySpec — framework; API 35+ (4 +, 0 *, 1 ~, 0 -)

```
+ XdhKeySpec(byte[])  [API 35+]
+ equals(Object): boolean  [API 35+]
~ getFormat(): String  [API 35+]
+ getKey(): byte[]  [API 35+]
+ hashCode(): int  [API 35+]
```


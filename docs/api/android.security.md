# android.security

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## AppUriAuthenticationPolicy — framework; API 31+ (5 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 31+]
~ describeContents(): int  [API 31+]
+ equals(Object): boolean  [API 31+]
+ getAppAndUriMappings(): Map  [API 31+]
+ hashCode(): int  [API 31+]
+ toString(): String  [API 31+]
+ writeToParcel(Parcel, int): void  [API 31+]
```

## AppUriAuthenticationPolicy.Builder — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 31+]
+ addAppAndUriMapping(String, Uri, String): AppUriAuthenticationPolicy.Builder  [API 31+]
+ build(): AppUriAuthenticationPolicy  [API 31+]
```

## AttestedKeyPair — framework; API 28+ (3 +, 0 *, 0 ~, 0 -)

```
+ AttestedKeyPair(KeyPair, List)  [API 30+]
+ getAttestationRecord(): List  [API 28+]
+ getKeyPair(): KeyPair  [API 28+]
```

## ConfirmationAlreadyPresentingException — declaration; API 28+ (2 +, 0 *, 0 ~, 0 -)

```
+ ConfirmationAlreadyPresentingException()  [API 28+]
+ ConfirmationAlreadyPresentingException(String)  [API 28+]
```

## ConfirmationCallback — declaration; API 28+ (5 +, 0 *, 0 ~, 0 -)

```
+ ConfirmationCallback()  [API 28+]
+ onCanceled(): void  [API 28+]
+ onConfirmed(byte[]): void  [API 28+]
+ onDismissed(): void  [API 28+]
+ onError(Throwable): void  [API 28+]
```

## ConfirmationNotAvailableException — declaration; API 28+ (2 +, 0 *, 0 ~, 0 -)

```
+ ConfirmationNotAvailableException()  [API 28+]
+ ConfirmationNotAvailableException(String)  [API 28+]
```

## ConfirmationPrompt — framework; API 28+ (3 +, 0 *, 0 ~, 0 -)

```
+ cancelPrompt(): void  [API 28+]
+ isSupported(Context): boolean [static]  [API 28+]
+ presentPrompt(Executor, ConfirmationCallback): void  [API 28+]
```

## ConfirmationPrompt.Builder — framework; API 28+ (4 +, 0 *, 0 ~, 0 -)

```
+ Builder(Context)  [API 28+]
+ build(): ConfirmationPrompt  [API 28+]
+ setExtraData(byte[]): ConfirmationPrompt.Builder  [API 28+]
+ setPromptText(CharSequence): ConfirmationPrompt.Builder  [API 28+]
```

## FileIntegrityManager — framework; API 30+ (1 +, 0 *, 1 ~, 0 -)

```
~ isApkVeritySupported(): boolean  [API 30+]
+ isAppSourceCertificateTrusted(X509Certificate): boolean  [API 30+, deprecated in 35]
```

## KeyChain — framework; API 14+ (8 +, 0 *, 4 ~, 0 -)

```
+ KeyChain()  [API 14+]
+ choosePrivateKeyAlias(Activity, KeyChainAliasCallback, String[], Principal[], String, int, String): void [static]  [API 14+]
+ choosePrivateKeyAlias(Activity, KeyChainAliasCallback, String[], Principal[], Uri, String): void [static]  [API 23+]
+ createInstallIntent(): Intent [static]  [API 14+]
+ createManageCredentialsIntent(AppUriAuthenticationPolicy): Intent [static]  [API 31+]
+ getCertificateChain(Context, String): X509Certificate[] [static]  [API 14+]
~ getCredentialManagementAppPolicy(Context): AppUriAuthenticationPolicy [static]  [API 31+]
+ getPrivateKey(Context, String): PrivateKey [static]  [API 14+]
~ isBoundKeyAlgorithm(String): boolean [static]  [API 18+, deprecated in 23]
~ isCredentialManagementApp(Context): boolean [static]  [API 31+]
+ isKeyAlgorithmSupported(String): boolean [static]  [API 18+]
~ removeCredentialManagementApp(Context): boolean [static]  [API 31+]
```

## KeyChainAliasCallback — declaration; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ alias(String): void  [API 14+]
```

## KeyChainException — declaration; API 14+ (4 +, 0 *, 0 ~, 0 -)

```
+ KeyChainException()  [API 14+]
+ KeyChainException(String)  [API 14+]
+ KeyChainException(String, Throwable)  [API 14+]
+ KeyChainException(Throwable)  [API 14+]
```

## KeyPairGeneratorSpec — framework; API 18+, deprecated in 23 (9 +, 0 *, 1 ~, 0 -)

```
+ getAlgorithmParameterSpec(): AlgorithmParameterSpec  [API 19+, deprecated in 29]
+ getContext(): Context  [API 18+, deprecated in 29]
+ getEndDate(): Date  [API 18+, deprecated in 29]
+ getKeySize(): int  [API 19+, deprecated in 29]
+ getKeyType(): String  [API 19+, deprecated in 29]
+ getKeystoreAlias(): String  [API 18+, deprecated in 29]
+ getSerialNumber(): BigInteger  [API 18+, deprecated in 29]
+ getStartDate(): Date  [API 18+, deprecated in 29]
+ getSubjectDN(): X500Principal  [API 18+, deprecated in 29]
~ isEncryptionRequired(): boolean  [API 18+, deprecated in 29]
```

## KeyPairGeneratorSpec.Builder — framework; API 18+, deprecated in 23 (10 +, 0 *, 1 ~, 0 -)

```
+ Builder(Context)  [API 18+, deprecated in 29]
+ build(): KeyPairGeneratorSpec  [API 18+, deprecated in 29]
+ setAlgorithmParameterSpec(AlgorithmParameterSpec): KeyPairGeneratorSpec.Builder  [API 19+, deprecated in 29]
+ setAlias(String): KeyPairGeneratorSpec.Builder  [API 18+, deprecated in 29]
~ setEncryptionRequired(): KeyPairGeneratorSpec.Builder  [API 18+, deprecated in 29]
+ setEndDate(Date): KeyPairGeneratorSpec.Builder  [API 18+, deprecated in 29]
+ setKeySize(int): KeyPairGeneratorSpec.Builder  [API 19+, deprecated in 29]
+ setKeyType(String): KeyPairGeneratorSpec.Builder  [API 19+, deprecated in 29]
+ setSerialNumber(BigInteger): KeyPairGeneratorSpec.Builder  [API 18+, deprecated in 29]
+ setStartDate(Date): KeyPairGeneratorSpec.Builder  [API 18+, deprecated in 29]
+ setSubject(X500Principal): KeyPairGeneratorSpec.Builder  [API 18+, deprecated in 29]
```

## KeyStoreException — framework; API 33+ (6 +, 0 *, 0 ~, 0 -)

```
+ getNumericErrorCode(): int  [API 33+]
+ getRetryPolicy(): int  [API 33+]
+ isSystemError(): boolean  [API 33+]
+ isTransientFailure(): boolean  [API 33+]
+ requiresUserAuthentication(): boolean  [API 33+]
+ toString(): String  [API 33+]
```

## KeyStoreParameter — framework; API 18+, deprecated in 23 (0 +, 0 *, 1 ~, 0 -)

```
~ isEncryptionRequired(): boolean  [API 18+, deprecated in 29]
```

## KeyStoreParameter.Builder — framework; API 18+, deprecated in 23 (2 +, 0 *, 1 ~, 0 -)

```
+ Builder(Context)  [API 18+, deprecated in 29]
+ build(): KeyStoreParameter  [API 18+, deprecated in 29]
~ setEncryptionRequired(boolean): KeyStoreParameter.Builder  [API 18+, deprecated in 29]
```

## NetworkSecurityPolicy — framework; API 23+ (3 +, 0 *, 0 ~, 0 -)

```
+ getInstance(): NetworkSecurityPolicy [static]  [API 23+]
+ isCleartextTrafficPermitted(): boolean  [API 23+]
+ isCleartextTrafficPermitted(String): boolean  [API 24+]
```


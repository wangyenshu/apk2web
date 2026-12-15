# android.net.sip

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## SipAudioCall — declaration; API 9+, deprecated in 31 (21 +, 0 *, 0 ~, 0 -)

```
+ SipAudioCall(Context, SipProfile)  [API 9+, deprecated in 31]
+ answerCall(int): void  [API 9+, deprecated in 31]
+ attachCall(SipSession, String): void  [API 9+, deprecated in 31]
+ close(): void  [API 9+, deprecated in 31]
+ continueCall(int): void  [API 9+, deprecated in 31]
+ endCall(): void  [API 9+, deprecated in 31]
+ getLocalProfile(): SipProfile  [API 9+, deprecated in 31]
+ getPeerProfile(): SipProfile  [API 9+, deprecated in 31]
+ getState(): int  [API 9+, deprecated in 31]
+ holdCall(int): void  [API 9+, deprecated in 31]
+ isInCall(): boolean  [API 9+, deprecated in 31]
+ isMuted(): boolean  [API 9+, deprecated in 31]
+ isOnHold(): boolean  [API 9+, deprecated in 31]
+ makeCall(SipProfile, SipSession, int): void  [API 9+, deprecated in 31]
+ sendDtmf(int): void  [API 9+, deprecated in 31]
+ sendDtmf(int, Message): void  [API 9+, deprecated in 31]
+ setListener(SipAudioCall.Listener): void  [API 9+, deprecated in 31]
+ setListener(SipAudioCall.Listener, boolean): void  [API 9+, deprecated in 31]
+ setSpeakerMode(boolean): void  [API 9+, deprecated in 31]
+ startAudio(): void  [API 9+, deprecated in 31]
+ toggleMute(): void  [API 9+, deprecated in 31]
```

## SipAudioCall.Listener — declaration; API 9+, deprecated in 31 (11 +, 0 *, 0 ~, 0 -)

```
+ Listener()  [API 9+, deprecated in 31]
+ onCallBusy(SipAudioCall): void  [API 9+, deprecated in 31]
+ onCallEnded(SipAudioCall): void  [API 9+, deprecated in 31]
+ onCallEstablished(SipAudioCall): void  [API 9+, deprecated in 31]
+ onCallHeld(SipAudioCall): void  [API 9+, deprecated in 31]
+ onCalling(SipAudioCall): void  [API 9+, deprecated in 31]
+ onChanged(SipAudioCall): void  [API 9+, deprecated in 31]
+ onError(SipAudioCall, int, String): void  [API 9+, deprecated in 31]
+ onReadyToCall(SipAudioCall): void  [API 9+, deprecated in 31]
+ onRinging(SipAudioCall, SipProfile): void  [API 9+, deprecated in 31]
+ onRingingBack(SipAudioCall): void  [API 9+, deprecated in 31]
```

## SipErrorCode — declaration; API 9+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ toString(int): String [static]  [API 9+, deprecated in 31]
```

## SipException — declaration; API 9+, deprecated in 31 (3 +, 0 *, 0 ~, 0 -)

```
+ SipException()  [API 9+, deprecated in 31]
+ SipException(String)  [API 9+, deprecated in 31]
+ SipException(String, Throwable)  [API 9+, deprecated in 31]
```

## SipManager — declaration; API 9+, deprecated in 31 (20 +, 0 *, 0 ~, 0 -)

```
+ close(String): void  [API 9+, deprecated in 31]
+ createSipSession(SipProfile, SipSession.Listener): SipSession  [API 9+, deprecated in 31]
+ getCallId(Intent): String [static]  [API 9+, deprecated in 31]
+ getOfferSessionDescription(Intent): String [static]  [API 9+, deprecated in 31]
+ getSessionFor(Intent): SipSession  [API 9+, deprecated in 31]
+ isApiSupported(Context): boolean [static]  [API 9+, deprecated in 31]
+ isIncomingCallIntent(Intent): boolean [static]  [API 9+, deprecated in 31]
+ isOpened(String): boolean  [API 9+, deprecated in 31]
+ isRegistered(String): boolean  [API 9+, deprecated in 31]
+ isSipWifiOnly(Context): boolean [static]  [API 9+, deprecated in 31]
+ isVoipSupported(Context): boolean [static]  [API 9+, deprecated in 31]
+ makeAudioCall(SipProfile, SipProfile, SipAudioCall.Listener, int): SipAudioCall  [API 9+, deprecated in 31]
+ makeAudioCall(String, String, SipAudioCall.Listener, int): SipAudioCall  [API 9+, deprecated in 31]
+ newInstance(Context): SipManager [static]  [API 9+, deprecated in 31]
+ open(SipProfile): void  [API 9+, deprecated in 31]
+ open(SipProfile, PendingIntent, SipRegistrationListener): void  [API 9+, deprecated in 31]
+ register(SipProfile, int, SipRegistrationListener): void  [API 9+, deprecated in 31]
+ setRegistrationListener(String, SipRegistrationListener): void  [API 9+, deprecated in 31]
+ takeAudioCall(Intent, SipAudioCall.Listener): SipAudioCall  [API 9+, deprecated in 31]
+ unregister(SipProfile, SipRegistrationListener): void  [API 9+, deprecated in 31]
```

## SipProfile — declaration; API 9+, deprecated in 31 (1 +, 14 *, 0 ~, 0 -)

```
+ CREATOR [field]  [API 9+, deprecated in 31]
* describeContents(): int  [API 9+]
* getAuthUserName(): String  [API 12+, deprecated in 31]
* getAutoRegistration(): boolean  [API 9+, deprecated in 31]
* getDisplayName(): String  [API 9+, deprecated in 31]
* getPassword(): String  [API 9+, deprecated in 31]
* getPort(): int  [API 9+, deprecated in 31]
* getProfileName(): String  [API 9+, deprecated in 31]
* getProtocol(): String  [API 9+, deprecated in 31]
* getProxyAddress(): String  [API 9+, deprecated in 31]
* getSendKeepAlive(): boolean  [API 9+, deprecated in 31]
* getSipDomain(): String  [API 9+, deprecated in 31]
* getUriString(): String  [API 9+, deprecated in 31]
* getUserName(): String  [API 9+, deprecated in 31]
+ setCallingUid(int): void  [API 30+, deprecated in 31]
* writeToParcel(Parcel, int): void  [API 9+]
```

## SipProfile.Builder — declaration; API 9+, deprecated in 31 (2 +, 11 *, 0 ~, 0 -)

```
* Builder(SipProfile)  [API 9+, deprecated in 31]
* Builder(String)  [API 9+, deprecated in 31]
+ Builder(String, String)  [API 9+, deprecated in 31]
* build(): SipProfile  [API 9+, deprecated in 31]
* setAuthUserName(String): SipProfile.Builder  [API 12+, deprecated in 31]
* setAutoRegistration(boolean): SipProfile.Builder  [API 9+, deprecated in 31]
* setDisplayName(String): SipProfile.Builder  [API 9+, deprecated in 31]
+ setOutboundProxy(String): SipProfile.Builder  [API 9+, deprecated in 31]
* setPassword(String): SipProfile.Builder  [API 9+, deprecated in 31]
* setPort(int): SipProfile.Builder  [API 9+, deprecated in 31]
* setProfileName(String): SipProfile.Builder  [API 9+, deprecated in 31]
* setProtocol(String): SipProfile.Builder  [API 9+, deprecated in 31]
* setSendKeepAlive(boolean): SipProfile.Builder  [API 9+, deprecated in 31]
```

## SipRegistrationListener — declaration; API 9+, deprecated in 31 (3 +, 0 *, 0 ~, 0 -)

```
+ onRegistering(String): void  [API 9+, deprecated in 31]
+ onRegistrationDone(String, long): void  [API 9+, deprecated in 31]
+ onRegistrationFailed(String, int, String): void  [API 9+, deprecated in 31]
```

## SipSession — declaration; API 9+, deprecated in 31 (13 +, 0 *, 0 ~, 0 -)

```
+ answerCall(String, int): void  [API 9+, deprecated in 31]
+ changeCall(String, int): void  [API 9+, deprecated in 31]
+ endCall(): void  [API 9+, deprecated in 31]
+ getCallId(): String  [API 9+, deprecated in 31]
+ getLocalIp(): String  [API 9+, deprecated in 31]
+ getLocalProfile(): SipProfile  [API 9+, deprecated in 31]
+ getPeerProfile(): SipProfile  [API 9+, deprecated in 31]
+ getState(): int  [API 9+, deprecated in 31]
+ isInCall(): boolean  [API 9+, deprecated in 31]
+ makeCall(SipProfile, String, int): void  [API 9+, deprecated in 31]
+ register(int): void  [API 9+, deprecated in 31]
+ setListener(SipSession.Listener): void  [API 9+, deprecated in 31]
+ unregister(): void  [API 9+, deprecated in 31]
```

## SipSession.Listener — declaration; API 9+, deprecated in 31 (13 +, 0 *, 0 ~, 0 -)

```
+ Listener()  [API 9+, deprecated in 31]
+ onCallBusy(SipSession): void  [API 9+, deprecated in 31]
+ onCallChangeFailed(SipSession, int, String): void  [API 9+, deprecated in 31]
+ onCallEnded(SipSession): void  [API 9+, deprecated in 31]
+ onCallEstablished(SipSession, String): void  [API 9+, deprecated in 31]
+ onCalling(SipSession): void  [API 9+, deprecated in 31]
+ onError(SipSession, int, String): void  [API 9+, deprecated in 31]
+ onRegistering(SipSession): void  [API 9+, deprecated in 31]
+ onRegistrationDone(SipSession, int): void  [API 9+, deprecated in 31]
+ onRegistrationFailed(SipSession, int, String): void  [API 9+, deprecated in 31]
+ onRegistrationTimeout(SipSession): void  [API 9+, deprecated in 31]
+ onRinging(SipSession, SipProfile, String): void  [API 9+, deprecated in 31]
+ onRingingBack(SipSession): void  [API 9+, deprecated in 31]
```

## SipSession.State — declaration; API 9+, deprecated in 31 (1 +, 0 *, 0 ~, 0 -)

```
+ toString(int): String [static]  [API 9+, deprecated in 31]
```


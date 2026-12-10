# android.telephony.gsm

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## GsmCellLocation — framework; API 1+, deprecated in 31 (11 +, 0 *, 0 ~, 0 -)

```
+ GsmCellLocation()  [API 1+, deprecated in 31]
+ GsmCellLocation(Bundle)  [API 1+, deprecated in 31]
+ equals(Object): boolean  [API 1+]
+ fillInNotifierBundle(Bundle): void  [API 1+, deprecated in 31]
+ getCid(): int  [API 1+, deprecated in 31]
+ getLac(): int  [API 1+, deprecated in 31]
+ getPsc(): int  [API 9+, deprecated in 31]
+ hashCode(): int  [API 1+]
+ setLacAndCid(int, int): void  [API 1+, deprecated in 31]
+ setStateInvalid(): void  [API 1+, deprecated in 31]
+ toString(): String  [API 1+]
```

## SmsManager — declaration; API 1+, deprecated in 4 (5 +, 0 *, 0 ~, 0 -)

```
+ divideMessage(String): ArrayList  [API 1+, deprecated in 15]
+ getDefault(): SmsManager [static]  [API 1+, deprecated in 15]
+ sendDataMessage(String, String, short, byte[], PendingIntent, PendingIntent): void  [API 1+, deprecated in 15]
+ sendMultipartTextMessage(String, String, ArrayList, ArrayList, ArrayList): void  [API 1+, deprecated in 15]
+ sendTextMessage(String, String, String, PendingIntent, PendingIntent): void  [API 1+, deprecated in 15]
```

## SmsMessage — framework; API 1+, deprecated in 4 (31 +, 0 *, 0 ~, 0 -)

```
+ SmsMessage()  [API 1+, deprecated in 15]
+ calculateLength(CharSequence, boolean): int[] [static]  [API 3+, deprecated in 15]
+ calculateLength(String, boolean): int[] [static]  [API 1+, deprecated in 15]
+ createFromPdu(byte[]): SmsMessage [static]  [API 1+, deprecated in 15]
+ getDisplayMessageBody(): String  [API 1+, deprecated in 15]
+ getDisplayOriginatingAddress(): String  [API 1+, deprecated in 15]
+ getEmailBody(): String  [API 1+, deprecated in 15]
+ getEmailFrom(): String  [API 1+, deprecated in 15]
+ getIndexOnSim(): int  [API 1+, deprecated in 15]
+ getMessageBody(): String  [API 1+, deprecated in 15]
+ getMessageClass(): SmsMessage.MessageClass  [API 1+, deprecated in 15]
+ getOriginatingAddress(): String  [API 1+, deprecated in 15]
+ getPdu(): byte[]  [API 1+, deprecated in 15]
+ getProtocolIdentifier(): int  [API 1+, deprecated in 15]
+ getPseudoSubject(): String  [API 1+, deprecated in 15]
+ getServiceCenterAddress(): String  [API 1+, deprecated in 15]
+ getStatus(): int  [API 1+, deprecated in 15]
+ getStatusOnSim(): int  [API 1+, deprecated in 15]
+ getSubmitPdu(String, String, String, boolean): SmsMessage.SubmitPdu [static]  [API 1+, deprecated in 15]
+ getSubmitPdu(String, String, short, byte[], boolean): SmsMessage.SubmitPdu [static]  [API 1+, deprecated in 15]
+ getTPLayerLengthForPDU(String): int [static]  [API 1+, deprecated in 15]
+ getTimestampMillis(): long  [API 1+, deprecated in 15]
+ getUserData(): byte[]  [API 1+, deprecated in 15]
+ isCphsMwiMessage(): boolean  [API 1+, deprecated in 15]
+ isEmail(): boolean  [API 1+, deprecated in 15]
+ isMWIClearMessage(): boolean  [API 1+, deprecated in 15]
+ isMWISetMessage(): boolean  [API 1+, deprecated in 15]
+ isMwiDontStore(): boolean  [API 1+, deprecated in 15]
+ isReplace(): boolean  [API 1+, deprecated in 15]
+ isReplyPathPresent(): boolean  [API 1+, deprecated in 15]
+ isStatusReportMessage(): boolean  [API 1+, deprecated in 15]
```

## SmsMessage.MessageClass — framework; API 1+, deprecated in 4 (2 +, 0 *, 0 ~, 0 -)

```
+ CLASS_0 [field]  [API 1+, deprecated in 29]
+ CLASS_1 [field]  [API 1+, deprecated in 29]
+ CLASS_2 [field]  [API 1+, deprecated in 29]
+ CLASS_3 [field]  [API 1+, deprecated in 29]
+ UNKNOWN [field]  [API 1+, deprecated in 29]
+ valueOf(String): SmsMessage.MessageClass [static]  [API 1+]
+ values(): SmsMessage.MessageClass[] [static]  [API 1+]
```

## SmsMessage.SubmitPdu — framework; API 1+, deprecated in 4 (2 +, 0 *, 0 ~, 0 -)

```
+ SubmitPdu()  [API 1+, deprecated in 15]
+ encodedMessage [field]  [API 1+, deprecated in 15]
+ encodedScAddress [field]  [API 1+, deprecated in 15]
+ toString(): String  [API 1+]
```


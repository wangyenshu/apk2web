# android.hardware

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## BatteryState — declaration; API 31+ (4 +, 0 *, 0 ~, 0 -)

```
+ BatteryState()  [API 31+]
+ getCapacity(): float  [API 31+]
+ getStatus(): int  [API 31+]
+ isPresent(): boolean  [API 31+]
```

## Camera — framework; API 1+, deprecated in 21 (33 +, 0 *, 0 ~, 0 -)

```
+ addCallbackBuffer(byte[]): void  [API 8+, deprecated in 29]
+ autoFocus(Camera.AutoFocusCallback): void  [API 1+, deprecated in 29]
+ cancelAutoFocus(): void  [API 5+, deprecated in 29]
+ enableShutterSound(boolean): boolean  [API 17+, deprecated in 29]
+ finalize(): void  [API 1+]
+ getCameraInfo(int, Camera.CameraInfo): void [static]  [API 9+, deprecated in 29]
+ getNumberOfCameras(): int [static]  [API 9+, deprecated in 29]
+ getParameters(): Camera.Parameters  [API 1+, deprecated in 29]
+ lock(): void  [API 5+, deprecated in 29]
+ open(): Camera [static]  [API 1+, deprecated in 29]
+ open(int): Camera [static]  [API 9+, deprecated in 29]
+ reconnect(): void  [API 8+, deprecated in 29]
+ release(): void  [API 1+, deprecated in 29]
+ setAutoFocusMoveCallback(Camera.AutoFocusMoveCallback): void  [API 16+, deprecated in 29]
+ setDisplayOrientation(int): void  [API 8+, deprecated in 29]
+ setErrorCallback(Camera.ErrorCallback): void  [API 1+, deprecated in 29]
+ setFaceDetectionListener(Camera.FaceDetectionListener): void  [API 14+, deprecated in 29]
+ setOneShotPreviewCallback(Camera.PreviewCallback): void  [API 3+, deprecated in 29]
+ setParameters(Camera.Parameters): void  [API 1+, deprecated in 29]
+ setPreviewCallback(Camera.PreviewCallback): void  [API 1+, deprecated in 29]
+ setPreviewCallbackWithBuffer(Camera.PreviewCallback): void  [API 8+, deprecated in 29]
+ setPreviewDisplay(SurfaceHolder): void  [API 1+, deprecated in 29]
+ setPreviewTexture(SurfaceTexture): void  [API 11+, deprecated in 29]
+ setZoomChangeListener(Camera.OnZoomChangeListener): void  [API 8+, deprecated in 29]
+ startFaceDetection(): void  [API 14+, deprecated in 29]
+ startPreview(): void  [API 1+, deprecated in 29]
+ startSmoothZoom(int): void  [API 8+, deprecated in 29]
+ stopFaceDetection(): void  [API 14+, deprecated in 29]
+ stopPreview(): void  [API 1+, deprecated in 29]
+ stopSmoothZoom(): void  [API 8+, deprecated in 29]
+ takePicture(Camera.ShutterCallback, Camera.PictureCallback, Camera.PictureCallback): void  [API 1+, deprecated in 29]
+ takePicture(Camera.ShutterCallback, Camera.PictureCallback, Camera.PictureCallback, Camera.PictureCallback): void  [API 5+, deprecated in 29]
+ unlock(): void  [API 5+, deprecated in 29]
```

## Camera.Area — framework; API 14+, deprecated in 21 (2 +, 0 *, 0 ~, 0 -)

```
+ Area(Rect, int)  [API 14+, deprecated in 29]
+ equals(Object): boolean  [API 14+]
+ rect [field]  [API 14+, deprecated in 29]
+ weight [field]  [API 14+, deprecated in 29]
```

## Camera.AutoFocusCallback — framework; API 1+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onAutoFocus(boolean, Camera): void  [API 1+, deprecated in 29]
```

## Camera.AutoFocusMoveCallback — framework; API 16+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onAutoFocusMoving(boolean, Camera): void  [API 16+, deprecated in 29]
```

## Camera.CameraInfo — framework; API 9+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ CameraInfo()  [API 9+, deprecated in 29]
+ canDisableShutterSound [field]  [API 17+, deprecated in 29]
+ facing [field]  [API 9+, deprecated in 29]
+ orientation [field]  [API 9+, deprecated in 29]
```

## Camera.ErrorCallback — framework; API 1+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onError(int, Camera): void  [API 1+, deprecated in 29]
```

## Camera.Face — framework; API 14+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ Face()  [API 14+, deprecated in 29]
+ id [field]  [API 14+, deprecated in 29]
+ leftEye [field]  [API 14+, deprecated in 29]
+ mouth [field]  [API 14+, deprecated in 29]
+ rect [field]  [API 14+, deprecated in 29]
+ rightEye [field]  [API 14+, deprecated in 29]
+ score [field]  [API 14+, deprecated in 29]
```

## Camera.FaceDetectionListener — framework; API 14+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onFaceDetection(Camera.Face[], Camera): void  [API 14+, deprecated in 29]
```

## Camera.OnZoomChangeListener — framework; API 8+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onZoomChange(int, boolean, Camera): void  [API 8+, deprecated in 29]
```

## Camera.Parameters — framework; API 1+, deprecated in 21 (92 +, 0 *, 0 ~, 0 -)

```
+ flatten(): String  [API 1+, deprecated in 29]
+ get(String): String  [API 1+, deprecated in 29]
+ getAntibanding(): String  [API 5+, deprecated in 29]
+ getAutoExposureLock(): boolean  [API 14+, deprecated in 29]
+ getAutoWhiteBalanceLock(): boolean  [API 14+, deprecated in 29]
+ getColorEffect(): String  [API 5+, deprecated in 29]
+ getExposureCompensation(): int  [API 8+, deprecated in 29]
+ getExposureCompensationStep(): float  [API 8+, deprecated in 29]
+ getFlashMode(): String  [API 5+, deprecated in 29]
+ getFocalLength(): float  [API 8+, deprecated in 29]
+ getFocusAreas(): List  [API 14+, deprecated in 29]
+ getFocusDistances(float[]): void  [API 9+, deprecated in 29]
+ getFocusMode(): String  [API 5+, deprecated in 29]
+ getHorizontalViewAngle(): float  [API 8+, deprecated in 29]
+ getInt(String): int  [API 1+, deprecated in 29]
+ getJpegQuality(): int  [API 5+, deprecated in 29]
+ getJpegThumbnailQuality(): int  [API 5+, deprecated in 29]
+ getJpegThumbnailSize(): Camera.Size  [API 5+, deprecated in 29]
+ getMaxExposureCompensation(): int  [API 8+, deprecated in 29]
+ getMaxNumDetectedFaces(): int  [API 14+, deprecated in 29]
+ getMaxNumFocusAreas(): int  [API 14+, deprecated in 29]
+ getMaxNumMeteringAreas(): int  [API 14+, deprecated in 29]
+ getMaxZoom(): int  [API 8+, deprecated in 29]
+ getMeteringAreas(): List  [API 14+, deprecated in 29]
+ getMinExposureCompensation(): int  [API 8+, deprecated in 29]
+ getPictureFormat(): int  [API 1+, deprecated in 29]
+ getPictureSize(): Camera.Size  [API 1+, deprecated in 29]
+ getPreferredPreviewSizeForVideo(): Camera.Size  [API 11+, deprecated in 29]
+ getPreviewFormat(): int  [API 1+, deprecated in 29]
+ getPreviewFpsRange(int[]): void  [API 9+, deprecated in 29]
+ getPreviewFrameRate(): int  [API 1+, deprecated in 15]
+ getPreviewSize(): Camera.Size  [API 1+, deprecated in 29]
+ getSceneMode(): String  [API 5+, deprecated in 29]
+ getSupportedAntibanding(): List  [API 5+, deprecated in 29]
+ getSupportedColorEffects(): List  [API 5+, deprecated in 29]
+ getSupportedFlashModes(): List  [API 5+, deprecated in 29]
+ getSupportedFocusModes(): List  [API 5+, deprecated in 29]
+ getSupportedJpegThumbnailSizes(): List  [API 8+, deprecated in 29]
+ getSupportedPictureFormats(): List  [API 5+, deprecated in 29]
+ getSupportedPictureSizes(): List  [API 5+, deprecated in 29]
+ getSupportedPreviewFormats(): List  [API 5+, deprecated in 29]
+ getSupportedPreviewFpsRange(): List  [API 9+, deprecated in 29]
+ getSupportedPreviewFrameRates(): List  [API 5+, deprecated in 15]
+ getSupportedPreviewSizes(): List  [API 5+, deprecated in 29]
+ getSupportedSceneModes(): List  [API 5+, deprecated in 29]
+ getSupportedVideoSizes(): List  [API 11+, deprecated in 29]
+ getSupportedWhiteBalance(): List  [API 5+, deprecated in 29]
+ getVerticalViewAngle(): float  [API 8+, deprecated in 29]
+ getVideoStabilization(): boolean  [API 15+, deprecated in 29]
+ getWhiteBalance(): String  [API 5+, deprecated in 29]
+ getZoom(): int  [API 8+, deprecated in 29]
+ getZoomRatios(): List  [API 8+, deprecated in 29]
+ isAutoExposureLockSupported(): boolean  [API 14+, deprecated in 29]
+ isAutoWhiteBalanceLockSupported(): boolean  [API 14+, deprecated in 29]
+ isSmoothZoomSupported(): boolean  [API 8+, deprecated in 29]
+ isVideoSnapshotSupported(): boolean  [API 14+, deprecated in 29]
+ isVideoStabilizationSupported(): boolean  [API 15+, deprecated in 29]
+ isZoomSupported(): boolean  [API 8+, deprecated in 29]
+ remove(String): void  [API 1+, deprecated in 29]
+ removeGpsData(): void  [API 5+, deprecated in 29]
+ set(String, String): void  [API 1+, deprecated in 29]
+ set(String, int): void  [API 1+, deprecated in 29]
+ setAntibanding(String): void  [API 5+, deprecated in 29]
+ setAutoExposureLock(boolean): void  [API 14+, deprecated in 29]
+ setAutoWhiteBalanceLock(boolean): void  [API 14+, deprecated in 29]
+ setColorEffect(String): void  [API 5+, deprecated in 29]
+ setExposureCompensation(int): void  [API 8+, deprecated in 29]
+ setFlashMode(String): void  [API 5+, deprecated in 29]
+ setFocusAreas(List): void  [API 14+, deprecated in 29]
+ setFocusMode(String): void  [API 5+, deprecated in 29]
+ setGpsAltitude(double): void  [API 5+, deprecated in 29]
+ setGpsLatitude(double): void  [API 5+, deprecated in 29]
+ setGpsLongitude(double): void  [API 5+, deprecated in 29]
+ setGpsProcessingMethod(String): void  [API 8+, deprecated in 29]
+ setGpsTimestamp(long): void  [API 5+, deprecated in 29]
+ setJpegQuality(int): void  [API 5+, deprecated in 29]
+ setJpegThumbnailQuality(int): void  [API 5+, deprecated in 29]
+ setJpegThumbnailSize(int, int): void  [API 5+, deprecated in 29]
+ setMeteringAreas(List): void  [API 14+, deprecated in 29]
+ setPictureFormat(int): void  [API 1+, deprecated in 29]
+ setPictureSize(int, int): void  [API 1+, deprecated in 29]
+ setPreviewFormat(int): void  [API 1+, deprecated in 29]
+ setPreviewFpsRange(int, int): void  [API 9+, deprecated in 29]
+ setPreviewFrameRate(int): void  [API 1+, deprecated in 15]
+ setPreviewSize(int, int): void  [API 1+, deprecated in 29]
+ setRecordingHint(boolean): void  [API 14+, deprecated in 29]
+ setRotation(int): void  [API 5+, deprecated in 29]
+ setSceneMode(String): void  [API 5+, deprecated in 29]
+ setVideoStabilization(boolean): void  [API 15+, deprecated in 29]
+ setWhiteBalance(String): void  [API 5+, deprecated in 29]
+ setZoom(int): void  [API 8+, deprecated in 29]
+ unflatten(String): void  [API 1+, deprecated in 29]
```

## Camera.PictureCallback — framework; API 1+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onPictureTaken(byte[], Camera): void  [API 1+, deprecated in 29]
```

## Camera.PreviewCallback — framework; API 1+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onPreviewFrame(byte[], Camera): void  [API 1+, deprecated in 29]
```

## Camera.ShutterCallback — framework; API 1+, deprecated in 21 (1 +, 0 *, 0 ~, 0 -)

```
+ onShutter(): void  [API 1+, deprecated in 29]
```

## Camera.Size — framework; API 1+, deprecated in 21 (3 +, 0 *, 0 ~, 0 -)

```
+ Size(Camera, int, int)  [API 1+, deprecated in 29]
+ equals(Object): boolean  [API 1+]
+ hashCode(): int  [API 1+]
+ height [field]  [API 1+, deprecated in 29]
+ width [field]  [API 1+, deprecated in 29]
```

## ConsumerIrManager — framework; API 19+ (3 +, 0 *, 0 ~, 0 -)

```
+ getCarrierFrequencies(): ConsumerIrManager.CarrierFrequencyRange[]  [API 19+]
+ hasIrEmitter(): boolean  [API 19+]
+ transmit(int, int[]): void  [API 19+]
```

## ConsumerIrManager.CarrierFrequencyRange — framework; API 19+ (3 +, 0 *, 0 ~, 0 -)

```
+ CarrierFrequencyRange(ConsumerIrManager, int, int)  [API 19+]
+ getMaxFrequency(): int  [API 19+]
+ getMinFrequency(): int  [API 19+]
```

## DataSpace — framework; API 33+ (4 +, 0 *, 0 ~, 0 -)

```
+ getRange(int): int [static]  [API 33+]
+ getStandard(int): int [static]  [API 33+]
+ getTransfer(int): int [static]  [API 33+]
+ pack(int, int, int): int [static]  [API 33+]
```

## GeomagneticField — framework; API 3+ (8 +, 0 *, 0 ~, 0 -)

```
+ GeomagneticField(float, float, float, long)  [API 3+]
+ getDeclination(): float  [API 3+]
+ getFieldStrength(): float  [API 3+]
+ getHorizontalStrength(): float  [API 3+]
+ getInclination(): float  [API 3+]
+ getX(): float  [API 3+]
+ getY(): float  [API 3+]
+ getZ(): float  [API 3+]
```

## HardwareBuffer — framework; API 26+ (12 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 26+]
+ close(): void  [API 26+]
+ create(int, int, int, int, long): HardwareBuffer [static]  [API 26+]
~ describeContents(): int  [API 26+]
+ finalize(): void  [API 26+]
+ getFormat(): int  [API 26+]
+ getHeight(): int  [API 26+]
+ getId(): long  [API 34+]
+ getLayers(): int  [API 26+]
+ getUsage(): long  [API 26+]
+ getWidth(): int  [API 26+]
+ isClosed(): boolean  [API 26+]
+ isSupported(int, int, int, int, long): boolean [static]  [API 29+]
+ writeToParcel(Parcel, int): void  [API 26+]
```

## OverlayProperties — framework; API 35+ (0 +, 0 *, 4 ~, 0 -)

```
+ CREATOR [field]  [API 35+]
~ describeContents(): int  [API 35+]
~ isCombinationSupported(int, int): boolean  [API 35+]
~ isMixedColorSpacesSupported(): boolean  [API 35+]
~ writeToParcel(Parcel, int): void  [API 35+]
```

## Sensor — framework; API 3+ (20 +, 0 *, 0 ~, 0 -)

```
+ getFifoMaxEventCount(): int  [API 19+]
+ getFifoReservedEventCount(): int  [API 19+]
+ getHighestDirectReportRateLevel(): int  [API 26+]
+ getId(): int  [API 24+]
+ getMaxDelay(): int  [API 21+]
+ getMaximumRange(): float  [API 3+]
+ getMinDelay(): int  [API 9+]
+ getName(): String  [API 3+]
+ getPower(): float  [API 3+]
+ getReportingMode(): int  [API 21+]
+ getResolution(): float  [API 3+]
+ getStringType(): String  [API 20+]
+ getType(): int  [API 3+]
+ getVendor(): String  [API 3+]
+ getVersion(): int  [API 3+]
+ isAdditionalInfoSupported(): boolean  [API 24+]
+ isDirectChannelTypeSupported(int): boolean  [API 26+]
+ isDynamicSensor(): boolean  [API 24+]
+ isWakeUpSensor(): boolean  [API 21+]
+ toString(): String  [API 3+]
```

## SensorAdditionalInfo — framework; API 24+ (0 +, 0 *, 0 ~, 0 -)

```
+ floatValues [field]  [API 24+]
+ intValues [field]  [API 24+]
+ sensor [field]  [API 24+]
+ serial [field]  [API 24+]
+ type [field]  [API 24+]
```

## SensorDirectChannel — framework; API 26+ (4 +, 0 *, 0 ~, 0 -)

```
+ close(): void  [API 26+]
+ configure(Sensor, int): int  [API 26+]
+ finalize(): void  [API 26+]
+ isOpen(): boolean  [API 26+]
```

## SensorEvent — framework; API 3+ (0 +, 0 *, 0 ~, 0 -)

```
+ accuracy [field]  [API 3+]
+ firstEventAfterDiscontinuity [field]  [API 33+]
+ sensor [field]  [API 3+]
+ timestamp [field]  [API 3+]
+ values [field]  [API 3+]
```

## SensorEventCallback — declaration; API 24+ (5 +, 0 *, 0 ~, 0 -)

```
+ SensorEventCallback()  [API 24+]
+ onAccuracyChanged(Sensor, int): void  [API 24+]
+ onFlushCompleted(Sensor): void  [API 24+]
+ onSensorAdditionalInfo(SensorAdditionalInfo): void  [API 24+]
+ onSensorChanged(SensorEvent): void  [API 24+]
```

## SensorEventListener — framework; API 3+ (2 +, 0 *, 0 ~, 0 -)

```
+ onAccuracyChanged(Sensor, int): void  [API 3+]
+ onSensorChanged(SensorEvent): void  [API 3+]
```

## SensorEventListener2 — declaration; API 19+ (1 +, 0 *, 0 ~, 0 -)

```
+ onFlushCompleted(Sensor): void  [API 19+]
```

## SensorListener — framework; API 1+, deprecated in 3 (2 +, 0 *, 0 ~, 0 -)

```
+ onAccuracyChanged(int, int): void  [API 1+, deprecated in 29]
+ onSensorChanged(int, float[]): void  [API 1+, deprecated in 29]
```

## SensorManager — framework; API 1+ (32 +, 0 *, 0 ~, 0 -)

```
+ cancelTriggerSensor(TriggerEventListener, Sensor): boolean  [API 18+]
+ createDirectChannel(HardwareBuffer): SensorDirectChannel  [API 26+]
+ createDirectChannel(MemoryFile): SensorDirectChannel  [API 26+]
+ flush(SensorEventListener): boolean  [API 19+]
+ getAltitude(float, float): float [static]  [API 9+]
+ getAngleChange(float[], float[], float[]): void [static]  [API 9+]
+ getDefaultSensor(int): Sensor  [API 3+]
+ getDefaultSensor(int, boolean): Sensor  [API 21+]
+ getDynamicSensorList(int): List  [API 24+]
+ getInclination(float[]): float [static]  [API 3+]
+ getOrientation(float[], float[]): float[] [static]  [API 3+]
+ getQuaternionFromVector(float[], float[]): void [static]  [API 9+]
+ getRotationMatrix(float[], float[], float[], float[]): boolean [static]  [API 3+]
+ getRotationMatrixFromVector(float[], float[]): void [static]  [API 9+]
+ getSensorList(int): List  [API 3+]
+ getSensors(): int  [API 1+, deprecated in 15]
+ isDynamicSensorDiscoverySupported(): boolean  [API 24+]
+ registerDynamicSensorCallback(SensorManager.DynamicSensorCallback): void  [API 24+]
+ registerDynamicSensorCallback(SensorManager.DynamicSensorCallback, Handler): void  [API 24+]
+ registerListener(SensorEventListener, Sensor, int): boolean  [API 3+]
+ registerListener(SensorEventListener, Sensor, int, Handler): boolean  [API 3+]
+ registerListener(SensorEventListener, Sensor, int, int): boolean  [API 19+]
+ registerListener(SensorEventListener, Sensor, int, int, Handler): boolean  [API 19+]
+ registerListener(SensorListener, int): boolean  [API 1+, deprecated in 15]
+ registerListener(SensorListener, int, int): boolean  [API 1+, deprecated in 15]
+ remapCoordinateSystem(float[], int, int, float[]): boolean [static]  [API 3+]
+ requestTriggerSensor(TriggerEventListener, Sensor): boolean  [API 18+]
+ unregisterDynamicSensorCallback(SensorManager.DynamicSensorCallback): void  [API 24+]
+ unregisterListener(SensorEventListener): void  [API 3+]
+ unregisterListener(SensorEventListener, Sensor): void  [API 3+]
+ unregisterListener(SensorListener): void  [API 1+, deprecated in 15]
+ unregisterListener(SensorListener, int): void  [API 1+, deprecated in 15]
```

## SensorManager.DynamicSensorCallback — framework; API 24+ (3 +, 0 *, 0 ~, 0 -)

```
+ DynamicSensorCallback()  [API 24+]
+ onDynamicSensorConnected(Sensor): void  [API 24+]
+ onDynamicSensorDisconnected(Sensor): void  [API 24+]
```

## SensorPrivacyManager — declaration; API 31+ (2 +, 0 *, 0 ~, 0 -)

```
+ supportsSensorToggle(int): boolean  [API 31+]
+ supportsSensorToggle(int, int): boolean  [API 33+]
```

## SensorPrivacyManager.Sensors — declaration; API 31+ (0 +, 0 *, 0 ~, 0 -)

## SyncFence — framework; API 33+ (3 +, 0 *, 5 ~, 0 -)

```
+ CREATOR [field]  [API 33+]
+ SyncFence(SyncFence)  [API 35+]
+ await(Duration): boolean  [API 33+]
~ awaitForever(): boolean  [API 33+]
~ close(): void  [API 33+]
~ describeContents(): int  [API 33+]
~ getSignalTime(): long  [API 33+]
~ isValid(): boolean  [API 33+]
+ writeToParcel(Parcel, int): void  [API 33+]
```

## TriggerEvent — framework; API 18+ (0 +, 0 *, 0 ~, 0 -)

```
+ sensor [field]  [API 18+]
+ timestamp [field]  [API 18+]
+ values [field]  [API 18+]
```

## TriggerEventListener — declaration; API 18+ (2 +, 0 *, 0 ~, 0 -)

```
+ TriggerEventListener()  [API 18+]
+ onTrigger(TriggerEvent): void  [API 18+]
```


# apk2web

Converts an Android app into a static web site:

* Java and Kotlin bytecode is compiled to WebAssembly (TeaVM 0.16, WebAssembly GC).
* 32-bit ARM native libraries run in an ARM interpreter compiled to WebAssembly.
* A Java reimplementation of the Android framework draws into an HTML canvas.

The output needs only static file hosting.

## Requirements

* JDK 17+, Maven, Python 3.
* Optional: an `android.jar` (`--android-jar`, or the newest under `$ANDROID_HOME/platforms`). It supplies the shapes
  of classes the framework does not implement.
* Emscripten, only to rebuild `native/` (`native/prebuilt/` holds a built emulator).

apktool, APKEditor, bundletool and binaryen are downloaded on first use (pinned versions, checksums verified).

## Usage

```
python3 apk2web.py INPUT... OUT [options]
python3 -m http.server -d OUT          # serve over HTTP; file:// URLs do not work
```

| Option | Effect |
| --- | --- |
| `--obb FILE` | add an APK expansion file |
| `--screen WxH@DPI` | device screen (default 800x480@240, rotated to the launcher activity's orientation) |
| `--orientation land\|port` | orientation (default: the launcher activity's, else portrait) |
| `--sdk N` | API level the app sees (default `max(19, minSdkVersion)`; resources are resolved for it) |
| `--abi ABI` | native ABI (default `armeabi-v7a`, else `armeabi`); `--no-native` skips native code |
| `--android-jar PATH` | android.jar for class shapes |
| `--drop PKG` / `--keep PKG` | add to / remove from the SDK packages replaced by no-op stubs (ads, analytics, crash reporting) |
| `--title TEXT` | page title (default: the app label) |
| `--opt LEVEL` | TeaVM optimisation level (default `SIMPLE`) |
| `--max-rounds N` | link/compile rounds for members TeaVM cannot compile (default 6) |
| `--work DIR`, `--cache DIR` | build directory (default `OUT.build`); download and build cache (default `.cache` beside `apk2web.py`) |
| `--maven-args ARGS` | extra Maven options |

Page URL parameters: `?log` (debug log), `?lang=xx` (locale), `?synclog` (synchronous log), `?gltrace` (GL calls).
`tools/symbolize.py OUT [LOG]` resolves `app.wasm:N` stack frames to Java methods. App data (files, preferences,
databases, external storage) is stored in IndexedDB per package.

| Input | Handling |
| --- | --- |
| `.apk` | used as is |
| several `.apk`, or a directory | base and split APKs, merged with APKEditor |
| `.apks` | bundletool set: the universal APK, else the splits for the emulated device, merged |
| `.xapk` | APKPure set: APKs merged, `Android/obb/` expansion files kept |
| `.apkm` | APKMirror set: APKs merged (encrypted files are refused) |
| `.zip` of APKs | merged (SAI and similar) |
| `.aab` | universal APK built with bundletool |
| `.obb` | expansion file, placed at `Android/obb/<package>/main.<version>.<package>.obb` |

Output in `OUT/`: `index.html`, `hw.js` (browser side), `gles.js` (OpenGL ES), `app.wasm`, `res.json` (resolved
resources), `app.apk` (assets, drawables and native libraries are read from it), `emu.js`/`emu.wasm` (ARM
emulator), `config.json`, `symbols.txt`. `OUT.build/link-report.txt` lists every stubbed, renamed and redirected
member.

GitHub Actions: `.github/workflows/convert.yml` converts `app.apk` (or the `APK_URL` variable) and publishes it to
Pages; `.github/workflows/test.yml` builds and converts the test app.

## Compatibility

| Methods | API 19 | API 35 |
| --- | ---: | ---: |
| implemented (`+`) | 28,898 | 51,877 |
| derived data-class accessors (`*`) | 170 | 1,734 |
| fixed answer (`~`) | 1,385 | 2,537 |
| missing (`-`) | 129 | 502 |
| total | 30,582 | 56,650 |

API 19 is the level an app with `minSdkVersion` up to 19 sees. Across levels 1 to 36 (removed APIs included), 727
of 58,913 methods are missing; 526 of these are in the 1,045 classes declared from the SDK. `+` means a real
implementation, not identical behaviour (see [Limits](#limits)). [docs/API.md](docs/API.md) lists every class, method
and field with its levels and status, and explains how members that differ between levels are linked.
[docs/INTERNALS.md](docs/INTERNALS.md) describes the converter and the runtime.

Implemented areas:

* App model: activities, fragments (AOSP's, with saved and retained state, `FragmentController` for other hosts,
  loaders), dialogs, options and context menus, the action bar, `Toolbar`, action modes;
  started and bound services, broadcast receivers, the app's content providers (with their manifest attributes; queries
  reach them in their Bundle form, typed opens and thumbnails included), documents providers (AOSP's
  `DocumentsProvider` and `DocumentsContract`), `JobScheduler`, saved instance state and `Activity.recreate`;
  `ActivityManager` with the page as the one task (task descriptions, lock task mode, app tasks) and the one process
  (its pid per page load, memory state, running and foreground services), start records for each load and exit records
  of earlier ones (`ApplicationStartInfo`, `ApplicationExitInfo`, the process state summary); `ActivityOptions` (in their
  Bundle form; usage time reports), `TaskStackBuilder`, callers (`ComponentCaller`, referrers), the manifest's
  `AppComponentFactory`, `Instrumentation` activity monitors and synchronous starts; per-app languages (`LocaleManager`,
  kept across loads) and the application night mode reach the app as configuration changes (`android:configChanges`
  or a recreate, stopped activities when they return); the splash screen (a starting window from the theme's
  windowSplashScreen attributes, handed to an exit animation listener); `ProgressDialog` (AOSP's), `KeyguardManager`
  (secure with a platform authenticator), `UiModeManager` (contrast from `prefers-contrast`); `PeopleManager`'s
  conversation statuses (of long-lived shortcuts, kept across loads).
* UI: the platform widget set, custom views, popups, `WebView` (an iframe: history, link overrides, find, zoom, web
  messages), view animations, property animations (AOSP's `android.animation`: animator sets, keyframes, paths, XML
  animators, state list animators), animated vector drawables (rotations, path morphs, trims, colors), layout
  transitions (`animateLayoutChanges`), `android.transition` (scenes, delayed transitions, the platform transitions,
  XML transitions), view overlays, fragment animators and transitions; `VideoView` with `MediaController`;
  `RemoteViews` applied to the app's own views (actions, setters by name, collection items, click and fill-in
  intents, collections fed by the app's `RemoteViewsService`); AOSP's `Spinner` (drop-down and dialog), `Gallery`,
  `AdapterViewFlipper`, `StackView`, `SlidingDrawer`, cursor tree adapters, and `Keyboard`/`KeyboardView`.
  Touch, mouse and keyboard input with touch mode and focus navigation as on a device; text fields are edited
  through a page text field; AOSP's movement methods (links, arrow keys, word and line movement, text scrolling)
  and `Selection`.
* Resources: configuration qualifiers, platform and AppCompat themes, drawables (vector, shape, layer, state, ripple,
  nine-patch, adaptive icons), color state lists, fonts, assets.
* Graphics: `Canvas` on the 2D canvas API, bitmaps, styled text and text layout; `ImageDecoder` (AOSP's, decoding with
  the page's codecs: target sizes, crops, post-processors, nine-patches, animated GIFs); OpenGL ES 1.1 and 2.0 (Java and
  native) and 3.0 (Java) on WebGL 2; `SurfaceView` drawn from a thread; `TextureView` and `SurfaceTexture` (canvas,
  media and GL producers; external textures); `PixelCopy`.
* Printing: `PrintManager.print` runs the app's `PrintDocumentAdapter` (layout, then every page written) and hands the
  PDF to the browser's print dialog; `PdfDocument` and `PrintedPdfDocument` draw pages on canvases and write PDF files
  (each page an image at 144 dpi); `android.print`'s attributes, media sizes, documents and job information are AOSP's.
* Usage statistics: the app's own activity events (`queryEventsForSelf`), its storage use from its directories, and
  the page's received traffic for `NetworkStatsManager`; nothing about other apps, as without usage access.
* Media, storage, network: `MediaPlayer` (audio and video files and http streams, video drawn into a
  `SurfaceView`), `SoundPool`, `AudioTrack` (streaming with blocking and non-blocking writes, start threshold and
  underruns; static buffers with loops; playback rate, and speed with pitch kept by time stretching; position
  notifications, timestamps, stereo volume, dual mono), volume shapers on tracks and players; recording from the
  microphone (`AudioRecord` PCM, `MediaRecorder` to a file); `AudioManager` stream volumes on the page's output gain, audio focus,
  sound effects and the speaker as the output device; media sessions (AOSP's `MediaSession`, `MediaController`,
  `MediaBrowser` and `MediaBrowserService`; the playing session gets unhandled media keys and is shown in the
  browser's media controls, whose buttons control it); audio effects (AOSP's `android.media.audiofx`: `Equalizer`,
  `BassBoost`, `Virtualizer`, `PresetReverb` and `EnvironmentalReverb`, `LoudnessEnhancer`, `DynamicsProcessing` and
  `Visualizer` process and analyse tracks and players on Web Audio, auxiliary effects take sends, and echo cancellation,
  gain control and noise suppression set the microphone's constraints); preferences (and `java.util.prefs` in files),
  files (`RandomAccessFile` and `FileChannel` with positional I/O, transfers and locks; `android.system.Os`
  descriptors, pipes and socket pairs; `ParcelFileDescriptor` with reliable pipes, numbers and close listeners;
  AOSP's `FileUtils`), SQLite (sql.js: cursors and statements, `SQLiteRawStatement`, custom scalar and aggregate
  functions); `java.net.URL` and the Apache HTTP client over XMLHttpRequest, with `HttpResponseCache` (or an app's
  `ResponseCache`) consulted as OkHttp does (fresh responses served, stale ones revalidated); `HttpEngine` (Cronet's
  `UrlRequest` and `BidirectionalStream` callbacks, uploads, cancellation, its URL connections). The network security
  config (`android:networkSecurityConfig`, or the manifest's cleartext default): `NetworkSecurityPolicy`, and the
  trust anchors, pins and debug overrides of the default trust manager (the AndroidNSSP provider, first, as on a
  device); `X509TrustManagerExtensions`, `SslCertificate`, `SslError`; `KeyChain` with an empty credential store.
* `java.net` besides URLs: numeric IPv4 and IPv6 addresses, the loopback interface, socket addresses, IDN, cookies
  (`CookieManager`, `HttpCookie`), proxies and authenticators, MIME types (`URLConnection`, `MimeTypeMap`), and
  stream, datagram and multicast sockets between the app's own sockets on the loopback interface.
* Accessibility: `AccessibilityNodeInfo` (ported from AOSP) filled in by views and widgets, and the app's own queries
  over its views (`setQueryFromAppProcessEnabled`: children, parents, text and id search, focus, actions);
  accessibility events and records; `AccessibilityManager` and `CaptioningManager` as on a device with no
  accessibility service and default caption settings.
* RenderScript on the CPU: allocations, types and elements, the image intrinsics (blur, color matrix, convolve,
  LUT, 3D LUT, histogram, resize, YUV to RGB, blend), BLAS, and script groups of intrinsics.
* Device: motion sensors from the page's `devicemotion` and `deviceorientation` events (accelerometer, gyroscope,
  gravity, linear acceleration, game, geomagnetic and absolute rotation vectors, orientation, and a magnetic field
  derived from the compass heading), in the app's display frame, with `SensorManager`'s math and `GeomagneticField`;
  location from the browser's geolocation (`gps`, `network`, `fused`, `passive` and test providers, `Criteria`,
  `LocationRequest`, proximity alerts); vibration and haptic feedback (`navigator.vibrate`); text to speech
  (`speechSynthesis`); notifications as page notifications (the Notification API: channels and groups, styles,
  actions, `recoverBuilder`, clicks to the content intent); `Settings` (the system, secure and global tables with a
  device's defaults and SettingsProvider's write permissions), wake locks (screen locks keep the page's screen on through
  the Screen Wake Lock API), `UserManager` for a single-user device, `StorageManager` volumes, allocation and cache sizes;
  `AppOpsManager` with the platform's op table (modes from the app's runtime permissions, foreground modes by the page's
  visibility, active ops and their watchers, noted ops for `OnOpNotedCallback`, location deliveries noted
  asynchronously); accounts (AOSP's `AccountManager` and `AbstractAccountAuthenticator`, with the app's own
  authenticators bound as AccountManagerService would and their accounts kept in the page's storage; the account
  choosers as dialogs); shortcuts (AOSP's `ShortcutInfo`; `ShortcutManager` with the manifest's shortcuts and the
  dynamic ones checked and ranked as ShortcutService does, kept in the page's storage; no launcher pins them); sync
  adapters (AOSP's `AbstractThreadedSyncAdapter` and `SyncRequest`; the app's adapters run by an in-process sync
  manager: initialization syncs, manual, automatic, upload and periodic syncs, settings kept in the page's storage,
  status observers); `LauncherApps` for the app's launcher activities; wallpapers (`WallpaperManager` keeps the system
  and lock wallpapers an app sets, their ids and files; AOSP's `WallpaperColors` with its quantizers and color
  scoring); the media store (AOSP's `MediaStore` on an in-process MediaProvider: images, video, audio, downloads and
  files in the shared storage's directories with MediaProvider's directory and type rules, pending and trashed items
  and the query arguments that match them, scans of written files, renames that move the file, generations,
  thumbnails, the write, trash, favorite and delete requests as dialogs); the provider contracts (AOSP's
  `ContactsContract`, `CalendarContract`, `CallLog`, `Telephony`, `UserDictionary`, `VoicemailContract`,
  `BlockedNumberContract`, `FontsContract`, `CloudMediaProvider` and the rest: their URIs, the data kinds' type labels
  from the platform's strings, and helpers that find no contacts, calendar or telephony provider on the page) and the
  device's sounds (AOSP's
  `RingtoneManager` and `Ringtone`; generated ringtones, notification sounds and alarms on the internal volume, the
  default sounds set as at a first boot and opened through `content://settings`); `DownloadManager` (AOSP's, on an
  in-process DownloadProvider: downloads over the page's HTTP into the app's or the shared directories, the cursor's
  columns and statuses, HTTP errors, retries and waiting for the network, completion broadcasts, notifications,
  downloads in shared storage scanned into the media store, `addCompletedDownload`, unfinished downloads restarted on
  the next load).
* Package manager: the app's own package, components, permissions and manifest attributes, component enabled states,
  the page's device features, signatures and the platform's permission groups.
* Network: `ConnectivityManager` networks and callbacks from the browser's online state and Network Information API
  (type, bandwidth, Save-Data as Data Saver), `CONNECTIVITY_ACTION`, `WifiManager` and `WifiInfo` for the page's
  connection, `TrafficStats` received bytes from Resource Timing. Telephony, device policy and admin receivers answer
  as on a Wi-Fi-only device for an app that is not a device admin; the telephony data classes (service state, cells
  and signal strengths, scans, APNs, subscription plans, emergency numbers, IMS and MBMS parcels) are AOSP's.
  `PhoneNumberUtils` and `PhoneNumberFormattingTextWatcher` (AOSP's) format, parse and compare numbers with
  libphonenumber and its metadata for every region (as AOSP repackages it). `RenderNode` display lists and `RenderEffect`
  (blur, offset, color filter, blend, chain, bitmap and shader effects).
* Java: threads with blocking monitors and `java.util.concurrent`, reflection from per-app tables, XML, JSON,
  `java.time`, Unicode data and character names, `SecurityManager` as on Android (none can be set); `Debug` memory figures from the
  page's heap; JUnit 3 and `android.test`'s assertions and test cases (suites are made from test case
  classes by reflection). `java.util.logging` (the logger tree, handlers and formatters; the root logger writes to
  logcat as on Android), `java.util.random` (the JDK's LXM, xoroshiro and xoshiro generators and their factories),
  `java.text.BreakIterator`, `java.sql` dates, `java.beans` property events, `Calendar.Builder`, `Locale.Builder`,
  XPath 1.0 over the DOM, SAX 1 parsing, `SignedObject` and `SealedObject`, a `java.util.Timer` with its own thread
  and the zip streams TeaVM lacks; `LineNumberReader`, character pipes, `SequenceInputStream`, a `FileOutputStream`
  with its descriptor and channel, readers, writers and print streams in a charset, binary16 conversions. Java
  serialization (`ObjectOutputStream`, `ObjectInputStream`): the app's classes and the JDK's collections, numbers,
  dates and exceptions, written byte for byte as the JDK writes them and read from its streams. `StrictMode` policies with custom slow calls, disk access through the virtual file
  system and HTTP requests detected, and log, death and listener penalties.
* Cryptography (the JCA): the AndroidOpenSSL and BC providers with Conscrypt's and Bouncy Castle's algorithm names
  (BC asked for by name refuses what Conscrypt also has, for an app targeting API 28 or later), apps' own providers
  and Spis; MD5 and the SHA-1/SHA-2 digests, AES (ECB, CBC, CTR, CFB, OFB, GCM; no, PKCS#5 and ISO 10126 padding), DES
  and DESede, ARC4, ChaCha20 and ChaCha20-Poly1305, RSA (PKCS#1, OAEP, raw; PKCS#1 v1.5 and PSS signatures) and EC
  on P-224/256/384/521 (ECDSA, ECDH) with their X.509 and PKCS#8 encodings, X25519 (XDH), HPKE (`android.crypto.hpke`,
  the ConscryptHpke suites in base mode), HMAC, AES-CMAC, PBKDF2, key and parameter
  generators and factories, the digest and cipher streams; `SecureRandom` over `crypto.getRandomValues` or an app's
  Spi; `AccessController`, `Policy` and `Subject` as on Android (no SecurityManager). X.509 (AndroidOpenSSL's
  `CertificateFactory`): certificates and CRLs from DER, PEM and PKCS#7 bundles with their names, extensions and
  signatures, certificate paths (PkiPath, PKCS#7), `X500Principal`'s RFC 1779/2253 and canonical forms, PKIX path
  validation (revocation from CertStores' CRLs) and building, the Collection `CertStore`, cert and CRL selectors;
  `KeyStore` and its entries, builders and Spi; BC's PKCS12 and BKS key stores (read and written, interchangeable
  with OpenSSL's, the JDK's and Bouncy Castle's files), an empty AndroidCAStore; password-based encryption (PKCS #12's
  DESede, RC2, RC4 and AES schemes, PKCS #5's PBKDF1 and PBES2 schemes) and `EncryptedPrivateKeyInfo`. TLS
  (`javax.net.ssl`, AndroidOpenSSL's SSLContext, PKIX trust and key managers): TLS 1.3 and 1.2 in SSLEngines, and in
  SSLSockets and SSLServerSockets over the app's loopback connections (https URLs stay the browser's), with ECDHE
  (X25519, P-256, P-384) and RSA key exchange, RSA and ECDSA certificates both ways, AES-GCM, ChaCha20-Poly1305 and
  AES-CBC, HelloRetryRequest, SNI, ALPN, KeyUpdate and keying material export. The Android
  Keystore (software-backed, kept in the virtual file system): RSA, EC, AES, DESede and HMAC keys generated with
  `KeyGenParameterSpec` (or the legacy `KeyPairGeneratorSpec`) or imported with `KeyProtection` and as wrapped keys,
  their self-signed certificates, `KeyInfo`, and their authorizations enforced when Cipher, Signature, Mac and
  KeyAgreement pick the keystore's implementations by delayed provider selection; keys bound to the user's
  authentication (for every operation, through `BiometricPrompt`'s `CryptoObject`, or for a while after one).
* Biometrics and the lock screen through WebAuthn: the browser's user-verifying platform authenticator (Touch ID,
  Windows Hello, a phone's screen lock) is a strong biometric sensor and the device's screen lock. `BiometricManager`
  (availability, strings, the last authentication), `BiometricPrompt` (AOSP's, with its content views, logo, negative
  button and cancellation) over a prompt of SystemUI's kind, and `KeyguardManager`'s credential confirmation.
* Credential Manager (`android.credentials`, AOSP's, and so androidx.credentials): the app's
  `CredentialProviderService`s (their capabilities, begin requests, entries in a selector, their activities' responses,
  clearing) and the browser as the system provider: passkeys through WebAuthn with androidx.credentials' request and
  response JSON, and its password manager where it has one.
* `android.icu` with ICU's English data: `ULocale` (ICU locale IDs and keywords, BCP 47 tags with the `u`
  extension, likely subtags, aliases, accept-language lists), calendars (Gregorian, Buddhist, Japanese, Taiwan,
  Chinese, Dangi, Hebrew, Islamic, Indian, Coptic, Ethiopic, Persian) and time zones, `DateFormat`,
  `SimpleDateFormat`, `DateFormatSymbols`, `DateTimePatternGenerator`, `DateIntervalFormat`, `TimeZoneFormat` and
  `TimeZoneNames`, `RelativeDateTimeFormatter`, `MessageFormat`, `PluralFormat`, `SelectFormat`, `PluralRules`,
  `ListFormatter`, `android.icu.number` (`NumberFormatter`, `NumberRangeFormatter`, skeletons, units and unit
  preferences), `DecimalFormat`, `NumberFormat`, `CompactDecimalFormat`, `ScientificNumberFormatter`,
  `MeasureFormat`, `MeasureUnit`, `Currency` and its names, `LocaleDisplayNames`, `LocaleData`, `CaseMap`,
  `UnicodeSet` (patterns, properties, case closure, spans), `BreakIterator` (Unicode's rules for characters,
  words, sentences and lines), `Normalizer2`, `Collator` (one root ordering, with ICU's attributes),
  `StringSearch`, `AlphabeticIndex`, `UScript`, character properties and their names (`UCharacter`), the bidi
  algorithm (`Bidi`, `ArabicShaping`, and `java.text.Bidi` over it), `BigDecimal`, `MessagePattern`, `Edits`.
* SDK classes the framework does not implement are declared from `android.jar`: apps that subclass them or read their
  constants link and run, data classes keep their values, and hardware the page lacks answers as on a device without
  it ([tools/genapi-absent.txt](tools/genapi-absent.txt)).
* Native code: ARMv7-A, Thumb-2, VFPv4, NEON and ARMv5TE; all `JNIEnv` functions, pthreads, signals, `dlopen`,
  GLES and EGL, a host libc. Tested engines: Unity 3 (Mono), cocos2d-x, libGDX, SDL, custom C++ engines.

## Limits

* 32-bit ARM only: native code only for `arm64-v8a` or `x86` gets `UnsatisfiedLinkError`. Native code is
  interpreted (tens of millions of ARM instructions per second).
* Not provided: camera, Bluetooth, OpenSL ES, `NativeActivity`, Vulkan, GLES 3 for native code (beyond vertex array objects), GLES 3.1 features WebGL 2 lacks
  (compute shaders, storage buffers, indirect draws), ELF TLS, packed relocations, network sockets (sockets connect
  only on the loopback interface; TLS sockets too), processes (`Runtime.exec`), other apps' providers, accessibility
  services, autofill, drag and drop out of the app (drags inside it work), an
  on-screen keyboard for custom views. Views don't cast elevation shadows (they do clip to their outlines).
* Networking is limited to what the browser allows: same-origin or CORS-enabled servers. Wi-Fi scans, saved networks,
  the access point's name and signal, and sent-byte counts are not available. Host names other than `localhost` are
  not resolved (`UnknownHostException`); the browser does not show servers' certificates to the page. Response bodies
  arrive whole, so a download's progress jumps from 0 to its size and an interrupted download starts over.
* Sensors: only the motion sensors above (no light, proximity, pressure, step or trigger sensors). The magnetic field
  is a nominal Earth field turned by the compass heading. The accelerometer is listed on every page; without motion
  events (desktop browsers) it never reports. iOS asks for motion access at the first touch after an app registers a
  listener.
* Location needs a secure (`https`) page and the user's permission, asked at the first request; the providers are
  disabled when it is refused. No GNSS status, measurements or NMEA (registrations are accepted, as on a device without
  GNSS), no `Geocoder`.
* Media: no DRM, codecs or extractors; no offloaded or encoded `AudioTrack` output; `MediaPlayer` cannot send request headers, seeks to the exact
  time whatever the seek mode and does not show timed text. RenderScript runs intrinsics only: compiled scripts
  (`ScriptC`) fail to load.
* Vibration is on and off only (no amplitude control); browsers vibrate only after the user has interacted with the
  page, and Safari has no vibration API. Text to speech cannot synthesize to a file; voices are the browser's.
* Night mode changes the configuration only: the converter keeps the day resources (`-night` qualifiers are dropped).
  Activity launch animations and scene transitions of `ActivityOptions` are not played. The page is one display:
  `Presentation` and other displays are refused.
* Background work (services, jobs, alarms) runs only while the page is open; scheduled jobs are not kept across
  reloads.
* Notifications appear only after the user allows them (asked at the first notification), and only one line of text,
  the small or large icon, and clicks reach the page: no custom views, progress bars, action buttons or inline replies.
  Do Not Disturb policy needs access a converted app never has. Other packages are not visible to the package manager,
  and nothing can be installed.
* Perspective transforms (`Camera`, `View.setRotationX/Y`) are drawn as the nearest affine map;
  `drawBitmapMesh` ignores per-vertex colors; `drawVertices` fills each triangle with one color.
* `android.icu` carries ICU's data for English only: other locales format as the default locale (English), as ICU
  does for locales without data; `Collator` and `StringSearch` sort by the runtime's root ordering (no tailorings,
  every locale alike), `BreakIterator` has no dictionaries (Thai and ideographs break at every character) and
  `Transliterator` is missing; `java.util.Locale` has no scripts or extensions;
  `Collator` uses one root ordering for every locale.
* Reflection reaches only members the linker sees named (strings, class literals, layouts, manifest, annotations).
* Keyboard navigation clusters need Meta+Tab, which browsers usually do not deliver.
* Large AndroidX apps take minutes to convert (about five for 8,749 classes) and up to 70% of RAM for TeaVM.

## Test corpus

24 APKs (F-Droid, Wayback Machine releases, commercial games), converted and run headless for about 30 seconds:

| App | Kind | Reaches |
| --- | --- | --- |
| Subway Surfers 1.0.4 | Unity 3.5 (Mono), armeabi-v7a | title screen |
| Angry Birds Lite 1.3.5 | C++ engine, armeabi-v7a | main menu |
| Cut the Rope Experiments 1.7.3 | C++ engine, armeabi | main menu |
| Baby Panda Care | cocos2d-x with Lua | home screen |
| Frozen Bubble 1.16 | `SurfaceView` from a thread, native MOD player | game |
| Bouncy (Vector Pinball) | canvas, GL | table menu |
| Klooni | libGDX | main menu |
| TuxRider | native GL thread | main menu |
| Glxy | libGDX with native GL bindings | start screen |
| Dodge | canvas | welcome menu over the playfield |
| Käsekästchen | Java UI | game setup screen |
| HashDroid | `TabActivity`, Holo | main screen (action bar, tabs, overflow menu) |
| Andor's Trail 0.6.9, ConnectBot (2010), OI ConvertCSV, Countdown, FileManager, Flashlight | Java UI | welcome and licence dialogs |
| Meritous | SDL | data-download dialog |
| Solitaire CG | canvas | menu hint; the card table stays blank |
| apipepanic | HTML5 game in a `WebView` | game board |
| gobandroid HD | AppCompat, Material Components | game setup screen |
| Privacy Friendly 2048 | AppCompat, Material Components | tutorial, main menu |
| kidsmem | libGDX, FreeType | background only; the menu is not drawn |

## Tests

* `tests/jnitest/build.sh ANDROID_JAR BUILD_TOOLS_DIR [org.apache.http.legacy.jar]` (with `optional/android.test.*.jar`
  beside android.jar) builds
  `tests/jnitest/jnitest.apk` (its method handle checks in `classes2.dex`, built for Android 8.0's invoke-polymorphic,
  and Java resources at the APK's root). Converted and opened, it runs 254 checks: of JNI, the Java library and the platform
  (resources, themes, text, graphics, widgets, input, services, saved state, sensor and location math, location
  providers, vibration, notifications, package manager, network state, audio and media, RenderScript, accessibility,
  `java.net` and loopback sockets, `android.icu`, JUnit), 8 of GL and 13 of threads and timing. Those that need page events (sensor events,
  text to speech, geolocation, network changes) are logged as skipped without them. The log has `JNITEST: SUMMARY` and `THREADS DONE`.
  `node tests/jnitest/run.mjs SITE --synth --tts --geo 52.52,13.405,10 --net-cycle "NETWORK READY"` opens a converted
  site in headless Chrome with synthetic motion events, a speech engine, a geolocation and an offline-online cycle,
  and prints the log. `tests/jnitest/bundle.sh ANDROID_JAR BUILD_TOOLS_DIR
  BUNDLETOOL_JAR` packages it as `.aab`, `.apks`, `.xapk` (with an expansion file: one more check), `.apkm` and `.obb`.
* `tests/armv7/check.sh` runs 7,737 ARM and Thumb-2 instruction tests in the emulator and in qemu-arm and compares
  the results.
* `tools/apicheck.sh ANDROID_JAR` lists framework methods whose return types differ from android.jar's (after the
  linker's JDK renames), and hand-written framework classes that refer to JDK classes the linker renames in app code
  or that TeaVM lacks.
* `tools/apireport.sh ANDROID_JAR [api-versions.xml]` regenerates `docs/API.md` and `docs/api/`. Without the second
  argument it uses `data/api-versions.xml` beside android.jar, else a pinned, checksummed download. The committed
  report uses the pinned file (API 1 to 36), which `tools/genapi.sh` downloads to `.cache/api-versions-3af7c935.xml`.

## Repository

```
apk2web.py              driver
tools/build_res.py      resources and manifest -> res.json
tools/jarproc/          linker (jp.Link), per-app tables (jp.Gen), API report (jp.ApiReport), SDK declarations
                        (jp.GenApi), TeaVM fixes (jp.TeaVMPatch), Unicode and locale tables
tools/genapi.sh         runtime/framework-gen from the SDK (all API levels) and tools/genapi-absent.txt
tools/aosp.py           ports AOSP sources (pinned commit) into the framework
tools/aidl.py           AOSP AIDL interfaces as Java for in-process binders
tools/safeparcel.py     the creators of AOSP's SafeParcelable classes, from their annotations
tools/ucd.py            a2w.UcdData, a2w.CaseFolding from ICU's Unicode data
tools/unicode.sh        a2w.UnicodeData (blocks, scripts, bidi classes, emoji) from the JDK's tables
tools/unames.py         a2w.UnicodeNames (character names and correction aliases) from ICU's Unicode data
tools/localedata.sh     a2w.LocaleData (ISO language and country codes) from the JDK's tables
tools/gen_internal_r.py com.android.internal.R (public attribute ids) from android.jar
tools/osconstants.py    android.system.OsConstants (ARM bionic values)
tools/d2jfix/           dex2jar fix (comparisons with zero on the left)
tools/gen_gl.py         GL bindings from android.jar
tools/gen_android_r.sh  android.R from android.jar
tools/gen_fwres.py      runtime/res/fwids.txt (public framework resource ids)
tools/symbolize.py      resolves app.wasm frames in logs
runtime/framework/      Android framework and JDK additions (Java, written or ported from AOSP)
runtime/framework-gen/  remaining SDK classes, declared from android.jar (generated; stub bodies)
runtime/res/            framework resources (themes, colors, layouts, strings)
runtime/site/           page: index.html, hw.js, gles.js, TeaVM runtime, fonts
native/                 ARM emulator (C, Emscripten), prebuilt/
tests/jnitest/          conformance test app
tests/armv7/            instruction tests
docs/                   API coverage, internals
```

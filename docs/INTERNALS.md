# Internals

## Pipeline

| Step | Tool | Output |
| --- | --- | --- |
| 1 | apktool | decoded manifest and resources; the `.dex` files |
| 2 | `tools/build_res.py` | `res.json`: resources resolved for the target device with Android's qualifier precedence (locale, `sw`/`w`/`h`, size, orientation, density, `-vN`, ...), app and framework (`runtime/res`) resources under one id space; the names the app instantiates (manifest components, layout tags, class names in XML, `android:onClick`) |
| 3 | dex2jar (patched, `tools/d2jfix`) | JVM bytecode per `classesN.dex` |
| 4 | javac | the framework, `runtime/framework` and `runtime/framework-gen` (cached by content hash) |
| 5 | `tools/jarproc` (`jp.Link`) | one closed class set for TeaVM, `link-report.txt` |
| 6 | TeaVM 0.16 (`teavm-core` patched: `0.16.0-a2w2`) | `app.wasm` (WebAssembly GC). JDK members TeaVM cannot compile are fed back to step 5 (up to `--max-rounds`); a module that fails validation is rewritten by binaryen's `wasm-opt` |
| 7 | `apk2web.py` | the site (see the README) |

## Linker (`tools/jarproc`)

Inputs: the app's classes, the framework, TeaVM's class library (with its `@Rename`/`@Remove` mappings), bundled
libraries (org.json, kXML; Apache HTTP client 4.0 when the app uses `org.apache.http`), android.jar and the
android-4.1.1.4 jar (for shapes and constant values). It resolves every class, method and field the code references:

* Framework and platform classes win over copies inside the app; among the `--app` jars the first copy of a class
  wins. The Apache HTTP client is passed before the app's jars when Android would load its own copy first (device
  level 27 or lower, or `uses-library org.apache.http.legacy`), after them otherwise. Ads, analytics and
  crash-reporting SDKs (default list in `Link.DEFAULT_DROP`, `--drop`/`--keep`) are removed and regenerated as stubs.
* Members are resolved by name and full descriptor, return type included, as in dex. Methods whose SDK signature
  returns a narrower type than the inherited one (`clone()`, `ConcurrentSkipListMap.headMap`) are declared with the
  SDK's return type in the framework; `javac` adds the bridge for the inherited descriptor.
* An Android or JDK class the framework does not write is taken from `runtime/framework-gen` (below), linked only
  when the app reaches it; a class the app carries replaces that declaration. A class no jar defines is generated
  from how the app uses it (interface or class, throwable or not, supertypes inferred from data flow). A value of an
  app class whose superclass chain ends in such a class, returned, stored or passed as another missing type, makes
  that type a supertype of the generated class at the top of the chain (protobuf builders a library carries without
  protobuf, whose `javac` bridges return them as `Message.Builder` and `MessageLite.Builder`).
* A missing member becomes a stub that logs `W/apk2web: not implemented: ...` once and returns a default (`this` for
  builder-style methods). A missing constructor delegates to the closest existing one. A missing field of a framework
  class is added, with its constant value from the template jar.
* JDK classes TeaVM lacks are renamed to `a2w.jdk.*` (declared in `runtime/framework-gen` or written in
  `runtime/framework`). `org.threeten.bp` (TeaVM's `java.time`) is linked as `java.time`. JDK members TeaVM lacks are redirected to
  `a2w.jdk.Compat.<Class>_<method>` when it has them, else to stubs (Java 21's `Collections.unmodifiableSequenced*`
  views are `a2w.jdk.util.Sequenced`'s). Hand-written replacements under
  `runtime/framework/a2w/jdk/` (path without `java/`) replace TeaVM's class of the same name (for example
  `java.util.concurrent`, `MessageDigest`, reflection); `javax.xml.parsers`, `javax.xml.transform`, `org.xml.sax`,
  `org.w3c.dom`, `javax.xml.validation` and `javax.crypto` are renamed to `a2w.xml.*` and `a2w.jdk.crypto.*` (javac
  reserves those packages). Types in framework signatures must be the renamed ones the app's calls are rewritten to
  (`a2w.jdk.FileInputStream` for `java.io.FileInputStream`); `docs/API.md` lists any mismatch. In framework code
  (outside `a2w.jdk`, `a2w.jdkx` and `a2w.xml`) only references to JDK classes that neither TeaVM nor the framework
  declares are renamed, by the same rules (`java.text.BreakIterator` in `BaseKeyListener` is
  `a2w.jdk.text.BreakIterator`, not a stub); classes TeaVM has keep their names there, so framework code names a
  replacement of one of those directly (`a2w.jdk.text.Normalizer`, `a2w.jdk.util.UUID`).
* Native methods become bridges to the emulator (`a2w.Jni`); `natives.json` lists them.
* Some JDK calls are redirected for the page (`Link.RETARGETED`: `System.loadLibrary`, `System.exit`, `Class.forName`
  ...), and constructors TeaVM gets wrong are made as a fixing subclass (`Link.FIXED_CTORS`: `new RandomAccessFile(f,
  "rw")` creates a missing file through `a2w.jdk.ctor.RandomAccessFile`). Framework code's `new FileInputStream(...)`
  is made as `a2w.jdk.ctor.FileInputStream` (`Link.FW_FIXED_CTORS`), whose `read()` returns its byte unsigned
  (TeaVM's sign-extends it).
* A call of a member a JDK supertype lacks goes to the nearest supertype's shim, whatever class the call names
  (`list.parallelStream()` to `Compat.Collection_parallelStream`, `findLoadedClass(name)` in an app's `ClassLoader` to
  `Compat.ClassLoader_findLoadedClass`); before, a subclass of the app's got a stub. A final JDK class's constructor
  with no copy constructor to hand `Compat.X_new`'s value to has its allocation replaced by the factory call
  (`new Formatter(file)`; with dex code's register, the register holds the value; an object made only for its
  constructor, kept nowhere, has the factory's value dropped). A constructor TeaVM's class lacks whose parameters
  are subtypes of another's (`new CoderMalfunctionError(exception)`, TeaVM's takes a `Throwable`) calls that one,
  and the API report counts it as implemented. A framework class whose JDK
  superclass's constructors are package-private (`java.util.IllegalFormatException`) is written extending that
  class's superclass and marked `@a2w.Super`, and the linker makes it extend the named class.
* `Thread.start()` and `isAlive()` called by app or framework code go through `Compat`, which keeps the threads
  started: TeaVM's thread is alive from the moment it is made, so `isAlive()` was true before `start()` and
  `getState()` could not tell `NEW` from `TERMINATED`.
* `java.lang.invoke` is written as `a2w.jdk.lang.invoke` for app code (TeaVM's serves only the framework's lambdas). A
  signature-polymorphic call (`MethodHandle.invokeExact`/`invoke`, a `VarHandle` access mode; dex's
  invoke-polymorphic) becomes a call of a static bridge in `a2w.gen.Missing`, one per descriptor, which boxes the
  arguments and passes the call site's types to `MethodHandle.a2w$invoke` or `VarHandle.a2w$access`, then unboxes or
  casts the result. `MethodHandles.lookup()` is given the calling class, and method handle and method type constants
  are made at run time.
* Java 9 to 17 additions TeaVM lacks: `java.time`'s (`datesUntil`, `ofInstant`, `toEpochSecond`, `Chronology.epochSecond`,
  `Clock.tickMillis`, `TemporalAdjusters.ofDateAdjuster`, `DateTimeFormatter.localizedBy` with the locale's calendar
  and numbering extensions; generic zone names are the specific ones) are `Compat` shims over the ThreeTen backport,
  checked against the JDK. `InstantSource` is an interface of its own (TeaVM's `Clock` is not one). `SubmissionPublisher`
  gives each subscriber a buffer of the capacity rounded up to a power of two and one delivery task at a time on the
  executor (the common pool, or a thread per task without parallelism): onSubscribe, items while there is demand, then
  onComplete or onError; `submit` waits for space, `offer` drops through the onDrop predicate, `close` empties the
  subscriber list as the JDK's does (checked against the JDK). `LockSupport.setCurrentBlocker` keeps a blocker across
  plain parks; `Executors`' privileged callables run as they are (no access control). `System.in` read by app code is
  `Compat.System_in()` (the linker rewrites the field read) so that `System.setIn` works; `LogManager` tells property
  change listeners when the configuration is read.
* `java.util.zip` and `java.util.jar`: TeaVM's inflater (jzlib) needs one byte past the end of some raw deflate
  streams before it reports their end, and TeaVM's `ZipFile` gave it none, so reading such an entry failed with
  `EOFException` (an APK's JAR signature block was one: its signers went missing depending on the key). `ZipFile`,
  `ZipInputStream`, `JarFile`, `JarInputStream` and `GZIPOutputStream` are the runtime's (`a2w.jdk.util.zip`,
  `a2w.jdk.util.jar`): `ZipFile` reads the central directory (Zip64 too) when it opens, adds the zero byte after an
  entry's deflated data, decodes names in its charset unless an entry's UTF-8 flag is set, and refuses duplicate
  names and NUL bytes as Android's does; it and `ZipInputStream` hand each name to `ZipPathValidator`, whose callback
  `ActivityThread` sets for apps targeting API 34 and up (`SafeZipPathValidatorCallback`: `..` segments, a leading
  `/`). `ZipInputStream` inflates up to the stream's end, pushes back what follows, reads a data descriptor (after
  stored entries too, as Android allows) and checks sizes and CRC. `JarFile` adds multi-release lookups and, like
  `JarInputStream`, verifies JAR signatures with AOSP's `StrictJarVerifier` and `StrictJarManifest` over
  `a2w.crypto.Pkcs7` (SignedData signer infos, with or without signed attributes, against the block's certificates);
  an entry whose data does not match its digest throws `SecurityException` at its end, and a verified entry's
  certificates and code signers come from `Compat.JarEntry_getCertificates`/`getCodeSigners` (the entries are TeaVM's
  `JarEntry`). `Runtime.Version` is `a2w.jdk.lang.Runtime$Version` (`Runtime.version()` is 17). TeaVM's
  `GZIPOutputStream` sync-flushed on every `flush()` and threw on a second one; the runtime's flushes so only when
  made with `syncFlush`, as do `DeflaterOutputStream`'s `syncFlush` constructors (`a2w.jdk.ctor`). `Deflater.deflate`
  with `SYNC_FLUSH` or `FULL_FLUSH` is TeaVM's own package-private flushing deflate (the linker leaves a `Compat` shim's
  call of the member it stands in for alone), its "no progress" error read as 0 bytes. `ZipEntry`'s file times are
  the extended timestamp (or NTFS) extra field, and the `ByteBuffer` members of `Checksum`, `CRC32`, `Adler32`,
  `Inflater` and `Deflater` copy the buffer's bytes for TeaVM's array methods. `Pack200` has no packer or unpacker
  here (as when the implementation class is missing).
* More JDK members TeaVM lacks, as `Compat` shims: `Buffer.duplicate`/`slice` and every buffer type's
  `slice(index, length)` and `mismatch` (floats and doubles compared as the JDK does), `ByteBuffer.alignedSlice` and
  `alignmentOffset` (the page's buffers start aligned), `Charset.availableCharsets` (those TeaVM has),
  `isSupported` (with the name checks), `isRegistered`, `displayName(Locale)`, `CharsetEncoder.isLegalReplacement`,
  the coder exceptions' `getInputLength` (read from their messages), `SortedMap.reversed` (a navigable map's
  descending view, else `a2w.jdk.util.ReversedSortedMap`), and `java.text`: `DecimalFormat.toPattern` rebuilt from the
  format's settings as the JDK does (TeaVM's kept the pattern as applied), localized patterns translated through the
  format's symbols, and the currency, monetary grouping, date number format and two-digit year start settings kept on
  the side by identity (`a2w.jdk.util.WeakIdentityMap`: the formats' `hashCode` can fail in TeaVM). A missing JDK
  constructor whose parameters a wider existing one accepts (`new CoderMalfunctionError(exception)`, TeaVM's taking
  a `Throwable`) is called with the call's arguments as they are, no longer with defaults.
* `file:` and `jar:` URLs: TeaVM's `URL` has no handler for either, so such URLs did not parse. `a2w.UrlHandlers`
  (registered with http and https by `XhrConnection.install`) reads a file, or lists a directory's names one per line
  as the JDK's handler does, and opens a `jar:` URL's JAR (a `file:` one directly, another URL's content copied to a
  temporary file; kept open for later connections while caching is on) and the entry after `!/` through
  `JarURLConnection`. `URLClassLoader` finds resources in its URLs after its parent's (JAR files, directories, other
  URLs by asking their server); `ClassLoader`'s resource methods, which TeaVM's lacks, reach a `URLClassLoader`'s
  through their `Compat` shims. A class whose `.class` resource is there fails with `UnsupportedOperationException`,
  as `defineClass` does on Android.
* The linker's source analyses (where a `NEW` is initialized, a constructor made by a factory) first grow a method's
  declared stack when dex2jar's falls short (it undercounts some array initializations).
* App methods the verifier rejects become stubs that throw `LinkageError`; methods TeaVM turns into invalid
  WebAssembly are stubbed in another round (binaryen tells same-named overloads apart with a suffix, `clone_1`: the
  name without it is stubbed too). ASM's computed maximum stack size can fall short for some of dex2jar's
  try/catch layouts: such a method gets the size the analysis finds instead of a stub. With `A2W_VERIFY_DEBUG` set,
  the linker prints the code of each method it rejects.
* Every backward jump in app code calls `a2w.Preempt.tick()` (thread time slices).
* In an app with native code, every call of app or framework code that reads or writes a `java.nio` buffer's contents
  (`get`/`put` and the like, and library methods taking buffers, such as `FileChannel.read`) goes through a method of
  the generated `a2w.gen.BufferHooks` that first calls `a2w.Jni.bufferTouch`, which keeps native mirrors coherent
  (Native code, below). Position, limit and views are left alone, as are calls of the app's and the framework's own
  methods (instrumented themselves) and of native methods (the page synchronizes those).
* `--trace PREFIX` (debugging) logs every call of the app's methods in matching classes with its thread
  (`a2w.Trace`: `> thread method` at entry, `< thread method` at return or throw).

Generated per app (`jp.Gen`), split over companion classes to stay within class-file limits:

* `a2w.gen.Reflect`: `Class.forName` for every class the app can name (strings, manifest, layouts, class literals;
  every class of its packages when it builds names at run time); constructors of the shapes Android instantiates, and
  all constructors of classes the app looks up reflectively, platform classes included; methods named in strings and
  `onClick`; fields when the app uses `getField`/`getDeclaredField` (int constants packed, unpacked on first lookup);
  generic signatures for `getGenericSuperclass`/`getGenericType`; runtime annotations (an implementation class per
  annotation type) when the app reads annotations; array classes made reflectively; the app's `ResourceBundle`
  subclasses (found by name); local and anonymous classes' enclosing methods and constructors (registered for
  reflection) when the app asks for them, and its synthetic classes for `Class.isSynthetic`. dex2jar writes the
  EnclosingMethod attribute only for anonymous classes; `D2jPatch` makes it write a local class's too. Registered
  methods and constructors carry their return type, access flags, declared exceptions, generic signature and (an
  annotation element's) default value, and their parameters' annotations when the app reads annotations. An annotation
  value that a dex file holds as a bare element where the element type is an array (d8 from build-tools 37 writes
  `@Target(TYPE)` so on the `LambdaMethod` annotation type it adds for lambdas) gets its array in the linker, by the
  types the annotation declares; TeaVM's reflection data would otherwise not validate.
* Method handles (`a2w.jdk.lang.invoke`): lookups find methods, constructors and fields in the reflection tables (the
  linker registers the members named next to the lookup calls, a JDK class's public methods of that name included);
  a handle does its work on boxed arguments, and `asType`, `invoke` and `explicitCastArguments` convert them by the
  JDK's rules. The combinators, loops, invokers, spreaders and collectors, varargs collectors and call sites are
  checked against the JDK's. `findSpecial` dispatches virtually (there is no invokespecial by reflection). A
  `VarHandle` (field, array element, byte array or buffer view) runs its atomic modes under one lock.
* Dynamic proxies (`java.lang.reflect.Proxy`, `InvocationHandler`, written as `a2w.jdk.reflect`): when the app makes
  proxies, `a2w/gen/Proxy$N` is generated for each interface it names with a class literal and each list of
  interfaces it passes literally. Each of the interfaces' methods, and `Object`'s `equals`, `hashCode` and
  `toString`, calls the handler with its registered `Method` and the boxed arguments (null for none), and unboxes or
  casts the answer; a checked exception the method does not declare comes out as `UndeclaredThrowableException`.
  `newProxyInstance` for interfaces the app never names literally fails (classes cannot be made at run time).
* `a2w.gen.JniTable`: the classes, methods and fields native libraries name in their strings (and Unity assembly
  strings, script bridges such as cocos2d-x `luaj`), with dispatch code.

`link-report.txt` lists generated classes, stubbed members, redirections, renames, and the reflection and JNI tables.

## Declarations from the SDK (`runtime/framework-gen`)

`tools/genapi.sh` writes a Java declaration of every SDK class the framework does not write (`jp.GenApi`): the class
with its modifiers, generics, supertypes, constants, fields, constructors, methods and nested classes, at every API
level (members of older `android.jar`s and of `api-versions.xml` included), checked against the framework and TeaVM's
class library so it compiles with them. Bodies:

* abstract and interface methods stay abstract; empty callbacks (`onX`) of listener and callback classes are empty;
* data classes (`@a2w.Derived`): fields for the properties their getters name; constructors, setters and builders
  that store them; `equals`, `hashCode`, `toString`, `describeContents`, `writeToParcel`, `CREATOR` and `clone` over
  them; constructors whose parameters name public fields assign those fields;
* classes of a feature the page does not have (`tools/genapi-absent.txt`, `@a2w.Absent`): what a device without it
  answers; their constructors make the object as on such a device, passing on to the superclass's constructor of
  the same parameters where there is one (a `TvView(Context)` is a view, a `TvInputService()` a service);
* everything else is a stub (`@a2w.NotImplemented`) that logs once and returns a default.

A class written in `runtime/framework` replaces its declaration; `tools/genapi.sh` is rerun after framework changes.
Declarations the runtime must construct (system-service managers) are kept in `runtime/framework` with their
annotations; the declared constructor `X(a2w.Hidden)` is public for that. The API report counts `@a2w.Derived` as
`*`, stubs as `-`.

`jp.TeaVMPatch` fixes two TeaVM 0.16 wasm-gc bugs in a copy of `teavm-core` installed as `0.16.0-a2w2`, which the
build uses: `WasmGCVirtualTableBuilder$Table.merge` could leave `Object` without a virtual table when an interface is
implemented through two paths (`PrivateKey` extends `Destroyable` and `Key`); and the type test of an interface no
class implements was a constant false, so an empty `I[]` from `Array.newInstance(I)` failed a cast to `I[]`
(`getSpans(..., LineHeightSpan.class)`). Known issue: in framework code, a cast of `HashMap` values to `double[][]`
fails, while the same code in app code passes (jnitest "array casts"); the framework stores such values in small
classes.

## Framework (`runtime/framework`)

Java implementation of the Android API over browser services in `runtime/site/hw.js`, compiled for Java 21 (the
level of android.jar's JDK types: Java 21's sequenced collections are in its signatures). Main parts:

* `a2w.ActivityThread`: activity stack and lifecycle, intents (resolved against the manifest; an explicit intent
  for a class the manifest lacks resolves when the class is a component of the kind asked for), services, broadcasts,
  content providers. `a2w.Windows`/`a2w.ViewRoot`: window stacking, layout, drawing and input per frame
  (`requestAnimationFrame`); `Choreographer` callbacks run at the start of each frame.
* Splash screen: `a2w.Splash` gives the page's first activity a starting window (`TYPE_APPLICATION_STARTING`, above
  the app's windows, not hiding them from drawing) built as WM Shell's StartingSurfaceDrawer would from the activity's
  theme, or the one `SplashScreen.setSplashScreenTheme` kept in the page: the windowSplashScreen background (else the
  window background's color), animated icon (else the activity's icon) with its icon background, branding image and
  animation duration. The activity's first drawn frame removes it; an activity with an exit animation listener
  (`SplashScreen`, AOSP's, keeping its listeners by activity) gets a copy on its decor view, the icon animation's start
  carried over, to animate and `remove()`. A trampoline that finishes before drawing hands the window to the
  activity it started.
* Input: `hw.js` turns pointer, wheel and key events into calls on `a2w.Main` (pointer ids, tool type, buttons,
  pressure and coalesced samples; key codes by `KeyboardEvent.code` with the meta state). `a2w.Windows` routes them
  as `MotionEvent`s (to the window under the first pointer; hover and wheel to the window under the mouse) and
  `KeyEvent`s (to the focused window). `ViewRoot.processKey` follows `ViewRootImpl`'s input stages: leave touch mode
  (consuming a navigation key that moved focus), the view tree, shortcuts for modified keys, then focus navigation
  (`FocusFinder`). Touch mode is one global flag; a pointer down or wheel enters it in every window. A new window's
  first layout gives it initial focus out of touch mode, or always for apps targeting API < 28 (the platform's rule).
  `Instrumentation.sendKeySync`/`sendPointerSync` go through the same path. While a page text field is open, Tab
  and (single-line) up/down are forwarded as keys so focus can leave it.
* Widget looks: framework drawables the platform ships as images are drawn in code (`a2w.Drawables`,
  `a2w.WidgetDrawables`: buttons, check boxes, radio buttons, stars, the toggle bar, switch thumbs and tracks, list
  selectors). `a2w.Styles` holds the widgets' default styles (`Widget.CompoundButton.CheckBox`...).
* Bars: the action bar is `a2w.ActionBarImpl`. Action modes (`a2w.ActionModeImpl`) are a bar at the top of the decor
  view, or a small window for `TYPE_FLOATING`. `Toolbar` follows the platform's layout (content insets, title margins,
  collapsing margins, custom views by gravity); its `ActionMenuView` shows the action items and an overflow popup and
  is rebuilt when the menu changes (`MenuBuilder.addWatcher`). `Activity.setActionBar` wraps a toolbar in
  `a2w.ToolbarActionBar` (title, options menu, navigation button as `android.R.id.home`).
* `GridLayout` sizes each column (row) from its single-span children, widens a span's last flexible column when the
  span needs more, and gives excess space by weight, else to the last flexible column. This approximates the
  platform's constraint solver; grids with spanning cells can be sized differently.
* Saved state: `View.onSaveInstanceState`/`onRestoreInstanceState` work as on Android (ids, `BaseSavedState`, the
  "did not call super" checks); `TextView` keeps its selection and, when frozen (always for `EditText`), its text;
  `CompoundButton` its checked state. `Activity.recreate` saves the state, destroys the instance and makes a new one
  of the class in its place with the state and its non-configuration instances (`onRetainNonConfigurationInstance`,
  retained fragments and loaders).
* System services: `a2w.SystemServices` returns an object for every service a device has, and `null` for services of
  absent features (fingerprint, Wi-Fi P2P/Aware/RTT, lights, IMS), as on a device without them. Managers the
  framework does not implement are SDK declarations kept in `runtime/framework` (see below); their stubs log.
  `a2w.JobSchedulerImpl` runs jobs while the page is open (latency, deadlines, periodic intervals, back-off, work
  queues, a 10-minute timeout); network constraints follow `navigator.onLine`, idle and content triggers never hold.
  `SearchManager` reads an activity's `android.app.searchable` meta-data and shows the search dialog (a `SearchView`).
* Device (`a2w.Device`; `hw.js` "device" and "text to speech"): `a2w.SensorManagerImpl` plays AOSP's
  `SystemSensorManager` under the ported `SensorManager`, `Sensor`, `SensorEvent` and `LegacySensorManager`. From
  `devicemotion`: `accelerationIncludingGravity` (sign-corrected on iOS) is the accelerometer, `acceleration` the
  linear acceleration (else the accelerometer less a 0.2 s low-pass gravity estimate), their difference gravity,
  `rotationRate` the gyroscope. From `deviceorientation` and `deviceorientationabsolute` (or iOS's compass heading):
  alpha, beta and gamma (z, x', y'' rotations from the device frame to east-north-up) give the game and absolute
  rotation vectors, the platform orientation sensor's azimuth, pitch and roll, and a magnetic field (22 µT north,
  42 µT down, turned into the device frame). Readings are rotated by the screen's rotation less the app display's,
  since the page shows the app upright. Each listener gets events at its period rounded to the page's event rate
  (about 60 Hz); the page forwards only the kinds of readings registered sensors need. `LocationManager` keeps the
  requests (a geolocation watch per request, `getCurrentPosition` for single updates), applies the platform's minimum
  interval (10% jitter, at most 30 s) and distance, maximum updates and duration, gives every fix to the passive
  provider's requests, and calls `onProviderEnabled`/`onProviderDisabled` (and broadcasts `PROVIDERS_CHANGED` and
  `MODE_CHANGED`) when the page's geolocation permission changes; a test provider replaces the browser for its name.
  `Vibrator` plays waveforms with `navigator.vibrate` as off/on patterns, repeating from the main looper;
  `View.performHapticFeedback` plays the platform's fallback effects. `TextToSpeech` keeps the engine's queue (a flush
  drops the instance's own items; silences, earcons and added speech play in turn, the latter two with `MediaPlayer`)
  and gives the browser one utterance at a time; one that does not start within 10 s is an error. The browser's
  speech is the platform's engine (a2w.speech); an app's own engine (a `TextToSpeechService`, AOSP's, with its
  synthesis and audio threads, `BlockingAudioTrack` playback and WAV file synthesis) is bound when it is requested by
  package name or set as the default (tts_default_synth), and `TextToSpeech` talks to it through
  `ITextToSpeechService` as AOSP's does (`EngineClient`: the caller identity, the client's rate, pitch, language and
  voice parameters, the engine's progress callbacks).
* Notifications: `NotificationManager` keeps the app's channels, groups and active notifications (`StatusBarNotification`)
  for the page's lifetime; for apps targeting API 26+ a notification without a created channel is dropped, as on a
  device. A posted notification becomes a page notification (`hw.js` "notifications": the Notification API, tagged by
  package, tag and id so an update replaces it), with the title, text (or big text) and the large or small icon as a
  data URL; the browser asks for permission at the first one. A click sends the content intent and, with auto-cancel,
  cancels it; closing it sends the delete intent. `Notification.Builder` writes the extras the platform writes, so
  `recoverBuilder`, styles and extenders read back what was set.
* Network: `hw.js` "network" reads `navigator.onLine` and the Network Information API (`navigator.connection`: type,
  effective type, downlink, rtt, Save-Data) and reports `online`, `offline` and `change` events (`onNetwork`).
  `ConnectivityManager` keeps one `Network` while the page is online, with capabilities built from that state
  (transport from the connection type, Wi-Fi when unknown; `NOT_METERED` unless cellular or Save-Data; the downlink as
  link bandwidth); going offline loses it, and coming back or changing type makes a new one. Registered callbacks and
  requests (`NetworkRequest.canBeSatisfiedBy`) are told `onAvailable`, capabilities, link properties and blocked status,
  `onLost`, or `onUnavailable` after a request's timeout; `CONNECTIVITY_ACTION` is broadcast to registered receivers.
  `TrafficStats` sums the Resource Timing API's transfer sizes, counted from page load.
* Package manager: `PackageManager` answers for the app's own package from `res.json`: components with their manifest
  attributes (`attrs`, kept by `tools/build_res.py`) and meta-data, requested permissions, enabled states set at run time
  (resolution skips disabled components), the platform's permission and permission-group table, the page's features
  (touch, the sensors and location the page has, WebGL 2 as OpenGL ES 3.0) and an instant-app cookie in preferences.
  Other packages are unknown (`NameNotFoundException`), except Google Play services' (below); installer and system
  calls throw `SecurityException`. The app's signature is the certificate the converter found in the package it was
  given (`signing_certificate` in `apk2web.py`: the v2 block's first signer, else v3's, else the JAR signature's PKCS #7
  certificates; for split sets the splits' and for app bundles the bundle's own, since merged APKs are re-signed), passed in `config.json` (`signature`, `signatureScheme`), also in `signingInfo`.
* Google Play services (`a2w.gms`, when `config.json` has `gms`: the converter sets it when the app's classes refer to
  `com/google/android/gms/` or `com/google/firebase/`; `--gms`/`--no-gms`): microG's GmsCore as the client libraries
  in the app see it. `Gms` gives `com.google.android.gms`, `com.google.android.gsf` (one shared uid) and
  `com.android.vending` package and application infos (system apps, microG 0.3.18's version codes, Google's platform
  certificate from microG's `fake_signature`, so `GooglePlayServicesUtilLight`'s signature and version checks pass),
  their uids and services for `PackageManager`, and a package context (the app's context under their name; its class
  loader finds `com.google.android.gms.common.security.ProviderInstallerImpl`, which `ProviderInstaller` loads by
  name). `ActivityThread` sends intents for those packages to `Gms`: binding to a service gives its binder (or fails,
  so the client falls back), started services and broadcasts are push registrations, and activities finish with
  `RESULT_CANCELED`. The services are `Binder`s that read and write the parcels of microG's AIDL interfaces
  (transaction code = method number + 1) with microG's `SafeParcelReader`/`SafeParcelWriter` (ported by
  `tools/microg.py`, pinned tag) and `SafeParcels` (objects written field by field for the app's own creators, fields
  read by id): `Broker` (`IGmsServiceBroker.getService`: the service's binder through `IGmsCallbacks`, with a
  `ConnectionInfo` that lists its features when the client takes one, else `API_UNAVAILABLE`), `LocationService`
  (`IGoogleLocationManagerService` with microG's feature list, so clients use the newer receiver-based calls; the
  older `LocationRequestUpdateData` calls too; over `LocationManager`'s GPS and network providers, results to
  `ILocationCallback`, `ILocationListener` or a pending intent with `EXTRA_LOCATION_RESULT_BYTES`), `AdvertisingIdService`
  and `Push` (a messenger for `MessengerIpcClient` requests, intents with `google.messenger` or a broadcast reply).
  Calls into the app's binders are posted to the main thread and made as Google Play services' uid
  (`Binder.a2w$asCaller`), as from another process. The Play Store's services (`Vending`, microG vending-app's AIDL protocols) answer Play's libraries:
  `IInAppReviewService` (a no-op review: `is_review_no_op`), `IAppUpdateService` (no update), `IGetInstallReferrerService`
  (an organic install), `IIntegrityService` and `IExpressIntegrityService` (`PLAY_STORE_ACCOUNT_NOT_FOUND`),
  `ISplitInstallService` and `IAssetModuleService` (modules and packs not in the app are unavailable; no sessions).
  Modules and asset packs the converter merged into the APK (`config.json` `fusedModules`, from the splits' manifests'
  `split` attributes) are the app's `com.android.dynamic.apk.fused.modules` metadata, as bundletool writes it into
  standalone APKs: feature delivery counts them installed and asset delivery finds them in the app's assets, without
  asking the Play Store. An app bundle becomes its universal APK, and the asset packs a universal APK leaves out
  (on-demand, fast-follow: from the bundle's APKs for the emulated device) are merged into it as splits are.
* APK archives: `a2w.ApkArchive` reads an APK file in the page's file system (`getPackageArchiveInfo`, the
  `PackageInstaller`): AndroidManifest.xml from its binary XML (string pool, resource map, elements and typed
  attributes; android: attributes found by resource id, so obfuscated names still read), and values of
  resources.arsc (a label's default string, following references; an icon's densest PNG, WebP or JPEG). The package
  info has what the GET_ flags ask for: versions, SDK levels, install location, application flags, components with
  their exported and process values, requested and declared permissions, features, and the signers; an archive's
  `ApplicationInfo` names its file, so `loadLabel` and `loadIcon` (through `PackageManager.getText`/`getDrawable`)
  read the archive's own resources. `a2w.ApkSigning` finds the signers as ApkSignatureVerifier: the APK Signature
  Scheme v3 block (v2 when no v3 signer covers the device's API level, or there is none), each signer's signature
  over its signed data checked with its public key, its certificate's key matching it, and the chunked SHA-256 or
  SHA-512 digest of the entries, central directory and end record checked against the signed one (tampered archives
  have no signers); without a signing block, the JAR signature's certificates (their PKCS #7 signatures are not
  checked). `parseAndroidManifest` gives an `XmlResourceParser` (`a2w.ApkXmlParser`, XmlBlock.Parser's answers) over
  the binary manifest.
* Package installer: `PackageInstaller` is AOSP's over `a2w.PackageInstallerService` (the IPackageInstaller and
  IPackageInstallerSession services, in the process). Sessions stage their files in `/data/app/vmdl<id>.tmp`
  (`openWrite`, `write`, `openRead`, `fsync`, app metadata, checksums set or computed: the required ones, and the
  installer's own with TRUST_ALL), report progress (80% the installer's, 20% the commit) and their active state to
  session callbacks, take children in multi-package sessions, and refuse what the platform refuses (no data loaders,
  no staged sessions without INSTALL_PACKAGES, transfers to packages without it). Committing seals the session and
  reads every APK (`STATUS_FAILURE_INVALID` for one that is not an APK, two packages, or another package than the
  session's); then, as for an app without INSTALL_PACKAGES, the status is `STATUS_PENDING_USER_ACTION` with the
  confirmation intent (`ACTION_CONFIRM_INSTALL`). The page runs one app and installs no other, so the confirmation,
  started by the app, is a dialog saying so, and the session ends `STATUS_FAILURE_BLOCKED`; a pre-approval request
  ends the same way. `uninstall` of the app itself asks too (`ACTION_UNINSTALL_PACKAGE` with the status callback) and
  ends `STATUS_FAILURE_BLOCKED`; uninstall intents (`ACTION_DELETE`) and the old installer intents
  (`ACTION_INSTALL_PACKAGE`, an APK viewed) started by the app get the dialog and a cancelled result. Install
  constraints are met unless they need the device idle or the app out of the front while its page is shown
  (`waitForInstallConstraints` checks each second until its timeout). Archiving and unarchiving fail (no installer
  of record that could unarchive); `installExistingPackage` and the like need INSTALL_PACKAGES. Sessions last as
  long as the page; the files of an earlier page's sessions are removed when the service starts. `CrossProfileApps`
  has no profiles (one user): no target profiles, and starting an activity in another user is a `SecurityException`.
* Resources: `a2w.Res` reads `res.json`. Themes: `Resources.Theme` stacks style items; `?attr` references resolve
  against the context theme in layouts, styles, drawables and color lists; `obtainStyledAttributes` takes values from
  the element, its `style`, the default style (`defStyleAttr` in the theme, else `defStyleRes`), then the theme. A
  context without a theme gets the platform default for the app's target API level. Platform themes, colors and
  layouts are in `runtime/res` (public ids from android.jar in `fwids.txt`, private ones in `fwids-private.txt`).
  Resource loaders: an `ApkAssets` (hidden) reads an APK's or a directory's `resources.arsc` (`a2w.ResTable`: the
  table's packages, types, configurations and entries, the best entry for the current configuration as AssetManager
  picks it) or a fabricated overlay's entries; `Resources`' direct getters (`getString`, `getText`, `getInteger`,
  `getBoolean`, `getDimension*`, `getFraction`, `getColor`, `getColorStateList`, `getDrawable`, `getValue`,
  `openRawResource`) ask the loaders, last added first, before the app's own resources. Layouts, styles and theme
  attributes still come from the app's table. `OverlayManager.commit` keeps the app's fabricated overlays as JSON
  (`.frro` with the entries, `.idmap` with the resolved ids) under its `.self_target` directory
  (`com.android.internal.content.om.OverlayManagerImpl`), and `OverlayInfo`s are read back from it.
* Drawing: `Canvas` over the 2D canvas API; offscreen bitmaps are canvases. `Canvas` tracks the clip's device
  bounds per save level (for `getClipBounds` and `quickReject`); the page's clip can only shrink, so `UNION`, `XOR`
  and `REVERSE_DIFFERENCE` clips are not applied. A perspective matrix (`Camera`, `View.setRotationX/Y`) is drawn as
  the affine map that agrees with it at the center and two edge midpoints of the view's bounds (or of the clip).
  Shaders become canvas gradients and patterns (`hw.js shaderStyle`): local matrices map a linear gradient exactly
  and a radial one by the matrix's scale; `REPEAT` and `MIRROR` repeat the color stops 64 times each way; `CLAMP`
  bitmap patterns leave the outside empty; `ComposeShader` renders both shaders at the canvas's size for each draw.
  `RuntimeShader` and `Mesh` translate AGSL to GLSL ES 3.00 (`hw.js agslPrep`): SkSL's type names become GLSL's,
  `main` becomes a function a generated `main` calls, a `uniform shader` becomes a texture of that shader rendered
  at the canvas's size and `eval(p)` a lookup where `p` lands on the canvas, and since SkSL converts int literals
  where floats are wanted, a stage that fails to compile has the literals of its failing line made float ones, one
  at a time, while that moves the error on. A runtime shader renders, per draw (cached per transform), at the
  canvas's size into a WebGL 2 canvas whose pixels become the paint's pattern; its uniforms are read from the
  program when it compiles, so the setters fail as Skia's builder does. A mesh's `Attributes` and `Varyings` become
  structs the wrappers fill and pass between the stages; the vertices go through the canvas transform, the
  fragment's color is blended (as the destination) with the paint's color or shader in the `BlendMode` (all 29, in
  GLSL), and the result is laid on the canvas with the paint's alpha and compositing.
  Path effects other than a lone dash (which is the canvas's line dash) are applied to the geometry in Java, on the
  flattened contours, as Skia does: corners rounded with quadratics, discrete jitter with Skia's generator seeded by
  the contour's length, stamps (filled) every advance, composed and summed effects; `Paint.getFillPath` applies them
  too. A `BlendModeColorFilter` is its Porter-Duff mode when there is one, else the canvas blend of that name (W3C's
  formulas for shape colors). `HardwareBuffer` is a description with an ARGB bitmap for color formats, which a
  wrapping bitmap shares. Rasterizers, `AvoidXfermode`, `PixelXorXfermode` and `EmbossMaskFilter` are kept and ignored,
  as hardware rendering did; `clipShader` can't clip to a shader's coverage on the page canvas.
  `Region` keeps SkRegion's banded rectangles; `Path.op` cuts both paths, flattened, into scan beams. Bitmaps keep
  8-bit RGBA whatever the config; `copyPixelsToBuffer`/`FromBuffer` convert to the config's memory layout and
  `compress` uses the browser's encoder. `BitmapFactory` reads a compiled nine-patch's `npTc`, `npLb` and `npOl`
  chunks (scaled with the bitmap); `NinePatch` stretches like Skia's lattice. `Picture` records into a bitmap.
  `Movie` and `AnimatedImageDrawable` decode GIFs in Java. OpenGL ES: `gles.js` over WebGL 2, 1.1
  emulated with generated shaders (one per combination of texture units, lights, alpha test, fog, point sprites, user
  clip planes, flat shading, color material and two-sided lighting): texture environments as ES 1.1's table (an
  `ALPHA` texture keeps the fragment color, `REPLACE` with an `RGB` one keeps its alpha) and `GL_COMBINE` (sources,
  operands, the eight functions, scales); lights with spot cones, attenuation of positional lights only, the normal
  matrix, the color array as the material under `COLOR_MATERIAL`; clip planes in eye coordinates (fragments behind
  one are discarded); point size attenuation and limits; every 1.1 query (`glGetLight`, `glGetMaterial`,
  `glGetTexEnv`, `glGetClipPlane`, `glGetFixedv`, the client array and matrix state of `glGet*`, `OES_matrix_get`
  and `OES_query_matrix`). `glLogicOp` other than `COPY` is not drawn; `OES_matrix_palette` and texture coordinate
  generation are not offered. `GLES30` and the WebGL 2 parts of `GLES31`/`GLES32` for Java and native code;
  `EGL14` over the `EGL10` implementation. Java bindings and the native import table generated by `tools/gen_gl.py`.
  Client vertex arrays (float and integer) and element buffers are kept per vertex array object; with a pixel buffer
  bound, upload and read pointers are offsets. ETC2 and EAC (GLES 3 core formats, ETC1 their subset) are decoded to
  RGB8/RGBA8/sRGB or R16F/RG16F textures when the browser has no `WEBGL_compressed_texture_etc`, for compressed
  images, sub-images and texture storage alike. Fences report finished: WebGL runs commands in order, and the browser
  signals them only between tasks, so a wait loop would never end. Program binaries have no formats (apps compile from
  source); primitive restart is always on; texture swizzles are ignored (WebGL 2 has none).
  `EGL15` and `EGLExt` (AOSP's, their natives in Java over `EGL14`'s handles): fence and native fence syncs are
  signaled when made, as the page's GL calls are done when they return (a native fence has no fd to dup, so its
  `SyncFence` is empty); the platform display is the default display; images of a context's textures are handles EGL
  can destroy (WebGL has no EGLImage targets); window surfaces from buffers, pixmaps and client buffers fail as on a
  device without them. `ETC1` (frameworks/native's codec) and `Visibility` (util.cpp and its polygon clipper) are in
  Java; `ETC1Util`, `Matrix`, `GLException`, `GLDebugHelper` and its wrappers are AOSP's, and `GLSurfaceView` runs
  the app's configuration chooser, context and surface factories and wraps its GL as its wrapper and debug flags say.
  External textures (`GL_TEXTURE_EXTERNAL_OES`) are 2D textures: `gles.js` maps the target and rewrites
  `samplerExternalOES` (dropping the extension directive).
* Surfaces: a `SurfaceTexture` is a queue of bitmaps. A `Surface` made from it locks a buffer of the default size (a
  media player's, the video's) holding the last frame and posts it, waking the frame listener on its handler's thread
  (else the creating looper's, else the main one) and pacing a producer thread to the display. `updateTexImage` latches
  the latest frame and uploads it to the attached texture (linear and clamped unless the app set filters); the
  transform matrix flips rows. `TextureView` makes its texture at its first draw once attached and sized, and draws
  the latched frame scaled through its transform and layer paint; a texture fed by GL through an EGL window shows the
  page's GL canvas where the view is, as a `SurfaceView` does. `PixelCopy` draws a window again, takes a `SurfaceView`'s
  software buffer or the GL canvas under it (which keeps its drawing buffer) or a texture's frame, scaled into the
  bitmap. Views keep their layer type, and a layer paint's alpha applies when they draw.
* SurfaceControl: the page has no compositor, so a layer's tree is drawn by what owns its root: a `SurfaceView`'s
  surface (its children over the view, clipped to it), a window's root (`View.getRootSurfaceControl`, the children
  with a negative z under its views, the others over them), an accessibility overlay's display or window. A layer
  draws at its position and scale, cropped, with its alpha, its children in z order around its content: a
  `HardwareBuffer` set on it (with its buffer transform and destination frame), what a `Surface` made from it draws
  (one buffer of the layer's size), or an embedded window. Transactions record their changes and apply them
  together (at the desired present time, if set), then redraw the screen; committed listeners hear at once, completed
  ones once the next frame is drawn, a replaced buffer's release callback after it. A trusted presentation callback
  hears true once its layer has been shown at the thresholds' alpha and fraction (within the owner's bounds) for the
  time they require. `SurfaceControlViewHost` makes its view an embedded window (`Windows.addEmbedded`: attached and
  laid out at its size each frame, on a display of its own, not on the screen); a `SurfaceView` showing its package
  draws it as its child layer's content and passes it its touches (a gesture can be transferred back to the host,
  which cancels it there) and, while focused, its keys (the embedded window has window focus while the view has). `SurfaceSyncGroup` applies its transactions once marked ready
  and once the windows added have drawn their next frame; `applyTransactionOnDraw` waits for the window's next frame.
  Handles, transactions and packages cross parcels within the app by registry numbers.
* Fonts: a `Font` keeps its file's bytes and style (the builder's, else the OS/2 table's weight and italic bit) and is
  loaded into the page as a font face declaring that weight and slant, so the page synthesizes neither (`HW.loadFont`).
  `Typeface.Builder` builds a one-font family through `CustomFallbackBuilder`, whose typeface lists each family's font
  nearest the style and then the system fallback; typefaces keep the weight asked for. Shaping
  (`TextRunShaper`, `TextShaper`) gives one glyph per code point with the paint's advances, in visual order, each
  styled run of `TextShaper` with its spans applied; glyph ids are code points, which `Canvas.drawGlyphs` draws back as
  characters with the font's face. `SystemFonts` lists the page's Roboto faces.
* `SpannableStringBuilder`, `GraphicsOperations` and `ContentProviderOperation`/`ContentProviderResult` are AOSP's (text
  watchers and span watchers hear edits; batch operations have calls, extras, back references and allowed exceptions,
  and cross parcels). Messages, messengers and result receivers cross parcels within the app (a messenger's binder
  leads back to its handler). `TestLooperManager` is AOSP's design: a message blocks the held looper's thread, which
  runs only what the test hands it. `AsyncTask.get` returns once `doInBackground` has (as FutureTask: its exception as
  `ExecutionException`, `CancellationException` after a cancel that came first, `TimeoutException`), so a main-thread
  caller does not wait for `onPostExecute`, which runs on that thread. `StorageManager.openProxyFileDescriptor` reads the callback's content into a
  private file and writes it back when a writable descriptor closes. The battery (`a2w.Battery`) is the browser's
  Battery Status API where there is one, a plugged-in full battery otherwise: `BatteryManager` and the sticky
  `ACTION_BATTERY_CHANGED`, with power and low-battery broadcasts on changes. `RestrictionsManager` reads the app's
  manifest restrictions with AOSP's rules; `RecoverySystem.verifyPackage` checks the signature footer and knows no
  trusted keys.
* Text layout: `StaticLayout` breaks lines at spaces, CJK characters and hyphens, measures spans
  (`MetricAffectingSpan`, `ReplacementSpan`, `LineHeightSpan`, `LeadingMarginSpan`), ellipsizes and applies line
  spacing; `DynamicLayout` rebuilds it when its text changes; `BoringLayout` handles one-line text. `TextView` draws
  through them.
* Threads: Java threads are TeaVM coroutines on the page's thread; monitors, `wait`/`notify`, `sleep` and
  `java.util.concurrent` block and wake as on a device. A thread that runs 40 ms without blocking yields
  (`a2w.Preempt`, inserted in app code only, so framework code runs without interruption; atomics and
  `compareAndSetState` rely on that). `jp.teavm.FiberFix` (a TeaVM plugin) fixes `Object.wait` in large programs.
  It also lets `a2w.jdk.Privileged` reach members TeaVM's class library keeps private: each nested class stands in
  for the class its name spells (`java_io_PrintWriter`), and its allocations, constructor calls, casts and field
  accesses become the real class's (`PrintWriter.clearError` clears the private error flag; `new URLDecoder()`).
  `AbstractQueuedSynchronizer` queues waiters on one monitor and backs `ReentrantLock`, `ReentrantReadWriteLock` and
  `Semaphore` as in the JDK; `ForkJoinPool` serves one queue with up to `parallelism` workers (a worker joining a task
  runs it or other queued tasks); `CompletableFuture` runs async stages on the common pool, or a thread per task when
  its parallelism is 1 (the JDK's rule).
* Files: `java.io.File` is TeaVM's, over `a2w.Vfs`, shared with the emulator and persisted in IndexedDB.
  `android.system.Os` keeps a descriptor table (offsets, flags, `dup`, in-memory pipes) over `RandomAccessFile`.
  SQLite is sql.js.
* Text and Unicode: `a2w.UnicodeData` (blocks, scripts, bidi classes, emoji properties; generated from the JDK by
  `tools/unicode.sh`) and `a2w.UcdData`/`a2w.CaseFolding` (East Asian width, mirroring, brackets, combining classes,
  decompositions, numeric values, case folding; from ICU's `ppucd.txt` by `tools/ucd.py`) back
  `Character.UnicodeBlock`/`UnicodeScript`, `java.text.Normalizer`, `java.text.Collator` (a simplified Unicode
  Collation Algorithm: one ordering for all locales), `android.text.AndroidCharacter` and ICU's `UCharacter`.
  `a2w.LocaleData` (ISO 639/3166 codes, from the JDK by `tools/localedata.sh`) backs `Locale.getISO3Language` and
  related methods.
* Text styles and key input: the `android.text.style` spans (TextAppearanceSpan, LineBreakConfigSpan, the line
  height and line background spans, SuggestionSpan, the margin and locale spans, EasyEditSpan) and the key listeners
  and transformation methods of `android.text.method` (BaseKeyListener, TextKeyListener with the QWERTY and
  multi-tap listeners, the number, digits, dialer, date and time listeners, password and hide-returns
  transformations, CharacterPickerDialog, whose layout is built in code) are AOSP's, with `android.text.Emoji`.
  `TextView` takes typed text from the page's text field, so the listeners serve apps that drive them directly.
* Text classification: `android.view.textclassifier` is AOSP's (requests, results, links and their spans, events,
  sessions, `TextClassificationManager`), with defaults where it reads `DeviceConfig` and a session's cleanup run when
  it is destroyed. AOSP's `SystemTextClassifier` asks the system's TextClassifierService; the page has none, so the
  runtime's class of that name answers in the app: entities are what `Linkify` finds (URLs, email addresses, phone
  numbers, street addresses), with the actions a device's classifier offers for them as `RemoteAction`s (open,
  email, call, text, map, add to contacts); `suggestSelection` grows a selection to the entity around it;
  `detectLanguage` goes by the text's scripts and, for Latin text, its commonest short words (seven languages);
  conversation actions are those of the entities in the last message. A `TextLinkSpan` click (touch or keyboard)
  classifies its text off the main thread and sends the first action, as `TextView.handleClick` does; the page has
  no floating toolbar to show for a touch.
* View animations from XML attributes: the `(Context, AttributeSet)` constructors of the animations and
  interpolators read their attributes (references resolved, the enum names of repeat counts and modes, "50%" and
  "50%p" values as Description parses them); `AnimationSet`'s keeps only the properties the set itself names, as
  AOSP's field initializers do. A plain `DrawableContainer` has a `DrawableContainerState` over its children
  (sizing, padding, fades, opacity; `newDrawable` copies the children's states); the selector, level-list and
  animation drawables keep their own children and answer for their states as before.
* Resource odds: `AssetManager.open` returns an `AssetInputStream` (the entry's bytes, markable), and
  `openXmlResourceParser` reads a compiled XML file of the APK (the manifest, `res/xml`) with `a2w.ApkXmlParser`.
  Parsers of XML resources know their resource (`getAttributeSetSourceResId`). `FontScaleConverter` and its factory
  are AOSP's (the non-linear font scaling tables), `ObbScanner` reads an OBB's footer as androidfw's ObbFile does.
* Printing: `android.print`'s data classes (attributes and media sizes with AOSP's English labels, document and job
  information, printer ids and capabilities, page ranges, `PrintJob`, `PrintDocumentAdapter`) are AOSP's. `PrintManager`
  plays the print spooler on the main thread: `onStart`, `onLayout` with the given attributes (else Letter in North
  America, A4 elsewhere, at 300 dpi), `onWrite` of all pages into a temporary file, `onFinish`, with the job's state
  following (queued, started, completed, failed or cancelled; a failed job can be restarted); the PDF goes to a hidden
  frame whose print dialog opens (`a2w.Printing`). `PdfDocument` gives each page a bitmap canvas at twice the page's
  size in points, scaled so drawing is in points with the origin at the content rectangle (clipped to it), and keeps
  each finished page as a deflated RGB image over white; `writeTo` writes a PDF 1.4 file (checked with qpdf).
  Print services (AOSP's `android.printservice`) are the app's own: `a2w.PrintSpooler` binds the services that
  require BIND_PRINT_SERVICE and are not in disabled_print_services, and with any of them `print` first shows the
  print dialog ("Save as PDF" and the printers the services' discovery sessions add; an unavailable printer cannot be
  picked, the picked one is tracked for its capabilities). A job printed to a service's printer is laid out with the
  printer's defaults, spooled to a file and queued with the service, which reads it through `writePrintJobData` and
  sets its states (started, blocked, completed, failed, cancelled), tag, progress and status; cancelling asks the
  service, and a failed job can be queued again.
* `PdfRenderer` and `PdfRendererPreV` (and their models, `LoadParams`, `RenderParams`) are the MediaProvider module's;
  `PdfDocumentProxy`'s natives, pdfium on Android, are a PDF engine written for apk2web in Java (`a2w.pdf`). It reads
  cross-reference tables and streams (with updates and object streams, rebuilding the table of a damaged file), the
  Flate (with predictors), LZW, ASCIIHex, ASCII85 and RunLength filters, JPEG images through `BitmapFactory`, and the
  standard security handler (RC4 40 to 128 bits, AES-128 and AES-256, user or owner password). Pages render onto a
  `Canvas` with their rotation: paths, clips, the color spaces, functions, shadings and patterns, images and masks,
  forms, Type 3 glyphs, and text with the fonts' widths, encodings and ToUnicode maps drawn in the system typeface the
  font's name and flags suggest (embedded font programs are not read), then annotations and form widgets from their
  appearance streams. The text layer orders glyphs as drawn, adding the line breaks and spaces pdfium generates, and
  serves the page's text, case-insensitive search, selection (a word at a single point), URI and text links, goto links
  and alt text from marked content or the structure tree. AcroForm fields (push buttons, checkboxes, radio buttons,
  combo and list boxes, text fields, signatures) report pdfium's widget information; clicks, text and selections edit
  them and mark the form to regenerate appearances. Saving writes an incremental update, or rewrites an encrypted file
  without its security (as `cloneWithoutSecurity` does); outputs are checked with qpdf.
* App links: the manifest's link filters (VIEW, BROWSABLE, http or https) keep their autoVerify flag in res.json;
  `DomainVerificationManager` answers the app's hosts, verified for an autoVerify host that is the page's own (the
  site serving the app is the one whose Digital Asset Links would name it), else not selected. The chooser
  (`Intent.createChooser`) starts the app's activity for its intent when one takes it, else shares through the
  page; its intent senders hear `EXTRA_CHOSEN_COMPONENT` and a `ChooserResult` (of unknown type for the page's
  share sheet). Display hashes (`a2w.DisplayHashes`): "PHASH", the 8x8 low frequencies of the DCT of the region's
  32x32 grayscale image against their median, from the window's pixels in the view's visible bounds, signed with
  the time and bounds by an HMAC-SHA256 under a key of the page's run, which `verifyDisplayHash` checks.
  `DeviceLockManager` keeps the lock state in a secure setting (the device has no IMEI or MEID to give).
  `Os.inet_pton` parses strictly as inet_pton(3).
* `android.app.usage`: the statistics classes are AOSP's (`UsageEvents` is written to read events in order and parcel
  them plainly). `a2w.UsageLog` records the app's activities resumed, paused, stopped and destroyed (from
  `ActivityHooks`) for `queryEventsForSelf`; the device-wide queries answer nothing, as without the usage access the
  user grants. `StorageStatsManager` sizes the one storage device by `StatFs` and the app's data, cache and external
  cache from its directories; other apps' and users' statistics are a `SecurityException`. `NetworkStatsManager`
  reports the page's received traffic (TrafficStats') on the active network's type, and polls usage callbacks.
* Small platform classes written for the runtime: `MacAddress` (in a long, with EUI-64 link-local addresses),
  `ProxyInfo` and `RouteInfo`; `EventLog` keeps the page's last 1,000 events for `readEvents` (no tag names: no
  event-log-tags file), each AOSP's `Event` over the logger's bytes (a v4 header, the tag and the encoded value); `TimeUtils` finds zones by country through ICU's zone regions; `CloseGuard` logs where an
  unclosed resource was opened. `SharedMemory` regions are arrays whose mappings are buffers over them (protections can
  only be taken away; a mapping beyond them is `EPERM`), passed in parcels by a registry number; `MemoryFile` is a
  mapped region. `DropBoxManager` (AOSP's entries) keeps what the app adds; reading needs a permission apps cannot
  hold (a `SecurityException` from API 28, else null). `YuvImage` converts NV21, YUY2, YUV_420_888 and P010 with
  JPEG's full-range BT.601 and compresses through the page's encoder (an HDR image's JPEG/R is its SDR JPEG).
  `BitmapRegionDecoder` decodes the image once and draws regions from it, subsampled, transparent outside the image.
* In-app drag and drop (`a2w.DragDrop`) plays the window manager's drag state. `startDragAndDrop` needs a pointer down
  (the page's or an injected one); from then on `Windows.touch` hands that pointer's moves and release to the drag, and
  the window it came from hears a cancel. Every visible view of the app's windows hears `ACTION_DRAG_STARTED`; the
  frontmost taking-part view under the pointer (as `findFrontmostDroppableChildAt`, a view attached meanwhile told of
  the start when first reached) hears entered, location, exited and the drop, and every view that took part hears the
  end with the drop's result, in the order they heard the start. The shadow is a bitmap on the overlay of the window
  under the pointer (70% opaque unless `DRAG_FLAG_OPAQUE`).
* Outlines: `Outline` and `ViewOutlineProvider` are AOSP's; a view clips to its provider's outline (asked at each draw)
  and so does a `RenderNode`, through `a2w.Outlines`. `ViewAnimationUtils.createCircularReveal` is a value animator
  over a circular clip that is set when it starts and taken off when it ends, before the app's listeners hear of it
  (`a2w.CircularReveal`). An input device's vibrator, battery, lights and sensors are the empty services of a device
  without them (`a2w.NoDeviceServices`). `LayoutInflater.inflate(XmlPullParser)` inflates a resource parser's element as
  it is and reads any other parser's elements into nodes first (`XmlNode.read`, namespaces mapped to the compiled form's).
* Widget odds: `Magnifier` is a panel window over the source view's window that draws the view's window again,
  scaled about the source point, clipped to its rounded outline; `ZoomButtonsController` shows `ZoomControls` in a
  panel at the bottom of the owner's window and hides it after the zoom-controls timeout. `ShareActionProvider` lists
  the app's activities that take the intent and, for `ACTION_SEND`, the page's share (`navigator.share`), most chosen
  first when there is a history file. `DialerFilter` and `QuickContactBadge` are AOSP's (the badge's photo overlay is
  left out). Events the page delivered are marked, and `InputManager.verifyInputEvent` signs only those, as the system
  only signs what came from the input dispatcher. `MotionPredictor` extrapolates the last two samples linearly, at
  most 50 ms ahead. A window's frame-metrics listeners hear the frame loop's own timings for each frame that draws the
  window (input, animation, traversal and draw starts; the GPU stages finish with the draw).
* Character names: `a2w.UnicodeNames` (from ICU's `ppucd.txt` by `tools/unames.py`) keeps each name as words of a
  13,000-word dictionary, one char per word, with runs named PREFIX-<hex> (CJK, Tangut, Khitan, Nushu) as ranges and
  the Hangul syllables made from their jamo. `a2w.CharNames` answers ICU's name, extended name (`<control-0000>`),
  correction alias and reverse lookups (any case; the reverse maps are built on first use) and its iterators.
  `Character.getName` is Android's: ICU's name, its extended name for a control character, else the block and code
  point; `codePointOf` takes those and extended names. Checked against every name in `ppucd.txt` and against the JDK's
  names (which differ only where the JDK falls back to block names for ideographs).
* Ported AOSP classes (`tools/aosp.py`, frameworks/base, external/icu and the mainline modules' repositories at
  pinned commits, annotations removed) carry a header naming their source; `com.android.internal.util.Preconditions`,
  `ArrayUtils` and `libcore.io.IoUtils` are provided for them, and for the modules' code `SdkLevel` (Android 15),
  `HandlerExecutor` and `CompatChanges` (the compat changes the ported code checks, by target SDK). Their AIDL
  interfaces are written as Java by `tools/aidl.py` (in-process binders), and JDK classes the runtime replaces are
  imported from `a2w.jdk`/`a2w.xml`.
* IKEv2 and EAP: the IPsec module whole (session parameters, proposals, identities, the IKE and Child session state
  machines, IKE messages and crypto, EAP methods), with modules-utils' StateMachine; Bouncy Castle's SHA-1 and MD4
  digests that it uses are written for the runtime with their shape. Sessions run as on a device: the shims follow
  the API level the app sees, server names resolve through the page's DNS (none: the session ends with a DNS
  failure), and the page's network has no address of its own for an IKE socket, so a session to a reachable name
  ends at setup with that error. Tunnel-mode children need FEATURE_IPSEC_TUNNELS, which the page has not.
  `Ikev2VpnProfile` and the internal `VpnProfile` are AOSP's (PEM conversion written for them). VCN: the framework's
  classes, with `a2w.VcnService` in place of VcnManagementService and its checks: configuring a subscription group
  takes carrier privileges, which no app has here (no subscriptions), status callbacks hear it is not configured,
  and network policies take NETWORK_FACTORY or MANAGE_TEST_NETWORKS. Server-pushed `DeviceConfig` flags are unset.
* Spell checkers: AOSP's text service classes (`TextServicesManager`, `SpellCheckerSession`, `SpellCheckerService`,
  their infos and binder interfaces) over `a2w.TextServicesService` (TextServicesManagerService's part for the
  app): the spell checkers are the app's SpellCheckerServices with their `android.view.textservice.scs` metadata;
  the current one is the one Settings names (`selected_spell_checker`, as on a device; there is no system spell
  checker to fall back on), with AOSP's choice of subtype; its service is bound once for its sessions and unbound
  after the last. Text views don't underline misspelled words.
* Slices: AOSP's `Slice`, `SliceItem`, `SliceSpec`, `SliceProvider` and `SliceManager` over `a2w.SliceService`
  (SliceManagerService's part for the app): pins are kept per token with their specs merged, and the provider hears
  pin and unpin as the system calls them (the system's uid); slice access is the app's own slices, the URIs and
  authorities the user granted in the permission dialog (MANAGE_SLICE_PERMISSIONS, a system permission), and the URI
  permissions the app holds. `SliceMetrics` logs. MTP: AOSP's classes; no MTP device reaches the page (there is no
  USB host), so `MtpDevice` answers as the platform's JNI does without an open device.
* Device controls: AOSP's `ControlsProviderService`, `Control`, its templates and actions and their binder interfaces,
  with `a2w.ControlsService` as SystemUI's side: the providers are the app's services that require BIND_CONTROLS;
  `requestAddControl` (SystemUI's ControlsRequestReceiver) asks "Add to device controls" for an app in the
  foreground and a control not yet a favorite; favorites are kept in `/data/system_ce/0/controls`. The controls panel
  is SystemUI's ControlsActivity as a dialog (its component started explicitly): the favorites with the state their
  provider publishes, a tap sending the template's action (a toggle, a command), a slider a range's value, a long
  press the app intent; PIN, passphrase and confirmation challenges are asked and the action sent again with the
  answer; "Edit controls" lists every control the provider loads to pick favorites from. A provider naming a panel
  activity (`META_DATA_PANEL_ACTIVITY`) has it started instead.
* The shade (`a2w.Shade`): SystemUI's notification shade as a dialog at the top of the page, pulled down from the top
  edge (a touch starting in the top 16dp that travels 48dp down; the app's touch is cancelled, as for a system
  gesture), toggled by Meta+N or KEYCODE_NOTIFICATION, opened by the accessibility global actions and `cmd statusbar
  expand-notifications`/`expand-settings` (`collapse`, `add-tile`, `remove-tile` and `click-tile` too). It shows the
  app's quick settings tiles, an editor to add and remove them, the device controls panel's button when the app has
  providers, and the app's notifications (a tap sends the content intent, "Clear all" dismisses the clearable ones).
  Quick settings tiles: AOSP's `TileService` and `Tile` with `a2w.QsService` as SystemUI's TileServices and
  CustomTile: the added tiles are Settings.Secure `sysui_qs_tiles`' `custom(...)` entries; a tile's service is bound
  with the tile's token, hears it was added or removed, listens while the shade shows it (an active tile also for 5
  seconds after `requestListeningState`), and gets copies of its tile as through a binder. A tap is its click (or its
  `activityLaunchForClick`), a long press its preferences activity; its dialogs (`TYPE_QS_DIALOG`, with the shade's
  token) show over the shade, which collapses when they close or the tile starts an activity. There is no keyguard:
  `unlockAndRun` runs at once. `StatusBarManager.requestAddTileService` asks with SystemUI's prompt ("Add tile").
* Dreams: `DreamService` with a window of its own (TYPE_DREAM over the app, black, focused; as before the dream
  activity) and AOSP's input rules: a non-interactive dream wakes on a key, the end of a touch, a trackball or generic
  motion, an interactive one on back; waking calls `onWakeUp`, whose default finishes. `a2w.Dreams` is the dream
  manager: the dreams are the app's services that take `SERVICE_INTERFACE` and require BIND_DREAM_SERVICE, the chosen
  one Settings.Secure `screensaver_components`' (or the app's first); Settings' screen saver screen
  (ACTION_DREAM_SETTINGS) is a dialog to choose one, open its `settingsActivity` (its `android.service.dream`
  metadata) and "Start now"; `cmd dreams start-dreaming` and `stop-dreaming` do as the shell's. A dream is bound,
  attached with the manager's window token (`IDreamService`) and unbound when it finishes or is stopped.
* Media effects: `android.media.effect` without the filter framework (filterfw and its native GL environment): each
  effect (`android.media.effect.effects`, AOSP's class names, made by `EffectFactory` without reflection, an app's
  own by its class name) is a `GlEffect`, which runs the AOSP filter's fragment shaders (from the filter's source, with
  its parameters' arithmetic) through filterfw's vertex shader, source
  and target regions, into a texture of its own through a framebuffer, then copies the result to the output texture
  (allocated at the result's size, so the input may be the output). The context checks and the saved framebuffer,
  program and array buffer bindings are `EffectContext`'s. Auto-fix reads the input's pixels for its histogram,
  grain draws its noise first, red eye draws its mask on a bitmap.
* JetPlayer: AOSP's Java class over `a2w.Jet`, which is Sonivox's JET (jet.c: the three-segment queue, segment
  states, repeats, end-of-loop markers, mute flags applied now or at the next repeat, clip triggers, the app's events
  80-83 with the segment's user id) and the native JetPlayer's render thread (blocks of 128 frames at 22.05 kHz
  stereo into an AudioTrack, JET processing after each, the status updates it compares). The segments are Standard
  MIDI Files parsed into one time-ordered event list each (tempo changes applied as they come); notes of muted tracks
  do not start, and a track newly muted releases its notes. The synthesizer has 32 voices: oscillators by General
  MIDI family with envelopes, channel volume, expression, pan and pitch bend, drums on channel 10 from noise and
  falling sines.
* RTP: `android.net.rtp`'s Java classes are AOSP's; librtp_jni's parts are the runtime's. A stream's socket is a
  DatagramSocket on a random even port. A group runs a thread that every 20 ms reads the microphone (AudioRecord, 8
  kHz), takes each stream's received frame from a small jitter buffer (by RTP timestamp), plays their sum
  (AudioTrack) and sends each stream the microphone plus the other streams (G.711 mu-law or A-law, in RTP packets of
  its own SSRC and sequence); modes mute the microphone, hold everything, or keep a stream to sending or receiving.
  DTMF goes out as RFC 2833 events (200 ms of the event, then three end packets) on streams with a DTMF type.
* Wallpapers: `a2w.Wallpapers` is WallpaperManagerService's and the window manager's wallpaper part. The wallpaper's
  window (TYPE_WALLPAPER, under every window, not focusable or touchable) shows while the topmost window that covers
  the screen has FLAG_SHOW_WALLPAPER (a theme's `windowShowWallpaper`; such a window is not opaque to the frame loop)
  or no activity is left (the home screen); the decision is posted after each window change. It is the live
  wallpaper's engine (the component WallpaperManager keeps; setting an image for the system wallpaper clears it) or
  else the image, drawn as ImageWallpaper does. A live wallpaper is bound like a dream; its `onBind` is a
  `WallpaperService.Connection` whose `attach` creates an engine (`onCreateEngine`), whose surface is a SurfaceView
  (`EngineView`) and whose `onCreate` gets its holder before the surface exists. The engine hears of the surface
  before the holder's other callbacks, then redraw (with the `Callback2`s), visibility (once the surface exists),
  and offsets (the window manager's defaults, centered with no steps, until an app sets them). Touches on a window
  that shows the wallpaper are copied to an engine that enabled them (the input dispatcher's duplicate to wallpaper).
  The live wallpaper picker's preview (ACTION_CHANGE_LIVE_WALLPAPER for one of the app's wallpapers,
  ACTION_LIVE_WALLPAPER_CHOOSER's list, or the page's start without a launcher activity) is a window over the app with
  a preview engine of its own, "Set wallpaper" and the wallpaper's settings activity; back cancels it.
* Speech recognition: AOSP's `SpeechRecognizer` (with its implementation and proxy), `RecognitionService`,
  `RecognizerIntent`, the support and model download classes and their binder interfaces, over
  `a2w.RecognitionManager` (SpeechRecognitionManagerServiceImpl's part for the app): a session binds the recognizer
  named (the app's RecognitionService, as the system binds it) and unbinds it when the recognizer is destroyed. The
  system's recognizer, used when none is chosen in Settings, is the browser's (`a2w.WebSpeech`, the Web Speech API's
  SpeechRecognition where the browser has one): language, partial and maximum results from the intent; audio and
  speech start and end, interim and final results (with confidences) and errors (as SpeechRecognizer's) back; no
  RMS levels or audio buffers. There is no on-device recognizer. `PermissionChecker` checks the app's permissions
  for data delivery (RECORD_AUDIO for recognizers), and a context's `getAttributionSource()` is the app's.
* `AltitudeConverter` is AOSP's with its geoid model: the map parameters and S2 tiles of AOSP's assets are generated
  into `a2w.GeoidData` (`tools/geoiddata.py`) and read by AOSP's `GeoidMap` through a small protobuf reader
  (`nano.ProtoReader`, in place of the generated nano protos). `FaceDetector` asks the Shape Detection API's
  `FaceDetector` (`hw.js detectFaces`) for the faces in the bitmap's pixels, waiting for its promise (`@Async`); the
  midpoint is between the eyes it marks (the box's center without them).
* Location odds: AOSP's `Address`, `GpsStatus` and `GpsSatellite` (from GNSS statuses), `SettingInjectorService`;
  `Geocoder` as without a geocode provider (`isPresent()` false; the location service answers an error with no
  message: an empty list, the listener's `onError(null)`), after the requests' argument checks. `getGpsStatus` is
  refused for apps targeting S and later and otherwise empty (no GNSS status), `getGnssCapabilities` has none.
* Health stats: AOSP's `HealthStats`, its writer and parceler, `TimerStat` and the key classes (their annotated
  constants listed in `HealthKeys`, which reads them by reflection on a device); `SystemHealthManager` snapshots the
  app's uid as BatteryStatsService would: its battery realtime and uptime since it started, CPU time, its process
  and package (another uid needs BATTERY_STATS and has nothing). The removed web cache, plugin and URL intercept
  classes (`android.webkit`) are AOSP's do-nothing versions; `InputTransferToken` and
  `TrustedPresentationThresholds` are AOSP's (the token's native object a binder).
* The android.test libraries: AOSP's test-mock (`MockContext`, `MockPackageManager` and the rest, without the hidden
  members the runtime's bases lack), test-runner (`InstrumentationTestRunner`, `IsolatedContext`,
  `ProviderTestCase(2)`, `RenamingDelegatingContext`) and suite builder classes. A `MockContentResolver`'s providers
  are what the runtime's resolver looks up (the resolver's lookup is overridable, in place of IContentProvider);
  reflection goes through the runtime's (`a2w.jdk.Compat`), and class scanning lists the app's registered classes
  (the app's own code path when no runner set the apk paths). `junit.textui.ResultPrinter` is the runtime's.
* Network service discovery: the Connectivity module's `NsdManager`, `NsdServiceInfo`, discovery and advertising
  requests (with its utilities), over `a2w.NsdService`. A page can't send or hear multicast DNS, so the network is
  this device alone: what the app registers (a taken name gets " (2)", " (3)"...) is found by its discoveries of the
  type and subtype, lost when unregistered, and resolves to the loopback address (or its own host) with its port and
  TXT attributes; info callbacks hear the same. Registrations of a host alone, or of a name reserved with a key,
  succeed and aren't found. Offload engines are accepted and never asked.
* `SQLiteQueryBuilder` is AOSP's (strict columns and grammar, with its tokenizer; projection greylists), and
  `SQLiteDatabase.validateSql` compiles the statement, so strict mode's check of the unwrapped selection throws for
  SQL that doesn't compile. View inspection: AOSP's `IntFlagMapping`, mapper and reader exceptions, `WindowInspector`
  (the runtime's root views) and `StaticInspectionCompanionProvider`, whose `Class$InspectionCompanion` lookups the
  linker registers for reflection.
* Companion devices: AOSP's requests, filters, associations, `CompanionDeviceService`; the manager is the runtime's
  over `a2w.CompanionService`, the associations kept with the device's system data. `associate` hands the app the
  CompanionDeviceManager activity to start (`onAssociationPending`); a self-managed request gets the confirmation
  dialog (approved: an association, the callback and the activity result with it; rejected: "user_rejected"), a
  request for a device has no Bluetooth or Wi-Fi to find one with and looks until it times out ("discovery_timeout",
  20 s) or is canceled (the cancellation intent, back). Permission sync consent has its dialog; a data transfer has
  no device at the other end and fails with a `CompanionException`. Notification access goes to Settings' screen
  (an association first), presence observation of an address the app isn't associated with throws as on a device.
* `android.preference` is AOSP's (headers in one or two panes, fragments, `PreferenceScreen` dialogs, dependencies,
  the dialog preferences), with AOSP's Material preference layouts and styles among the platform's resources
  (`runtime/res/values/styles_preference.xml`; every theme names them, and two panes from sw720dp) and its inflater
  making items through the runtime's reflection. `RingtonePreference`'s `ACTION_RINGTONE_PICKER` goes to the sound
  picker (`a2w.RingtonePicker`: the default sound, silence and the type's sounds from `RingtoneManager`) when the app
  has none of its own. Windows have insets controllers (`a2w.InsetsController`): the page shows no system bars, so
  only the input method answers show and hide. List items carry AOSP's item accessibility delegate (their nodes click
  and select the item), and a view's `AccessibilityDelegate` defaults to the view's own handling, as AOSP's does.
* Content capture and translation, on a device without their services: AOSP's content capture data classes,
  sessions and view nodes, with the runtime's `ContentCaptureManager` (the platform hands out none, as
  SystemServiceRegistry does without a service; one made reports capture disabled and fails data sharing) and a main
  session that is disabled from the start. AOSP's translation classes (`TranslationManager`, `Translator`,
  `UiTranslationManager`, the requests and responses) over `a2w.TranslationService`, which answers as the platform's
  service does with no translation service set: no capabilities, no translators, no settings activity; UI
  translation state changes reach the registered state callbacks.
* Blobs: AOSP's `BlobStoreManager`, `BlobHandle`, `BlobInfo` and `LeaseInfo` over `a2w.BlobStoreService`, which
  keeps sessions and committed blobs, as the platform does, in the system's data (/data/system/blobstore): a
  session's data is checked against its handle's SHA-256 digest on commit (COMMIT_RESULT_ERROR otherwise), a blob
  is readable by its committers, the packages they allowed, everyone when public, and leases count against the app's
  quota (the larger of 300 MB and 1% of the volume). Blobs and leases past their expiry go at the next request.
* Backup: AOSP's `android.app.backup` (agents, helpers, `BackupManager`, restore sessions), with its natives in Java
  (`a2w.BackupNatives`: the key/value data stream, the dispatcher's chunk headers in the state file, the file
  helpers' snapshots and file records, full backup's tar entries in the chunked stream), over
  `a2w.BackupManagerService` with the debug local transport (com.android.localtransport/.LocalTransport). The service
  makes the app's agent (android:backupAgent, or `FullBackupAgent` for Auto Backup) on the main thread for each
  operation and runs it on its own thread: a key/value backup gives the agent its old and new state files
  (/data/backup) and keeps each key as a file (/data/cache/backup/1/_delta), a full backup (no agent, or
  android:fullBackupOnly) measures, then writes the tar of the files the rules allow (_full); restore hands the keys
  back through `onRestore` and a full backup's files through `onRestoreFile`, then `onRestoreFinished`, and live
  `SharedPreferences` reload. Preferences live in the page's store, so they are written out as the platform's
  shared_prefs/NAME.xml for a backup and read back from it after a restore. Backup is off until enabled, as on an
  emulator; `dataChanged` queues the app for a pass four hours later or `backupNow`, and `bmgr` (enable, backupnow,
  restore, list, wipe, fullbackup...) drives it from a test's shell. adb backup/restore read and write the
  "ANDROID BACKUP" stream (unencrypted). App data is not wiped before a full restore, and restore at install does not
  happen (the page has no install step).
* A stream on a descriptor that is one of `android.system.Os`'s open files (`new FileInputStream(fd)`,
  `new FileOutputStream(fd)`) reads and writes at the descriptor's offset, moving it, as on a device.
* The legacy DRM framework (`android.drm`, AOSP's classes): its natives answer as the platform's client does without
  a DRM service (NoOpDrmManagerClientImpl), so there are no plugins: nothing is handled, rights calls fail, and
  processing or acquiring reports the failure events. Media metrics (AOSP's sessions, events and
  `MediaMetricsManager`) go to `a2w.MediaMetricsService`, which makes session ids as AOSP does and keeps the reports.
* `HardwareRenderer` draws its content RenderNode on a Surface's canvas per frame request (opaque or cleared), with
  the commit callback after the frame; `HardwareBufferRenderer` (AOSP's, its natives in Java) draws into the
  buffer's pixels through the buffer transform. `Gainmap` is AOSP's with its SkGainmapInfo kept in Java (Skia's
  defaults); gain maps are carried by bitmaps but not applied when drawing (the page shows SDR).
* App widgets: AOSP's `AppWidgetManager` (without the remote adapter conversion, off in Android 15),
  `AppWidgetHost`, `AppWidgetProvider`, `AppWidgetProviderInfo` and their binder interfaces, over
  `a2w.AppWidgetService` (AppWidgetServiceImpl's part for the app): the providers are the app's receivers with
  `android.appwidget.provider` metadata, parsed as AOSP parses it; hosts allocate widget ids and bind them once the
  user allowed the host in the bind dialog (ACTION_APPWIDGET_BIND, with "always allow": BIND_APPWIDGET is a system
  permission); providers hear ENABLED, UPDATE (and their periodic updates while the app runs), OPTIONS_CHANGED,
  DELETED and DISABLED; views go to listening hosts or wait until they listen (partial updates merge), and generated
  previews are kept per category. Hosts, widgets, options and the grants are kept in the system's user data.
  `AppWidgetHostView` is written for the runtime's RemoteViews: the views applied (reapplied for the same layout),
  the initial layout until the first update, an error view, AOSP's padding, size options and saved state. No
  launcher pins widgets. The app widgets feature is declared.
* Notification listeners: AOSP's `NotificationListenerService` (with its `Ranking` and `RankingMap`),
  `ConditionProviderService` and `Condition`; their binder interfaces are AIDL's, and `ServiceManager` gives them
  `a2w.NotificationListeners` for the notification service (the INotificationManager methods they call). The app's
  listeners that the user turned on in Settings' notification access screens (dialogs, as for accessibility services;
  the setting is `enabled_notification_listeners`) are bound at the app's start, unless they don't bind by default,
  and hear what `NotificationManager` posts and removes (with the reason) with a ranking (importance, then the newest
  first). They read, cancel (not ongoing ones; "all" only the clearable) and snooze the notifications, request hints
  and set do not disturb's interruption filter, which `getCurrentInterruptionFilter` reports. Channels of other
  apps need a companion device, which no app has here; condition providers need notification policy access.
* Device admin data: AOSP's `DeviceAdminInfo` (the receiver's `android.app.device_admin` metadata, with the policy
  labels from AOSP's strings), `SystemUpdatePolicy` and `FreezePeriod`, `SystemUpdateInfo`, the network log's
  `DnsEvent` and `ConnectEvent`, `SecurityLog` with its tags (generated from `SecurityLogTags.logtags`) and events
  over the logger's bytes, `TargetUser`, `UnsafeStateException` and `PreferentialNetworkServiceConfig`. The security
  log buffer is kept in process and written only while its property enables logging, which no device owner can do
  here. `DevicePolicyManager.getResources` answers from `a2w.DevicePolicyResourceStore` (DevicePolicyManagerService's
  resources): updated drawables by id and source or style, and strings, for the process's life, else the defaults.
* Health Connect: the HealthFitness module's framework classes (records, units, requests and responses, the
  internal records and their parcels, `HealthConnectManager`), with `a2w.HealthConnectService` in place of the
  system service and its SQLite tables. Records are kept by UUID (a client record id gives the same name-based UUID
  to each version, and an older version doesn't replace a newer one), in the system's user data
  (`/data/system_ce/0/healthconnect`, the internal records' parcels). Reads go by ids or by type, time, data origin
  and order with AOSP's page tokens; writing a type takes its write permission, reading others' data its read
  permission (an app reads its own without), and aggregating the read permission. `a2w.HealthAggregator` computes the
  aggregations AOSP does in SQL: totals of interval records prorated by their overlap with the window, samples and
  instants by their time, sleep without its awake stages, exercise without pauses and rests, basal calories from the
  basal metabolic rate held until the next record; there is no deduplication by data origin priority. Change logs,
  activity dates, priorities, retention and access logs are kept with the records. Record types come from
  `RecordMapper`, not the classes' `@Identifier` annotations, and records are made without reflection. Personal
  health records (medical resources) came after Android 15: their calls fail as unsupported.
* Wi-Fi: the Wi-Fi module's framework classes (configurations, suggestions, specifiers, scan results, SSIDs,
  enterprise and Passpoint configurations with their OMA-DM parser, Aware, P2P and RTT with their managers).
  `WifiManager` is the runtime's (the page's connection as an unnamed network); there is no Wi-Fi Aware, Direct
  or RTT hardware, so their services are absent (`getSystemService` returns null), as on a device without them.
* Network: `java.net.URL` (http, https) and Apache HTTP client requests go through XMLHttpRequest; requests the
  browser refuses (no network, DNS, CORS) throw `IOException`. The client's `DefaultRequestDirector` executes through
  it; its protected route, tunnel, redirect and authentication steps are AOSP's (external/apache-http), for subclasses
  that call them. The thread-safe connection manager's package (`impl.conn.tsccm`: `ConnPoolByRoute`, its route pools,
  waiting threads and entries, `ThreadSafeClientConnManager`) is AOSP's as a whole, so that its locks and conditions
  stay on the framework's side of the linker's JDK renames (the bundled 4.0.1 client's copy lacks Android's
  `maxTotalConnections`); recycled sockets are not tagged for `TrafficStats`. With a ResponseCache installed, `XhrConnection` does
  what OkHttp's CacheStrategy does for a GET: a fresh stored response (max-age, Expires, the Last-Modified heuristic,
  the Vary headers matched) is served, a stale one is revalidated with If-None-Match or If-Modified-Since (a 304
  serves and refreshes it), only-if-cached without one answers 504, cacheable responses are stored, and unsafe
  methods drop the URL's entry; `HttpResponseCache` keeps entries as files (metadata and body) and evicts the least
  recently used. The network security config is AOSP's `android.security.net.config`, installed by
  `ActivityThread.main` as handleBindApplication does: the AndroidNSSP provider (first) gives the default
  TrustManagerFactory's RootTrustManager, which picks the domain's config and checks pins after Conscrypt's
  `TrustManagerImpl` (moved to `com.android.org.conscrypt` with its TrustedCertificateIndex and store, which the
  config's adapter extends); `libcore.net.NetworkSecurityPolicy` answers NetworkSecurityPolicy's cleartext questions.
  The system and user CA directories are empty on the page.
  `HttpEngine.Builder.build()` gives `PageHttpEngine`: Cronet's request and stream state machines over the same
  connections (its executor checks, callbacks posted to the app's executor, a callback's exception reported to
  `onFailed`, uploads read through the provider's executor). The browser follows redirects itself, so a redirect is
  reported with the final URL (XMLHttpRequest's `responseURL`) once the response has come; a `BidirectionalStream` is
  half-duplex: its body goes with the request after the last write is flushed, then the response is read.
* Audio and media: `AudioManager` keeps volumes per stream (in preferences) and sets the page's output gain from the
  music stream through the platform's volume curve; audio focus is a stack of requests as in `MediaFocusControl`.
  `MediaPlayer` plays through a hidden `<video>` element (bytes as a blob URL, http and data URLs directly) and
  copies frames into its surface's canvas once per display frame. `VideoView` follows AOSP's state machine over it
  (fitting the video's aspect ratio, audio focus, the error dialog), with `MediaController` as a popup panel.
  `AudioTrack` queues 16-bit chunks as Web Audio buffer sources scheduled back to back (timed on the page's clock
  while audio cannot play): a chunk records how many of the track's frames it stands for, so the head position is
  the frames presented, and a queue that runs dry while playing counts an underrun. A stream starts once its start
  threshold is queued; a track that is not playing takes only what fits its buffer, and pausing keeps what was not
  presented for `play()`. Speed over pitch is time-stretched in Java (`a2w.TimeStretch`, Sonic's pitch-period
  method) and the playback rate and pitch resample on the page; a static buffer plays as one source looping
  between the loop points. Position notifications are polled on the listener's looper. Volume shapers
  (`VolumeShaper.Engine`, behind the hidden `PlayerBase` of tracks and players) evaluate their curves in Java and set
  the player's volume each frame while a curve moves. `AudioRecord` reads the microphone (getUserMedia, resampled to
  the record's rate) and `MediaRecorder` encodes it with the browser's `MediaRecorder`. Video is a page canvas of the
  video size the browser records (`captureStream`): a camera's frames are drawn into it as they come (the legacy
  camera the app unlocked and gave to `setCamera`, else the first camera, a camera client of the recorder's own), or
  the recorder's surface (`getSurface`, or a persistent input surface) posts what is drawn into it there, as a camera2
  session's frames are. MPEG-4 with H.264/AAC where the browser records it, else WebM with VP8/Opus.
  `getMaxAmplitude` is the peak since its last call (an analyser of the microphone read every 20 ms).
* Media sessions: `MediaSession`, `MediaController`, `MediaBrowser`, `MediaBrowserService` and their data classes are
  AOSP's. Their hidden AIDL interfaces (`ISession`, `ISessionController`, `ISessionCallback`,
  `ISessionControllerCallback`, `IMediaBrowserService`, `IMediaBrowserServiceCallbacks`) are local binders, and
  `MediaSessionRecord` does system_server's part in the app's process: it keeps what a session publishes, hands
  controllers' commands to the session's callback stub and tells controller callbacks of changes. `a2w.MediaSessions`
  picks the media key session (active and playing, else most recently made active) as MediaSessionService does: it
  gets the media keys no window handled, and is mirrored to `navigator.mediaSession` (metadata, artwork, state,
  position), whose actions arrive as media buttons (seeking as a transport control). Listing other sessions needs
  MEDIA_CONTENT_CONTROL, so `getActiveSessions` throws SecurityException as for any app.
* MIDI: `android.media.midi` is AOSP's, with `a2w.MidiService` doing MidiService's part in the app's process: it
  reads the app's `MidiDeviceService` meta-data and `MidiUmpDeviceService` property (`<property>` elements reach the
  runtime from `build_res.py` for `PackageManager.getProperty`) into virtual devices, binds a device's service while
  a client has it open and unbinds it (the server's `onClose`) when the last one closes, and keeps device status for
  the callbacks. AOSP passes a port to its client as one end of a SOCK_SEQPACKET socket pair read by the port's
  thread; here it is a `MidiLink`, a queue of packets with the same end-of-stream and broken-pipe behaviour, so
  `MidiDeviceServer`, `MidiInputPort`, `MidiOutputPort` and `MidiDevice.connectPorts` keep AOSP's structure.
  `a2w.WebMidi` registers the page's Web MIDI ports with `MidiManager.createDeviceServer`, one USB device per
  manufacturer and name; timestamps are mapped between `System.nanoTime` and the page's clock.
* Audio effects: `android.media.audiofx` is AOSP's, with its natives in `EffectEngine` (hidden), which does
  AudioFlinger's and the effect libraries' parts in the app's process: the descriptors of the platform's software
  effects (the NXP bundle's equalizer, bass boost, virtualizer and reverbs, AOSP's loudness enhancer, dynamics
  processing and visualizer; echo cancellation, gain control and noise suppression where the browser has them), one
  instance per session and effect shared by its handles (the highest priority controls it, the others get control,
  enable and parameter change events), and each library's parameters with its size checks, defaults, presets and
  rounding. The sound goes through Web Audio nodes (`a2w.AudioFx`, `HW.audio.fx*`): a session's insert effects sit
  between its tracks and players and the output (session 0's on the output mix itself), an auxiliary effect gets the
  sends of the tracks and players attached to it. The equalizer is five peaking filters, the bass boost a low shelf, the
  virtualizer mid/side widening (only when forced to headphones, as the page's output device is not known), the
  loudness enhancer a gain and limiter, the reverbs a convolution with a generated impulse, dynamics processing filters
  and compressors (channel 0's settings), the visualizer an analyser whose samples are scaled and run through the
  library's fixed point FFT (`FixedFft`, ported from audio_utils). A `MediaPlayer` joins the graph only when it needs
  to (effects on its session or the output mix, or a send), and only for same-origin and blob media: other origins would
  play silence through a media element source. Pre-processing effects apply the browser's echoCancellation,
  autoGainControl and noiseSuppression constraints to the recording session's microphone stream.
* Media files: `a2w.media` reads whole files and demuxes them as the platform's extractors do (written again from the
  formats' specifications, checked against frameworks/av's extractors): MP4/3GP/MOV (sample tables, fragments, edit
  list shifts, Common Encryption's per-sample details, iTunes/3GPP/QuickTime metadata), Matroska/WebM (lacing,
  unknown-size clusters, tags, cover attachments), MP3 (Xing/Info and LAME tags, ID3v2/v1), ADTS, AMR, WAV, Ogg
  Vorbis and Opus (packet times from granule positions and the packets' own durations; Vorbis block sizes from the
  setup header's modes, read back from its end), and FLAC, which the platform hands on decoded: `FlacDecoder` decodes
  it to 16-bit PCM (bit-exact with FFmpeg's). Track formats carry the platform's keys (csd buffers with start codes,
  OpusHead plus codec delay and pre-roll, the Vorbis headers), samples are handed on as the platform's (Annex B,
  ADTS frames without headers, 16-bit PCM, Vorbis packets followed by the page sample count). `MediaExtractor` hands
  out the selected tracks' samples earliest first; `MediaMuxer` keeps the samples until `stop()` and writes MPEG-4/3GPP
  (avcC/hvcC from the parameter sets, composition offsets and an edit list for B-frames, orientation matrix, ©xyz
  location), WebM (clusters at key frames, cues) or Ogg Opus. `MediaMetadataRetriever` is AOSP's Java with its
  natives over the demuxers; its frames come from a video element that is seeked and drawn into a canvas
  (`a2w.media.Frames`, `HW.media`). `ThumbnailUtils` and `MediaFile` are AOSP's.
* Media codecs: `MediaCodecInfo`, `MediaCodecList` and `MediaCodec` are AOSP's Java; `MediaCodecList`'s natives list
  the platform's software codecs (media_codecs_sw.xml's names, aliases and limits) that something here runs, and
  `MediaCodec`'s natives are `MediaCodecCore` (JMediaCodec's and MediaCodec.cpp's part): the states, input and output
  buffer slots (MediaImage2 layouts for raw video, so `getInputImage`/`getOutputImage` work), synchronous dequeues
  with their timeouts, asynchronous mode's callbacks from a thread that hands out free inputs and outputs, output
  surfaces (a frame drawn into the surface on release, frame-rendered events), input surfaces (`Surface` gets a
  consumer: each posted canvas is a frame) and persistent ones, the block model, decryption of secure buffers
  (`a2w.media.Cenc`, once MediaCrypto has keys). Threads only switch while one waits, so every wait (for the page's
  codec, for a slot the client gives back) waits on the core or on the page. The engines: PCM, G.711 and FLAC
  (`FlacDecoder`, `FlacEncoder`) in Java; the others through the browser's WebCodecs (`BrowserEngine`, `HW.codec`),
  asked once which codecs it runs: Annex B with the parameter sets on key frames (key frames are found in the
  bitstream, as apps rarely flag them), Vorbis packets without the page sample count, frames copied out as I420 or
  NV12 (or kept for a surface), PCM interleaved as 16-bit or float; encoders' parameter sets or descriptions become
  the codec-config buffer and the output format's csd, key frames follow KEY_I_FRAME_INTERVAL and sync requests.
* DRM: `MediaDrm` is AOSP's Java over ClearKey (`a2w.media.ClearKey`, the platform's ClearKey plugin written again):
  sessions, key requests as the JSON license request (key ids from a version 1 cenc PSSH or a WebM key id), JWK key
  responses, offline licenses and key set ids kept under the app's files, secure stops, the play policy and the
  plugin's properties; other schemes are unsupported. `MediaCrypto` on a ClearKey session gives `a2w.media.Cenc` the
  session's keys, so `queueSecureInputBuffer` decrypts cenc and cbcs samples (and their subsamples) before decoding.
  No conditional access plugin is installed: `MediaCas` and `MediaDescrambler` say so as the platform does.
* Players: `PlayerBase` keeps the process's players as AudioService's playback monitor does (`MediaPlayer`, `AudioTrack`
  and `SoundPool` register; starts, pauses, stops and releases change their state), so
  `getActivePlaybackConfigurations` lists the active ones anonymized as an app gets them, the playback callbacks hear of
  changes and a `LoudnessCodecController` updates its AAC decoders (the speaker's small-range DRC settings,
  LoudnessCodecHelper's) while a player of its session plays. `ToneGenerator` is AOSP's Java over ToneGenerator.cpp
  written again: its tone tables (DTMF, the supervisory tones of the regions, CDMA tones) with their segments, loops and
  repeats, the regions' mapping from the network's country, its fixed-point sine generators, written by a thread into a
  streaming `AudioTrack`. `SoundPool` has the platform's stream limit and priorities, rates and loops of playing streams;
  `MediaActionSound` loads generated camera sounds; `AsyncPlayer` and `MediaScannerConnection` are AOSP's.
  `MediaPlayer` reads SubRip timed text sources and sends the selected track's cues (then null) as playback reaches them.
* `MediaSync` is AOSP's Java over MediaSync.cpp written again: the media clock (MediaClock's anchor, rate and maximum)
  follows the audio queued and played (the track's timestamp), or the frames shown without audio; frames posted to its
  input surface wait their clock time on a thread of its own and are drawn to the output surface (late ones dropped
  while audio leads). Frames carry timestamps through surfaces: a codec's presentation or render time, MediaSync's
  display time, an `ImageWriter` image's, so readers, textures and encoders get them.
* `MediaParser` hands the runtime's demuxers' output to its consumer as the platform's parsers do (track count, track
  data with DRM init data, the seek map of the primary track's sync samples, then a sample per advance in file order,
  readable in pieces, with crypto info); the input is read through first, sniffed from its start against the parser
  pool. FLAC is handed on as frames. Transport and program streams, FLV, AC-3 and AC-4 are not parsed.
* Media routing: `MediaRouter` is AOSP's with the services it talks to standing in locally (the audio service is
  `AudioManager`, whose volume changes it hears as AudioService's broadcast; no headset, Bluetooth audio or wifi
  displays; no other app's routes), so its system category, default route ("Phone"), user routes, groups, selection and
  volume callbacks work as on a device. `MediaRouter2`, `MediaRoute2Info`, `RoutingSessionInfo`, the discovery and
  listing preferences and `MediaRoute2ProviderService` are AOSP's; `a2w.MediaRouterService` is the media router
  service's MediaRouter2 side for one process: the system provider's route (the speaker, seen by an app as the default
  route) and session, and the app's own route provider services, bound while routers ask for features, whose routes and
  sessions reach the routers with provider ids, as MediaRouter2ServiceImpl does. Proxy routers need privileged routing
  permissions an app here never holds. `DisplayManager` lists the page's screen and the app's virtual displays and
  tells its listeners when they are added, change or go.
* Virtual displays (`a2w.Displays`, the display manager service's and its virtual display adapter's part): the flags
  are settled as DisplayManagerService does (public implies mirroring; mirroring needs a media projection; secure,
  trusted and own-group displays need permissions an app lacks), and a virtual display is a `Display` of its own
  (private unless public, presentation if asked, its size and density, on while it has a surface). Windows go on a
  display through a display context (`createDisplayContext`, `createWindowContext`; `a2w.DisplayContext`, whose window
  manager adds to that display): they lay out at the display's size, take no input or focus, and are drawn into its
  surface each frame the screen is drawn, scaled to fit; a mirroring display without windows shows the screen. Resizes
  lay its windows out again; releasing it removes its windows (a presentation hears onDisplayRemoved and is
  cancelled). `Presentation` is AOSP's (a fullscreen theme without a dialog wrapper; refused on the screen).
* Media projection (`a2w.MediaProjectionService`, MediaProjectionManagerService's rules): the screen capture intent
  names the system UI's permission activity, which the runtime answers with a consent dialog over the app's windows
  (the app's PROJECT_MEDIA op allowed grants at once) and a projection token. A token starts once, needs a running
  foreground service of type mediaProjection for apps targeting Android 10 or above, makes one virtual display
  (re-use and tokens unused for five minutes are refused for apps targeting Android 14), and a new projection stops
  the current one; its displays mirror the screen and stop with it. `MediaProjection` is AOSP's.
* Playback capture: tracks, players and sound pool streams carry their usage and capture policy (their attributes'
  and the app's, the stricter) on the page; an `AudioRecord` built with an `AudioPlaybackCaptureConfiguration` (the
  remote submix source, its projection current) records a bus that the app's sources feed while the configuration
  admits them: media, game and unknown usages only, policies that allow apps, the configuration's usage rules, and
  its uid rules (the app's own uid or nothing). The projection's stop ends its captures.
* UI automation (`UiAutomation`, `Instrumentation.getUiAutomation`): the app's windows and node trees through the
  app's direct accessibility connection, input injected in screen coordinates, global back and home, screenshots of
  the composited screen, the accessibility events the app's views send (views send them up their windows while a
  listener or a wait turns accessibility on), runtime permissions revoked and granted, the shell's identity, monkey
  mode, and `a2w.Shell` for a test's shell commands (echo, getprop, settings, appops, pm grant/revoke, bmgr, input, wm, id).
* Media sessions 2: `MediaSession2` and `MediaController2` connect in the process (the session's callback allows or
  rejects a controller; commands go both ways with results, cancelled ones are skipped; playback activity reaches the
  controllers); a `MediaSession2Service` token binds the service and connects to the session it gives, and a playing
  session puts the service in the foreground with its notification. `MediaCommunicationManager` and
  `MediaSessionManager` list the open sessions' tokens. `RemoteControlClient`, `RemoteController` and
  `MediaMetadataEditor` are AOSP's, over MediaSessionLegacyHelper's media sessions.
* Image readers and writers: an `ImageReader`'s surface has a consumer, so a canvas posted to it, a decoder's frames
  or an `ImageWriter`'s image become images in the reader's format (RGBA/RGBX/RGB/565 and YUV_420_888/YV12/NV21/Y8
  converted with BT.601, JPEG encoded) queued up to maxImages, with its listener on the given handler; `ImageWriter`
  hands out images of its own format and queues them to a reader directly or draws them into any other surface.
* Cameras (camera2): `CameraMetadata`, the characteristics, requests and results, their keys and the `params` classes
  are AOSP's over a map-based `CameraMetadataNative` (tags by key name; vendor tags none). `HW.camera` in `hw.js` lists
  the browser's video inputs (with their facing, largest size, torch and zoom when the browser says) and opens one with
  `getUserMedia`, waking a waiter at each video frame. `A2wCameras` makes each a LIMITED, backward-compatible camera
  (no manual sensor, RAW, reprocessing, high speed, extensions or physical cameras): the standard sizes up to its
  largest for JPEG, YUV_420_888 and the private format at 30 fps, AE on, AWB auto, no AF; the sensor orientation
  follows the screen (90 back, 270 front in landscape). `openCamera` needs the app's CAMERA permission and makes the
  camera's app op active while it is open; a second open of the same camera disconnects the first. A device's thread
  takes one request a frame from its session (single captures and bursts ahead of the repeating request), draws the
  frame into each target surface cropped to the surface's aspect (and the zoom ratio's crop), stamped with the frame's
  timestamp, then calls onCaptureStarted, onCaptureCompleted with the request's settings and the frame's results,
  and the sequence's end; the session is ready when nothing is queued or repeating. Outputs are checked against the
  stream configurations (at most four). A camera with a torch takes FLASH_MODE_TORCH in requests, and `setTorchMode`
  holds a stream of its own with the torch on while the app does not have the camera open.
* The legacy camera: `android.hardware.Camera` is AOSP's; its native side (`A2wLegacyCamera`, the JNI context with
  the camera service's API 1 client) opens the browser camera with the Camera object (CAMERA permission; a camera
  in use, by either API, cannot be opened again; a camera2 open evicts it with CAMERA_ERROR_EVICTED). Its parameters
  are those Camera2Client's Parameters derive from the characteristics (preview sizes up to 1080p, NV21 and YV12,
  15-30 fps, JPEG pictures at the camera's sizes, fixed focus, zoom ratios when the camera zooms, no face detection)
  and are checked as it checks them. The camera's thread draws each frame into the preview surface or texture
  (cropped to the preview size's aspect, turned by the display orientation an app computes from the camera's
  orientation, a front camera's mirrored) and hands NV21/YV12 bytes to the preview callback (one-shot, or into the
  app's buffers); a picture is the next frame (shutter with its sound, raw as null, JPEG at the picture size turned by
  the rotation parameter), after which the preview stops; autofocus succeeds at once. `CamcorderProfile`,
  `EncoderProfiles` and `CameraProfile` are AOSP's over media profiles for the page's cameras (H.264/AAC in MPEG-4
  at each standard quality the camera makes; the default JPEG quality levels).
* Small platform services: `ConsumerIrManager` answers as without a consumer IR service (no emitter, no
  frequencies); `StatusBarManager` checks a tile request as StatusBarManagerService does (the app's own package, one
  of its tile services, in the foreground) and then has no status bar to ask; `GameManager` puts games in the standard
  mode; `GrammaticalInflectionManager` puts the requested grammatical gender into the app's configuration (a
  configuration change). `WallpaperInfo` reads a live wallpaper's meta-data (its `<wallpaper>` attributes) as AOSP
  does; `AutomaticZenRule`, `ZenDeviceEffects`, `DataSpace`, `SensorAdditionalInfo` and `SensorDirectChannel` are
  AOSP's. `MediaRouteButton` and `MediaRouteActionProvider` are AOSP's, with the cast indicator drawn by the runtime
  and the route chooser and controller as alert dialogs (`MediaRouteDialogPresenter`).
* App ops: `AppOpsManager` carries the platform's op table (codes, names, permissions, switch ops, default modes),
  generated from AOSP's `AppOpsManager` and the platform manifest's permission protection levels and background
  permissions, and answers as AppOpsService and PermissionPolicyService would for the app's own uid and package: a
  requested runtime permission makes its op ALLOWED, or FOREGROUND where the permission has a background permission the
  app cannot or does not hold (camera, microphone, location without background location), resolved by the page's
  visibility. `SyncNotedAppOp` and `AsyncNotedAppOp` are AOSP's; `LocationManager` notes the location op as it delivers
  a fix, which an `OnOpNotedCallback` gets as an asynchronous note.
* Activity manager: `ActivityManager`'s data classes (`TaskDescription`, `RecentTaskInfo`, `RunningTaskInfo`,
  `RunningAppProcessInfo`, `RunningServiceInfo`, `MemoryInfo`, `ProcessErrorStateInfo`), `ApplicationStartInfo` and
  `ApplicationExitInfo` are AOSP's; `TaskInfo` and the manager's methods are written for the page. The activity stack is
  one task whose description is merged from the top activity down, as Task.updateTaskDescription does; the page is one
  foreground process. `a2w.Processes` gives each page load a pid, kept in the app's preferences, and records the load
  as ActivityManagerService's process lists would: a start record (cold, from the launcher) gains its fork, bind,
  application-created and first-frame timestamps as they happen and notifies completion listeners after the first
  frame; at the next load the previous load becomes an exit record (`Process.killProcess` → signaled, `System.exit` →
  exit self, all activities finished → other, an ANR the app reports → ANR with its trace, else the page was closed or
  reloaded: user requested), with its state summary, the last 16 kept. `Service.startForeground` posts its notification
  and checks the permission and the manifest's foreground service types. Hiding the page trims the activities,
  services, providers and application with `TRIM_MEMORY_UI_HIDDEN`, which `getMyMemoryState` then reports.
* Starts and configuration: `a2w.Components` makes the application and components through the manifest's
  `AppComponentFactory` (LoadedApk's; the default `Application` too), whose class the converter roots. Starts carry
  `ActivityOptions` (AOSP's Bundle keys over a ported `ComponentOptions`); ActivityTaskSupervisor's checks refuse other
  displays and lock task mode, and an `AppTimeTracker` per usage time report follows the launched activity and those it
  starts until an activity outside them is resumed or the page is hidden. `Instrumentation`'s monitors see every start
  first (a blocking one answers it) and every activity made (prePerformCreate), and `startActivitySync` waits for its
  activity off the main thread. Activities know their caller: the page launches the first one as a launcher of another
  uid would (no `getLaunchedFromPackage`, no referrer), the app the others. `a2w.AppSettings` keeps the app's locales and
  night mode in localStorage under the package name, so hw.js picks the resource locale before the app starts; a change
  goes through `ActivityThread.configurationChanged`: the shared `Resources` configuration, the application, services
  and providers, then each visible activity (onConfigurationChanged with its views when its android:configChanges
  covers the change, else recreated); a stopped one is brought up to date when it restarts, as
  ActivityRecord.ensureActivityConfiguration does.
* Accounts: `android.accounts` is AOSP's; `a2w.Accounts` is AccountManagerService in the app's process (the hidden
  `IAccountManager` and the authenticator interfaces are local binders). It finds the app's authenticators (services
  for android.accounts.AccountAuthenticator with account-authenticator meta-data), keeps their accounts, passwords, user
  data, auth tokens, visibility and previous names in the page's storage, and applies the service's checks for an app
  that is these accounts' authenticator (another type has no authenticator, so adding or reading its accounts throws
  SecurityException). Requests that need the authenticator are the service's sessions: they bind its service, call its
  `IAccountAuthenticator`, cache the tokens it returns and keep the session open while an activity it returned answers
  through its `AccountAuthenticatorResponse`; the session bundles of startAddAccountSession stay in the service behind
  a handle. Account changes are broadcast as the service does. The platform's account choosers (`newChooseAccountIntent`,
  and the picker for several matching accounts) are list dialogs over the app's activity.
* Sync: `a2w.Syncs` is SyncManager and SyncStorageEngine in the app's process. It finds the app's sync adapters
  (services for android.content.SyncAdapter with sync-adapter meta-data), keeps each account and authority's syncable
  state, automatic sync and periodic syncs (at least 15 minutes) and the master switch in the page's storage, and runs
  syncs as the service schedules them: an unknown syncable state gets an initialization sync first, a manual request
  ignores the settings, others need the master switch and automatic sync, and `notifyChange` with syncToNetwork asks
  for an upload sync. A sync binds the adapter's service and starts through its `ISyncAdapter` (the port of
  `AbstractThreadedSyncAdapter` takes the runtime as its system caller), one at a time per adapter unless it allows
  parallel syncs; its `ISyncContext` hears when it finishes. Status observers hear of settings, pending and active
  changes.
* Shortcuts: `ShortcutInfo` is AOSP's; `ShortcutManager` reads the manifest's shortcuts (the android.app.shortcuts
  meta-data of the launcher activities, as ShortcutParser does) and keeps the dynamic ones, with ShortcutService's checks
  (a main activity, mandatory fields, 15 per activity, manifest ids immutable) and ShortcutPackage's ranking.
* Media store: `MediaStore` is AOSP's (the MediaProvider module's); `a2w.MediaProvider` is MediaProvider in the
  app's process, installed before the app's providers. Its one files table (SQLite, so a page whose app names
  `MediaStore` or `RingtoneManager` gets sql.js) holds the external volume's items and the internal volume's sounds.
  An insert checks the collection's MIME types and top-level directories as MediaProvider does, makes the file under
  the external storage directory with a unique name, and leaves pending items out of queries (like trashed ones)
  unless the query arguments match them; publishing a pending item, or closing a descriptor opened for writing, scans
  the file (size, and an image's dimensions); a new display name or relative path moves the file. Changes advance the
  volume's generation and notify both the volume's and the "external" uris. The internal volume's sounds are WAV
  tones the provider generates; the first time a default sound's setting is read, `RingtoneManager.ensureDefaultRingtones`
  sets the defaults as the system does at a first boot. `a2w.SettingsProvider` answers `content://settings` (rows of
  the settings tables, inserts with Settings' permission checks, the GET_/PUT_ calls) and opens the default sounds'
  uris as the sounds they name.
* Cryptography: `a2w.crypto` holds the primitives (AES with T-tables, DES/DESede, GCM with a 4-bit-table GHASH,
  ChaCha20 and Poly1305, HMAC, CMAC and PBKDF2 over the digests of `a2w.jdk.MessageDigest`, RSA with CRT, the NIST
  prime curves in Jacobian coordinates, a DER reader and writer), checked against the JDK's on the build machine.
  `a2w.crypto.jca.Providers` installs AndroidOpenSSL and BC as `Provider`s whose services make their implementations
  directly (`CipherImpl`, `Impls`, `Keys`), and every engine (`Cipher`, `Mac`, `Signature`, `KeyFactory`, ...) looks
  up implementations through `Security.getProviders()`, so an app's provider (legacy properties or `putService`)
  takes part. `Providers.checkBouncyCastleDeprecation` is Android P's rule: BC named explicitly refuses an algorithm
  Conscrypt also has for an app targeting API 28 or later, and logs a warning below that. `SecureRandom` stays
  TeaVM's; its missing members are `Compat` redirects, `SecureRandom.getInstance` goes through the providers, and
  `new SecureRandom(spi, provider)` is `a2w.jdk.ctor.SecureRandom`; an app class whose constructor passes its own Spi
  to `super` is rebased onto that subclass by the linker (`Link.rebase`). `a2w.crypto.X500Name` parses and prints
  distinguished names as the JDK's X500Name does (keywords, value encodings, RFC 2253/1779 escaping and quoting, the
  canonical form X500Principal compares). `a2w.crypto.jca.X509` decodes certificates, CRLs and paths and reads
  streams one item at a time (DER, PEM, PKCS#7), so `generateCertificate` can be called repeatedly on one stream;
  `X509Certificate`'s own concrete methods decode a subclass's encoding with it. `Pkix` validates paths (RFC 5280's
  basic checks, CRLs found in the CertStores when revocation is enabled) and builds them depth-first; it is
  registered as Android's CertPathProvider, between AndroidOpenSSL and BC. `a2w.crypto.Pbe` derives keys as PKCS #12
  (appendix B) and PKCS #5 v1 do, `PbeImpl` keys the provider's ciphers with them (and PBES2 with PBKDF2), and
  `KeyStores` reads and writes PKCS12 files as Bouncy Castle does (key bags decrypted at load with the store
  password; keys written as 3DES-shrouded bags, certificates RC2-40 encrypted, a SHA-1 MAC; trusted certificates
  also carry the JDK's trusted-usage attribute) and BKS files in BcKeyStoreSpi's format (sealed keys with
  PBEWithSHAAnd3-KeyTripleDES-CBC, an HMAC-SHA1 over the entries; version 1 files with their short MAC key).
  `a2w.crypto.X25519` is RFC 7748's ladder and `a2w.crypto.Hkdf` RFC 5869's HKDF; `HpkeImpl` is Conscrypt's HPKE
  (RFC 9180: DHKEM(X25519, HKDF-SHA256), HKDF-SHA256 and the three AEADs; the base mode only, as on Android) behind
  the "ConscryptHpke" services that `android.crypto.hpke.Hpke` looks up.
  `a2w.crypto.jca.TlsConnection` is TLS 1.2 and 1.3 without I/O, records in and records out (checked against the
  JDK's SSLEngine both ways: every suite, client authentication, HelloRetryRequest, ALPN). `SslEngineImpl` puts it
  behind wrap and unwrap (no delegated tasks; FINISHED is reported by the call after which nothing is left to send);
  `SslSocketImpl` reads whole records from its own loopback connection, or from the socket it is layered on, with a
  lock each for the handshake, reads and writes. `SslParams` is Conscrypt's SSLParametersImpl (TLS 1.3's suites are
  always enabled; SSLv3 is ignored; without trust managers, the default TrustManagerFactory's), `SslCallbacks` takes
  the key and trust managers' choices (the X509Extended overloads with the socket or engine);
  `com.android.org.conscrypt.TrustManagerImpl` is Conscrypt's (a path to a trust anchor, validated by `Pkix`) and
  `KeyManagerImpl` too.
  `a2w.crypto.jca.AndroidKeyStore` is the Android Keystore in the page (a software one: KeyInfo says
  SECURITY_LEVEL_SOFTWARE). Its entries (key material, certificate chain, the authorizations of the
  `KeyGenParameterSpec` or `KeyProtection`) are kept in one file per app under `/data/misc/keystore` in the virtual file
  system. Apps get handles of the hidden `android.security.keystore2.AndroidKeyStore*Key` classes, named by alias and
  without an encoding; generated key pairs get Keystore's self-signed certificate (CN=Fake, a fake signature when
  the key may not sign with a digest). The AndroidKeyStore provider (last) has the KeyStore, the generators and the
  factories that give `KeyInfo`; AndroidKeyStoreBCWorkaround (just before BC) has the ciphers, signatures, MACs and
  ECDH that take the handles, checking the authorizations at init as Keystore does (purposes, block modes, paddings,
  digests, a caller's IV refused for randomized encryption, validity dates, usage counts, the user's authentication:
  within the key's timeout, of its kinds, or for the operation itself, whose handle a `CryptoObject` names and which
  then can't finish until an authentication for it, as KeyMint's KEY_USER_NOT_AUTHENTICATED) and then running the
  providers' own code on the material. The engines reach it by Android's delayed provider selection: an engine made
  without naming a provider picks, at every init, the first provider whose service supports the key (`SupportedKeyClasses`,
  `SupportedKeyFormats`; AndroidOpenSSL's are Conscrypt's), and a `Cipher` moves on to the next one when the
  implementation refuses the key. `WrappedKeyEntry` imports KeyMint's SecureKeyWrapper (an RSA-OAEP wrapped transport
  key, AES-GCM over the key, the description's AuthorizationList; `Der` reads high tag numbers for it).
* Biometrics: `BiometricPrompt`, `PromptInfo`, `CryptoObject`, the content views and `BiometricManager` are AOSP's;
  `a2w.AuthService` is AuthService and BiometricService (with SystemUI's prompt). The browser's user-verifying platform
  authenticator, found when the page loads (`isUserVerifyingPlatformAuthenticatorAvailable`; not where the page's host
  is an IP address, which WebAuthn can't take as a relying party), is a strong biometric sensor with enrollments and
  the screen lock: `GateKeeper` then has a secure user ID, so keys requiring authentication can be made, and the
  keyguard is secure. A verification makes a WebAuthn credential of the page's own the first time (its ID kept in
  localStorage) and asserts it after that, user verification required; the answer counts when the authenticator data
  says the user was verified and the client data has the challenge. The prompt shows the prompt's logo, title,
  subtitle, description and content view (its more-options button dismisses it), with the verification begun at
  once; a refused one is a failed attempt that leaves the prompt with "Try again", the negative button dismisses it
  (the screen lock's prompts have Cancel: the user's cancel), and a `CancellationSignal` or a newer prompt cancels it. A
  success authorizes the `CryptoObject`'s operation and is Keystore's last authentication of its kind (biometric, or
  the screen lock when that alone was allowed). `KeyguardManager.createConfirmDeviceCredentialIntent` is answered by
  the same prompt for the screen lock. Tests run with Chrome's virtual authenticator (`run.mjs --webauthn`, which puts
  the page at localhost).
* Credential Manager: `android.credentials` and `android.service.credentials` are AOSP's (`CredentialManager` without
  the system-only calls); `a2w.CredentialService` is CredentialManagerService with the CredentialSelector app's UI. A
  request goes to the app's providers (services with the `CredentialProviderService` action whose
  android.credentials.provider metadata names the type among their capabilities, bound for the session, a few seconds
  to answer) and to the browser, the system provider: passkeys (androidx.credentials' public key type, whose request
  JSON the browser parses and whose response it gives back as JSON, `toJSON` or the same by hand) and passwords where
  it has `PasswordCredential`. The entries, read from their slices (androidx.credentials' hints, else their texts and
  first action), are offered in a selector that the client starts through a PendingIntent, as from the system service
  (a prepared request keeps its session for `getCredential` with the handle); with only the browser to ask, its own
  UI is the selector. A provider's entry starts its PendingIntent for a result from the activity on top, with the
  request in the fill-in intent; the result's response or exception ends the request, an authentication action's
  begin-response replaces it with the unlocked entries, and anything else returns to the selector. WebAuthn's errors
  become androidx.credentials' types (NotAllowedError the user's cancel, InvalidStateError and SecurityError its DOM
  exception types). The credential description registry stays off, as DeviceConfig leaves it.
* Downloads: `DownloadManager` and the hidden `Downloads` contract are AOSP's; `a2w.DownloadProvider` is the
  DownloadProvider app rewritten for the page, installed with the media store (a page whose app names `DownloadManager`
  gets sql.js too). Its downloads and request_headers tables, column mapping, insert checks (the app's external
  directories, the shared standard directories, legacy storage elsewhere; cache destinations need a signature
  permission), ensureDefaultColumns and the update columns an app may change are DownloadProvider's. Each download runs
  on a thread as DownloadThread does, over `URLConnection` (XMLHttpRequest): the file is named as
  Helpers.generateSaveFile names it (hint, Content-Disposition, Content-Location, URL, extension from the type, `-N`
  for a taken name), HTTP errors end it with their code, a failed connection waits for the page to be online or retries
  with DownloadInfo's back-off (30 s doubling, 5 attempts). A finished download the user sees is scanned into the media
  store's downloads; the app gets ACTION_DOWNLOAD_COMPLETE (explicit, to its package) and, per the request's
  visibility, DownloadNotifier's running and finished notifications, shown through `NotificationManager.showSystem`
  (the system's notifications: not the app's, no channel), whose clicks send ACTION_NOTIFICATION_CLICKED or view the
  file. Rows left running by an earlier load start again the first time the provider is used. The page's address is
  the system property `a2w.page.url`, against which an app (and the test app) can resolve its own server's paths.
* SQLite: sql.js in the page (`HW.sql`); `a2w.Sql` runs a statement with its arguments and returns its rows. A
  `SQLiteRawStatement` is a sql.js statement the app steps: its bindings are applied when it first steps after a reset
  (binding a stepped statement throws SQLITE_MISUSE, as sqlite3_bind_* does), its parameters' count, names and indexes
  are read from the SQL as SQLite numbers them, and the transaction closes it when marked successful or ended, as
  SQLiteSession does. Custom scalar and aggregate functions are sql.js functions of one argument that call the
  operators (an aggregate reduces its values as `Stream.reduce`).
* Files and descriptors: TeaVM's `RandomAccessFile` never wrote back what it buffered, so app code's (and
  `android.system.Os`'s open files) is `a2w.jdk.io.RandomAccessFile`, which writes the file when it closes (and after
  each write in rws/rwd mode). Its `FileChannel`, a `FileInputStream`'s and `FileChannel.open`'s share their position
  with the file; locks are kept per file in the page. `FileChannel.map` copies the region into a heap buffer: the
  linker makes apps' `MappedByteBuffer` a `ByteBuffer` (`Link.PREFERRED_REMAP`; TeaVM's buffers cannot be
  subclassed outside `java.nio`), and `force`, `load` and `isLoaded` are `Compat`'s. A read-write mapping
  (`a2w.jdk.nio.channels.Mappings`, keyed by the backing array, so duplicates and slices share it) is written to the
  file at `force()` and when its channel closes (after that, by reopening the file); a private mapping's changes stay
  in memory, and a mapping past the end of a writable file grows it. `Os` has AF_UNIX socket pairs besides pipes, and FIONREAD.
  `ParcelFileDescriptor` is a stored file (opened through `Os` when its number or offset matters), bytes in the page,
  or an `Os` descriptor (pipes, socket pairs, dup, fromFd, adoptFd); reliable pairs and files opened with a listener
  share a status, so `checkError` and `OnCloseListener` learn how the other side closed. `AssetFileDescriptor` and its
  streams read and write their part of the descriptor and close it when closed.
* `RemoteViews`: a layout id and a list of actions applied after inflation (`apply`) or to inflated views
  (`reapply`). The platform's remotable setters named by string are called directly, other setters through the
  reflection tables, where the linker registers the method names an app passes to `RemoteViews.set*`. Parcels carry
  the object itself (in one process). Clicks send the pending intent (or the collection's template filled in) with
  the view's screen bounds; `RemoteCollectionItems` become an adapter. A collection's `RemoteViewsService` is bound
  like any service of the app: its binder hands the factory to the hidden `RemoteViewsAdapter`, which inflates the
  factory's items (reapplying them to recycled views of the same layout) on the main thread.
* Adapter views: `AdapterView` keeps AOSP's selection sync (the selected row id across data changes, the selection
  listener told after layout); `AbsSpinner`, `Spinner`, `Gallery`, `AdapterViewAnimator` and its subclasses,
  `SlidingDrawer` and `KeyboardView` are AOSP's (the list views are the runtime's own). Where the page's framework
  resources have no widget style, `Spinner` opens as a drop-down over the theme's background and `KeyboardView`
  draws dark keys.
* Animation: `android.animation`, `android.transition` and `PathInterpolator` are AOSP's. Animators run on
  `Choreographer` frames; `PropertyValuesHolder`'s JNI and reflected setters and getters are `a2w.AnimProps` ids: the
  platform's animatable properties of views, drawables and vector drawable parts directly, other methods through the
  reflection tables. `AnimatedVectorDrawable` binds its targets' animators to the groups, paths and root of its own
  (mutated) vector and runs them as one animator set; vector paths keep their parsed path data, which `PathParser`
  morphs command by command, and trims cut the first contour as hwui does. Windows under an opaque fullscreen window
  are not drawn, but their pre-draw listeners and layout transitions run each frame; an invalidation during a frame
  does not hold the message queue past that frame. `ViewGroup` keeps removed or hidden
  children in a transition drawn as disappearing children (`startViewTransition`), and view overlays draw after the
  children (`GhostView` draws a view in software into another group's overlay). Platform fragments are AOSP's
  (`Fragment`, `FragmentManager`, `BackStackRecord`, `FragmentTransition`, `FragmentController`,
  `FragmentHostCallback`, `LoaderManager`, `DialogFragment`, `ListFragment`, `FragmentBreadCrumbs`): the activity
  drives its `FragmentController` through `HostCallbacks` as AOSP's Activity does (saved state under
  "android:fragments", retained fragments and loaders across recreate, menus, back), and `Fragment.instantiate` finds
  classes and constructors in the runtime's reflection tables (the linker registers every app subclass of `Fragment`). Framework attributes read through `TypedArray` take their enum and flag names from a table
  generated from AOSP's `attrs.xml` (`a2w.FrameworkEnums`).
* `java.util.logging` and `java.util.random` replace TeaVM's classes (`a2w.jdk.util.logging`, `a2w.jdk.util.random`):
  `LogManager` starts as Android's RuntimeInit leaves it (the root logger at INFO with AOSP's `AndroidHandler` to
  logcat, "org.apache" at WARNING), names handlers and formatters of the JDK's own classes in properties (there is no
  reflection for others), and a record's caller comes from its stack trace when the page has one. The random
  generators are the JDK's algorithms with its seeding from longs and bytes, checked against the JDK's sequences;
  streams of splits draw each split from the source, and `nextExponential` inverts the distribution (the JDK uses a
  ziggurat, so that one sequence differs). `StrictMode` keeps the thread policy per thread; `a2w.Vfs` reports opens
  as reads and writes (BlockGuardOs does so on a device) and `XhrConnection` reports network use, and violations on a
  looper thread are timed until the looper's current message ends.
* Other JDK classes TeaVM lacks are written in `a2w.jdk`: `java.text.BreakIterator` over ICU's, `java.sql.Date`,
  `Time` and `Timestamp`, the `java.beans` property-change classes, `Calendar.Builder` (Android's calendar types,
  gregory and iso8601), `Locale.Builder` over `ULocale.Builder` (TeaVM's `Locale` keeps only the language, country
  and variant), `java.util.SimpleTimeZone` over ICU's, `DeflaterInputStream`, `InflaterOutputStream`, `CRC32C` and
  `java.awt.font.TextAttribute`; in `java.io`, `LineNumberReader` and `LineNumberInputStream` (the last line without
  an ending is not counted, as on Android), `PipedReader` and `PipedWriter` (waits of a second that notice a dead
  thread at the other end), `SequenceInputStream`, `StringBufferInputStream`, `FilterWriter` and a `Console` (none is
  given to an app). `java.lang.Deprecated` gains `since` and `forRemoval`.
* Telephony data: `android.telephony`'s parcelable classes (service and registration state, cell identities, infos
  and signal strengths, barring, scans, physical channels, data connections, subscriptions and plans, UICC card and
  port info, emergency numbers, visual voicemail, APNs, slicing, IMS registration and MBMS requests) are AOSP's, with
  the hidden ones they use (`AccessNetworkConstants`, `AccessNetworkUtils`, `DataFailCause`, `UiccAccessRule`,
  `RILConstants`, `RecurrenceRule`, `Compatibility`); the radio HAL's and the stats protos' constants they name are
  written out as the AIDL and proto compilers would. `Rlog` logs to the page's log. There is no radio, so nothing
  makes them but the app.
* Phone numbers: `PhoneNumberUtils`, `PhoneNumberFormattingTextWatcher` and `JapanesePhoneNumberFormatter` are AOSP's,
  over libphonenumber as AOSP repackages it (`com.android.i18n.phonenumbers`, external/libphonenumber 8.13.39). Its
  metadata files (regions, calling codes, short numbers, alternate formats) are in `a2w.PhoneNumberData`
  (`tools/phonedata.py`), each deflated and inflated when first asked for, since TeaVM has no class path
  resources. Its regular expressions name the letter and separator categories `IsL` and `IsZ` and spell the number
  category as its parts, and the one class intersection is written as a negated union: TeaVM's regex lacks those.
  The core/res values it reads (minimum match length, strict comparison, the emergency number conversion map) are
  the platform defaults.
* Provider contracts: `android.provider`'s contract classes are AOSP's. The type labels of the contacts data kinds
  (`Phone.getTypeLabelResource` and the like) are private platform strings, listed in `runtime/res/fwids-private.txt`
  with their English values in `runtime/res/values/strings.xml`, so `com.android.internal.R` names them. The hidden
  classes they use are stand-ins: `CallerInfo`, `Country` and `CountryDetector` (the default locale's country,
  `Context.COUNTRY_DETECTOR`), telephony's and Telecom's flags, `SqliteWrapper`, `RemoteCallback`, and the photo
  picker's AIDL interfaces as plain interfaces (`CloudMediaProvider` and the picker share the page).
  `FontsContract.buildTypeface` writes the best-matching downloaded font to the cache and loads it from there.
* Java serialization (`a2w.jdk.io`): the stream protocol as the JDK writes it (block data, handles, class
  descriptors, `writeObject`/`readObject`, `putFields`/`readFields`, `writeReplace`/`readResolve`, Externalizable in
  both protocols, enums, arrays, reset, unshared objects, validations, `WriteAbortedException`). There is no reflection
  over arbitrary classes, so when the app uses the object streams the linker registers its Serializable classes
  (`SerialMeta.app`): every instance field with the JDK's name for its type, the declared or default
  serialVersionUID (SHA-1 over the class file as shipped, `jp.Suid`), the private serialization methods and inherited
  `writeReplace`/`readResolve`, an enum's `values()`, and an allocation that runs the first non-serializable
  superclass's no-argument constructor (or the nearest JDK superclass's, whose data the runtime's forms read).
  `SerialCodecs` gives the JDK classes' forms (names, serialVersionUIDs, fields and custom data) over the page's own
  implementations: boxed values, strings, `StackTraceElement`, `Throwable` and common exceptions (message and cause
  set through generated field access), the collections and maps, `Collections`' empty, singleton, unmodifiable and
  synchronized wrappers, `List.of` and friends (as `CollSer`), `EnumSet`/`EnumMap`, `Date`, `BigInteger`,
  `BigDecimal`, `UUID`, `Locale`, `File`, `URI`, `StringBuilder`, `StringBuffer` and the atomics. A wrapper's
  collection is written as a copy (the page's wrappers do not show theirs), and an empty `EnumSet` or `EnumMap` has
  no element type to write.
* `java.util.ResourceBundle`, `ListResourceBundle`, `PropertyResourceBundle` and `ResourceBundle.Control` replace
  TeaVM's (which only knows bundles registered at build time): `getBundle` takes the control's candidate locales
  (Norwegian's included), then its fallback locale, and the base bundle last, chaining the bundles it finds as
  parents and caching them for the control's time to live. A class bundle is the app's class of that name; a
  properties bundle is the `.properties` file at the root of the APK (the class loader's resources on Android), read
  as ISO 8859-1. ICU's `UResourceBundle` and `java.util.logging` extend and name this one.
* Class loaders: the app's own loader, `Class.getResource` and the dex class loaders (`PathClassLoader`,
  `DexClassLoader`, `DelegateLastClassLoader`, `InMemoryDexClassLoader`) give the APK's Java resources as jar: URLs on
  the APK's file (/data/app/PACKAGE.apk; another archive on a dex path its own entries); they load the app's classes
  (dex code given at run time cannot be loaded), keep their parent, and define packages as AOSP's does. The base APK
  reports itself verified and fully compiled (`ApplicationRuntime`, `DexFile.OptimizationInfo`).
* `java.awt.font.NumericShaper` is written from its specification: single-range and contextual shaping (the last
  strongly directional character picks the range; EASTERN_ARABIC wins over ARABIC, MYANMAR_SHAN over MYANMAR,
  TAI_THAM_THAM over TAI_THAM_HORA), all 35 ranges, Ethiopic without a zero.
* `java.util.Base64` replaces TeaVM's for app code (its encoder and decoder classes cannot be given a MIME form): the
  basic, URL and MIME codecs with the JDK's padding and line rules, its error messages and streaming forms, checked
  against the JDK. `Locale.LanguageRange` and `Locale.filter`/`lookup` (`a2w.jdk.util.LocaleMatch`) are RFC 4647's
  basic and extended filtering and lookup as the JDK does them (tags compared case-insensitively and returned as
  given, weight-0 ranges excluding, a few IANA equivalents such as "iw"/"he"), checked against the JDK.
* `java.sql`: `SQLException` keeps its SQLState, vendor code and chain of next exceptions (iterated with their
  causes), and its subclasses, `BatchUpdateException`, `DataTruncation` and `SQLClientInfoException` are complete.
  `DriverManager` keeps the drivers the app registers (Android bundles none): no driver for a URL is
  `SQLException("No suitable driver found for ...", "08001")`. `javax.xml.datatype` and `QName` are libcore's; with no
  bundled implementation `DatatypeFactory.newInstance()` fails as on Android, and finds an app's bundled Xerces factory.
* `javax.xml.xpath`: `XPathFactory.newInstance()` is `a2w.xml.XPathEngine`, an XPath 1.0 engine over any
  `org.w3c.dom` tree (the factories, finders, `XPathConstants` and `XPathException` are libcore's). It keeps Xalan's
  data model on Android's DOM: adjacent text and CDATA nodes are one text node, entity references are transparent,
  namespace declarations (and the implicit `xml` one) are namespace nodes, a name test without a prefix matches no
  namespace, a DOM level 1 node's name test compares its whole name, and strings count UTF-16 units. Variables and
  extension functions come from the resolvers set when the expression was compiled; `FEATURE_SECURE_PROCESSING`
  refuses extension functions. Checked against the JDK's XPath on namespace-aware and plain documents (they differ
  only where Xalan has bugs: `- - 3`, `name()` of a processing instruction, the namespace axis of a plain document).
  `javax.xml.validation` (libcore's) has no schema language, as on Android; `SAXParser.parse(..., HandlerBase)` is
  SAX 1 through `getParser()`, an `XMLReaderAdapter`; `SAXSource`, `Attributes2Impl` and `Locator2Impl` are libcore's.
* `java.util.Timer` and `TimerTask` replace TeaVM's (which ran tasks from `setTimeout` and could not tell a task's
  scheduled time): one thread per timer runs the tasks by their next execution time, at a fixed rate or with a fixed
  delay; `scheduledExecutionTime()`, `purge()` and the JDK's state errors, and a task that throws cancels the timer.
  `SignedObject` and `SealedObject` serialize their object and sign or encrypt it with the given engine;
  `BigDecimal.sqrt` takes the integer square root of the scaled unscaled value with a sticky digit for an inexact
  result, then the scale nearest `scale()/2` (checked against the JDK); `java.lang.runtime`'s `ObjectMethods` and
  `SwitchBootstraps` make their handles from `a2w.jdk.lang.invoke`.
* `java.lang`: `ProcessBuilder` keeps its command, directory, environment and redirects, and `start()` fails as
  `Runtime.exec` does (no other programs). Threads made in a `ThreadGroup` stay in it (`a2w.jdk.ctor.Thread`); a group
  counts and lists its running threads and subgroups, and the main group has the page's other threads. A class
  loader defines no classes (`defineClass` throws, as on Android), finds the app's classes, and keeps the packages it
  defines with their attributes, which `Package` reports. `StackWalker` walks the current stack trace. Nests and
  sealed classes do not reach dex (each class is its own nest host). A `PhantomReference` is made on a weak reference.
  `Method` and `Constructor` extend an `Executable` with `Parameter`s (named `argN`: dex files keep no names), generic
  types, `toString` and `toGenericString` in the JDK's forms; `Field` is a `Member`.
  A renamed JDK class reports its `a2w.jdk` name from `Class.getName()`.
* JDK constructors TeaVM lacks are subclasses in `a2w.jdk.ctor` (the linker makes the object as the subclass, or
  rebases a class whose constructor calls them): readers and writers in a charset, `PipedInputStream` of a size,
  `InterruptedException(String)`, and `Exception`, `Error` and `RuntimeException` without a writable stack trace. A
  final class's constructor is `Compat.X_new` handed to the copy constructor (`new String(ascii, hibyte)`). Every
  `FileOutputStream` (app or framework) is `a2w.jdk.ctor.FileOutputStream`, which remembers its file: `getFD()`, and
  `getChannel()`, after which writes go through a `RandomAccessFile` so the stream and the channel share the position.
  Opening a file for output without appending empties it (TeaVM's stream overwrote from the start and kept the rest).
* `java.util.prefs`: `FilePreferences` keeps each node's values in a properties file under the app's data directory, with
  events on a dispatcher thread and XML export and import in the JDK's `preferences.dtd` format.
* RenderScript: allocations hold little-endian bytes in the element's layout; the intrinsics and BLAS run in Java with
  the arithmetic of the AOSP reference CPU driver (`frameworks/rs/cpu_ref`), BLAS with CBLAS row-major semantics.
  `ScriptGroup` (both builders) runs its kernels in dependency order with intermediate allocations.
  The graphics classes (API 11-17) are AOSP's over driver calls that a driver without graphics answers: a
  `RenderScriptGL` context is not created (`RSDriverException`, as AOSP throws when `nContextCreateGL` fails), A3D
  files and fonts do not load, and programs and meshes built on a compute context are made with no driver object
  (id 0), so they keep what their builders set.
* Accessibility: `AccessibilityNodeInfo`, `AccessibilityEvent`, `AccessibilityRecord`, `AccessibilityWindowInfo` and
  `AccessibilityNodeProvider` are AOSP's. The app's own direct connection: `AccessibilityInteractionClient` (hidden in
  AOSP) answers its queries from the views of the app's windows (`a2w.Windows`), finding views by their accessibility
  ids and sealing the nodes it returns, as `DirectAccessibilityConnection` does.
* Accessibility services: the app's own services (`BIND_ACCESSIBILITY_SERVICE`, their `accessibility-service` XML
  read into AOSP's `AccessibilityServiceInfo`) are the installed ones, enabled through
  `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` as on a device. Settings' accessibility screen is a list to tick,
  and its details screen for one service asks "Allow … to have full control of your device?" (or whether to stop
  it). `a2w.A11yServices` binds the enabled ones, the system's side of the connection: it sends them the events of
  their types and packages (coalesced by the notification timeout), the key events they filter, the touches of the
  motion event sources they take, and the input of focused editors when they are input methods (an editor's
  `onCreateInputConnection` is a connection over its Editable). Nodes and windows are the direct connection's;
  gestures become touch events injected on the screen at their steps' times (AOSP's `GestureDescription` steps);
  global actions are the keys UiAutomation presses; screenshots are the composited screen; magnification and the soft
  keyboard's show mode are state with their listeners; `TouchInteractionController` (AOSP's) is fed the touches
  while it has callbacks. A connected service's window manager gives the windows it adds its token, so its
  `TYPE_ACCESSIBILITY_OVERLAY` windows go above the apps' and take touches (any system window but a toast does);
  without a service's token they are refused, and they go when it disconnects.
* Input method services: the page's keyboard (its text field over the focused editor, `a2w.TextInput`) is the
  system's input method, listed as "Browser keyboard" and always enabled. The app's own input methods
  (`BIND_INPUT_METHOD` services with `input-method` meta-data, read into AOSP's `InputMethodInfo` and
  `InputMethodSubtype`) are turned on in Settings' input method screen, after the platform's warning that they may
  collect what is typed, and picked with `showInputMethodPicker`; the choices are the secure settings
  `ENABLED_INPUT_METHODS` (with explicitly enabled subtypes), `DEFAULT_INPUT_METHOD` and
  `SELECTED_INPUT_METHOD_SUBTYPE`. `a2w.Imes`, the system's side, binds the current one (attachToken, bindInput,
  createSession, changeInputMethodSubtype) and serves the editors in the page field's place: input starts with the
  editor's `onCreateInputConnection`, the show and hide requests go to the input method as the system makes them, the
  editor's selection and composing region reach the session as `onUpdateSelection` once an edit (a batch) is done,
  and keys go to the input method after the pre-IME stage, before the window. `InputMethodService` is AOSP's state
  machine (input and views started, window shown, fullscreen and extract mode, candidates, back handling) without the
  stylus, navigation bar and inline suggestions; its window is a `TYPE_INPUT_METHOD` window at the bottom of the
  screen that only its token adds and that takes touches within its touchable insets. Its content and visible
  insets reach the editor's window: `adjustResize` (with the decor fitting the system windows) shortens it,
  `adjustPan` and unspecified move it up to keep the focused view visible, and its insets report `ime()`. A
  `TextView` sees edits of its own Editable through AOSP's ChangeWatcher (its `TextWatcher`s, layout and selection
  callbacks), and draws its cursor, selection and composing underline while an app input method serves it.
* Autofill: the app's own autofill service (`BIND_AUTOFILL_SERVICE`) is set through
  `Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE`'s dialog, kept in the secure setting `autofill_service`. The
  requests, responses and their parts (`android.service.autofill`), `AssistStructure`, `ViewStructure` and
  `AutofillId` are AOSP's; the structure's parcel transfer runs over in-process binders. Views provide AOSP's
  autofill structure (important views by explicit id or hints; a group's unimportant children flattened) and
  values (text, toggles, lists, dates). `a2w.Autofills`, the system's side, starts a session when an autofillable
  view gets focus: the activity's structure goes to the bound service as a `FillRequest` (manual requests flagged),
  and the response's datasets show in a dropdown under the field, filtered by what is typed (or the dataset's
  filter). Picking one fills its fields and marks them autofilled (the yellow highlight until they change), or
  starts its authentication, whose `EXTRA_AUTHENTICATION_RESULT` is a dataset or a new response. Committing
  (`commit()`, the activity finishing, the save trigger clicked, the fields to save all hidden) shows the save
  dialog when the required fields have values, something differs from what was filled and the validator agrees;
  saving updates the contexts' structures with the values (through the sanitizers) and sends a `SaveRequest`. The
  fill event history (datasets shown and selected, authentication, save shown, the context committed with changed
  fields and field classification by edit distance or exact match against the `UserData`) is what happened since
  the last fill request. Inline suggestions (`a2w.InlineSuggestions`): when an app input method is bound, the
  session asks it for its `InlineSuggestionsRequest` (with androidx.autofill's v1 UI version in the extras) and
  sends it with the fill request; the datasets with inline presentations for the field (filtered as the dropdown's)
  go to its `onInlineSuggestionsResponse` as AOSP's `InlineSuggestion`s, and when it takes them the dropdown is
  not shown (an empty response clears them). A suggestion's content, on `inflate`, is its slice rendered as
  ExtServices' renderer would (a chip of its start icon, title and subtitle, end icon) in a `SurfaceControlViewHost`
  whose package the input method's `InlineContentView` shows through its `SurfaceView`; a click on it fills the
  dataset and calls the view's click listener (AOSP's `IInlineContentProvider` and callback, in process). Tooltips
  show in a popup above the suggestion.
* Voice interaction: the app's own digital assistant (a `BIND_VOICE_INTERACTION` service with
  `voice-interaction-service` meta-data, read into AOSP's `VoiceInteractionServiceInfo`) is picked in Settings'
  "Assist & voice input" screen (`ACTION_VOICE_INPUT_SETTINGS`), kept in the secure settings
  `voice_interaction_service` and `assistant` and held as the assistant role. `VoiceInteractor`,
  `VoiceInteractionSession` and its session service are AOSP's, with their AIDL interfaces in-process; the service
  is AOSP's without hotword, visual query and keyphrase models (an always-on hotword detector reports the hardware
  unavailable). `a2w.Voice`, the system's side, binds the active service and tells it it is ready; showing a session
  binds the session service, and the session gets its arguments, with `SHOW_WITH_ASSIST` the top activity's assist
  data, structure and content (its `onProvideAssistData`, `onProvideAssistContent`, the view tree's assist
  structure), with `SHOW_WITH_SCREENSHOT` the composited screen; its window is a `TYPE_VOICE_INTERACTION` window.
  Activities the session starts get its interactor (voice interaction roots) and their requests reach the session;
  activities' local voice interaction, direct actions, `Activity.showAssist` and the assist keys go to it too.
  `RoleManager` answers from the manifest which roles the app qualifies for (browser, dialer, SMS, home, call
  screening and redirection, notes, wallet; the assistant by its service), and grants a requestable role through
  the request dialog.
* `java.net`: the JDK's networking classes TeaVM lacks are `a2w.jdk.net`. Addresses parse and format as bionic's
  `inet_pton` and `getnameinfo`; there is no resolver, only the hosts file's names. Sockets have no network: a stream
  connection to a `ServerSocket` of the app on the loopback interface is a pair of in-memory pipes, and datagrams go
  to the sockets bound to the destination port (`a2w.jdk.net.Loopback`); other destinations fail with
  `ENETUNREACH`. The linker renames JDK classes in app code only, so framework code names the `a2w.jdk` classes
  itself; `tools/apicheck.sh` lists framework references it missed.
* `java.nio.channels` over those sockets: `SelectorProvider.provider()` is `a2w.jdk.nio.channels.A2wChannels`,
  whose socket, server socket and datagram channels wrap a blocking `Socket`, `ServerSocket` and `MulticastSocket`
  (the socket's `getChannel` is the channel) and answer non-blocking calls from what the loopback pipes and queues
  hold: a read takes what is there (0 when nothing is), a write what fits, `accept` and `receive` return null.
  Connections complete at once, so `connect` returns true and `OP_CONNECT` is ready straight after it. Each pipe,
  queue and backlog change signals `a2w.jdk.net.Loopback.READY`, and a selection waits on it (in slices, as a
  socket's readiness may also change by a close elsewhere) until one of its keys is ready, its timeout passes, it is
  woken or its thread is interrupted; changing a key's interest makes a waiting selection look again without ending
  it. Selected keys follow the JDK: a key already selected gains ready operations, one left out keeps its last ready
  set. `Pipe` is an in-memory buffer of 64 KiB. Multicast membership keys join the `MulticastSocket`'s group (no
  source filtering). The asynchronous channels (`A2wAsyncChannels`) run each operation as a blocking one on their
  group's executor (the default group a cached thread pool), with a read's timeout spent waiting for readiness
  before it fails with `InterruptedByTimeoutException`; `AsynchronousFileChannel` is a `FileChannel` whose reads,
  writes and locks run on the executor given to `open` (or the default group's).
* `java.nio.file` beyond TeaVM's (`a2w.jdk.NioFiles`, through `a2w.jdk.Compat`'s shims; the linker also sends the
  app's `Files.readAttributes(path, type)` there, as TeaVM's provider reads only the basic attributes): the "basic",
  "posix", "unix" and "owner" attribute views and attribute names over the files' stat, owners and groups as the
  platform's user names (u0_a52...) with a lookup service, `PosixFilePermissions`, ACL entries, the data and shared
  volumes as `FileStore`s (`StatFs`'s sizes), glob and regex `PathMatcher`s and globbed directory streams, MIME types
  by extension, byte channels, and a watch service that compares the registered directories' listings whenever a
  thread polls it (every 250 ms while one waits). The volume keeps no links (creating one fails with EPERM, as on
  an SD card) and its own modes (0660, 0771); modification times are set in the page's file system. A key's
  watchable is a Path equal to the directory, but the directory's own `equals` doesn't know it (its class implements
  `Path`'s `register` of the JDK's watch types: `tools/apicheck.sh` lists those five references, on purpose).
* Local sockets: `LocalSocket`, `LocalServerSocket` and `LocalSocketAddress` are AOSP's over a `LocalSocketImpl`
  written for the runtime. Names are bound per namespace in the process (abstract, reserved as `/dev/socket/<name>`,
  filesystem, where binding makes the socket file and closing leaves it); connecting finds the bound socket and
  queues the new connection for its `accept` (a backlog, and refusal past it), and closing the server wakes a
  blocked `accept`. A connection is a pair of pipes: bytes for stream sockets, whole messages for sequenced-packet
  ones (a read takes one, truncated to the buffer); datagram sockets send to the bound socket's queue. File
  descriptors set with `setFileDescriptorsForSend` go with the next write and are taken by the read that reaches
  its data; peer credentials are the process's own; buffer sizes read back doubled, as the kernel's do. Errors are
  the kernel's messages ("Connection refused", "No such file or directory" for a socket file that is not there,
  "Protocol wrong type for socket", "Address already in use"). A descriptor of one of these sockets made into a
  `LocalServerSocket` or `LocalSocket` shares the socket it names.
* IPsec: `IpSecAlgorithm` checks key and truncation lengths as Connectivity's does (every algorithm is supported);
  `IpSecManager` allocates SPIs (random from 256 up, or the one asked for; 64 at most, as IpSecService's quota),
  opens UDP encapsulation sockets on the page's loopback (their descriptors name the socket), and applies
  transport-mode transforms (`IpSecTransform`, its configuration checked as IpSecService validates algorithms) to
  sockets, descriptors and encapsulation sockets. The page's datagrams never leave the process, so a transform
  applied at both ends changes nothing they carry; a transform's state reports no packets. NAT-T keepalives
  (`ConnectivityManager.createSocketKeepalive`) are checked (interval, network, IPv4, the socket) and then refused
  with `ERROR_UNSUPPORTED`: keepalives are offloaded to network hardware the page does not have.
  `ConnectivityDiagnosticsManager` keeps its callbacks and reports nothing (the app administers no network).
* VPN: `VpnService` is AOSP's over `a2w.VpnManagerService` (Vpn in the system server). `prepare` returns the
  confirmation intent (`com.android.vpndialogs/.ConfirmDialog`) until the user accepts it in a dialog; the consent
  is the ACTIVATE_VPN app op and is kept with the app's data. `Builder.establish` needs the consent, the service
  declared with BIND_VPN_SERVICE and an address, and returns the interface: a sequenced-packet socket pair whose other
  end takes the packets written and sends none (the page's traffic is the browser's and never passes through the
  app's VPN); establishing again replaces it. Every socket counts as protected. `VpnManager`'s platform profiles are
  kept with their own consent (ACTIVATE_PLATFORM_VPN, `PlatformVpnConfirmDialog`); a session starts connecting and
  fails a second later (the page cannot reach an IKE server).
* Other `android.net` helpers: `SSLCertificateSocketFactory` is AOSP's with the page's TLS sockets in place of
  Conscrypt's (`SslSocketImpl` takes its handshake timeout as the read timeout while the handshake runs, keeps the
  NPN list, write timeout and Channel ID key, and never selects NPN); its insecure factories accept any server, and
  the secure ones check the host name with `HttpsURLConnection`'s default verifier, which checks a TLS socket
  session's certificate names (RFC 2818, as OkHostnameVerifier; XHR sessions have no certificates and keep the
  peer host check). `getHttpSocketFactory` is the Apache client's own factory (its requests never use sockets).
  `DnsResolver` builds DNS messages and the page's resolver answers them: the localhost names (RFC 6761: `A`
  127.0.0.1 and `AAAA` ::1) and NXDOMAIN for every other name, with the query's id, opcode and RD echoed; an
  address query of both families gives the IPv6 answers first, a cancelled query never calls back, and without a
  network a query fails with ENONET. `Proxy` reports no proxy (the browser applies its own), `SSLSessionCache`
  makes its directory (the TLS session cache stays in memory) and `CaptivePortal` keeps the outcome it was told.
* `android.icu`: ICU4J's classes are ported from external/icu over ICU's own resource bundles.
  `tools/icubundles.py` reads ICU's resource sources (`icu4c/source/data`: the main tree, `zone`, `lang`, `region`,
  `curr` and `rbnf` for root and the English locales, and the supplemental bundles the formatters read: metaZones,
  timezoneTypes, keyTypeData, dayPeriods, pluralRanges and parts of supplementalData) and writes them, encoded, into
  `a2w.IcuBundles`; `ICUResourceBundleReader` is written for the runtime and gives ICU's `ICUResourceBundle`,
  `UResourceBundle` and `UResource` sinks (ported unchanged, aliases and fallback included) the same resource
  integers as ICU's reader of `.res` files, so `DateFormatSymbols`, `SimpleDateFormat`, `TimeZoneFormat`,
  `TimeZoneNamesImpl`, `DateTimePatternGenerator`, `DateIntervalInfo`, `RelativeDateTimeFormatter`,
  `ListFormatter`, `LocaleDisplayNamesImpl`, `RuleBasedNumberFormat` (spellout, ordinals and durations in messages)
  and the calendars read their data as on a device. Reflection (factories named in ICU's config) is replaced by
  direct construction. Locales without data fall back to the default locale, then root. `tools/propaliases.py`
  writes `a2w.PropertyAliases` from ICU's `ppucd.txt`: property and value names with android.icu's numbers (read
  from the SDK's constants with javap), the age of each code point and script extensions; `UPropertyAliases`,
  `UScript` and `UCharacter.getAge` read them. `UnicodeSet` is ICU's, with the property sets found by testing
  every code point against `UCharacter` (`CharacterPropertiesImpl`, `CharacterProperties`) and the case closure
  from UCharacter's mappings (`UCaseProps`, written for the runtime, as is `CaseMapImpl`). The number stack is
  ICU's (`android.icu.number`, its parser, units and unit preferences from the `unit` tree and `units`;
  `DecimalFormat`, `NumberFormat`, `MeasureFormat`), with a factory registry instead of ICU's locale service.
  `PluralRules` is ICU's with CLDR's rules (`a2w.IcuData`). `BreakIterator` is ICU's front over
  `UnicodeBreakIterator`, written for the runtime: UAX #29 (grapheme clusters, words with ICU's rule statuses,
  sentences) and UAX #14 (lines) over the break properties `tools/propaliases.py` also extracts (with joining,
  Indic and vertical orientation properties). `Normalizer2` is ICU's front over `UcdNormalizer2` (the runtime's
  normalization); `Collator`, `RuleBasedCollator` and `CollationElementIterator` are written for the runtime over
  its root ordering (`RootCollation`: strength, shifted variables, case level and case first, backwards
  secondaries, numeric ordering), `CollationKey`, `AlphabeticIndex` and `SearchIterator` are ICU's and
  `StringSearch` matches spans the collator finds equal. `UCharacter` answers enumerated and binary properties
  from `a2w.UnicodeData` and `a2w.UcdData`, and ICU's `UBiDiProps` is replaced by one over the same data. `ULocale` is
  written for the runtime: it parses and normalizes ICU locale IDs itself (keywords sorted, three-letter codes
  shortened) and converts to and from BCP 47 tags with the `u` extension's legacy keys and types; likely subtags,
  CLDR aliases and English display names of scripts, dialects and keywords come from `a2w.LocaleTables`, other
  display names from `java.util.Locale`. `Transliterator` is ICU's, with its registry, rule parser and the built-in
  transliterators (case, hex, names, normalization, Any-script, break); `tools/translit.py` writes ICU's translit
  tree into `a2w.IcuTranslit`: the root bundle naming the 374 rule files, the en and el bundles, and each file's
  rules stripped as genrb strips them and deflated on its own, inflated when a transliterator first needs it.
  Classes an app registers are constructed through the runtime's reflection tables. `IDNA` is ICU's UTS #46
  (with `Punycode`) over a uts46 form of the runtime's normalizer: NFC over the IdnaMappingTable mappings that
  `tools/uts46.py` writes into `a2w.Uts46Data` from ICU's uts46.txt; the FCD form leaves FCD text as it is and
  decomposes the segments around a violation. `UCaseProps` answers case types, and `UCharacter` Case_Ignorable,
  for the title-case transliterator; `UBiDiProps` answers joining types and groups for the CONTEXTJ check.
* JUnit 3: written for the runtime (Android's copy is JUnit's own); `TestSuite` finds test methods through the
  runtime's reflection tables, where the linker registers the public `test*` methods and the constructors of the
  app's `TestCase` subclasses. `android.test`'s classes are AOSP's, but for the mocks of system services.
* AppSearch: the AppSearch module's framework classes (sessions, documents, schemas, specs, the migration helper,
  AppFunctionManager), with the SafeParcelable creators AOSP's build generates written by `tools/safeparcel.py` from
  their annotations. The system service is `a2w.AppSearchService` in process (its AIDL interfaces as Java), over
  `a2w.AppSearchStore` in place of Icing: schema changes are checked for compatibility as Icing checks them (deleted
  types, removed or retyped properties, newly required or narrowed ones need a forced change or migrators),
  documents are validated against their types, and `a2w.AppSearchQuery` runs the query language (words and
  prefixes, quoted terms, AND/OR/NOT/-, parentheses, `path:term` restricts, numeric comparisons, `search()`,
  `createList()`, `propertyDefined()`, `hasProperty()`, `semanticSearch()`) over each document's index
  (`a2w.AppSearchIndex`: the plain tokenizer is ICU's word breaks; verbatim and RFC 822 tokenizers; terms
  lower-cased without accents; nested documents' properties as the schema indexes them). Ranking covers every
  strategy, relevance as BM25F with property weights, and advanced ranking expressions; results are grouped,
  paged by tokens, joined, projected and snippeted (windows on word boundaries). Observers hear of the changes to
  schema types and documents they can see; global calls see other packages' types as their visibility settings
  allow (there is no enterprise profile: its calls get empty results). The store is kept per package in
  `/data/system_ce/0/appsearch`, which the site keeps in IndexedDB like the app's own files.
* WebView: an iframe. Asset pages are served next to the site (`android_asset/`) and get `addJavascriptInterface`
  objects; scripts sent while a page loads run after it loads; pages of another origin get scripts by `postMessage`.
  In same-origin pages (served assets, loaded data) the page side installs the interfaces, asks
  `shouldOverrideUrlLoading` for link clicks, notes touches for hit tests, and serves titles, find in page, content
  height and scrolling. The back/forward list is kept in Java (going back reloads the entry, loaded data included);
  zoom scales the iframe; web message ports are the page's `MessageChannel` ports; `postUrl` submits a form into the
  frame. `WebViewClient` and `WebChromeClient` are AOSP's. `setBackgroundColor` is the frame's background (white
  until set): a page without one of its own shows it, and a transparent WebView shows what the app draws under it.
  `loadData` decodes its data as a `data:` URL would (base64, or %-escapes in the MIME type's charset).
  A same-origin page's console methods and uncaught errors reach `onConsoleMessage` (unhandled, logcat has them as
  Chromium logs them); `alert`, `confirm` and `prompt` go to `onJsAlert`/`onJsConfirm`/`onJsPrompt`, with no dialog
  when there is no `WebChromeClient` and the browser's own dialog when the client doesn't handle one. The page can't
  wait for an answer given later, so what the `JsResult` holds when the client's method returns is the answer
  (cancelled if nothing yet). Geolocation asks the retained answer, then `onGeolocationPermissionsShowPrompt`, before
  the browser locates. `document.cookie` is the WebView's cookie jar for the page's URL.
  The provider's singletons are `a2w.WebProvider`'s: web storage lists the origins the app's WebViews loaded (usage
  0: a page keeps no per-origin quota it can read, and deleting forgets the origin), geolocation permissions are
  kept in the app's preferences, the WebView database keeps HTTP authentication credentials, and tracing records a
  trace with no events. `CookieManager` is `a2w.Cookies`, an RFC 6265 jar (domains, paths, `Secure`, `HttpOnly`,
  `Max-Age` and cookie dates) whose persistent cookies are kept in `app_webview/Cookies`; a page the browser loads
  itself sends the browser's cookies, not these.

## Native code (`native/`)

An ARMv7-A interpreter in C, built with Emscripten: ARM, Thumb-2, ARMv6 media instructions, VFPv4, NEON, ARMv5TE;
and an AArch64 interpreter (`a64.c`, `a64_fp.inc`, `a64_simd.inc`). `tests/armv7` and `tests/arm64` compare them with
qemu-arm and qemu-aarch64. Libraries load on demand (`System.loadLibrary`, `dlopen`, `DT_NEEDED`) and link against
host implementations of libc, libm, libdl, liblog, libz, GLES 1 to 3 and EGL; 32-bit `dlopen` handles have bionic's
`soinfo` layout (64-bit ones are opaque, as on Android 7 and later). A missing host function logs once and fails
with `ENOSYS`. The host provides preemptive threads, pthread synchronisation, signals, `mmap`, the ARM kernel helpers
and `/proc` files, with Linux error numbers. JNI implements every `JNIEnv` function. A direct buffer native code
sees (`NewDirectByteBuffer`, `GetDirectBufferAddress`) has a mirror in the emulator's memory, kept coherent with the
Java buffer lazily: when native code starts running (the outermost native call, or native code going on after a call
into Java), the mirrors are copied in only if Java wrote a buffer since (`a2w.Jni.bufferTouch`, which the linker puts
before buffer accesses); Java's copies are refreshed only when Java touches a buffer after native code ran. A copy is
one typed-array copy between TeaVM's linear memory, where a direct buffer's storage is, and the emulator's (byte
buffers and little-endian views; others go through `a2w.Buffers`). Native memory under a buffer that is freed gives
the buffer its last bytes. libGDX games, whose pixmaps are such buffers and whose GL calls are native methods, would
otherwise copy every pixmap twice per GL call. Symbols are looked up through a hash table per library, built on first use.
A library's references bind to the host (the platform's libraries), its own definitions, then the other libraries in
load order (its dependencies are loaded before it), as Android's linker looks: two libraries each with their own copy
of a static library keep their own. `dlopen` of a file built for the other
ABI fails (`dlerror`) rather than stopping the page, for apps that try their libraries for each ABI in turn. A
finished thread's stack (and TLS area) is freed when the next thread starts; its result stays for `pthread_join`.
Signal sets (`sigemptyset`, `sigaddset`...) are real, so that masks built with them (garbage collectors' suspend
masks) hold what the code put in them. ARM code's signal frame has an ARM `ucontext_t` (`uc_mcontext` with the
registers, CPSR and fault address, the mask, and the VFP frame in `uc_regspace`), and sigreturn restores from it, so a
handler can change the context.

Faults: the interpreters' loads and stores (`R8`..`R32` in cpu.c, `ld*`/`st*` in a64.c, NEON's) go through
`mem_chk`, one compare: an address below 1 KB (nothing lives there: a null pointer and its fields) or past the end of
memory goes to `mem_bad`, which notes the instruction's first bad address and sets the running CPU's stop flag bit 2
(so the run loop's existing check sees it), and lets the access go to the low page as before or, past the end, where
WebAssembly would trap, to a scratch area. The run loop then calls `host_fault`: from code outside the app's libraries
(generated code: Mono's JIT uses such faults as its null checks) with a `SIGSEGV` handler installed, the handler runs
with `si_addr` the address and the context's pc the instruction's (its other registers as the instruction left them);
in the libraries' own code the access is logged (eight times) and execution goes on, so that a gap in the emulation
(a function returning null where a device's returns memory) does not send a game to its crash reporter. A jump out of
memory raises `SIGSEGV` and an instruction the interpreters don't know `SIGILL` when the app has a handler, else they
stop the page as before. Instruction fetches are not checked per access (the run loop checks the pc's range).
The host also has bionic's `_FORTIFY_SOURCE` entry points (`__memcpy_chk`, `__strlen_chk`, `__vsnprintf_chk`,
`__open_2`, `__read_chk`...: the work unchecked), liblog's buffer and assertion functions, `arc4random_buf` and
`getentropy` (the page's `crypto.getRandomValues`), and the system property functions (`__system_property_get`,
`_find`, `_read`, `_read_callback`), whose values are Java's `SystemProperties` (through `Module.systemProperty`).
GL calls (`gl.c`) go through one hook per function of `gl_table.h` (GLES 1 to 3.2 and the extension names of what
GLES 3 made core, `glBindVertexArrayOES`, `glDrawArraysInstancedEXT`...), which hands the raw argument words to
`library_gl.js`; it reads them by kind and calls `gles.js`. Calls whose C form differs from the Java one are
written there: `glMapBufferRange` maps a 64-byte aligned copy in the emulator heap (read from the buffer unless the
range is invalidated, written back at unmap or at each explicit flush), pointer arrays (`glShaderSource`,
`glTransformFeedbackVaryings`, `glGetUniformIndices`) are read with the ABI's pointer size, and draws take their
index pointer as an offset when an element buffer is bound. EGL contexts are GLES 1, 2 or 3.0 (`EGL_KHR_create_context`
3.1 and later fail with `EGL_BAD_MATCH`, so engines retry with 3.0); the context's version picks the version strings.
Vulkan is a loader without a driver: `vkCreateInstance` returns `VK_ERROR_INCOMPATIBLE_DRIVER`, and there are no
layers or instance extensions.

### arm64-v8a

The page runs one ABI (`config.json` `abi`): for `arm64-v8a` it calls `emu_set_a64` before `emu_init`, and every
thread's CPU is in AArch64 state. The device then reports a 64-bit ARM device (`Build.SUPPORTED_ABIS` and
`SUPPORTED_64_BIT_ABIS` `arm64-v8a`, `ro.product.cpu.abilist64`, `os.arch` `aarch64`, an AArch64 `/proc/cpuinfo`),
and the converter gives the page the AArch64 build of libandroid.

* CPU: X0-X30, SP, V0-V31, NZCV, FPCR, FPSR and TPIDR_EL0 beside the ARMv7 state in `Cpu`. Instructions decode by
  their top-level groups; floating point follows the architecture's rules for NaNs (propagation, default NaN),
  flush-to-zero (inputs, and results tiny before rounding), the estimate tables of FRECPE/FRSQRTE, fused
  FRECPS/FRSQRTS and round-to-odd FCVTXN, with host arithmetic in round-to-nearest. System registers EL0 code reads
  (CTR_EL0, DCZID_EL0, MIDR_EL1 and the ID registers as Linux emulates them, the counters) report a Cortex-A53-like
  core with the features `getauxval(AT_HWCAP)` and `/proc/cpuinfo` list. Pointer authentication hints are NOPs (no
  keys), as on cores without it.
* Hooks: `UDF #(0x8000 | id)` (`A64_HOOK_BASE`) in place of the ARM undefined-instruction stubs. A hook reads its
  arguments through the ABI: `arg` (X0-X7, then 8-byte stack slots), `Args` for functions with floating-point or
  64-bit arguments (`a_dbl`, `a_flt`, `a_i64`: soft-float register pairs for ARM code, V registers for AArch64),
  `retl`/`retp` for `long` and pointer-sized results, `rdp`/`wrp` for pointer-sized guest words; `guest_call64` calls
  guest code with typed arguments (used for native methods through `emu_call_typed`).
* Varargs: `Va` reads AAPCS64 variadic arguments from X and V registers and the stack, or from a `va_list` structure
  (`__stack`, `__gr_top`, `__vr_top`, `__gr_offs`, `__vr_offs`); printf's `l`, `z`, `t` and `p` are 64-bit, `L` a
  128-bit long double; scanf writes 8-byte longs.
* Layouts that differ for LP64: `struct stat` (128 bytes), `timespec`/`timeval`, `struct tm` (`tm_gmtoff` at 40),
  `pthread_attr_t`, `struct sigaction` (`sa_flags` first), `sigset_t`, `iovec`, `FILE` (`__sF` entries of 152 bytes;
  `stdin`, `stdout` and `stderr` are exported too), `Dl_info`, `dl_phdr_info`, `jmp_buf` (x19-x30, SP, D8-D15, FPCR),
  `div_t`/`ldiv_t` results in registers, and zlib's `z_stream` (112 bytes: the host's stream is kept in its `state`
  field, and the public fields are copied in and out around each call). JNI's function tables have 8-byte entries
  and `JNINativeMethod` is 24 bytes; float and double results come back in V0.
* Loader: ELF64 with RELA, RELR and Android's APS2 packed relocations (which 32-bit libraries may have too), `IRELATIVE`, and thread-local storage:
  bionic's layout (TPIDR_EL0 points at the TLS slots, slot 5 the stack guard), static TLS blocks after them at offsets
  fixed as each library loads (128 KB in all, initialized in every thread, also ones already running), `TPREL64`,
  `DTPMOD64`/`DTPREL64` with `__tls_get_addr`, and `TLSDESC` through a resolver hook that returns the offset. A
  library's offset is fixed before its relocations (which use it) and its template copied into the running threads
  after them (a thread-local pointer to a global is relocated in the template). ARM code has the same areas
  (TPIDRURO; slot 0 the thread pointer itself): `TLS_DTPMOD32`, `TLS_DTPOFF32` and `TLS_TPOFF32` (REL: the addends in
  place), `__tls_get_addr` and `__aeabi_read_tp`; Android 10's NDK makes such libraries (earlier ones emulate TLS in
  the library).
  `dl_iterate_phdr` gives the program headers, which libunwind uses to find `.eh_frame_hdr`.
* Signals: the frame has a `siginfo` and an arm64 `ucontext_t` (registers, SP, PC, PSTATE, and the `fpsimd_context`
  with V0-V31), and sigreturn restores from it, as the kernel does, so a handler can change the context.

### libandroid (`native/libandroid`)

The NDK's libandroid is ARM code too (`android.c`, `audio.c`, `camera.c` and `media.c`, built by `build.sh` with
clang against its own headers in `include/`, which give bionic's and the NDK's layouts, with the NDK's OpenSL ES,
AAudio, camera and media headers as Khronos and AOSP publish them; `liba2wandroid.so` is the 32-bit prebuilt and
`liba2wandroid64.so` the AArch64 one for `arm64-v8a` apps, `SOURCE_HASH` their sources' hash, and the converter
rebuilds the one it needs with clang when they differ). When the app's libraries import anything it
exports, or name the libraries that engines open themselves (`libaaudio.so`, `libOpenSLES.so`: Oboe, FMOD;
`libcamera2ndk.so`, `libmediandk.so`), the converter puts it in the site as `libandroid.so` (`config.json` `androidLib`), passes it to the linker
with the app's libraries (its strings name `a2w.NativeBridge`'s methods, which then are in the JNI table) and leaves
its exports out of the imports the emulator declares; the page loads it before the first app library, so theirs link
against it, and `dlopen("libandroid.so")` finds it (and `dlsym` on the handle of `libaaudio.so`, `libOpenSLES.so`, `libcamera2ndk.so` or `libmediandk.so`
finds their functions in it).

* It reaches Java through JNI: `a2w.NativeBridge`'s static methods (`na*`, distinct names and signatures, so that no
  other member joins the JNI table) answer for windows, the activity, input queues, assets, the configuration,
  sensors and the main thread's looper. Java reaches it through its exported `a2w_*` functions, called as native
  methods (`a2w.Jni.sym`, `HW.jni.callSym`): `(JNIEnv*, self, words...)`.
* Waiting: one mutex and one condition variable that every change signals (the host's threads are cooperative and
  a blocked call is retried); `ALooper_pollOnce` waits on it until one of its fds is ready, a frame callback is due,
  it is woken or its time is up. Loopers are per thread (a pthread key); the main thread's runs from a Java handler,
  a frame at a time, while it has fds or frame callbacks (the main thread cannot block).
* Pipes: the host has none, so libandroid keeps in-memory pipes behind fds from 0x40000, which the looper can watch.
  A native activity's library gets libandroid's `pipe`, `pipe2`, `read`, `write`, `close`, `poll`, `fcntl` (and
  their `_chk` forms) in place of the host's: `a2w_na_load` rewrites its GOT entries (R_ARM_GLOB_DAT and JUMP_SLOT,
  or R_AARCH64_GLOB_DAT and JUMP_SLOT, of those undefined symbols), found from the ELF header at its base (`dladdr`). Other fds pass through to the host. Its
  `eglSwapBuffers` waits for the next 16.7 ms frame on threads other than the main one, as a device's buffer queue
  makes a rendering thread wait.
* `NativeActivity` is AOSP's, its natives calling `a2w_na_*` (`loadNativeCode` dlopens the library, rebinds it and
  calls its entry with an `ANativeActivity` whose callbacks the library sets). `PhoneWindow.takeSurface` puts an
  `a2w.NativeSurfaceView` under the content, whose holder's callbacks are the activity's (and whose surface changes
  ask for a redraw); `takeInputQueue` gives the activity an `InputQueue` when the window is added and destroys it when
  it is removed, and the decor sends key, touch and generic motion events there first. An event native code finishes
  unhandled comes back through the decor on the main thread (so back finishes the activity).
* Input events cross as int arrays (`NativeBridge.pack`, `parse_event`): key fields, or a motion's pointers and every
  non-zero axis of each sample, history first; times in nanoseconds. `AInputEvent_toJava` and `AMotionEvent_fromJava`
  go the other way. `AInputQueue_preDispatchEvent` never takes an event (there is no IME pre-dispatch).
* Native windows are surfaces (`ANativeWindow_fromSurface`, one per `Surface`, reference counted). Their size is the
  view's (or `setBuffersGeometry`'s); their format the holder's (`SurfaceView`'s RGB_565 by default, a native
  activity's window format: OPAQUE as RGBX_8888, translucent formats as RGBA_8888). GL draws to the page's GL canvas,
  which the surface's frame client places over the view with its buffers at the buffers' size;
  `ANativeWindow_lock` gives a buffer in emulator memory, and `unlockAndPost` copies it to Java, converts it to ARGB
  and draws it scaled into the view's software buffer (after which the GL canvas is not shown over it).
* Assets are read whole through `AssetManager.open`; `AAsset_openFileDescriptor` opens the APK file (the page's file
  system has it) for an asset stored uncompressed. `AConfiguration_fromAssetManager` reads the app's configuration;
  `match`, `isBetterThan` and `diff` follow `ResTable_config`'s order in short. Sensors are the page's
  (`SensorManager`), their events queued for the looper (512 at most, the oldest dropped). The choreographer's
  callbacks run at 16.7 ms vsync boundaries from their thread's looper; refresh rate callbacks hear 60 Hz once.
* Audio (`audio.c`): OpenSL ES (Android's profile) and AAudio over `NativeBridge.naAudio*`. PCM is converted to and
  from 16-bit samples (8, 16, 24, 32-bit integer and float, either byte order; more than two channels: the first two)
  and played on an `AudioTrack` or recorded from an `AudioRecord`. Every playing or recording stream has a thread that
  moves its PCM and calls the app's callbacks, as Android's audio threads do: the track's blocking write paces it to
  the playback (the emulator waits out what `AudioTrack` asks for), and recording threads read what is there and wait
  between reads. OpenSL ES objects are structs of interfaces (vtable pointer, owner) with the interfaces each kind can
  have; a required one it can't have fails creation with `SL_RESULT_FEATURE_UNSUPPORTED`, as Android's does. Buffer
  queue players play from the queue (a buffer's callback once it is written to the track); players of a URI or an
  fd's range (`SLDataLocator_AndroidFD`, read through the host's `pread`) are `MediaPlayer`s fed the bytes, with
  prefetch status, duration, seeking, whole-file loops and the end event; a player whose sink is a buffer queue
  decodes (`MediaExtractor` and `MediaCodec` on a Java thread, 16-bit PCM handed over as the queue takes it, its
  format in Android's metadata keys); recorders fill the queue from the microphone. Volume, stereo position, mute and
  solo are the track's gains; reverbs, effect sends and the playback rate keep their settings without changing the
  sound. AAudio streams are shared-mode streams of the device's rate (unless asked for another) with bursts of the
  page's buffer size, a data callback thread or blocking reads and writes, and Android's states, timestamps and
  underrun counts.
* Callbacks Java starts (image readers, cameras, codecs in asynchronous mode, DRM events) reach native code on one
  Java thread, `NdkCallbacks` (`NativeBridge.prepare`, started when a library is loaded from Java, since starting a
  looper's thread waits for it and Java called from native code cannot wait), where the app's callbacks run as on a
  device's camera and codec threads.
* Camera (`camera.c`): camera2's NDK over Java's camera2 (`NativeBridge.naCamera*`). Metadata is Java's values by key
  name, as the NDK's tags and types (`camera_tags.inc`, generated from `NdkCameraMetadataTags.h`; values cross as int
  arrays of type, count and words), the stream configuration map as the scaler's configuration and duration tables;
  a request's template settings are Java's templates, and its settings go back by name as the keys' Java types.
  `openCamera` returns at once (the camera opens as on a device); sessions and requests made before it is open wait
  in Java. A submission keeps copies of its requests (the app may free its own), one Java capture per request of a
  burst, and its sequence's end once all of them ended. Image readers are Java's `ImageReader`s; an image's planes
  are copied from Java when first asked for.
* Media (`media.c`): libmediandk over Java's media classes (`NativeBridge.naFormat*`, `naCodec*`, `naExtractor*`,
  `naMuxer*`, `naCrypto`, `naDrm*`). Formats are native tables of typed entries (as `AMessage`), converted when they
  cross (a rect as Java's `-left/-top/-right/-bottom` keys; Java's crop keys also as the rect `crop`). Work that may
  wait on the page (finding and starting a codec, opening a source, writing a muxer's file) runs as a `Later` on a
  Java thread of its own (`NdkMedia`), which the caller polls; dequeues poll Java without waiting until their
  timeout. A codec's buffers are native copies: an input buffer's bytes go to Java's when it is queued, an output
  buffer's come from Java's when first asked for. Sources given as fds (read with `pread`, the fd's offset kept) or
  as the app's data sources are read whole and opened as bytes; a URI source is opened by Java. A muxer writes a file
  of the app's cache and copies it to the app's fd when it stops. DRM is Java's `MediaDrm` (ClearKey): what calls
  hand back (key requests, URLs, property values, session ids) stays with the `AMediaDrm` until the next such call
  or the session's close, as AOSP keeps it. The key names (`AMEDIAFORMAT_KEY_*`) are exported data, as the NDK's
  are (`media_keys.inc`, generated from AOSP's sources).

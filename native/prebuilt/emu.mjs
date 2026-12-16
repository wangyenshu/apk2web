// This code implements the `-sMODULARIZE` settings by taking the generated
// JS program code (INNER_JS_CODE) and wrapping it in a factory function.

// When targeting node and ES6 we use `await import ..` in the generated code
// so the outer function needs to be marked as async.
async function createEmu(moduleArg = {}) {
  var Module = moduleArg;
// include: shell.js
// include: minimum_runtime_check.js
// end include: minimum_runtime_check.js
// The Module object: Our interface to the outside world. We import
// and export values on it. There are various ways Module can be used:
// 1. Not defined. We create it here
// 2. A function parameter, function(moduleArg) => Promise<Module>
// 3. pre-run appended it, var Module = {}; ..generated code..
// 4. External script tag defines var Module.
// We need to check if Module already exists (e.g. case 3 above).
// Substitution will be replaced with actual code on later stage of the build,
// this way Closure Compiler will not mangle it (e.g. case 4. above).
// Note that if you want to run closure, and also to use Module
// after the generated code, you will need to define   var Module = {};
// before the code. Then that object will be used in the code, and you
// can continue to use Module afterwards as well.
// Determine the runtime environment we are in. You can customize this by
// setting the ENVIRONMENT setting at compile time.
// Attempt to auto-detect the environment
var ENVIRONMENT_IS_WEB = !!globalThis.window;

var ENVIRONMENT_IS_WORKER = !!globalThis.WorkerGlobalScope;

// N.b. Electron.js environment is simultaneously a NODE-environment, but
// also a web environment.
var ENVIRONMENT_IS_NODE = globalThis.process?.versions?.node && globalThis.process?.type != "renderer";

if (ENVIRONMENT_IS_NODE) {
  // When building an ES module `require` is not normally available.
  // We need to use `createRequire()` to construct the require()` function.
  const {createRequire} = await ((import("node:module")));
  /** @suppress{duplicate} */ var require = createRequire(import.meta.url);
}

// --pre-jses are emitted after the Module integration code, so that they can
// refer to Module (if they choose; they can also define Module)
var programArgs = [];

var thisProgram = "./this.program";

var quit_ = (status, toThrow) => {
  throw toThrow;
};

var _scriptName = import.meta.url;

// `/` should be present at the end if `scriptDirectory` is not empty
var scriptDirectory = "";

function locateFile(path) {
  if (Module["locateFile"]) {
    return Module["locateFile"](path, scriptDirectory);
  }
  return scriptDirectory + path;
}

// Hooks that are implemented differently in different runtime environments.
var readAsync, readBinary;

if (ENVIRONMENT_IS_NODE) {
  // These modules will usually be used on Node.js. Load them eagerly to avoid
  // the complexity of lazy-loading.
  var fs = require("node:fs");
  if (_scriptName.startsWith("file:")) {
    scriptDirectory = require("node:path").dirname(require("node:url").fileURLToPath(_scriptName)) + "/";
  }
  // include: node_shell_read.js
  readBinary = filename => {
    // We need to re-wrap `file://` strings to URLs.
    filename = isFileURI(filename) ? new URL(filename) : filename;
    var ret = fs.readFileSync(filename);
    return ret;
  };
  readAsync = async (filename, binary = true) => {
    // See the comment in the `readBinary` function.
    filename = isFileURI(filename) ? new URL(filename) : filename;
    var ret = fs.readFileSync(filename, binary ? undefined : "utf8");
    return ret;
  };
  // end include: node_shell_read.js
  if (process.argv.length > 1) {
    thisProgram = process.argv[1].replace(/\\/g, "/");
  }
  programArgs = process.argv.slice(2);
  quit_ = (status, toThrow) => {
    process.exitCode = status;
    throw toThrow;
  };
} else // Note that this includes Node.js workers when relevant (pthreads is enabled).
// Node.js workers are detected as a combination of ENVIRONMENT_IS_WORKER and
// ENVIRONMENT_IS_NODE.
if (ENVIRONMENT_IS_WEB || ENVIRONMENT_IS_WORKER) {
  try {
    scriptDirectory = new URL(".", _scriptName).href;
  } catch {}
  {
    // include: web_or_worker_shell_read.js
    if (ENVIRONMENT_IS_WORKER) {
      readBinary = url => {
        var xhr = new XMLHttpRequest;
        xhr.open("GET", url, false);
        xhr.responseType = "arraybuffer";
        xhr.send(null);
        return new Uint8Array(/** @type{!ArrayBuffer} */ (xhr.response));
      };
    }
    readAsync = async url => {
      // Fetch has some additional restrictions over XHR, like it can't be used on a file:// url.
      // See https://github.com/github/fetch/pull/92#issuecomment-140665932
      // Cordova or Electron apps are typically loaded from a file:// url.
      // So use XHR on webview if URL is a file URL.
      if (isFileURI(url)) {
        return new Promise((resolve, reject) => {
          var xhr = new XMLHttpRequest;
          xhr.open("GET", url, true);
          xhr.responseType = "arraybuffer";
          xhr.onload = () => {
            if (xhr.status == 200 || (xhr.status == 0 && xhr.response)) {
              // file URLs can return 0
              resolve(xhr.response);
              return;
            }
            reject(xhr.status);
          };
          xhr.onerror = reject;
          xhr.send(null);
        });
      }
      var response = await fetch(url, {
        credentials: "same-origin"
      });
      if (response.ok) {
        return response.arrayBuffer();
      }
      throw new Error(response.status + " : " + response.url);
    };
  }
} else {}

var out = console.log.bind(console);

var err = console.error.bind(console);

// end include: shell.js
// include: preamble.js
// === Preamble library stuff ===
// Documentation for the public APIs defined in this file must be updated in:
//    site/source/docs/api_reference/preamble.js.rst
// A prebuilt local version of the documentation is available at:
//    site/build/text/docs/api_reference/preamble.js.txt
// You can also build docs locally as HTML or other formats in site/
// An online HTML version (which may be of a different version of Emscripten)
//    is up at https://emscripten.org/docs/api_reference/preamble.js.html
var wasmBinary;

// Wasm globals
var wasmModule;

//========================================
// Runtime essentials
//========================================
// whether we are quitting the application. no code should run after this.
// set in exit() and abort()
var ABORT = false;

// set by exit() and abort().  Passed to 'onExit' handler.
// NOTE: This is also used as the process return code in shell environments
// but only when noExitRuntime is false.
var EXITSTATUS;

/**
 * Indicates whether filename is delivered via file protocol (as opposed to http/https)
 * @noinline
 */ var isFileURI = filename => filename.startsWith("file://");

// include: runtime_common.js
// include: runtime_exceptions.js
// Base Emscripten EH error class
class EmscriptenEH {}

class EmscriptenSjLj extends EmscriptenEH {}

// end include: runtime_exceptions.js
// include: runtime_debug.js
// end include: runtime_debug.js
// Memory management
var runtimeInitialized = false;

// When ALLOW_MEMORY_GROWTH is enabled, the conversion from Wasm
// memory to ArrayBuffer requires some additional logic.
function getMemoryBuffer() {
  return wasmMemory.buffer;
}

function updateMemoryViews() {
  // If we already have a heap that is resizeable/growable buffer we don't
  // need to do anything in updateMemoryViews.
  if (HEAP8?.buffer?.resizable) return;
  var b = getMemoryBuffer();
  HEAP8 = new Int8Array(b);
  HEAP16 = new Int16Array(b);
  Module["HEAPU8"] = HEAPU8 = new Uint8Array(b);
  HEAPU16 = new Uint16Array(b);
  Module["HEAP32"] = HEAP32 = new Int32Array(b);
  HEAPU32 = new Uint32Array(b);
  Module["HEAPF32"] = HEAPF32 = new Float32Array(b);
  HEAPF64 = new Float64Array(b);
  HEAP64 = new BigInt64Array(b);
}

// include: memoryprofiler.js
// end include: memoryprofiler.js
// end include: runtime_common.js
function preRun() {
  var preRun = Module["preRun"];
  if (preRun) {
    if (typeof preRun === "function") preRun = [ preRun ];
    onPreRuns.push(...preRun);
  }
  // Begin ATPRERUNS hooks
  callRuntimeCallbacks(onPreRuns);
}

function initRuntime() {
  runtimeInitialized = true;
  // Begin ATINITS hooks
  if (!Module["noFSInit"] && !FS.initialized) FS.init();
  TTY.init();
  // End ATINITS hooks
  wasmExports["Na"]();
  // Begin ATPOSTCTORS hooks
  FS.ignorePermissions = false;
}

function postRun() {
  var postRun = Module["postRun"];
  if (postRun) {
    if (typeof postRun === "function") postRun = [ postRun ];
    onPostRuns.push(...postRun);
  }
  // Begin ATPOSTRUNS hooks
  callRuntimeCallbacks(onPostRuns);
}

/**
 * @param {string|number=} what
 */ function abort(what) {
  Module["onAbort"]?.(what);
  what = `Aborted(${what})`;
  // TODO(sbc): Should we remove printing and leave it up to whoever
  // catches the exception?
  err(what);
  ABORT = true;
  what += ". Build with -sASSERTIONS for more info.";
  // Use a wasm runtime error, because a JS error might be seen as a foreign
  // exception, which means we'd run destructors on it. We need the error to
  // simply make the program stop.
  // FIXME This approach does not work in Wasm EH because it currently does not assume
  // all RuntimeErrors are from traps; it decides whether a RuntimeError is from
  // a trap or not based on a hidden field within the object. So at the moment
  // we don't have a way of throwing a wasm trap from JS. TODO Make a JS API that
  // allows this in the wasm spec.
  throw new WebAssembly.RuntimeError(what);
}

var wasmBinaryFile;

function findWasmBinary() {
  if (Module["locateFile"]) {
    return locateFile("emu.wasm");
  }
  // Use bundler-friendly `new URL(..., import.meta.url)` pattern; works in browsers too.
  return new URL("emu.wasm", import.meta.url).href;
}

function getBinarySync(file) {
  if (readBinary) {
    return readBinary(file);
  }
  // Throwing a plain string here, even though it not normally advisable since
  // this gets turning into an `abort` in instantiateArrayBuffer.
  throw "both async and sync fetching of the wasm failed";
}

async function getWasmBinary(binaryFile) {
  // If we don't have the binary yet, load it asynchronously using readAsync.
  if (!wasmBinary) {
    // Fetch the binary using readAsync
    try {
      // Await so a rejection is caught and falls back to getBinarySync.
      return await readAsync(binaryFile);
    } catch {}
  }
  // Otherwise, getBinarySync should be able to get it synchronously
  return getBinarySync(binaryFile);
}

async function instantiateArrayBuffer(binaryFile, imports) {
  try {
    var binary = await getWasmBinary(binaryFile);
    var instance = await WebAssembly.instantiate(binary, imports);
    return instance;
  } catch (reason) {
    err(`failed to asynchronously prepare wasm: ${reason}`);
    abort(reason);
  }
}

async function instantiateAsync(binary, binaryFile, imports) {
  if (!binary && !isFileURI(binaryFile) && !ENVIRONMENT_IS_NODE) {
    try {
      var response = fetch(binaryFile, {
        credentials: "same-origin"
      });
      var instantiationResult = await WebAssembly.instantiateStreaming(response, imports);
      return instantiationResult;
    } catch (reason) {
      // We expect the most common failure cause to be a bad MIME type for the binary,
      // in which case falling back to ArrayBuffer instantiation should work.
      err(`wasm streaming compile failed: ${reason}`);
      err("falling back to ArrayBuffer instantiation");
    }
  }
  return instantiateArrayBuffer(binaryFile, imports);
}

function getWasmImports() {
  // prepare imports
  var imports = {
    "a": wasmImports
  };
  return imports;
}

// Create the wasm instance.
// Receives the wasm imports, returns the exports.
async function createWasm() {
  // Load the wasm module and create an instance of using native support in the JS engine.
  // handle a generated wasm instance, receiving its exports and
  // performing other necessary setup
  function receiveInstance(instance) {
    wasmExports = instance.exports;
    assignWasmExports(wasmExports);
    updateMemoryViews();
    return wasmExports;
  }
  var info = getWasmImports();
  // User shell pages can write their own Module.instantiateWasm = function(imports, successCallback) callback
  // to manually instantiate the Wasm module themselves. This allows pages to
  // run the instantiation parallel to any other async startup actions they are
  // performing.
  // Also pthreads and wasm workers initialize the wasm instance through this
  // path.
  var instantiateWasm = Module["instantiateWasm"];
  if (instantiateWasm) {
    return new Promise(resolve => {
      instantiateWasm(info, (inst, mod) => {
        wasmModule = mod;
        resolve(receiveInstance(inst));
      });
    });
  }
  wasmBinaryFile ??= findWasmBinary();
  var result = await instantiateAsync(wasmBinary, wasmBinaryFile, info);
  wasmModule = result.module;
  return receiveInstance(result.instance);
}

// end include: preamble.js
// Begin JS library code
class ExitStatus {
  name="ExitStatus";
  constructor(status) {
    this.message = `Program terminated with exit(${status})`;
    this.status = status;
  }
}

/** @type {!Int8Array} */ var HEAP8;

var callRuntimeCallbacks = callbacks => {
  while (callbacks.length > 0) {
    // Pass the module as the first argument.
    callbacks.shift()(Module);
  }
};

var onPostRuns = [];

var onPreRuns = [];

var noExitRuntime = true;

const EACCES = 2;

const EAGAIN = 6;

const EBADF = 8;

const EBUSY = 10;

const EEXIST = 20;

const EFBIG = 22;

const EINVAL = 28;

const EIO = 29;

const EISDIR = 31;

const ELOOP = 32;

const EMFILE = 33;

const EMLINK = 34;

const ENODEV = 43;

const ENOENT = 44;

const ENOMEM = 48;

const ENOSYS = 52;

const ENOTDIR = 54;

const ENOTEMPTY = 55;

const ENOTTY = 59;

const EPERM = 63;

const ESPIPE = 70;

const EXDEV = 75;

const FS_MAX_OPEN_FDS = 4096;

var FS_createDataFile = (...args) => FS.createDataFile(...args);

var preloadPlugins = [];

var FS_handledByPreloadPlugin = async (byteArray, fullname) => {
  // Ensure plugins are ready.
  if (typeof Browser !== "undefined") Browser.init();
  for (var plugin of preloadPlugins) {
    if (plugin["canHandle"](fullname)) {
      return plugin["handle"](byteArray, fullname);
    }
  }
  // If no plugin handled this file then return the original/unmodified
  // byteArray.
  return byteArray;
};

var PATH = {
  isAbs: path => path.charAt(0) === "/",
  splitPath: filename => {
    var splitPathRe = /^(\/?|)([\s\S]*?)((?:\.{1,2}|[^\/]+?|)(\.[^.\/]*|))(?:[\/]*)$/;
    return splitPathRe.exec(filename).slice(1);
  },
  normalizeArray: (parts, allowAboveRoot) => {
    // if the path tries to go above the root, `up` ends up > 0
    var up = 0;
    for (var i = parts.length - 1; i >= 0; i--) {
      var last = parts[i];
      if (last === ".") {
        parts.splice(i, 1);
      } else if (last === "..") {
        parts.splice(i, 1);
        up++;
      } else if (up) {
        parts.splice(i, 1);
        up--;
      }
    }
    // if the path is allowed to go above the root, restore leading ..s
    if (allowAboveRoot) {
      for (;up; up--) {
        parts.unshift("..");
      }
    }
    return parts;
  },
  normalize: path => {
    var isAbsolute = PATH.isAbs(path), trailingSlash = path.slice(-1) === "/";
    // Normalize the path
    path = PATH.normalizeArray(path.split("/").filter(p => !!p), !isAbsolute).join("/");
    if (!path && !isAbsolute) {
      path = ".";
    }
    if (path && trailingSlash) {
      path += "/";
    }
    return (isAbsolute ? "/" : "") + path;
  },
  dirname: path => {
    var result = PATH.splitPath(path), root = result[0], dir = result[1];
    if (!root && !dir) {
      // No dirname whatsoever
      return ".";
    }
    if (dir) {
      // It has a dirname, strip trailing slash
      dir = dir.slice(0, -1);
    }
    return root + dir;
  },
  basename: path => path && path.match(/([^\/]+|\/)\/*$/)[1],
  join: (...paths) => PATH.normalize(paths.join("/")),
  join2: (l, r) => PATH.normalize(l + "/" + r)
};

var PATH_FS = {
  resolve: (...args) => {
    var resolvedPath = "", resolvedAbsolute = false;
    for (var i = args.length - 1; i >= -1 && !resolvedAbsolute; i--) {
      var path = (i >= 0) ? args[i] : FS.cwd();
      // Skip empty and invalid entries
      if (typeof path !== "string") {
        throw new TypeError("Arguments to path.resolve must be strings");
      } else if (!path) {
        return "";
      }
      resolvedPath = path + "/" + resolvedPath;
      resolvedAbsolute = PATH.isAbs(path);
    }
    // At this point the path should be resolved to a full absolute path, but
    // handle relative paths to be safe (might happen when process.cwd() fails)
    resolvedPath = PATH.normalizeArray(resolvedPath.split("/").filter(p => !!p), !resolvedAbsolute).join("/");
    return ((resolvedAbsolute ? "/" : "") + resolvedPath) || ".";
  },
  relative: (from, to) => {
    from = PATH_FS.resolve(from).slice(1);
    to = PATH_FS.resolve(to).slice(1);
    function trim(arr) {
      var start = 0;
      for (;start < arr.length; start++) {
        if (arr[start] !== "") break;
      }
      var end = arr.length - 1;
      for (;end >= 0; end--) {
        if (arr[end] !== "") break;
      }
      if (start > end) return [];
      return arr.slice(start, end - start + 1);
    }
    var fromParts = trim(from.split("/"));
    var toParts = trim(to.split("/"));
    var length = Math.min(fromParts.length, toParts.length);
    var samePartsLength = length;
    for (var i = 0; i < length; i++) {
      if (fromParts[i] !== toParts[i]) {
        samePartsLength = i;
        break;
      }
    }
    var outputParts = [];
    for (var i = samePartsLength; i < fromParts.length; i++) {
      outputParts.push("..");
    }
    outputParts = outputParts.concat(toParts.slice(samePartsLength));
    return outputParts.join("/");
  }
};

var dependenciesPromise = null;

var dependenciesPromiseResolve = null;

var resolveRunDependencies = async () => dependenciesPromise;

var runDependencies = 0;

var removeRunDependency = id => {
  runDependencies--;
  Module["monitorRunDependencies"]?.(runDependencies);
  if (!runDependencies) {
    dependenciesPromiseResolve();
  }
};

var addRunDependency = id => {
  if (!runDependencies) {
    dependenciesPromise = new Promise(resolve => dependenciesPromiseResolve = resolve);
  }
  runDependencies++;
  Module["monitorRunDependencies"]?.(runDependencies);
};

var asyncLoad = async url => {
  var arrayBuffer = await readAsync(url);
  return new Uint8Array(arrayBuffer);
};

var getUniqueRunDependency = id => id;

var FS_preloadFile = async (parent, name, url, canRead = undefined, canWrite = undefined, dontCreateFile = undefined, canOwn = undefined, preFinish = undefined) => {
  // TODO we should allow people to just pass in a complete filename instead
  // of parent and name being that we just join them anyways
  var fullname = name ? PATH_FS.resolve(PATH.join2(parent, name)) : parent;
  var dep = getUniqueRunDependency(`cp ${fullname}`);
  // might have several active requests for the same fullname
  addRunDependency(dep);
  try {
    var byteArray = url;
    if (typeof url === "string") {
      byteArray = await asyncLoad(url);
    }
    byteArray = await FS_handledByPreloadPlugin(byteArray, fullname);
    preFinish?.();
    if (!dontCreateFile) {
      FS_createDataFile(parent, name, byteArray, canRead, canWrite, canOwn);
    }
  } finally {
    removeRunDependency(dep);
  }
};

var FS_createPreloadedFile = (parent, name, url, canRead = undefined, canWrite = undefined, onload = undefined, onerror = undefined, dontCreateFile = undefined, canOwn = undefined, preFinish = undefined) => {
  FS_preloadFile(parent, name, url, canRead, canWrite, dontCreateFile, canOwn, preFinish).then(onload).catch(onerror);
};

var lengthBytesUTF8 = str => {
  var len = 0;
  for (var i = 0; i < str.length; ++i) {
    var u = str.codePointAt(i);
    if (u <= 127) {
      len++;
    } else if (u <= 2047) {
      len += 2;
    } else if (u <= 65535) {
      len += 3;
    } else {
      len += 4;
      // Gotcha: if codePoint is over 0xFFFF, it is represented as a surrogate pair in UTF-16.
      // We need to manually skip over the second code unit for correct iteration.
      i++;
    }
  }
  return len;
};

var stringToUTF8Array = (str, heap, outIdx, maxBytesToWrite) => {
  // Parameter maxBytesToWrite is not optional. Negative values, 0, null,
  // undefined and false each don't write out any bytes.
  if (!(maxBytesToWrite > 0)) return 0;
  var startIdx = outIdx;
  var endIdx = outIdx + maxBytesToWrite - 1;
  // -1 for string null terminator.
  for (var i = 0; i < str.length; ++i) {
    // For UTF8 byte structure, see http://en.wikipedia.org/wiki/UTF-8#Description
    // and https://www.ietf.org/rfc/rfc2279.txt
    // and https://tools.ietf.org/html/rfc3629
    var u = str.codePointAt(i);
    if (u <= 127) {
      if (outIdx >= endIdx) break;
      heap[outIdx++] = u;
    } else if (u <= 2047) {
      if (outIdx + 1 >= endIdx) break;
      heap[outIdx++] = 192 | (u >> 6);
      heap[outIdx++] = 128 | (u & 63);
    } else if (u <= 65535) {
      if (outIdx + 2 >= endIdx) break;
      heap[outIdx++] = 224 | (u >> 12);
      heap[outIdx++] = 128 | ((u >> 6) & 63);
      heap[outIdx++] = 128 | (u & 63);
    } else {
      if (outIdx + 3 >= endIdx) break;
      heap[outIdx++] = 240 | (u >> 18);
      heap[outIdx++] = 128 | ((u >> 12) & 63);
      heap[outIdx++] = 128 | ((u >> 6) & 63);
      heap[outIdx++] = 128 | (u & 63);
      // Gotcha: if codePoint is over 0xFFFF, it is represented as a surrogate pair in UTF-16.
      // We need to manually skip over the second code unit for correct iteration.
      i++;
    }
  }
  // Null-terminate the pointer to the buffer.
  heap[outIdx] = 0;
  return outIdx - startIdx;
};

/** @type {function(string, boolean=, number=)} */ var intArrayFromString = (stringy, dontAddNull, length) => {
  var len = length > 0 ? length : lengthBytesUTF8(stringy) + 1;
  var u8array = new Array(len);
  var numBytesWritten = stringToUTF8Array(stringy, u8array, 0, u8array.length);
  if (dontAddNull) u8array.length = numBytesWritten;
  return u8array;
};

var FS_fileDataToTypedArray = data => {
  if (typeof data === "string") {
    data = intArrayFromString(data, true);
  }
  if (!data.subarray) {
    data = new Uint8Array(data);
  }
  return data;
};

const S_IRUGO = 292;

const S_IWUGO = 146;

const S_IXUGO = 73;

var FS_getMode = (canRead, canWrite) => {
  var mode = 0;
  if (canRead) mode |= S_IRUGO | S_IXUGO;
  if (canWrite) mode |= S_IWUGO;
  return mode;
};

const O_APPEND = 1024;

const O_CREAT = 64;

const O_RDONLY = 0;

const O_RDWR = 2;

const O_TRUNC = 512;

const O_WRONLY = 1;

var FS_modeStringToFlags = str => {
  if (typeof str !== "string") return str;
  var flagModes = {
    "r": O_RDONLY,
    "r+": O_RDWR,
    "w": O_TRUNC | O_CREAT | O_WRONLY,
    "w+": O_TRUNC | O_CREAT | O_RDWR,
    "a": O_APPEND | O_CREAT | O_WRONLY,
    "a+": O_APPEND | O_CREAT | O_RDWR
  };
  var flags = flagModes[str];
  if (typeof flags === "undefined") {
    throw new Error(`Unknown file open mode: ${str}`);
  }
  return flags;
};

const IDBFS_DB_STORE_NAME = "FILE_DATA";

const IDBFS_DB_VERSION = 21;

const MAP_PRIVATE = 2;

const SEEK_CUR = 1;

const SEEK_END = 2;

const S_IFDIR = 16384;

const S_IFLNK = 40960;

const S_IRWXUGO = 511;

var mmapAlloc = size => {
  abort();
};

var MEMFS = {
  ops_table: null,
  mount(mount) {
    return MEMFS.createNode(null, "/", S_IFDIR | S_IRWXUGO, 0);
  },
  createNode(parent, name, mode, dev = undefined) {
    if (FS.isBlkdev(mode) || FS.isFIFO(mode)) {
      // not supported
      throw new FS.ErrnoError(EPERM);
    }
    MEMFS.ops_table ||= {
      dir: {
        node: {
          getattr: MEMFS.node_ops.getattr,
          setattr: MEMFS.node_ops.setattr,
          lookup: MEMFS.node_ops.lookup,
          mknod: MEMFS.node_ops.mknod,
          rename: MEMFS.node_ops.rename,
          unlink: MEMFS.node_ops.unlink,
          rmdir: MEMFS.node_ops.rmdir,
          readdir: MEMFS.node_ops.readdir,
          symlink: MEMFS.node_ops.symlink
        },
        stream: {
          llseek: MEMFS.stream_ops.llseek
        }
      },
      file: {
        node: {
          getattr: MEMFS.node_ops.getattr,
          setattr: MEMFS.node_ops.setattr
        },
        stream: {
          llseek: MEMFS.stream_ops.llseek,
          read: MEMFS.stream_ops.read,
          write: MEMFS.stream_ops.write,
          mmap: MEMFS.stream_ops.mmap,
          msync: MEMFS.stream_ops.msync
        }
      },
      link: {
        node: {
          getattr: MEMFS.node_ops.getattr,
          setattr: MEMFS.node_ops.setattr,
          readlink: MEMFS.node_ops.readlink
        },
        stream: {}
      },
      chrdev: {
        node: {
          getattr: MEMFS.node_ops.getattr,
          setattr: MEMFS.node_ops.setattr
        },
        stream: FS.chrdev_stream_ops
      }
    };
    var node = FS.createNode(parent, name, mode, dev);
    if (FS.isDir(node.mode)) {
      node.node_ops = MEMFS.ops_table.dir.node;
      node.stream_ops = MEMFS.ops_table.dir.stream;
      node.contents = {};
    } else if (FS.isFile(node.mode)) {
      node.node_ops = MEMFS.ops_table.file.node;
      node.stream_ops = MEMFS.ops_table.file.stream;
      // The actual number of bytes used in the typed array, as opposed to
      // contents.length which gives the whole capacity.
      node.usedBytes = 0;
      // The byte data of the file is stored in a typed array.
      // Note: typed arrays are not resizable like normal JS arrays are, so
      // there is a small penalty involved for appending file writes that
      // continuously grow a file similar to std::vector capacity vs used.
      node.contents = MEMFS.emptyFileContents ??= new Uint8Array(0);
    } else if (FS.isLink(node.mode)) {
      node.node_ops = MEMFS.ops_table.link.node;
      node.stream_ops = MEMFS.ops_table.link.stream;
    } else if (FS.isChrdev(node.mode)) {
      node.node_ops = MEMFS.ops_table.chrdev.node;
      node.stream_ops = MEMFS.ops_table.chrdev.stream;
    }
    node.atime = node.mtime = node.ctime = Date.now();
    // add the new node to the parent
    if (parent) {
      parent.contents[name] = node;
      parent.atime = parent.mtime = parent.ctime = node.atime;
    }
    return node;
  },
  getFileDataAsTypedArray(node) {
    return node.contents.subarray(0, node.usedBytes);
  },
  expandFileStorage(node, newCapacity) {
    var prevCapacity = node.contents.length;
    if (prevCapacity >= newCapacity) return;
    // No need to expand, the storage was already large enough.
    // Don't expand strictly to the given requested limit if it's only a very
    // small increase, but instead geometrically grow capacity.
    // For small filesizes (<1MB), perform size*2 geometric increase, but for
    // large sizes, do a much more conservative size*1.125 increase to avoid
    // overshooting the allocation cap by a very large margin.
    const CAPACITY_DOUBLING_MAX = 1024 * 1024;
    newCapacity = Math.max(newCapacity, (prevCapacity * (prevCapacity < CAPACITY_DOUBLING_MAX ? 2 : 1.125)) >>> 0);
    if (prevCapacity) newCapacity = Math.max(newCapacity, 256);
    // At minimum allocate 256b for each file when expanding.
    var oldContents = MEMFS.getFileDataAsTypedArray(node);
    node.contents = new Uint8Array(newCapacity);
    // Allocate new storage.
    node.contents.set(oldContents);
  },
  resizeFileStorage(node, newSize) {
    if (node.usedBytes == newSize) return;
    var oldContents = node.contents;
    node.contents = new Uint8Array(newSize);
    // Allocate new storage.
    node.contents.set(oldContents.subarray(0, Math.min(newSize, node.usedBytes)));
    // Copy old data over to the new storage.
    node.usedBytes = newSize;
  },
  node_ops: {
    getattr(node) {
      var attr = {};
      // device numbers reuse inode numbers.
      attr.dev = FS.isChrdev(node.mode) ? node.id : 1;
      attr.ino = node.id;
      attr.mode = node.mode;
      attr.nlink = 1;
      attr.uid = 0;
      attr.gid = 0;
      attr.rdev = node.rdev;
      if (FS.isDir(node.mode)) {
        attr.size = 4096;
      } else if (FS.isFile(node.mode)) {
        attr.size = node.usedBytes;
      } else if (FS.isLink(node.mode)) {
        attr.size = node.link.length;
      } else {
        attr.size = 0;
      }
      attr.atime = new Date(node.atime);
      attr.mtime = new Date(node.mtime);
      attr.ctime = new Date(node.ctime);
      // NOTE: In our implementation, st_blocks = Math.ceil(st_size/st_blksize),
      //       but this is not required by the standard.
      attr.blksize = 4096;
      attr.blocks = Math.ceil(attr.size / attr.blksize);
      return attr;
    },
    setattr(node, attr) {
      for (const key of [ "mode", "atime", "mtime", "ctime" ]) {
        if (attr[key] != null) {
          node[key] = attr[key];
        }
      }
      if (attr.size !== undefined) {
        MEMFS.resizeFileStorage(node, attr.size);
      }
    },
    lookup(parent, name) {
      // This error may happen quite a bit. To avoid overhead we reuse it (and
      // suffer a lack of stack info).
      if (!MEMFS.doesNotExistError) {
        MEMFS.doesNotExistError = new FS.ErrnoError(ENOENT);
        /** @suppress {checkTypes} */ MEMFS.doesNotExistError.stack = "<generic error, no stack>";
      }
      throw MEMFS.doesNotExistError;
    },
    mknod(parent, name, mode, dev = undefined) {
      return MEMFS.createNode(parent, name, mode, dev);
    },
    rename(old_node, new_dir, new_name) {
      var new_node;
      try {
        new_node = FS.lookupNode(new_dir, new_name);
      } catch (e) {}
      if (new_node && FS.isDir(old_node.mode)) {
        // if we're overwriting a directory at new_name, make sure it's empty.
        for (var i in new_node.contents) {
          throw new FS.ErrnoError(ENOTEMPTY);
        }
      }
      // do the internal rewiring
      delete old_node.parent.contents[old_node.name];
      new_dir.contents[new_name] = old_node;
      old_node.name = new_name;
      new_dir.ctime = new_dir.mtime = old_node.parent.ctime = old_node.parent.mtime = Date.now();
    },
    unlink(parent, name) {
      delete parent.contents[name];
      parent.ctime = parent.mtime = Date.now();
    },
    rmdir(parent, name) {
      var node = FS.lookupNode(parent, name);
      for (var i in node.contents) {
        throw new FS.ErrnoError(ENOTEMPTY);
      }
      delete parent.contents[name];
      parent.ctime = parent.mtime = Date.now();
    },
    readdir(node) {
      return [ ".", "..", ...Object.keys(node.contents) ];
    },
    symlink(parent, newname, oldpath) {
      var node = MEMFS.createNode(parent, newname, S_IRWXUGO | S_IFLNK, 0);
      node.link = oldpath;
      return node;
    },
    readlink(node) {
      if (!FS.isLink(node.mode)) {
        throw new FS.ErrnoError(EINVAL);
      }
      return node.link;
    }
  },
  stream_ops: {
    read(stream, buffer, offset, length, position) {
      var contents = stream.node.contents;
      if (position >= stream.node.usedBytes) return 0;
      var size = Math.min(stream.node.usedBytes - position, length);
      buffer.set(contents.subarray(position, position + size), offset);
      return size;
    },
    write(stream, buffer, offset, length, position, canOwn) {
      // If the buffer is located in main memory (HEAP), and if
      // memory can grow, we can't hold on to references of the
      // memory buffer, as they may get invalidated. That means we
      // need to copy its contents.
      if (buffer.buffer === HEAP8.buffer) {
        canOwn = false;
      }
      if (!length) return 0;
      var node = stream.node;
      node.mtime = node.ctime = Date.now();
      if (canOwn) {
        node.contents = buffer.subarray(offset, offset + length);
        node.usedBytes = length;
      } else if (!node.usedBytes && !position) {
        // If this is a simple first write to an empty file, do a fast set since we don't need to care about old data.
        node.contents = buffer.slice(offset, offset + length);
        node.usedBytes = length;
      } else {
        MEMFS.expandFileStorage(node, position + length);
        // Use typed array write which is available.
        node.contents.set(buffer.subarray(offset, offset + length), position);
        node.usedBytes = Math.max(node.usedBytes, position + length);
      }
      return length;
    },
    llseek(stream, offset, whence) {
      var position = offset;
      if (whence === SEEK_CUR) {
        position += stream.position;
      } else if (whence === SEEK_END) {
        if (FS.isFile(stream.node.mode)) {
          position += stream.node.usedBytes;
        }
      }
      if (position < 0) {
        throw new FS.ErrnoError(EINVAL);
      }
      return position;
    },
    mmap(stream, length, position, prot, flags) {
      if (!FS.isFile(stream.node.mode)) {
        throw new FS.ErrnoError(ENODEV);
      }
      var ptr;
      var allocated;
      var contents = stream.node.contents;
      // Only make a new copy when MAP_PRIVATE is specified.
      if (!(flags & MAP_PRIVATE) && contents.buffer === HEAP8.buffer) {
        // We can't emulate MAP_SHARED when the file is not backed by the
        // buffer we're mapping to (e.g. the HEAP buffer).
        allocated = false;
        ptr = contents.byteOffset;
      } else {
        allocated = true;
        ptr = mmapAlloc(length);
        if (!ptr) {
          throw new FS.ErrnoError(ENOMEM);
        }
        if (contents) {
          // Try to avoid unnecessary slices.
          if (position > 0 || position + length < contents.length) {
            if (contents.subarray) {
              contents = contents.subarray(position, position + length);
            } else {
              contents = contents.slice(position, position + length);
            }
          }
          HEAP8.set(contents, ptr);
        }
      }
      return {
        ptr,
        allocated
      };
    },
    msync(stream, buffer, offset, length, mmapFlags) {
      MEMFS.stream_ops.write(stream, buffer, 0, length, offset, false);
      // should we check if bytesWritten and length are the same?
      return 0;
    }
  }
};

var IDBFS = {
  dbs: new Map,
  indexedDB: () => indexedDB,
  queuePersist: mount => {
    function onPersistComplete() {
      if (mount.idbPersistState === "again") startPersist(); else {
        mount.idbPersistState = 0;
        // Otherwise reset sync state back to idle to wait for a new sync later
        IDBFS.onAutoPersistStateChanged?.(false);
      }
    }
    function startPersist() {
      mount.idbPersistState = "idb";
      // Mark that we are currently running a sync operation
      IDBFS.onAutoPersistStateChanged?.(true);
      IDBFS.syncfs(mount, /*populate:*/ false, onPersistComplete);
    }
    if (!mount.idbPersistState) {
      // Programs typically write/copy/move multiple files in the in-memory
      // filesystem within a single app frame, so when a filesystem sync
      // command is triggered, do not start it immediately, but only after
      // the current frame is finished. This way all the modified files
      // inside the main loop tick will be batched up to the same sync.
      mount.idbPersistState = setTimeout(startPersist, 0);
    } else if (mount.idbPersistState === "idb") {
      // There is an active IndexedDB sync operation in-flight, but we now
      // have accumulated more files to sync. We should therefore queue up
      // a new sync after the current one finishes so that all writes
      // will be properly persisted.
      mount.idbPersistState = "again";
    }
  },
  mount: mount => {
    // reuse core MEMFS functionality
    var mnt = MEMFS.mount(mount);
    // If the automatic IDBFS persistence option has been selected, then automatically persist
    // all modifications to the filesystem as they occur.
    if (mount?.opts?.autoPersist) {
      mount.idbPersistState = 0;
      // IndexedDB sync starts in idle state
      var memfs_node_ops = mnt.node_ops;
      mnt.node_ops = {
        ...mnt.node_ops
      };
      // Clone node_ops to inject write tracking
      mnt.node_ops.mknod = (parent, name, mode, dev) => {
        var node = memfs_node_ops.mknod(parent, name, mode, dev);
        // Propagate injected node_ops to the newly created child node
        node.node_ops = mnt.node_ops;
        // Remember for each IDBFS node which IDBFS mount point they came from so we know which mount to persist on modification.
        node.idbfs_mount = mnt.mount;
        // Remember original MEMFS stream_ops for this node
        node.memfs_stream_ops = node.stream_ops;
        // Clone stream_ops to inject write tracking
        node.stream_ops = {
          ...node.stream_ops
        };
        // Track all file writes
        node.stream_ops.write = (stream, buffer, offset, length, position, canOwn) => {
          // This file has been modified, we must persist IndexedDB when this file closes
          stream.node.isModified = true;
          return node.memfs_stream_ops.write(stream, buffer, offset, length, position, canOwn);
        };
        // Persist IndexedDB on file close
        node.stream_ops.close = stream => {
          var n = stream.node;
          if (n.isModified) {
            IDBFS.queuePersist(n.idbfs_mount);
            n.isModified = false;
          }
          if (n.memfs_stream_ops.close) return n.memfs_stream_ops.close(stream);
        };
        // Persist the node we just created to IndexedDB
        IDBFS.queuePersist(mnt.mount);
        return node;
      };
      // Also kick off persisting the filesystem on other operations that modify the filesystem.
      mnt.node_ops.rmdir = (...args) => (IDBFS.queuePersist(mnt.mount), memfs_node_ops.rmdir(...args));
      mnt.node_ops.symlink = (...args) => (IDBFS.queuePersist(mnt.mount), memfs_node_ops.symlink(...args));
      mnt.node_ops.unlink = (...args) => (IDBFS.queuePersist(mnt.mount), memfs_node_ops.unlink(...args));
      mnt.node_ops.rename = (...args) => (IDBFS.queuePersist(mnt.mount), memfs_node_ops.rename(...args));
    }
    return mnt;
  },
  syncfs: (mount, populate, callback) => {
    IDBFS.getLocalSet(mount, (err, local) => {
      if (err) return callback(err);
      IDBFS.getRemoteSet(mount, (err, remote) => {
        if (err) return callback(err);
        var src = populate ? remote : local;
        var dst = populate ? local : remote;
        IDBFS.reconcile(src, dst, callback);
      });
    });
  },
  quit: () => {
    for (var value of IDBFS.dbs.values()) {
      value.close();
    }
    IDBFS.dbs.clear();
  },
  getDB: (name, callback) => {
    // check the cache first
    var db = IDBFS.dbs.get(name);
    if (db) {
      return callback(null, db);
    }
    var req;
    try {
      req = IDBFS.indexedDB().open(name, IDBFS_DB_VERSION);
    } catch (e) {
      return callback(e);
    }
    if (!req) {
      return callback("Unable to connect to IndexedDB");
    }
    req.onupgradeneeded = e => {
      var db = /** @type {IDBDatabase} */ (e.target.result);
      var transaction = e.target.transaction;
      var fileStore;
      if (db.objectStoreNames.contains(IDBFS_DB_STORE_NAME)) {
        fileStore = transaction.objectStore(IDBFS_DB_STORE_NAME);
      } else {
        fileStore = db.createObjectStore(IDBFS_DB_STORE_NAME);
      }
      if (!fileStore.indexNames.contains("timestamp")) {
        fileStore.createIndex("timestamp", "timestamp", {
          unique: false
        });
      }
    };
    req.onsuccess = () => {
      db = /** @type {IDBDatabase} */ (req.result);
      // add to the cache
      IDBFS.dbs.set(name, db);
      callback(null, db);
    };
    req.onerror = e => {
      callback(e.target.error);
      e.preventDefault();
    };
  },
  getLocalSet: (mount, callback) => {
    var entries = new Map;
    function isRealDir(p) {
      return p !== "." && p !== "..";
    }
    function toAbsolute(root) {
      return p => PATH.join2(root, p);
    }
    var check = FS.readdir(mount.mountpoint).filter(isRealDir).map(toAbsolute(mount.mountpoint));
    while (check.length) {
      var path = check.pop();
      var stat;
      try {
        stat = FS.lstat(path);
      } catch (e) {
        return callback(e);
      }
      if (FS.isDir(stat.mode)) {
        check.push(...FS.readdir(path).filter(isRealDir).map(toAbsolute(path)));
      }
      entries.set(path, {
        "timestamp": stat.mtime
      });
    }
    return callback(null, {
      type: "local",
      entries
    });
  },
  getRemoteSet: (mount, callback) => {
    var entries = new Map;
    IDBFS.getDB(mount.mountpoint, (err, db) => {
      if (err) return callback(err);
      try {
        var transaction = db.transaction([ IDBFS_DB_STORE_NAME ], "readonly");
        transaction.onerror = e => {
          callback(e.target.error);
          e.preventDefault();
        };
        var store = transaction.objectStore(IDBFS_DB_STORE_NAME);
        var index = store.index("timestamp");
        index.openKeyCursor().onsuccess = event => {
          var cursor = event.target.result;
          if (!cursor) {
            return callback(null, {
              type: "remote",
              db,
              entries
            });
          }
          entries.set(cursor.primaryKey, {
            "timestamp": cursor.key
          });
          cursor.continue();
        };
      } catch (e) {
        return callback(e);
      }
    });
  },
  loadLocalEntry: (path, callback) => {
    var stat, node;
    try {
      var lookup = FS.lookupPath(path);
      node = lookup.node;
      stat = FS.lstat(path);
    } catch (e) {
      return callback(e);
    }
    if (FS.isDir(stat.mode)) {
      return callback(null, {
        "timestamp": stat.mtime,
        "mode": stat.mode
      });
    } else if (FS.isLink(stat.mode)) {
      return callback(null, {
        "timestamp": stat.mtime,
        "mode": stat.mode,
        "link": node.link
      });
    } else if (FS.isFile(stat.mode)) {
      // Performance consideration: storing a normal JavaScript array to a IndexedDB is much slower than storing a typed array.
      // Therefore always convert the file contents to a typed array first before writing the data to IndexedDB.
      node.contents = MEMFS.getFileDataAsTypedArray(node);
      return callback(null, {
        "timestamp": stat.mtime,
        "mode": stat.mode,
        "contents": node.contents
      });
    } else {
      return callback(new Error("node type not supported"));
    }
  },
  storeLocalEntry: (path, entry, callback) => {
    try {
      if (FS.isDir(entry["mode"])) {
        FS.mkdirTree(path, entry["mode"]);
      } else if (FS.isLink(entry["mode"])) {
        FS.symlink(entry["link"], path);
      } else if (FS.isFile(entry["mode"])) {
        FS.writeFile(path, entry["contents"], {
          canOwn: true
        });
      } else {
        return callback(new Error("node type not supported"));
      }
      FS.chmod(path, entry["mode"]);
      FS.utime(path, entry["timestamp"], entry["timestamp"]);
    } catch (e) {
      return callback(e);
    }
    callback(null);
  },
  removeLocalEntry: (path, callback) => {
    try {
      var stat = FS.lstat(path);
      if (FS.isDir(stat.mode)) {
        FS.rmdir(path);
      } else {
        FS.unlink(path);
      }
    } catch (e) {
      return callback(e);
    }
    callback(null);
  },
  loadRemoteEntry: (store, path, callback) => {
    var req = store.get(path);
    req.onsuccess = event => callback(null, event.target.result);
    req.onerror = e => {
      callback(e.target.error);
      e.preventDefault();
    };
  },
  storeRemoteEntry: (store, path, entry, callback) => {
    try {
      var req = store.put(entry, path);
    } catch (e) {
      callback(e);
      return;
    }
    req.onsuccess = event => callback();
    req.onerror = e => {
      callback(e.target.error);
      e.preventDefault();
    };
  },
  removeRemoteEntry: (store, path, callback) => {
    var req = store.delete(path);
    req.onsuccess = event => callback();
    req.onerror = e => {
      callback(e.target.error);
      e.preventDefault();
    };
  },
  reconcile: (src, dst, callback) => {
    var total = 0;
    var create = [];
    for (var [key, e] of src.entries) {
      var e2 = dst.entries.get(key);
      if (!e2 || e["timestamp"].getTime() != e2["timestamp"].getTime()) {
        create.push(key);
        total++;
      }
    }
    var remove = [];
    for (var key of dst.entries.keys()) {
      if (!src.entries.has(key)) {
        remove.push(key);
        total++;
      }
    }
    if (!total) {
      return callback(null);
    }
    var errored = false;
    var db = src.type === "remote" ? src.db : dst.db;
    var transaction = db.transaction([ IDBFS_DB_STORE_NAME ], "readwrite");
    var store = transaction.objectStore(IDBFS_DB_STORE_NAME);
    function done(err) {
      if (err && !errored) {
        errored = true;
        return callback(err);
      }
    }
    // transaction may abort if (for example) there is a QuotaExceededError
    transaction.onerror = transaction.onabort = e => {
      done(e.target.error);
      e.preventDefault();
    };
    transaction.oncomplete = e => {
      if (!errored) {
        callback(null);
      }
    };
    // sort paths in ascending order so directory entries are created
    // before the files inside them
    for (const path of create.sort()) {
      if (dst.type === "local") {
        IDBFS.loadRemoteEntry(store, path, (err, entry) => {
          if (err) return done(err);
          IDBFS.storeLocalEntry(path, entry, done);
        });
      } else {
        IDBFS.loadLocalEntry(path, (err, entry) => {
          if (err) return done(err);
          IDBFS.storeRemoteEntry(store, path, entry, done);
        });
      }
    }
    // sort paths in descending order so files are deleted before their
    // parent directories
    for (var path of remove.sort().reverse()) {
      if (dst.type === "local") {
        IDBFS.removeLocalEntry(path, done);
      } else {
        IDBFS.removeRemoteEntry(store, path, done);
      }
    }
  }
};

const NAME_MAX = 255;

const O_ACCMODE = 2097155;

const O_DIRECTORY = 65536;

const O_EXCL = 128;

const O_NOFOLLOW = 131072;

const POLLNVAL = 32;

const PROT_WRITE = 2;

const SEEK_SET = 0;

const SYMLOOP_MAX = 40;

const S_IALLUGO = 4095;

const S_IFBLK = 24576;

const S_IFCHR = 8192;

const S_IFIFO = 4096;

const S_IFMT = 61440;

const S_IFREG = 32768;

const S_IFSOCK = 49152;

const S_ISVTX = 512;

const B38400 = 15;

const CREAD = 128;

const CSIZE = 48;

const ECHO = 8;

const ECHOCTL = 512;

const ECHOE = 16;

const ECHOK = 32;

const ECHOKE = 2048;

const ENXIO = 60;

var FS_stdin_getChar_buffer = [];

var FS_stdin_getChar = () => {
  if (!FS_stdin_getChar_buffer.length) {
    var result = null;
    if (ENVIRONMENT_IS_NODE) {
      // we will read data by chunks of BUFSIZE
      var BUFSIZE = 256;
      var buf = Buffer.alloc(BUFSIZE);
      var bytesRead = 0;
      try {
        bytesRead = fs.readSync(process.stdin.fd, buf, 0, BUFSIZE);
      } catch (e) {
        // Cross-platform differences: on Windows, reading EOF throws an
        // exception, but on other OSes, reading EOF returns 0. Uniformize
        // behavior by treating the EOF exception to return 0.
        if (e.toString().includes("EOF")) bytesRead = 0; else throw e;
      }
      if (bytesRead > 0) {
        result = buf.toString("utf-8", 0, bytesRead);
      }
    } else if (globalThis.window?.prompt) {
      // Browser.
      result = window.prompt("Input: ");
      // returns null on cancel
      if (result !== null) {
        result += "\n";
      }
    } else {}
    if (!result) {
      return null;
    }
    FS_stdin_getChar_buffer = intArrayFromString(result, true);
  }
  return FS_stdin_getChar_buffer.shift();
};

const ICANON = 2;

const ICRNL = 256;

const IEXTEN = 32768;

const IMAXBEL = 8192;

const ISIG = 1;

const IUTF8 = 16384;

const IXON = 1024;

const ONLCR = 4;

const OPOST = 1;

var UTF8Decoder = globalThis.TextDecoder && new TextDecoder;

/**
   * heapOrArray is either a regular array, or a JavaScript typed array view.
   * @param {number} idx
   * @param {number=} maxBytesToRead
   * @param {boolean=} ignoreNul
   * @return {number}
   */ var findStringEnd = (heapOrArray, idx, maxBytesToRead, ignoreNul) => {
  var maxIdx = idx + maxBytesToRead;
  if (ignoreNul) return maxIdx;
  // TextDecoder needs to know the byte length in advance, it doesn't stop on
  // null terminator by itself.
  // As a tiny code save trick, compare idx against maxIdx using a negation,
  // so that maxBytesToRead=undefined/NaN means Infinity.
  while (heapOrArray[idx] && !(idx >= maxIdx)) ++idx;
  return idx;
};

/**
   * Given a pointer 'idx' to a null-terminated UTF8-encoded string in the given
   * array that contains uint8 values, returns a copy of that string as a
   * Javascript String object.
   * heapOrArray is either a regular array, or a JavaScript typed array view.
   * @param {number=} idx
   * @param {number=} maxBytesToRead
   * @param {boolean=} ignoreNul - If true, the function will not stop on a NUL character.
   * @return {string}
   */ var UTF8ArrayToString = (heapOrArray, idx = 0, maxBytesToRead, ignoreNul) => {
  var endPtr = findStringEnd(heapOrArray, idx, maxBytesToRead, ignoreNul);
  // When using conditional TextDecoder, skip it for short strings as the overhead of the native call is not worth it.
  if (endPtr - idx > 16 && heapOrArray.buffer && UTF8Decoder) {
    return UTF8Decoder.decode(heapOrArray.subarray(idx, endPtr));
  }
  var str = "";
  while (idx < endPtr) {
    // For UTF8 byte structure, see:
    // http://en.wikipedia.org/wiki/UTF-8#Description
    // https://www.ietf.org/rfc/rfc2279.txt
    // https://tools.ietf.org/html/rfc3629
    var u0 = heapOrArray[idx++];
    if (!(u0 & 128)) {
      str += String.fromCharCode(u0);
      continue;
    }
    var u1 = heapOrArray[idx++] & 63;
    if ((u0 & 224) == 192) {
      str += String.fromCharCode(((u0 & 31) << 6) | u1);
      continue;
    }
    var u2 = heapOrArray[idx++] & 63;
    if ((u0 & 240) == 224) {
      u0 = ((u0 & 15) << 12) | (u1 << 6) | u2;
    } else {
      u0 = ((u0 & 7) << 18) | (u1 << 12) | (u2 << 6) | (heapOrArray[idx++] & 63);
    }
    if (u0 < 65536) {
      str += String.fromCharCode(u0);
    } else {
      var ch = u0 - 65536;
      str += String.fromCharCode(55296 | (ch >> 10), 56320 | (ch & 1023));
    }
  }
  return str;
};

var TTY = {
  ttys: [],
  init() {},
  shutdown() {},
  register(dev, ops) {
    TTY.ttys[dev] = {
      input: [],
      output: [],
      ops
    };
    FS.registerDevice(dev, TTY.stream_ops);
  },
  stream_ops: {
    open(stream) {
      var tty = TTY.ttys[stream.node.rdev];
      if (!tty) {
        throw new FS.ErrnoError(ENODEV);
      }
      stream.tty = tty;
      stream.seekable = false;
    },
    close(stream) {
      // flush any pending line data
      stream.tty.ops.fsync(stream.tty);
    },
    fsync(stream) {
      stream.tty.ops.fsync(stream.tty);
    },
    read(stream, buffer, offset, length, pos) {
      if (!stream.tty || !stream.tty.ops.get_char) {
        throw new FS.ErrnoError(ENXIO);
      }
      var bytesRead = 0;
      for (var i = 0; i < length; i++) {
        var result;
        try {
          result = stream.tty.ops.get_char(stream.tty);
        } catch (e) {
          throw new FS.ErrnoError(EIO);
        }
        if (result === undefined && !bytesRead) {
          throw new FS.ErrnoError(EAGAIN);
        }
        if (result === null || result === undefined) break;
        bytesRead++;
        buffer[offset + i] = result;
        // We currently only support canonical mode (ICANON), where
        // read(2) returns as soon as a line delimiter is read.
        if (result === 10) break;
      }
      if (bytesRead) {
        stream.node.atime = Date.now();
      }
      return bytesRead;
    },
    write(stream, buffer, offset, length, pos) {
      if (!stream.tty || !stream.tty.ops.put_char) {
        throw new FS.ErrnoError(ENXIO);
      }
      try {
        for (var i = 0; i < length; i++) {
          stream.tty.ops.put_char(stream.tty, buffer[offset + i]);
        }
      } catch (e) {
        throw new FS.ErrnoError(EIO);
      }
      if (length) {
        stream.node.mtime = stream.node.ctime = Date.now();
      }
      return i;
    }
  },
  default_tty_ops: {
    get_char(tty) {
      return FS_stdin_getChar();
    },
    put_char(tty, val) {
      if (val === null || val === 10) {
        out(UTF8ArrayToString(tty.output));
        tty.output = [];
      } else {
        if (val != 0) tty.output.push(val);
      }
    },
    fsync(tty) {
      if (tty.output?.length > 0) {
        out(UTF8ArrayToString(tty.output));
        tty.output = [];
      }
    },
    ioctl_tcgets(tty) {
      // typical setting
      return {
        c_iflag: ICRNL | IXON | IMAXBEL | IUTF8,
        c_oflag: OPOST | ONLCR,
        c_cflag: B38400 | CSIZE | CREAD,
        c_lflag: ISIG | ICANON | ECHO | ECHOE | ECHOK | ECHOCTL | ECHOKE | IEXTEN,
        c_cc: [ 3, 28, 127, 21, 4, 0, 1, 0, 17, 19, 26, 0, 18, 15, 23, 22, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0 ]
      };
    },
    ioctl_tcsets(tty, optional_actions, data) {
      // currently just ignore
      return 0;
    },
    ioctl_tiocgwinsz(tty) {
      return [ 24, 80 ];
    }
  },
  default_tty1_ops: {
    put_char(tty, val) {
      if (val === null || val === 10) {
        err(UTF8ArrayToString(tty.output));
        tty.output = [];
      } else {
        if (val != 0) tty.output.push(val);
      }
    },
    fsync(tty) {
      if (tty.output?.length > 0) {
        err(UTF8ArrayToString(tty.output));
        tty.output = [];
      }
    }
  }
};

var initRandomFill = () => {
  // This block is not needed on v19+ since crypto.getRandomValues is builtin
  if (ENVIRONMENT_IS_NODE) {
    var nodeCrypto = require("node:crypto");
    return view => (nodeCrypto.randomFillSync(view), 0);
  }
  return view => (crypto.getRandomValues(view), 0);
};

var randomFill = view => (randomFill = initRandomFill())(view);

var FS = {
  root: null,
  mounts: [],
  devices: {},
  streams: [],
  nextInode: 1,
  nameTable: [],
  currentPath: "/",
  initialized: false,
  ignorePermissions: true,
  syncFSRequests: 0,
  ErrnoError: class {
    name="ErrnoError";
    // We set the `name` property to be able to identify `FS.ErrnoError`
    // - the `name` is a standard ECMA-262 property of error objects. Kind of good to have it anyway.
    // - when using PROXYFS, an error can come from an underlying FS
    // as different FS objects have their own FS.ErrnoError each,
    // the test `err instanceof FS.ErrnoError` won't detect an error coming from another filesystem, causing bugs.
    // we'll use the reliable test `err.name == "ErrnoError"` instead
    constructor(errno) {
      this.errno = errno;
    }
  },
  FSStream: class {
    shared={};
    get object() {
      return this.node;
    }
    set object(val) {
      this.node = val;
    }
    get isRead() {
      return (this.flags & O_ACCMODE) !== O_WRONLY;
    }
    get isWrite() {
      return (this.flags & O_ACCMODE) !== O_RDONLY;
    }
    get isAppend() {
      return (this.flags & O_APPEND);
    }
    get flags() {
      return this.shared.flags;
    }
    set flags(val) {
      this.shared.flags = val;
    }
    get position() {
      return this.shared.position;
    }
    set position(val) {
      this.shared.position = val;
    }
  },
  FSNode: class {
    node_ops={};
    stream_ops={};
    readMode=S_IRUGO | S_IXUGO;
    writeMode=S_IWUGO;
    mounted=null;
    constructor(parent, name, mode, rdev) {
      if (!parent) {
        parent = this;
      }
      this.parent = parent;
      this.mount = parent.mount;
      this.id = FS.nextInode++;
      this.name = name;
      this.mode = mode;
      this.rdev = rdev;
      this.atime = this.mtime = this.ctime = Date.now();
    }
    get read() {
      return (this.mode & this.readMode) === this.readMode;
    }
    set read(val) {
      val ? this.mode |= this.readMode : this.mode &= ~this.readMode;
    }
    get write() {
      return (this.mode & this.writeMode) === this.writeMode;
    }
    set write(val) {
      val ? this.mode |= this.writeMode : this.mode &= ~this.writeMode;
    }
    get isFolder() {
      return FS.isDir(this.mode);
    }
    get isDevice() {
      return FS.isChrdev(this.mode);
    }
    // The per-inode readiness wait-queue. The node carries a Set of listener
    // entries {cb}; producers (SOCKFS, PIPEFS) call notifyListeners on a
    // readiness transition, and poll()/epoll consume it. It lives on the node
    // (not the fd) so dup'd fds share one queue. Only nodes that derive real
    // readiness (sockets, pipes, and an epoll's own node) ever use this -
    // always-ready types (regular files, ttys) never register or notify.
    addListener(cb, exclusive = false) {
      var entry = {
        cb,
        exclusive
      };
      var listeners = (this.listeners ??= new Set);
      listeners.add(entry);
      return {
        listeners,
        entry
      };
    }
    notifyListeners(flags) {
      // Iterates the set without copying, which is safe ONLY under a
      // load-bearing contract that every internal listener must honour:
      //   1. A listener must not run user code synchronously (a poll waiter only
      //      resolves a Promise; an epoll registration only re-lists +
      //      re-notifies; the epoll callback only schedules a tick). User code
      //      runs on a later tick, never inside this loop.
      //   2. A listener may delete entries only from ITS OWN waiter, never from
      //      a sibling node's set that may be mid-iteration. (Deleting an entry
      //      of the set being iterated here is fine - a Set tolerates removal of
      //      a not-yet-visited entry mid-iteration; mutating a *different* node's
      //      set is fine because that set is not being iterated.)
      // Violating either gives silently skipped wakeups that are near-impossible
      // to reproduce. Any new producer/listener must preserve it.
      if (!this.listeners) return;
      // Fire every non-exclusive listener. Among EPOLLEXCLUSIVE registrations
      // (one fd watched by several epolls) wake only one, rotating round-robin
      // per node, to avoid a thundering herd. (Only epoll registrations are ever
      // exclusive; poll waiters and a node's own consumers are not.)
      var excl;
      for (var entry of this.listeners) {
        if (entry.exclusive) (excl ||= []).push(entry); else entry.cb(flags);
      }
      if (excl) {
        var i = (this.exclTurn || 0) % excl.length;
        this.exclTurn = i + 1;
        excl[i].cb(flags);
      }
    }
  },
  lookupPath(path, opts = {}) {
    if (!path) {
      throw new FS.ErrnoError(ENOENT);
    }
    opts.follow_mount ??= true;
    if (!PATH.isAbs(path)) {
      path = FS.cwd() + "/" + path;
    }
    // limit max consecutive symlinks to SYMLOOP_MAX.
    linkloop: for (var nlinks = 0; nlinks < SYMLOOP_MAX; nlinks++) {
      // split the absolute path
      var parts = path.split("/").filter(p => !!p);
      // start at the root
      var current = FS.root;
      var current_path = "/";
      for (var i = 0; i < parts.length; i++) {
        var islast = (i === parts.length - 1);
        if (islast && opts.parent) {
          // stop resolving
          break;
        }
        if (parts[i] === ".") {
          continue;
        }
        if (parts[i] === "..") {
          current_path = PATH.dirname(current_path);
          if (FS.isRoot(current)) {
            path = current_path + "/" + parts.slice(i + 1).join("/");
            // We're making progress here, don't let many consecutive ..'s
            // lead to ELOOP
            nlinks--;
            continue linkloop;
          } else {
            current = current.parent;
          }
          continue;
        }
        current_path = PATH.join2(current_path, parts[i]);
        try {
          current = FS.lookupNode(current, parts[i]);
        } catch (e) {
          // if noent_okay is true, suppress a ENOENT in the last component
          // and return an object with an undefined node. This is needed for
          // resolving symlinks in the path when creating a file.
          if ((e?.errno === ENOENT) && islast && opts.noent_okay) {
            return {
              path: current_path
            };
          }
          throw e;
        }
        // jump to the mount's root node if this is a mountpoint
        if (FS.isMountpoint(current) && (!islast || opts.follow_mount)) {
          current = current.mounted.root;
        }
        // by default, lookupPath will not follow a symlink if it is the final path component.
        // setting opts.follow = true will override this behavior.
        if (FS.isLink(current.mode) && (!islast || opts.follow)) {
          if (!current.node_ops.readlink) {
            throw new FS.ErrnoError(ENOSYS);
          }
          var link = current.node_ops.readlink(current);
          if (!PATH.isAbs(link)) {
            link = PATH.dirname(current_path) + "/" + link;
          }
          path = link + "/" + parts.slice(i + 1).join("/");
          continue linkloop;
        }
      }
      return {
        path: current_path,
        node: current
      };
    }
    throw new FS.ErrnoError(ELOOP);
  },
  getPath(node) {
    var path;
    while (true) {
      if (FS.isRoot(node)) {
        var mount = node.mount.mountpoint;
        if (!path) return mount;
        return mount[mount.length - 1] !== "/" ? `${mount}/${path}` : mount + path;
      }
      path = path ? `${node.name}/${path}` : node.name;
      node = node.parent;
    }
  },
  hashName(parentid, name) {
    var hash = 0;
    for (var i = 0; i < name.length; i++) {
      hash = ((hash << 5) - hash + name.charCodeAt(i)) | 0;
    }
    return ((parentid + hash) >>> 0) % FS.nameTable.length;
  },
  hashAddNode(node) {
    var hash = FS.hashName(node.parent.id, node.name);
    node.name_next = FS.nameTable[hash];
    FS.nameTable[hash] = node;
  },
  hashRemoveNode(node) {
    var hash = FS.hashName(node.parent.id, node.name);
    if (FS.nameTable[hash] === node) {
      FS.nameTable[hash] = node.name_next;
    } else {
      var current = FS.nameTable[hash];
      while (current) {
        if (current.name_next === node) {
          current.name_next = node.name_next;
          break;
        }
        current = current.name_next;
      }
    }
  },
  lookupNode(parent, name) {
    var errCode = FS.mayLookup(parent);
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    var hash = FS.hashName(parent.id, name);
    for (var node = FS.nameTable[hash]; node; node = node.name_next) {
      var nodeName = node.name;
      if (node.parent.id === parent.id && nodeName === name) {
        return node;
      }
    }
    // if we failed to find it in the cache, call into the VFS
    return FS.lookup(parent, name);
  },
  createNode(parent, name, mode, rdev = undefined) {
    var node = new FS.FSNode(parent, name, mode, rdev);
    FS.hashAddNode(node);
    return node;
  },
  destroyNode(node) {
    FS.hashRemoveNode(node);
  },
  isRoot(node) {
    return node === node.parent;
  },
  isMountpoint(node) {
    return !!node.mounted;
  },
  isFile(mode) {
    return (mode & S_IFMT) === S_IFREG;
  },
  isDir(mode) {
    return (mode & S_IFMT) === S_IFDIR;
  },
  isLink(mode) {
    return (mode & S_IFMT) === S_IFLNK;
  },
  isChrdev(mode) {
    return (mode & S_IFMT) === S_IFCHR;
  },
  isBlkdev(mode) {
    return (mode & S_IFMT) === S_IFBLK;
  },
  isFIFO(mode) {
    return (mode & S_IFMT) === S_IFIFO;
  },
  isSocket(mode) {
    return (mode & S_IFSOCK) === S_IFSOCK;
  },
  flagsToPermissionString(flag) {
    var perms = [ "r", "w", "rw" ][flag & 3];
    if ((flag & O_TRUNC)) {
      perms += "w";
    }
    return perms;
  },
  nodePermissions(node, perms) {
    if (FS.ignorePermissions) {
      return 0;
    }
    // return 0 if any user, group or owner bits are set.
    if (perms.includes("r") && !(node.mode & S_IRUGO)) {
      return EACCES;
    }
    if (perms.includes("w") && !(node.mode & S_IWUGO)) {
      return EACCES;
    }
    if (perms.includes("x") && !(node.mode & S_IXUGO)) {
      return EACCES;
    }
    return 0;
  },
  mayLookup(dir) {
    if (!FS.isDir(dir.mode)) return ENOTDIR;
    var errCode = FS.nodePermissions(dir, "x");
    if (errCode) return errCode;
    if (!dir.node_ops.lookup) return EACCES;
    return 0;
  },
  mayCreate(dir, name) {
    if (!FS.isDir(dir.mode)) {
      return ENOTDIR;
    }
    try {
      var node = FS.lookupNode(dir, name);
      return EEXIST;
    } catch (e) {}
    return FS.nodePermissions(dir, "wx");
  },
  mayDelete(dir, name, isdir) {
    var node;
    try {
      node = FS.lookupNode(dir, name);
    } catch (e) {
      return e.errno;
    }
    var errCode = FS.nodePermissions(dir, "wx");
    if (errCode) {
      return errCode;
    }
    if (isdir) {
      if (!FS.isDir(node.mode)) {
        return ENOTDIR;
      }
      if (FS.isRoot(node) || FS.getPath(node) === FS.cwd()) {
        return EBUSY;
      }
    } else if (FS.isDir(node.mode)) {
      return EISDIR;
    }
    return 0;
  },
  mayOpen(node, flags) {
    if (!node) {
      return ENOENT;
    }
    if (FS.isLink(node.mode)) {
      return ELOOP;
    }
    var mode = FS.flagsToPermissionString(flags);
    if (FS.isDir(node.mode)) {
      // opening for write
      // TODO: check for O_SEARCH? (== search for dir only)
      if (mode !== "r" || (flags & (O_TRUNC | O_CREAT))) {
        return EISDIR;
      }
    }
    return FS.nodePermissions(node, mode);
  },
  checkOpExists(op, err) {
    if (!op) {
      throw new FS.ErrnoError(err);
    }
    return op;
  },
  nextfd() {
    for (var fd = 0; fd <= FS_MAX_OPEN_FDS; fd++) {
      if (!FS.streams[fd]) {
        return fd;
      }
    }
    throw new FS.ErrnoError(EMFILE);
  },
  getStreamChecked(fd) {
    var stream = FS.getStream(fd);
    if (!stream) {
      throw new FS.ErrnoError(EBADF);
    }
    return stream;
  },
  getStream: fd => FS.streams[fd],
  createStream(stream, fd = -1) {
    // clone it, so we can return an instance of FSStream
    stream = Object.assign(new FS.FSStream, stream);
    if (fd == -1) {
      fd = FS.nextfd();
    }
    stream.fd = fd;
    FS.streams[fd] = stream;
    return stream;
  },
  closeStream(fd) {
    FS.streams[fd] = null;
  },
  dupStream(origStream, fd = -1) {
    var stream = FS.createStream(origStream, fd);
    stream.stream_ops?.dup?.(stream);
    return stream;
  },
  doSetAttr(stream, node, attr) {
    var setattr = stream?.stream_ops.setattr;
    var arg = setattr ? stream : node;
    setattr ??= node.node_ops.setattr;
    FS.checkOpExists(setattr, EPERM);
    try {
      setattr(arg, attr);
    } catch (e) {
      if (e instanceof RangeError) {
        throw new FS.ErrnoError(EFBIG);
      }
      throw e;
    }
  },
  chrdev_stream_ops: {
    open(stream) {
      var device = FS.getDevice(stream.node.rdev);
      // override node's stream ops with the device's
      stream.stream_ops = device.stream_ops;
      // forward the open call
      stream.stream_ops.open?.(stream);
    },
    llseek() {
      throw new FS.ErrnoError(ESPIPE);
    }
  },
  major: dev => ((dev) >> 8),
  minor: dev => ((dev) & 255),
  makedev: (ma, mi) => ((ma) << 8 | (mi)),
  registerDevice(dev, ops) {
    FS.devices[dev] = {
      stream_ops: ops
    };
  },
  getDevice: dev => FS.devices[dev],
  getMounts(mount) {
    var mounts = [];
    var check = [ mount ];
    while (check.length) {
      var m = check.pop();
      mounts.push(m);
      check.push(...m.mounts);
    }
    return mounts;
  },
  syncfs(populate, callback) {
    if (typeof populate === "function") {
      callback = populate;
      populate = false;
    }
    FS.syncFSRequests++;
    if (FS.syncFSRequests > 1) {
      err(`warning: ${FS.syncFSRequests} FS.syncfs operations in flight at once, probably just doing extra work`);
    }
    var mounts = FS.getMounts(FS.root.mount);
    var completed = 0;
    function doCallback(errCode) {
      FS.syncFSRequests--;
      return callback(errCode);
    }
    function done(errCode) {
      if (errCode) {
        if (!done.errored) {
          done.errored = true;
          return doCallback(errCode);
        }
        return;
      }
      if (++completed >= mounts.length) {
        doCallback(null);
      }
    }
    // sync all mounts
    for (var mount of mounts) {
      if (mount.type.syncfs) {
        mount.type.syncfs(mount, populate, done);
      } else {
        done(null);
      }
    }
  },
  mount(type, opts, mountpoint) {
    var root = mountpoint === "/";
    var pseudo = !mountpoint;
    var node;
    if (root && FS.root) {
      throw new FS.ErrnoError(EBUSY);
    } else if (!root && !pseudo) {
      var lookup = FS.lookupPath(mountpoint, {
        follow_mount: false
      });
      mountpoint = lookup.path;
      // use the absolute path
      node = lookup.node;
      if (FS.isMountpoint(node)) {
        throw new FS.ErrnoError(EBUSY);
      }
      if (!FS.isDir(node.mode)) {
        throw new FS.ErrnoError(ENOTDIR);
      }
    }
    var mount = {
      type,
      opts,
      mountpoint,
      mounts: []
    };
    // create a root node for the fs
    var mountRoot = type.mount(mount);
    mountRoot.mount = mount;
    mount.root = mountRoot;
    if (root) {
      FS.root = mountRoot;
    } else if (node) {
      // set as a mountpoint
      node.mounted = mount;
      // add the new mount to the current mount's children
      if (node.mount) {
        node.mount.mounts.push(mount);
      }
    }
    return mountRoot;
  },
  unmount(mountpoint) {
    var lookup = FS.lookupPath(mountpoint, {
      follow_mount: false
    });
    if (!FS.isMountpoint(lookup.node)) {
      throw new FS.ErrnoError(EINVAL);
    }
    // destroy the nodes for this mount, and all its child mounts
    var node = lookup.node;
    var mount = node.mounted;
    var mounts = FS.getMounts(mount);
    for (var [hash, current] of Object.entries(FS.nameTable)) {
      while (current) {
        var next = current.name_next;
        if (mounts.includes(current.mount)) {
          FS.destroyNode(current);
        }
        current = next;
      }
    }
    // no longer a mountpoint
    node.mounted = null;
    // remove this mount from the child mounts
    var idx = node.mount.mounts.indexOf(mount);
    node.mount.mounts.splice(idx, 1);
  },
  lookup(parent, name) {
    return parent.node_ops.lookup(parent, name);
  },
  mknod(path, mode, dev) {
    var lookup = FS.lookupPath(path, {
      parent: true
    });
    var parent = lookup.node;
    var name = PATH.basename(path);
    if (!name) {
      throw new FS.ErrnoError(EINVAL);
    }
    if (name === "." || name === "..") {
      throw new FS.ErrnoError(EEXIST);
    }
    var errCode = FS.mayCreate(parent, name);
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    if (!parent.node_ops.mknod) {
      throw new FS.ErrnoError(EPERM);
    }
    return parent.node_ops.mknod(parent, name, mode, dev);
  },
  statfs(path) {
    return FS.statfsNode(FS.lookupPath(path, {
      follow: true
    }).node);
  },
  statfsStream(stream) {
    // We keep a separate statfsStream function because noderawfs overrides
    // it. In noderawfs, stream.node is sometimes null. Instead, we need to
    // look at stream.path.
    return FS.statfsNode(stream.node);
  },
  statfsNode(node) {
    // NOTE: None of the defaults here are true. We're just returning safe and
    //       sane values. Currently nodefs and rawfs replace these defaults,
    //       other file systems leave them alone.
    var rtn = {
      bsize: 4096,
      frsize: 4096,
      blocks: 1e6,
      bfree: 5e5,
      bavail: 5e5,
      files: FS.nextInode,
      ffree: FS.nextInode - 1,
      fsid: 42,
      flags: 2,
      namelen: NAME_MAX
    };
    if (node.node_ops.statfs) {
      Object.assign(rtn, node.node_ops.statfs(node.mount.opts.root));
    }
    return rtn;
  },
  create(path, mode = S_IRUGO | S_IWUGO) {
    mode &= S_IALLUGO;
    mode |= S_IFREG;
    return FS.mknod(path, mode, 0);
  },
  mkdir(path, mode = S_IRWXUGO) {
    mode &= S_IRWXUGO | S_ISVTX;
    mode |= S_IFDIR;
    return FS.mknod(path, mode, 0);
  },
  mkdirTree(path, mode = S_IRWXUGO) {
    var dirs = path.split("/");
    var d = "";
    for (var dir of dirs) {
      if (!dir) continue;
      if (d || PATH.isAbs(path)) d += "/";
      d += dir;
      try {
        FS.mkdir(d, mode);
      } catch (e) {
        if (e.errno != EEXIST) throw e;
      }
    }
  },
  mkdev(path, mode, dev = undefined) {
    if (typeof dev === "undefined") {
      dev = mode;
      mode = S_IRUGO | S_IWUGO;
    }
    mode |= S_IFCHR;
    return FS.mknod(path, mode, dev);
  },
  symlink(oldpath, newpath) {
    if (!PATH_FS.resolve(oldpath)) {
      throw new FS.ErrnoError(ENOENT);
    }
    var lookup = FS.lookupPath(newpath, {
      parent: true
    });
    var parent = lookup.node;
    if (!parent) {
      throw new FS.ErrnoError(ENOENT);
    }
    var newname = PATH.basename(newpath);
    var errCode = FS.mayCreate(parent, newname);
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    if (!parent.node_ops.symlink) {
      throw new FS.ErrnoError(EPERM);
    }
    return parent.node_ops.symlink(parent, newname, oldpath);
  },
  link(oldpath, newpath, flags) {
    var lookup = FS.lookupPath(newpath, {
      parent: true
    });
    var parent = lookup.node;
    if (!parent) {
      throw new FS.ErrnoError(ENOENT);
    }
    var newname = PATH.basename(newpath);
    var errCode = FS.mayCreate(parent, newname);
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    // Hardlinks are only supported by filesystem backends that provide a
    // `link` node op (e.g. NODERAWFS backed by the host). NODEFS omits it:
    // a host hardlink cannot be confined to the mount root.
    if (!parent.node_ops.link) {
      throw new FS.ErrnoError(EMLINK);
    }
    return parent.node_ops.link(parent, newname, oldpath, flags);
  },
  rename(old_path, new_path) {
    var old_dirname = PATH.dirname(old_path);
    var new_dirname = PATH.dirname(new_path);
    var old_name = PATH.basename(old_path);
    var new_name = PATH.basename(new_path);
    // parents must exist
    var lookup, old_dir, new_dir;
    // let the errors from non existent directories percolate up
    lookup = FS.lookupPath(old_path, {
      parent: true
    });
    old_dir = lookup.node;
    lookup = FS.lookupPath(new_path, {
      parent: true
    });
    new_dir = lookup.node;
    if (!old_dir || !new_dir) throw new FS.ErrnoError(ENOENT);
    // need to be part of the same mount
    if (old_dir.mount !== new_dir.mount) {
      throw new FS.ErrnoError(EXDEV);
    }
    // source must exist
    var old_node = FS.lookupNode(old_dir, old_name);
    // old path should not be an ancestor of the new path
    var relative = PATH_FS.relative(old_path, new_dirname);
    if (relative.charAt(0) !== ".") {
      throw new FS.ErrnoError(EINVAL);
    }
    // new path should not be an ancestor of the old path
    relative = PATH_FS.relative(new_path, old_dirname);
    if (relative.charAt(0) !== ".") {
      throw new FS.ErrnoError(ENOTEMPTY);
    }
    // see if the new path already exists
    var new_node;
    try {
      new_node = FS.lookupNode(new_dir, new_name);
    } catch (e) {}
    // early out if nothing needs to change
    if (old_node === new_node) {
      return;
    }
    // we'll need to delete the old entry
    var isdir = FS.isDir(old_node.mode);
    var errCode = FS.mayDelete(old_dir, old_name, isdir);
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    // need delete permissions if we'll be overwriting.
    // need create permissions if new doesn't already exist.
    errCode = new_node ? FS.mayDelete(new_dir, new_name, isdir) : FS.mayCreate(new_dir, new_name);
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    if (!old_dir.node_ops.rename) {
      throw new FS.ErrnoError(EPERM);
    }
    if (FS.isMountpoint(old_node) || (new_node && FS.isMountpoint(new_node))) {
      throw new FS.ErrnoError(EBUSY);
    }
    // if we are going to change the parent, check write permissions
    if (new_dir !== old_dir) {
      errCode = FS.nodePermissions(old_dir, "w");
      if (errCode) {
        throw new FS.ErrnoError(errCode);
      }
    }
    // remove the node from the lookup hash
    FS.hashRemoveNode(old_node);
    // do the underlying fs rename
    try {
      old_dir.node_ops.rename(old_node, new_dir, new_name);
      // The replaced node is stale now. Evict it only after the rename
      // succeeded: backends like NODEFS report node.id as st_ino.
      if (new_node) {
        FS.hashRemoveNode(new_node);
      }
      // update old node (we do this here to avoid each backend
      // needing to)
      old_node.parent = new_dir;
    } catch (e) {
      throw e;
    } finally {
      // add the node back to the hash (in case node_ops.rename
      // changed its name)
      FS.hashAddNode(old_node);
    }
  },
  rmdir(path) {
    var lookup = FS.lookupPath(path, {
      parent: true
    });
    var parent = lookup.node;
    var name = PATH.basename(path);
    var node = FS.lookupNode(parent, name);
    var errCode = FS.mayDelete(parent, name, true);
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    if (!parent.node_ops.rmdir) {
      throw new FS.ErrnoError(EPERM);
    }
    if (FS.isMountpoint(node)) {
      throw new FS.ErrnoError(EBUSY);
    }
    parent.node_ops.rmdir(parent, name);
    FS.destroyNode(node);
  },
  readdir(path) {
    var lookup = FS.lookupPath(path, {
      follow: true
    });
    var node = lookup.node;
    var readdir = FS.checkOpExists(node.node_ops.readdir, ENOTDIR);
    return readdir(node);
  },
  unlink(path) {
    var lookup = FS.lookupPath(path, {
      parent: true
    });
    var parent = lookup.node;
    if (!parent) {
      throw new FS.ErrnoError(ENOENT);
    }
    var name = PATH.basename(path);
    var node = FS.lookupNode(parent, name);
    var errCode = FS.mayDelete(parent, name, false);
    if (errCode) {
      // According to POSIX, we should map EISDIR to EPERM, but
      // we instead do what Linux does (and we must, as we use
      // the musl linux libc).
      throw new FS.ErrnoError(errCode);
    }
    if (!parent.node_ops.unlink) {
      throw new FS.ErrnoError(EPERM);
    }
    if (FS.isMountpoint(node)) {
      throw new FS.ErrnoError(EBUSY);
    }
    parent.node_ops.unlink(parent, name);
    FS.destroyNode(node);
  },
  readlink(path) {
    var lookup = FS.lookupPath(path);
    var link = lookup.node;
    if (!link) {
      throw new FS.ErrnoError(ENOENT);
    }
    if (!link.node_ops.readlink) {
      throw new FS.ErrnoError(EINVAL);
    }
    return link.node_ops.readlink(link);
  },
  stat(path, dontFollow = false) {
    var lookup = FS.lookupPath(path, {
      follow: !dontFollow
    });
    var node = lookup.node;
    var getattr = FS.checkOpExists(node.node_ops.getattr, EPERM);
    return getattr(node);
  },
  fstat(fd) {
    var stream = FS.getStreamChecked(fd);
    var node = stream.node;
    var getattr = stream.stream_ops.getattr;
    var arg = getattr ? stream : node;
    getattr ??= node.node_ops.getattr;
    FS.checkOpExists(getattr, EPERM);
    return getattr(arg);
  },
  lstat(path) {
    return FS.stat(path, true);
  },
  doChmod(stream, node, mode, dontFollow = false) {
    FS.doSetAttr(stream, node, {
      mode: (mode & S_IALLUGO) | (node.mode & ~S_IALLUGO),
      ctime: Date.now(),
      dontFollow
    });
  },
  chmod(path, mode, dontFollow = false) {
    var node;
    if (typeof path === "string") {
      var lookup = FS.lookupPath(path, {
        follow: !dontFollow
      });
      node = lookup.node;
    } else {
      node = path;
    }
    FS.doChmod(null, node, mode, dontFollow);
  },
  lchmod(path, mode) {
    FS.chmod(path, mode, true);
  },
  fchmod(fd, mode) {
    var stream = FS.getStreamChecked(fd);
    FS.doChmod(stream, stream.node, mode, false);
  },
  doChown(stream, node, dontFollow = false) {
    FS.doSetAttr(stream, node, {
      timestamp: Date.now(),
      dontFollow
    });
  },
  chown(path, uid, gid, dontFollow = false) {
    var node;
    if (typeof path === "string") {
      var lookup = FS.lookupPath(path, {
        follow: !dontFollow
      });
      node = lookup.node;
    } else {
      node = path;
    }
    FS.doChown(null, node, dontFollow);
  },
  lchown(path, uid, gid) {
    FS.chown(path, uid, gid, true);
  },
  fchown(fd, uid, gid) {
    var stream = FS.getStreamChecked(fd);
    FS.doChown(stream, stream.node, false);
  },
  doTruncate(stream, node, len) {
    if (FS.isDir(node.mode)) {
      throw new FS.ErrnoError(EISDIR);
    }
    if (!FS.isFile(node.mode)) {
      throw new FS.ErrnoError(EINVAL);
    }
    var errCode = FS.nodePermissions(node, "w");
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    FS.doSetAttr(stream, node, {
      size: len,
      timestamp: Date.now()
    });
  },
  truncate(path, len) {
    if (len < 0) {
      throw new FS.ErrnoError(EINVAL);
    }
    var node;
    if (typeof path === "string") {
      var lookup = FS.lookupPath(path, {
        follow: true
      });
      node = lookup.node;
    } else {
      node = path;
    }
    FS.doTruncate(null, node, len);
  },
  ftruncate(fd, len) {
    var stream = FS.getStreamChecked(fd);
    if (len < 0 || (stream.flags & O_ACCMODE) === O_RDONLY) {
      throw new FS.ErrnoError(EINVAL);
    }
    FS.doTruncate(stream, stream.node, len);
  },
  utime(path, atime, mtime, dontFollow = false) {
    var lookup = FS.lookupPath(path, {
      follow: !dontFollow
    });
    FS.doSetAttr(null, lookup.node, {
      atime,
      mtime,
      dontFollow
    });
  },
  open(path, flags, mode = S_IRUGO | S_IWUGO) {
    if (path === "") {
      throw new FS.ErrnoError(ENOENT);
    }
    flags = FS_modeStringToFlags(flags);
    if ((flags & O_CREAT)) {
      mode = (mode & S_IALLUGO) | S_IFREG;
    } else {
      mode = 0;
    }
    var node;
    var isDirPath;
    if (typeof path === "object") {
      node = path;
    } else {
      isDirPath = path.endsWith("/");
      // noent_okay makes it so that if the final component of the path
      // doesn't exist, lookupPath returns `node: undefined`. `path` will be
      // updated to point to the target of all symlinks.
      ({node, path} = FS.lookupPath(path, {
        follow: !(flags & O_NOFOLLOW),
        noent_okay: true
      }));
    }
    // perhaps we need to create the node
    var created = false;
    if ((flags & O_CREAT)) {
      if (node) {
        // if O_CREAT and O_EXCL are set, error out if the node already exists
        if ((flags & O_EXCL)) {
          throw new FS.ErrnoError(EEXIST);
        }
      } else if (isDirPath) {
        throw new FS.ErrnoError(EISDIR);
      } else {
        // node doesn't exist, try to create it
        // Ignore the permission bits here to ensure we can `open` this new
        // file below. We use chmod below to apply the permissions once the
        // file is open.
        node = FS.mknod(path, mode | S_IRWXUGO, 0);
        created = true;
      }
    }
    if (!node) {
      throw new FS.ErrnoError(ENOENT);
    }
    // can't truncate a device
    if (FS.isChrdev(node.mode)) {
      flags &= ~O_TRUNC;
    }
    // if asked only for a directory, then this must be one
    if ((flags & O_DIRECTORY) && !FS.isDir(node.mode)) {
      throw new FS.ErrnoError(ENOTDIR);
    }
    // check permissions, if this is not a file we just created now (it is ok to
    // create and write to a file with read-only permissions; it is read-only
    // for later use)
    if (!created) {
      var errCode = FS.mayOpen(node, flags);
      if (errCode) {
        throw new FS.ErrnoError(errCode);
      }
    }
    // do truncation if necessary
    if ((flags & O_TRUNC) && !created) {
      FS.truncate(node, 0);
    }
    // we've already handled these, don't pass down to the underlying vfs
    flags &= ~(O_EXCL | O_TRUNC | O_NOFOLLOW);
    // register the stream with the filesystem
    var stream = FS.createStream({
      node,
      path: FS.getPath(node),
      // we want the absolute path to the node
      flags,
      seekable: true,
      position: 0,
      stream_ops: node.stream_ops,
      // used by the file family libc calls (fopen, fwrite, ferror, etc.)
      ungotten: [],
      error: false
    });
    // call the new stream's open function
    if (stream.stream_ops.open) {
      stream.stream_ops.open(stream);
    }
    if (created) {
      FS.chmod(node, mode & S_IRWXUGO);
    }
    return stream;
  },
  close(stream) {
    if (FS.isClosed(stream)) {
      throw new FS.ErrnoError(EBADF);
    }
    if (stream.getdents) stream.getdents = null;
    // free readdir state
    // The fd is going away: wake anything waiting on it (poll/epoll) with
    // POLLNVAL so a blocking wait unblocks and an epoll registration is evicted
    // on its next derive. Only sockets/pipes/epoll ever carry a wait-queue, so
    // for every other stream (incl. nodeless noderawfs stdio) this is a no-op.
    stream.node?.notifyListeners(POLLNVAL);
    try {
      if (stream.stream_ops.close) {
        stream.stream_ops.close(stream);
      }
    } catch (e) {
      throw e;
    } finally {
      FS.closeStream(stream.fd);
    }
    stream.fd = null;
  },
  isClosed(stream) {
    return stream.fd === null;
  },
  llseek(stream, offset, whence) {
    if (FS.isClosed(stream)) {
      throw new FS.ErrnoError(EBADF);
    }
    if (!stream.seekable || !stream.stream_ops.llseek) {
      throw new FS.ErrnoError(ESPIPE);
    }
    if (whence != SEEK_SET && whence != SEEK_CUR && whence != SEEK_END) {
      throw new FS.ErrnoError(EINVAL);
    }
    stream.position = stream.stream_ops.llseek(stream, offset, whence);
    stream.ungotten = [];
    return stream.position;
  },
  read(stream, buffer, offset, length, position = undefined) {
    if (length < 0 || position < 0) {
      throw new FS.ErrnoError(EINVAL);
    }
    if (FS.isClosed(stream)) {
      throw new FS.ErrnoError(EBADF);
    }
    if ((stream.flags & O_ACCMODE) === O_WRONLY) {
      throw new FS.ErrnoError(EBADF);
    }
    if (FS.isDir(stream.node.mode)) {
      throw new FS.ErrnoError(EISDIR);
    }
    if (!stream.stream_ops.read) {
      throw new FS.ErrnoError(EINVAL);
    }
    var seeking = typeof position !== "undefined";
    if (!seeking) {
      position = stream.position;
    } else if (!stream.seekable) {
      throw new FS.ErrnoError(ESPIPE);
    }
    var bytesRead = stream.stream_ops.read(stream, buffer, offset, length, position);
    if (!seeking) stream.position += bytesRead;
    return bytesRead;
  },
  write(stream, buffer, offset, length, position = undefined, canOwn = undefined) {
    if (length < 0 || position < 0) {
      throw new FS.ErrnoError(EINVAL);
    }
    if (FS.isClosed(stream)) {
      throw new FS.ErrnoError(EBADF);
    }
    if ((stream.flags & O_ACCMODE) === O_RDONLY) {
      throw new FS.ErrnoError(EBADF);
    }
    if (FS.isDir(stream.node.mode)) {
      throw new FS.ErrnoError(EISDIR);
    }
    if (!stream.stream_ops.write) {
      throw new FS.ErrnoError(EINVAL);
    }
    if (stream.seekable && stream.flags & O_APPEND) {
      // seek to the end before writing in append mode
      FS.llseek(stream, 0, SEEK_END);
    }
    var seeking = typeof position !== "undefined";
    if (!seeking) {
      position = stream.position;
    } else if (!stream.seekable) {
      throw new FS.ErrnoError(ESPIPE);
    }
    var bytesWritten = stream.stream_ops.write(stream, buffer, offset, length, position, canOwn);
    if (!seeking) stream.position += bytesWritten;
    return bytesWritten;
  },
  mmap(stream, length, position, prot, flags) {
    // User requests writing to file (prot & PROT_WRITE != 0).
    // Checking if we have permissions to write to the file unless
    // MAP_PRIVATE flag is set. According to POSIX spec it is possible
    // to write to file opened in read-only mode with MAP_PRIVATE flag,
    // as all modifications will be visible only in the memory of
    // the current process.
    if ((prot & PROT_WRITE) && !(flags & MAP_PRIVATE) && (stream.flags & O_ACCMODE) !== O_RDWR) {
      throw new FS.ErrnoError(EACCES);
    }
    if ((stream.flags & O_ACCMODE) === O_WRONLY) {
      throw new FS.ErrnoError(EACCES);
    }
    if (!stream.stream_ops.mmap) {
      throw new FS.ErrnoError(ENODEV);
    }
    if (!length) {
      throw new FS.ErrnoError(EINVAL);
    }
    return stream.stream_ops.mmap(stream, length, position, prot, flags);
  },
  msync(stream, buffer, offset, length, mmapFlags) {
    if (!stream.stream_ops.msync) {
      return 0;
    }
    return stream.stream_ops.msync(stream, buffer, offset, length, mmapFlags);
  },
  ioctl(stream, cmd, arg) {
    if (!stream.stream_ops.ioctl) {
      throw new FS.ErrnoError(ENOTTY);
    }
    return stream.stream_ops.ioctl(stream, cmd, arg);
  },
  readFile(path, opts = {}) {
    opts.flags ??= O_RDONLY;
    opts.encoding ??= "binary";
    if (opts.encoding !== "utf8" && opts.encoding !== "binary") {
      abort(`Invalid encoding type "${opts.encoding}"`);
    }
    var stream = FS.open(path, opts.flags);
    var stat = FS.stat(path);
    var length = stat.size;
    var buf = new Uint8Array(length);
    FS.read(stream, buf, 0, length, 0);
    if (opts.encoding === "utf8") {
      buf = UTF8ArrayToString(buf);
    }
    FS.close(stream);
    return buf;
  },
  writeFile(path, data, opts = {}) {
    opts.flags ??= O_TRUNC | O_CREAT | O_WRONLY;
    var stream = FS.open(path, opts.flags, opts.mode);
    data = FS_fileDataToTypedArray(data);
    FS.write(stream, data, 0, data.byteLength, undefined, opts.canOwn);
    FS.close(stream);
  },
  cwd: () => FS.currentPath,
  chdir(path) {
    var lookup = FS.lookupPath(path, {
      follow: true
    });
    if (lookup.node === null) {
      throw new FS.ErrnoError(ENOENT);
    }
    if (!FS.isDir(lookup.node.mode)) {
      throw new FS.ErrnoError(ENOTDIR);
    }
    var errCode = FS.nodePermissions(lookup.node, "x");
    if (errCode) {
      throw new FS.ErrnoError(errCode);
    }
    FS.currentPath = lookup.path;
  },
  createDefaultDirectories() {
    FS.mkdir("/tmp");
    FS.mkdir("/home");
    FS.mkdir("/home/web_user");
  },
  createDefaultDevices() {
    // create /dev
    FS.mkdir("/dev");
    // setup /dev/null
    FS.registerDevice(FS.makedev(1, 3), {
      read: () => 0,
      write: (stream, buffer, offset, length, pos) => length,
      llseek: () => 0
    });
    FS.mkdev("/dev/null", FS.makedev(1, 3));
    // setup /dev/tty and /dev/tty1
    // stderr needs to print output using err() rather than out()
    // so we register a second tty just for it.
    TTY.register(FS.makedev(5, 0), TTY.default_tty_ops);
    TTY.register(FS.makedev(6, 0), TTY.default_tty1_ops);
    FS.mkdev("/dev/tty", FS.makedev(5, 0));
    FS.mkdev("/dev/tty1", FS.makedev(6, 0));
    // setup /dev/[u]random
    // use a buffer to avoid overhead of individual crypto calls per byte
    var randomBuffer = new Uint8Array(1024), randomLeft = 0;
    var randomByte = () => {
      if (!randomLeft) {
        randomFill(randomBuffer);
        randomLeft = randomBuffer.byteLength;
      }
      return randomBuffer[--randomLeft];
    };
    FS.createDevice("/dev", "random", randomByte);
    FS.createDevice("/dev", "urandom", randomByte);
    // we're not going to emulate the actual shm device,
    // just create the tmp dirs that reside in it commonly
    FS.mkdir("/dev/shm");
    FS.mkdir("/dev/shm/tmp");
  },
  createSpecialDirectories() {
    // create /proc/self/fd which allows /proc/self/fd/6 => readlink gives the
    // name of the stream for fd 6 (see test_unistd_ttyname)
    FS.mkdir("/proc");
    var proc_self = FS.mkdir("/proc/self");
    FS.mkdir("/proc/self/fd");
    FS.mount({
      mount() {
        var node = FS.createNode(proc_self, "fd", S_IFDIR | S_IRWXUGO, S_IXUGO);
        node.stream_ops = {
          llseek: MEMFS.stream_ops.llseek
        };
        node.node_ops = {
          lookup(parent, name) {
            var fd = +name;
            var stream = FS.getStreamChecked(fd);
            var ret = {
              parent: null,
              mount: {
                mountpoint: "fake"
              },
              node_ops: {
                readlink: () => stream.path
              },
              id: fd + 1
            };
            ret.parent = ret;
            // make it look like a simple root node
            return ret;
          },
          readdir() {
            return Array.from(FS.streams.entries()).filter(([k, v]) => v).map(([k, v]) => k.toString());
          }
        };
        return node;
      }
    }, {}, "/proc/self/fd");
  },
  createStandardStreams(input, output, error) {
    // TODO deprecate the old functionality of a single
    // input / output callback and that utilizes FS.createDevice
    // and instead require a unique set of stream ops
    // by default, we symlink the standard streams to the
    // default tty devices. however, if the standard streams
    // have been overwritten we create a unique device for
    // them instead.
    if (input) {
      FS.createDevice("/dev", "stdin", input);
    } else {
      FS.symlink("/dev/tty", "/dev/stdin");
    }
    if (output) {
      FS.createDevice("/dev", "stdout", null, output);
    } else {
      FS.symlink("/dev/tty", "/dev/stdout");
    }
    if (error) {
      FS.createDevice("/dev", "stderr", null, error);
    } else {
      FS.symlink("/dev/tty1", "/dev/stderr");
    }
    // open default streams for the stdin, stdout and stderr devices
    var stdin = FS.open("/dev/stdin", O_RDONLY);
    var stdout = FS.open("/dev/stdout", O_WRONLY);
    var stderr = FS.open("/dev/stderr", O_WRONLY);
  },
  staticInit() {
    FS.nameTable.length = 4096;
    FS.mount(MEMFS, {}, "/");
    FS.createDefaultDirectories();
    FS.createDefaultDevices();
    FS.createSpecialDirectories();
  },
  init(input = undefined, output = undefined, error = undefined) {
    FS.initialized = true;
    // Allow Module.stdin etc. to provide defaults, if none explicitly passed to us here
    input ??= Module["stdin"];
    output ??= Module["stdout"];
    error ??= Module["stderr"];
    FS.createStandardStreams(input, output, error);
  },
  quit() {
    FS.initialized = false;
    // force-flush all streams, so we get musl std streams printed out
    // close all of our streams
    for (var stream of FS.streams) {
      if (stream) {
        FS.close(stream);
      }
    }
  },
  analyzePath(path, dontResolveLastLink = false) {
    // operate from within the context of the symlink's target
    try {
      var lookup = FS.lookupPath(path, {
        follow: !dontResolveLastLink
      });
      path = lookup.path;
    } catch (e) {}
    var ret = {
      isRoot: false,
      exists: false,
      error: 0,
      name: null,
      path: null,
      object: null,
      parentExists: false,
      parentPath: null,
      parentObject: null
    };
    try {
      var lookup = FS.lookupPath(path, {
        parent: true
      });
      ret.parentExists = true;
      ret.parentPath = lookup.path;
      ret.parentObject = lookup.node;
      ret.name = PATH.basename(path);
      lookup = FS.lookupPath(path, {
        follow: !dontResolveLastLink
      });
      ret.exists = true;
      ret.path = lookup.path;
      ret.object = lookup.node;
      ret.name = lookup.node.name;
      ret.isRoot = lookup.path === "/";
    } catch (e) {
      ret.error = e.errno;
    }
    return ret;
  },
  createPath(parent, path, canRead = undefined, canWrite = undefined) {
    parent = typeof parent === "string" ? parent : FS.getPath(parent);
    var parts = path.split("/").reverse();
    while (parts.length) {
      var part = parts.pop();
      if (!part) continue;
      var current = PATH.join2(parent, part);
      try {
        FS.mkdir(current);
      } catch (e) {
        if (e.errno != EEXIST) throw e;
      }
      parent = current;
    }
    return current;
  },
  createFile(parent, name, properties, canRead = undefined, canWrite = undefined) {
    var path = PATH.join2(typeof parent === "string" ? parent : FS.getPath(parent), name);
    var mode = FS_getMode(canRead, canWrite);
    return FS.create(path, mode);
  },
  createDataFile(parent, name, data = undefined, canRead = undefined, canWrite = undefined, canOwn = undefined) {
    var path = name;
    if (parent) {
      parent = typeof parent === "string" ? parent : FS.getPath(parent);
      path = name ? PATH.join2(parent, name) : parent;
    }
    var mode = FS_getMode(canRead, canWrite);
    var node = FS.create(path, mode);
    if (data) {
      data = FS_fileDataToTypedArray(data);
      // make sure we can write to the file
      FS.chmod(node, mode | S_IWUGO);
      var stream = FS.open(node, O_TRUNC | O_CREAT | O_WRONLY);
      FS.write(stream, data, 0, data.length, 0, canOwn);
      FS.close(stream);
      FS.chmod(node, mode);
    }
  },
  createDevice(parent, name, input = undefined, output = undefined) {
    var path = PATH.join2(typeof parent === "string" ? parent : FS.getPath(parent), name);
    var mode = FS_getMode(!!input, !!output);
    FS.createDevice.major ??= 64;
    var dev = FS.makedev(FS.createDevice.major++, 0);
    // Create a fake device that a set of stream ops to emulate
    // the old behavior.
    FS.registerDevice(dev, {
      open(stream) {
        stream.seekable = false;
      },
      close(stream) {
        // flush any pending line data
        if (output?.buffer?.length) {
          output(10);
        }
      },
      read(stream, buffer, offset, length, pos) {
        var bytesRead = 0;
        for (var i = 0; i < length; i++) {
          var result;
          try {
            result = input();
          } catch (e) {
            throw new FS.ErrnoError(EIO);
          }
          if (result === undefined && !bytesRead) {
            throw new FS.ErrnoError(EAGAIN);
          }
          if (result === null || result === undefined) break;
          bytesRead++;
          buffer[offset + i] = result;
        }
        if (bytesRead) {
          stream.node.atime = Date.now();
        }
        return bytesRead;
      },
      write(stream, buffer, offset, length, pos) {
        for (var i = 0; i < length; i++) {
          try {
            output(buffer[offset + i]);
          } catch (e) {
            throw new FS.ErrnoError(EIO);
          }
        }
        if (length) {
          stream.node.mtime = stream.node.ctime = Date.now();
        }
        return i;
      }
    });
    return FS.mkdev(path, mode, dev);
  },
  forceLoadFile(obj) {
    if (obj.isDevice || obj.isFolder || obj.link || obj.contents) return true;
    if (globalThis.XMLHttpRequest) {
      abort("Lazy loading should have been performed (contents set) in createLazyFile, but it was not. Lazy loading only works in web workers. Use --embed-file or --preload-file in emcc on the main thread.");
    } else {
      // Command-line.
      try {
        obj.contents = readBinary(obj.url);
      } catch (e) {
        throw new FS.ErrnoError(EIO);
      }
    }
  },
  createLazyFile(parent, name, url, canRead = undefined, canWrite = undefined) {
    // Lazy chunked Uint8Array (implements get and length from Uint8Array).
    // Actual getting is abstracted away for eventual reuse.
    class LazyUint8Array {
      lengthKnown=false;
      chunks=[];
      // Loaded chunks. Index is the chunk number
      get(idx) {
        if (idx > this.length - 1 || idx < 0) {
          return undefined;
        }
        var chunkOffset = idx % this.chunkSize;
        var chunkNum = (idx / this.chunkSize) | 0;
        return this.getter(chunkNum)[chunkOffset];
      }
      setDataGetter(getter) {
        this.getter = getter;
      }
      cacheLength() {
        // Find length
        var xhr = new XMLHttpRequest;
        xhr.open("HEAD", url, false);
        xhr.send(null);
        if (!(xhr.status >= 200 && xhr.status < 300 || xhr.status === 304)) abort(`Couldn't load ${url}. Status: ${xhr.status}`);
        var datalength = Number(xhr.getResponseHeader("Content-length"));
        var header;
        var hasByteServing = (header = xhr.getResponseHeader("Accept-Ranges")) && header === "bytes";
        var usesGzip = (header = xhr.getResponseHeader("Content-Encoding")) && header === "gzip";
        var chunkSize = 1024 * 1024;
        // Chunk size in bytes
        if (!hasByteServing) chunkSize = datalength;
        // Function to get a range from the remote URL.
        var doXHR = (from, to) => {
          if (from > to) abort(`invalid range (${from}, ${to}) or no bytes requested!`);
          if (to > datalength - 1) abort(`only ${datalength} bytes available! programmer error!`);
          // TODO: Use mozResponseArrayBuffer, responseStream, etc. if available.
          var xhr = new XMLHttpRequest;
          xhr.open("GET", url, false);
          if (datalength !== chunkSize) xhr.setRequestHeader("Range", `bytes=${from}-${to}`);
          // Some hints to the browser that we want binary data.
          xhr.responseType = "arraybuffer";
          if (xhr.overrideMimeType) {
            xhr.overrideMimeType("text/plain; charset=x-user-defined");
          }
          xhr.send(null);
          if (!(xhr.status >= 200 && xhr.status < 300 || xhr.status === 304)) abort(`Couldn't load ${url}. Status: ${xhr.status}`);
          if (xhr.response !== undefined) {
            return new Uint8Array(/** @type{Array<number>} */ (xhr.response || []));
          }
          return intArrayFromString(xhr.responseText ?? "", true);
        };
        var lazyArray = this;
        lazyArray.setDataGetter(chunkNum => {
          var start = chunkNum * chunkSize;
          var end = (chunkNum + 1) * chunkSize - 1;
          // including this byte
          end = Math.min(end, datalength - 1);
          // if datalength-1 is selected, this is the last block
          if (typeof lazyArray.chunks[chunkNum] === "undefined") {
            lazyArray.chunks[chunkNum] = doXHR(start, end);
          }
          if (typeof lazyArray.chunks[chunkNum] === "undefined") abort("doXHR failed!");
          return lazyArray.chunks[chunkNum];
        });
        if (usesGzip || !datalength) {
          // if the server uses gzip or doesn't supply the length, we have to download the whole file to get the (uncompressed) length
          chunkSize = datalength = 1;
          // this will force getter(0)/doXHR do download the whole file
          datalength = this.getter(0).length;
          chunkSize = datalength;
          out("LazyFiles on gzip forces download of the whole file when length is accessed");
        }
        this._length = datalength;
        this._chunkSize = chunkSize;
        this.lengthKnown = true;
      }
      get length() {
        if (!this.lengthKnown) {
          this.cacheLength();
        }
        return this._length;
      }
      get chunkSize() {
        if (!this.lengthKnown) {
          this.cacheLength();
        }
        return this._chunkSize;
      }
    }
    if (globalThis.XMLHttpRequest) {
      if (!ENVIRONMENT_IS_WORKER) abort("Cannot do synchronous binary XHRs outside webworkers in modern browsers. Use --embed-file or --preload-file in emcc");
      var lazyArray = new LazyUint8Array;
      var properties = {
        isDevice: false,
        contents: lazyArray
      };
    } else {
      var properties = {
        isDevice: false,
        url
      };
    }
    var node = FS.createFile(parent, name, properties, canRead, canWrite);
    // This is a total hack, but I want to get this lazy file code out of the
    // core of MEMFS. If we want to keep this lazy file concept I feel it should
    // be its own thin LAZYFS proxying calls to MEMFS.
    if (properties.contents) {
      node.contents = properties.contents;
    } else if (properties.url) {
      node.contents = null;
      node.url = properties.url;
    }
    // Add a function that defers querying the file size until it is asked the first time.
    Object.defineProperties(node, {
      usedBytes: {
        get: function() {
          return this.contents.length;
        }
      }
    });
    // override each stream op with one that tries to force load the lazy file first
    var stream_ops = {};
    for (const [key, fn] of Object.entries(node.stream_ops)) {
      stream_ops[key] = (...args) => {
        FS.forceLoadFile(node);
        return fn(...args);
      };
    }
    function writeChunks(stream, buffer, offset, length, position) {
      var contents = stream.node.contents;
      if (position >= contents.length) return 0;
      var size = Math.min(contents.length - position, length);
      if (contents.slice) {
        // normal array
        for (var i = 0; i < size; i++) {
          buffer[offset + i] = contents[position + i];
        }
      } else {
        for (var i = 0; i < size; i++) {
          // LazyUint8Array from sync binary XHR
          buffer[offset + i] = contents.get(position + i);
        }
      }
      return size;
    }
    // use a custom read function
    stream_ops.read = (stream, buffer, offset, length, position) => {
      FS.forceLoadFile(node);
      return writeChunks(stream, buffer, offset, length, position);
    };
    // use a custom mmap function
    stream_ops.mmap = (stream, length, position, prot, flags) => {
      FS.forceLoadFile(node);
      var ptr = mmapAlloc(length);
      if (!ptr) {
        throw new FS.ErrnoError(ENOMEM);
      }
      writeChunks(stream, HEAP8, ptr, length, position);
      return {
        ptr,
        allocated: true
      };
    };
    node.stream_ops = stream_ops;
    return node;
  }
};

const AT_FDCWD = -100;

/** @type {!Int32Array} */ var HEAP32;

/** not-@type {!BigInt64Array} */ var HEAP64;

/** @type {!Uint32Array} */ var HEAPU32;

/** @type {!Uint8Array} */ var HEAPU8;

var UTF8ToString_cache = {};

/**
   * Given a pointer 'ptr' to a null-terminated UTF8-encoded string in the
   * emscripten HEAP, returns a copy of that string as a Javascript String object.
   *
   * @param {number} ptr
   * @param {number=} maxBytesToRead - An optional length that specifies the
   *   maximum number of bytes to read. You can omit this parameter to scan the
   *   string until the first 0 byte. If maxBytesToRead is passed, and the string
   *   at [ptr, ptr+maxBytesToReadr[ contains a null byte in the middle, then the
   *   string will cut short at that byte index.
   * @param {boolean=} ignoreNul - If true, the function will not stop on a NUL character.
   * @return {string}
   */ var UTF8ToString = (ptr, maxBytesToRead, ignoreNul) => {
  // Only cache full string reads (when maxBytesToRead is omitted).
  // We use `== null` here since its shorter than `=== undefined`
  var useCache = maxBytesToRead == null && ptr >= 1024 && ptr < 82980;
  if (useCache) {
    var rtn = UTF8ToString_cache[ptr];
    if (rtn != null) {
      return rtn;
    }
  }
  var rtn = ptr ? UTF8ArrayToString(HEAPU8, ptr, maxBytesToRead, ignoreNul) : "";
  if (useCache) {
    UTF8ToString_cache[ptr] = rtn;
  }
  return rtn;
};

var SYSCALLS = {
  currentUmask: 18,
  calculateAt(dirfd, path, allowEmpty = false) {
    if (PATH.isAbs(path)) {
      return path;
    }
    // relative path
    var dir;
    if (dirfd === AT_FDCWD) {
      dir = FS.cwd();
    } else {
      var dirstream = SYSCALLS.getStreamFromFD(dirfd);
      dir = dirstream.path;
    }
    if (path.length == 0) {
      if (!allowEmpty) {
        throw new FS.ErrnoError(ENOENT);
      }
      return dir;
    }
    return dir + "/" + path;
  },
  writeStat(buf, stat) {
    HEAPU32[((buf) >> 2)] = stat.dev;
    HEAPU32[(((buf) + (4)) >> 2)] = stat.mode;
    HEAPU32[(((buf) + (8)) >> 2)] = stat.nlink;
    HEAPU32[(((buf) + (12)) >> 2)] = stat.uid;
    HEAPU32[(((buf) + (16)) >> 2)] = stat.gid;
    HEAPU32[(((buf) + (20)) >> 2)] = stat.rdev;
    HEAP64[(((buf) + (24)) >> 3)] = BigInt(stat.size);
    HEAP32[(((buf) + (32)) >> 2)] = 4096;
    HEAP32[(((buf) + (36)) >> 2)] = stat.blocks;
    var atime = stat.atime.getTime();
    var mtime = stat.mtime.getTime();
    var ctime = stat.ctime.getTime();
    HEAP64[(((buf) + (40)) >> 3)] = BigInt(Math.floor(atime / 1e3));
    HEAPU32[(((buf) + (48)) >> 2)] = (atime % 1e3) * 1e3 * 1e3;
    HEAP64[(((buf) + (56)) >> 3)] = BigInt(Math.floor(mtime / 1e3));
    HEAPU32[(((buf) + (64)) >> 2)] = (mtime % 1e3) * 1e3 * 1e3;
    HEAP64[(((buf) + (72)) >> 3)] = BigInt(Math.floor(ctime / 1e3));
    HEAPU32[(((buf) + (80)) >> 2)] = (ctime % 1e3) * 1e3 * 1e3;
    HEAP64[(((buf) + (88)) >> 3)] = BigInt(stat.ino);
    return 0;
  },
  writeStatFs(buf, stats) {
    HEAPU32[(((buf) + (4)) >> 2)] = stats.bsize;
    HEAPU32[(((buf) + (60)) >> 2)] = stats.bsize;
    HEAP64[(((buf) + (8)) >> 3)] = BigInt(stats.blocks);
    HEAP64[(((buf) + (16)) >> 3)] = BigInt(stats.bfree);
    HEAP64[(((buf) + (24)) >> 3)] = BigInt(stats.bavail);
    HEAP64[(((buf) + (32)) >> 3)] = BigInt(stats.files);
    HEAP64[(((buf) + (40)) >> 3)] = BigInt(stats.ffree);
    HEAPU32[(((buf) + (48)) >> 2)] = stats.fsid;
    HEAPU32[(((buf) + (64)) >> 2)] = stats.flags;
    // ST_NOSUID
    HEAPU32[(((buf) + (56)) >> 2)] = stats.namelen;
  },
  doMsync(addr, stream, len, flags, offset) {
    if (!FS.isFile(stream.node.mode)) {
      throw new FS.ErrnoError(ENODEV);
    }
    if (flags & MAP_PRIVATE) {
      // MAP_PRIVATE calls need not to be synced back to underlying fs
      return 0;
    }
    var buffer = HEAPU8.subarray(addr, addr + len);
    FS.msync(stream, buffer, offset, len, flags);
  },
  getStreamFromFD(fd) {
    var stream = FS.getStreamChecked(fd);
    return stream;
  },
  varargs: undefined,
  getStr(ptr) {
    var ret = UTF8ToString(ptr);
    return ret;
  }
};

function ___syscall_chdir(path) {
  try {
    path = SYSCALLS.getStr(path);
    FS.chdir(path);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_dup(fd) {
  try {
    var old = SYSCALLS.getStreamFromFD(fd);
    return FS.dupStream(old).fd;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const O_CLOEXEC = 524288;

function ___syscall_dup3(fd, newfd, flags) {
  try {
    if (fd === newfd) return -EINVAL;
    if (flags & ~O_CLOEXEC) return -EINVAL;
    var old = SYSCALLS.getStreamFromFD(fd);
    // Check newfd is within range of valid open file descriptors.
    if (newfd < 0 || newfd >= FS_MAX_OPEN_FDS) return -EBADF;
    var existing = FS.getStream(newfd);
    if (existing) FS.close(existing);
    var stream = FS.dupStream(old, newfd);
    if (flags & O_CLOEXEC) {
      stream.flags |= O_CLOEXEC;
    }
    return stream.fd;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const R_OK = 4;

const S_IRWXO = 7;

const W_OK = 2;

const X_OK = 1;

function ___syscall_faccessat(dirfd, path, amode, flags) {
  try {
    path = SYSCALLS.getStr(path);
    path = SYSCALLS.calculateAt(dirfd, path);
    if (amode & ~S_IRWXO) {
      // need a valid mode
      return -EINVAL;
    }
    var lookup = FS.lookupPath(path, {
      follow: true
    });
    var node = lookup.node;
    if (!node) {
      return -ENOENT;
    }
    var perms = "";
    if (amode & R_OK) perms += "r";
    if (amode & W_OK) perms += "w";
    if (amode & X_OK) perms += "x";
    if (perms && FS.nodePermissions(node, perms)) {
      return -EACCES;
    }
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const F_DUPFD = 0;

const F_GETFD = 1;

const F_GETFL = 3;

const F_GETLK = 12;

const F_SETFD = 2;

const F_SETFL = 4;

const F_SETLK = 13;

const F_SETLKW = 14;

const F_UNLCK = 2;

/** @type {!Int16Array} */ var HEAP16;

const O_ASYNC = 8192;

const O_DIRECT = 16384;

const O_NOATIME = 262144;

const O_NONBLOCK = 2048;

var syscallGetVarargI = () => {
  // the `+` prepended here is necessary to convince the JSCompiler that varargs is indeed a number.
  var ret = HEAP32[((+SYSCALLS.varargs) >> 2)];
  SYSCALLS.varargs += 4;
  return ret;
};

function ___syscall_fcntl64(fd, cmd, varargs) {
  SYSCALLS.varargs = varargs;
  try {
    var stream = SYSCALLS.getStreamFromFD(fd);
    switch (cmd) {
     case F_DUPFD:
      {
        var arg = syscallGetVarargI();
        if (arg < 0) {
          return -EINVAL;
        }
        while (FS.streams[arg]) {
          arg++;
        }
        var newStream;
        newStream = FS.dupStream(stream, arg);
        return newStream.fd;
      }

     case F_GETFD:
     case F_SETFD:
      return 0;

     // FD_CLOEXEC makes no sense for a single process.
      case F_GETFL:
      return stream.flags;

     case F_SETFL:
      {
        var arg = syscallGetVarargI();
        var mask = O_APPEND | O_ASYNC | O_DIRECT | O_NOATIME | O_NONBLOCK;
        stream.flags = (stream.flags & ~mask) | (arg & mask);
        return 0;
      }

     case F_GETLK:
      {
        var arg = syscallGetVarargP();
        var offset = 0;
        // We're always unlocked.
        HEAP16[(((arg) + (offset)) >> 1)] = F_UNLCK;
        return 0;
      }

     case F_SETLK:
     case F_SETLKW:
      // Pretend that the locking is successful. These are process-level locks,
      // and Emscripten programs are a single process. If we supported linking a
      // filesystem between programs, we'd need to do more here.
      // See https://github.com/emscripten-core/emscripten/issues/23697
      return 0;
    }
    return -EINVAL;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_fstat64(fd, buf) {
  try {
    return SYSCALLS.writeStat(buf, FS.fstat(fd));
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const INT53_MAX = 9007199254740992;

const INT53_MIN = -9007199254740992;

var bigintToI53Checked = num => (num < INT53_MIN || num > INT53_MAX) ? NaN : Number(num);

function ___syscall_ftruncate64(fd, length) {
  length = bigintToI53Checked(length);
  try {
    if (isNaN(length)) return -EFBIG;
    FS.ftruncate(fd, length);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const ERANGE = 68;

var stringToUTF8 = (str, outPtr, maxBytesToWrite) => stringToUTF8Array(str, HEAPU8, outPtr, maxBytesToWrite);

function ___syscall_getcwd(buf, size) {
  try {
    if (!size) return -EINVAL;
    var cwd = FS.cwd();
    var cwdLengthInBytes = lengthBytesUTF8(cwd) + 1;
    if (size < cwdLengthInBytes) return -ERANGE;
    stringToUTF8(cwd, buf, size);
    return cwdLengthInBytes;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const DT_CHR = 2;

const DT_DIR = 4;

const DT_LNK = 10;

const DT_REG = 8;

function ___syscall_getdents64(fd, dirp, count) {
  try {
    var stream = SYSCALLS.getStreamFromFD(fd);
    stream.getdents ||= FS.readdir(stream.path);
    var struct_size = 280;
    var pos = 0;
    var off = FS.llseek(stream, 0, SEEK_CUR);
    var startIdx = Math.floor(off / struct_size);
    var endIdx = Math.min(stream.getdents.length, startIdx + Math.floor(count / struct_size));
    for (var idx = startIdx; idx < endIdx; idx++) {
      var id;
      var type;
      var name = stream.getdents[idx];
      if (name === ".") {
        id = stream.node.id;
        type = DT_DIR;
      } else if (name === "..") {
        var lookup = FS.lookupPath(stream.path, {
          parent: true
        });
        id = lookup.node.id;
        type = DT_DIR;
      } else {
        var child;
        try {
          child = FS.lookupNode(stream.node, name);
        } catch (e) {
          // If the entry is not a directory, file, or symlink, nodefs
          // lookupNode will raise EINVAL. Skip these and continue.
          if (e?.errno === EINVAL) {
            continue;
          }
          throw e;
        }
        id = child.id;
        type = FS.isChrdev(child.mode) ? DT_CHR : // character device.
        FS.isDir(child.mode) ? DT_DIR : // directory
        FS.isLink(child.mode) ? DT_LNK : // symbolic link.
        DT_REG;
      }
      HEAP64[((dirp + pos) >> 3)] = BigInt(id);
      HEAP64[(((dirp + pos) + (8)) >> 3)] = BigInt((idx + 1) * struct_size);
      HEAP16[(((dirp + pos) + (16)) >> 1)] = 280;
      HEAP8[(dirp + pos) + (18)] = type;
      stringToUTF8(name, dirp + pos + 19, NAME_MAX + 1);
      pos += struct_size;
    }
    FS.llseek(stream, idx * struct_size, SEEK_SET);
    return pos;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const FIONBIO = 21537;

const FIONREAD = 21531;

const NCCS = 32;

const TCFLSH = 21515;

const TCGETA = 21509;

const TCGETS = 21505;

const TCSETA = 21510;

const TCSETAF = 21512;

const TCSETAW = 21511;

const TCSETS = 21506;

const TCSETSF = 21508;

const TCSETSW = 21507;

const TIOCGPGRP = 21519;

const TIOCGWINSZ = 21523;

const TIOCSPGRP = 21520;

const TIOCSWINSZ = 21524;

function ___syscall_ioctl(fd, op, varargs) {
  SYSCALLS.varargs = varargs;
  try {
    var stream = SYSCALLS.getStreamFromFD(fd);
    switch (op) {
     case TCGETA:
      {
        if (!stream.tty) return -ENOTTY;
        return 0;
      }

     case TCGETS:
      {
        if (!stream.tty) return -ENOTTY;
        if (stream.tty.ops.ioctl_tcgets) {
          var termios = stream.tty.ops.ioctl_tcgets(stream);
          var argp = syscallGetVarargP();
          HEAP32[((argp) >> 2)] = termios.c_iflag || 0;
          HEAP32[(((argp) + (4)) >> 2)] = termios.c_oflag || 0;
          HEAP32[(((argp) + (8)) >> 2)] = termios.c_cflag || 0;
          HEAP32[(((argp) + (12)) >> 2)] = termios.c_lflag || 0;
          for (var i = 0; i < NCCS; i++) {
            HEAP8[(argp + i) + (17)] = termios.c_cc[i] || 0;
          }
          return 0;
        }
        return 0;
      }

     case TCSETA:
     case TCSETAW:
     case TCSETAF:
      {
        if (!stream.tty) return -ENOTTY;
        return 0;
      }

     case TCSETS:
     case TCSETSW:
     case TCSETSF:
      {
        if (!stream.tty) return -ENOTTY;
        if (stream.tty.ops.ioctl_tcsets) {
          var argp = syscallGetVarargP();
          var c_iflag = HEAP32[((argp) >> 2)];
          var c_oflag = HEAP32[(((argp) + (4)) >> 2)];
          var c_cflag = HEAP32[(((argp) + (8)) >> 2)];
          var c_lflag = HEAP32[(((argp) + (12)) >> 2)];
          var c_cc = [];
          for (var i = 0; i < NCCS; i++) {
            c_cc.push(HEAP8[(argp + i) + (17)]);
          }
          return stream.tty.ops.ioctl_tcsets(stream.tty, op, {
            c_iflag,
            c_oflag,
            c_cflag,
            c_lflag,
            c_cc
          });
        }
        return 0;
      }

     case TIOCGPGRP:
      {
        if (!stream.tty) return -ENOTTY;
        var argp = syscallGetVarargP();
        HEAP32[((argp) >> 2)] = 0;
        return 0;
      }

     case TIOCSPGRP:
      {
        if (!stream.tty) return -ENOTTY;
        return -EINVAL;
      }

     case FIONBIO:
     case FIONREAD:
      {
        var argp = syscallGetVarargP();
        return FS.ioctl(stream, op, argp);
      }

     case TIOCGWINSZ:
      {
        // TODO: in theory we should write to the winsize struct that gets
        // passed in, but for now musl doesn't read anything on it
        if (!stream.tty) return -ENOTTY;
        if (stream.tty.ops.ioctl_tiocgwinsz) {
          var winsize = stream.tty.ops.ioctl_tiocgwinsz(stream.tty);
          var argp = syscallGetVarargP();
          HEAP16[((argp) >> 1)] = winsize[0];
          HEAP16[(((argp) + (2)) >> 1)] = winsize[1];
        }
        return 0;
      }

     case TIOCSWINSZ:
      {
        // TODO: technically, this ioctl call should change the window size.
        // but, since emscripten doesn't have any concept of a terminal window
        // yet, we'll just silently throw it away as we do TIOCGWINSZ
        if (!stream.tty) return -ENOTTY;
        return 0;
      }

     case TCFLSH:
      {
        if (!stream.tty) return -ENOTTY;
        return 0;
      }

     default:
      return -EINVAL;
    }
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_lstat64(path, buf) {
  try {
    path = SYSCALLS.getStr(path);
    return SYSCALLS.writeStat(buf, FS.lstat(path));
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_mkdirat(dirfd, path, mode) {
  try {
    path = SYSCALLS.getStr(path);
    path = SYSCALLS.calculateAt(dirfd, path);
    mode &= ~SYSCALLS.currentUmask;
    FS.mkdir(path, mode);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const AT_EMPTY_PATH = 4096;

const AT_NO_AUTOMOUNT = 2048;

const AT_SYMLINK_NOFOLLOW = 256;

function ___syscall_newfstatat(dirfd, path, buf, flags) {
  try {
    path = SYSCALLS.getStr(path);
    var nofollow = flags & AT_SYMLINK_NOFOLLOW;
    var allowEmpty = flags & AT_EMPTY_PATH;
    flags = flags & (~(AT_SYMLINK_NOFOLLOW | AT_EMPTY_PATH | AT_NO_AUTOMOUNT));
    path = SYSCALLS.calculateAt(dirfd, path, allowEmpty);
    return SYSCALLS.writeStat(buf, nofollow ? FS.lstat(path) : FS.stat(path));
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_openat(dirfd, path, flags, varargs) {
  SYSCALLS.varargs = varargs;
  try {
    path = SYSCALLS.getStr(path);
    path = SYSCALLS.calculateAt(dirfd, path);
    var mode = varargs ? syscallGetVarargI() : 0;
    if (flags & O_CREAT) {
      mode &= ~SYSCALLS.currentUmask;
    }
    return FS.open(path, flags, mode).fd;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_readlinkat(dirfd, path, buf, bufsize) {
  try {
    path = SYSCALLS.getStr(path);
    path = SYSCALLS.calculateAt(dirfd, path);
    if (bufsize <= 0) return -EINVAL;
    var ret = FS.readlink(path);
    var len = Math.min(bufsize, lengthBytesUTF8(ret));
    var endChar = HEAP8[buf + len];
    stringToUTF8(ret, buf, bufsize + 1);
    // readlink is one of the rare functions that write out a C string, but does never append a null to the output buffer(!)
    // stringToUTF8() always appends a null byte, so restore the character under the null byte after the write.
    HEAP8[buf + len] = endChar;
    return len;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_renameat(olddirfd, oldpath, newdirfd, newpath) {
  try {
    oldpath = SYSCALLS.getStr(oldpath);
    newpath = SYSCALLS.getStr(newpath);
    oldpath = SYSCALLS.calculateAt(olddirfd, oldpath);
    newpath = SYSCALLS.calculateAt(newdirfd, newpath);
    FS.rename(oldpath, newpath);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_rmdir(path) {
  try {
    path = SYSCALLS.getStr(path);
    FS.rmdir(path);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_stat64(path, buf) {
  try {
    path = SYSCALLS.getStr(path);
    return SYSCALLS.writeStat(buf, FS.stat(path));
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function ___syscall_truncate64(path, length) {
  length = bigintToI53Checked(length);
  try {
    if (isNaN(length)) return -EFBIG;
    path = SYSCALLS.getStr(path);
    FS.truncate(path, length);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

const AT_REMOVEDIR = 512;

function ___syscall_unlinkat(dirfd, path, flags) {
  try {
    path = SYSCALLS.getStr(path);
    path = SYSCALLS.calculateAt(dirfd, path);
    if (!flags) {
      FS.unlink(path);
    } else if (flags === AT_REMOVEDIR) {
      FS.rmdir(path);
    } else {
      return -EINVAL;
    }
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return -e.errno;
  }
}

function __gmtime_js(time, tmPtr) {
  time = bigintToI53Checked(time);
  var date = new Date(time * 1e3);
  if (isNaN(date.getTime())) {
    return 1;
  }
  HEAP32[((tmPtr) >> 2)] = date.getUTCSeconds();
  HEAP32[(((tmPtr) + (4)) >> 2)] = date.getUTCMinutes();
  HEAP32[(((tmPtr) + (8)) >> 2)] = date.getUTCHours();
  HEAP32[(((tmPtr) + (12)) >> 2)] = date.getUTCDate();
  HEAP32[(((tmPtr) + (16)) >> 2)] = date.getUTCMonth();
  HEAP32[(((tmPtr) + (20)) >> 2)] = date.getUTCFullYear() - 1900;
  HEAP32[(((tmPtr) + (24)) >> 2)] = date.getUTCDay();
  var start = Date.UTC(date.getUTCFullYear(), 0, 1, 0, 0, 0, 0);
  var yday = ((date.getTime() - start) / (1e3 * 60 * 60 * 24)) | 0;
  HEAP32[(((tmPtr) + (28)) >> 2)] = yday;
  return 0;
}

var MONTH_DAYS_LEAP_CUMULATIVE = [ 0, 31, 60, 91, 121, 152, 182, 213, 244, 274, 305, 335 ];

var MONTH_DAYS_REGULAR_CUMULATIVE = [ 0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334 ];

var isLeapYear = year => year % 4 === 0 && (year % 100 !== 0 || year % 400 === 0);

var ydayFromDate = date => {
  var leap = isLeapYear(date.getFullYear());
  var monthDaysCumulative = (leap ? MONTH_DAYS_LEAP_CUMULATIVE : MONTH_DAYS_REGULAR_CUMULATIVE);
  var yday = monthDaysCumulative[date.getMonth()] + date.getDate() - 1;
  // -1 since it's days since Jan 1
  return yday;
};

function __localtime_js(time, tmPtr) {
  time = bigintToI53Checked(time);
  var date = new Date(time * 1e3);
  if (isNaN(date.getTime())) {
    return 1;
  }
  HEAP32[((tmPtr) >> 2)] = date.getSeconds();
  HEAP32[(((tmPtr) + (4)) >> 2)] = date.getMinutes();
  HEAP32[(((tmPtr) + (8)) >> 2)] = date.getHours();
  HEAP32[(((tmPtr) + (12)) >> 2)] = date.getDate();
  HEAP32[(((tmPtr) + (16)) >> 2)] = date.getMonth();
  HEAP32[(((tmPtr) + (20)) >> 2)] = date.getFullYear() - 1900;
  HEAP32[(((tmPtr) + (24)) >> 2)] = date.getDay();
  var yday = ydayFromDate(date) | 0;
  HEAP32[(((tmPtr) + (28)) >> 2)] = yday;
  HEAP32[(((tmPtr) + (36)) >> 2)] = -(date.getTimezoneOffset() * 60);
  // Attention: DST is in December in South, and some regions don't have DST at all.
  var start = new Date(date.getFullYear(), 0, 1);
  var summerOffset = new Date(date.getFullYear(), 6, 1).getTimezoneOffset();
  var winterOffset = start.getTimezoneOffset();
  var dst = (summerOffset != winterOffset && date.getTimezoneOffset() == Math.min(winterOffset, summerOffset)) | 0;
  HEAP32[(((tmPtr) + (32)) >> 2)] = dst;
  return 0;
}

function __mktime_js(tmPtr) {
  var ret = ((() => {
    var date = new Date(HEAP32[(((tmPtr) + (20)) >> 2)] + 1900, HEAP32[(((tmPtr) + (16)) >> 2)], HEAP32[(((tmPtr) + (12)) >> 2)], HEAP32[(((tmPtr) + (8)) >> 2)], HEAP32[(((tmPtr) + (4)) >> 2)], HEAP32[((tmPtr) >> 2)], 0);
    if (isNaN(date.getTime())) {
      return -1;
    }
    // There's an ambiguous hour when the time goes back; the tm_isdst field is
    // used to disambiguate it.  Date() basically guesses, so we fix it up if it
    // guessed wrong, or fill in tm_isdst with the guess if it's -1.
    var dst = HEAP32[(((tmPtr) + (32)) >> 2)];
    var guessedOffset = date.getTimezoneOffset();
    var start = new Date(date.getFullYear(), 0, 1);
    var summerOffset = new Date(date.getFullYear(), 6, 1).getTimezoneOffset();
    var winterOffset = start.getTimezoneOffset();
    var dstOffset = Math.min(winterOffset, summerOffset);
    // DST is in December in South
    if (dst < 0) {
      // Attention: some regions don't have DST at all.
      dst = Number(summerOffset != winterOffset && dstOffset == guessedOffset);
    } else if ((dst > 0) != (dstOffset == guessedOffset)) {
      var nonDstOffset = Math.max(winterOffset, summerOffset);
      var trueOffset = dst > 0 ? dstOffset : nonDstOffset;
      // Don't try setMinutes(date.getMinutes() + ...) -- it's messed up.
      date.setTime(date.getTime() + (trueOffset - guessedOffset) * 6e4);
      if (isNaN(date.getTime())) {
        return -1;
      }
    }
    HEAP32[(((tmPtr) + (32)) >> 2)] = dst;
    HEAP32[(((tmPtr) + (24)) >> 2)] = date.getDay();
    var yday = ydayFromDate(date) | 0;
    HEAP32[(((tmPtr) + (28)) >> 2)] = yday;
    // To match expected behavior, update fields from date
    HEAP32[((tmPtr) >> 2)] = date.getSeconds();
    HEAP32[(((tmPtr) + (4)) >> 2)] = date.getMinutes();
    HEAP32[(((tmPtr) + (8)) >> 2)] = date.getHours();
    HEAP32[(((tmPtr) + (12)) >> 2)] = date.getDate();
    HEAP32[(((tmPtr) + (16)) >> 2)] = date.getMonth();
    HEAP32[(((tmPtr) + (20)) >> 2)] = date.getYear();
    // Return time in seconds
    return date.getTime() / 1e3;
  }))();
  return BigInt(ret);
}

function __timegm_js(tmPtr) {
  var ret = ((() => {
    var time = Date.UTC(HEAP32[(((tmPtr) + (20)) >> 2)] + 1900, HEAP32[(((tmPtr) + (16)) >> 2)], HEAP32[(((tmPtr) + (12)) >> 2)], HEAP32[(((tmPtr) + (8)) >> 2)], HEAP32[(((tmPtr) + (4)) >> 2)], HEAP32[((tmPtr) >> 2)], 0);
    var date = new Date(time);
    if (isNaN(date.getTime())) {
      return -1;
    }
    HEAP32[(((tmPtr) + (24)) >> 2)] = date.getUTCDay();
    var start = Date.UTC(date.getUTCFullYear(), 0, 1, 0, 0, 0, 0);
    var yday = ((date.getTime() - start) / (1e3 * 60 * 60 * 24)) | 0;
    HEAP32[(((tmPtr) + (28)) >> 2)] = yday;
    return date.getTime() / 1e3;
  }))();
  return BigInt(ret);
}

const TZNAME_MAX = 16;

var __tzset_js = (timezone, daylight, std_name, dst_name) => {
  // TODO: Use (malleable) environment variables instead of system settings.
  var currentYear = (new Date).getFullYear();
  var winter = new Date(currentYear, 0, 1);
  var summer = new Date(currentYear, 6, 1);
  var winterOffset = winter.getTimezoneOffset();
  var summerOffset = summer.getTimezoneOffset();
  // Local standard timezone offset. Local standard time is not adjusted for
  // daylight savings.  This code uses the fact that getTimezoneOffset returns
  // a greater value during Standard Time versus Daylight Saving Time (DST).
  // Thus it determines the expected output during Standard Time, and it
  // compares whether the output of the given date the same (Standard) or less
  // (DST).
  var stdTimezoneOffset = Math.max(winterOffset, summerOffset);
  // timezone is specified as seconds west of UTC ("The external variable
  // `timezone` shall be set to the difference, in seconds, between
  // Coordinated Universal Time (UTC) and local standard time."), the same
  // as returned by stdTimezoneOffset.
  // See http://pubs.opengroup.org/onlinepubs/009695399/functions/tzset.html
  HEAPU32[((timezone) >> 2)] = stdTimezoneOffset * 60;
  HEAP32[((daylight) >> 2)] = Number(winterOffset != summerOffset);
  var extractZone = timezoneOffset => {
    // Why inverse sign?
    // Read here https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Date/getTimezoneOffset
    var sign = timezoneOffset >= 0 ? "-" : "+";
    var absOffset = Math.abs(timezoneOffset);
    var hours = String(Math.floor(absOffset / 60)).padStart(2, "0");
    var minutes = String(absOffset % 60).padStart(2, "0");
    return `UTC${sign}${hours}${minutes}`;
  };
  var winterName = extractZone(winterOffset);
  var summerName = extractZone(summerOffset);
  if (summerOffset < winterOffset) {
    // Northern hemisphere
    stringToUTF8(winterName, std_name, TZNAME_MAX + 1);
    stringToUTF8(summerName, dst_name, TZNAME_MAX + 1);
  } else {
    stringToUTF8(winterName, dst_name, TZNAME_MAX + 1);
    stringToUTF8(summerName, std_name, TZNAME_MAX + 1);
  }
};

const __WASI_CLOCKID_REALTIME = 0;

const __WASI_CLOCKID_THREAD_CPUTIME_ID = 3;

var checkWasiClock = clock_id => clock_id >= __WASI_CLOCKID_REALTIME && clock_id <= __WASI_CLOCKID_THREAD_CPUTIME_ID;

const nowIsMonotonic = 1;

var _emscripten_date_now = () => Date.now();

var _emscripten_get_now = () => performance.now();

function _clock_time_get(clk_id, ignored_precision, ptime) {
  ignored_precision = bigintToI53Checked(ignored_precision);
  if (!checkWasiClock(clk_id)) {
    return EINVAL;
  }
  var now;
  // all wasi clocks but realtime are monotonic
  if (clk_id === __WASI_CLOCKID_REALTIME) {
    now = _emscripten_date_now();
  } else if (nowIsMonotonic) {
    now = _emscripten_get_now();
  } else {
    return ENOSYS;
  }
  // "now" is in ms, and wasi times are in ns.
  var nsec = Math.round(now * 1e6);
  HEAP64[((ptime) >> 3)] = BigInt(nsec);
  return 0;
}

/** @type {!Float64Array} */ var HEAPF64;

var readEmAsmArgsArray = [];

var readEmAsmArgs = (sigPtr, buf) => {
  readEmAsmArgsArray.length = 0;
  var ch;
  // Most arguments are i32s, so shift the buffer pointer so it is a plain
  // index into HEAP32.
  while (ch = HEAPU8[sigPtr++]) {
    // Floats are always passed as doubles, so all types except for 'i'
    // are 8 bytes and require alignment.
    var wide = (ch != 105);
    wide &= (ch != 112);
    buf += wide && (buf % 8) ? 4 : 0;
    readEmAsmArgsArray.push(// Special case for pointers under wasm64 or CAN_ADDRESS_2GB mode.
    ch == 112 ? HEAPU32[((buf) >> 2)] : ch == 106 ? HEAP64[((buf) >> 3)] : ch == 105 ? HEAP32[((buf) >> 2)] : HEAPF64[((buf) >> 3)]);
    buf += wide ? 8 : 4;
  }
  return readEmAsmArgsArray;
};

var runEmAsmFunction = (code, sigPtr, argbuf) => {
  var args = readEmAsmArgs(sigPtr, argbuf);
  return ASM_CONSTS[code](...args);
};

var _emscripten_asm_const_int = (code, sigPtr, argbuf) => runEmAsmFunction(code, sigPtr, argbuf);

var runtimeKeepaliveCounter = 0;

var __emscripten_runtime_keepalive_clear = () => {
  noExitRuntime = false;
  runtimeKeepaliveCounter = 0;
};

var keepRuntimeAlive = () => noExitRuntime || runtimeKeepaliveCounter > 0;

var _proc_exit = code => {
  EXITSTATUS = code;
  if (!keepRuntimeAlive()) {
    Module["onExit"]?.(code);
    ABORT = true;
  }
  quit_(code, new ExitStatus(code));
};

/** @param {boolean|number=} implicit */ var exitJS = (status, implicit) => {
  EXITSTATUS = status;
  _proc_exit(status);
};

var _emscripten_force_exit = status => {
  __emscripten_runtime_keepalive_clear();
  _exit(status);
};

var alignMemory = (size, alignment) => Math.ceil(size / alignment) * alignment;

var getHeapMax = () => // Stay one Wasm page short of 4GB: while e.g. Chrome is able to allocate
// full 4GB Wasm memories, the size will wrap back to 0 bytes in Wasm side
// for any code that deals with heap sizes, which would require special
// casing all heap size related code to treat 0 specially.
2147483648;

var growMemory = size => {
  var oldHeapSize = wasmMemory.buffer.byteLength;
  var pages = ((size - oldHeapSize + 65535) / 65536) | 0;
  try {
    // round size grow request up to wasm page size (fixed 64KB per spec)
    wasmMemory.grow(pages);
    // .grow() takes a delta compared to the previous size
    updateMemoryViews();
    return 1;
  } catch (e) {}
};

var _emscripten_resize_heap = requestedSize => {
  var oldSize = HEAPU8.length;
  // With CAN_ADDRESS_2GB or MEMORY64, pointers are already unsigned.
  requestedSize >>>= 0;
  // With multithreaded builds, races can happen (another thread might increase the size
  // in between), so return a failure, and let the caller retry.
  // Memory resize rules:
  // 1.  Always increase heap size to at least the requested size, rounded up
  //     to next page multiple.
  // 2a. If MEMORY_GROWTH_LINEAR_STEP == -1, excessively resize the heap
  //     geometrically: increase the heap size according to
  //     MEMORY_GROWTH_GEOMETRIC_STEP factor (default +20%), At most
  //     overreserve by MEMORY_GROWTH_GEOMETRIC_CAP bytes (default 96MB).
  // 2b. If MEMORY_GROWTH_LINEAR_STEP != -1, excessively resize the heap
  //     linearly: increase the heap size by at least
  //     MEMORY_GROWTH_LINEAR_STEP bytes.
  // 3.  Max size for the heap is capped at 2048MB-WASM_PAGE_SIZE, or by
  //     MAXIMUM_MEMORY, or by ASAN limit, depending on which is smallest
  // 4.  If we were unable to allocate as much memory, it may be due to
  //     over-eager decision to excessively reserve due to (3) above.
  //     Hence if an allocation fails, cut down on the amount of excess
  //     growth, in an attempt to succeed to perform a smaller allocation.
  // A limit is set for how much we can grow. We should not exceed that
  // (the wasm binary specifies it, so if we tried, we'd fail anyhow).
  var maxHeapSize = getHeapMax();
  if (requestedSize > maxHeapSize) {
    return false;
  }
  // Loop through potential heap size increases. If we attempt a too eager
  // reservation that fails, cut down on the attempted size and reserve a
  // smaller bump instead. (max 3 times, chosen somewhat arbitrarily)
  for (var cutDown = 1; cutDown <= 4; cutDown *= 2) {
    var overGrownHeapSize = oldSize * (1 + .2 / cutDown);
    // ensure geometric growth
    // but limit overreserving (default to capping at +96MB overgrowth at most)
    overGrownHeapSize = Math.min(overGrownHeapSize, requestedSize + 100663296);
    var newSize = Math.min(maxHeapSize, alignMemory(Math.max(requestedSize, overGrownHeapSize), 65536));
    var replacement = growMemory(newSize);
    if (replacement) {
      return true;
    }
  }
  return false;
};

var ENV = {};

var getExecutableName = () => thisProgram;

var getEnvStrings = () => {
  if (!getEnvStrings.strings) {
    // Default values.
    var lang = (globalThis.navigator?.language ?? "C").replace("-", "_") + ".UTF-8";
    var env = {
      "USER": "web_user",
      "LOGNAME": "web_user",
      "PATH": "/",
      "PWD": "/",
      "HOME": "/home/web_user",
      "LANG": lang,
      "_": getExecutableName()
    };
    // Apply the user-provided values, if any.
    for (var x in ENV) {
      // x is a key in ENV; if ENV[x] is undefined, that means it was
      // explicitly set to be so. We allow user code to do that to
      // force variables with default values to remain unset.
      if (ENV[x] === undefined) delete env[x]; else env[x] = ENV[x];
    }
    var strings = [];
    for (var x in env) {
      strings.push(`${x}=${env[x]}`);
    }
    getEnvStrings.strings = strings;
  }
  return getEnvStrings.strings;
};

var _environ_get = (__environ, environ_buf) => {
  var bufSize = 0;
  var envp = 0;
  for (var string of getEnvStrings()) {
    var ptr = environ_buf + bufSize;
    HEAPU32[(((__environ) + (envp)) >> 2)] = ptr;
    bufSize += stringToUTF8(string, ptr, Infinity) + 1;
    envp += 4;
  }
  return 0;
};

var _environ_sizes_get = (penviron_count, penviron_buf_size) => {
  var strings = getEnvStrings();
  HEAPU32[((penviron_count) >> 2)] = strings.length;
  var bufSize = 0;
  for (var string of strings) {
    bufSize += lengthBytesUTF8(string) + 1;
  }
  HEAPU32[((penviron_buf_size) >> 2)] = bufSize;
  return 0;
};

function _fd_close(fd) {
  try {
    var stream = SYSCALLS.getStreamFromFD(fd);
    FS.close(stream);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return e.errno;
  }
}

const __WASI_FILETYPE_CHARACTER_DEVICE = 2;

const __WASI_FILETYPE_DIRECTORY = 3;

const __WASI_FILETYPE_REGULAR_FILE = 4;

const __WASI_FILETYPE_SYMBOLIC_LINK = 7;

function _fd_fdstat_get(fd, pbuf) {
  try {
    var rightsBase = 0;
    var rightsInheriting = 0;
    var flags = 0;
    {
      var stream = SYSCALLS.getStreamFromFD(fd);
      // All character devices are terminals (other things a Linux system would
      // assume is a character device, like the mouse, we have special APIs for).
      var type = stream.tty ? __WASI_FILETYPE_CHARACTER_DEVICE : FS.isDir(stream.mode) ? __WASI_FILETYPE_DIRECTORY : FS.isLink(stream.mode) ? __WASI_FILETYPE_SYMBOLIC_LINK : __WASI_FILETYPE_REGULAR_FILE;
    }
    HEAP8[pbuf] = type;
    HEAP16[(((pbuf) + (2)) >> 1)] = flags;
    HEAP64[(((pbuf) + (8)) >> 3)] = BigInt(rightsBase);
    HEAP64[(((pbuf) + (16)) >> 3)] = BigInt(rightsInheriting);
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return e.errno;
  }
}

const EWOULDBLOCK = 6;

/** @param {number=} offset */ var doReadv = (stream, iov, iovcnt, offset) => {
  var ret = 0;
  for (var i = 0; i < iovcnt; i++) {
    var ptr = HEAPU32[((iov) >> 2)];
    var len = HEAPU32[(((iov) + (4)) >> 2)];
    iov += 8;
    try {
      var curr = FS.read(stream, HEAP8, ptr, len, offset);
    } catch (e) {
      // On a non-blocking stream a subsequent read may would-block after we
      // already gathered data. POSIX readv is a single gather-read: return
      // what we have rather than failing the whole call.
      if (ret > 0 && e instanceof FS.ErrnoError && (e.errno == EAGAIN || e.errno == EWOULDBLOCK)) {
        break;
      }
      throw e;
    }
    if (curr < 0) return -1;
    ret += curr;
    if (curr < len) break;
    // nothing more to read
    if (typeof offset !== "undefined") {
      offset += curr;
    }
  }
  return ret;
};

function _fd_pread(fd, iov, iovcnt, offset, pnum) {
  offset = bigintToI53Checked(offset);
  try {
    if (isNaN(offset)) return EFBIG;
    var stream = SYSCALLS.getStreamFromFD(fd);
    var num = doReadv(stream, iov, iovcnt, offset);
    HEAPU32[((pnum) >> 2)] = num;
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return e.errno;
  }
}

/** @param {number=} offset */ var doWritev = (stream, iov, iovcnt, offset) => {
  // Gather all iovecs into one contiguous buffer and issue a single
  // FS.write, matching POSIX writev's single gather-write semantics (as
  // __syscall_sendmsg already does). Per-iovec writes fragment a stream
  // socket send into multiple segments, breaking stream byte semantics.
  if (iovcnt == 1) {
    // Single iovec: write directly from HEAP8, no gather buffer needed.
    return FS.write(stream, HEAP8, HEAPU32[((iov) >> 2)], HEAPU32[(((iov) + (4)) >> 2)], offset);
  }
  var total = 0;
  for (var i = 0, p = iov; i < iovcnt; i++, p += 8) {
    total += HEAPU32[(((p) + (4)) >> 2)];
  }
  var view = new Uint8Array(total);
  var voff = 0;
  for (var i = 0; i < iovcnt; i++, iov += 8) {
    var ptr = HEAPU32[((iov) >> 2)];
    var len = HEAPU32[(((iov) + (4)) >> 2)];
    view.set(HEAPU8.subarray(ptr, ptr + len), voff);
    voff += len;
  }
  return FS.write(stream, view, 0, total, offset);
};

function _fd_pwrite(fd, iov, iovcnt, offset, pnum) {
  offset = bigintToI53Checked(offset);
  try {
    if (isNaN(offset)) return EFBIG;
    var stream = SYSCALLS.getStreamFromFD(fd);
    var num = doWritev(stream, iov, iovcnt, offset);
    HEAPU32[((pnum) >> 2)] = num;
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return e.errno;
  }
}

function _fd_read(fd, iov, iovcnt, pnum) {
  try {
    var stream = SYSCALLS.getStreamFromFD(fd);
    var num = doReadv(stream, iov, iovcnt);
    HEAPU32[((pnum) >> 2)] = num;
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return e.errno;
  }
}

function _fd_seek(fd, offset, whence, newOffset) {
  offset = bigintToI53Checked(offset);
  try {
    if (isNaN(offset)) return EFBIG;
    var stream = SYSCALLS.getStreamFromFD(fd);
    FS.llseek(stream, offset, whence);
    HEAP64[((newOffset) >> 3)] = BigInt(stream.position);
    if (stream.getdents && !offset && whence === SEEK_SET) stream.getdents = null;
    // reset readdir state
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return e.errno;
  }
}

function _fd_write(fd, iov, iovcnt, pnum) {
  try {
    var stream = SYSCALLS.getStreamFromFD(fd);
    var num = doWritev(stream, iov, iovcnt);
    HEAPU32[((pnum) >> 2)] = num;
    return 0;
  } catch (e) {
    if (typeof FS === "undefined" || !(e.name === "ErrnoError")) throw e;
    return e.errno;
  }
}

var _jegl_swap = () => {
  if (Module.onSwap) Module.onSwap();
  return 1;
};

var GLTABLE = [ [ "glActiveShaderProgram", "ii", "v" ], [ "glActiveTexture", "i", "v" ], [ "glAlphaFunc", "if", "v" ], [ "glAlphaFuncx", "ii", "v" ], [ "glAlphaFuncxOES", "ii", "v" ], [ "glAttachShader", "ii", "v" ], [ "glBeginQuery", "ii", "v" ], [ "glBeginQueryEXT", "ii", "v" ], [ "glBeginTransformFeedback", "i", "v" ], [ "glBindAttribLocation", "iis", "v" ], [ "glBindBuffer", "ii", "v" ], [ "glBindBufferBase", "iii", "v" ], [ "glBindBufferRange", "iiiii", "v" ], [ "glBindFramebuffer", "ii", "v" ], [ "glBindFramebufferOES", "ii", "v" ], [ "glBindImageTexture", "iiibiii", "v" ], [ "glBindProgramPipeline", "i", "v" ], [ "glBindRenderbuffer", "ii", "v" ], [ "glBindRenderbufferOES", "ii", "v" ], [ "glBindSampler", "ii", "v" ], [ "glBindTexture", "ii", "v" ], [ "glBindTransformFeedback", "ii", "v" ], [ "glBindVertexArray", "i", "v" ], [ "glBindVertexArrayOES", "i", "v" ], [ "glBindVertexBuffer", "iiii", "v" ], [ "glBlendBarrier", "", "v" ], [ "glBlendBarrierKHR", "", "v" ], [ "glBlendColor", "ffff", "v" ], [ "glBlendEquation", "i", "v" ], [ "glBlendEquationOES", "i", "v" ], [ "glBlendEquationSeparate", "ii", "v" ], [ "glBlendEquationSeparateOES", "ii", "v" ], [ "glBlendEquationSeparatei", "iii", "v" ], [ "glBlendEquationSeparateiEXT", "iii", "v" ], [ "glBlendEquationSeparateiOES", "iii", "v" ], [ "glBlendEquationi", "ii", "v" ], [ "glBlendEquationiEXT", "ii", "v" ], [ "glBlendEquationiOES", "ii", "v" ], [ "glBlendFunc", "ii", "v" ], [ "glBlendFuncSeparate", "iiii", "v" ], [ "glBlendFuncSeparateOES", "iiii", "v" ], [ "glBlendFuncSeparatei", "iiiii", "v" ], [ "glBlendFuncSeparateiEXT", "iiiii", "v" ], [ "glBlendFuncSeparateiOES", "iiiii", "v" ], [ "glBlendFunci", "iii", "v" ], [ "glBlendFunciEXT", "iii", "v" ], [ "glBlendFunciOES", "iii", "v" ], [ "glBlitFramebuffer", "iiiiiiiiii", "v" ], [ "glBlitFramebufferANGLE", "iiiiiiiiii", "v" ], [ "glBlitFramebufferNV", "iiiiiiiiii", "v" ], [ "glBufferData", "iipi", "v" ], [ "glBufferSubData", "iiip", "v" ], [ "glCheckFramebufferStatus", "i", "i" ], [ "glCheckFramebufferStatusOES", "i", "i" ], [ "glClear", "i", "v" ], [ "glClearBufferfi", "iifi", "v" ], [ "glClearBufferfv", "iip", "v" ], [ "glClearBufferiv", "iip", "v" ], [ "glClearBufferuiv", "iip", "v" ], [ "glClearColor", "ffff", "v" ], [ "glClearColorx", "iiii", "v" ], [ "glClearColorxOES", "iiii", "v" ], [ "glClearDepthf", "f", "v" ], [ "glClearDepthfOES", "f", "v" ], [ "glClearDepthx", "i", "v" ], [ "glClearDepthxOES", "i", "v" ], [ "glClearStencil", "i", "v" ], [ "glClientActiveTexture", "i", "v" ], [ "glClientWaitSync", "iii", "i" ], [ "glClientWaitSyncAPPLE", "iii", "i" ], [ "glClipPlanef", "ip", "v" ], [ "glClipPlanefOES", "ip", "v" ], [ "glClipPlanex", "ip", "v" ], [ "glClipPlanexOES", "ip", "v" ], [ "glColor4f", "ffff", "v" ], [ "glColor4ub", "iiii", "v" ], [ "glColor4x", "iiii", "v" ], [ "glColor4xOES", "iiii", "v" ], [ "glColorMask", "bbbb", "v" ], [ "glColorMaski", "ibbbb", "v" ], [ "glColorMaskiEXT", "ibbbb", "v" ], [ "glColorMaskiOES", "ibbbb", "v" ], [ "glColorPointer", "iiip", "v" ], [ "glCompileShader", "i", "v" ], [ "glCompressedTexImage2D", "iiiiiiip", "v" ], [ "glCompressedTexImage3D", "iiiiiiiip", "v" ], [ "glCompressedTexImage3DOES", "iiiiiiiip", "v" ], [ "glCompressedTexSubImage2D", "iiiiiiiip", "v" ], [ "glCompressedTexSubImage3D", "iiiiiiiiiip", "v" ], [ "glCompressedTexSubImage3DOES", "iiiiiiiiiip", "v" ], [ "glCopyBufferSubData", "iiiii", "v" ], [ "glCopyImageSubData", "iiiiiiiiiiiiiii", "v" ], [ "glCopyImageSubDataEXT", "iiiiiiiiiiiiiii", "v" ], [ "glCopyTexImage2D", "iiiiiiii", "v" ], [ "glCopyTexSubImage2D", "iiiiiiii", "v" ], [ "glCopyTexSubImage3D", "iiiiiiiii", "v" ], [ "glCopyTexSubImage3DOES", "iiiiiiiii", "v" ], [ "glCreateProgram", "", "i" ], [ "glCreateShader", "i", "i" ], [ "glCullFace", "i", "v" ], [ "glCurrentPaletteMatrixOES", "i", "v" ], [ "glDebugMessageCallback", "pp", "v" ], [ "glDebugMessageCallbackKHR", "pp", "v" ], [ "glDebugMessageControl", "iiiipb", "v" ], [ "glDebugMessageControlKHR", "iiiipb", "v" ], [ "glDebugMessageInsert", "iiiiip", "v" ], [ "glDebugMessageInsertKHR", "iiiiip", "v" ], [ "glDeleteBuffers", "ip", "v" ], [ "glDeleteFramebuffers", "ip", "v" ], [ "glDeleteFramebuffersOES", "ip", "v" ], [ "glDeleteProgram", "i", "v" ], [ "glDeleteProgramPipelines", "ip", "v" ], [ "glDeleteQueries", "ip", "v" ], [ "glDeleteQueriesEXT", "ip", "v" ], [ "glDeleteRenderbuffers", "ip", "v" ], [ "glDeleteRenderbuffersOES", "ip", "v" ], [ "glDeleteSamplers", "ip", "v" ], [ "glDeleteShader", "i", "v" ], [ "glDeleteSync", "i", "v" ], [ "glDeleteSyncAPPLE", "i", "v" ], [ "glDeleteTextures", "ip", "v" ], [ "glDeleteTransformFeedbacks", "ip", "v" ], [ "glDeleteVertexArrays", "ip", "v" ], [ "glDeleteVertexArraysOES", "ip", "v" ], [ "glDepthFunc", "i", "v" ], [ "glDepthMask", "b", "v" ], [ "glDepthRangef", "ff", "v" ], [ "glDepthRangefOES", "ff", "v" ], [ "glDepthRangex", "ii", "v" ], [ "glDepthRangexOES", "ii", "v" ], [ "glDetachShader", "ii", "v" ], [ "glDisable", "i", "v" ], [ "glDisableClientState", "i", "v" ], [ "glDisableVertexAttribArray", "i", "v" ], [ "glDisablei", "ii", "v" ], [ "glDisableiEXT", "ii", "v" ], [ "glDisableiOES", "ii", "v" ], [ "glDiscardFramebufferEXT", "iip", "v" ], [ "glDispatchCompute", "iii", "v" ], [ "glDispatchComputeIndirect", "i", "v" ], [ "glDrawArrays", "iii", "v" ], [ "glDrawArraysIndirect", "ii", "v" ], [ "glDrawArraysInstanced", "iiii", "v" ], [ "glDrawArraysInstancedANGLE", "iiii", "v" ], [ "glDrawArraysInstancedEXT", "iiii", "v" ], [ "glDrawArraysInstancedNV", "iiii", "v" ], [ "glDrawBuffers", "ip", "v" ], [ "glDrawBuffersEXT", "ip", "v" ], [ "glDrawBuffersNV", "ip", "v" ], [ "glDrawElements", "iiip", "v" ], [ "glDrawElementsBaseVertex", "iiipi", "v" ], [ "glDrawElementsIndirect", "iii", "v" ], [ "glDrawElementsInstanced", "iiipi", "v" ], [ "glDrawElementsInstancedANGLE", "iiipi", "v" ], [ "glDrawElementsInstancedBaseVertex", "iiipii", "v" ], [ "glDrawElementsInstancedEXT", "iiipi", "v" ], [ "glDrawElementsInstancedNV", "iiipi", "v" ], [ "glDrawRangeElements", "iiiiip", "v" ], [ "glDrawRangeElementsBaseVertex", "iiiiipi", "v" ], [ "glDrawTexfOES", "fffff", "v" ], [ "glDrawTexfvOES", "p", "v" ], [ "glDrawTexiOES", "iiiii", "v" ], [ "glDrawTexivOES", "p", "v" ], [ "glDrawTexsOES", "iiiii", "v" ], [ "glDrawTexsvOES", "p", "v" ], [ "glDrawTexxOES", "iiiii", "v" ], [ "glDrawTexxvOES", "p", "v" ], [ "glEGLImageTargetRenderbufferStorageOES", "ip", "v" ], [ "glEGLImageTargetTexture2DOES", "ip", "v" ], [ "glEnable", "i", "v" ], [ "glEnableClientState", "i", "v" ], [ "glEnableVertexAttribArray", "i", "v" ], [ "glEnablei", "ii", "v" ], [ "glEnableiEXT", "ii", "v" ], [ "glEnableiOES", "ii", "v" ], [ "glEndQuery", "i", "v" ], [ "glEndQueryEXT", "i", "v" ], [ "glEndTransformFeedback", "", "v" ], [ "glFenceSync", "ii", "i" ], [ "glFenceSyncAPPLE", "ii", "i" ], [ "glFinish", "", "v" ], [ "glFlush", "", "v" ], [ "glFlushMappedBufferRange", "iii", "v" ], [ "glFlushMappedBufferRangeEXT", "iii", "v" ], [ "glFogf", "if", "v" ], [ "glFogfv", "ip", "v" ], [ "glFogx", "ii", "v" ], [ "glFogxOES", "ii", "v" ], [ "glFogxv", "ip", "v" ], [ "glFogxvOES", "ip", "v" ], [ "glFramebufferParameteri", "iii", "v" ], [ "glFramebufferRenderbuffer", "iiii", "v" ], [ "glFramebufferRenderbufferOES", "iiii", "v" ], [ "glFramebufferTexture", "iiii", "v" ], [ "glFramebufferTexture2D", "iiiii", "v" ], [ "glFramebufferTexture2DOES", "iiiii", "v" ], [ "glFramebufferTextureEXT", "iiii", "v" ], [ "glFramebufferTextureLayer", "iiiii", "v" ], [ "glFrontFace", "i", "v" ], [ "glFrustumf", "ffffff", "v" ], [ "glFrustumfOES", "ffffff", "v" ], [ "glFrustumx", "iiiiii", "v" ], [ "glFrustumxOES", "iiiiii", "v" ], [ "glGenBuffers", "ip", "v" ], [ "glGenFramebuffers", "ip", "v" ], [ "glGenFramebuffersOES", "ip", "v" ], [ "glGenProgramPipelines", "ip", "v" ], [ "glGenQueries", "ip", "v" ], [ "glGenQueriesEXT", "ip", "v" ], [ "glGenRenderbuffers", "ip", "v" ], [ "glGenRenderbuffersOES", "ip", "v" ], [ "glGenSamplers", "ip", "v" ], [ "glGenTextures", "ip", "v" ], [ "glGenTransformFeedbacks", "ip", "v" ], [ "glGenVertexArrays", "ip", "v" ], [ "glGenVertexArraysOES", "ip", "v" ], [ "glGenerateMipmap", "i", "v" ], [ "glGenerateMipmapOES", "i", "v" ], [ "glGetActiveAttrib", "iiipppp", "v" ], [ "glGetActiveUniform", "iiipppp", "v" ], [ "glGetActiveUniformBlockName", "iiipp", "v" ], [ "glGetActiveUniformBlockiv", "iiip", "v" ], [ "glGetActiveUniformsiv", "iipip", "v" ], [ "glGetAttachedShaders", "iipp", "v" ], [ "glGetAttribLocation", "is", "i" ], [ "glGetBooleani_v", "iip", "v" ], [ "glGetBooleanv", "ip", "v" ], [ "glGetBufferParameteri64v", "iip", "v" ], [ "glGetBufferParameteriv", "iip", "v" ], [ "glGetBufferPointerv", "iip", "i" ], [ "glGetBufferPointervOES", "iip", "i" ], [ "glGetClipPlanef", "ip", "v" ], [ "glGetClipPlanefOES", "ip", "v" ], [ "glGetClipPlanex", "ip", "v" ], [ "glGetClipPlanexOES", "ip", "v" ], [ "glGetDebugMessageCallbackKHR", "", "i" ], [ "glGetDebugMessageLog", "iipppppp", "i" ], [ "glGetDebugMessageLogKHR", "iipppppp", "i" ], [ "glGetError", "", "i" ], [ "glGetFixedv", "ip", "v" ], [ "glGetFixedvOES", "ip", "v" ], [ "glGetFloatv", "ip", "v" ], [ "glGetFragDataLocation", "is", "i" ], [ "glGetFramebufferAttachmentParameteriv", "iiip", "v" ], [ "glGetFramebufferAttachmentParameterivOES", "iiip", "v" ], [ "glGetFramebufferParameteriv", "iip", "v" ], [ "glGetGraphicsResetStatus", "", "i" ], [ "glGetGraphicsResetStatusEXT", "", "i" ], [ "glGetInteger64i_v", "iip", "v" ], [ "glGetInteger64v", "ip", "v" ], [ "glGetInteger64vAPPLE", "ip", "v" ], [ "glGetInteger64vEXT", "ip", "v" ], [ "glGetIntegeri_v", "iip", "v" ], [ "glGetIntegeri_vEXT", "iip", "v" ], [ "glGetIntegerv", "ip", "v" ], [ "glGetInternalformativ", "iiiip", "v" ], [ "glGetLightfv", "iip", "v" ], [ "glGetLightxv", "iip", "v" ], [ "glGetLightxvOES", "iip", "v" ], [ "glGetMaterialfv", "iip", "v" ], [ "glGetMaterialxv", "iip", "v" ], [ "glGetMaterialxvOES", "iip", "v" ], [ "glGetMultisamplefv", "iip", "v" ], [ "glGetObjectLabel", "iiipp", "s" ], [ "glGetObjectLabelKHR", "iiipp", "s" ], [ "glGetObjectPtrLabel", "pipp", "s" ], [ "glGetObjectPtrLabelKHR", "pipp", "s" ], [ "glGetPointerv", "ip", "i" ], [ "glGetPointervKHR", "ip", "i" ], [ "glGetProgramBinary", "iippp", "v" ], [ "glGetProgramBinaryOES", "iippp", "v" ], [ "glGetProgramInfoLog", "iipp", "s" ], [ "glGetProgramInterfaceiv", "iiip", "v" ], [ "glGetProgramPipelineInfoLog", "iipp", "s" ], [ "glGetProgramPipelineiv", "iip", "v" ], [ "glGetProgramResourceIndex", "iis", "i" ], [ "glGetProgramResourceLocation", "iis", "i" ], [ "glGetProgramResourceName", "iiiipp", "s" ], [ "glGetProgramResourceiv", "iiiipipp", "v" ], [ "glGetProgramiv", "iip", "v" ], [ "glGetQueryObjectuiv", "iip", "v" ], [ "glGetQueryObjectuivEXT", "iip", "v" ], [ "glGetQueryiv", "iip", "v" ], [ "glGetQueryivEXT", "iip", "v" ], [ "glGetRenderbufferParameteriv", "iip", "v" ], [ "glGetRenderbufferParameterivOES", "iip", "v" ], [ "glGetSamplerParameterIiv", "iip", "v" ], [ "glGetSamplerParameterIivEXT", "iip", "v" ], [ "glGetSamplerParameterIuiv", "iip", "v" ], [ "glGetSamplerParameterIuivEXT", "iip", "v" ], [ "glGetSamplerParameterfv", "iip", "v" ], [ "glGetSamplerParameteriv", "iip", "v" ], [ "glGetShaderInfoLog", "iipp", "s" ], [ "glGetShaderPrecisionFormat", "iipp", "v" ], [ "glGetShaderSource", "iipp", "v" ], [ "glGetShaderiv", "iip", "v" ], [ "glGetString", "i", "s" ], [ "glGetStringi", "ii", "s" ], [ "glGetSynciv", "iiipp", "v" ], [ "glGetSyncivAPPLE", "iiipp", "v" ], [ "glGetTexEnvfv", "iip", "v" ], [ "glGetTexEnviv", "iip", "v" ], [ "glGetTexEnvxv", "iip", "v" ], [ "glGetTexEnvxvOES", "iip", "v" ], [ "glGetTexGenfvOES", "iip", "v" ], [ "glGetTexGenivOES", "iip", "v" ], [ "glGetTexGenxvOES", "iip", "v" ], [ "glGetTexLevelParameterfv", "iiip", "v" ], [ "glGetTexLevelParameteriv", "iiip", "v" ], [ "glGetTexParameterIiv", "iip", "v" ], [ "glGetTexParameterIivEXT", "iip", "v" ], [ "glGetTexParameterIuiv", "iip", "v" ], [ "glGetTexParameterIuivEXT", "iip", "v" ], [ "glGetTexParameterfv", "iip", "v" ], [ "glGetTexParameteriv", "iip", "v" ], [ "glGetTexParameterxv", "iip", "v" ], [ "glGetTexParameterxvOES", "iip", "v" ], [ "glGetTransformFeedbackVarying", "iiipppp", "v" ], [ "glGetUniformBlockIndex", "is", "i" ], [ "glGetUniformIndices", "iipp", "v" ], [ "glGetUniformLocation", "is", "i" ], [ "glGetUniformfv", "iip", "v" ], [ "glGetUniformiv", "iip", "v" ], [ "glGetUniformuiv", "iip", "v" ], [ "glGetVertexAttribIiv", "iip", "v" ], [ "glGetVertexAttribIuiv", "iip", "v" ], [ "glGetVertexAttribPointerv", "iip", "i" ], [ "glGetVertexAttribfv", "iip", "v" ], [ "glGetVertexAttribiv", "iip", "v" ], [ "glGetnUniformfv", "iiip", "v" ], [ "glGetnUniformfvEXT", "iiip", "v" ], [ "glGetnUniformiv", "iiip", "v" ], [ "glGetnUniformivEXT", "iiip", "v" ], [ "glGetnUniformuiv", "iiip", "v" ], [ "glHint", "ii", "v" ], [ "glInsertEventMarkerEXT", "ip", "i" ], [ "glInvalidateFramebuffer", "iip", "v" ], [ "glInvalidateSubFramebuffer", "iipiiii", "v" ], [ "glIsBuffer", "i", "i" ], [ "glIsEnabled", "i", "i" ], [ "glIsEnabledi", "ii", "i" ], [ "glIsEnablediEXT", "ii", "i" ], [ "glIsEnablediOES", "ii", "i" ], [ "glIsFramebuffer", "i", "i" ], [ "glIsFramebufferOES", "i", "i" ], [ "glIsProgram", "i", "i" ], [ "glIsProgramPipeline", "i", "i" ], [ "glIsQuery", "i", "i" ], [ "glIsQueryEXT", "i", "i" ], [ "glIsRenderbuffer", "i", "i" ], [ "glIsRenderbufferOES", "i", "i" ], [ "glIsSampler", "i", "i" ], [ "glIsShader", "i", "i" ], [ "glIsSync", "i", "i" ], [ "glIsSyncAPPLE", "i", "i" ], [ "glIsTexture", "i", "i" ], [ "glIsTransformFeedback", "i", "i" ], [ "glIsVertexArray", "i", "i" ], [ "glIsVertexArrayOES", "i", "i" ], [ "glLightModelf", "if", "v" ], [ "glLightModelfv", "ip", "v" ], [ "glLightModelx", "ii", "v" ], [ "glLightModelxOES", "ii", "v" ], [ "glLightModelxv", "ip", "v" ], [ "glLightModelxvOES", "ip", "v" ], [ "glLightf", "iif", "v" ], [ "glLightfv", "iip", "v" ], [ "glLightx", "iii", "v" ], [ "glLightxOES", "iii", "v" ], [ "glLightxv", "iip", "v" ], [ "glLightxvOES", "iip", "v" ], [ "glLineWidth", "f", "v" ], [ "glLineWidthx", "i", "v" ], [ "glLineWidthxOES", "i", "v" ], [ "glLinkProgram", "i", "v" ], [ "glLoadIdentity", "", "v" ], [ "glLoadMatrixf", "p", "v" ], [ "glLoadMatrixx", "p", "v" ], [ "glLoadMatrixxOES", "p", "v" ], [ "glLoadPaletteFromModelViewMatrixOES", "", "v" ], [ "glLogicOp", "i", "v" ], [ "glMapBufferOES", "ii", "i" ], [ "glMapBufferRange", "iiii", "i" ], [ "glMapBufferRangeEXT", "iiii", "i" ], [ "glMaterialf", "iif", "v" ], [ "glMaterialfv", "iip", "v" ], [ "glMaterialx", "iii", "v" ], [ "glMaterialxOES", "iii", "v" ], [ "glMaterialxv", "iip", "v" ], [ "glMaterialxvOES", "iip", "v" ], [ "glMatrixIndexPointerOES", "iiip", "v" ], [ "glMatrixMode", "i", "v" ], [ "glMemoryBarrier", "i", "v" ], [ "glMemoryBarrierByRegion", "i", "v" ], [ "glMinSampleShading", "f", "v" ], [ "glMinSampleShadingOES", "f", "v" ], [ "glMultMatrixf", "p", "v" ], [ "glMultMatrixx", "p", "v" ], [ "glMultMatrixxOES", "p", "v" ], [ "glMultiTexCoord4f", "iffff", "v" ], [ "glMultiTexCoord4x", "iiiii", "v" ], [ "glMultiTexCoord4xOES", "iiiii", "v" ], [ "glNormal3f", "fff", "v" ], [ "glNormal3x", "iii", "v" ], [ "glNormal3xOES", "iii", "v" ], [ "glNormalPointer", "iip", "v" ], [ "glObjectLabel", "iiis", "v" ], [ "glObjectLabelKHR", "iiis", "v" ], [ "glObjectPtrLabel", "pip", "v" ], [ "glObjectPtrLabelKHR", "pip", "v" ], [ "glOrthof", "ffffff", "v" ], [ "glOrthofOES", "ffffff", "v" ], [ "glOrthox", "iiiiii", "v" ], [ "glOrthoxOES", "iiiiii", "v" ], [ "glPatchParameteri", "ii", "v" ], [ "glPatchParameteriEXT", "ii", "v" ], [ "glPauseTransformFeedback", "", "v" ], [ "glPixelStorei", "ii", "v" ], [ "glPointParameterf", "if", "v" ], [ "glPointParameterfv", "ip", "v" ], [ "glPointParameterx", "ii", "v" ], [ "glPointParameterxOES", "ii", "v" ], [ "glPointParameterxv", "ip", "v" ], [ "glPointParameterxvOES", "ip", "v" ], [ "glPointSize", "f", "v" ], [ "glPointSizePointerOES", "iip", "v" ], [ "glPointSizex", "i", "v" ], [ "glPointSizexOES", "i", "v" ], [ "glPolygonOffset", "ff", "v" ], [ "glPolygonOffsetx", "ii", "v" ], [ "glPolygonOffsetxOES", "ii", "v" ], [ "glPopDebugGroup", "", "v" ], [ "glPopDebugGroupKHR", "", "v" ], [ "glPopGroupMarkerEXT", "", "i" ], [ "glPopMatrix", "", "v" ], [ "glPrimitiveBoundingBox", "ffffffff", "v" ], [ "glPrimitiveBoundingBoxEXT", "ffffffff", "v" ], [ "glProgramBinary", "iipi", "v" ], [ "glProgramBinaryOES", "iipi", "v" ], [ "glProgramParameteri", "iii", "v" ], [ "glProgramParameteriEXT", "iii", "v" ], [ "glProgramUniform1f", "iif", "v" ], [ "glProgramUniform1fEXT", "iif", "v" ], [ "glProgramUniform1fv", "iiip", "v" ], [ "glProgramUniform1fvEXT", "iiip", "v" ], [ "glProgramUniform1i", "iii", "v" ], [ "glProgramUniform1iEXT", "iii", "v" ], [ "glProgramUniform1iv", "iiip", "v" ], [ "glProgramUniform1ivEXT", "iiip", "v" ], [ "glProgramUniform1ui", "iii", "v" ], [ "glProgramUniform1uiEXT", "iii", "v" ], [ "glProgramUniform1uiv", "iiip", "v" ], [ "glProgramUniform1uivEXT", "iiip", "v" ], [ "glProgramUniform2f", "iiff", "v" ], [ "glProgramUniform2fEXT", "iiff", "v" ], [ "glProgramUniform2fv", "iiip", "v" ], [ "glProgramUniform2fvEXT", "iiip", "v" ], [ "glProgramUniform2i", "iiii", "v" ], [ "glProgramUniform2iEXT", "iiii", "v" ], [ "glProgramUniform2iv", "iiip", "v" ], [ "glProgramUniform2ivEXT", "iiip", "v" ], [ "glProgramUniform2ui", "iiii", "v" ], [ "glProgramUniform2uiEXT", "iiii", "v" ], [ "glProgramUniform2uiv", "iiip", "v" ], [ "glProgramUniform2uivEXT", "iiip", "v" ], [ "glProgramUniform3f", "iifff", "v" ], [ "glProgramUniform3fEXT", "iifff", "v" ], [ "glProgramUniform3fv", "iiip", "v" ], [ "glProgramUniform3fvEXT", "iiip", "v" ], [ "glProgramUniform3i", "iiiii", "v" ], [ "glProgramUniform3iEXT", "iiiii", "v" ], [ "glProgramUniform3iv", "iiip", "v" ], [ "glProgramUniform3ivEXT", "iiip", "v" ], [ "glProgramUniform3ui", "iiiii", "v" ], [ "glProgramUniform3uiEXT", "iiiii", "v" ], [ "glProgramUniform3uiv", "iiip", "v" ], [ "glProgramUniform3uivEXT", "iiip", "v" ], [ "glProgramUniform4f", "iiffff", "v" ], [ "glProgramUniform4fEXT", "iiffff", "v" ], [ "glProgramUniform4fv", "iiip", "v" ], [ "glProgramUniform4fvEXT", "iiip", "v" ], [ "glProgramUniform4i", "iiiiii", "v" ], [ "glProgramUniform4iEXT", "iiiiii", "v" ], [ "glProgramUniform4iv", "iiip", "v" ], [ "glProgramUniform4ivEXT", "iiip", "v" ], [ "glProgramUniform4ui", "iiiiii", "v" ], [ "glProgramUniform4uiEXT", "iiiiii", "v" ], [ "glProgramUniform4uiv", "iiip", "v" ], [ "glProgramUniform4uivEXT", "iiip", "v" ], [ "glProgramUniformMatrix2fv", "iiibp", "v" ], [ "glProgramUniformMatrix2fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix2x3fv", "iiibp", "v" ], [ "glProgramUniformMatrix2x3fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix2x4fv", "iiibp", "v" ], [ "glProgramUniformMatrix2x4fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix3fv", "iiibp", "v" ], [ "glProgramUniformMatrix3fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix3x2fv", "iiibp", "v" ], [ "glProgramUniformMatrix3x2fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix3x4fv", "iiibp", "v" ], [ "glProgramUniformMatrix3x4fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix4fv", "iiibp", "v" ], [ "glProgramUniformMatrix4fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix4x2fv", "iiibp", "v" ], [ "glProgramUniformMatrix4x2fvEXT", "iiibp", "v" ], [ "glProgramUniformMatrix4x3fv", "iiibp", "v" ], [ "glProgramUniformMatrix4x3fvEXT", "iiibp", "v" ], [ "glPushDebugGroup", "iiis", "v" ], [ "glPushDebugGroupKHR", "iiis", "v" ], [ "glPushGroupMarkerEXT", "ip", "i" ], [ "glPushMatrix", "", "v" ], [ "glQueryMatrixxOES", "pp", "i" ], [ "glReadBuffer", "i", "v" ], [ "glReadBufferNV", "i", "v" ], [ "glReadPixels", "iiiiiip", "v" ], [ "glReadnPixels", "iiiiiiip", "v" ], [ "glReadnPixelsEXT", "iiiiiiip", "v" ], [ "glReleaseShaderCompiler", "", "v" ], [ "glRenderbufferStorage", "iiii", "v" ], [ "glRenderbufferStorageMultisample", "iiiii", "v" ], [ "glRenderbufferStorageMultisampleANGLE", "iiiii", "v" ], [ "glRenderbufferStorageMultisampleAPPLE", "iiiii", "v" ], [ "glRenderbufferStorageMultisampleEXT", "iiiii", "v" ], [ "glRenderbufferStorageMultisampleIMG", "iiiii", "v" ], [ "glRenderbufferStorageMultisampleNV", "iiiii", "v" ], [ "glRenderbufferStorageOES", "iiii", "v" ], [ "glResumeTransformFeedback", "", "v" ], [ "glRotatef", "ffff", "v" ], [ "glRotatex", "iiii", "v" ], [ "glRotatexOES", "iiii", "v" ], [ "glSampleCoverage", "fb", "v" ], [ "glSampleCoveragex", "ib", "v" ], [ "glSampleCoveragexOES", "ib", "v" ], [ "glSampleMaski", "ii", "v" ], [ "glSamplerParameterIiv", "iip", "v" ], [ "glSamplerParameterIivEXT", "iip", "v" ], [ "glSamplerParameterIuiv", "iip", "v" ], [ "glSamplerParameterIuivEXT", "iip", "v" ], [ "glSamplerParameterf", "iif", "v" ], [ "glSamplerParameterfv", "iip", "v" ], [ "glSamplerParameteri", "iii", "v" ], [ "glSamplerParameteriv", "iip", "v" ], [ "glScalef", "fff", "v" ], [ "glScalex", "iii", "v" ], [ "glScalexOES", "iii", "v" ], [ "glScissor", "iiii", "v" ], [ "glShadeModel", "i", "v" ], [ "glShaderBinary", "ipipi", "v" ], [ "glShaderSource", "iipp", "v" ], [ "glStencilFunc", "iii", "v" ], [ "glStencilFuncSeparate", "iiii", "v" ], [ "glStencilMask", "i", "v" ], [ "glStencilMaskSeparate", "ii", "v" ], [ "glStencilOp", "iii", "v" ], [ "glStencilOpSeparate", "iiii", "v" ], [ "glTexBuffer", "iii", "v" ], [ "glTexBufferEXT", "iii", "v" ], [ "glTexBufferRange", "iiiii", "v" ], [ "glTexBufferRangeEXT", "iiiii", "v" ], [ "glTexCoordPointer", "iiip", "v" ], [ "glTexEnvf", "iif", "v" ], [ "glTexEnvfv", "iip", "v" ], [ "glTexEnvi", "iii", "v" ], [ "glTexEnviv", "iip", "v" ], [ "glTexEnvx", "iii", "v" ], [ "glTexEnvxOES", "iii", "v" ], [ "glTexEnvxv", "iip", "v" ], [ "glTexEnvxvOES", "iip", "v" ], [ "glTexGenfOES", "iif", "v" ], [ "glTexGenfvOES", "iip", "v" ], [ "glTexGeniOES", "iii", "v" ], [ "glTexGenivOES", "iip", "v" ], [ "glTexGenxOES", "iii", "v" ], [ "glTexGenxvOES", "iip", "v" ], [ "glTexImage2D", "iiiiiiiip", "v" ], [ "glTexImage3D", "iiiiiiiiip", "v" ], [ "glTexImage3DOES", "iiiiiiiiip", "v" ], [ "glTexParameterIiv", "iip", "v" ], [ "glTexParameterIivEXT", "iip", "v" ], [ "glTexParameterIuiv", "iip", "v" ], [ "glTexParameterIuivEXT", "iip", "v" ], [ "glTexParameterf", "iif", "v" ], [ "glTexParameterfv", "iip", "v" ], [ "glTexParameteri", "iii", "v" ], [ "glTexParameteriv", "iip", "v" ], [ "glTexParameterx", "iii", "v" ], [ "glTexParameterxOES", "iii", "v" ], [ "glTexParameterxv", "iip", "v" ], [ "glTexParameterxvOES", "iip", "v" ], [ "glTexStorage2D", "iiiii", "v" ], [ "glTexStorage2DEXT", "iiiii", "v" ], [ "glTexStorage2DMultisample", "iiiiib", "v" ], [ "glTexStorage3D", "iiiiii", "v" ], [ "glTexStorage3DEXT", "iiiiii", "v" ], [ "glTexStorage3DMultisample", "iiiiiib", "v" ], [ "glTexStorage3DMultisampleOES", "iiiiiib", "v" ], [ "glTexSubImage2D", "iiiiiiiip", "v" ], [ "glTexSubImage3D", "iiiiiiiiiip", "v" ], [ "glTexSubImage3DOES", "iiiiiiiiiip", "v" ], [ "glTransformFeedbackVaryings", "iipi", "v" ], [ "glTranslatef", "fff", "v" ], [ "glTranslatex", "iii", "v" ], [ "glTranslatexOES", "iii", "v" ], [ "glUniform1f", "if", "v" ], [ "glUniform1fv", "iip", "v" ], [ "glUniform1i", "ii", "v" ], [ "glUniform1iv", "iip", "v" ], [ "glUniform1ui", "ii", "v" ], [ "glUniform1uiv", "iip", "v" ], [ "glUniform2f", "iff", "v" ], [ "glUniform2fv", "iip", "v" ], [ "glUniform2i", "iii", "v" ], [ "glUniform2iv", "iip", "v" ], [ "glUniform2ui", "iii", "v" ], [ "glUniform2uiv", "iip", "v" ], [ "glUniform3f", "ifff", "v" ], [ "glUniform3fv", "iip", "v" ], [ "glUniform3i", "iiii", "v" ], [ "glUniform3iv", "iip", "v" ], [ "glUniform3ui", "iiii", "v" ], [ "glUniform3uiv", "iip", "v" ], [ "glUniform4f", "iffff", "v" ], [ "glUniform4fv", "iip", "v" ], [ "glUniform4i", "iiiii", "v" ], [ "glUniform4iv", "iip", "v" ], [ "glUniform4ui", "iiiii", "v" ], [ "glUniform4uiv", "iip", "v" ], [ "glUniformBlockBinding", "iii", "v" ], [ "glUniformMatrix2fv", "iibp", "v" ], [ "glUniformMatrix2x3fv", "iibp", "v" ], [ "glUniformMatrix2x4fv", "iibp", "v" ], [ "glUniformMatrix3fv", "iibp", "v" ], [ "glUniformMatrix3x2fv", "iibp", "v" ], [ "glUniformMatrix3x4fv", "iibp", "v" ], [ "glUniformMatrix4fv", "iibp", "v" ], [ "glUniformMatrix4x2fv", "iibp", "v" ], [ "glUniformMatrix4x3fv", "iibp", "v" ], [ "glUnmapBuffer", "i", "i" ], [ "glUnmapBufferOES", "i", "i" ], [ "glUseProgram", "i", "v" ], [ "glUseProgramStages", "iii", "v" ], [ "glValidateProgram", "i", "v" ], [ "glValidateProgramPipeline", "i", "v" ], [ "glVertexAttrib1f", "if", "v" ], [ "glVertexAttrib1fv", "ip", "v" ], [ "glVertexAttrib2f", "iff", "v" ], [ "glVertexAttrib2fv", "ip", "v" ], [ "glVertexAttrib3f", "ifff", "v" ], [ "glVertexAttrib3fv", "ip", "v" ], [ "glVertexAttrib4f", "iffff", "v" ], [ "glVertexAttrib4fv", "ip", "v" ], [ "glVertexAttribBinding", "ii", "v" ], [ "glVertexAttribDivisor", "ii", "v" ], [ "glVertexAttribDivisorANGLE", "ii", "v" ], [ "glVertexAttribDivisorEXT", "ii", "v" ], [ "glVertexAttribDivisorNV", "ii", "v" ], [ "glVertexAttribFormat", "iiibi", "v" ], [ "glVertexAttribI4i", "iiiii", "v" ], [ "glVertexAttribI4iv", "ip", "v" ], [ "glVertexAttribI4ui", "iiiii", "v" ], [ "glVertexAttribI4uiv", "ip", "v" ], [ "glVertexAttribIFormat", "iiii", "v" ], [ "glVertexAttribIPointer", "iiiip", "v" ], [ "glVertexAttribPointer", "iiibip", "v" ], [ "glVertexBindingDivisor", "ii", "v" ], [ "glVertexPointer", "iiip", "v" ], [ "glViewport", "iiii", "v" ], [ "glWaitSync", "iii", "v" ], [ "glWaitSyncAPPLE", "iii", "v" ], [ "glWeightPointerOES", "iiip", "v" ] ];

var GLN = {
  adapters: [],
  strings: new Map,
  version: 0,
  versionSet: null,
  maps: new Map,
  cstr(s) {
    // a C copy of a string glGetString returns (kept for the program's lifetime)
    let p = GLN.strings.get(s);
    if (!p) {
      const n = lengthBytesUTF8(s) + 1;
      p = _malloc(n);
      stringToUTF8(s, p, n);
      GLN.strings.set(s, p);
    }
    return p;
  },
  put(s, max, lenp, out) {
    // a string into (bufsize, length*, char*)
    s = s == null ? "" : String(s);
    if (max > 0 && out) {
      const n = stringToUTF8(s, out, max);
      if (lenp) HEAP32[lenp >> 2] = n;
    } else if (lenp) HEAP32[lenp >> 2] = 0;
  },
  wptr(p, v) {
    if (!p) return;
    HEAPU32[p >> 2] = v;
    if (Module.a64) HEAPU32[(p >> 2) + 1] = 0;
  },
  rptr(base, i) {
    return HEAPU32[(base >> 2) + (Module.a64 ? 2 : 1) * i];
  },
  strs(base, count) {
    const a = [];
    for (let i = 0; i < count; i++) {
      const p = GLN.rptr(base, i);
      a.push(p ? UTF8ToString(p) : "");
    }
    return a;
  },
  onBuffer(G, target, m, fn) {
    const now = G.boundBuffer(target);
    if (now !== m.buf) G.bindBuffer(target, m.buf);
    try {
      fn();
    } finally {
      if (now !== m.buf) G.bindBuffer(target, now);
    }
  },
  map(G, target, off, len, access) {
    off |= 0;
    len |= 0;
    const buf = G.boundBuffer(target);
    if (buf < 0) {
      G.setError(1280);
      return 0;
    }
    if (off < 0 || len <= 0 || access & ~63) {
      G.setError(1281);
      return 0;
    }
    if (!buf || GLN.maps.has(target) || !(access & 3) || (access & 1) && (access & 44) || (access & 16) && !(access & 2)) {
      G.setError(1282);
      return 0;
    }
    if (off + len > (G.gl.getBufferParameter(target, 34660) | 0)) {
      G.setError(1281);
      return 0;
    }
    const raw = _malloc(len + 64);
    if (!raw) {
      G.setError(1285);
      return 0;
    }
    const ptr = (raw + 63) & ~63;
    if (!(access & 12) && ((access & 1) || !(access & 16))) G.getBufferSubData(target, off, HEAPU8, ptr, len);
    GLN.maps.set(target, {
      ptr,
      raw,
      off,
      len,
      access,
      buf
    });
    return ptr;
  },
  unmap(G, target) {
    const m = GLN.maps.get(target);
    if (!m) {
      G.setError(1282);
      return 0;
    }
    GLN.maps.delete(target);
    if ((m.access & 2) && !(m.access & 16)) GLN.onBuffer(G, target, m, () => G.bufferSubData(target, m.off, m.len, HEAPU8, m.ptr));
    _free(m.raw);
    return 1;
  },
  indices: G => (G.elementBufferBound() ? null : HEAPU8),
  special: {
    glShaderSource: (G, w) => {
      let src = "";
      for (let i = 0; i < w[1]; i++) {
        const p = GLN.rptr(w[2], i), len = w[3] ? HEAP32[(w[3] >> 2) + i] : -1;
        src += len < 0 ? UTF8ToString(p) : UTF8ToString(p, len);
      }
      G.shaderSource(w[0], src);
      return 0;
    },
    glGetShaderInfoLog: (G, w) => {
      GLN.put(G.getShaderInfoLog(w[0]), w[1], w[2], w[3]);
      return 0;
    },
    glGetProgramInfoLog: (G, w) => {
      GLN.put(G.getProgramInfoLog(w[0]), w[1], w[2], w[3]);
      return 0;
    },
    glGetShaderSource: (G, w) => {
      GLN.put(G.getShaderSource(w[0]), w[1], w[2], w[3]);
      return 0;
    },
    glGetActiveAttrib: (G, w) => GLN.activeInfo(G.getActiveAttrib(w[0], w[1]), w),
    glGetActiveUniform: (G, w) => GLN.activeInfo(G.getActiveUniform(w[0], w[1]), w),
    glGetString: (G, w) => {
      const s = G.getString(w[0]);
      return s == null ? 0 : GLN.cstr(s);
    },
    glGetStringi: (G, w) => {
      const s = G.getStringi(w[0], w[1]);
      return s == null ? 0 : GLN.cstr(s);
    },
    glDrawElements: (G, w) => {
      G.drawElements(w[0], w[1], w[2], GLN.indices(G), w[3]);
      return 0;
    },
    glDrawElementsInstanced: (G, w) => {
      G.drawElementsInstanced(w[0], w[1], w[2], GLN.indices(G), w[3], w[4]);
      return 0;
    },
    glDrawRangeElements: (G, w) => {
      G.drawRangeElements(w[0], w[1], w[2], w[3], w[4], GLN.indices(G), w[5]);
      return 0;
    },
    glGetPointerv: (G, w) => {
      GLN.wptr(w[1], 0);
      return 0;
    },
    glGetVertexAttribPointerv: (G, w) => {
      GLN.wptr(w[2], G.vertexAttribPointerOf ? G.vertexAttribPointerOf(w[0]) : 0);
      return 0;
    },
    glMapBufferRange: (G, w) => GLN.map(G, w[0], w[1], w[2], w[3]),
    glMapBufferOES: (G, w) => (G.boundBuffer(w[0]) > 0 ? GLN.map(G, w[0], 0, G.gl.getBufferParameter(w[0], 34660) | 0, 2) : (G.setError(1282), 
    0)),
    glUnmapBuffer: (G, w) => GLN.unmap(G, w[0]),
    glFlushMappedBufferRange: (G, w) => {
      const m = GLN.maps.get(w[0]);
      if (!m || !(m.access & 16) || w[1] + w[2] > m.len) {
        G.setError(m ? 1281 : 1282);
        return 0;
      }
      GLN.onBuffer(G, w[0], m, () => G.bufferSubData(w[0], m.off + w[1], w[2], HEAPU8, m.ptr + w[1]));
      return 0;
    },
    glGetBufferPointerv: (G, w) => {
      const m = GLN.maps.get(w[0]);
      GLN.wptr(w[2], m && w[1] === 35005 ? m.ptr : 0);
      return 0;
    },
    glGetBufferParameteriv: (G, w) => {
      const m = GLN.maps.get(w[0]);
      switch (w[1]) {
       case 35004:
        HEAP32[w[2] >> 2] = m ? 1 : 0;
        return 0;

       // BUFFER_MAPPED
        case 37151:
        HEAP32[w[2] >> 2] = m ? m.access : 0;
        return 0;

       // BUFFER_ACCESS_FLAGS
        case 37152:
        HEAP32[w[2] >> 2] = m ? m.len : 0;
        return 0;

       // BUFFER_MAP_LENGTH
        case 37153:
        HEAP32[w[2] >> 2] = m ? m.off : 0;
        return 0;

       // BUFFER_MAP_OFFSET
        case 35003:
        HEAP32[w[2] >> 2] = 35001;
        return 0;

       // BUFFER_ACCESS_OES: WRITE_ONLY
        default:
        G.getBufferParameteriv(w[0], w[1], HEAPU8, w[2]);
        return 0;
      }
    },
    glGetBufferParameteri64v: (G, w) => {
      const m = GLN.maps.get(w[0]);
      const v = w[1] === 37152 ? (m ? m.len : 0) : w[1] === 37153 ? (m ? m.off : 0) : w[1] === 35004 ? +!!m : w[1] === 37151 ? (m ? m.access : 0) : null;
      if (v === null) G.getBufferParameteri64v(w[0], w[1], HEAPU8, w[2]); else {
        HEAP32[w[2] >> 2] = v;
        HEAP32[(w[2] >> 2) + 1] = 0;
      }
      return 0;
    },
    glTransformFeedbackVaryings: (G, w) => {
      G.transformFeedbackVaryings(w[0], GLN.strs(w[2], w[1]).join("\0"), w[3]);
      return 0;
    },
    glGetTransformFeedbackVarying: (G, w) => GLN.activeInfo(G.getTransformFeedbackVarying(w[0], w[1]), w),
    glGetUniformIndices: (G, w) => {
      const r = G.getUniformIndices(w[0], GLN.strs(w[2], w[1]).join("\0"));
      for (let i = 0; i < w[1]; i++) HEAP32[(w[3] >> 2) + i] = i < r.length ? r[i] : -1;
      return 0;
    },
    glGetActiveUniformBlockName: (G, w) => {
      GLN.put(G.getActiveUniformBlockName(w[0], w[1]), w[2], w[3], w[4]);
      return 0;
    },
    glGetProgramBinary: (G, w) => {
      if (w[2]) HEAP32[w[2] >> 2] = 0;
      if (w[3]) HEAP32[w[3] >> 2] = 0;
      return 0;
    },
    glProgramBinary: (G, w) => {
      G.setError(1280);
      return 0;
    },
    glDebugMessageCallback: () => 0,
    glDebugMessageInsert: () => 0,
    glGetDebugMessageLog: () => 0,
    glGetObjectLabel: (G, w) => {
      GLN.put(G.getObjectLabel ? G.getObjectLabel(w[0], w[1]) : "", w[2], w[3], w[4]);
      return 0;
    },
    glObjectPtrLabel: () => 0,
    glGetObjectPtrLabel: (G, w) => {
      GLN.put("", w[1], w[2], w[3]);
      return 0;
    },
    glGetProgramPipelineInfoLog: (G, w) => {
      GLN.put("", w[1], w[2], w[3]);
      return 0;
    },
    glGetProgramResourceName: (G, w) => {
      G.setError(1280);
      GLN.put("", w[3], w[4], w[5]);
      return 0;
    },
    glPushGroupMarkerEXT: () => 0,
    glPopGroupMarkerEXT: () => 0,
    glInsertEventMarkerEXT: () => 0
  },
  activeInfo(info, w) {
    if (!info) return 0;
    GLN.put(info.name, w[2], w[3], w[6]);
    if (w[4]) HEAP32[w[4] >> 2] = info.size;
    if (w[5]) HEAP32[w[5] >> 2] = info.type;
    return 0;
  },
  base: name => name.replace(/(OES|EXT|KHR|ANGLE|APPLE|NV|IMG)$/, ""),
  adapter(i) {
    const [name, kinds, ret] = GLTABLE[i];
    const f = GLN.special[name] || GLN.special[GLN.base(name)];
    if (f) return f;
    const core = name[2].toLowerCase() + name.slice(3), alt = GLN.base(core);
    const f32 = new Float32Array(1), i32 = new Int32Array(f32.buffer);
    return (G, w) => {
      const fn = G[core] || G[alt];
      if (!fn) {
        G.warnOnce && G.warnOnce(name + " is not implemented");
        return 0;
      }
      const a = [];
      for (let k = 0; k < kinds.length; k++) {
        const v = w[k];
        switch (kinds[k]) {
         case "f":
          i32[0] = v;
          a.push(f32[0]);
          break;

         case "b":
          a.push(v !== 0);
          break;

         case "p":
          if (v) a.push(HEAPU8, v); else a.push(null, 0);
          break;

         case "s":
          a.push(v ? UTF8ToString(v) : "");
          break;

         default:
          a.push(v | 0);
        }
      }
      const r = fn.apply(G, a);
      if (ret === "s") return r == null ? 0 : GLN.cstr(r);
      return typeof r === "boolean" ? +r : r | 0;
    };
  }
};

var _jgl_call = (i, wp, n) => {
  const G = Module.GLES;
  if (i < 0) {
    const [cw, ch] = Module.canvasSize ? Module.canvasSize() : [ 0, 0 ];
    HEAP32[wp >> 2] = cw;
    HEAP32[(wp >> 2) + 1] = ch;
    return 0;
  }
  if (!G) return 0;
  if (!G.heap) G.heap = () => HEAPU8;
  // client arrays kept across calls: the heap's view after it grew
  if (GLN.version && GLN.versionSet !== G) {
    GLN.versionSet = G;
    G.setClientVersion(GLN.version);
  }
  const f = GLN.adapters[i] || (GLN.adapters[i] = GLN.adapter(i));
  return f(G, n ? HEAPU32.slice(wp >> 2, (wp >> 2) + n) : []);
};

var _jgl_version = v => {
  GLN.version = v;
  GLN.versionSet = null;
  if (Module.GLES) {
    GLN.versionSet = Module.GLES;
    Module.GLES.setClientVersion(v);
  }
};

var _jj_alloc_object = c => Module.java.jniAllocObject(c);

var _jj_array_esize = h => Module.java.jniArrayElemSize(h);

var _jj_array_get = (h, start, len, buf) => {
  if (len) HEAP8.set(Module.java.jniArrayGet(h, start, len), buf);
};

var _jj_array_len = h => Module.java.jniArrayLength(h);

var _jj_array_set = (h, start, len, buf, esize) => {
  if (len) Module.java.jniArraySet(h, start, HEAP8.slice(buf, buf + len * esize));
};

var _jj_assignable = (a, b) => (Module.java.jniIsAssignableFrom(a, b) ? 1 : 0);

var JNI = {
  java: () => Module.java,
  utf8(s) {
    // malloc'd NUL-terminated UTF-8
    s = s == null ? "" : String(s);
    const n = lengthBytesUTF8(s) + 1, p = _malloc(n);
    stringToUTF8(s, p, n);
    return p;
  },
  slots(p, n) {
    return n ? HEAP32.slice(p >> 2, (p >> 2) + n) : new Int32Array(0);
  },
  mirrors: new Map,
  syncIn() {
    if (Module.java.jniNativeEnter() && JNI.mirrors.size) for (const [h, m] of JNI.mirrors) JNI.toNative(h, m);
  },
  syncOut() {
    Module.java.jniNativeExit();
  },
  toNative(h, m) {
    const v = Module.java.jniBufferView(h);
    // the buffer's storage in TeaVM's linear memory: one copy
    if (v) HEAP8.set(v.length > m.cap ? v.subarray(0, m.cap) : v, m.ptr); else {
      const b = Module.java.jniBufferBytes(h);
      if (b) HEAP8.set(b.length > m.cap ? b.subarray(0, m.cap) : b, m.ptr);
    }
  },
  toJava(h, m) {
    const v = Module.java.jniBufferView(h);
    if (v) v.set(HEAP8.subarray(m.ptr, m.ptr + Math.min(m.cap, v.length))); else Module.java.jniBufferSet(h, HEAP8.slice(m.ptr, m.ptr + m.cap));
  },
  refresh() {
    for (const [h, m] of JNI.mirrors) JNI.toJava(h, m);
  }
};

var _jj_call = (id, target, p, n) => {
  const r = Module.java.jniCall(id, target, JNI.slots(p, n));
  JNI.syncIn();
  return r;
};

var _jj_delete_global = h => {
  const m = JNI.mirrors.get(h);
  if (m) {
    if (!m.owned) _free(m.ptr);
    JNI.mirrors.delete(h);
  }
  Module.java.jniDeleteGlobalRef(h);
};

var _jj_direct_address = h => {
  let g = Module.java.jniBufferMirrorOf(h);
  const known = g && JNI.mirrors.get(g);
  if (known) return known.ptr;
  const bytes = Module.java.jniBufferBytes(h);
  if (bytes == null) return 0;
  const p = _malloc(Math.max(8, bytes.length));
  HEAP8.set(bytes, p);
  g = Module.java.jniNewGlobalRef(h);
  JNI.mirrors.set(g, {
    ptr: p,
    cap: bytes.length,
    owned: false
  });
  Module.java.jniBufferMirror(h, g);
  return p;
};

var _jj_direct_capacity = h => Module.java.jniBufferCapacity(h);

var _jj_enter = () => Module.java.jniEnter();

var _jj_exception = () => Module.java.jniExceptionOccurred();

var _jj_exception_clear = () => Module.java.jniExceptionClear();

var _jj_exception_describe = () => Module.java.jniExceptionDescribe();

var _jj_find_class = p => Module.java.jniFindClass(UTF8ToString(p));

var _jj_freed = (p, size) => {
  for (const [g, m] of JNI.mirrors) if (m.owned && m.ptr >= p && m.ptr < p + size) {
    JNI.toJava(g, m);
    JNI.mirrors.delete(g);
  }
};

var _jj_get_element = (a, i) => Module.java.jniGetObjectElement(a, i);

var _jj_get_field = (id, t) => Module.java.jniGetField(id, t);

var _jj_hi = () => Module.java.jniRetHi();

var _jj_instance_of = (o, c) => (Module.java.jniIsInstanceOf(o, c) ? 1 : 0);

var _jj_member = (c, name, sig, method) => (method ? Module.java.jniMethodId(c, UTF8ToString(name), UTF8ToString(sig)) : Module.java.jniFieldId(c, UTF8ToString(name), UTF8ToString(sig)));

var _jj_new_array = (kind, len) => Module.java.jniNewArray(kind, len);

var _jj_new_direct_buffer = (addr, cap) => {
  const h = Module.java.jniNewDirectBuffer(HEAP8.slice(addr, addr + cap));
  const g = Module.java.jniNewGlobalRef(h);
  JNI.mirrors.set(g, {
    ptr: addr,
    cap,
    owned: true
  });
  Module.java.jniBufferMirror(h, g);
  return h;
};

var _jj_new_global = h => Module.java.jniNewGlobalRef(h);

var _jj_new_local = h => Module.java.jniNewLocalRef(h);

var _jj_new_object = (id, p, n) => {
  const r = Module.java.jniNewObject(id, JNI.slots(p, n));
  JNI.syncIn();
  return r;
};

var _jj_new_object_array = (len, c, init) => Module.java.jniNewObjectArray(len, c, init);

var _jj_new_string_utf = p => Module.java.jniNewString(UTF8ToString(p));

/** @type {!Uint16Array} */ var HEAPU16;

var _jj_new_string_utf16 = (p, n) => {
  let s = "";
  for (let i = 0; i < n; i += 4096) s += String.fromCharCode.apply(null, HEAPU16.subarray((p >> 1) + i, (p >> 1) + Math.min(n, i + 4096)));
  return Module.java.jniNewString(s);
};

var _jj_object_class = o => Module.java.jniGetObjectClass(o);

var _jj_pop_frame = h => Module.java.jniPopFrame(h);

var _jj_ref_type = h => Module.java.jniRefType(h);

var _jj_register_native = (c, name, sig, fn) => {
  const cls = Module.java.jniClassName(c);
  Module.registerNative(cls + "." + UTF8ToString(name) + UTF8ToString(sig), fn);
};

var _jj_same = (a, b) => (Module.java.jniIsSameObject(a, b) ? 1 : 0);

var _jj_set_element = (a, i, v) => Module.java.jniSetObjectElement(a, i, v);

var _jj_set_field = (id, t, lo, hi) => Module.java.jniSetField(id, t, lo, hi);

var _jj_string_len = h => String(Module.java.jniString(h) ?? "").length;

var _jj_string_region16 = (h, start, len, buf) => {
  const s = String(Module.java.jniString(h) ?? "");
  for (let i = 0; i < len; i++) HEAPU16[(buf >> 1) + i] = s.charCodeAt(start + i);
};

var _jj_string_region_utf = (h, start, len, buf) => {
  const s = String(Module.java.jniString(h) ?? "").substr(start, len);
  stringToUTF8(s, buf, lengthBytesUTF8(s) + 1);
};

var _jj_string_utf = h => JNI.utf8(Module.java.jniString(h));

var _jj_string_utf16 = h => {
  const s = String(Module.java.jniString(h) ?? ""), p = _malloc(2 * s.length + 2);
  for (let i = 0; i < s.length; i++) HEAPU16[(p >> 1) + i] = s.charCodeAt(i);
  HEAPU16[(p >> 1) + s.length] = 0;
  return p;
};

var _jj_string_utf_len = h => lengthBytesUTF8(String(Module.java.jniString(h) ?? ""));

var _jj_superclass = c => Module.java.jniGetSuperclass(c);

var _jj_take_wait = () => {
  const H = globalThis.HW;
  if (!H || !H.nativeWait) return 0;
  const w = H.nativeWait;
  H.nativeWait = 0;
  return w;
};

var _jj_throw = h => Module.java.jniThrow(h);

var _jj_throw_new = (c, msg) => Module.java.jniThrowNew(c, msg ? UTF8ToString(msg) : null);

var _js_need_library = (name, lenp) => {
  const b = Module.needLibrary && Module.needLibrary(UTF8ToString(name));
  if (!b) return 0;
  const p = _malloc(b.length);
  HEAPU8.set(b, p);
  HEAPU32[lenp >> 2] = b.length;
  return p;
};

var _random_get = (buffer, size) => randomFill(HEAPU8.subarray(buffer, buffer + size));

/** @type {!Float32Array} */ var HEAPF32;

var FS_createPath = (...args) => FS.createPath(...args);

var FS_unlink = (...args) => FS.unlink(...args);

var FS_createLazyFile = (...args) => FS.createLazyFile(...args);

var FS_createDevice = (...args) => FS.createDevice(...args);

var syscallGetVarargP = syscallGetVarargI;

var _exit = exitJS;

FS.createPreloadedFile = FS_createPreloadedFile;

FS.preloadFile = FS_preloadFile;

FS.staticInit();

Module.JNI = JNI;

// End JS library code
// include: postlibrary.js
// This file is included after the automatically-generated JS library code
// but before the wasm module is created.
{
  // Begin ATMODULES hooks
  if (Module["noExitRuntime"]) noExitRuntime = Module["noExitRuntime"];
  if (Module["print"]) out = Module["print"];
  if (Module["printErr"]) err = Module["printErr"];
  // End ATMODULES hooks
  if (Module["arguments"]) programArgs = Module["arguments"];
  if (Module["thisProgram"]) thisProgram = Module["thisProgram"];
  var preInit = Module["preInit"];
  if (preInit) {
    if (typeof preInit === "function") Module["preInit"] = preInit = [ preInit ];
    // Written as a loop so that preInit functions that themselves add more
    // preInit functions.  Is this actually needed?
    while (preInit.length > 0) {
      preInit.shift()();
    }
  }
}

// Begin runtime exports
Module["addRunDependency"] = addRunDependency;

Module["removeRunDependency"] = removeRunDependency;

Module["UTF8ToString"] = UTF8ToString;

Module["stringToUTF8"] = stringToUTF8;

Module["lengthBytesUTF8"] = lengthBytesUTF8;

Module["FS_preloadFile"] = FS_preloadFile;

Module["FS_unlink"] = FS_unlink;

Module["FS_createPath"] = FS_createPath;

Module["FS_createDevice"] = FS_createDevice;

Module["FS"] = FS;

Module["FS_createDataFile"] = FS_createDataFile;

Module["FS_createLazyFile"] = FS_createLazyFile;

Module["IDBFS"] = IDBFS;

// End runtime exports
// Begin JS library exports
// End JS library exports
// end include: postlibrary.js
var ASM_CONSTS = {
  83668: $0 => {
    (Module.log || console.log)(UTF8ToString($0));
  },
  83719: $0 => {
    (Module.onFatal || console.error)(UTF8ToString($0));
  },
  83776: $0 => {
    Module.a64 = !!$0;
  }
};

function js_sysprop(name) {
  var f = Module.systemProperty;
  var s = f ? f(UTF8ToString(name)) : null;
  if (s == null || s === "") return 0;
  var n = lengthBytesUTF8(s) + 1;
  var p = _malloc(n);
  stringToUTF8(s, p, n);
  return p;
}

// Imports from the Wasm binary.
var _malloc, _free, _emu_set_a64, _emu_is_a64, _emu_init, _emu_load_lib, _emu_sym, _emu_declare_imports, _emu_env, _emu_icount, _emu_call, _emu_call_typed, _emu_r1, _emu_tick, _emu_nlibs, _emu_threads, _emu_where, memory, __indirect_function_table, wasmMemory;

function assignWasmExports(wasmExports) {
  _malloc = Module["_malloc"] = wasmExports["Oa"];
  _free = Module["_free"] = wasmExports["Pa"];
  _emu_set_a64 = Module["_emu_set_a64"] = wasmExports["Qa"];
  _emu_is_a64 = Module["_emu_is_a64"] = wasmExports["Ra"];
  _emu_init = Module["_emu_init"] = wasmExports["Sa"];
  _emu_load_lib = Module["_emu_load_lib"] = wasmExports["Ta"];
  _emu_sym = Module["_emu_sym"] = wasmExports["Ua"];
  _emu_declare_imports = Module["_emu_declare_imports"] = wasmExports["Va"];
  _emu_env = Module["_emu_env"] = wasmExports["Wa"];
  _emu_icount = Module["_emu_icount"] = wasmExports["Xa"];
  _emu_call = Module["_emu_call"] = wasmExports["Ya"];
  _emu_call_typed = Module["_emu_call_typed"] = wasmExports["Za"];
  _emu_r1 = Module["_emu_r1"] = wasmExports["_a"];
  _emu_tick = Module["_emu_tick"] = wasmExports["$a"];
  _emu_nlibs = Module["_emu_nlibs"] = wasmExports["ab"];
  _emu_threads = Module["_emu_threads"] = wasmExports["bb"];
  _emu_where = Module["_emu_where"] = wasmExports["cb"];
  memory = wasmMemory = wasmExports["Ma"];
  __indirect_function_table = wasmExports["__indirect_function_table"];
}

var wasmImports = {
  /** @export */ ca: ___syscall_chdir,
  /** @export */ aa: ___syscall_dup,
  /** @export */ s: ___syscall_dup3,
  /** @export */ da: ___syscall_faccessat,
  /** @export */ a: ___syscall_fcntl64,
  /** @export */ $: ___syscall_fstat64,
  /** @export */ W: ___syscall_ftruncate64,
  /** @export */ V: ___syscall_getcwd,
  /** @export */ I: ___syscall_getdents64,
  /** @export */ ga: ___syscall_ioctl,
  /** @export */ X: ___syscall_lstat64,
  /** @export */ S: ___syscall_mkdirat,
  /** @export */ Z: ___syscall_newfstatat,
  /** @export */ i: ___syscall_openat,
  /** @export */ H: ___syscall_readlinkat,
  /** @export */ G: ___syscall_renameat,
  /** @export */ q: ___syscall_rmdir,
  /** @export */ _: ___syscall_stat64,
  /** @export */ F: ___syscall_truncate64,
  /** @export */ h: ___syscall_unlinkat,
  /** @export */ O: __gmtime_js,
  /** @export */ P: __localtime_js,
  /** @export */ Q: __mktime_js,
  /** @export */ R: __timegm_js,
  /** @export */ fa: __tzset_js,
  /** @export */ ba: _clock_time_get,
  /** @export */ n: _emscripten_asm_const_int,
  /** @export */ r: _emscripten_date_now,
  /** @export */ wa: _emscripten_force_exit,
  /** @export */ c: _emscripten_get_now,
  /** @export */ D: _emscripten_resize_heap,
  /** @export */ K: _environ_get,
  /** @export */ L: _environ_sizes_get,
  /** @export */ g: _fd_close,
  /** @export */ E: _fd_fdstat_get,
  /** @export */ M: _fd_pread,
  /** @export */ J: _fd_pwrite,
  /** @export */ t: _fd_read,
  /** @export */ T: _fd_seek,
  /** @export */ j: _fd_write,
  /** @export */ Y: _jegl_swap,
  /** @export */ u: _jgl_call,
  /** @export */ ea: _jgl_version,
  /** @export */ Ba: _jj_alloc_object,
  /** @export */ v: _jj_array_esize,
  /** @export */ f: _jj_array_get,
  /** @export */ b: _jj_array_len,
  /** @export */ d: _jj_array_set,
  /** @export */ Ka: _jj_assignable,
  /** @export */ ia: _jj_call,
  /** @export */ A: _jj_delete_global,
  /** @export */ ma: _jj_direct_address,
  /** @export */ la: _jj_direct_capacity,
  /** @export */ Ga: _jj_enter,
  /** @export */ B: _jj_exception,
  /** @export */ Ha: _jj_exception_clear,
  /** @export */ Ia: _jj_exception_describe,
  /** @export */ p: _jj_find_class,
  /** @export */ N: _jj_freed,
  /** @export */ pa: _jj_get_element,
  /** @export */ ya: _jj_get_field,
  /** @export */ k: _jj_hi,
  /** @export */ za: _jj_instance_of,
  /** @export */ ja: _jj_member,
  /** @export */ e: _jj_new_array,
  /** @export */ na: _jj_new_direct_buffer,
  /** @export */ Ea: _jj_new_global,
  /** @export */ Ca: _jj_new_local,
  /** @export */ m: _jj_new_object,
  /** @export */ qa: _jj_new_object_array,
  /** @export */ ta: _jj_new_string_utf,
  /** @export */ xa: _jj_new_string_utf16,
  /** @export */ Aa: _jj_object_class,
  /** @export */ Fa: _jj_pop_frame,
  /** @export */ ka: _jj_ref_type,
  /** @export */ oa: _jj_register_native,
  /** @export */ Da: _jj_same,
  /** @export */ z: _jj_set_element,
  /** @export */ l: _jj_set_field,
  /** @export */ va: _jj_string_len,
  /** @export */ x: _jj_string_region16,
  /** @export */ w: _jj_string_region_utf,
  /** @export */ ra: _jj_string_utf,
  /** @export */ ua: _jj_string_utf16,
  /** @export */ sa: _jj_string_utf_len,
  /** @export */ La: _jj_superclass,
  /** @export */ ha: _jj_take_wait,
  /** @export */ Ja: _jj_throw,
  /** @export */ C: _jj_throw_new,
  /** @export */ o: _js_need_library,
  /** @export */ y: js_sysprop,
  /** @export */ U: _random_get
};

// include: postamble.js
// === Auto-generated postamble setup entry stuff ===
async function run() {
  preRun();
  if (runDependencies) {
    await resolveRunDependencies();
  }
  var setStatus = Module["setStatus"];
  if (setStatus) {
    setStatus("Running...");
    // Yield to the event loop to allow the browser to paint "Running..."
    await new Promise(resolve => setTimeout(resolve, 1));
    // Then we want to clear the status text, but only after the rest of this function runs.
    setTimeout(setStatus, 1, "");
  }
  if (ABORT) return;
  initRuntime();
  Module["onRuntimeInitialized"]?.();
  postRun();
}

var wasmExports;

// In modularize mode the generated code is within a factory function so we
// can use await here (since it's not top-level-await).
wasmExports = await createWasm();

await run();


  return Module;
}

// Export using a UMD style export, or ES6 exports if selected
export default createEmu;


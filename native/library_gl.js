// GL imports of the native libraries -> the page's GLES implementation (runtime/site/gles.js, Module.GLES).
// Arguments arrive as raw 32-bit words; GLTABLE (generated) says how to read them: i int, f float, b boolean,
// p pointer (passed on as the emulator heap and an offset), s C string. Extension names of calls GLES 3 made core
// (glBindVertexArrayOES, glDrawArraysInstancedEXT, ...) go to the core call.
addToLibrary({
  $GLN: {
    adapters: [],
    strings: new Map(),
    version: 0,          // the client version of the current EGL context (applied once the page's GLES exists)
    versionSet: null,
    maps: new Map(),     // mapped buffers: target -> {ptr, raw, off, len, access, buf}
    cstr(s) {   // a C copy of a string glGetString returns (kept for the program's lifetime)
      let p = GLN.strings.get(s);
      if (!p) { const n = lengthBytesUTF8(s) + 1; p = _malloc(n); stringToUTF8(s, p, n); GLN.strings.set(s, p); }
      return p;
    },
    put(s, max, lenp, out) {   // a string into (bufsize, length*, char*)
      s = s == null ? '' : String(s);
      if (max > 0 && out) { const n = stringToUTF8(s, out, max); if (lenp) HEAP32[lenp >> 2] = n; }
      else if (lenp) HEAP32[lenp >> 2] = 0;
    },
    // pointer-sized guest words: 64-bit for AArch64 code (addresses stay below 4 GB: the high word is 0)
    wptr(p, v) { if (!p) return; HEAPU32[p >> 2] = v; if (Module.a64) HEAPU32[(p >> 2) + 1] = 0; },
    rptr(base, i) { return HEAPU32[(base >> 2) + (Module.a64 ? 2 : 1) * i]; },
    strs(base, count) { const a = []; for (let i = 0; i < count; i++) { const p = GLN.rptr(base, i); a.push(p ? UTF8ToString(p) : ''); } return a; },
    // a call on the buffer a mapping was made of (bound again for the call if the target has another one now)
    onBuffer(G, target, m, fn) {
      const now = G.boundBuffer(target);
      if (now !== m.buf) G.bindBuffer(target, m.buf);
      try { fn(); } finally { if (now !== m.buf) G.bindBuffer(target, now); }
    },
    // glMapBufferRange: a 64-byte aligned copy in the emulator heap, read from the buffer unless the range is
    // invalidated (a write-only map keeps the bytes the app doesn't write), written back at unmap or flush
    map(G, target, off, len, access) {
      off |= 0; len |= 0;
      const buf = G.boundBuffer(target);
      if (buf < 0) { G.setError(0x500); return 0; }
      if (off < 0 || len <= 0 || access & ~0x3F) { G.setError(0x501); return 0; }
      if (!buf || GLN.maps.has(target) || !(access & 3) || (access & 1) && (access & 0x2C) || (access & 0x10) && !(access & 2)) { G.setError(0x502); return 0; }
      if (off + len > (G.gl.getBufferParameter(target, 0x8764) | 0)) { G.setError(0x501); return 0; }
      const raw = _malloc(len + 64);
      if (!raw) { G.setError(0x505); return 0; }
      const ptr = (raw + 63) & ~63;
      if (!(access & 0xC) && ((access & 1) || !(access & 0x10))) G.getBufferSubData(target, off, HEAPU8, ptr, len);
      GLN.maps.set(target, { ptr, raw, off, len, access, buf });
      return ptr;
    },
    unmap(G, target) {
      const m = GLN.maps.get(target);
      if (!m) { G.setError(0x502); return 0; }
      GLN.maps.delete(target);
      if ((m.access & 2) && !(m.access & 0x10)) GLN.onBuffer(G, target, m, () => G.bufferSubData(target, m.off, m.len, HEAPU8, m.ptr));
      _free(m.raw);
      return 1;
    },
    // the draws whose index pointer is an offset into the bound element buffer
    indices: (G) => (G.elementBufferBound() ? null : HEAPU8),
    special: {
      glShaderSource: (G, w) => {
        let src = '';
        for (let i = 0; i < w[1]; i++) {
          const p = GLN.rptr(w[2], i), len = w[3] ? HEAP32[(w[3] >> 2) + i] : -1;
          src += len < 0 ? UTF8ToString(p) : UTF8ToString(p, len);
        }
        G.shaderSource(w[0], src);
        return 0;
      },
      glGetShaderInfoLog: (G, w) => { GLN.put(G.getShaderInfoLog(w[0]), w[1], w[2], w[3]); return 0; },
      glGetProgramInfoLog: (G, w) => { GLN.put(G.getProgramInfoLog(w[0]), w[1], w[2], w[3]); return 0; },
      glGetShaderSource: (G, w) => { GLN.put(G.getShaderSource(w[0]), w[1], w[2], w[3]); return 0; },
      glGetActiveAttrib: (G, w) => GLN.activeInfo(G.getActiveAttrib(w[0], w[1]), w),
      glGetActiveUniform: (G, w) => GLN.activeInfo(G.getActiveUniform(w[0], w[1]), w),
      glGetString: (G, w) => { const s = G.getString(w[0]); return s == null ? 0 : GLN.cstr(s); },
      glGetStringi: (G, w) => { const s = G.getStringi(w[0], w[1]); return s == null ? 0 : GLN.cstr(s); },
      glDrawElements: (G, w) => { G.drawElements(w[0], w[1], w[2], GLN.indices(G), w[3]); return 0; },
      glDrawElementsInstanced: (G, w) => { G.drawElementsInstanced(w[0], w[1], w[2], GLN.indices(G), w[3], w[4]); return 0; },
      glDrawRangeElements: (G, w) => { G.drawRangeElements(w[0], w[1], w[2], w[3], w[4], GLN.indices(G), w[5]); return 0; },
      glGetPointerv: (G, w) => { GLN.wptr(w[1], 0); return 0; },
      glGetVertexAttribPointerv: (G, w) => { GLN.wptr(w[2], G.vertexAttribPointerOf ? G.vertexAttribPointerOf(w[0]) : 0); return 0; },
      // GLES 3.0 buffers
      glMapBufferRange: (G, w) => GLN.map(G, w[0], w[1], w[2], w[3]),
      glMapBufferOES: (G, w) => (G.boundBuffer(w[0]) > 0 ? GLN.map(G, w[0], 0, G.gl.getBufferParameter(w[0], 0x8764) | 0, 2) : (G.setError(0x502), 0)),   // all, write-only
      glUnmapBuffer: (G, w) => GLN.unmap(G, w[0]),
      glFlushMappedBufferRange: (G, w) => {
        const m = GLN.maps.get(w[0]);
        if (!m || !(m.access & 0x10) || w[1] + w[2] > m.len) { G.setError(m ? 0x501 : 0x502); return 0; }
        GLN.onBuffer(G, w[0], m, () => G.bufferSubData(w[0], m.off + w[1], w[2], HEAPU8, m.ptr + w[1]));
        return 0;
      },
      glGetBufferPointerv: (G, w) => { const m = GLN.maps.get(w[0]); GLN.wptr(w[2], m && w[1] === 0x88BD ? m.ptr : 0); return 0; },
      glGetBufferParameteriv: (G, w) => {
        const m = GLN.maps.get(w[0]);
        switch (w[1]) {
          case 0x88BC: HEAP32[w[2] >> 2] = m ? 1 : 0; return 0;            // BUFFER_MAPPED
          case 0x911F: HEAP32[w[2] >> 2] = m ? m.access : 0; return 0;     // BUFFER_ACCESS_FLAGS
          case 0x9120: HEAP32[w[2] >> 2] = m ? m.len : 0; return 0;        // BUFFER_MAP_LENGTH
          case 0x9121: HEAP32[w[2] >> 2] = m ? m.off : 0; return 0;        // BUFFER_MAP_OFFSET
          case 0x88BB: HEAP32[w[2] >> 2] = 0x88B9; return 0;               // BUFFER_ACCESS_OES: WRITE_ONLY
          default: G.getBufferParameteriv(w[0], w[1], HEAPU8, w[2]); return 0;
        }
      },
      glGetBufferParameteri64v: (G, w) => {
        const m = GLN.maps.get(w[0]);
        const v = w[1] === 0x9120 ? (m ? m.len : 0) : w[1] === 0x9121 ? (m ? m.off : 0) : w[1] === 0x88BC ? +!!m : w[1] === 0x911F ? (m ? m.access : 0) : null;
        if (v === null) G.getBufferParameteri64v(w[0], w[1], HEAPU8, w[2]); else { HEAP32[w[2] >> 2] = v; HEAP32[(w[2] >> 2) + 1] = 0; }
        return 0;
      },
      // GLES 3.0 programs
      glTransformFeedbackVaryings: (G, w) => { G.transformFeedbackVaryings(w[0], GLN.strs(w[2], w[1]).join('\0'), w[3]); return 0; },
      glGetTransformFeedbackVarying: (G, w) => GLN.activeInfo(G.getTransformFeedbackVarying(w[0], w[1]), w),
      glGetUniformIndices: (G, w) => { const r = G.getUniformIndices(w[0], GLN.strs(w[2], w[1]).join('\0')); for (let i = 0; i < w[1]; i++) HEAP32[(w[3] >> 2) + i] = i < r.length ? r[i] : -1; return 0; },
      glGetActiveUniformBlockName: (G, w) => { GLN.put(G.getActiveUniformBlockName(w[0], w[1]), w[2], w[3], w[4]); return 0; },
      // no program binary formats (GL_NUM_PROGRAM_BINARY_FORMATS is 0): the app compiles from source
      glGetProgramBinary: (G, w) => { if (w[2]) HEAP32[w[2] >> 2] = 0; if (w[3]) HEAP32[w[3] >> 2] = 0; return 0; },
      glProgramBinary: (G, w) => { G.setError(0x500); return 0; },
      // debug output and labels: the context makes no messages
      glDebugMessageCallback: () => 0,
      glDebugMessageInsert: () => 0,
      glGetDebugMessageLog: () => 0,
      glGetObjectLabel: (G, w) => { GLN.put(G.getObjectLabel ? G.getObjectLabel(w[0], w[1]) : '', w[2], w[3], w[4]); return 0; },
      glObjectPtrLabel: () => 0,
      glGetObjectPtrLabel: (G, w) => { GLN.put('', w[1], w[2], w[3]); return 0; },
      glGetProgramPipelineInfoLog: (G, w) => { GLN.put('', w[1], w[2], w[3]); return 0; },
      glGetProgramResourceName: (G, w) => { G.setError(0x500); GLN.put('', w[3], w[4], w[5]); return 0; },
      glPushGroupMarkerEXT: () => 0,
      glPopGroupMarkerEXT: () => 0,
      glInsertEventMarkerEXT: () => 0,
    },
    activeInfo(info, w) {
      if (!info) return 0;
      GLN.put(info.name, w[2], w[3], w[6]);
      if (w[4]) HEAP32[w[4] >> 2] = info.size;
      if (w[5]) HEAP32[w[5] >> 2] = info.type;
      return 0;
    },
    base: (name) => name.replace(/(OES|EXT|KHR|ANGLE|APPLE|NV|IMG)$/, ''),
    adapter(i) {
      const [name, kinds, ret] = GLTABLE[i];
      const f = GLN.special[name] || GLN.special[GLN.base(name)];
      if (f) return f;
      const core = name[2].toLowerCase() + name.slice(3), alt = GLN.base(core);
      const f32 = new Float32Array(1), i32 = new Int32Array(f32.buffer);
      return (G, w) => {
        const fn = G[core] || G[alt];
        if (!fn) { G.warnOnce && G.warnOnce(name + ' is not implemented'); return 0; }
        const a = [];
        for (let k = 0; k < kinds.length; k++) {
          const v = w[k];
          switch (kinds[k]) {
            case 'f': i32[0] = v; a.push(f32[0]); break;
            case 'b': a.push(v !== 0); break;
            case 'p': if (v) a.push(HEAPU8, v); else a.push(null, 0); break;
            case 's': a.push(v ? UTF8ToString(v) : ''); break;
            default: a.push(v | 0);
          }
        }
        const r = fn.apply(G, a);
        if (ret === 's') return r == null ? 0 : GLN.cstr(r);
        return typeof r === 'boolean' ? +r : r | 0;
      };
    },
  },
  jgl_call__deps: ['$GLN', '$GLTABLE'],
  jgl_call: (i, wp, n) => {
    const G = Module.GLES;
    if (i < 0) { const [cw, ch] = Module.canvasSize ? Module.canvasSize() : [0, 0]; HEAP32[wp >> 2] = cw; HEAP32[(wp >> 2) + 1] = ch; return 0; }
    if (!G) return 0;
    if (!G.heap) G.heap = () => HEAPU8;   // client arrays kept across calls: the heap's view after it grew
    if (GLN.version && GLN.versionSet !== G) { GLN.versionSet = G; G.setClientVersion(GLN.version); }
    const f = GLN.adapters[i] || (GLN.adapters[i] = GLN.adapter(i));
    return f(G, n ? HEAPU32.slice(wp >> 2, (wp >> 2) + n) : []);
  },
  // the client version of the context made current (1, 2 or 3): GL_VERSION and GLSL ES version follow it
  jgl_version__deps: ['$GLN'],
  jgl_version: (v) => { GLN.version = v; GLN.versionSet = null; if (Module.GLES) { GLN.versionSet = Module.GLES; Module.GLES.setClientVersion(v); } },
  jegl_swap: () => { if (Module.onSwap) Module.onSwap(); return 1; },
});

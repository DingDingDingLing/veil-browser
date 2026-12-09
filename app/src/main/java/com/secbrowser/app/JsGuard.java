package com.secbrowser.app;

public final class JsGuard {

    private JsGuard() {}

    public static String buildScript(boolean guardRead, boolean guardWrite,
                                     int cameraMode, int micMode,
                                     boolean strict, boolean guardHistory,
                                     boolean guardXss, String xssRulesJson,
                                     int clipboardReadMode,
                                     int clipboardWriteMode,
                                     String fakeContentJson,
                                     boolean guardWebRtc,
                                     boolean guardServiceWorker,
                                     boolean guardWebSocket,
                                     boolean guardWebTorrent,
                                     boolean guardSendBeacon,
                                     boolean guardHttp,
                                     boolean guardHttps,
                                     boolean guardWs,
                                     boolean guardWss,
                                     String cameraKind,
                                     String cameraMime,
                                     String cameraBase64,
                                     String micBase64) {
        String s = SCRIPT;
        s = s.replace("__SB_R__", guardRead ? "1" : "0");
        s = s.replace("__SB_W__", guardWrite ? "1" : "0");
        s = s.replace("__SB_C__", cameraMode != 2 ? "1" : "0");
        s = s.replace("__SB_M__", micMode != 2 ? "1" : "0");
        s = s.replace("__SB_CAM_MODE__", String.valueOf(cameraMode));
        s = s.replace("__SB_MIC_MODE__", String.valueOf(micMode));
        s = s.replace("__SB_CAM_KIND__", cameraKind == null ? "" : cameraKind);
        s = s.replace("__SB_CAM_MIME__", cameraMime == null ? "" : cameraMime);
        s = s.replace("__SB_CAM_DATA__", cameraBase64 == null ? "" : cameraBase64);
        s = s.replace("__SB_MIC_DATA__", micBase64 == null ? "" : micBase64);
        s = s.replace("__SB_STRICT__", strict ? "1" : "0");
        s = s.replace("__SB_H__", guardHistory ? "1" : "0");
        s = s.replace("__SB_XSS__", guardXss ? "1" : "0");
        s = s.replace("__SB_XSS_RULES__", xssRulesJson == null ? "[]" : xssRulesJson);
        s = s.replace("__SB_CLIP_READ_MODE__", String.valueOf(clipboardReadMode));
        s = s.replace("__SB_CLIP_WRITE_MODE__", String.valueOf(clipboardWriteMode));
        s = s.replace("__SB_FAKE_POOL__", fakeContentJson == null ? "[]" : fakeContentJson);
        s = s.replace("__SB_WEBRTC__", guardWebRtc ? "1" : "0");
        s = s.replace("__SB_SW__", guardServiceWorker ? "1" : "0");
        s = s.replace("__SB_WS__", guardWebSocket ? "1" : "0");
        s = s.replace("__SB_WT__", guardWebTorrent ? "1" : "0");
        s = s.replace("__SB_SB__", guardSendBeacon ? "1" : "0");
        s = s.replace("__SB_PROTO_HTTP__", guardHttp ? "1" : "0");
        s = s.replace("__SB_PROTO_HTTPS__", guardHttps ? "1" : "0");
        s = s.replace("__SB_PROTO_WS__", guardWs ? "1" : "0");
        s = s.replace("__SB_PROTO_WSS__", guardWss ? "1" : "0");
        return s;
    }

    public static String buildScript(boolean guardRead, boolean guardWrite,
                                     boolean guardCamera, boolean guardMic,
                                     boolean strict, boolean guardHistory,
                                     boolean guardXss) {
        return buildScript(guardRead, guardWrite, guardCamera ? 1 : 2, guardMic ? 1 : 2,
            strict, guardHistory, guardXss, "[]", 0, 0, "[]",
            false, false, false, false, false, true, true, true, true,
            "", "", "", "");
    }

    private static final String MEDIA_PART1 =
        "    if (hasPromise && window.MediaStream) {" +
        "      try {" +
        "        var CAM_MODE = __SB_CAM_MODE__, MIC_MODE = __SB_MIC_MODE__;" +
        "        var CAM_KIND = '__SB_CAM_KIND__';" +
        "        var CAM_MIME = '__SB_CAM_MIME__';" +
        "        var CAM_DATA = '__SB_CAM_DATA__';" +
        "        var MIC_DATA = '__SB_MIC_DATA__';" +
        "        function sbMediaErr(n, m){ var e = new Error(m || n); e.name = n; return e; }" +
        "        function sbB64ToBytes(b64){" +
        "          try {" +
        "            var bin = atob(b64), n = bin.length, out = new Uint8Array(n);" +
        "            for (var i = 0; i < n; i++) out[i] = bin.charCodeAt(i);" +
        "            return out;" +
        "          } catch(e){ return null; }" +
        "        }" +
        "        function sbSyntheticCanvas(){" +
        "          var c = document.createElement('canvas');" +
        "          c.width = 640; c.height = 480;" +
        "          try {" +
        "            var x = c.getContext('2d');" +
        "            var g = x.createLinearGradient(0, 0, 640, 480);" +
        "            g.addColorStop(0, '#2F6BFF');" +
        "            g.addColorStop(0.55, '#8A6CFF');" +
        "            g.addColorStop(1, '#00BFAE');" +
        "            x.fillStyle = g; x.fillRect(0, 0, 640, 480);" +
        "            x.fillStyle = 'rgba(255,255,255,0.95)';" +
        "            x.font = 'bold 34px sans-serif'; x.textAlign = 'center';" +
        "            x.fillText('摄像头已保护', 320, 232);" +
        "            x.font = '20px sans-serif';" +
        "            x.fillText('隐私保护画面', 320, 276);" +
        "          } catch(e){}" +
        "          return c;" +
        "        }" +
        "        function sbCanvasStream(c){" +
        "          try { if (c && c.captureStream) return c.captureStream(15); } catch(e){}" +
        "          return null;" +
        "        }" +
        "        function sbDrawCover(x, w, h, src, sw, sh){" +
        "          try {" +
        "            var s = Math.max(w / sw, h / sh);" +
        "            var dw = sw * s, dh = sh * s;" +
        "            x.drawImage(src, (w - dw) / 2, (h - dh) / 2, dw, dh);" +
        "          } catch(e){}" +
        "        }" +
        "        function sbBuildCamera(){" +
        "          return new Promise(function(resolve){" +
        "            var done = false;" +
        "            function finish(st){ if (done) return; done = true; resolve(st || sbCanvasStream(sbSyntheticCanvas())); }" +
        "            try {" +
        "              if (CAM_KIND === 'image' && CAM_DATA && window.createImageBitmap && window.Blob) {" +
        "                var bytes = sbB64ToBytes(CAM_DATA);" +
        "                if (bytes) {" +
        "                  var blob = new Blob([bytes], {type: 'image/*'});" +
        "                  createImageBitmap(blob).then(function(bmp){" +
        "                    try {" +
        "                      var c = document.createElement('canvas');" +
        "                      c.width = 640; c.height = 480;" +
        "                      sbDrawCover(c.getContext('2d'), 640, 480, bmp, bmp.width, bmp.height);" +
        "                      finish(sbCanvasStream(c));" +
        "                    } catch(e){ finish(null); }" +
        "                  }).catch(function(){ finish(null); });" +
        "                  setTimeout(function(){ finish(null); }, 1500);" +
        "                  return;" +
        "                }" +
        "              }" +
        "              if (CAM_KIND === 'video' && CAM_DATA) {" +
        "                var v = document.createElement('video');" +
        "                v.muted = true; v.loop = true; v.autoplay = true; v.playsInline = true;" +
        "                v.setAttribute('playsinline', '');" +
        "                v.src = 'data:' + (CAM_MIME || 'video/mp4') + ';base64,' + CAM_DATA;" +
        "                v.style.cssText = 'position:fixed;left:-9999px;top:0;width:2px;height:2px;opacity:0.01;';" +
        "                v.addEventListener('loadeddata', function(){" +
        "                  try { v.play(); } catch(e){}" +
        "                  try { finish(v.captureStream ? v.captureStream(24) : null); } catch(e){ finish(null); }" +
        "                });" +
        "                v.addEventListener('error', function(){ finish(null); });" +
        "                try { document.documentElement.appendChild(v); } catch(e){}" +
        "                setTimeout(function(){" +
        "                  if (done) return;" +
        "                  try {" +
        "                    if (v.videoWidth > 0) {" +
        "                      var c2 = document.createElement('canvas');" +
        "                      c2.width = 640; c2.height = 480;" +
        "                      sbDrawCover(c2.getContext('2d'), 640, 480, v, v.videoWidth, v.videoHeight);" +
        "                      finish(sbCanvasStream(c2)); return;" +
        "                    }" +
        "                  } catch(e){}" +
        "                  finish(null);" +
        "                }, 2500);" +
        "                return;" +
        "              }" +
        "            } catch(e){}" +
        "            finish(null);" +
        "          });" +
        "        }" +
        "        function sbAudioCtx(){" +
        "          try {" +
        "            if (!window.__sbAC) {" +
        "              var AC = window.AudioContext || window.webkitAudioContext;" +
        "              if (!AC) return null;" +
        "              window.__sbAC = new AC();" +
        "            }" +
        "            try { if (window.__sbAC.state === 'suspended') window.__sbAC.resume(); } catch(e){}" +
        "            return window.__sbAC;" +
        "          } catch(e){ return null; }" +
        "        }" +
        "        function sbBuildMic(){" +
        "          return new Promise(function(resolve, reject){" +
        "            var ctx = sbAudioCtx();" +
        "            if (!ctx) { reject(sbMediaErr('NotReadableError', 'audio unavailable')); return; }" +
        "            var dest;" +
        "            try { dest = ctx.createMediaStreamDestination(); } catch(e){ reject(e); return; }" +
        "            var settled = false;" +
        "            function fallback(){" +
        "              if (settled) return; settled = true;" +
        "              try {" +
        "                var osc = ctx.createOscillator();" +
        "                var gain = ctx.createGain();" +
        "                gain.gain.value = 0.00001;" +
        "                osc.frequency.value = 440; osc.type = 'sine';" +
        "                osc.connect(gain); gain.connect(dest); osc.start();" +
        "              } catch(e){}" +
        "              resolve(dest.stream);" +
        "            }" +
        "            if (MIC_DATA) {" +
        "              try {" +
        "                var bytes = sbB64ToBytes(MIC_DATA);" +
        "                if (!bytes) { fallback(); return; }" +
        "                var onOk = function(decoded){" +
        "                  if (settled) return; settled = true;" +
        "                  try {" +
        "                    var src = ctx.createBufferSource();" +
        "                    src.buffer = decoded; src.loop = true; src.connect(dest); src.start(0);" +
        "                    resolve(dest.stream);" +
        "                  } catch(e){ settled = false; fallback(); }" +
        "                };" +
        "                var p = ctx.decodeAudioData" +
        "                  ? ctx.decodeAudioData(bytes.buffer.slice(0), onOk, function(){ fallback(); })" +
        "                  : null;" +
        "                if (p && p.then) p.then(onOk).catch(function(){ fallback(); });" +
        "                setTimeout(function(){ if (!settled) fallback(); }, 2000);" +
        "                return;" +
        "              } catch(e){}" +
        "            }" +
        "            fallback();" +
        "          });" +
        "        }" +
        "        function sbMerge(vs, as){" +
        "          var tracks = [];" +
        "          try { if (vs) { var vt = vs.getVideoTracks(); for (var i = 0; i < vt.length; i++) tracks.push(vt[i]); } } catch(e){}" +
        "          try { if (as) { var at = as.getAudioTracks(); for (var i = 0; i < at.length; i++) tracks.push(at[i]); } } catch(e){}" +
        "          return new MediaStream(tracks);" +
        "        }" +
        "        var sbRealGUM = null;" +
        "        try {" +
        "          if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {" +
        "            sbRealGUM = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);" +
        "          }" +
        "        } catch(e){}" +
        "        function sbWants(c, k){" +
        "          try {" +
        "            if (!c) return false;" +
        "            if (c === true) return true;" +
        "            var v = c[k];" +
        "            return v !== undefined && v !== null && v !== false;" +
        "          } catch(e){ return false; }" +
        "        }" +
        "        function sbFakeGUM(constraints){" +
        "          var needVideo = sbWants(constraints, 'video');" +
        "          var needAudio = sbWants(constraints, 'audio');" +
        "          if (!needVideo && !needAudio) needVideo = true;" +
        "          if ((needVideo && CAM_MODE === 0) || (needAudio && MIC_MODE === 0)) {" +
        "            report('camera', 'getUserMedia 被拦截');" +
        "            return Promise.reject(sbMediaErr('NotAllowedError', 'Permission denied'));" +
        "          }" +
        "          report('camera', needVideo ? '已返回伪装摄像头画面' : '已返回伪装麦克风音频');" +
        "          var pv = Promise.resolve(null), pa = Promise.resolve(null);" +
        "          if (needVideo) {" +
        "            if (CAM_MODE === 2 && sbRealGUM) {" +
        "              try { pv = sbRealGUM({video: constraints.video}); } catch(e){ pv = sbBuildCamera(); }" +
        "            } else { pv = sbBuildCamera(); }" +
        "          }" +
        "          if (needAudio) {" +
        "            if (MIC_MODE === 2 && sbRealGUM) {" +
        "              try { pa = sbRealGUM({audio: constraints.audio}); } catch(e){ pa = sbBuildMic(); }" +
        "            } else { pa = sbBuildMic(); }" +
        "          }" +
        "          return Promise.all([pv, pa]).then(function(r){ return sbMerge(r[0], r[1]); });" +
        "        }" +
        "        try {" +
        "          if (navigator.mediaDevices) {" +
        "            try { Object.defineProperty(navigator.mediaDevices, 'getUserMedia', { value: sbFakeGUM, configurable: false }); } catch(e){}" +
        "            try {" +
        "              if (navigator.mediaDevices.enumerateDevices) {" +
        "                Object.defineProperty(navigator.mediaDevices, 'enumerateDevices', {" +
        "                  value: function(){ return Promise.resolve([" +
        "                    {kind:'videoinput', deviceId:'sb-cam', groupId:'sb', label:'SecBrowser Camera'}," +
        "                    {kind:'audioinput', deviceId:'sb-mic', groupId:'sb', label:'SecBrowser Microphone'}" +
        "                  ]); }, configurable: false });" +
        "              }" +
        "            } catch(e){}" +
        "          }" +
        "        } catch(e){}" +
        "        try {" +
        "          var sbLegacy = ['getUserMedia','webkitGetUserMedia','mozGetUserMedia'];" +
        "          for (var li = 0; li < sbLegacy.length; li++) {" +
        "            var lname = sbLegacy[li];" +
        "            if (navigator[lname]) {" +
        "              (function(n){" +
        "                try { navigator[n] = function(c, ok, bad){ sbFakeGUM(c).then(ok || function(){}, bad || function(){}); }; } catch(e){}" +
        "              })(lname);" +
        "            }" +
        "          }" +
        "        } catch(e){}" +
        "        try {" +
        "          if (window.HTMLInputElement && HTMLInputElement.prototype && HTMLInputElement.prototype.click) {" +
        "            var sbClick = HTMLInputElement.prototype.click;" +
        "            HTMLInputElement.prototype.click = function(){" +
        "              try {" +
        "                var t = (this.type || '').toLowerCase();" +
        "                if (t === 'file' && (this.accept || '').match(/image|video|audio/i)) {" +
        "                  report('file', 'input file camera');" +
        "                  this.removeAttribute('capture');" +
        "                }" +
        "              } catch(e){}" +
        "              return sbClick.apply(this, arguments);" +
        "            };" +
        "          }" +
        "        } catch(e){}" +
        "      } catch(e){}" +
        "    }";

    private static final String MEDIA_SCRIPT = MEDIA_PART1;

    private static final String SCRIPT =
        "(function(){" +
        "  try {" +
        "    if (window.__sbGuard) return;" +
        "    var F = {r:__SB_R__, w:__SB_W__, c:__SB_C__, m:__SB_M__," +
        "             strict:__SB_STRICT__, h:__SB_H__, xss:__SB_XSS__," +
        "             readMode:__SB_CLIP_READ_MODE__," +
        "             writeMode:__SB_CLIP_WRITE_MODE__," +
        "             webrtc:__SB_WEBRTC__, sw:__SB_SW__, ws:__SB_WS__," +
        "             wt:__SB_WT__, sb:__SB_SB__," +
        "             pHttp:__SB_PROTO_HTTP__, pHttps:__SB_PROTO_HTTPS__," +
        "             pWs:__SB_PROTO_WS__, pWss:__SB_PROTO_WSS__};" +
        "    window.__sbConfig = F;" +

        "    var hasPromise = (typeof Promise !== 'undefined');" +
        "    var hasProxy = (typeof Proxy !== 'undefined');" +
        "    var isTop = false;" +
        "    try { isTop = (window === window.top); } catch(e){ isTop = true; }" +

        "    var lastReport = {};" +
        "    function report(type, detail){" +
        "      try {" +
        "        var now = Date.now();" +
        "        if (lastReport[type] && now - lastReport[type] < 3000) return;" +
        "        lastReport[type] = now;" +
        "        if (window.SecBrowserBridge && window.SecBrowserBridge.onBlocked) {" +
        "          window.SecBrowserBridge.onBlocked(type, detail || '');" +
        "          return;" +
        "        }" +
        "        if (!isTop && window.parent && window.parent !== window) {" +
        "          try { window.parent.postMessage(" +
        "            {__sb:'B', t:String(type||''), d:String(detail||'')}, '*');" +
        "          } catch(e){}" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        "    if (isTop) {" +
        "      try {" +
        "        window.addEventListener('message', function(e){" +
        "          try {" +
        "            var d = e.data;" +
        "            if (d && d.__sb === 'B') {" +
        "              if (window.SecBrowserBridge && window.SecBrowserBridge.onBlocked) {" +
        "                window.SecBrowserBridge.onBlocked(String(d.t||''), String(d.d||''));" +
        "              }" +
        "            }" +
        "          } catch(err){}" +
        "        }, false);" +
        "      } catch(e){}" +
        "    }" +

        "    var fakePool = __SB_FAKE_POOL__;" +
        "    if (!fakePool || !fakePool.length) {" +
        "      fakePool = ['这是一段普通的文字','Hello World','测试内容 12345','今天天气不错','lorem ipsum dolor sit amet'];" +
        "    }" +
        "    var fakeClipboard = null;" +
        "    function getFake() {" +
        "      try {" +
        "        if (!fakePool || !fakePool.length) return '这是一段普通的文字';" +
        "        return fakePool[Math.floor(Math.random() * fakePool.length)];" +
        "      } catch(e){ return '这是一段普通的文字'; }" +
        "    }" +
        "    function resolveP(v) {" +
        "      if (hasPromise) return Promise.resolve(v);" +
        "      return v;" +
        "    }" +
        "    function rejectP(msg) {" +
        "      if (hasPromise) return Promise.reject(new Error(msg || 'blocked'));" +
        "      throw new Error(msg || 'blocked');" +
        "    }" +

        "    var userGesture = false, gestureTimer = null;" +
        "    function markGesture(){" +
        "      userGesture = true;" +
        "      if (gestureTimer) clearTimeout(gestureTimer);" +
        "      gestureTimer = setTimeout(function(){ userGesture = false; }, 900);" +
        "    }" +
        "    try {" +
        "      var evs = ['click','mousedown','touchstart','touchend','keydown','keypress'];" +
        "      for (var i=0;i<evs.length;i++){ document.addEventListener(evs[i], markGesture, true); }" +
        "    } catch(e){}" +

        // ============ Layer 1: navigator.clipboard ============
        "    var realClip = null;" +
        "    try { if (navigator && navigator.clipboard) realClip = navigator.clipboard; } catch(e){}" +
        "    var realWriteText = null, realWrite = null, realReadText = null, realRead = null;" +
        "    try {" +
        "      if (realClip) {" +
        "        realWriteText = realClip.writeText ? realClip.writeText.bind(realClip) : null;" +
        "        realWrite     = realClip.write     ? realClip.write.bind(realClip)     : null;" +
        "        realReadText  = realClip.readText  ? realClip.readText.bind(realClip)  : null;" +
        "        realRead      = realClip.read      ? realClip.read.bind(realClip)      : null;" +
        "      }" +
        "    } catch(e){}" +

        "    function doWriteText(text) {" +
        "      var mode = F.writeMode;" +
        "      report('clipboard_write', 'navigator.clipboard.writeText: ' + String(text||''));" +
        "      if (mode === 0) return rejectP('blocked');" +
        "      if (mode === 1) { fakeClipboard = String(text||''); return resolveP(); }" +
        "      if (realWriteText) { try { return realWriteText(text); } catch(e){ return resolveP(); } }" +
        "      return resolveP();" +
        "    }" +
        "    function doWrite(items) {" +
        "      var mode = F.writeMode;" +
        "      report('clipboard_write', 'navigator.clipboard.write');" +
        "      if (mode === 0) return rejectP('blocked');" +
        "      if (mode === 1) return resolveP();" +
        "      if (realWrite) { try { return realWrite(items); } catch(e){ return resolveP(); } }" +
        "      return resolveP();" +
        "    }" +
        "    function doReadText() {" +
        "      var mode = F.readMode;" +
        "      report('clipboard_read', 'navigator.clipboard.readText');" +
        "      if (mode === 0) return rejectP('blocked');" +
        "      if (mode === 1) {" +
        "        if (fakeClipboard !== null) return resolveP(fakeClipboard);" +
        "        return resolveP(getFake());" +
        "      }" +
        "      if (realReadText) { try { return realReadText(); } catch(e){ return resolveP(getFake()); } }" +
        "      return resolveP(getFake());" +
        "    }" +
        "    function doRead() {" +
        "      var mode = F.readMode;" +
        "      report('clipboard_read', 'navigator.clipboard.read');" +
        "      if (mode === 0) return rejectP('blocked');" +
        "      if (mode === 1) {" +
        "        var t = (fakeClipboard !== null) ? fakeClipboard : getFake();" +
        "        try {" +
        "          if (typeof ClipboardItem !== 'undefined' && typeof Blob !== 'undefined') {" +
        "            return resolveP([new ClipboardItem({'text/plain': new Blob([t], {type:'text/plain'})})]);" +
        "          }" +
        "        } catch(e){}" +
        "        return resolveP([]);" +
        "      }" +
        "      if (realRead) { try { return realRead(); } catch(e){ return resolveP([]); } }" +
        "      return resolveP([]);" +
        "    }" +

        "    var fakeObj = {" +
        "      writeText: doWriteText," +
        "      write: doWrite," +
        "      readText: doReadText," +
        "      read: doRead" +
        "    };" +

        "    var clipValue;" +
        "    if (hasProxy) {" +
        "      try {" +
        "        var handler = {" +
        "          get: function(t, k){" +
        "            if (k === 'then' || k === 'constructor' || k === 'toString') return t[k];" +
        "            if (k === 'writeText') return doWriteText;" +
        "            if (k === 'write')     return doWrite;" +
        "            if (k === 'readText')  return doReadText;" +
        "            if (k === 'read')      return doRead;" +
        "            return t[k];" +
        "          }," +
        "          set: function(t, k, v){ report('clipboard_write', 'navigator.clipboard.' + k + ' ='); return true; }," +
        "          defineProperty: function(t, k, d){ report('clipboard_write', 'defineProperty ' + k); return true; }," +
        "          deleteProperty: function(t, k){ report('clipboard_write', 'delete ' + k); return true; }," +
        "          setPrototypeOf: function(t, p){ report('clipboard_write', 'setPrototypeOf'); return true; }" +
        "        };" +
        "        clipValue = new Proxy(realClip || {}, handler);" +
        "      } catch(e){ clipValue = fakeObj; }" +
        "    } else {" +
        "      clipValue = fakeObj;" +
        "    }" +

        "    function defineClipboard(target) {" +
        "      if (!target) return;" +
        "      try {" +
        "        Object.defineProperty(target, 'clipboard', {" +
        "          get: function(){ return clipValue; }," +
        "          set: function(v){ report('clipboard_write', 'navigator.clipboard 被赋值'); }," +
        "          configurable: false" +
        "        });" +
        "      } catch(e){}" +
        "    }" +
        "    try { defineClipboard(Navigator.prototype); } catch(e){}" +
        "    try { defineClipboard(navigator); } catch(e){}" +
        "    try { defineClipboard(Object.getPrototypeOf(navigator)); } catch(e){}" +

        // ============ Layer 2: Clipboard.prototype ============
        "    try {" +
        "      var CP = window.Clipboard && window.Clipboard.prototype;" +
        "      if (CP) {" +
        "        try { Object.defineProperty(CP, 'writeText', { value: function(t){ return doWriteText(t); }, configurable:false, writable:false }); } catch(e){}" +
        "        try { Object.defineProperty(CP, 'write',     { value: function(i){ return doWrite(i); },     configurable:false, writable:false }); } catch(e){}" +
        "        try { Object.defineProperty(CP, 'readText',  { value: function(){ return doReadText(); },   configurable:false, writable:false }); } catch(e){}" +
        "        try { Object.defineProperty(CP, 'read',      { value: function(){ return doRead(); },       configurable:false, writable:false }); } catch(e){}" +
        "      }" +
        "    } catch(e){}" +

        // ============ Layer 3: execCommand ============
        "    function makeExecPatcher(orig) {" +
        "      return function(cmd, ui, val){" +
        "        var c = String(cmd || '').toLowerCase();" +
        "        if (c === 'paste') {" +
        "          report('clipboard_read', 'execCommand(paste)');" +
        "          if (F.readMode === 0) return false;" +
        "          if (F.readMode === 1) return false;" +
        "          try { return orig.call(this, cmd, ui, val); } catch(e){ return false; }" +
        "        }" +
        "        if (c === 'copy' || c === 'cut') {" +
        "          report('clipboard_write', 'execCommand(' + c + ')');" +
        "          if (F.writeMode === 0) {" +
        "            if (F.strict) return false;" +
        "            if (!userGesture) return false;" +
        "          }" +
        "          if (F.writeMode === 1) return true;" +
        "          try { return orig.call(this, cmd, ui, val); } catch(e){ return false; }" +
        "        }" +
        "        if ((c === 'inserthtml' || c === 'inserttext') && F.w && !userGesture) {" +
        "          report('clipboard_write', 'execCommand(' + c + ') 无手势');" +
        "          if (F.writeMode === 0) return false;" +
        "          if (F.writeMode === 1) return true;" +
        "        }" +
        "        try { return orig.call(this, cmd, ui, val); } catch(e){ return false; }" +
        "      };" +
        "    }" +
        "    try { document.execCommand = makeExecPatcher(document.execCommand); } catch(e){}" +
        "    try {" +
        "      if (typeof Document !== 'undefined' && Document.prototype && Document.prototype.execCommand) {" +
        "        Object.defineProperty(Document.prototype, 'execCommand', {" +
        "          value: makeExecPatcher(Document.prototype.execCommand), writable:false, configurable:false });" +
        "      }" +
        "    } catch(e){}" +
        "    try {" +
        "      if (typeof HTMLDocument !== 'undefined' && HTMLDocument.prototype && HTMLDocument.prototype.execCommand) {" +
        "        Object.defineProperty(HTMLDocument.prototype, 'execCommand', {" +
        "          value: makeExecPatcher(HTMLDocument.prototype.execCommand), writable:false, configurable:false });" +
        "      }" +
        "    } catch(e){}" +

        // ============ Layer 4: dispatchEvent ============
        "    try {" +
        "      var _dispatch = EventTarget.prototype.dispatchEvent;" +
        "      EventTarget.prototype.dispatchEvent = function(ev){" +
        "        try {" +
        "          if (ev && ev.type === 'paste') { report('clipboard_read', 'dispatchEvent(paste)'); if (F.readMode !== 2) return false; }" +
        "          if (ev && (ev.type === 'copy' || ev.type === 'cut')) { report('clipboard_write', 'dispatchEvent(' + ev.type + ')'); if (F.writeMode !== 2) return false; }" +
        "        } catch(e){}" +
        "        return _dispatch.apply(this, arguments);" +
        "      };" +
        "    } catch(e){}" +

        // ============ Layer 5: ClipboardEvent ============
        "    try {" +
        "      var _CE = window.ClipboardEvent;" +
        "      if (_CE) {" +
        "        window.ClipboardEvent = function(type, init){" +
        "          var t = String(type || '').toLowerCase();" +
        "          if (t === 'paste') { report('clipboard_read', 'ClipboardEvent(paste)'); if (F.readMode !== 2) throw new Error('blocked'); }" +
        "          if (t === 'copy' || t === 'cut') { report('clipboard_write', 'ClipboardEvent(' + t + ')'); if (F.writeMode !== 2) throw new Error('blocked'); }" +
        "          return new _CE(type, init);" +
        "        };" +
        "      }" +
        "    } catch(e){}" +

        // ============ Layer 6: window.clipboardData ============
        "    try {" +
        "      if (window.clipboardData) { try { delete window.clipboardData; } catch(e){} }" +
        "      Object.defineProperty(window, 'clipboardData', {" +
        "        get: function(){ return undefined; }," +
        "        set: function(v){ report('clipboard_write', 'window.clipboardData ='); }," +
        "        configurable: false" +
        "      });" +
        "    } catch(e){}" +

        // ============ Layer 7: capture 隔离 ============
        "    try {" +
        "      document.addEventListener('copy', function(e){" +
        "        try {" +
        "          if (e.isTrusted) { e.stopImmediatePropagation(); if (F.w) report('clipboard_write', '页面 copy 监听器已隔离'); }" +
        "          else { e.preventDefault(); e.stopImmediatePropagation(); if (F.w) report('clipboard_write', '伪造 copy 事件已拦'); }" +
        "        } catch(err){}" +
        "      }, true);" +
        "      document.addEventListener('cut', function(e){" +
        "        try {" +
        "          if (e.isTrusted) { e.stopImmediatePropagation(); if (F.w) report('clipboard_write', '页面 cut 监听器已隔离'); }" +
        "          else { e.preventDefault(); e.stopImmediatePropagation(); if (F.w) report('clipboard_write', '伪造 cut 事件已拦'); }" +
        "        } catch(err){}" +
        "      }, true);" +
        "      document.addEventListener('paste', function(e){" +
        "        try {" +
        "          if (!e.isTrusted) { e.preventDefault(); e.stopImmediatePropagation(); report('clipboard_read', '伪造 paste 事件已拦'); }" +
        "        } catch(err){}" +
        "      }, true);" +
        "    } catch(e){}" +

        // ============ Layer 8: addEventListener ============
        "    try {" +
        "      var _addEL = EventTarget.prototype.addEventListener;" +
        "      EventTarget.prototype.addEventListener = function(type, listener, options){" +
        "        try {" +
        "          var t = String(type || '').toLowerCase();" +
        "          if ((t === 'copy' || t === 'cut') && F.writeMode !== 2) { report('clipboard_write', 'addEventListener(' + t + ') 已拦'); return; }" +
        "          if (t === 'paste' && F.readMode !== 2) { report('clipboard_read', 'addEventListener(paste) 已拦'); return; }" +
        "        } catch(e){}" +
        "        return _addEL.call(this, type, listener, options);" +
        "      };" +
        "    } catch(e){}" +

        // ============ Layer 9: onXXX ============
        "    if (F.strict) {" +
        "      try {" +
        "        var _p = ['oncopy','oncut','onpaste'];" +
        "        for (var pi=0; pi<_p.length; pi++) {" +
        "          (function(n){" +
        "            try { Object.defineProperty(HTMLElement.prototype, n, {" +
        "              get: function(){ return null; }," +
        "              set: function(v){ if (v) report('clipboard_write', 'element.' + n + ' ='); }," +
        "              configurable: false }); } catch(e){}" +
        "            try { Object.defineProperty(Document.prototype, n, {" +
        "              get: function(){ return null; }," +
        "              set: function(v){ if (v) report('clipboard_write', 'document.' + n + ' ='); }," +
        "              configurable: false }); } catch(e){}" +
        "          })(_p[pi]);" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        // ============ Layer 10: Object.defineProperty ============
        "    try {" +
        "      var _dp = Object.defineProperty;" +
        "      var protectedProps = ['clipboard','Clipboard','ClipboardEvent','clipboardData'," +
        "                            'oncopy','oncut','onpaste','execCommand'," +
        "                            'RTCPeerConnection','webkitRTCPeerConnection','mozRTCPeerConnection'," +
        "                            'WebSocket','sendBeacon','serviceWorker'];" +
        "      Object.defineProperty = function(obj, prop, desc){" +
        "        try {" +
        "          var pn = String(prop || '');" +
        "          for (var i=0;i<protectedProps.length;i++) {" +
        "            if (pn === protectedProps[i]) {" +
        "              if (obj === Navigator.prototype || obj === Window.prototype ||" +
        "                  obj === HTMLElement.prototype || obj === Element.prototype ||" +
        "                  obj === Document.prototype || obj === HTMLDocument.prototype ||" +
        "                  obj === window || obj === navigator || obj === document) {" +
        "                report('clipboard_write', 'defineProperty 恢复 ' + pn + ' 被拦');" +
        "                return obj;" +
        "              }" +
        "            }" +
        "          }" +
        "        } catch(e){}" +
        "        return _dp.call(Object, obj, prop, desc);" +
        "      };" +
        "    } catch(e){}" +

        // ============ Layer 11: contentEditable ============
        "    if (F.strict) {" +
        "      try {" +
        "        var _ce = Object.getOwnPropertyDescriptor(HTMLElement.prototype, 'contentEditable');" +
        "        if (_ce && _ce.set) {" +
        "          Object.defineProperty(HTMLElement.prototype, 'contentEditable', {" +
        "            get: function(){ return _ce.get.call(this); }," +
        "            set: function(v){" +
        "              var vs = String(v).toLowerCase();" +
        "              if ((vs === 'true' || vs === 'plaintext-only') && !userGesture) { report('clipboard_read', 'contentEditable=' + vs + ' 被拦'); return; }" +
        "              _ce.set.call(this, v);" +
        "            }," +
        "            configurable: false });" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        // ============ Layer 12: queryCommandSupported ============
        "    try {" +
        "      var _qcs = document.queryCommandSupported;" +
        "      if (_qcs) { document.queryCommandSupported = function(cmd){" +
        "        var c = String(cmd || '').toLowerCase();" +
        "        if (c === 'paste' || c === 'copy' || c === 'cut') return false;" +
        "        return _qcs.call(document, cmd); }; }" +
        "      var _qce = document.queryCommandEnabled;" +
        "      if (_qce) { document.queryCommandEnabled = function(cmd){" +
        "        var c = String(cmd || '').toLowerCase();" +
        "        if (c === 'paste' || c === 'copy' || c === 'cut') return false;" +
        "        return _qce.call(document, cmd); }; }" +
        "    } catch(e){}" +

        // ============ Layer 13: window.open ============
        "    try { window.open = function(url){ report('jump', 'window.open 已拦: ' + url); return null; }; } catch(e){}" +

        // ============ Layer 14: 摄像头 / 麦克风 ============
        // 具体实现见文件末尾的 MEDIA_PART1~4（拦截 / 伪装 / 放行 三态）

        // ============ Layer 15: 返回劫持 ============
        "    if (F.h) {" +
        "      try {" +
        "        var _push = history.pushState, _repl = history.replaceState;" +
        "        var lastPop = 0, pushCount = 0, pushStart = 0;" +
        "        window.addEventListener('popstate', function(){ lastPop = Date.now(); }, true);" +
        "        function checkRate(){" +
        "          var n = Date.now();" +
        "          if (n - pushStart > 2000) { pushStart = n; pushCount = 0; }" +
        "          pushCount++;" +
        "          if (pushCount > 10) { report('history', 'pushState 频率过高'); return false; }" +
        "          return true;" +
        "        }" +
        "        history.pushState = function(){" +
        "          if (Date.now() - lastPop < 1000) { report('history', '返回时反弹 pushState'); return; }" +
        "          if (!checkRate()) return;" +
        "          try { return _push.apply(history, arguments); } catch(e){}" +
        "        };" +
        "        history.replaceState = function(){" +
        "          if (Date.now() - lastPop < 1000) { report('history', '返回时反弹 replaceState'); return; }" +
        "          if (!checkRate()) return;" +
        "          try { return _repl.apply(history, arguments); } catch(e){}" +
        "        };" +
        "      } catch(e){}" +
        "    }" +

        // ============ Layer 16: XSS ============
        "    if (F.xss) {" +
        "      try {" +
        "        var rules = __SB_XSS_RULES__;" +
        "        function matchRules(html) {" +
        "          try {" +
        "            var s = String(html || '');" +
        "            if (s.length === 0) return null;" +
        "            for (var ri = 0; ri < rules.length; ri++) {" +
        "              try {" +
        "                var r = rules[ri];" +
        "                var re = new RegExp(r.pattern, 'i');" +
        "                var m = re.exec(s);" +
        "                if (m) {" +
        "                  var hit = m[0];" +
        "                  if (hit.length > 120) hit = hit.substring(0, 120) + '...';" +
        "                  return { name: r.name, hit: hit };" +
        "                }" +
        "              } catch(e) {}" +
        "            }" +
        "          } catch(e) {}" +
        "          return null;" +
        "        }" +
        "        function checkHtml(html, tag) {" +
        "          var m = matchRules(html);" +
        "          if (m) {" +
        "            report('xss', tag + ' 命中规则[' + m.name + ']: ' + m.hit);" +
        "            return true;" +
        "          }" +
        "          return false;" +
        "        }" +
        "        try {" +
        "          var eDesc = Object.getOwnPropertyDescriptor(Element.prototype, 'innerHTML');" +
        "          if (eDesc && eDesc.set && eDesc.get) {" +
        "            var _is = eDesc.set, _ig = eDesc.get;" +
        "            Object.defineProperty(Element.prototype, 'innerHTML', {" +
        "              get: function(){ return _ig.call(this); }," +
        "              set: function(v){" +
        "                if (checkHtml(v, 'innerHTML') && F.strict) { return; }" +
        "                return _is.call(this, v);" +
        "              }," +
        "              configurable: false });" +
        "          }" +
        "        } catch(e){}" +
        "        try {" +
        "          var _iah = Element.prototype.insertAdjacentHTML;" +
        "          if (_iah) {" +
        "            Element.prototype.insertAdjacentHTML = function(pos, html){" +
        "              if (checkHtml(html, 'insertAdjacentHTML') && F.strict) { return; }" +
        "              return _iah.call(this, pos, html);" +
        "            };" +
        "          }" +
        "        } catch(e){}" +
        "        try {" +
        "          var _dw = document.write, _dwl = document.writeln;" +
        "          document.write = function(html){" +
        "            if (checkHtml(html, 'document.write') && F.strict) { return; }" +
        "            return _dw.apply(document, arguments);" +
        "          };" +
        "          document.writeln = function(html){" +
        "            if (checkHtml(html, 'document.writeln') && F.strict) { return; }" +
        "            return _dwl.apply(document, arguments);" +
        "          };" +
        "        } catch(e){}" +
        "        if (F.strict) {" +
        "          try {" +
        "            var _eval = window.eval;" +
        "            window.eval = function(s){" +
        "              try { if (matchRules(s)) { report('xss', 'eval 被拦'); return undefined; } } catch(e){}" +
        "              return _eval.apply(window, arguments);" +
        "            };" +
        "          } catch(e){}" +
        "          try {" +
        "            var _Fn = window.Function;" +
        "            window.Function = function(){" +
        "              try {" +
        "                for (var ai=0; ai<arguments.length; ai++) {" +
        "                  if (matchRules(String(arguments[ai]))) {" +
        "                    report('xss', 'Function 构造被拦');" +
        "                    return function(){};" +
        "                  }" +
        "                }" +
        "              } catch(e){}" +
        "              return _Fn.apply(window, arguments);" +
        "            };" +
        "          } catch(e){}" +
        "          try {" +
        "            var _st = window.setTimeout, _si = window.setInterval;" +
        "            window.setTimeout = function(fn, delay){" +
        "              if (typeof fn === 'string' && matchRules(fn)) {" +
        "                report('xss', 'setTimeout(string) 被拦');" +
        "                return 0;" +
        "              }" +
        "              return _st.apply(window, arguments);" +
        "            };" +
        "            window.setInterval = function(fn, delay){" +
        "              if (typeof fn === 'string' && matchRules(fn)) {" +
        "                report('xss', 'setInterval(string) 被拦');" +
        "                return 0;" +
        "              }" +
        "              return _si.apply(window, arguments);" +
        "            };" +
        "          } catch(e){}" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        // ============ Layer 17: PCDN 防护 ============

        // 17.1 WebRTC
        "    if (F.webrtc) {" +
        "      try {" +
        "        window.RTCPeerConnection = function(){" +
        "          report('pcdn', 'WebRTC 被拦');" +
        "          throw new Error('WebRTC disabled');" +
        "        };" +
        "        window.webkitRTCPeerConnection = window.RTCPeerConnection;" +
        "        window.mozRTCPeerConnection = window.RTCPeerConnection;" +
        "      } catch(e){}" +
        "      try {" +
        "        if (window.RTCDataChannel) {" +
        "          window.RTCDataChannel = function(){ report('pcdn', 'RTCDataChannel 被拦'); throw new Error('blocked'); };" +
        "        }" +
        "      } catch(e){}" +
        "      try {" +
        "        if (window.RTCSessionDescription) {" +
        "          window.RTCSessionDescription = function(){ throw new Error('blocked'); };" +
        "        }" +
        "        if (window.RTCIceCandidate) {" +
        "          window.RTCIceCandidate = function(){ throw new Error('blocked'); };" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        // 17.2 Service Worker
        "    if (F.sw) {" +
        "      try {" +
        "        if (navigator.serviceWorker) {" +
        "          try { Object.defineProperty(navigator.serviceWorker, 'register', {" +
        "            value: function(){ report('pcdn', 'Service Worker 注册被拦'); return hasPromise ? Promise.reject(new Error('blocked')) : null; }," +
        "            configurable: false }); } catch(e){}" +
        "          try { Object.defineProperty(navigator.serviceWorker, 'getRegistrations', {" +
        "            value: function(){ return hasPromise ? Promise.resolve([]) : []; }," +
        "            configurable: false }); } catch(e){}" +
        "        }" +
        "        if (window.ServiceWorkerContainer && ServiceWorkerContainer.prototype && ServiceWorkerContainer.prototype.register) {" +
        "          try { Object.defineProperty(ServiceWorkerContainer.prototype, 'register', {" +
        "            value: function(){ report('pcdn', 'SW.register 被拦'); return hasPromise ? Promise.reject(new Error('blocked')) : null; }," +
        "            configurable: false }); } catch(e){}" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        // 17.3 WebSocket（协议检查：只有 pWs / pWss 都关掉才拦）
        "    if (!F.pWs && !F.pWss) {" +
        "      try {" +
        "        window.WebSocket = function(){ report('pcdn', 'WebSocket 被拦（协议关闭）'); throw new Error('WebSocket disabled'); };" +
        "        window.WebSocket.CONNECTING = 0;" +
        "        window.WebSocket.OPEN = 1;" +
        "        window.WebSocket.CLOSING = 2;" +
        "        window.WebSocket.CLOSED = 3;" +
        "      } catch(e){}" +
        "    } else {" +
        "      try {" +
        "        var _WS = window.WebSocket;" +
        "        if (_WS) {" +
        "          window.WebSocket = function(url, protocols){" +
        "            var u = String(url || '').toLowerCase();" +
        "            if (u.indexOf('wss://') === 0 && !F.pWss) {" +
        "              report('pcdn', 'wss 协议被禁: ' + url);" +
        "              throw new Error('wss disabled');" +
        "            }" +
        "            if (u.indexOf('ws://') === 0 && !F.pWs) {" +
        "              report('pcdn', 'ws 协议被禁: ' + url);" +
        "              throw new Error('ws disabled');" +
        "            }" +
        "            if (u.indexOf('ws://') !== 0 && u.indexOf('wss://') !== 0) {" +
        "              report('pcdn', '非 ws/wss 被拦: ' + url);" +
        "              throw new Error('bad protocol');" +
        "            }" +
        "            return new _WS(url, protocols);" +
        "          };" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        // 17.4 WebTorrent（magnet 链接）
        "    if (F.wt) {" +
        "      try {" +
        "        document.addEventListener('click', function(e){" +
        "          try {" +
        "            var t = e.target;" +
        "            while (t && t.tagName !== 'A') t = t.parentNode;" +
        "            if (t && t.href) {" +
        "              var href = String(t.href);" +
        "              if (href.indexOf('magnet:') === 0) {" +
        "                e.preventDefault();" +
        "                e.stopImmediatePropagation();" +
        "                report('pcdn', 'magnet 链接被拦: ' + href.substring(0, 80));" +
        "              }" +
        "            }" +
        "          } catch(err){}" +
        "        }, true);" +
        "      } catch(e){}" +
        "    }" +

        // 17.5 sendBeacon
        "    if (F.sb) {" +
        "      try {" +
        "        if (navigator.sendBeacon) {" +
        "          Object.defineProperty(navigator, 'sendBeacon', {" +
        "            value: function(url, data){ report('pcdn', 'sendBeacon 被拦: ' + url); return false; }," +
        "            configurable: false });" +
        "        }" +
        "      } catch(e){}" +
        "    }" +

        "    window.__sbGuard = true;" +
        MEDIA_SCRIPT +
        "  } catch(e){}" +
        "})();";
}
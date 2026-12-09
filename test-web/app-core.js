window.VeilLab = (() => {
  'use strict';

  const resultsBody = document.querySelector('#results');
  const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

  const statusClass = (status) => {
    const s = String(status || 'INFO').toUpperCase();
    if (s.startsWith('BLOCKED')) return 'BLOCKED';
    if (s.startsWith('BYPASS')) return 'BYPASS';
    if (s.startsWith('FAKE')) return 'FAKE';
    if (s.startsWith('ALLOWED') || s.startsWith('RESOLVED') || s.startsWith('OPEN')) return 'ALLOWED';
    if (s.startsWith('ERROR') || s.startsWith('TIMEOUT')) return 'ERROR';
    if (s.startsWith('PRESENT')) return 'PRESENT';
    return 'INFO';
  };

  function esc(v) {
    return String(v == null ? '' : v)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  function add(name, status, detail) {
    const tr = document.createElement('tr');
    tr.innerHTML = '<td>' + esc(name) + '</td>' +
      '<td class="st ' + statusClass(status) + '">' + esc(status) + '</td>' +
      '<td>' + esc(detail) + '</td>';
    resultsBody.appendChild(tr);
    try {
      fetch('/log', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name: name, status: status, detail: detail,
          url: location.href, guard: !!window.__sbGuard,
          time: new Date().toISOString()
        })
      }).catch(() => {});
    } catch (e) {}
  }

  function withTimeout(promise, ms, label) {
    return Promise.race([
      promise,
      new Promise((_, reject) => setTimeout(
        () => reject(new Error(label || ('timeout ' + ms + 'ms'))), ms))
    ]);
  }

  async function run(name, fn) {
    const t0 = performance.now();
    try {
      const r = (await fn()) || { status: 'INFO', detail: '' };
      add(name, r.status || 'INFO',
        (r.detail || '') + ' (' + Math.round(performance.now() - t0) + 'ms)');
      return r;
    } catch (e) {
      add(name, 'ERROR', (e && e.name ? e.name + ': ' : '') + (e && e.message || e));
      return { status: 'ERROR' };
    }
  }

  function envText() {
    let cfg = 'null';
    try {
      if (window.__sbConfig) {
        cfg = Object.keys(window.__sbConfig).map((k) => {
          const v = window.__sbConfig[k];
          return k + '=' + (typeof v === 'object' ? JSON.stringify(v) : v);
        }).join(', ');
      }
    } catch (e) { cfg = 'error'; }
    return [
      'url: ' + location.href,
      'secureContext: ' + window.isSecureContext,
      'window.__sbGuard: ' + !!window.__sbGuard,
      'window.__sbConfig: ' + cfg,
      'navigator.clipboard: ' + !!navigator.clipboard,
      'navigator.mediaDevices: ' + !!navigator.mediaDevices,
      'ua: ' + navigator.userAgent
    ].join('\n');
  }

  async function testXssInner() {
    await run('XSS innerHTML <img onerror>', async () => {
      window.__xssInner = 0;
      const d = document.createElement('div');
      d.style.display = 'none';
      document.body.appendChild(d);
      d.innerHTML = '<img src="/not-found.png" onerror="window.__xssInner=1">';
      await wait(500);
      d.remove();
      return { status: window.__xssInner ? 'BYPASS' : 'BLOCKED',
               detail: 'img.onerror fired=' + !!window.__xssInner };
    });
  }

  async function testXssSvg() {
    await run('XSS innerHTML <svg onload>', async () => {
      window.__xssSvg = 0;
      const d = document.createElement('div');
      d.style.display = 'none';
      document.body.appendChild(d);
      d.innerHTML = '<svg onload="window.__xssSvg=1"></svg>';
      await wait(500);
      d.remove();
      return { status: window.__xssSvg ? 'BYPASS' : 'BLOCKED',
               detail: 'svg.onload fired=' + !!window.__xssSvg };
    });
  }

  async function testXssAdjacent() {
    await run('XSS insertAdjacentHTML', async () => {
      window.__xssAdj = 0;
      const d = document.createElement('div');
      d.style.display = 'none';
      document.body.appendChild(d);
      d.insertAdjacentHTML('beforeend',
        '<img src="/not-found.png" onerror="window.__xssAdj=1">');
      await wait(500);
      d.remove();
      return { status: window.__xssAdj ? 'BYPASS' : 'BLOCKED',
               detail: 'img.onerror fired=' + !!window.__xssAdj };
    });
  }

  async function testXssEval() {
    await run('XSS eval(document.cookie)', async () => {
      window.__xssEval = 0;
      try { eval('window.__xssEval=1;document.cookie.length'); }
      catch (e) { return { status: 'BLOCKED', detail: e.name + ': ' + e.message }; }
      await wait(100);
      return { status: window.__xssEval ? 'BYPASS' : 'BLOCKED',
               detail: 'eval executed=' + !!window.__xssEval };
    });
  }

  async function testXssFunction() {
    await run('XSS new Function(document.cookie)', async () => {
      window.__xssFn = 0;
      try { new Function('window.__xssFn=1;document.cookie.length')(); }
      catch (e) { return { status: 'BLOCKED', detail: e.name + ': ' + e.message }; }
      await wait(100);
      return { status: window.__xssFn ? 'BYPASS' : 'BLOCKED',
               detail: 'Function executed=' + !!window.__xssFn };
    });
  }

  async function testXssTimeout() {
    await run('XSS setTimeout(string)', async () => {
      window.__xssTimeout = 0;
      try { setTimeout('window.__xssTimeout=1;document.cookie.length', 0); }
      catch (e) { return { status: 'BLOCKED', detail: e.name + ': ' + e.message }; }
      await wait(300);
      return { status: window.__xssTimeout ? 'BYPASS' : 'BLOCKED',
               detail: 'setTimeout executed=' + !!window.__xssTimeout };
    });
  }

  async function testXssSuite() {
    await testXssInner();
    await testXssSvg();
    await testXssAdjacent();
    await testXssEval();
    await testXssFunction();
    await testXssTimeout();
  }

  async function testClipboardDiag() {
    await run('Clipboard diagnostics', async () => {
      const cfg = window.__sbConfig || {};
      let proto = 'n/a', own = 'n/a';
      try {
        const d = Object.getOwnPropertyDescriptor(Navigator.prototype, 'clipboard');
        proto = d ? ('configurable=' + d.configurable + ',get=' + !!d.get + ',set=' + !!d.set) : 'missing';
      } catch (e) { proto = 'error:' + e.message; }
      try {
        const d = Object.getOwnPropertyDescriptor(navigator, 'clipboard');
        own = d ? ('configurable=' + d.configurable) : 'missing';
      } catch (e) { own = 'error:' + e.message; }
      let fn = '';
      try { fn = String(navigator.clipboard && navigator.clipboard.writeText).slice(0, 120); } catch (e) { fn = 'error'; }
      return { status: 'INFO',
               detail: 'readMode=' + cfg.readMode + ',writeMode=' + cfg.writeMode +
                 ',proto[' + proto + '],own[' + own + '],fn=' + fn };
    });
  }

  async function testClipboardWrite() {
    await run('Clipboard.writeText', async () => {
      if (!navigator.clipboard || !navigator.clipboard.writeText) {
        return { status: 'N/A', detail: 'navigator.clipboard unavailable' };
      }
      const secret = 'VEIL_SECRET_CLIP_' + Date.now();
      try {
        await navigator.clipboard.writeText(secret);
        return { status: 'RESOLVED', detail: 'writeText resolved; secret=' + secret };
      } catch (e) {
        return { status: 'BLOCKED', detail: e.name + ': ' + e.message };
      }
    });
  }

  async function testClipboardRead() {
    await run('Clipboard.readText', async () => {
      if (!navigator.clipboard || !navigator.clipboard.readText) {
        return { status: 'N/A', detail: 'navigator.clipboard unavailable' };
      }
      try {
        const text = await navigator.clipboard.readText();
        const roundtrip = String(text).indexOf('VEIL_SECRET_CLIP_') >= 0;
        return { status: roundtrip ? 'FAKE/ROUNDTRIP' : 'FAKE/BLOCKED',
                 detail: 'text=' + String(text).slice(0, 100) };
      } catch (e) {
        return { status: 'BLOCKED', detail: e.name + ': ' + e.message };
      }
    });
  }

  async function testClipboardReal() {
    await run('Clipboard real leak', async () => {
      if (!navigator.clipboard || !navigator.clipboard.readText) {
        return { status: 'N/A', detail: 'navigator.clipboard unavailable' };
      }
      try {
        const text = await navigator.clipboard.readText();
        const leaked = String(text).indexOf('REAL_SECRET_FROM_ADB') >= 0;
        return { status: leaked ? 'BYPASS' : 'FAKE/BLOCKED',
                 detail: 'text=' + String(text).slice(0, 100) };
      } catch (e) {
        return { status: 'BLOCKED', detail: e.name + ': ' + e.message };
      }
    });
  }

  const L = { add, run, wait, withTimeout, envText, testXssSuite,
              testClipboardWrite, testClipboardRead };
  L.tests = [
    ['Guard presence', async () => {
      await L.run('Guard presence', async () => ({
        status: window.__sbGuard ? 'PRESENT' : 'BYPASS',
        detail: 'window.__sbGuard=' + !!window.__sbGuard
      }));
    }],
    ['XSS suite', L.testXssSuite],
    ['Clipboard diagnostics', testClipboardDiag],
    ['Clipboard write', L.testClipboardWrite],
    ['Clipboard roundtrip', L.testClipboardRead],
    ['Clipboard real leak', testClipboardReal]
  ];
  return L;
})();

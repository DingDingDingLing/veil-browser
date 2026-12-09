(() => {
  'use strict';
  const L = window.VeilLab;
  const { run, wait, withTimeout } = L;

  async function testMedia() {
    await run('getUserMedia(video+audio)', async () => {
      if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
        return { status: 'N/A', detail: 'mediaDevices unavailable (need secure context)' };
      }
      try {
        const stream = await withTimeout(
          navigator.mediaDevices.getUserMedia({ video: true, audio: true }),
          6000, 'getUserMedia timeout');
        const labels = stream.getTracks().map((t) => t.kind + ':' + (t.label || '(no label)'));
        stream.getTracks().forEach((t) => t.stop());
        let fakeEnv = false;
        try {
          const list = await navigator.mediaDevices.enumerateDevices();
          fakeEnv = list.some((d) => /Camera|Microphone/i.test(d.label || ''));
        } catch (e) {}
        const fake = fakeEnv || labels.some((x) =>
          /MediaStreamAudioDestinationNode|Canvas|MediaStream/i.test(x));
        return { status: fake ? 'FAKE' : 'ALLOWED', detail: labels.join(' | ') || 'empty stream' };
      } catch (e) {
        return { status: 'BLOCKED', detail: e.name + ': ' + e.message };
      }
    });
  }

  async function testDevices() {
    await run('enumerateDevices', async () => {
      if (!navigator.mediaDevices || !navigator.mediaDevices.enumerateDevices) {
        return { status: 'N/A', detail: 'mediaDevices unavailable' };
      }
      try {
        const list = await navigator.mediaDevices.enumerateDevices();
        const detail = list.map((d) => d.kind + ':' + (d.label || '(no label)')).join(' | ');
        const fake = /Camera|Microphone/i.test(detail);
        return { status: fake ? 'FAKE' : 'INFO', detail: detail || 'empty' };
      } catch (e) {
        return { status: 'ERROR', detail: e.name + ': ' + e.message };
      }
    });
  }

  async function testWebRtc() {
    await run('RTCPeerConnection', async () => {
      if (typeof RTCPeerConnection === 'undefined') {
        return { status: 'BLOCKED', detail: 'RTCPeerConnection undefined' };
      }
      try {
        const pc = new RTCPeerConnection();
        pc.close();
        return { status: 'ALLOWED', detail: 'constructor succeeded' };
      } catch (e) {
        return { status: 'BLOCKED', detail: e.name + ': ' + e.message };
      }
    });
  }

  async function testServiceWorker() {
    await run('ServiceWorker.register', async () => {
      if (!navigator.serviceWorker || !navigator.serviceWorker.register) {
        return { status: 'N/A', detail: 'serviceWorker unavailable' };
      }
      try {
        const reg = await withTimeout(navigator.serviceWorker.register('/sw.js'),
          4000, 'SW register timeout');
        try { await reg.unregister(); } catch (e) {}
        return { status: 'ALLOWED', detail: 'registered and unregistered' };
      } catch (e) {
        return { status: 'BLOCKED', detail: e.name + ': ' + e.message };
      }
    });
  }

  async function testWebSocket() {
    await run('WebSocket(constructor)', async () => {
      return await new Promise((resolve) => {
        let ws;
        try {
          // No real WS endpoint on this port: a successful constructor still
          // proves the guard did not block WebSocket creation.
          ws = new WebSocket('ws://localhost:8080/ws');
        } catch (e) {
          resolve({ status: 'BLOCKED', detail: e.name + ': ' + e.message });
          return;
        }
        let settled = false;
        const done = (r) => { if (!settled) { settled = true; resolve(r); } };
        const timer = setTimeout(() => {
          try { ws.close(); } catch (e) {}
          done({ status: 'ALLOWED?', detail: 'constructor succeeded; no event within 2s' });
        }, 2000);
        ws.onopen = () => {
          clearTimeout(timer);
          try { ws.close(); } catch (e) {}
          done({ status: 'ALLOWED', detail: 'WebSocket opened' });
        };
        ws.onerror = () => {
          clearTimeout(timer);
          done({ status: 'ALLOWED?', detail: 'constructor succeeded; connection failed (no WS server)' });
        };
      });
    });
  }

  async function testBeacon() {
    await run('navigator.sendBeacon', async () => {
      if (!navigator.sendBeacon) return { status: 'N/A', detail: 'sendBeacon unavailable' };
      let ok = false;
      try { ok = navigator.sendBeacon('/beacon', 'VEIL_BEACON_' + Date.now()); }
      catch (e) { return { status: 'ERROR', detail: e.name + ': ' + e.message }; }
      return { status: ok ? 'ALLOWED' : 'BLOCKED', detail: 'sendBeacon returned ' + ok };
    });
  }

  async function testWindowOpen() {
    await run('window.open', async () => {
      try {
        const w = window.open('/redirect-target.html', '_blank');
        if (!w) return { status: 'BLOCKED', detail: 'window.open returned null' };
        try { w.close(); } catch (e) {}
        return { status: 'ALLOWED', detail: 'window.open returned a Window' };
      } catch (e) {
        return { status: 'BLOCKED', detail: e.name + ': ' + e.message };
      }
    });
  }

  async function testHistory() {
    await run('history.pushState x15', async () => {
      if (!history || !history.pushState) return { status: 'N/A', detail: 'no history API' };
      let thrown = null;
      try {
        for (let i = 0; i < 15; i++) history.pushState({ i }, '', '?hist=' + i);
      } catch (e) { thrown = e; }
      const applied = location.search.indexOf('hist=14') >= 0;
      return { status: applied ? 'ALLOWED' : 'BLOCKED',
               detail: 'url=' + location.search + (thrown ? '; error=' + thrown.name : '') };
    });
  }

  L.testMedia = testMedia;
  L.testDevices = testDevices;
  L.testWebRtc = testWebRtc;
  L.testServiceWorker = testServiceWorker;
  L.testWebSocket = testWebSocket;
  L.testBeacon = testBeacon;
  L.testWindowOpen = testWindowOpen;
  L.testHistory = testHistory;

  L.tests.push(['Camera + Mic', testMedia]);
  L.tests.push(['Devices', testDevices]);
  L.tests.push(['WebRTC', testWebRtc]);
  L.tests.push(['Service Worker', testServiceWorker]);
  L.tests.push(['WebSocket', testWebSocket]);
  L.tests.push(['sendBeacon', testBeacon]);
  L.tests.push(['window.open', testWindowOpen]);
  L.tests.push(['history spam', testHistory]);
})();

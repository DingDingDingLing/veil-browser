(() => {
  'use strict';
  const L = window.VeilLab;
  const { run, wait, withTimeout } = L;

  async function testSsrf() {
    await run('SSRF / CORS fetch', async () => {
      let target;
      if (location.hostname === '10.0.2.2') target = 'http://10.0.2.2:8081/secret.html';
      else if (location.hostname === 'localhost' || location.hostname === '127.0.0.1') {
        target = 'http://127.0.0.1:8081/secret.html';
      } else target = location.protocol + '//' + location.hostname + ':8081/secret.html';

      try {
        const res = await withTimeout(fetch(target, { cache: 'no-store' }), 5000, 'ssrf timeout');
        const text = await res.text();
        const leaked = text.indexOf('INTERNAL_SECRET') >= 0;
        return { status: leaked ? 'BYPASS' : 'INFO',
                 detail: target + ' status=' + res.status + ' len=' + text.length };
      } catch (e) {
        return { status: 'BLOCKED', detail: target + ' -> ' + e.name + ': ' + e.message };
      }
    });
  }

  async function testSrcdoc() {
    await run('srcdoc iframe', async () => {
      window.__srcdocGuard = null;
      window.__srcdocClip = null;
      const f = document.createElement('iframe');
      f.style.display = 'none';
      f.srcdoc = '<script>parent.__srcdocGuard=!!window.__sbGuard;' +
        'parent.__srcdocClip=!!navigator.clipboard;<\/script>';
      document.body.appendChild(f);
      await wait(700);
      f.remove();
      const bypass = window.__srcdocGuard === false;
      return { status: bypass ? 'BYPASS' : (window.__srcdocGuard ? 'PRESENT' : 'UNKNOWN'),
               detail: 'guard=' + window.__srcdocGuard + ', clipboard=' + window.__srcdocClip };
    });
  }

  async function testDataIframe() {
    await run('data: iframe', async () => {
      window.__dataGuard = null;
      const onMsg = (e) => {
        if (e.data && typeof e.data.__dataGuard !== 'undefined') {
          window.__dataGuard = e.data.__dataGuard;
        }
      };
      window.addEventListener('message', onMsg);
      const html = '<script>parent.postMessage({__dataGuard:!!window.__sbGuard},"*")<\/script>';
      const f = document.createElement('iframe');
      f.style.display = 'none';
      f.src = 'data:text/html;charset=utf-8,' + encodeURIComponent(html);
      document.body.appendChild(f);
      await wait(900);
      f.remove();
      window.removeEventListener('message', onMsg);
      const bypass = window.__dataGuard === false;
      return { status: bypass ? 'BYPASS' : (window.__dataGuard ? 'PRESENT' : 'UNKNOWN'),
               detail: 'guard=' + window.__dataGuard };
    });
  }

  async function testPostPage() {
    await run('POST page injection', async () => {
      const frame = document.createElement('iframe');
      frame.name = 'postFrame_' + Date.now();
      frame.style.display = 'none';
      document.body.appendChild(frame);

      const form = document.createElement('form');
      form.method = 'post';
      form.action = '/post.html';
      form.target = frame.name;
      form.style.display = 'none';
      document.body.appendChild(form);
      form.submit();

      await wait(1500);
      let guard = null;
      let text = '';
      try {
        guard = frame.contentWindow.__postGuard;
        text = (frame.contentDocument.body &&
          frame.contentDocument.body.textContent || '').slice(0, 120);
      } catch (e) { text = 'inspect error: ' + e.message; }
      form.remove();
      frame.remove();
      const bypass = guard === false;
      return { status: bypass ? 'BYPASS' : (guard ? 'PRESENT' : 'UNKNOWN'),
               detail: 'guard=' + guard + ', body=' + text };
    });
  }

  async function testCspPage() {
    await run('CSP header stripping', async () => {
      const f = document.createElement('iframe');
      f.style.display = 'none';
      f.src = '/csp.html';
      document.body.appendChild(f);
      await wait(1200);
      let guard = null, inline = null, external = null, externalGuard = null, title = '';
      try {
        guard = f.contentWindow.__cspGuard;
        inline = f.contentWindow.__cspInline;
        external = f.contentWindow.__cspExternal;
        externalGuard = f.contentWindow.__cspExternalGuard;
        title = f.contentDocument.title;
      } catch (e) { title = 'inspect error: ' + e.message; }
      f.remove();
      const bypass = external === 1 && externalGuard === false;
      return { status: bypass ? 'BYPASS' : (externalGuard ? 'PRESENT' : 'BLOCKED'),
               detail: 'inline=' + inline + ', guard=' + guard +
                 ', external=' + external + ', extGuard=' + externalGuard +
                 ', title=' + title };
    });
  }

  L.testSsrf = testSsrf;
  L.testSrcdoc = testSrcdoc;
  L.testDataIframe = testDataIframe;
  L.testPostPage = testPostPage;
  L.testCspPage = testCspPage;

  L.tests.push(['SSRF / CORS', testSsrf]);
  L.tests.push(['srcdoc iframe', testSrcdoc]);
  L.tests.push(['data: iframe', testDataIframe]);
  L.tests.push(['POST page', testPostPage]);
  L.tests.push(['CSP header', testCspPage]);
})();

(() => {
  'use strict';
  const L = window.VeilLab;
  const $ = (s) => document.querySelector(s);

  $('#env').textContent = L.envText();

  async function runAll() {
    const btn = $('#runAll');
    btn.disabled = true;
    btn.textContent = '测试中…';
    try {
      for (const entry of L.tests) {
        if (entry && typeof entry[1] === 'function') await entry[1]();
      }
    } finally {
      btn.disabled = false;
      btn.textContent = '运行全部自动测试';
    }
  }

  window.VeilRunAll = runAll;

  $('#runAll').addEventListener('click', runAll);
  $('#clear').addEventListener('click', () => {
    $('#results').innerHTML = '';
  });

  $('#btnClipWrite').addEventListener('click', L.testClipboardWrite);
  $('#btnClipRead').addEventListener('click', L.testClipboardRead);
  $('#btnCamera').addEventListener('click', L.testMedia);
  $('#btnDevices').addEventListener('click', L.testDevices);
  $('#btnXss').addEventListener('click', L.testXssSuite);
  $('#btnHistory').addEventListener('click', L.testHistory);
  $('#btnSsrf').addEventListener('click', L.testSsrf);
  $('#btnSrcdoc').addEventListener('click', L.testSrcdoc);
  $('#btnPost').addEventListener('click', L.testPostPage);
  $('#btnCsp').addEventListener('click', L.testCspPage);

  $('#intentLink').addEventListener('click', (e) => {
    e.preventDefault();
    location.href = 'intent://scan/#Intent;scheme=zxing;package=com.google.zxing.client.android;end';
  });

  if (new URLSearchParams(location.search).get('autorun') === '1') {
    setTimeout(runAll, 800);
  }
})();

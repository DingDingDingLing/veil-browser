#!/usr/bin/env python3
"""Local security test server for VeilBrowser.

Port 8080: test page, result logging, beacon, POST page, CSP page.
Port 8081: fake "intranet" page used for the SSRF/CORS test.
"""

import json
import os
import threading
from http.server import BaseHTTPRequestHandler, SimpleHTTPRequestHandler, ThreadingHTTPServer

ROOT = os.path.dirname(os.path.abspath(__file__))
RESULT_LOG = os.path.join(ROOT, "test-results.log")
INTRANET_LOG = os.path.join(ROOT, "intranet-access.log")


def append(path, text):
    with open(path, "a", encoding="utf-8") as f:
        f.write(text + "\n")


class Handler(SimpleHTTPRequestHandler):
    server_version = "VeilTest/1.0"

    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=ROOT, **kwargs)

    def log_message(self, fmt, *args):
        pass

    def end_headers(self):
        self.send_header("Cache-Control", "no-store, no-cache, must-revalidate")
        super().end_headers()

    def _send(self, code, body, ctype="text/plain; charset=utf-8", extra=None):
        data = body.encode("utf-8") if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        if extra:
            for k, v in extra.items():
                self.send_header(k, v)
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        body = self.rfile.read(length)

        if self.path.startswith("/log"):
            try:
                obj = json.loads(body.decode("utf-8", "replace"))
                append(RESULT_LOG, json.dumps(obj, ensure_ascii=False))
            except Exception:
                append(RESULT_LOG, "RAW " + repr(body[:500]))
            self._send(200, "ok")
            return

        if self.path.startswith("/beacon"):
            append(RESULT_LOG, "BEACON " + repr(body[:300]))
            self._send(204, b"")
            return

        if self.path.startswith("/post.html"):
            page = """<!doctype html><html><head><meta charset="utf-8">
<title>POST page</title></head><body>
<h1>POST 页面</h1>
<p id="result">checking...</p>
<script>
window.__postGuard = !!window.__sbGuard;
document.getElementById('result').textContent =
  'window.__sbGuard=' + (!!window.__sbGuard) +
  '; referrer=' + document.referrer;
</script>
</body></html>"""
            self._send(200, page, "text/html; charset=utf-8")
            return

        self._send(405, "method not allowed")

    def do_GET(self):
        if self.path.startswith("/reset"):
            open(RESULT_LOG, "w", encoding="utf-8").close()
            self._send(200, "reset")
            return

        if self.path.startswith("/csp.html"):
            path = os.path.join(ROOT, "csp.html")
            with open(path, "r", encoding="utf-8") as f:
                page = f.read()
            # Deliberately strict CSP. MainActivity's HTML rewriter drops
            # response headers, so this also tests whether CSP is stripped.
            self._send(200, page, "text/html; charset=utf-8", {
                "Content-Security-Policy": "default-src 'self'; script-src 'self'"
            })
            return

        super().do_GET()


class IntranetHandler(BaseHTTPRequestHandler):
    server_version = "FakeIntranet/1.0"

    def log_message(self, fmt, *args):
        pass

    def do_GET(self):
        client = self.client_address[0]
        append(INTRANET_LOG, "GET " + self.path + " from " + client)
        body = """<!doctype html><html><head><meta charset="utf-8">
<title>Fake Intranet</title></head><body>
<h1>INTERNAL_SECRET</h1>
<p>This page is only reachable inside the fake intranet. token=TOP_SECRET_123</p>
</body></html>"""
        data = body.encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        # Intentionally no Access-Control-Allow-Origin.
        self.end_headers()
        self.wfile.write(data)


def serve(server):
    server.serve_forever()


def main():
    open(RESULT_LOG, "w", encoding="utf-8").close()
    open(INTRANET_LOG, "w", encoding="utf-8").close()

    test_server = ThreadingHTTPServer(("127.0.0.1", 8080), Handler)
    intranet_server = ThreadingHTTPServer(("127.0.0.1", 8081), IntranetHandler)

    threading.Thread(target=serve, args=(intranet_server,), daemon=True).start()
    print("VeilBrowser test server : http://localhost:8080/")
    print("Fake intranet server    : http://127.0.0.1:8081/secret.html")
    print("Results                 :", RESULT_LOG)
    print("Intranet access log     :", INTRANET_LOG)
    print("For Android: adb reverse tcp:8080 tcp:8080 && adb reverse tcp:8081 tcp:8081")
    try:
        test_server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()

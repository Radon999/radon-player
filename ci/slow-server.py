#!/usr/bin/env python3
"""A file served slowly, as a phone's internet would bring it, and cut off once on the way (ci/phone-update.sh).
slow-server.py FILE PORT SECONDS CUT_AT(0 to 1): goes on from where it was when asked to (Range), as GitHub does."""
import os, sys, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
F, PORT, SECS, CUT = sys.argv[1], int(sys.argv[2]), float(sys.argv[3]), float(sys.argv[4])
size = os.path.getsize(F); left = {}
class H(BaseHTTPRequestHandler):
    def do_GET(self):
        r = self.headers.get("Range"); start = int(r.split("=")[1].split("-")[0]) if r else 0
        print(self.path, "from", start, flush=True)
        self.send_response(206 if r else 200); self.send_header("ETag", '"radon"'); self.send_header("Content-Length", str(size - start))
        if r: self.send_header("Content-Range", f"bytes {start}-{size-1}/{size}")
        self.end_headers()
        with open(F, "rb") as f:
            f.seek(start); step = max(1, int(size / SECS / 10)); at = start
            while at < size:
                b = f.read(step)
                if not b: break
                self.wfile.write(b); at += len(b); time.sleep(0.1)
                if start == 0 and CUT and at > size * CUT: print("cut at", at, flush=True); self.connection.close(); return
    def log_message(self, *a): pass
ThreadingHTTPServer(("0.0.0.0", PORT), H).serve_forever()

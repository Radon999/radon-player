"""A stand-in for the Discord app (Linux): answers on its socket as Discord does and writes down what it is shown.
   python3 fake-discord.py <folder of the socket> <file to write to>"""
import json, os, socket, struct, sys, threading, time

path = sys.argv[1].rstrip("/") + "/discord-ipc-0"
log = open(sys.argv[2], "a", buffering=1, encoding="utf-8")
if os.path.exists(path):
    os.unlink(path)
server = socket.socket(socket.AF_UNIX)
server.bind(path)
server.listen(5)
start = time.time()


def read(c, n):
    out = b""
    while len(out) < n:
        got = c.recv(n - len(out))
        if not got:
            raise EOFError
        out += got
    return out


def serve(c):
    try:
        while True:
            op, n = struct.unpack("<II", read(c, 8))
            said = json.loads(read(c, n))
            shown = (said.get("args") or {}).get("activity")
            log.write("%.0f s: %s\n" % (time.time() - start, "connected" if op == 0 else (shown or {}).get("details", "nothing")))
            answer = {"cmd": "DISPATCH", "evt": "READY", "data": {"v": 1}} if op == 0 else \
                {"cmd": said.get("cmd"), "evt": None, "nonce": said.get("nonce"), "data": shown or {}}
            body = json.dumps(answer).encode()
            c.sendall(struct.pack("<II", 1, len(body)) + body)
    except (EOFError, OSError):
        pass


while True:
    c, _ = server.accept()
    threading.Thread(target=serve, args=(c,), daemon=True).start()

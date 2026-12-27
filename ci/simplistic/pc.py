# Simplistic mode on Windows, for the website: the published app on a real Windows desktop with a picture behind it, each
# cover's song put on in turn and Now playing pictured, first with the window solid, then again see-through (the same
# covers, the same place). pc.py EXE SONGS OUT SEE-PERCENT
import sys, os, json, time, socket, subprocess, ctypes, shutil
from ctypes import wintypes as W
from PIL import Image, ImageGrab
exe, songs, out, see = sys.argv[1], os.path.abspath(sys.argv[2]), sys.argv[3], float(sys.argv[4]); os.makedirs(out, exist_ok=True)
log = open(os.path.join(out, 'result-pc.txt'), 'w', encoding='utf-8')
def say(*a): s = 'SIMPLISTIC PC: ' + ' '.join(map(str, a)); print(s, flush=True); log.write(s + '\n'); log.flush()
u = ctypes.windll.user32; u.SetProcessDPIAware(); dwm = ctypes.windll.dwmapi
data = os.path.join(os.environ['APPDATA'], 'Radon Player'); os.makedirs(data, exist_ok=True)
mpv = os.path.join(os.environ['APPDATA'], 'mpv'); os.makedirs(mpv, exist_ok=True)
open(os.path.join(mpv, 'mpv.conf'), 'w').write('ao=null\n')   # (this PC has no sound card)
os.environ['MPV_HOME'] = mpv
# The desktop picture: this PC shows none of its own, so a plain window the size of the screen holds it, under the app
open('wall.py', 'w').write('''import sys, tkinter as tk
r = tk.Tk(); r.title("RadonWall"); r.overrideredirect(True); r.geometry("1920x1080+0+0")
i = tk.PhotoImage(file=sys.argv[1]); tk.Label(r, image=i, bd=0, highlightthickness=0).pack(); r.lower(); r.mainloop()''')
wall = subprocess.Popen([sys.executable, 'wall.py', os.path.join(songs, 'wall.png')])
def wall_down():
    h = u.FindWindowW(None, 'RadonWall')
    if h: u.SetWindowPos(W.HWND(h), W.HWND(1), 0, 0, 0, 0, 0x13)
    return h
def windows(title):
    got = []; P = ctypes.WINFUNCTYPE(W.BOOL, W.HWND, W.LPARAM)
    def f(h, _):
        b = ctypes.create_unicode_buffer(200); u.GetWindowTextW(h, b, 200)
        if u.IsWindowVisible(h) and (b.value == title if title else b.value): got.append((h, b.value))
        return True
    u.EnumWindows(P(f), 0); return got
def hide_others():
    for h, t in windows(None):
        c = ctypes.create_unicode_buffer(99); u.GetClassNameW(h, c, 99)
        if t not in ('Radon Player', 'RadonWall') and c.value not in ('Progman', 'WorkerW', 'Shell_TrayWnd'): u.ShowWindow(h, 0)
    pm = u.FindWindowW('Progman', None); dv = u.FindWindowExW(pm, None, 'SHELLDLL_DefView', None)
    if dv: u.ShowWindow(dv, 0)   # (the desktop's icons)
PORT = int(os.environ.get('RADON_PORT', '8896'))
def tell(*args):
    key = open(KEYF).read().strip()
    with socket.create_connection(('127.0.0.1', PORT), 5) as s:
        s.settimeout(6); s.sendall(('\n'.join([key, *args]) + '\n\n').encode()); b = b''
        while not b.endswith(b'ok\n'):
            d = s.recv(4096)
            if not d: break
            b += d
        return b.decode('utf-8', 'replace')[:-3].strip()
KEYF = os.path.join(data, os.environ.get('RADON_KEYFILE', 'instance.key'))
X, Y0, WW, HH = 240, 65, 1440, 900
def frame(h):
    r = W.RECT(); dwm.DwmGetWindowAttribute(W.HWND(h), 9, ctypes.byref(r), ctypes.sizeof(r)); q = W.RECT(); u.GetWindowRect(h, ctypes.byref(q)); return (r.left, r.top, r.right, r.bottom), (q.left, q.top, q.right, q.bottom)
def place():
    h = windows('Radon Player')[0][0]
    for _ in range(3):
        f, q = frame(h); u.SetWindowPos(W.HWND(h), None, X - (f[0] - q[0]), Y0 - (f[1] - q[1]), WW + (f[0] - q[0]) + (q[2] - f[2]), HH + (f[1] - q[1]) + (q[3] - f[3]), 0x14); time.sleep(.6)
    wall_down(); u.SetForegroundWindow(h); u.SetCursorPos(1919, 540); return frame(h)
def grab(name, whole=False):
    im = ImageGrab.grab(include_layered_windows=True).convert('RGB')
    if not whole: im = im.crop((160, 15, 1760, 1015)).resize((1280, 800), Image.LANCZOS)
    im.save(os.path.join(out, name + '.jpg'), quality=86)
rows = [l.rstrip('\n').split('\t') for l in open(os.path.join(songs, 'list.tsv'), encoding='utf-8')]
ver = os.environ.get('RADON_VERSION', '')
for part, through in (('off', False), ('on', True)):
    json.dump({'simplistic': True, 'pc_simplistic_see': through, 'pc_simplistic_see_amount': see, 'tidal_notice_never': True, 'whats_new_seen': ver,
               'tray_hint_shown': True}, open(os.path.join(data, 'radon-2.json'), 'w'))
    p = subprocess.Popen([exe]); t = time.time()
    while time.time() - t < 90 and not windows('Radon Player'): time.sleep(1)
    time.sleep(12); hide_others(); say(part, 'window up after', round(time.time() - t), 's; screen', ImageGrab.grab().size)
    try: first = place()
    except Exception as e: say('no window:', e, windows(None)); grab('w-start-' + part, True); p.kill(); continue
    say(part, 'window at', first, 'picture behind:', wall_down()); tell(os.path.join(songs, rows[0][0] + '.flac')); time.sleep(4); tell('show', 'now'); time.sleep(3); place(); grab('w-start-' + part, True)
    n = 0
    for num, name, cols in rows:
        for tried in range(3):
            tell(os.path.join(songs, num + '.flac')); ok = False
            for _ in range(24):
                time.sleep(.25); st = tell('status')
                if name in st and '(0:0' in st and '(0:00' not in st: ok = True; break
            if ok: break
        tell('pause'); time.sleep(1.4)
        if not ok: say(part, num, name, 'not shown:', st[:150]); 
        if num == rows[0][0]: say(part, 'the app says:', tell('status').split('\n')[0])
        grab('w-%s-%s' % (part, num)); n += 1
    say(part, n, 'pictures'); tell('quit'); time.sleep(4)
    if p.poll() is None: p.kill()
    time.sleep(3)
wall.kill(); log.close()

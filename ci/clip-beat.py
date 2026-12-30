#!/usr/bin/env python3
"""Reads a lyrics card's video whose song is a kick every half second (from 0.5 s): are its pictures even, and do the bars at its foot
jump as the kick is heard? What a player shows and plays is what counts, so the video is decoded and its own times are used."""
import subprocess as sp, sys
v = sys.argv[1]; W, H = 36, 64
run = lambda *a: sp.run(a, stdin=sp.DEVNULL, stdout=sp.PIPE, stderr=sp.DEVNULL).stdout
times = sorted(float(x.strip(",")) for x in run("ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "packet=pts_time", "-of", "csv=p=0", v).decode().split())
pics = run("ffmpeg", "-v", "error", "-i", v, "-fps_mode", "passthrough", "-vf", f"scale={W}:{H}", "-pix_fmt", "gray", "-f", "rawvideo", "-")
n = min(len(pics) // (W * H), len(times)); gaps = sorted(b - a for a, b in zip(times[1:], times[2:]))
print(f"{n} pictures over {times[-1]:.2f} s; between two: {gaps[0]*1000:.1f} to {gaps[-1]*1000:.1f} ms")
foot = [sum(pics[(i * H + H * 3 // 4) * W:(i + 1) * H * W]) for i in range(n)]
R = 8000; raw = run("ffmpeg", "-v", "error", "-i", v, "-map", "0:a", "-ac", "1", "-ar", str(R), "-f", "s16le", "-")
import array; pcm = array.array("h", raw[:len(raw) // 2 * 2]); start = float(run("ffprobe", "-v", "error", "-select_streams", "a:0", "-show_entries", "stream=start_time", "-of", "csv=p=0", v).decode().split()[0].strip(",") or 0)
loud = [max(map(abs, pcm[i:i + 16])) for i in range(0, len(pcm) - 16, 16)]; lt = [start + i * 16 / R for i in range(len(loud))]
def rise(x, t, at):
    p = [(b, a) for a, b in zip(t, x) if at - .1 <= a <= at + .25]
    low = min(range(len(p) // 2), key=lambda i: p[i][0]); half = (p[low][0] + max(p)[0]) / 2
    return next(a for b, a in p[low:] if b > half)
ks = [k / 2 for k in range(2, int(times[-1] * 2) - 1)]
d = [(rise(foot, times, k) - rise(loud, lt, k)) * 1000 for k in ks]
print(f"the bars jump {sum(d)/len(d):+.0f} ms from the beat heard ({min(d):+.0f} to {max(d):+.0f}); the first three {sum(d[:3])/3:+.0f}, the last three {sum(d[-3:])/3:+.0f}")
move = [abs(b - a) for a, b in zip(foot, foot[1:])]; same = sum(m == 0 for m in move)
print(f"pictures exactly as the one before: {same} of {len(move)}")

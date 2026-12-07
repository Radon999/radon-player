# The start (seconds) of the loudest 40 s of a song: its sound comes in, one channel at 8000 Hz as 16-bit numbers.
import sys, array
b = sys.stdin.buffer.read(); a = array.array("h"); a.frombytes(b[:len(b) // 2 * 2])
sec = [sum(x * x for x in a[i:i + 8000]) / 8000.0 for i in range(0, len(a) - 7999, 8000)]
w = 40
best = max(range(max(1, len(sec) - w)), key=lambda i: sum(sec[i:i + w])) if len(sec) > w else 0
print(best)

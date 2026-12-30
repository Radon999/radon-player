#!/bin/bash
# The PC app (the .deb given), started on a screen of its own and put through looks, songs and tabs while a song plays: does it show an
# error box, and what went wrong (its Problems and its own log, from the first line of each fault). Nothing is published from here.
deb=$1; T=${RUNNER_TEMP:-$(mktemp -d)}/look; mkdir -p "$T/music"; export RADON_DATA="$T/data" RADON_MUSIC="$T/music" DISPLAY=:98; mkdir -p "$RADON_DATA"
sudo apt-get update -qq >/dev/null 2>&1; sudo apt-get install -y -qq xvfb imagemagick ffmpeg >/dev/null 2>&1; sudo apt-get install -y -qq "$deb" >/dev/null 2>&1
exe=$(dpkg -L "$(dpkg-deb -f "$deb" Package)" | grep -E '/bin/[^/]+$' | head -1)
printf '#!/bin/sh\nexec mpv --ao=null "$@"\n' > "$T/mpv"; chmod +x "$T/mpv"; export RADON_MPV="$T/mpv"
for i in 1 2 3 4; do ffmpeg -nostdin -loglevel error -y -f lavfi -i "color=c=0x$((i * 2))0$((9 - i))0A0:s=800x800" -frames:v 1 "$T/c$i.jpg"
  ffmpeg -nostdin -loglevel error -y -f lavfi -i "anoisesrc=c=pink:d=120:a=0.7:r=44100" -i "$T/c$i.jpg" -filter_complex "[0]tremolo=f=2:d=0.8[a]" -map "[a]" -map 1:v -c:a flac -c:v copy -disposition:v attached_pic \
    -metadata title="Song $i" -metadata artist="Nobody" -metadata album="Album $i" "$T/music/$i.flac"; done
Xvfb :98 -screen 0 1280x800x24 >/dev/null 2>&1 & sleep 2
"$exe" > "$T/app.log" 2>&1 & pid=$!; sleep 25
do_() { timeout 20 "$exe" "$@" >/dev/null 2>&1; sleep 2; }
faults() { cat "$T/app.log" $(find "$RADON_DATA" -name 'problems*') 2>/dev/null | grep -cE "^(Exception in|java\.lang\.|kotlin\.|androidx\.|java\.util\.)|InvocationEvent.dispatch"; }
was=$(faults); see() { n=$(faults); [ "$n" != "$was" ] && echo "PC LOOK: a fault after: $1"; was=$n; }
do_ "$T/music/1.flac"; see "a song"
for p in preset-31 preset-33 preset-35 preset-38 preset-41 preset-44 preset-47 preset-52 preset-58 preset-cover preset-glass; do do_ show preset $p; see "$p"; done
do_ "$T/music/2.flac"; see "another song"; for v in slim blocks bars ring vinyl heart; do do_ show vis $v; see "visualizer $v"; done
do_ show scenes "Poppy field, Glacier lake"; see "scenes"; do_ show scenes off; for t in albums artists settings; do do_ show $t; see "$t"; done
import -window root "$T/end.png" 2>/dev/null; kill -0 $pid 2>/dev/null && echo "PC LOOK: still running at the end" || echo "PC LOOK: it had stopped"
echo "--- its own log"; grep -vE "YouTube|^ *<|HTTP 403" "$T/app.log" | grep -m3 -A25 -E "Exception|Error" | cut -c1-200
echo "--- its Problems"; find "$RADON_DATA" -name 'problems*' -exec head -c 5000 {} \; | cut -c1-200
kill $pid 2>/dev/null; true

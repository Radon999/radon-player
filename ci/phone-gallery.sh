#!/bin/bash
# The website's pictures of the phone: on the Android system the checks start (a Pixel 6's screen, 1080 x 2400), the
# real phone app (a test build) is installed, the song the PC's pictures are taken to plays, and every ready-made
# preset and every scene is put on in turn (the app's GalleryHook is asked) and the screen pictured.
# Out: $RUNNER_TEMP/gallery/m/ (p-K.jpg, s-N.jpg, small ones t-…, list.tsv) and $RUNNER_TEMP/result-phone-gallery.txt.
set +e
PKG=org.omarchy.music
APK="$1"
T="$RUNNER_TEMP"; g="$T/gallery/m"; mkdir -p "$g"
# ("only 64 78 cover glass" in ci/PHONE_GALLERY: just those presets again, four pictures of each a moment apart, no
# scenes, and the pictures there are left as they are: list-only.tsv)
only=$(sed -n 's/^only //p' "$(dirname "$0")/PHONE_GALLERY" | head -1)
# ("scenes cave" with it: the scenes with that word in their name too, one picture each)
scenes=$(sed -n 's/^scenes //p' "$(dirname "$0")/PHONE_GALLERY" | head -1)
lst="$g/list.tsv"; [ -n "$only" ] && lst="$g/list-only.tsv"
: > "$lst"
exec > >(tee "$T/result-phone-gallery.txt") 2>&1
say() { echo "PHONE GALLERY: $*"; }

# ---- the song: "Little Bit" by Futuristik (feat. Sethh), an NCS release the owner chose; its liveliest 40 seconds, over and over
long="$T/gallery.flac"; title="Radon demo"; artist="Radon Player"
python3 -m pip install -q yt-dlp >/dev/null 2>&1
for src in "https://soundcloud.com/nocopyrightsounds/futuristik-little-bit-feat-sethh-ncs-release" "ytsearch1:Futuristik - Little Bit (feat. Sethh) [NCS Release]"; do
  [ -s "$T/ncs.flac" ] && break
  timeout 180 python3 -m yt_dlp -q --no-playlist -x --audio-format flac -o "$T/ncs.%(ext)s" "$src" >/dev/null 2>&1
done
if [ -s "$T/ncs.flac" ]; then
  at=$(ffmpeg -loglevel error -i "$T/ncs.flac" -ac 1 -ar 8000 -f s16le - 2>/dev/null | python3 "$(dirname "$0")/loudest.py")
  ffmpeg -loglevel error -y -ss "${at:-45}" -t 40 -i "$T/ncs.flac" -c:a flac "$T/ncs-part.flac" 2>/dev/null \
    && ffmpeg -loglevel error -y -stream_loop 3 -i "$T/ncs-part.flac" -c:a flac -metadata title="Little Bit (feat. Sethh)" -metadata artist="Futuristik" -metadata album="Radon gallery" "$long" 2>/dev/null \
    && { title="Little Bit (feat. Sethh)"; artist="Futuristik"; say "the song is Little Bit (Futuristik, an NCS release), from ${at:-45} s in for 40 s, played over"; }
fi
if [ ! -s "$long" ]; then
  say "the song could not be fetched, so a loud test sound plays"
  ffmpeg -loglevel error -y -f lavfi -i "anoisesrc=c=pink:d=160:a=0.9:r=44100" -f lavfi -i "aevalsrc=0.3*sin(2*PI*82*t)+0.25*sin(2*PI*220*t)+0.2*sin(2*PI*660*t)+0.2*sin(2*PI*1760*t)+0.15*sin(2*PI*5000*t):d=160:s=44100" \
    -filter_complex "[0]tremolo=f=3:d=0.5[n];[n][1]amix=inputs=2:normalize=0,alimiter=limit=0.95" -metadata title="Radon demo" -metadata artist="Radon Player" -metadata album="Radon gallery" "$long" 2>/dev/null
fi
# (8.0: the presets' song has a cover of its own, a soft fade of two colours: with none, the app's empty cover, a
# square inside a square, was in every preset's picture)
ffmpeg -nostdin -loglevel error -y -f lavfi -i "gradients=s=600x600:c0=0x2B3A7A:c1=0xE8608A:x0=0:y0=0:x1=600:y1=600:d=1" -frames:v 1 "$T/cover-main.jpg" 2>/dev/null \
  || ffmpeg -nostdin -loglevel error -y -f lavfi -i "color=c=0x4A5AA8:s=600x600" -frames:v 1 "$T/cover-main.jpg" 2>/dev/null || true
if [ -s "$T/cover-main.jpg" ]; then
  ffmpeg -nostdin -loglevel error -y -i "$long" -i "$T/cover-main.jpg" -map 0:a -map 1:v -c:a copy -c:v copy -disposition:v attached_pic \
    -metadata title="$title" -metadata artist="$artist" -metadata album="Radon gallery" "$T/long-covered.flac" 2>/dev/null && [ -s "$T/long-covered.flac" ] && mv "$T/long-covered.flac" "$long"
fi

# ---- the app, with everything it asks leave for given, and a tidy status bar
inst=$(adb install -g "$APK" 2>&1 | tail -3 | tr '\n' ' ')
case "$inst" in *Success*) say "the app is installed";; *) say "the app could not be installed: $inst"; exit 0;; esac
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow >/dev/null 2>&1
# (the app asks for these as it starts when they aren't allowed: its own updates and the lock screen player; allowed here so no box covers the pictures)
adb shell appops set $PKG REQUEST_INSTALL_PACKAGES allow >/dev/null 2>&1
adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow >/dev/null 2>&1
adb shell cmd deviceidle whitelist +$PKG >/dev/null 2>&1
adb shell settings put system screen_off_timeout 1800000 >/dev/null 2>&1
adb shell svc power stayon true >/dev/null 2>&1
adb shell media volume --stream 3 --set 12 >/dev/null 2>&1
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural >/dev/null 2>&1   # (swipes, as most phones have it: no three buttons along the bottom)
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo "$@" >/dev/null 2>&1; }
demo -e command enter; demo -e command clock -e hhmm 0941; demo -e command notifications -e visible false
demo -e command battery -e level 100 -e plugged false; demo -e command network -e wifi show -e level 4 -e mobile hide
adb shell mkdir -p /sdcard/Music/Radon
# (</dev/null: adb and ffmpeg would swallow the list a loop is reading, and only the first colour's song was made)
put() { adb push "$1" "/sdcard/Music/Radon/$(basename "$1")" </dev/null >/dev/null 2>&1; adb shell -n "am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d 'file:///sdcard/Music/Radon/$(basename "$1")'" >/dev/null 2>&1; }
put "$long"
adb shell am start -n $PKG/org.omarchy.music.MainActivity >/dev/null 2>&1
sleep 30

F1=/sdcard/Download/radon-shown.txt; F2=/sdcard/Android/data/$PKG/files/radon-shown.txt
ask() { # asks the app, and gives what it answered (nothing after 15 s)
  adb shell rm -f $F1 $F2 >/dev/null 2>&1
  adb shell "am broadcast -a org.omarchy.music.GALLERY -p $PKG --es do '$1'" >/dev/null 2>&1
  for i in $(seq 1 50); do
    r=$(adb shell "cat $F1 2>/dev/null || cat $F2 2>/dev/null" | tr -d '\r')
    if [ -n "$r" ]; then printf '%s' "$r"; return 0; fi
    sleep 0.3
  done
  return 1
}
snap() { adb exec-out screencap -p > "$T/g.png" 2>/dev/null && [ -s "$T/g.png" ] && convert "$T/g.png" -quality 82 "$g/$1.jpg" 2>/dev/null && convert "$T/g.png" -resize 360x800 -quality 78 "$g/t-$1.jpg" 2>/dev/null; }
cur=""
play() { cur="$1"; for i in 1 2 3 4 5 6 7 8; do r=$(ask "play $1"); case "$r" in playing*) return 0;; esac; sleep 4; done; say "could not play $1: ${r:-no answer}"; return 1; }

snap diag-start
say "the screen is $(adb shell wm size | tr -d '\r' | tail -1), $(adb shell wm density | tr -d '\r' | tail -1)"
say "the app says: $(ask status)"
cols=$(ask colours)
say "the scenes' colours: $(printf '%s\n' "$cols" | wc -l)"
# a song with a cover of each colour, for that colour's scenes (and a teal one for the presets that follow the cover)
covered() { f="$T/colour-$1.flac"
  [ -f "$f" ] || { ffmpeg -nostdin -loglevel error -y -f lavfi -i "color=c=0x$1:s=600x600" -frames:v 1 "$T/cover-$1.jpg" 2>/dev/null
    ffmpeg -nostdin -loglevel error -y -i "$long" -i "$T/cover-$1.jpg" -map 0:a -map 1:v -c:a copy -c:v copy -disposition:v attached_pic -metadata title="$title" -metadata artist="$artist" -metadata album="A ${2:-plain} cover" "$f" 2>/dev/null; put "$f"; }; }
covered 1FB8A8 teal
printf '%s\n' "$cols" | while IFS=$'\t' read -r n name rgb; do [ -n "$rgb" ] && covered "$rgb" "$(printf '%s' "$name" | tr '[:upper:]' '[:lower:]')"; done
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
sleep 8
say "the app says: $(ask status)"

play "Radon gallery"; sleep 4
say "at preset 41: $(ask 'preset preset-41')"
ask 'vis blocks' >/dev/null; sleep 4
seen=""; good=0
for t in 1 2 3 4 5 6; do l=$(ask status | cut -f1); seen="$seen [$l]"; [ "$(printf '%s' "$l" | awk '{print ($3 >= 0.12) ? 1 : 0}')" = 1 ] && good=$((good + 1)); sleep 0.7; done
say "before the pictures, the app said (playing or paused, highest level, average level):$seen"
snap diag-blocks
ask 'vis slim' >/dev/null
if [ "$good" -lt 3 ]; then say "the visualizers are NOT up ($good of 6 looks), so no pictures were taken (diag-start.jpg and diag-blocks.jpg show the screen)"; exit 0; fi

low=0; np=0; i=0
# shown as paused (the song ended, or was never found): played again and asked again, once; still not playing: no picture
again() { case "$r" in *paused*) play "$cur" >/dev/null; sleep 3; r=$(ask "$1");; esac; case "$r" in *paused*) return 1;; esac; return 0; }
skipped=0
lowq() { [ "$(printf '%s' "$1" | awk -F'\t' '{print $NF}' | awk '{print ($3 >= 0.12) ? 1 : 0}')" = 1 ] || low=$((low + 1)); }
for k in ${only:-$(seq 1 190) cover glass}; do
  if [ "$k" = cover ]; then play "A teal cover"; sleep 4; fi
  if [ $((i % 15)) = 0 ] && [ "$k" != cover ] && [ "$k" != glass ]; then play "Radon gallery"; sleep 2; fi
  r=$(ask "preset preset-$k"); name=$(printf '%s' "$r" | cut -f3)
  [ -z "$name" ] && continue
  again "preset preset-$k" || { skipped=$((skipped + 1)); continue; }
  i=$((i + 1)); lowq "$r"
  if snap "p-$k"; then printf 'preset\tp-%s.jpg\t%s\t\t\n' "$k" "$name" >> "$lst"; np=$((np + 1)); fi
  if [ -n "$only" ]; then for x in b c d; do sleep 0.3; snap "p-$k-$x"; done; fi
done
ns=0; slot=-1; n=0
while { [ -z "$only" ] || [ -n "$scenes" ]; } && [ $n -lt 460 ]; do
  r=$(ask "scene $n")
  if [ -z "$r" ] || [ "$r" = end ]; then break; fi
  if [ -n "$scenes" ] && ! printf '%s' "$r" | cut -f3 | grep -qiwE "$(printf '%s' "$scenes" | tr ' ' '|')"; then n=$((n + 1)); continue; fi
  s2=$(printf '%s' "$r" | cut -f5); rgb=$(printf '%s' "$r" | cut -f6)
  if [ "$s2" != "$slot" ]; then slot="$s2"; play "A $(printf '%s' "$r" | cut -f4 | tr '[:upper:]' '[:lower:]') cover"; sleep 4; r=$(ask "scene $n"); fi
  again "scene $n" || { skipped=$((skipped + 1)); n=$((n + 1)); continue; }
  lowq "$r"
  if snap "s-$n"; then printf 'scene\ts-%s.jpg\t%s\t%s\t%s\n' "$n" "$(printf '%s' "$r" | cut -f3)" "$(printf '%s' "$r" | cut -f4)" "$s2" >> "$lst"; ns=$((ns + 1)); fi
  n=$((n + 1))
done
say "$np presets and $ns scenes pictured on the phone (gallery/m/); $low of them taken with the levels low; $skipped left out because nothing would play"
adb logcat -d -t 400 2>/dev/null | grep -iE "AndroidRuntime|FATAL" | head -20

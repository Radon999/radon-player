#!/bin/bash
# The songs the Simplistic pictures are taken with: one a cover, all named for "Little Bit" by Futuristik (feat. Sethh, an
# NCS release, credited on the site), with no sound in them: nothing in these pictures moves with it. The album is the
# cover's name, so each can be asked for by it. songs.sh OUT [how many]
set -e
here="$(cd "$(dirname "$0")" && pwd)"; out="$1"; mkdir -p "$out/covers"
python3 "$here/covers.py" "$out/covers" ${2:-100}
python3 "$here/covers.py" --wallpaper "$out/wall.png" 1920x1080
ffmpeg -nostdin -loglevel error -y -f lavfi -i anullsrc=r=44100:cl=stereo -t 262 -c:a flac "$out/silent.flac"
while IFS=$'\t' read -r n name cols; do
  ffmpeg -nostdin -loglevel error -y -i "$out/silent.flac" -i "$out/covers/$n.jpg" -map 0:a -map 1:v -c copy -disposition:v attached_pic \
    -metadata title="Little Bit (feat. Sethh)" -metadata artist="Futuristik" -metadata album="$name" "$out/$n.flac"
done < "$out/covers/list.tsv"
mv "$out/covers/list.tsv" "$out/list.tsv"; rm -r "$out/silent.flac" "$out/covers"
echo "$(ls "$out"/*.flac | wc -l) songs made"

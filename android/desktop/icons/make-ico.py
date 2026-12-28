"""Puts make-icon.js's pictures where the app and its installers take them from: python3 make-ico.py OUTDIR (needs Pillow)."""
import pathlib, shutil, sys
from PIL import Image
out, here = pathlib.Path(sys.argv[1]), pathlib.Path(__file__).resolve().parent
res = here.parent / "src/main/resources/app-icon"
SIZES = [16, 20, 24, 32, 40, 48, 64, 128, 256]
pics = [Image.open(out / f"{s}.png").convert("RGBA") for s in SIZES]
pics[-1].save(here / "radon-player.ico", format="ICO", sizes=[(s, s) for s in SIZES], append_images=pics[:-1], bitmap_format="bmp")
shutil.copy(out / "512.png", here / "radon-player.png")
for s in SIZES: shutil.copy(out / f"{s}.png", res / f"{s}.png")

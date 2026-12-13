#!/usr/bin/env python3
# Copyright (c) 2026 David Aguiar Gonzalez
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Makes the promotional GIF (and an MP4 of it) to send through WhatsApp.

    art/whatsapp-promo/render.py OUT_FOLDER [--language es] [--speed 1.5] [--fps 20]

It writes OUT_FOLDER/distance-from-me.gif and OUT_FOLDER/distance-from-me.mp4, both
540 x 960. OUT_FOLDER is best kept out of the repository. WhatsApp turns every GIF
into a video anyway, so the MP4 is the one to send.

How it works: page.template.html draws the frame at second t, so this script opens it
once per frame in a headless Chrome and saves a picture of it, then ffmpeg joins them.
The pictures are taken at twice the size and shrunk, for smooth text. The first frame of
the file is a copy of the last one, so that a preview shows the finished composition.

It needs ffmpeg, a headless Chrome (chrome-headless-shell, found in the Puppeteer or
Playwright cache, in the PATH or in $CHROME_HEADLESS_SHELL), the Play Store screenshots
of the language in art/play-store/<language>/phone/ (see art/README.md), and Python 3.
The texts of the page are in Spanish: see page.template.html for another language.
"""
import argparse
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
ART = ROOT / "art"
TEMPLATE = Path(__file__).resolve().parent / "page.template.html"
FEATURE_GRAPHIC = ART / "feature-graphic.html"
DURATION = 12  # Seconds of the animation at speed 1 (DUR in the page).
SIZE = (540, 960)
WORKERS = 3
# The screenshots the page shows, in the order of its tour.
SCREENSHOTS = {"dist": "1-distance", "pts": "3-points", "elev": "4-elevation", "saved": "6-saved-distances"}


def find_chrome():
    candidates = [os.environ.get("CHROME_HEADLESS_SHELL", "")]
    candidates += sorted(glob.glob(os.path.expanduser("~/.cache/puppeteer/chrome-headless-shell/*/*/chrome-headless-shell")))
    candidates += sorted(glob.glob(os.path.expanduser("~/.cache/ms-playwright/chromium_headless_shell-*/*/chrome-headless-shell")))
    candidates.append(shutil.which("chrome-headless-shell") or "")
    for candidate in candidates:
        if candidate and os.access(candidate, os.X_OK):
            return candidate
    sys.exit("No headless Chrome found. Set CHROME_HEADLESS_SHELL to its chrome-headless-shell.")


def run(*command):
    subprocess.run(command, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def build_page(work, language):
    """Writes the page with its map and screenshots in place, and returns its path."""
    shots = work / "shots"
    shots.mkdir()
    for name, picture in SCREENSHOTS.items():
        source = ART / "play-store" / language / "phone" / f"{picture}.png"
        if not source.exists():
            sys.exit(f"Missing {source}. See art/README.md to take the screenshots.")
        # The page shows them at 246 px wide, so twice that is plenty.
        run("ffmpeg", "-y", "-i", str(source), "-vf", "scale=492:874:flags=lanczos", str(shots / f"{name}.png"))
    stage = re.search(r'<div class="stage" id="stage">.*?</svg>\s*</div>\s*</div>', FEATURE_GRAPHIC.read_text(), re.S)
    if not stage:
        sys.exit(f"Could not find the map in {FEATURE_GRAPHIC}.")
    html = TEMPLATE.read_text()
    html = html.replace("@@ROOT@@", str(ROOT)).replace("@@SHOTS@@", str(shots)).replace("@@STAGE@@", stage.group(0))
    page = work / "page.html"
    page.write_text(html)
    return page


def take_frame(chrome, page, seconds, destination):
    run(chrome, "--no-sandbox", "--hide-scrollbars", "--allow-file-access-from-files", "--force-device-scale-factor=2",
        f"--window-size={SIZE[0]},{SIZE[1]}", "--virtual-time-budget=2500", f"--screenshot={destination}",
        f"file://{page}?t={seconds:.3f}")


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("out", type=Path, help="folder for the GIF and the MP4")
    parser.add_argument("--language", default="es", help="language of the screenshots to show (default: es)")
    parser.add_argument("--speed", type=float, default=1.5, help="1 is the original pace, 1.5 is 1.5 times as long (default: 1.5)")
    parser.add_argument("--fps", type=int, default=20)
    arguments = parser.parse_args()
    if shutil.which("ffmpeg") is None:
        sys.exit("ffmpeg is not installed.")
    chrome = find_chrome()
    arguments.out.mkdir(parents=True, exist_ok=True)
    count = round(DURATION * arguments.speed * arguments.fps)

    with tempfile.TemporaryDirectory(prefix="whatsapp-promo-") as folder:
        work = Path(folder)
        page = build_page(work, arguments.language)
        frames = work / "frames"
        frames.mkdir()
        with ThreadPoolExecutor(WORKERS) as pool:
            jobs = [pool.submit(take_frame, chrome, page, i / arguments.fps / arguments.speed, frames / f"o{i:04d}.png")
                    for i in range(count)]
            for job in jobs:
                job.result()
        # The file starts with a copy of its last frame (the finished composition, for the preview),
        # then plays the whole animation, which ends on that same frame.
        ordered = work / "ordered"
        ordered.mkdir()
        shutil.copy(frames / f"o{count - 1:04d}.png", ordered / "f0000.png")
        for i in range(count):
            shutil.copy(frames / f"o{i:04d}.png", ordered / f"f{i + 1:04d}.png")

        source = ["-framerate", str(arguments.fps), "-i", str(ordered / "f%04d.png")]
        scale = f"scale={SIZE[0]}:{SIZE[1]}:flags=lanczos"
        run("ffmpeg", "-y", *source, "-vf", f"{scale},format=yuv420p", "-c:v", "libx264", "-crf", "19", "-preset", "slow",
            "-movflags", "+faststart", str(arguments.out / "distance-from-me.mp4"))
        run("ffmpeg", "-y", *source, "-vf",
            f"{scale},split[a][b];[a]palettegen=max_colors=160:stats_mode=diff[p];"
            "[b][p]paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle",
            "-loop", "0", str(arguments.out / "distance-from-me.gif"))
    print(f"Saved {arguments.out}/distance-from-me.gif and .mp4")


if __name__ == "__main__":
    main()

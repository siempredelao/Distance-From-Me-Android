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
"""Puts the Play Store screenshots of each device in one picture, to review them.

    scripts/screenshot_grids.py FOLDER

It saves FOLDER/<device>.jpg for each device in art/play-store/: one row per
language and one column per picture, each at half its size. A picture that is
missing is a red box. FOLDER is best kept out of the repository. It needs
Pillow.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

PICTURES = Path(__file__).resolve().parent.parent / "art" / "play-store"
DEVICES = ["phone", "tablet-7", "tablet-10"]
FIRST_LANGUAGES = ["en", "es"]  # The ones the listing is written in.
SCALE = 0.5
GAP, LABEL_WIDTH, HEADER_HEIGHT = 20, 150, 70
QUALITY = 90


def font(size, bold=False):
    name = "DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf"
    try:
        return ImageFont.truetype(f"/usr/share/fonts/truetype/dejavu/{name}", size)
    except OSError:
        return ImageFont.load_default(size)


def languages():
    found = sorted(folder.name for folder in PICTURES.iterdir() if folder.is_dir())
    return [language for language in FIRST_LANGUAGES if language in found] + [
        language for language in found if language not in FIRST_LANGUAGES
    ]


def pictures(device, languages):
    """The names of the device's pictures in any language, in the store's order."""
    names = set()
    for language in languages:
        names.update(path.name for path in (PICTURES / language / device).glob("*.png"))
    return sorted(names, key=lambda name: int(name.split("-", 1)[0]))


def any_picture(device, languages, names):
    for language in languages:
        for name in names:
            path = PICTURES / language / device / name
            if path.exists():
                return path
    return None


def grid(device, languages, names):
    with Image.open(any_picture(device, languages, names)) as first:
        width, height = round(first.width * SCALE), round(first.height * SCALE)
    sheet = Image.new(
        "RGB",
        (
            LABEL_WIDTH + len(names) * (width + GAP) + GAP,
            HEADER_HEIGHT + len(languages) * (height + GAP) + GAP,
        ),
        "white",
    )
    draw = ImageDraw.Draw(sheet)
    small, large = font(40), font(64, bold=True)
    for column, name in enumerate(names):
        x = LABEL_WIDTH + GAP + column * (width + GAP)
        draw.text((x, 15), Path(name).stem, fill="black", font=small)
    for row, language in enumerate(languages):
        y = HEADER_HEIGHT + GAP + row * (height + GAP)
        draw.text((20, y + height // 2 - 32), language, fill="black", font=large)
        for column, name in enumerate(names):
            x = LABEL_WIDTH + GAP + column * (width + GAP)
            path = PICTURES / language / device / name
            if path.exists():
                with Image.open(path) as picture:
                    thumbnail = picture.convert("RGB")
                thumbnail.thumbnail((width, height), Image.LANCZOS)
                sheet.paste(thumbnail, (x, y))
            else:
                draw.rectangle([x, y, x + width, y + height], outline="red", width=4)
                draw.text((x + 10, y + 10), "missing", fill="red", font=small)
    return sheet


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    found = languages()
    if not found:
        sys.exit(f"No screenshots in {PICTURES}")
    for device in DEVICES:
        names = pictures(device, found)
        if not names:
            print(f"{device}: no screenshots")
            continue
        path = out / f"{device}.jpg"
        grid(device, found, names).save(path, quality=QUALITY)
        print(f"{path} ({path.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()

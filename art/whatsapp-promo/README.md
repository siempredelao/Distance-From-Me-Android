# Promotional GIF for WhatsApp

Makes the animation to send in WhatsApp (540 x 960, 18 s, loops): the title, the app name, a tour of four screens on a phone, the ten languages with their flags, and a call to action to Google Play. The bottom 150 px stay empty, because WhatsApp puts its text field over them.

```bash
art/whatsapp-promo/render.py /tmp/promo            # about 2 minutes
art/whatsapp-promo/render.py /tmp/promo --speed 2  # slower: 2 means twice as long
```

It writes `distance-from-me.gif` (5 MB) and `distance-from-me.mp4` (0.9 MB). Send the MP4: WhatsApp turns every GIF into a video anyway.

- `render.py` opens `page.template.html` once per frame in a headless Chrome and joins the pictures with ffmpeg. It needs ffmpeg, `chrome-headless-shell` (from the Puppeteer or Playwright cache, the PATH or `$CHROME_HEADLESS_SHELL`) and the screenshots of `art/play-store/es/phone/` (see [../README.md](../README.md)).
- The page draws its frame at second `?t=` (0 to 12), which is what `render.py` asks for, once per frame. The map comes from [../feature-graphic.html](../feature-graphic.html).
- The texts are in Spanish and live in `page.template.html`: the title and the call to action in its markup, the captions and the language names in its script. For another language, translate them and pass `--language` to use that language's screenshots.
- The ten languages are the app's `localeFilters` (`app/build.gradle.kts`). When one is added, add its chip (and its flag) to `langs` in the page, and check that the grid still fits above the bottom 150 px.
- The screenshots are the Play Store ones, so take them again at the next release (see [../README.md](../README.md)) and render again.

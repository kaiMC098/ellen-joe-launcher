# Live2D runtime notices

`app/src/main/assets/live2d/vendor/` bundles third-party browser runtime files so the
WebView never loads scripts from the network:

| File | Project | Version | License |
|---|---|---|---|
| `pixi.min.js` | [pixi.js](https://github.com/pixijs/pixijs) | 6.5.10 | MIT |
| `cubism4.min.js` | [pixi-live2d-display](https://github.com/guansss/pixi-live2d-display) | 0.4.0 | MIT |
| `live2dcubismcore.min.js` | Live2D Cubism Core for Web (Live2D Inc.) | 4.x | Live2D Proprietary Software License Agreement / Redistributable Code |

The bundled Ellen Joe fan model lives in `app/src/main/assets/live2d/ellen_joe/` and keeps
its original terms in `ellen_joe/TERMS.txt` and `ellen_joe/NOTICE.txt`.

Model credits: Ellen Joe © miHoYo / HoYoverse (Zenless Zone Zero). Fan model created by
artist **神宫凉子**; the `⚡ Read Me ⚡ Setup Guide & Terms of Use.txt` shipped in the source
archive states that the model is for personal entertainment only, prohibits commercial use,
resale, redistribution, and modification, and allows non-monetized livestreams.

The model was imported from the user-supplied archive with
`scripts/live2d/import_ellen_joe.py` (ASCII paths, rewritten `model3.json`, 1024/2048/4096
texture tiers, `fallback.png`). Please verify that distributing the bundled model in an APK
or public repository complies with the terms before publishing a build.

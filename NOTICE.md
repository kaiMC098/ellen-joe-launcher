# Third-Party Notices & Attributions

Ellen Joe Launcher is an unofficial modified distribution licensed under **GNU General Public License v3.0 (GPL-3.0)**.

## Upstream Projects
- **AmberLauncher** — Copyright © 2026 ItsVynzzzz (GPL-3.0)
- **NUX Launcher** — Copyright © IsraaDeveloper (GPL-3.0)
- **Zalith Launcher 2** — Copyright © MovTery and contributors (GPL-3.0)
- **PojavLauncher** — Copyright © PojavLauncherTeam (LGPL-3.0)
- **Fold Craft Launcher** — Copyright © FCL-Team (GPL-3.0)

## Open-Source Libraries & Components
- **Starling / Horizon** (MIT)
- **MobileGlues** (LGPL-2.1)
- **GL4ES** (MIT)
- **LWJGL** (BSD-3-Clause)
- **SDL3** (Zlib)
- **Mesa 3D** (MIT)
- **ANGLE** (BSD-3-Clause)
- **ByteHook** (MIT)
- **authlib-injector** (AGPL-3.0)
- **TouchController** (LGPL-3.0)
- **Jetpack Compose & Material 3** (Apache-2.0)
- **OkHttp & Okio** (Apache-2.0)
- **sora-editor** (LGPL-2.1)
- **skinview3d** (MIT)

## Ideas & Interfaces (no third-party code copied)
- **Optional AI assistant (Phase 5)**: talks to the public HTTP APIs of Google Gemini
  (`generateContent`) and OpenAI-compatible chat completions endpoints. Only the documented
  request/response shape is implemented with the project's existing Gson and OkHttp; no provider
  SDK, AI model, 3D model or TTS binary is bundled. API keys belong to the user and are stored with
  Android Keystore AES/GCM.
- **HUD profiles and multiplayer rooms (Phase 4)**: inspired by the general ideas of Terracotta
  (room codes) and launcher HUD customization. The implementation is an original Kotlin
  abstraction; no Terracotta (AGPL-3.0) or other third-party source was copied.
- **`.ejmod` launcher mod SDK**: an original versioned schema and safe archive reader written for
  this project.
- **Content tools (schematics, YSM models, chunk cleanup)**: original implementations on top of
  the project's existing Commons Compress/XZ dependencies; no third-party tool code was copied.

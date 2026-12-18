# Ellen Joe Launcher - Video Introduction

## Overview

**Ellen Joe Launcher** is a Minecraft: Java Edition launcher for Android, optimized for horizontal screens with a modern glassmorphic UI inspired by Ellen Joe from Zenless Zone Zero.

This video introduction walks you through the key features, installation, and usage of the launcher.

---

## Key Features Covered in This Introduction

### 1. 🎨 Interface & Personalization

- **Built-in Ellen Joe 4K Wallpaper Gallery**: 4 premium 4K wallpapers (Default, Ellen War, Ellen Night, Ellen Eridu) or custom images/GIFs/MP4 videos
- **Quick Theme Switching**: Instantly switch between Red Ellen, Pink, Amber, Purple or custom accent colors
- **Liquid Glass Effect**: Supported on Android 12+ with Desktop mode
- **3D Skin Viewer**: Rotate characters 360° with touch controls

### 2. ⚡ Performance & Instance Management

- **One-Click Mode Switch**: Quickly switch between Pin, Balanced, and Performance modes
- **Automatic RAM Optimization**: Calculates based on device configuration
- **Resolution Scaling**: 75% / 90% / 100% options
- **Multiple Independent Instances**: Each instance has its own Minecraft version, Mod Loader, mods, resource packs, shaders, Java Runtime, and graphics configuration
- **Instance Export**: Save/backup instances as `.zip` files
- **One-Click FPS Package**: Auto-downloads optimal FPS mods from Modrinth:
  - Fabric: Sodium + Lithium + FerriteCore + EntityCulling + Iris
  - Forge/NeoForge: Embeddium + FerriteCore + EntityCulling

### 3. 🧩 Mod Loaders & Content

- **Mod Loader Support**: Vanilla, Fabric (including Legacy), Forge, NeoForge, Quilt
- **Direct Modrinth Integration**: Browse and install Mods, Modpacks, Shaders, Resource Packs, Datapacks with automatic dependency resolution
- **Built-in Java & Renderer**: Java 8, 17, 21, 25 + NG-GL4ES, Kopper/Zink (Vulkan), MobileGlues, LWJGL 3.3.3/3.4.1

### 4. 🎮 Controls & In-Game Utilities

- **Full Control Editor**: Drag-and-drop, resize, opacity, key mapping, Macro buttons
- **Gyro Support**: Motion control support
- **Gamepad & Physical Keyboard Support**
- **TouchController Support**
- **Built-in Screen Recorder**: Optional hidden or visible control overlay
- **Microsoft/Ely.by Account Login**: Automatic update checks via GitHub Releases with signed APKs
- **Smart Crash Analysis**: Automatically saves game logs (sensitive info/tokens redacted) and supports sharing via mclo.gs

---

## Installation

1. Visit the [Releases page](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
2. Download `EllenJoeLauncher-release.apk` (recommended) or `EllenJoeLauncher-debug.apk`
3. Install on Android 8.0 (API 26) or higher
64-bit `arm64-v8a` architecture recommended with 4GB+ RAM
4. Future updates can be installed directly within the app (Settings → Introduction → Check for Updates)

---

## Screenshots Featured in the Video

- **Home Screen**: Modern glassmorphic main interface
- **Mod Browser**: Modrinth integration for mods, modpacks, shaders
- **Settings**: Theme customization and performance options
- **3D Skin Viewer**: Character rotation with touch controls

---

## Credits & Acknowledgments

Special thanks to the open-source projects that made this launcher possible:

- **AmberLauncher**: Modern UI, control editor, instance management
- **NUX Launcher**: Original AmberLauncher source code
- **Zalith Launcher 2**: JNI architecture (`ZLBridge`), SDL3 integration, Minecraft Java optimization on Android
- **PojavLauncher**: JVM execution bridge, LWJGL 3 porting, GLFW/AWT stubs
- **Fold Craft Launcher**: Architecture reference and Android optimizations

Libraries & services:
- MobileGlues, GL4ES, LWJGL 3, SDL3, Mesa 3D / Zink / Turnip, ANGLE
- authlib-injector, TouchController, OpenNBT
- Jetpack Compose & Material 3, OkHttp & Okio, sora-editor, skinview3d
- Modrinth, Ely.by, mclo.gs, Fabric, Forge, NeoForge, Quilt
- Mojang Studios & Microsoft

License: GNU General Public License v3.0 (GPL-3.0)

---

## Video Structure

1. **Opening (0:00-0:30)**: App logo and title intro
2. **Home Screen Tour (0:30-1:30)**: Glassmorphic UI, wallpaper selection, theme switching
3. **Performance Features (1:30-2:30)**: Mode switching, instance management, FPS packages
4. **Mod & Content Browser (2:30-3:30)**: Modrinth integration, modpack installation
5. **Controls & Utilities (3:30-4:00)**: Control editor, gyro, screen recording, account login
6. **Conclusion (4:00-4:30)**: Summary and links to downloads

---

## Technical Notes

- Built with **Jetpack Compose & Material 3**
- Native C++ code via JNI (`ZLBridge` from Zalith Launcher 2)
- SDL3 for window/context management
- LWJGL 3 for OpenGL ES integration
- Supports arm64-v8a architecture exclusively
- Minimum Android 8.0 (API 26)

---

*This introduction was generated to showcase the Ellen Joe Launcher's capabilities and features.*
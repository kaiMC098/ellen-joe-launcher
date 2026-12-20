<div align="center">
<img src="app/src/main/res/drawable/nux_icon.png" alt="Ellen Joe Launcher 图标" width="112" height="112">

# Ellen Joe Launcher

一款运行在 Android 上的 **Minecraft: Java Edition** 启动器，采用受 Ellen Joe（《绝区零》）启发的深色玻璃界面。

[![下载](https://img.shields.io/github/v/release/kaiMC098/ellen-joe-launcher?label=APK&color=e04f5f)](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
[![GPL-3.0](https://img.shields.io/badge/许可证-GPL--3.0-blue.svg)](LICENSE)

</div>

> **非官方修改版。** 与 Mojang Studios、Microsoft 或 HoYoverse 无关联。

## 简介

基于 AmberLauncher、NUX Launcher、Zalith Launcher 2 和 PojavLauncher。内置 Java 8/17/21/25 与移动端渲染器，支持相互隔离的实例，可从 Modrinth/CurseForge 安装模组、光影、材质包和整合包。

## 实际功能

- **独立实例**：每个实例拥有自己的游戏版本、加载器、模组和设置。
- **整合包使用独立实例**：从 `.mrpack`/`.zip` 读取名称、Minecraft 版本、加载器及版本、模组列表；绝不覆盖当前选中的实例。下载并行数量受限，失败会指数退避重试，校验哈希并使用 `.part` 临时文件；缺失文件会明确报错，不会假报成功。
- **Vanilla、Fabric（含 Legacy Fabric）、Forge、NeoForge 和 Quilt**。
- **Mod 页面**：Modrinth/CurseForge 搜索、依赖解析、本地导入，带进度与取消按钮。
- **可自定义背景**：照片、GIF/MP4 动态壁纸（带静态海报回退）、开关、声音，切到后台或省电模式时自动暂停。
- **触控控件**：可编辑布局、宏、陀螺仪、手柄与实体键盘。
- **性能工具**：省电/均衡/性能模式、崩溃日志分析、屏幕录制。
- **语言**：越南语（默认）、英语、西班牙语、菲律宾语、葡萄牙语、泰语、简体中文、印尼语。

## 界面截图

![主页](docs/screenshots/home-v2.jpg)
![Mod](docs/screenshots/mods.jpg)
![关于](docs/screenshots/about.jpg)

## 下载与安装

1. 打开 [Releases](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)。
2. 下载 `EllenJoeLauncher-release.apk`（推荐）或 `EllenJoeLauncher-debug.apk`。
3. 安装在 Android 8.0+（API 26）、`arm64-v8a` 设备上；建议 4 GB 以上内存与数 GB 存储空间。
4. 后续可在应用内更新（**设置 → 更新**），签名保持一致。

## 系统要求与源码构建

手机：Android 8.0+、arm64-v8a、建议 4 GB 内存、3–5 GB 可用空间。
构建环境：JDK 17+、Android SDK Platform 37 + Build Tools 36+，首次需联网下载依赖。

```bash
git clone https://github.com/kaiMC098/ellen-joe-launcher.git
cd ellen-joe-launcher
# 创建 local.properties（不要提交），内容：sdk.dir=/path/to/Android/Sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

GitHub Actions 会自动构建 APK 并作为 artifact 提供。

## 使用说明

1. 在“账户”页添加账号（**Microsoft**、**Ely.by** 或离线）。
2. 在首页手动创建实例，或直接用整合包流程从 `.mrpack`/`.zip` 创建。
3. 点击**下载**并等待完成，然后点击**启动**；未安装完成的实例无法启动。
4. 在 Mod 页安装模组；在此安装整合包同样会创建新的独立实例。
5. 在设置中调整壁纸、主题、控件和性能。

## 报告问题

在仓库 Issues 中提交，并附上手机型号、Android 版本、启动器版本、实例/加载器/Minecraft 版本，以及崩溃分析器导出的日志（请勿包含令牌或密钥）。

## 语言

[Tiếng Việt](README.md) · [English](README.en.md) · [Español](README.es.md) · [Filipino](README.fil.md) · [Português](README.pt.md) · [ภาษาไทย](README.th.md) · [中文](README.zh.md)

## 鸣谢与许可

基于 [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher)、[NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs)、[Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)、[PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) 和 [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher)。完整声明见 [NOTICE.md](NOTICE.md)。许可证：[GNU GPL v3.0](LICENSE)。

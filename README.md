<h1 align="center">PojavLauncher (Fork)</h1>

<img src="https://github.com/itzfelixv/PojavLauncher/blob/v3_openjdk/app_pojavlauncher/src/main/assets/pojavlauncher.png" align="left" width="130" height="150" alt="PojavLauncher logo">

[![Android CI](https://github.com/itzfelixv/PojavLauncher/workflows/Android%20CI/badge.svg)](https://github.com/itzfelixv/PojavLauncher/actions)
[![GitHub commit activity](https://img.shields.io/github/commit-activity/m/itzfelixv/PojavLauncher)](https://github.com/itzfelixv/PojavLauncher/actions)

*From [Boardwalk](https://github.com/zhuowei/Boardwalk) and upstream [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) — maintained fork by [itzfelixv](https://github.com/itzfelixv/PojavLauncher).*

PojavLauncher is a launcher that allows you to play **Minecraft: Java Edition** on Android devices, extended in this fork with **Ely.by** account support and backported multi-renderer optimizations.

## Table of Contents

* [Introduction](#introduction)
* [Building](#building)
    * [Quick Build (Recommended)](#quick-build-recommended)
    * [Detailed Build](#detailed-build)
* [Current Status](#current-status)
* [Known Issues](#known-issues)
* [Contributing](#contributing)
* [License](#license)
* [Credits & Dependencies](#credits--dependencies)
* [Roadmap](#roadmap)

## Introduction

> [!WARNING]
> This fork is vibecoded (built with AI-assisted development) and may be unstable. Expect occasional bugs or rough edges, and test carefully before relying on it for critical setups.

* This repository is an Android-focused fork of [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) (originally based on [Boardwalk](https://github.com/zhuowei/Boardwalk)).
* Launches almost all Minecraft: Java Edition versions ranging from classic builds (`rd-132211`) through modern releases (`1.21+`) and snapshots.
* Supports modded setups (Forge, NeoForge, Fabric, Quilt) and **Ely.by** Yggdrasil accounts (including 2FA, skins, and `authlib-injector`).
* Backports modern renderer backends (**Holy GL4ES**, **Krypton Wrapper (NG-GL4ES)**, **MobileGlues + SimpleFPEWrapper**, **Kopper Zink**, **Zink Mesa 25.0.7**, and **LTW**) alongside native bridge, Vulkan/Turnip, refresh-rate, and Android 15+ 16KB page-size fixes from active successor projects.

## Building

### Quick Build (Recommended)

The easiest way to build this fork is with a pre-built Android JRE bundle (as used by `.github/workflows/android.yml`):

1. Clone this repository: `git clone https://github.com/itzfelixv/PojavLauncher.git`
2. Build the launcher APK: `./gradlew :app_pojavlauncher:assembleDebug` (Use `gradlew.bat` on Windows)

The built APK will be output to `app_pojavlauncher/build/outputs/apk/debug/`.

### Detailed Build

If you want to prepare components manually:

1. **Java Runtime Environment (JRE):** Download the `jre8-pojav` artifact from the upstream [android-openjdk-build-multiarch CI](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/actions), or build the JRE yourself following instructions in [android-openjdk-build-multiarch](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch).
2. **LWJGL:** Build instructions for the custom Android LWJGL natives are available in the upstream [LWJGL repository](https://github.com/PojavLauncherTeam/lwjgl3).
3. **Language List:** Regenerate the bundled language list resource if adding/updating translations:
   * Linux/macOS:
     ```bash
     chmod +x scripts/languagelist_updater.sh
     bash scripts/languagelist_updater.sh
     ```
   * Windows:
     ```batch
     scripts\languagelist_updater.bat
     ```
4. **Build GLFW stub:** `./gradlew :jre_lwjgl3glfw:build`
5. **Build the launcher:** `./gradlew :app_pojavlauncher:assembleDebug` (Replace `gradlew` with `gradlew.bat` on Windows).

## Current Status

* [x] OpenJDK 8 Mobile port: ARM32, ARM64, x86, x86_64
* [x] OpenJDK 17 Mobile port: ARM32, ARM64, x86, x86_64
* [x] OpenJDK 21 Mobile port: ARM32, ARM64, x86, x86_64
* [x] Headless mod installer
* [x] Mod installer with GUI
* [x] OpenGL in OpenJDK environment
* [x] OpenAL (works on most devices)
* [x] Support for Minecraft 1.12.2 and below
* [x] Support for Minecraft 1.13 and above
* [x] Support for Minecraft 1.17 (22w13a) and above
* [x] Game surface zooming
* [x] Input pipe in native code
* [x] Controls system & gamepad support
* [x] Ely.by account integration (Yggdrasil login with 2FA, skins, and authlib-injector)
* [x] Multi-renderer support: Holy GL4ES (16KB-aligned), Krypton Wrapper (NG-GL4ES), MobileGlues (+ SimpleFPEWrapper), Kopper Zink (Vulkan hardware WSI), Zink (Mesa 25.0.7), and LTW (OpenGL ES 3)
* [x] Renderer & bridge optimizations: Custom AdrenoTools Turnip Vulkan driver loader, Adreno UBWC & sysmem workarounds, 120Hz+ high refresh rate surface voting, async BufferQueue VSync unlock, big-core CPU affinity, and Android 15+ 16KB page size support
* [ ] More to come!

## Known Issues

See this fork's [issue tracker](https://github.com/itzfelixv/PojavLauncher/issues) for reported bugs, renderer compatibility notes, and current status.

## Contributing

Contributions, bug reports, and device/GPU test results are welcome on [itzfelixv/PojavLauncher](https://github.com/itzfelixv/PojavLauncher).

* When reporting renderer or launch issues, please include your device model, GPU, Android version, selected renderer, and `latestlog.txt`.
* Any code change should be submitted as a pull request clearly describing what changed, why, and how it was tested.

## License

This repository is licensed under [GNU LGPLv3](https://github.com/itzfelixv/PojavLauncher/blob/v3_openjdk/LICENSE).

## Credits & Dependencies

* [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher): Original upstream launcher project ([GNU LGPLv3](https://github.com/PojavLauncherTeam/PojavLauncher/blob/v3_openjdk/LICENSE)).
* [Boardwalk](https://github.com/zhuowei/Boardwalk) (JVM Launcher): Unknown License/[Apache License 2.0](https://github.com/zhuowei/Boardwalk/blob/master/LICENSE) or GNU GPLv2.
* Android Support Libraries: [Apache License 2.0](https://android.googlesource.com/platform/prebuilts/maven_repo/android/+/master/NOTICE.txt).
* [GL4ES](https://github.com/PojavLauncherTeam/gl4es): [MIT License](https://github.com/ptitSeb/gl4es/blob/master/LICENSE).
* [OpenJDK](https://github.com/PojavLauncherTeam/openjdk-multiarch-jdk8u): [GNU GPLv2 License](https://openjdk.java.net/legal/gplv2+ce.html).
* [LWJGL3](https://github.com/PojavLauncherTeam/lwjgl3): [BSD-3 License](https://github.com/LWJGL/lwjgl3/blob/master/LICENSE.md).
* [LWJGLX](https://github.com/PojavLauncherTeam/lwjglx) (LWJGL2 API compatibility layer for LWJGL3): unknown license.
* [Mesa 3D Graphics Library](https://gitlab.freedesktop.org/mesa/mesa): [MIT License](https://docs.mesa3d.org/license.html).
* [pro-grade](https://github.com/pro-grade/pro-grade) (Java sandboxing security manager): [Apache License 2.0](https://github.com/pro-grade/pro-grade/blob/master/LICENSE.txt).
* [bhook](https://github.com/bytedance/bhook) (Used for exit code trapping): [MIT license](https://github.com/bytedance/bhook/blob/main/LICENSE).
* [libepoxy](https://github.com/anholt/libepoxy): [MIT License](https://github.com/anholt/libepoxy/blob/master/COPYING).
* [virglrenderer](https://github.com/PojavLauncherTeam/virglrenderer): [MIT License](https://gitlab.freedesktop.org/virgl/virglrenderer/-/blob/master/COPYING).
* [MojoLauncher](https://github.com/mojolauncher/mojolauncher): [GNU LGPLv3 License](https://github.com/mojolauncher/mojolauncher/blob/v3_openjdk/LICENSE) (Renderer and native bridge enhancements: Mesa 25.0.7 OSMesa, Turnip, 16KB GL4ES, AdrenoTools driver manager, big-core affinity, and LTW/Zink fixes).
* [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android): [GNU LGPLv3 License](https://github.com/AngelAuraMC/Amethyst-Android/blob/v3_openjdk/LICENSE) (Kopper Zink / MobileGlues / SimpleFPEWrapper integration, 120Hz+ surface frame rate voting, UBWC auto-detection, and GLFW context version fixes).
* [ZalithLauncher](https://github.com/ZalithLauncher/ZalithLauncher) & [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2): [GNU GPLv3 License](https://github.com/ZalithLauncher/ZalithLauncher2/blob/main/LICENSE) (Async BufferQueue VSync unlock and native surface lifecycle reference).
* [Krypton Wrapper (NG-GL4ES)](https://github.com/BZLZHH/NG-GL4ES): [MIT License](https://github.com/BZLZHH/NG-GL4ES/blob/main/LICENSE).
* [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues): [GNU LGPL-2.1 License](https://github.com/MobileGL-Dev/MobileGlues/blob/dev-es/LICENSE).
* [SimpleFPEWrapper](https://github.com/MobileGL-Dev/SimpleFPEWrapper): [GNU LGPL-3.0 License](https://github.com/MobileGL-Dev/SimpleFPEWrapper).
* [LTW (Large Thin Wrapper)](https://github.com/PojavLauncherTeam/LTW): Optional proprietary renderer dependency.
* [authlib-injector](https://github.com/yushijinhun/authlib-injector) (Used for Ely.by Yggdrasil authentication): [GNU AGPL-3.0 License](https://github.com/yushijinhun/authlib-injector/blob/develop/LICENSE).
* Thanks to [MCHeads](https://mc-heads.net) for providing Minecraft avatars.

## Roadmap

Current focus in this fork:

* Stabilizing and refining backported renderers (Kopper Zink, NG-GL4ES, MobileGlues, Mesa 25.0.7, and LTW) across Adreno, Mali/Immortalis, and Xclipse GPUs.
* Keeping Vulkan/Turnip driver compatibility and authentication integrations up to date.

Feedback and suggestions are welcome via this fork's [issue tracker](https://github.com/itzfelixv/PojavLauncher/issues).

# VoidX Launcher

A Minecraft: Java Edition launcher for Android, with a purple-and-black look and performance tools for low-end phones.

> **Unofficial Modified Version.** VoidX is based on [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2) by MovTery and contributors, which uses the [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) engine. VoidX is not affiliated with or supported by the ZalithLauncher team, Mojang or Microsoft. Minecraft is a trademark of Mojang AB.

## What VoidX adds

- VoidX purple, black, white and light-purple theme, name and icon.
- **Performance presets** (Potato, Balanced, Quality) in Settings > Game. They set memory, JVM flags, render resolution and sustained performance mode. Results depend on the device; nothing here promises a frame rate.
- **Install performance pack** in each version's settings. Installs Sodium or Embeddium, Lithium, FerriteCore, ImmediatelyFast and Entity Culling from Modrinth when a build exists for that version and loader. Files are checked against Modrinth's SHA-1 hashes.

Everything else (accounts, version downloads, loaders, renderers, controls) comes from ZalithLauncher2.

## Building

Requirements: JDK 17 or newer, Android SDK (min API 26). Push to GitHub and the included workflow builds an APK, or build locally:

```bash
./gradlew assembleDebug
```

Microsoft sign-in needs your own Azure app registration. Set the client ID the same way upstream documents for forks.

## No game files

VoidX never bundles Minecraft. The game, libraries and assets are downloaded from Mojang's official servers at runtime.

## License and credits

VoidX is released under the **GNU General Public License v3.0** (see `LICENSE`). Upstream copyright notices are kept in every source file.

This modified version follows the additional terms upstream sets under GPLv3 section 7:

1. The name does not include the original name or its abbreviation, and it is marked as an unofficial modified version on the home screen.
2. Copyright notices are not removed.
3. Upstream's proprietary User Agreement and Privacy Policy are not included.

The original English README is kept as `README_UPSTREAM.md`.

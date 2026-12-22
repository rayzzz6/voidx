# VoidX Launcher

A Minecraft: Java Edition launcher for Android with a purple glass look and tools for low-end phones.

> **Unofficial modified version.** VoidX is based on [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher),
> which is based on [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher). It is not affiliated with
> or supported by those projects, Mojang or Microsoft. See `NOTICE-VoidX.md`.

## Status
Early development. This branch rebuilds VoidX on the MojoLauncher engine so newer Minecraft versions can run.

## Build
GitHub Actions builds a debug APK on every push (artifact `VoidX-debug-apk`).
Local build needs JDK 17, the Android SDK and NDK 29: `gradle :app_mojo:assembleFullDebug`.

## License
LGPL v3. Original copyright notices are kept. No Minecraft files are bundled.

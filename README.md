# VoidX Launcher
Mobile Minecraft: Java Edition launcher for Android. Forked from ZalithLauncher (GPLv3).
Licensed GPLv3. Not affiliated with Mojang or Microsoft. No game files are bundled.

## Adding the upstream base
    git submodule add <ZalithLauncher repo URL> upstream/zalith
Upstream's native layer (JNI) is reused as-is; VoidX adds new Compose modules.

## Microsoft login setup
1. Azure Portal > App registrations > New registration, audience "Personal Microsoft accounts only".
2. Authentication > enable "Allow public client flows".
3. Add the Application (client) ID as the GitHub secret `MS_CLIENT_ID` (and `MS_CLIENT_ID=...` in local gradle.properties).

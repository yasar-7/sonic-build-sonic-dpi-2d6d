# SONIC DPI MANAGER — Shizuku authorization fix

## Root cause found in the supplied project

The original project had no Shizuku API/provider Gradle dependencies, no `ShizukuProvider` declaration in `AndroidManifest.xml`, and its Permission Centre action only opened the Shizuku manager app. The old engine used reflection and never called `Shizuku.requestPermission()`.

## Changes made

- Added official `dev.rikka.shizuku:api:13.1.5` and `dev.rikka.shizuku:provider:13.1.5` dependencies.
- Added the official exported `ShizukuProvider` declaration with the documented authority and permission.
- Replaced reflection-based status and process invocation with the official Shizuku API.
- Registered sticky binder-received and binder-dead listeners.
- Added an actual `Shizuku.requestPermission()` flow and result listener.
- Connected the existing Permission Centre Shizuku row to that request flow.
- Refreshes the app's Shizuku status and reports the real result after the user responds.
- Kept the existing applicationId, UI layout, and other application modules unchanged.

## How to build

Run from the project root with a working JDK and internet access:

```bash
./gradlew :app:assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The supplied environment could not download Gradle 9.3.1 because external network access was unavailable, so a successful compile/APK build could not be verified here. Build and test this ZIP in GitHub Actions or a local Android/Gradle environment before installing.

## Device test

1. Install/start Shizuku using Wireless debugging.
2. Open SONIC DPI MANAGER.
3. Go to Settings → Permission Centre → Shizuku Authorization.
4. Tap the Shizuku Authorization row.
5. Approve SONIC in the Shizuku permission dialog.
6. Confirm the app shows `GRANTED` and SONIC appears in Shizuku's authorized-app list.
7. Only then test DPI read/apply/restore.

If the permission dialog still does not appear, check the app's diagnostic output and confirm the merged manifest contains `${applicationId}.shizuku` provider authority.

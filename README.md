# DroidVibe Customizer

Native Android customization app with two main sections.

## Sections

- Winter: system-wide snowfall and frost overlays, detailed effect controls, auto-start, battery saver and winter widgets.
- Main: a lightweight DroidVibe home screen with an installed-app grid, app search, adjustable grid columns, icon size, icon transparency, app labels and background styles.

## Home screen setup

Open the Main section, configure the desktop and choose DroidVibe in Android's Home app settings to use it as the default home screen. The launcher lists apps that expose a standard Android launcher activity.

## Build

Pushes to main trigger the GitHub Actions Android build. The workflow uploads the debug APK and a SHA-256 checksum as downloadable artifacts.

## Android limitations

Winter overlays require the user to grant the Android "Display over other apps" permission. Some protected system surfaces cannot be covered. The Main section customizes the DroidVibe launcher; it does not replace MIUI's lock screen, notification shade, or other protected system UI.

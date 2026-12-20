# DroidVibe Winter

A native Android winter-atmosphere customizer.

## Planned features
- System-wide snowfall overlay (where Android permits overlays).
- Frosted screen edges and corner patterns.
- Snow accumulation and optional clearing animation.
- Independent effect controls and performance settings.
- Home-screen widgets for quick toggles.
- Dark navy / ice-blue UI with green ON indicators.

## Build
Pushes to `main` trigger the GitHub Actions Android build. The workflow uploads the debug APK and a SHA-256 checksum as downloadable artifacts.

## Important Android limitations
The overlay requires the user to grant the Android "Display over other apps" permission. Some protected system surfaces, including secure windows and some lock-screen elements, cannot be covered.
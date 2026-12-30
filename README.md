# Photo Widget Studio

Shaped photo and collage widgets for the Android home screen. Kotlin, Jetpack Compose, Android 10+.

## Get the APK

**GitHub (works from a phone):** upload this folder's contents to a new repository, keeping the
`.github` folder. Open Actions, wait for "Build APK", then download `PhotoWidgetStudio-apk`,
unzip it and install `app-debug.apk` (allow installs from your browser or file manager).

**Android Studio:** open the folder, let it sync, press Run.

## Add a widget
Save a design, then tap "Add ... widget". Or long-press the home screen, tap Widgets,
choose Photo Widget Studio and pick your design.

## How it works
- `render/` draws every design into a bitmap; the app preview and widget share it.
- `widget/` holds four resizable AppWidget providers (1x1, 2x2, 3x3, 4x2), the chooser and pinning.
  Widgets use the classic AppWidget/RemoteViews API because each one is a single image.
- `data/` stores designs as JSON and downscaled photo copies in private storage.

## Behaviour to know
- Each widget links to one saved design. Use Duplicate to vary a design for a second widget.
- The "1x1" etc. sizes are launcher grid cells; exact dimensions differ by phone.
- Debug APKs from separate CI runs have different signing keys, so uninstall before installing a
  newer build (this deletes saved designs). Use your own signing key to avoid that.

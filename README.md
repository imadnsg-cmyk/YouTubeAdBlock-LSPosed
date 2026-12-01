# YouTube Background Player

An unofficial Android app that opens YouTube's mobile website in a WebView and
adds Android media playback controls while a video is playing. It is a normal
Android app: it does not use LSPosed, root, or code injection into the official
YouTube app.

## What it does

- Opens YouTube's mobile website and lets you search for songs and videos.
- Starts an Android media-playback foreground service after web playback begins.
- Shows the detected title and Play/Pause control in the media notification and
  lock-screen controls.

## Important limitations

- This is a separate web player. It does not enable background playback inside
  the official YouTube app.
- Background playback depends on YouTube's website, Android WebView, and device
  power-management behavior. YouTube may change or restrict its web playback.
- Google-account sign-in may be unavailable inside an embedded WebView. Use the
  website only where it permits access.
- The app does not block ads or download audio/video.

## Build

Pushes to `main` and manual workflow runs build a debug APK with GitHub Actions.
The APK is attached to the completed **Build APK** workflow run.

To build locally, open the project in Android Studio or run:

```sh
gradle assembleDebug
```

The app requires Android 9 (API 28) or newer.

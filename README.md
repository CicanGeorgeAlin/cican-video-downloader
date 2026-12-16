# CICAN VIDEO DOWNLOADER

A free Android app project by CICAN.

## Project goals

- Paste a supported public video URL or share a link into the app.
- Inspect available video information and formats.
- Download content the user is authorised to save.
- Show progress and clear errors.
- Save completed files to the Android Downloads collection.
- No account, subscription, or paid processing server.

The app will not bypass DRM, private-content restrictions, paywalls, or access controls.

## Current status

**Milestone 1 — Android foundation:** in progress.

The first build establishes the Kotlin/Jetpack Compose app, dark CICAN interface, clipboard paste, and Android share intents. The analysis and download engine is not connected yet; the current Analyse button is deliberately an honest placeholder.

## Build

The GitHub Actions workflow builds a debug APK in the cloud. Open the Actions tab, select the Android APK workflow, and download the generated artifact when the run succeeds.

## Technical direction

- Kotlin
- Jetpack Compose
- Android SDK
- GitHub Actions
- yt-dlp-compatible Android extraction engine (dependency and licence compatibility review required)

## Licence

The application source will receive an explicit licence after the extraction dependency and its redistribution obligations have been reviewed. Third-party components retain their own licences.

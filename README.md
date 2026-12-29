# Streaming Converter

An Android app that opens music links from other streaming services in the one you use.

- Pick your services. Links from the others are handled by the app.
- Links are looked up on [song.link](https://song.link). One match opens straight away; several give a choice.
- Without a match you can search your service, open TIDAL's share page or the song.link website, or report the problem.
- Share a song or album link to the app to pass on its song.link address.

Requires Android 12 or newer.

## Install

1. Download the `.apk` file from the latest [release](../../releases) and open it on your phone. Allow your browser to install apps if asked.
2. Open the app and pick your services.
3. Tap **Open settings**, then **Add link**, and tick the listed domains.
4. If an app for another service is installed, turn off **Open supported links** for that app.

## Limitations

The links are read from song.link's web pages, because Odesli's public API has been retired. This can break without notice, and Spotify, Apple Music, YouTube Music and SoundCloud links are often missing.

## Build

Open the folder in Android Studio, or run `./gradlew assembleDebug`.

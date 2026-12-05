# Grab

All-in-one media downloader for Android. Paste or share any link: direct file links download straight from the source, community cobalt servers handle the rest, and YouTube / Instagram (plus anything the servers can't handle) are extracted on the phone itself with the yt-dlp engine, which the app downloads from inside the app on first launch. No keys, no accounts, no servers of your own needed.

## Features

- Tiny app (~4 mb): the ~51 mb engine downloads from inside the app on first launch, one-time setup, survives app updates
- File thumbnails in the download queue and library
- One link field, one download button: the app figures out the type and grabs with your saved preferences
- Download queue: line up several links, they run one after another, each with its own progress card
- Whole-playlist grabs, embedded subtitles, and metadata + cover art tagging (settings > extras)
- Share a link to Grab and it starts downloading on its own
- Long-press Download to rip just the audio
- YouTube / Instagram and anything the servers can't handle extract on the phone itself (bundled yt-dlp); everything else tries community cobalt servers first
- Everything saves to Downloads/Grab, browsable in the in-app library

## Build

```
./fetch_deps.sh        # once
./build.sh 1.2 12      # version, versionCode
GRAB_NO_LIBS=1 ./build.sh 1.2 12   # lite app, no engine inside
./build_engine.sh      # the Grab Engine companion apk (libs + ytdlp only)
```

Needs: Android SDK (build-tools 34.0.0, platform android-34), JDK 17. Keystore and signing.properties are not in this repo.

# Grab

All-in-one media downloader for Android. Paste or share any link: direct file links download straight from the source, community cobalt servers handle the rest, and YouTube / Instagram (plus anything the servers can't handle) are extracted on the phone itself with a bundled yt-dlp engine. No keys, no accounts, no servers of your own needed.

## Build

```
./fetch_deps.sh        # once
./build.sh 0.5 5       # version, versionCode
```

Needs: Android SDK (build-tools 34.0.0, platform android-34), JDK 17. Keystore and signing.properties are not in this repo.

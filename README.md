# StreamTV — Android IPTV player (prototype)

Kotlin + Jetpack Compose IPTV player for public M3U/M3U8 playlists.

## Features in this prototype
- Six IPTV-org sources: global, Brazil, Portuguese, news, sports, documentaries.
- Manual HTTPS M3U/M3U8 import.
- M3U metadata parsing: tvg-id, tvg-logo, group-title.
- Channel consolidation by tvg-id or normalized name.
- Distinct source count, search, category filters, favorites, logos and ExoPlayer playback.
- GitHub Actions workflow builds a debug APK artifact.

## Build
JDK 17, Android SDK 36, Gradle 8.13: `gradle --no-daemon assembleDebug`.
APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Not yet implemented
EPG/XMLTV, Google Cast integration, periodic background refresh, and persistence of aggregated channel/source data. Playlist refresh occurs at startup or manually; favorites persist locally.

Streams are provided by upstream sources; availability, geographic restrictions, authentication and rights vary. The app does not host or proxy streams.

## Sources
- https://iptv-org.github.io/iptv/index.m3u
- https://iptv-org.github.io/iptv/countries/br.m3u
- https://iptv-org.github.io/iptv/languages/por.m3u
- https://iptv-org.github.io/iptv/categories/news.m3u
- https://iptv-org.github.io/iptv/categories/sports.m3u
- https://iptv-org.github.io/iptv/categories/documentary.m3u

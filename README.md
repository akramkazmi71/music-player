# SonicFlow

SonicFlow is an offline-first Android music player. It reads audio from Android's
MediaStore and uses Android Media3 for playback. The app does not require an
account, internet access, paid SDK, or paid API.

The playback queue, shuffle/repeat modes, current song, and playback position
are saved locally with Preferences DataStore and restored against the next
MediaStore scan.

Favorites, playlists, listening statistics, and app-local song metadata edits
are stored in Room. Metadata edits change how a song appears in SonicFlow; they
do not overwrite the source audio. For MP3 songs, the details editor can export
a new tagged copy with updated title, artist, album, year, and track number.
ID3v2.3/v2.4 unrelated frames and audio bytes are preserved; unsupported tag
features are reported rather than silently rewritten.
Library's **Potential duplicates** view groups tracks with matching normalized
title and artist, duration within one second, and matching file size when both
sizes are known. Each suggestion can be checked on demand using a streaming
SHA-256 comparison to identify byte-identical copies. These are review
suggestions only; SonicFlow never deletes tracks automatically.

Playlists can be imported from and exported to UTF-8 M3U/M3U8 files. Exported
tracks use local media file paths when Android exposes them and MediaStore
content URIs otherwise. Import matches those locations to the scanned library
and skips unresolved or duplicate tracks. Use the Android document picker to
choose files; SonicFlow does not request broad storage access.

Folder preferences are stored locally: bookmark folders, hide excluded folders
and descendants from library browsing, and persist the include-subfolders
choice for folder playback. Folder selections can also be saved as playlists.
Now Playing provides independent Media3 playback-speed and pitch controls
(0.5×–2×); both settings persist locally and are restored on the next launch.
The Now Playing screen offers 15-, 30-, and 60-minute sleep timers; the timer
runs in the MediaSession playback service and can be cancelled there.
Local MediaStore album artwork is loaded asynchronously in the library and Now
Playing screens, with a lightweight placeholder when artwork is unavailable.
Choose an image from the song details editor to set a per-album artwork
override; the image is size/dimension checked and stored privately without
writing to the music file.
Lyrics can be imported from local LRC or plain-text files, edited in-app, and
stored per MediaStore song ID; timed LRC lines follow playback and scroll automatically.
Synced lyrics can be manually adjusted in 0.5-second steps, up to 10 seconds
early or late, with the offset saved per song and included in library backups.
The Lyrics screen can also read plain or synchronized lyrics from an MP3's ID3
metadata after an explicit user action; the extracted text is previewed before
being saved locally, and the audio file is never modified.
Smart Shuffle's recently-played exclusion window is configurable (1, 3, 7, 14,
or 30 days) in Settings and applies when a new shuffle cycle is generated.
Home also groups music with no activity in the last 90 days into **Forgotten
music**; never-played tracks use their MediaStore added date, and unknown dates
are excluded.
Settings expose a five-band equalizer, bass boost, and virtualizer through
Android audio effects. Availability and effect ranges vary by device; SonicFlow
reports when the active playback device cannot apply a requested effect.
Settings can export and restore a versioned JSON library backup through Android's
document picker. Backups include favorites, playlists and order, playback
history, listening statistics, folder preferences, metadata edits, and lyrics.
Restore validates the complete file and asks before atomically replacing those
Room records; malformed files or database failures do not partially replace the
library. Audio files and Preferences DataStore settings (including playback
position, shuffle preferences, speed/pitch, audio effects, and appearance) are
not included. Since library entries use MediaStore song IDs, restoring is
intended for the same device and media library. Backup files larger than 20 MB
are rejected.
Optional online lyric search uses LRCLIB only after you tap **Find online**.
Matches are previewed before saving, attributed to LRCLIB, and cached locally;
the client identifies itself and honors LRCLIB retry-after responses. No lyrics
requests occur during playback. See the [LRCLIB API documentation](https://lrclib.net/docs).
Optional MusicBrainz recording lookup is only started from the song metadata
editor. Search results show recording/release identifiers and confidence before
you explicitly apply them; accepted metadata is stored as a local override.
Requests identify the client, are spaced to respect MusicBrainz's one-request-
per-second limit, and successful results are cached for the running session.
See the [MusicBrainz API documentation](https://musicbrainz.org/doc/MusicBrainz_API).
After an accepted recording with a release ID, SonicFlow optionally fetches
front-cover artwork from the Cover Art Archive. Image files are size/type
checked and cached locally for library and Now Playing artwork.
The playback service also exposes a browsable Media3 library for Android Auto:
local songs, albums, and title/artist/album search are available through the
standard media-browser interface. Vehicle UI behavior requires validation with
a compatible Android Auto host.
A resizable home-screen widget displays the current track and provides play/pause,
next-track, and app-launch controls; it follows playback metadata from the
MediaSession service.

## Build and run

Open this directory in Android Studio and sync the Gradle project, or run:

```shell
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Install the debug APK on an Android 8.0+ device or emulator. Grant the audio
permission when prompted so SonicFlow can scan music stored on the device.

The shuffle engine and its deterministic unit tests live under
`app/src/main/java/com/sonicflow/music/domain/shuffle` and
`app/src/test/java/com/sonicflow/music/domain/shuffle`.

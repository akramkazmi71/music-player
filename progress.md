# SonicFlow project progress

This file is the handoff point if the development chat/session is lost. Keep it
updated as work is completed; treat `prompt.txt` as the full product
requirements.

## Current state

- **UI redesign (2026-11-14):** Introduced persisted Dark, AMOLED Black, Light,
  Neon, and System appearance presets while keeping the selected accent color
  for non-Neon themes. Rebuilt the app color schemes with higher-contrast
  surfaces and clearer primary actions. Navigation now includes a persistent
  artwork mini-player with play/pause and next controls. Home has a focused
  collection hero and clearer library actions. Now Playing is artwork-led,
  surfaces queue-cycle progress, and groups shuffle/repeat and listening tools
  into distinct cards. Queue rows now pair artwork with the active-track state,
  and the empty queue explains how to start a session. Settings theme choices scroll on narrow screens. The
  left/right balance setting is now wired from persisted preferences through
  the Media3 custom command to its existing Settings control.
- **Verification:** `assembleDebug` and `testDebugUnitTest` pass using the
  locally cached Gradle distribution and dependencies. Device smoke testing
  could not run because the ADB daemon could not bind its local socket in this
  environment at that time. On 2026-11-14, the debug APK was installed over USB
  on the SM-S911B (`RZCX50GSEPA`), launched with Android's launcher intent, and
  its process was confirmed running. Recent Android logs showed no launch crash.

- The Android app project exists in this repository as a single Kotlin/Compose
  application module (`com.sonicflow.music`, min SDK 26).
- **Device smoke test (reported by user):** the app opens on a mobile device and
  can load MP3 files from local storage. This is user-reported, not independently
  reproduced in this development environment.
- **Local verification:** `./gradlew testDebugUnitTest assembleDebug
  compileDebugAndroidTestKotlin` passes after the current implementation.
- **Device verification:** connected Room, MediaSession sleep-timer, and other
  instrumentation coverage is run on the connected SM-S911B. The latest debug
  build, including service-owned listening stats, artwork, missing-playlist
  handling, lyrics, and configurable Smart Shuffle, installed successfully and
  launched on SM-S911B. The process remained alive; recent logs contained no
  crash or database migration error.
- **Latest device verification:** the audio-effects, Cover Art, duplicate
  review, MediaLibrary browsing, widget, speed/pitch, and manual album-art
  changes pass all 30 connected Android tests on SM-S911B (Android 17).
  MediaBrowser tests verify the library root, categories, and MediaStore-backed
  song listing. Widget provider metadata, playback parameter persistence,
  Media3 parameter control, and valid/corrupt artwork import are covered.
  Vehicle UI and manual launcher widget controls have not been exercised.
- **Latest build/device check:** after adding MP3 tag-copy export, unit tests,
  Android-test compilation, and debug APK assembly pass; all 30 connected
  Android tests pass on SM-S911B (Android 17). The current APK was installed
  and launched, and the app process remained alive. The document-picker export
  has not yet been manually exercised on a real MP3.
- Fixed the MediaStore duration-filter SQL literal (`1_000` was rejected by
  Android's strict SQL tokenizer); rebuilt and reinstalled on the connected
  SM-S911B, then relaunched and confirmed the error no longer appears in recent
  device logs.
- MediaStore genre scanning now maps genre memberships to stable song IDs, and
  Library supports genre search/grouping and playing a genre in title order.
  `./gradlew testDebugUnitTest assembleDebug` passes. Genre behavior still needs
  verification against real device library metadata.
- Playlist management now supports rename, delete, song removal, and ordered
  song moves. Missing MediaStore tracks remain visible as unavailable entries
  and can be removed explicitly; playlist playback skips unavailable entries.
  Adds are duplicate-safe and list edits run transactionally. Instrumented DAO
  coverage validates add/deduplicate/reorder/remove/rename/delete behavior.
- Library now has dedicated Favorites, Recently Played, Recently Added, and
  Most Played sections in addition to Songs, Albums, Artists, and Genres.
- Playlist import/export supports UTF-8 M3U/M3U8 with `#EXTINF` metadata,
  Android document pickers, unique-track imports, local-path matching, and
  content-URI fallback. Export writes file paths when MediaStore exposes them.
  Codec tests cover BOM/CRLF, comments, optional metadata, and round trips.
- **Device verification:** `./gradlew connectedDebugAndroidTest` passed all
  nine tests on the connected SM-S911B (Android 17), including Room migration,
  playlist, lyrics, sleep timer, and playback-session persistence tests.
  The latest debug APK was installed and launched; no app crash or database
  migration error appeared in the inspected launch logs. The Android file-picker
  flows and artwork rendering against the device collection have not yet been
  manually exercised.
- Room schema v7 stores per-folder subfolder playback preference, bookmarks,
  exclusions, lyrics, and lyrics-source attribution. Exclusions hide matching folders
  and their descendants from regular library browsing while preserving saved
  items and playback queues.
  Bookmarks can be filtered in Folders, folder subfolder choices persist, and
  a selected folder can create a playlist.
- Now Playing exposes shuffle mode cycling and sleep timer presets (15/30/60
  minutes, with cancellation). The timer is scheduled in the playback service
  and pauses the player even when the activity is backgrounded.
- ExoPlayer is configured to manage Android audio focus and pause on audio
  becoming noisy (for example, wired-headphone removal); phone-call and other
  real interruption behavior still needs manual device validation.
- Playback Effects settings now persist and control a five-band equalizer,
  BassBoost, and Virtualizer on the Media3 service's audio session. Values are
  clamped to supported device ranges; unsupported effects are surfaced in
  Settings rather than crashing playback. Device-only audio support remains
  hardware-dependent and the phone UI has not yet been exercised manually.
- Library's Potential duplicates view groups tracks with the same normalized
  title/artist, duration within one second, and matching file size when sizes
  are both known. It is intentionally a review-only suggestion list and never
  removes audio files. Unit tests cover matching, mismatched sizes/durations,
  unknown sizes, and duplicate MediaStore IDs. Each candidate group can now be
  checked on demand using streaming SHA-256 hashes; exact matches are reported
  without deleting or changing files.
- The playback service now implements Media3 MediaLibraryService and exposes a
  MediaBrowser tree for All songs, Albums, album contents, and text search.
  MediaStore scans run on a worker executor, results are paged, and a content
  observer invalidates the cache after library changes. MediaBrowser
  instrumentation coverage verifies root/category discovery; Android Auto
  vehicle UI and real playback controls still need in-car/device validation.
- A resizable home-screen playback widget displays the current title/artist and
  offers play/pause, next, and app-launch controls. It connects through the
  Media3 controller and receives active playback metadata/state updates from
  the service. Its provider/resource registration and size/category settings
  are device-tested; actual launcher placement and button behavior have not
  been manually exercised.
- Now Playing exposes independent playback speed and pitch controls from 0.5×
  to 2×. Both values are validated and saved in Preferences DataStore, restored
  when the MediaController connects, and applied via Media3 PlaybackParameters.
  Unit tests cover bounds; connected tests cover DataStore round-trip and
  controller parameter acceptance.
- Library's song details editor now supports selecting per-album artwork from
  the Android document picker. Selected files are copied into private storage,
  limited to 20 MB and 100 megapixels, decoded before replacement, and
  downsampled when displayed. The user's image takes priority over downloaded
  and MediaStore artwork; the audio file is not modified. Connected tests cover
  valid and invalid image handling.
- The song details editor can export edited MP3 metadata (title, artist, album,
  year, and track number) to a new document while leaving the source audio
  untouched. ID3v2.3/v2.4 unrelated frames and audio bytes are preserved;
  unsupported unsynchronization, extended headers, footers, and tag revisions
  produce explicit errors. Unit tests cover untagged MP3 input, v2.3 replacement,
  preservation of other frames/audio, and unsupported-tag rejection. Manual
  document-picker validation remains outstanding.
- Playback startup reconciles the saved queue with the scanned MediaStore
  catalog, removes tracks that disappeared, and clears stale persisted sessions
  when the queue becomes empty. Player decode/open errors remove the failed
  track from the active queue and report the failure.
- Listening-time measurement now belongs to the playback service rather than
  the activity, so background playback is counted. A monotonic-clock tracker
  accounts time per song, flushes periodically and on pause/track change, and
  has unit coverage for pauses, transitions, missing IDs, and clock anomalies.
- MediaStore album artwork now loads asynchronously in song rows, album cards,
  and Now Playing. Missing artwork falls back to a compact placeholder, and
  image decoding is downsampled to limit memory use.
- Local lyrics can be imported from LRC or plain-text documents and persist by
  stable song ID and edited in-app. LRC parsing supports multiple timestamps
  per line, automatic current-line highlighting/scrolling, and manually
  adjustable timing (0.5-second steps within +/-10 seconds). Room v5 added the
  lyrics table, v6 added provider attribution, and v7 adds the timing offset;
  parser and DAO/migration tests cover the behavior.
- The Lyrics screen can explicitly read ID3v2.2-v2.4 USLT/ULT plain lyrics and
  millisecond-timestamp SYLT lyrics from the current MP3. Results are previewed
  before replacing saved lyrics; reads are bounded to 8 MB and audio files are
  never modified. The parser rejects unsupported unsynchronization and malformed
  tags and has unit coverage for plain, synced, missing, and invalid frames.
- Home includes a **Forgotten music** collection for tracks with no listening
  activity in 90 days. Never-played songs use MediaStore's added timestamp,
  songs with playback history use their last-played timestamp, unknown added
  dates are omitted, and the collection can be played as its own queue.
- Smart Shuffle's recently-played exclusion interval is configurable from
  Settings (1/3/7/14/30 days) and persists in Preferences DataStore. Changing
  the interval intentionally leaves the current queue unchanged and applies to
  subsequent cycles; a shuffle-engine regression test covers the behavior.
- LRCLIB lookup is explicitly user-triggered, uses track title/artist/album and
  duration for matching, previews before saving, and stores the provider source
  alongside lyrics. The client sends an identifying User-Agent, limits response
  size, serializes requests, and honors 429/503 Retry-After delays without
  automatic retries. Network access is not used by playback.
- MusicBrainz recording search is now available from Library's metadata editor
  only when explicitly requested. It previews title/artist/release/date, match
  score and MusicBrainz IDs before confirmation; accepted metadata is saved as
  a local override. Requests carry the identifying User-Agent, are serialized
  at one per second, cap responses, and cache successful search results for the
  running session. Connected instrumentation tests cover query/result parsing,
  rate spacing, HTTP errors, and caching. Cover Art Archive retrieval is still
  wired to accepted recordings with release IDs: front cover images are
  explicitly fetched, bounded, validated, stored in app-private cache, and
  displayed ahead of MediaStore artwork. Cover Art Archive instrumented tests
  cover download/cache, missing art, invalid IDs, and non-image responses.
- Settings can export/restore a versioned JSON library backup via the Android
  document picker. The backup covers favorites, playback history, playlists and
  order, metadata overrides, listening statistics, folder preferences, and
  lyrics. Restore validates before showing an explicit replacement prompt and
  applies Room changes transactionally; export reads from one consistent Room
  snapshot. Codec, full-table round-trip, malformed-input, and transaction
  rollback instrumentation coverage is added. Build, unit tests,
  Android-test compilation, and all 20 connected Android tests pass; the
  updated APK was installed and launched on SM-S911B.
  The 20 MB bounded backup excludes audio files and Preferences DataStore
  settings (including playback state and theme); because records use
  MediaStore IDs, it is intended for use with the same device/library.
- Timed lyrics can now be manually shifted earlier or later in 0.5-second
  increments (within +/-10 seconds). The offset persists with each song's
  lyrics, affects active-line highlighting and auto-scroll, survives v6-to-v7
  migration, and is preserved in versioned library backups.

## Work already present

- Initial Android/Compose project, Material 3 theme, navigation, and Home,
  Library, Settings, and Now Playing screens.
- Runtime audio permission request and MediaStore library scan, ordered by
  title; title, artist, album, duration, album ID, genre, file location, size,
  date added, year, track number, and local content URIs are loaded where
  MediaStore provides them.
- Media3 ExoPlayer-backed `MediaSessionService`, connected from the activity;
  basic play/pause, next/previous, seek, playback notification/session
  integration, and headphone-unplug handling are wired.
- Shuffle engine has Sequential, Pure, and Smart modes, stable song IDs,
  queue/cycle state, repeat modes, queue add/play-next/remove operations, and
  deterministic tests for cycle uniqueness, mode switches, queue edits, repeat
  behavior, and snapshots.
- Playback session snapshot (queue, index, mode, cycle, history timestamps,
  repeat mode, position, and playing state) is serialized with Preferences
  DataStore, round-trip tested, and restored against the scanned library.
- Shuffle progress on Now Playing shows completed/total, remaining, and cycle
  counts; a regression test covers the count transitions.
- Room schema v7 persists favorites, playback history, playlists, user-edited
  song metadata, per-song play counts/listened duration, and local lyrics.
  A v2-to-v3 migration seeds play counts from playback history without
  deleting history; v3-to-v4 adds folder preferences and v4-to-v5 adds cached
  lyrics; v5-to-v6 adds source attribution, and v6-to-v7 adds lyric timing
  offsets. Migration tests cover the upgrades.
- Song display metadata overrides are applied after MediaStore scans and can be
  edited from Library without changing the underlying audio file. Listening
  totals are stored locally and shown on Home.
- Favorite toggles are available on Home and Library song rows; media item
  transitions and listening-duration samples are stored locally.
- Library includes Songs, Albums, Artists, and Genres sections. Search includes
  title, artist, album, and genre.

## Remaining work, recommended order

1. **Harden playback/session correctness:** verify process restoration,
   validate repeat-all and shuffle transitions on device,
   verify actual timed pause behavior in background, and exercise service-owned
   listening statistics during a real background playback session.
2. **Complete folder/library behavior:** verify genre metadata and folder
   filtering against the device collection; add SAF-backed user-selected
   folders if MediaStore access is insufficient.
3. **Complete playlist/library features:** cover remaining metadata/library
   edge cases and test playlist removal after rescans on device.
4. **Complete playback features:** validate interruptions/audio focus and
   background statistics; left/right balance, ReplayGain/normalization,
   crossfade, and gapless behavior are not fully implemented or device-verified.
5. **Complete optional requested functionality:** home-screen widget manual
   launcher/control verification. Android Auto's MediaLibrary service and
   browsing tree are implemented, but vehicle UI/playback and end-to-end
   session restoration need validation.
   Library backup/restore is implemented; its connected-device file-picker
   flow still needs manual verification.
6. **Complete editing and library maintenance:** album art and metadata can be
   overridden app-locally; MP3 tags can be exported to a new copy. Manually
   validate the tag export document-picker flow and behavior on varied MP3s.
   Duplicate detection first narrows candidates by MediaStore metadata,
   duration, and file size; user-triggered SHA-256 comparison verifies exact
   content within each candidate group.
7. **UI/UX refinement:** full redesign and category Settings routes are
   implemented, and connected tests pass. Finish manual Now Playing, playback
   state, theme persistence, and notification checks on an unlocked device;
   continue checking varied screen sizes and secondary dialogs.
8. **Release readiness:** empty/large-library and missing-file tests, permission
   and playback interruption tests, debug/release builds, and full target-device
   verification.

## Important constraints

- Essential library and playback functions must remain offline; online
  integrations are optional and must not run during ordinary playback.
- Do not request `MANAGE_EXTERNAL_STORAGE`; prefer MediaStore and the Storage
  Access Framework where needed.
- Do not claim device behaviors are verified unless tested on a device.
- Preserve the shuffle guarantee: no duplicate song in a cycle, keep the
  current/played prefix when enabling shuffle, and restore the saved queue
  rather than generating a new cycle after restart.
- The current Room schema is version 7. Song metadata edits are app-local
  overrides; the MP3 tag editor writes only to a newly exported copy, never in
  place. Listening duration is measured during active playback and flushed
  periodically; background playback-duration behavior still needs verification.
- Shuffle mode can be changed from both Library and Now Playing; the Now
  Playing advanced controls are grouped in a bottom sheet.

- **Full interface redesign (2026-11-14):** Read the attached
  design brief together with `prompt.txt` and this handoff. Audited the current
  Home, Library, Folders, Playlists, Queue, Now Playing, Lyrics, and Settings
  flows plus song actions, metadata/lyrics/playlist dialogs, and navigation.
  Defined the “Afterglow” visual direction: botanical lime and ink surfaces as
  the default, with complete Midnight, Obsidian, Aurora, Ultraviolet, Pure
  Black, Pistachio, Paper, Material You, and System palettes. Theme switching
  remains DataStore-backed. The Settings appearance section previews each
  palette, system bars follow the selected surface brightness, and the shell
  uses five primary destinations, a responsive navigation rail, and an animated
  mini-player/queue entry point. Song actions are
  consolidated into contextual menus to keep track rows usable on phones.
- **Implementation status:** New Home hero, collection quick links, artwork
  shelves, library song action menu, folder cards/detail controls, playlist
  cover cards/context menu, and lyric follow-along layout are implemented. The
  player now includes favorite/queue entry points and system volume control.
  Theme container surfaces explicitly follow each palette, preventing inherited
  Material purple surfaces. On 2026-11-14, offline `assembleDebug`,
  `testDebugUnitTest`, and Android test compilation passed; all 30 connected
  instrumentation tests passed on SM-S911B (Android 17). The debug APK was
  installed and launched successfully on the USB-connected phone. On-device
  Home and Settings appearance were visually inspected; theme selection updated
  the palette immediately. At that check, the phone showed zero indexed tracks
  and was awaiting audio permission. After reinstalling the artwork update, the
  Home screen displayed 62 indexed tracks; the synthetic fallback art was
  visually inspected on the feature panel and recently-added row. End-to-end
  playback with artwork has not been verified in this check.
- **Artwork visual update (2026-11-14):** Missing album art now uses a locally
  generated, identity-stable sleeve treatment with one of eight vivid gradient
  palettes, translucent geometry, and a size-aware initial. This is applied
  consistently anywhere `AlbumArtwork` is used, including the Home feature
  panel, song rows, playlists, queue, and Now Playing, without network access.
  The existing optional artwork route remains available: a user-confirmed
  MusicBrainz release match can retrieve a front cover from Cover Art Archive;
  manually selected artwork also remains supported. `assembleDebug` passed and
  the new APK installed and launched on the connected SM-S911B. Its Home screen
  displayed 62 indexed tracks, and the new fallback was visually inspected
  there. Playback with a real track and remote cover retrieval remain untested
  in this update.
- **UX audit follow-up (2026-11-15):** Replaced the single long Settings page
  with an overview and dedicated Appearance, Playback, Notifications, Library,
  and About routes. Playback settings retain their persisted controls; Library
  backup and restore remain available in their own category. Added a user-
  triggered confirmation card for newly playing tracks, loading indicators,
  current-track play/pause buttons in song lists, and album-art content URIs on
  Media3 items used by the Android media session. Media3 current-item, playing,
  buffering, position, and duration state now update an observed Compose
  snapshot from session callbacks and a position sampler. Connected 30/30
  Android instrumentation tests passed on SM-S911B (Android 17); unit tests,
  Android-test compilation, and `assembleDebug` also passed on 2026-11-15. The
  final APK was reinstalled on the phone. Manual playback and notification
  checks were interrupted when Samsung's accidental-touch lock screen engaged;
  it was not bypassed. Real-device track-switch, notification-button, lifecycle,
  and final settings persistence scenarios still need a manual pass after the
  phone is unlocked.
- **Player and notification feedback (2026-11-15):** Simplified the full player
  so artwork, track details, seek, favorite, previous/play/next stay in view;
  shuffle/repeat, queue progress, volume, speed, pitch, and sleep timer now live
  in a single "More controls" sheet. Sleep timer choices use equally weighted
  buttons, and play/pause animates with a spring scale and icon crossfade. Home
  navigation explicitly pops the full-player route back to the Home destination.
  Added a dedicated monochrome Media3 small icon and a contextual Android 13+
  notification permission request on the first play attempt in an app run. ADB
  had shown the media session/notification record was active but
  POST_NOTIFICATIONS was set to ignore, explaining why the user could not see
  it. The phone's notification permission remains system/user controlled, and
  visual confirmation of the shade/status-bar presentation awaits unlock.
  `assembleDebug`, unit tests, and all 30 connected Android tests passed; the
  updated APK was installed on SM-S911B.
- **Visual motion pass (2026-11-16):** Reworked Now Playing toward an immersive,
  artwork-led listening surface. The background tint now changes smoothly with
  the selected track, album artwork transitions with a soft scale/fade and
  gently breathes during playback, and title/artist changes crossfade. The Home
  feature art now has a slow cinematic zoom, and navigation destinations use
  subtle directional slide/fade transitions. The build passed and the APK was
  installed on SM-S911B. The device is currently showing Samsung's lock screen,
  so this update could not be visually inspected on-device; the existing test
  suite was not rerun for this visual-only pass.
- **Queue selection, shuffle continuation, metadata search, and notification
  feedback (2026-11-16):** Queue rows are now tappable and start the chosen item
  within the current Media3 playlist, preserving its following order. When a
  shuffled queue reaches its end, the engine generates and plays the next
  unique shuffle cycle even when repeat-all is off; sequential repeat-off still
  ends normally. Added title cleanup for common filename/video suffixes and use
  it in MusicBrainz search (artist is optional when tags are blank/unknown) and
  media-session display. MusicBrainz remains an on-demand lookup from Library's
  "Find online metadata" action; matches are reviewed before applying. Search
  respects MusicBrainz's one-request-per-second guidance and existing cache.
  ADB showed POST_NOTIFICATIONS granted, but the active media notification was
  on Media3's importance-2 channel. Migrated to a normal-importance "Now
  playing" channel and made notification settings open that exact channel. After
  launch, ADB confirmed an active title-bearing media notification on the new
  channel at importance 3. `assembleDebug`, Android-test Kotlin compilation,
  and unit tests passed; the final APK was installed on SM-S911B. On-screen
  manual queue/notification checks still await unlocking the phone.
- **Library title visibility (2026-11-16):** Reduced SongRow horizontal padding and
  artwork footprint, tightened spacing, and reduced the play/favorite/actions
  icon sizes so the title receives the flexible width. Moved duration to the
  secondary metadata line to preserve it without stealing title space. Long
  titles now use Compose's marquee with a 2-second initial delay and loop; short
  titles remain stationary. `assembleDebug` passed and the APK was installed
  on SM-S911B.
- **Library row spacing refinement (2026-11-16):** Grouped the play, favorite,
  and actions buttons into a compact zero-gap cluster, removed their extra
  Material minimum-size expansion, reduced artwork to 42 dp, and tightened card
  padding/spacing. `assembleDebug` passed and the updated APK was reinstalled.
- **Metadata lookup discoverability (2026-11-16):** Added "Find online metadata"
  directly to a Library row's actions menu and made the song editor's content
  vertically scrollable so MusicBrainz results cannot sit below the dialog's
  clipped area. The result card shows its match score, title, artist, album,
  release date, and an explicit apply/discard choice. `assembleDebug` and
  `testDebugUnitTest` passed; the APK was installed on SM-S911B. Live MusicBrainz
  lookup success has not been verified on-device.
- **Compact screen chrome and resilient MusicBrainz retries (2026-11-17):**
  Reduced the persistent mini-player and mobile navigation height across screens.
  Folder detail now keeps only its title/count and playback actions visible; the
  three preference switches moved into a Folder options dialog, and the track
  list takes the remaining screen height. MusicBrainz now retries transient
  network failures and HTTP 408/429/5xx up to five attempts total, uses
  exponential backoff, honors numeric and HTTP-date `Retry-After` headers, and
  logs failures while preserving batch progress. Progress updates after every
  checked track. Added a retry recovery instrumentation case. `assembleDebug`,
  `testDebugUnitTest`, Android-test compilation, and all three focused
  MusicBrainz client instrumentation tests passed. The debug APK was installed
  again on SM-S911B after the connected test runner removed the app package
  during cleanup. That uninstall cleared app-local data; no SonicFlow export
  backup was found in Downloads/Documents. The device library can be rescanned,
  but prior app-local preferences, playlists, and metadata overrides may need
  restoring from an exported backup if one exists elsewhere. The phone was
  opened for a visual check: the compact bottom navigation renders correctly;
  the fresh install has no audio permission or indexed tracks yet, so the
  populated folder detail layout still needs checking after access is granted.
- **User workspace rebuild (2026-11-16):** Ran `assembleDebug` after the user's
  latest workspace changes (Gradle reported all tasks up-to-date), then installed
  the current debug APK on USB-connected SM-S911B. `adb install -r` succeeded.
- **Automatic library-wide metadata enrichment (2026-11-16):** Replaced the
  one-song-at-a-time metadata workflow with automatic MusicBrainz enrichment
  after a library scan. A persistent WorkManager task runs when internet is
  available, checks tracks that are missing an artist, album, or year, or have
  a filename-like title, and saves accepted metadata in the existing local Room
  metadata overrides. Shared preferences remember checked/enriched track IDs,
  so misses are not queried repeatedly; newly scanned tracks are still eligible.
  Automatic application requires a high-confidence match (score >=95 and exact
  normalized title; known artists must match, while missing artists require an
  unambiguous artist result). Progress and the number of updated tracks appear
  in Library. The worker respects MusicBrainz's one-request-per-second limit,
  processes in restartable chunks, and needs an internet connection. Therefore
  1,000 eligible tracks can take about 17 minutes of query time. `assembleDebug`,
  `testDebugUnitTest`, and `compileDebugAndroidTestKotlin` all passed, then
  `adb install -r` successfully installed the build on SM-S911B. On-device
  progress and live API matching have not yet been visually checked.

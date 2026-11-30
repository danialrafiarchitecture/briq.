# briq.

Native Android tablet-first movie, TV show, and anime streaming client (`com.briq.cinema`) built with Kotlin, Jetpack Compose, Material 3, Media3, Room, and Hilt.

## Key Features

- **Adaptive Tablet-First UI:**
  - Left vertical navigation rail on expanded screens (`>= 840dp`) and compact bottom dock on smaller viewports (`BriqAdaptiveNavigation`).
  - OLED black dark mode (`#000000`), warm paper light mode (`#FAF8F4`), `#FBD102` gold accents, and `Inter` typography.
  - Inline Hero YouTube trailer playback on Home (`HeroTrailerPlayer`), two-column tablet Settings (`SettingsScreen`), and `ListDetailPaneScaffold` on Title Detail (`TitleDetailScreen`).
- **Catalog & Unified Search:**
  - Movies and TV shows powered by **TMDB v3 API** (`TmdbApiService`).
  - Anime catalog powered by **AniList GraphQL API** (`AniListApiService`).
  - Unified search across All, Movies, Shows, and Anime (`SearchScreen`).
- **Hybrid Playback Engine:**
  - **Vidy WebView Player (`VidyWebViewPlayer`):** Loads `vidy.st` directly with a `<video>` JS runtime bridge (`VidyUrlBuilder`) providing 1-tap show/hide & 5-second lockstep auto-hide HUD, a top-center mini capsule (`PlayerHudOverlay`), custom subtitle file picker, and app-scoped exact timestamp autosave/resume (`?progress=`).
  - **Media3 ExoPlayer (`1.10.1`):** Optional Direct Stream playback (`Media3PlayerEngine`) with HLS/DASH support, video/audio/subtitle track picker, Chromecast handoff, and external display presentation.
- **Content-Aware Framing (`FIT`, `FILL`, `IMAX 1.90`):**
  - `FIT`: Preserves the original aspect ratio with zero crop.
  - `FILL`: Edge-to-edge full-screen cover with CORS-safe baked-in letterbox detection (no hardcoded double-zoom).
  - `IMAX 1.90`: Applied selectively to ultrawide (`> 1.96:1`) cinema content while leaving `16:9` TV shows and anime uncropped.
  - Player HUD, controls, and subtitles remain unscaled and uncropped across all framing modes.
- **Cinema & Hardware Controls:**
  - Netflix-style vertical edge sliders (`PlayerEdgeSliders`: left screen brightness, right media volume).
  - Picture-in-Picture (`BriqPipHelper`) with Play/Pause, Rewind 10s, and Forward 10s remote actions.
  - Background audio foreground service (`BriqPlaybackService`) and hardware keyboard shortcuts (`Space`, `Left`/`Right`, `Up`/`Down`, `F`, `P`, `A`, `M`, `Esc`).
  - Room-backed **Continue Watching** & **Watchlist** (`BriqDatabase`, `LibraryRepository`) with multi-title isolation and app-scoped persistence.

## Tech Stack

| Layer | Technology |
|---|---|
| Language & Build | Kotlin `2.2.21`, AGP `9.0.1`, Gradle `9.1.0`, KSP `2.3.6` |
| SDK Targets | `compileSdk = 36`, `targetSdk = 35`, `minSdk = 28`, JVM `17` |
| UI | Jetpack Compose BOM `2025.05.00`, Material 3, Material3 Adaptive `1.1.0` |
| DI & Persistence | Hilt `2.59.2`, Room `2.7.2`, DataStore Preferences `1.1.7` |
| Networking & Media | Retrofit `2.11.0`, OkHttp `4.12.0`, Coil `3.2.0`, Media3 `1.10.1` |
| Testing | JUnit 4, Robolectric `4.15.1`, AndroidX Test Core, Coroutines Test |

## Setup & Build

1. **Clone the repository:**
   ```bash
   git clone https://github.com/danialrafiarchitecture/briq..git
   cd briq.
   ```

2. **Configure `local.properties` (gitignored):**
   Create `local.properties` in the project root with your Android SDK path and TMDB v3 API key:
   ```properties
   sdk.dir=C:\\Users\\YourUser\\AppData\\Local\\Android\\Sdk
   TMDB_API_KEY=your_tmdb_v3_api_key_here
   ```

3. **Run unit tests and build the debug APK:**
   - Windows (PowerShell / CMD):
     ```powershell
     .\gradlew.bat testDebugUnitTest assembleDebug
     ```
   - macOS / Linux:
     ```bash
     ./gradlew testDebugUnitTest assembleDebug
     ```

4. **Output APK:**
   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

## Project Structure

```text
app/src/
├── main/java/com/briq/cinema/
│   ├── data/
│   │   ├── local/         # Room database, DAOs, WatchHistory/Watchlist entities, LibraryRepository
│   │   ├── preferences/   # DataStore user preferences
│   │   ├── remote/        # TMDB REST & AniList GraphQL services/DTOs
│   │   └── repository/    # CatalogRepository (movies, shows, anime, trailers, search)
│   ├── domain/model/      # MediaModels
│   ├── player/
│   │   ├── cast/          # Cast options & in-app Cast controller/dialog
│   │   ├── display/       # External display presentation
│   │   ├── input/         # Keyboard shortcuts
│   │   ├── media3/        # Media3PlayerEngine & ContentFrame view
│   │   ├── model/         # PlaybackModels & FramingMode
│   │   ├── pip/           # Picture-in-Picture helper
│   │   ├── service/       # Foreground playback service & CoilBitmapLoader
│   │   ├── ui/            # PlayerHudOverlay, PlayerEdgeSliders, PlayerViewModel
│   │   └── vidy/          # VidyUrlBuilder, VidyMessageParser, VidyWebViewPlayer
│   └── ui/
│       ├── components/    # BriqFoundation, MediaCards
│       ├── navigation/    # Adaptive rail/dock navigation & routes
│       ├── screens/       # Home, Browse, Search, TitleDetail, Library, Settings
│       └── theme/         # BriqColors, BriqShapes, BriqTheme, BriqTypography
└── test/java/com/briq/cinema/
    ├── data/local/        # BriqDatabaseDaoTest
    └── player/vidy/       # VidyMessageParserTest, VidyUrlBuilderTest
```

## Platform Notes

- **Wireless Display / Miracast:** Android 10–16 restricts programmatic Miracast/Wireless Display connections (`CONFIGURE_WIFI_DISPLAY`) to Android System Settings. The in-app Cast dialog provides a direct shortcut to Android's Cast / Share Screen settings.
- **Chromecast:** Chromecast receivers play Direct Stream media URLs (`Media3` + `CastPlayer`), not HTML WebView embed pages.

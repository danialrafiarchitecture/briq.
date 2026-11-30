# Executable Antigravity Build Prompt — `briq.` Android Tablet Cinema App

> **How to use this file:** Drop `briq_antigravity_prompt.md` into your new Android project root, install the recommended Antigravity skills below, add your `TMDB_API_KEY` to `local.properties`, and instruct Antigravity to execute this specification end to end.

## 0. Pre-Flight Setup (Run Before Starting Antigravity)

Install these agent skills so Antigravity uses current AndroidX Media3, Jetpack Compose, and large-screen tablet patterns:

```bash
# 1. Official Google Android Skills (https://github.com/android/skills)
android skills add --all

# 2. AndroidX Media3 1.10.1 Skill Pack (https://github.com/sunnat629/android-media-pack)
curl -fsSL https://raw.githubusercontent.com/sunnat629/android-media-pack/main/bin/android-media-skill -o android-media-skill
chmod +x android-media-skill
MEDIA_SKILLS_DEST=.agent/skills ./android-media-skill install .

# 3. Chris Banes Kotlin & Compose Skills (https://github.com/chrisbanes/skills)
agy plugin install https://github.com/chrisbanes/skills

# 4. Android Ninja Architecture & API 37 Hardening (https://github.com/drjacky/claude-android-ninja)
npx skills add drjacky/claude-android-ninja
```

Add your TMDB API key to `local.properties` (never commit this file):

```properties
TMDB_API_KEY=your_tmdb_v3_api_key_here
```

---

## 1. Mission & Product Overview

Build **`briq.`**, a native Android tablet-first movie, TV show, and anime streaming application in **Kotlin 2.0** and **Jetpack Compose (Material 3)**.

- **Catalog & Discovery Inspiration:** Modeled on [Movy](https://www.movy.sx/) (Hero Banner, Continue Watching, Top 10, Trending This Week, Current & Upcoming Shows, Recently Added in 4K, Top Rated, Popular Genres, and Anime).
- **Primary Streaming Integration:** Uses the [Vidy](https://www.vidy.st/) embed player API (`/movie/{tmdbId}`, `/tv/{tmdbId}/{season}/{episode}`, `/anime/{anilistId}/{episode}`), paired with a native **AndroidX Media3 (`ExoPlayer`)** playback engine ready for direct 4K HDR HLS/DASH stream URLs and Google Cast.
- **Visual Identity:** Ported 1:1 from the [`danialrafiarchitecture/arq`](https://github.com/danialrafiarchitecture/arq) design system (OLED black dark mode, warm stone light mode, `#FBD102` yellow-gold signature accent, Inter typography, `V6EdgeFade` scrims, and floating capsule navigation).
- **Tablet-First Experience:** Adaptive navigation (left floating vertical capsule rail in landscape; centered bottom floating capsule dock in portrait), native Android **Picture-in-Picture (PiP)**, **background playback foreground service**, **IMAX / aspect-ratio framing controls**, **keyboard/trackpad shortcuts**, and **Chromecast / external display** support.

## 2. Tech Stack & Project Configuration

Match the modern Android stack used in [danialrafiarchitecture/arq](https://www.google.com/search?q=https://github.com/danialrafiarchitecture/arq/blob/main/app/build.gradle.kts) with upgraded media and networking modules:

- **Application ID / Namespace:** `com.briq.cinema`
- **App Name:** `briq.`
- **SDK Targets:** `compileSdk = 35`, `minSdk = 28`, `targetSdk = 35`, JVM target `17`
- **Language & UI:** Kotlin `2.0+`, Jetpack Compose BOM + Material 3 (`material3`, `material-icons-extended`, `material3-adaptive`, `material3-adaptive-layout`, `material3-adaptive-navigation-suite`), `activity-compose`, `lifecycle-viewmodel-compose`, Navigation Compose (type-safe routes)
- **Media & Casting:** AndroidX Media3 (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-exoplayer-dash`, `media3-session`, `media3-ui-compose`, `media3-cast`) + hardware-accelerated Android `WebView`
- **Networking & Images:** Retrofit + OkHttp + Kotlinx Serialization (TMDB v3 REST + AniList GraphQL), Coil 3 (`coil-compose`, `coil-network-okhttp`)
- **Local Persistence:** Room (`2.7.2+` with KSP) + DataStore Preferences (theme mode, aspect ratio preference, PiP auto-enter setting)
- **DI:** Hilt (`hilt-android`, `hilt-navigation-compose`)
- **Build Config:** Expose `BuildConfig.TMDB_API_KEY` from `local.properties`; use a Gradle Version Catalog (`gradle/libs.versions.toml`).

## 3. Exact `briq.` Design System (Ported from `arq.`)

Implement `BriqTheme(darkTheme: Boolean)` faithfully using the exact tokens from [`danialrafiarchitecture/arq`](https://github.com/danialrafiarchitecture/arq) (`MainActivity.kt`, `V6Foundation.kt`, `ArqComponents.kt`, `V6Appearance.kt`). Default to **Dark Mode** on first launch for cinema viewing, while supporting **`Dark` / `Light` / `System`** switching in Settings.

### 3.1 Color Palette Tokens

| Token Role | Dark Mode (Default) | Light Mode | Cinema Usage |
| :--- | :--- | :--- | :--- |
| `background` | `#000000` | `#FAF8F4` | True OLED black canvas / warm stone browsing canvas |
| `surface` | `#111111` | `#F0EDE7` | Navigation capsule, sheets, modal containers |
| `surfaceVariant` | `#171717` | `#F0EDE7` | Elevated cards, episode rows, search field fill |
| `primary` | `#FBD102` | `#806400` | Play CTA, active scrubbers, Vidy `?color=FBD102` |
| `onPrimary` | `#000000` | `#FFFFFF` | High-contrast label/icon on primary CTA |
| `primaryContainer` | `#FBD102` | `#FBD102` | Highlight pills and hero accent containers |
| `onPrimaryContainer` | `#000000` | `#000000` | Text inside yellow-gold badges |
| `secondary` | `#91D6AC` | `#347454` | `4K`, `HDR`, `IMAX`, and `WATCHED` status pills |
| `secondaryContainer` | `#363636` | `#E0E0DA` | Subtle secondary pill fills |
| `onBackground` / `onSurface` | `#F4F4EF` | `#191A18` | Primary titles and body copy |
| `onSurfaceVariant` | `#A2A49C` | `#51554B` | Metadata (year, runtime, ratings, captions) |
| `outline` | `#282A25` | `#E6E3DC` | `1.dp` hairline borders on cards, docks, inputs |
| `error` / `onError` | `#F2A18E` / `#191A18` | `#B55642` / `#FFFFFF` | `TOP 10` coral badges and playback error states |
| `HeroGradient` | `#FBD102` to `#FFDA33` | `#FBD102` to `#FFDA33` | Signature hero CTA / featured accent gradient |
| `ActiveDockPill` | `#F4F4EF` | `#191A18` | Active tab indicator inside floating capsule nav |
| `SummaryCharcoal` | Fill `#3B3D32` / Ink `#EAE7D7` | Fill `#3B3D32` / Ink `#EAE7D7` | Compact metadata badges (e.g., `2026`, `8.5`) |
| `SummaryStraw` | Fill `#FFFFFF` (31% alpha) / Ink `#494939` | Fill `#FFFFFF` (31% alpha) / Ink `#494939` | Light-mode translucent hero metadata chips |

### 3.2 Typography (`Inter`)

Bundle `inter_regular.ttf`, `inter_medium.ttf`, `inter_semibold.ttf`, and `inter_bold.ttf` in `app/src/main/res/font/` and define `InterFontFamily`:

- **Brand Wordmark (`briq.`):** `28.sp`, `FontWeight.Bold`, lowercase with period
- **Page Title:** `29.sp`, line height `34.sp`, `FontWeight.SemiBold`, letter spacing `-1.sp`
- **Inside / Detail Heading:** `24.sp`, line height `30.sp`, `FontWeight.SemiBold`
- **Section Eyebrow:** `9.sp`, line height `11.sp`, `FontWeight.SemiBold`, uppercase, subtle letter spacing (e.g., `CONTINUE WATCHING`, `TOP 10 ON BRIQ.`, `RECENTLY ADDED IN 4K`)
- **Material 3 Scale:** `headlineMedium` (`28.sp/34.sp` Bold), `titleLarge` (`19.sp/25.sp` SemiBold), `titleMedium` (`14.sp/20.sp` Medium), `bodyMedium` (`14.sp/20.sp`), `bodyLarge` & `bodySmall` (`13.sp/19.sp`), `labelLarge` (`12.sp/18.sp`)

### 3.3 Geometry, Surfaces & Edge Scrims

- **Aesthetic Rule:** Flat tonal surfaces separated by crisp `1.dp` `outline` borders and high-contrast pill geometry—no heavy drop shadows and no opaque Material `TopAppBar` or `BottomAppBar`.
- **Corner Radii:**
  - `CircleShape`: Floating navigation capsule, active tab pill, circular icon buttons (`42.dp`), Play/PiP/Cast chips, filter pills.
  - `RoundedCornerShape(28.dp)`: Featured hero banner card and Continue Watching wide cards.
  - `RoundedCornerShape(22.dp)`: Search input bar (`minHeight = 56.dp–61.dp`) and modal sheets.
  - `RoundedCornerShape(16.dp)`: Poster cards (`2:3`), episode tiles (`16:9`), and genre tiles (`48.dp` height).
- **Edge Fades (`BriqEdgeFade`):** Port `V6EdgeFade` from `V6Foundation.kt`—non-interactive top and bottom gradient scrims fading into `background` so scrollable feeds pass cleanly behind floating controls.

## 4. Adaptive Tablet Navigation & Screen Architecture

### 4.1 Adaptive Floating Capsule Navigation

Switch automatically using `WindowWidthSizeClass` / orientation:

- **Landscape / Expanded Tablet (`width >= 840.dp`):** Render a **left floating vertical capsule rail** (`72.dp` wide, `CircleShape`, `1.dp` `outline` border, `surface` background, centered vertically with `16.dp` outer margin). Include 5 primary destinations: **Home**, **Movies**, **Shows**, **Anime**, **Library**, plus a circular **Search** button and **Settings** button.
- **Portrait / Compact-Medium (`width < 840.dp`):** Render a **centered floating bottom capsule dock** (`64.dp` height, `widthIn(max = 520.dp)`, `CircleShape`, `1.dp` `outline` border) matching `arq.`'s `V6Dock`.

### 4.2 Core Screens

1. **Home:** Full-bleed rounded (`28.dp`) Hero Carousel with `briq.` wordmark overlay, rating/year/4K badges, `Play` (`HeroGradient`) and `More Info` buttons; horizontal rails for **Continue Watching** (with `#FBD102` progress bar), **Top 10**, **Trending This Week**, **Recently Added in 4K**, **Popular TV Shows**, **Trending Anime**, and **Popular Genres**.
2. **Movies / Shows / Anime Tabs:** Genre filter chip row (`CircleShape`), sort pills (`Trending`, `Top Rated`, `4K`, `New`), and adaptive multi-column poster grid (5–6 columns in tablet landscape, 3–4 in portrait).
3. **Unified Search:** Pill search bar (`22.dp` radius) querying TMDB (`/search/multi`) and AniList concurrently with debounced `StateFlow`, segmented filter tabs (`All`, `Movies`, `Shows`, `Anime`).
4. **Title Detail (`ListDetailPaneScaffold` on tablet):** Split-pane tablet view—left pane shows poster/backdrop, metadata pills, synopsis, cast, Watchlist toggle, and Play/Resume CTA; right pane shows Season selector + `16:9` Episode list (for TV/Anime) or Related Titles (for Movies).
5. **Library:** Two clean tabs—**Continue Watching** (with swipe/button to remove) and **Watchlist** (filterable by Movies/Shows/Anime).
6. **Settings:** Theme switcher (`Dark` / `Light` / `System`), Default Player Aspect Ratio (`Fit` / `Fill` / `1.90:1 IMAX`), Auto-Enter PiP toggle, Background Audio toggle, and Clear Watch History.

## 5. Catalog APIs & Room Database Schema

### 5.1 Metadata Sources

- **TMDB API v3 (`https://api.themoviedb.org/3/`):** Fetch trending, popular, top-rated, upcoming, genre-filtered movies & TV shows, detail pages, season episodes, and search results. Use `w780` / `original` backdrops for tablet crispness and `w500` posters.
- **AniList GraphQL API (`https://graphql.anilist.co`):** Fetch trending/popular/airing anime, episode counts, banners, cover art, and search results—preserving the integer `anilistId` required by [Vidy](https://www.vidy.st/).

### 5.2 Room Database (`briq_database`)

Create two entities and reactive `Flow` DAOs:

- **`WatchHistoryEntity`:** `mediaKey` (PK, e.g., `"movie_315162"`, `"tv_1396"`, `"anime_21"`), `mediaType` (`MOVIE` | `TV` | `ANIME`), `externalId` (Int: TMDB or AniList ID), `title`, `posterUrl`, `backdropUrl`, `season` (Int?), `episode` (Int?), `currentTimeSec` (Long), `durationSec` (Long), `updatedAt` (Long).
- **`WatchlistEntity`:** `mediaKey` (PK), `mediaType`, `externalId`, `title`, `posterUrl`, `rating` (Double), `releaseYear` (String), `addedAt` (Long).

## 6. Hybrid Playback Engine (`VidyWebViewPlayer` + `Media3PlayerEngine`)

Design a clean `PlaybackSource` sealed interface:
- `PlaybackSource.VidyEmbed(mediaType, externalId, season, episode, resumeSec)`
- `PlaybackSource.DirectStream(streamUrl, mimeType, title, subtitleUrls, resumeSec)`

### 6.1 Primary Engine: `VidyWebViewPlayer` ([Vidy Embed API](https://www.vidy.st/))

Construct the exact Vidy embed URL with `briq.`'s accent color (`color=FBD102`, no `#`):
- **Movie:** `https://www.vidy.st/movie/{tmdbId}?color=FBD102&autoplay=true&progress={resumeSec}`
- **TV Show:** `https://www.vidy.st/tv/{tmdbId}/{season}/{episode}?color=FBD102&autoplay=true&progress={resumeSec}&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true`
- **Anime:** `https://www.vidy.st/anime/{anilistId}/{episode}?color=FBD102&autoplay=true&progress={resumeSec}&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true`

Implementation requirements:
1. Wrap the Vidy iframe inside a local wrapper HTML string loaded via `loadDataWithBaseURL("https://www.vidy.st", html, "text/html", "UTF-8", null)` using the exact required permissions attribute:
   `allow="encrypted-media; autoplay *; fullscreen *"` with `allowfullscreen`.
2. Configure `WebView` for 4K/tablet playback: hardware acceleration enabled (`LAYER_TYPE_HARDWARE`), `javaScriptEnabled = true`, `domStorageEnabled = true`, `mediaPlaybackRequiresUserGesture = false`, `useWideViewPort = true`, `loadWithOverviewMode = true`.
3. Register `@JavascriptInterface` (`BriqPlayerBridge`) and attach a `window.addEventListener("message", ...)` listener in the wrapper HTML that validates the origin, parses JSON strings, and forwards `PLAYER_EVENT` (`timeupdate`, `play`, `pause`, `ended`, `currentTime`, `duration`) and `MEDIA_DATA` to Kotlin so Room persists `WatchHistoryEntity` every 5 seconds and immediately on pause/exit.
4. Implement `WebChromeClient.onShowCustomView` / `onHideCustomView` to support fullscreen video smoothly and block unwanted ad/popup redirects (`shouldOverrideUrlLoading` allowlisting Vidy and required stream/player domains only).

### 6.2 Native Engine: `Media3PlayerEngine`

Implement a Media3 `ExoPlayer` engine backed by `MediaSessionService` and Compose `ContentFrame`:
- Enable HDR window color mode (`ActivityInfo.COLOR_MODE_HDR` where supported) and hardware `MediaCodec` priority for 4K/HDR10/Dolby Vision streams.
- Configure `DefaultTrackSelector` to prefer highest available video resolution (up to 4K) on Wi-Fi/tablet, with manual quality & subtitle/audio track picker sheets.
- Expose a clean hook in the Player screen ("Direct Stream URL" option or future resolver) so `DirectStream` sources play natively through Media3 with zero refactoring.

### 6.3 4K & IMAX Aspect-Ratio Framing Controls

Add a translucent floating pill control in the player HUD (auto-hides after 3 seconds) with 4 framing modes:
- **Fit (Original):** Preserves native aspect ratio (`16:9` / `2.39:1`).
- **Fill (Tablet Screen):** Scales to fill the tablet viewport without black bars.
- **IMAX 1.90:1 Crop:** Applies a calibrated `1.90:1` framing zoom for letterboxed `2.39:1` cinema feeds.
- **Pinch-to-Zoom:** Interactive gesture zoom (`1.0x` to `2.0x`) with double-tap reset.

Apply framing via CSS viewport `transform: scale(...)` / `object-fit` injection on `VidyWebViewPlayer` and `ContentScale` / `ResizeMode` on `Media3PlayerEngine`.

## 7. Tablet Multitasking: PiP, Background Playback, Shortcuts & Cast

### 7.1 Manifest & Permissions (`AndroidManifest.xml`)

- Declare `PlayerActivity` with `android:supportsPictureInPicture="true"`, `android:resizeableActivity="true"`, `android:launchMode="singleTask"`, and `android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation|keyboard|keyboardHidden"`.
- Add permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, and `POST_NOTIFICATIONS` (Android 13+).

### 7.2 Native Android Picture-in-Picture (PiP)

- Build `PictureInPictureParams` with `setAutoEnterEnabled(true)` (API 31+) when playback is active, `setSeamlessResizeEnabled(true)`, `sourceRectHint` bound to the player composable bounds, and dynamic `aspectRatio` (`Rational(16, 9)` or `Rational(190, 100)` in IMAX mode).
- Attach 3 custom `RemoteAction` buttons (`Rewind 10s`, `Play/Pause`, `Forward 10s`) handled via a scoped `BroadcastReceiver` that controls either `Media3PlayerEngine` or injects play/pause/seek commands into `VidyWebViewPlayer`.
- Hide all overlay HUD controls automatically when `isInPictureInPictureMode == true`.

### 7.3 Background Playback Foreground Service (`BriqPlaybackService`)

- Implement `BriqPlaybackService : MediaSessionService()` with `foregroundServiceType="mediaPlayback"` and a persistent media notification showing artwork (via Coil), title/episode, and transport controls.
- **Critical WebView Lifecycle Rule:** When `PlayerActivity` enters PiP or the user enables Background Audio and locks the screen/switches apps, **do not call `webView.onPause()` or `webView.pauseTimers()`**. Only pause/destroy the `WebView` when the user explicitly closes playback or `isFinishing` is true.

### 7.4 Tablet Keyboard, Trackpad & External Display Support

- **Keyboard / Trackpad Shortcuts (`onPreviewKeyEvent`):**
  - `Space` / `Media Play-Pause`: Toggle Play/Pause
  - `DPAD_LEFT` / `DPAD_RIGHT`: Seek `-10s` / `+10s`
  - `DPAD_UP` / `DPAD_DOWN`: Adjust volume
  - `F`: Toggle immersive fullscreen
  - `P`: Enter Picture-in-Picture
  - `Z`: Cycle aspect-ratio / IMAX framing mode
  - `M`: Toggle mute
  - `Escape`: Exit fullscreen or close player
- **Chromecast & External Display:** Integrate `media3-cast` (`CastPlayer` + `MediaRouteButton` in player HUD) for direct streams, and detect wired USB-C HDMI / wireless secondary displays via `DisplayManager` with an option to project clean fullscreen video to the external display while keeping playback controls on the tablet.

## 8. Phased Execution Plan & Verification Gates

Execute this build in 5 verified phases. Do not advance to the next phase until the current phase compiles cleanly (`./gradlew assembleDebug`).

1. **Phase 1 — Foundation & `briq.` Design System:** Initialize Gradle Version Catalog, Hilt, Room, Compose BOM, Inter font resources, `BriqTheme` (exact Dark/Light hex tokens), `BriqEdgeFade`, and the adaptive floating capsule rail/dock shell.
2. **Phase 2 — Catalog, Search & Room Persistence:** Implement TMDB v3 + AniList GraphQL repositories, `WatchHistoryEntity` / `WatchlistEntity` DAOs, Home/Movies/Shows/Anime/Search/Library/Settings screens, and `ListDetailPaneScaffold` tablet detail view.
3. **Phase 3 — Hybrid Player & IMAX Framing HUD:** Build `PlayerActivity`, `VidyWebViewPlayer` (with `?color=FBD102`, `postMessage` JS bridge, and Room progress sync), `Media3PlayerEngine` (with HDR window flag), and the Fit/Fill/IMAX/Zoom HUD overlay.
4. **Phase 4 — PiP, Background Service, Shortcuts & Cast:** Wire `PictureInPictureParams` (auto-enter + `RemoteAction`s), `BriqPlaybackService` (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`) with safe WebView lifecycle handling, keyboard shortcuts, Cast button, and external display detection.
5. **Phase 5 — Tests & Tablet Verification:** Add unit tests for Room DAOs, Vidy URL builder, and `postMessage` JSON parser; run `./gradlew testDebugUnitTest assembleDebug`; verify landscape rail + portrait dock switching, PiP transition, and resume-from-Room progress on an Android tablet emulator or connected device.

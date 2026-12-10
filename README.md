# LowKey Music

A flagship Android music streaming and offline audiophile player built around **Chromatic Liquid Glass** — combining real-time GPU backdrop refraction, live artwork color extraction, and Media3 audio engineering in Kotlin & Jetpack Compose.

---

## Signature Highlights

### Chromatic Liquid Glass & Pure Dark AMOLED
- **Real-Time Backdrop Refraction Dock**: Floating Mini-Player Capsule and Capsule Navigation Bar powered by Compose `GraphicsLayer` + hardware `RenderEffect` blur, translucent tinted glass surfaces, and specular light borders.
- **Edge-to-Edge Masked Canvas**: Full-bleed album artwork starts behind the status bar and dissolves seamlessly via a vertical `BlendMode.DstIn` alpha mask into a live Palette-extracted ambient color mesh.
- **Tactile Now Playing Suite**: Interactive **Best Part** chorus-jump chip, frosted circular action controls, inline single-line synced lyric preview, custom scrub bar, live hardware-synced **Volume Slider**, and full time-synced lyrics view.
- **Pure Dark AMOLED Mode**: Dedicated `#000000` OLED canvas toggle in **Profile → Appearance & Visuals**, paired with adjustable real-time glass blur intensity.

### Audiophile Engine & Live Bitrate Switching
- **Real Bitrate Tiers**: Switch between **Data Saver (~64 kbps)**, **High (~160 kbps Opus)**, **Studio (256 kbps)**, and **Ultra (up to 326 kbps)** independently for Wi-Fi and Mobile Data.
- **Instant Stream Hot-Swap & Telemetry**: Tier-partitioned `SimpleCache` keys and live pipeline re-resolution switch streams at the exact playback position, displaying live codec, sample rate, and bitrate on the **Now Playing Quality Capsule**.
- **10-Band Equalizer & Hardware DSP**: `DynamicsProcessing` 10-band EQ, Bass Boost dial, Dolby Atmos spatial modes (`Music`, `3D Stage`, `Midnight`), Audio Normalization, Hi-Res Enhancement, and Skip Silence.

### Social, Discovery & AI Curation
- **LowKey Jam (Listen Together)**: Host or join synchronized multi-device listening sessions over Wi-Fi or Mobile Hotspot using an embedded RFC 6455 WebSocket server, `NsdManager` + UDP LAN auto-discovery, shareable `LK-...` Jam Codes, collaborative queue, guest control permissions, and live reactions.
- **AI Playlist Studio**: Prompt-driven playlist generator that turns any mood, scene, era, or artist into a playable, editable playlist (works out-of-the-box with built-in multi-query + radio curation, with optional Gemini API key support).
- **Trending on Reels**: Dedicated Home spotlight and explore hub for viral Instagram Reels hits, acoustic cover mixes, slowed+reverb edits, and remixes with category filters.
- **Artist Profiles & Favorite Artists**: Tap any artist across Now Playing, Home, Search, Library, Playlists, or Stats to explore their songs, albums, and singles, and bookmark Favorite Artists.
- **Complete YouTube Music Sync & Taste Engine**: Sign in with Google to sync liked songs, listening history, playlists, subscribed artists, personalized feeds, and charts into multi-seed recommendations.
- **Offline Downloads & Storage Control**: Download tracks to device storage with progress indicators, storage telemetry, and per-track or bulk delete management.

---

## Tech Stack
- **UI & Motion**: Kotlin, Jetpack Compose, Material 3, Palette API, Coil 3, Hardware `RenderEffect`
- **Audio Engine**: AndroidX Media3 ExoPlayer, `MediaSessionService`, `DynamicsProcessing`, `BassBoost`, `Virtualizer`, `LoudnessEnhancer`
- **Architecture & Persistence**: Hilt DI, Coroutines & StateFlow, Room Database (schema v4), DataStore Preferences
- **Networking & Extraction**: OkHttp (HTTP + WebSocket), Retrofit, Kotlinx Serialization, NewPipeExtractor, InnerTube API, LRCLIB

---

## Author
- GitHub: [Sahil07ii](https://github.com/Sahil07ii)
- X (Twitter): [@BalramSinghJa11](https://x.com/BalramSinghJa11)

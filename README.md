# Chess Evolution AI (Android)

Native **Android (Kotlin + Jetpack Compose + Material 3)** rewrite of **Chess Evolution AI** — a local-first chess analysis, sparring, and spaced-repetition training app with zero cloud database or paid API requirements.

## Features
- **Bilingual UI (FA/EN)**: Defaults to Persian (`fa`, RTL) with instant switching to English (`en`, LTR). The chessboard, evaluation bar, evaluation graph, and SAN/PGN blocks stay strictly `LTR`.
- **Interactive Chessboard**: Real bundled piece sets (11 styles) and board textures (12 themes) with tap-to-move, legal move dots/rings, last-move and check highlights, promotion picker, analysis arrows, and move classification badges.
- **Offline Play vs Bot**: 6 sparring tiers (~600 to ~2400) with selectable time controls, live clocks, and synthesized wood-click audio + optional haptic feedback.
- **Local Game Analysis**: Full game review with centipawn/expected-score loss, move classifications (`!!`, `!`, `★`, `✓`, `○`, `B`, `?!`, `?`, `??`, `×`), evaluation bar, interactive evaluation graph, and automatic puzzle extraction.
- **Game Library & PGN Import**: Search, filter, inspect, delete, and multi-game PGN paste import stored locally in **Room**.
- **Personal Puzzles (Spaced Repetition)**: Extracts validated tactical puzzles from analyzed mistakes/blunders using a `1 -> 2 -> 4 -> 7 -> 14 -> 30` day adaptive review ladder.
- **Adaptive Opening Puzzles**: 8 opening families (24 compiled lines) with Elo tracking, streak, stretch mode, auto-played opponent replies, and per-family mastery stats.
- **Daily Training Plan**: Adaptive daily schedule that shifts extra focus to recurring tactical weaknesses, with quick-log buttons and custom session tracking.
- **Opening Repertoire**: Starter repertoire + validated custom PGN lines with board previews, plans, and pawn structures.
- **Endgame Academy & Checkmate Trainer**: 8 classic endgame lessons and 6 interactive checkmate drills (`K+R`, `K+Q`, `K+2R`, `K+2B`, `K+B+N`, classic mates) with confinement-box highlighting, coach hints, and smart defender AI.
- **Honest Player Profile & Progress**: 10-dimension skill profile, streaks, 7-day activity dots, accuracy trend line chart, and training minutes bar chart — never inventing scores when sample counts are insufficient.
- **Settings & Backup**: Language toggle, player Elo profile, analysis depth (1–3), visual board/piece pickers, audio/haptics toggles, JSON backup export/restore, and full local wipe.

## Architecture Notes
- **Persistence**: On-device **Room** SQLite database (`chess_evolution_ai.db`) with `org.json` serialization.
- **Engine Substitution**: The original web app bundled **Stockfish 19 WASM**, which cannot run directly on the Android JVM without native C++ NDK compilation. It has been replaced with a pure-Kotlin offline `LocalChessEngine` (alpha-beta, quiescence search, tapered piece-square tables, MVV-LVA, MultiPV) so all analysis and sparring remain 100% offline and zero-cost.
- **Chess.com Import & PGN**: Search and import recent standard games directly by Chess.com username via the public `api.chess.com/pub` API (no API key required) or paste multi-game PGNs locally.

## Build & Download APK
- **GitHub Releases**: Every push to `main`/`master` or `v*` tag triggers `.github/workflows/android-release.yml`, which builds and attaches `ChessEvolutionAI-android.apk` to the latest GitHub Release for direct download on Android 8.0+ (API 26+).
- **Local Build**:
```bash
./gradlew :app:assembleRelease
```

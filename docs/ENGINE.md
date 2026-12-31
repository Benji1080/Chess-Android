# Stockfish 19.0.2 Engine Architecture & Reliability Notes

## Bundled Binaries (Official Release v19.0.2)

Source: `https://github.com/nmrugg/stockfish.js/releases/tag/v19.0.2`

| File | Variant | Bytes | Role |
| --- | --- | --- | --- |
| `stockfish-19-single.js` | Full (Default) | 28,260 | Emscripten worker loader |
| `stockfish-19-single.wasm` | Full (Default) | 99,169,054 | Stockfish 19 full neural network WASM |
| `stockfish-19-lite-single.js` | Lite (Fallback) | 28,360 | Emscripten worker loader |
| `stockfish-19-lite-single.wasm` | Lite (Fallback) | 1,845,971 | Compact NNUE fallback WASM |

All exact SHA-256 digests are recorded in `public/engine/stockfish-19/engine-manifest.json` and validated by `npm run verify:engine`.

## Why Single-Threaded?

Single-threaded WebAssembly (`stockfish-19-single.*`) does **not** require `SharedArrayBuffer` or cross-origin isolation headers (`COOP`/`COEP`), making it reliably deployable on standard static hosts, PWAs, iframes, and desktop wrappers.

## Lazy Loading & Offline Caching

- The Vite PWA Workbox config explicitly ignores `**/engine/**` during precache so launching the Dashboard **never** downloads 94.57 MiB.
- Engine binaries load only when the user clicks **Analyze Position** or **Analyze Full Game**.
- Once fetched, a `CacheFirst` runtime caching rule stores the binary locally for offline reuse.

## Upstream Issue #124 & PR #130 Status

Checked live on 2026-12-29 against `api.github.com/repos/nmrugg/stockfish.js`:
- **Latest release**: `v19.0.2` (published `2026-12-10T03:03:24Z`).
- **Issue #124**: `open` — Stockfish 19.x lite builds can hang at `go depth 16` on `3r3k/pbq1rpp1/1p2pNnp/2p1P2Q/2BP2R1/2P4R/P4PPP/6K1 b - - 3 24`.
- **PR #130**: `open`, `merged: false` — Backport upstream LMR deep-recursion fix.

### Mitigations Implemented

1. Mandatory configurable watchdog timer on every search (`searchTimeoutMs`).
2. Clean UCI `stop` with 2.5s grace period; automatic worker termination & recycle if unresponsive.
3. Preservation of the last completed iterative-deepening `info depth` score and PV line.
4. Honest display of **Target Depth** vs **Achieved Depth**.
5. Regression test in `tests/stockfish_regression.test.ts` testing UCI responsiveness and bounded stop on the exact Issue #124 FEN.

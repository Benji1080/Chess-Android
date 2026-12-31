# AGENTS.md — Chess Evolution AI

## Architecture Conventions
- **Zero-Cost Core**: Never introduce mandatory runtime dependencies on paid AI APIs or cloud databases.
- **Chess Legality**: Always use `chess.js` as the single source of truth for legal moves, castling, en passant, promotions, and game-over states.
- **Stockfish Binaries**: Keep exactly one canonical copy of `stockfish-19-single.{js,wasm}` and `stockfish-19-lite-single.{js,wasm}` under `public/engine/stockfish-19/`. Never commit duplicate copies or embed WASM into JS/Base64.
- **Lazy Loading**: Never precache `public/engine/**` in Workbox or fetch the 99 MB WASM on dashboard load.
- **Honest Metrics**: Never invent fictional evaluations, accuracy percentages, or calibrated skill scores when data is insufficient.
- **RTL/LTR**: Keep the `ChessBoard`, `EvalBar`, `EvaluationGraph`, and algebraic SAN/PGN blocks `dir="ltr"` while respecting document `dir` for UI copy.
- **Testing**: Run `npm run verify:engine`, `npm test`, `npm run lint`, and `npm run build` after changes.

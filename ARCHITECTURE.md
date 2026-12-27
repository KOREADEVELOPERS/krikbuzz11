# Architecture
Browser -> REST (Api) and WebSocket (Hub) -> SQL database. Match is the ball simulator (match id `demo`).
- Every 2.5s: save ball, score predictions, broadcast.
- Catch-up: client reconnects with last seq; server replays up to 300 missed balls. Client de-duplicates by seq.
- Restart safety: match state is read from the last saved ball.
- Predictions: server picks the target ball; synchronized with bowling; one per user per ball.
- LLM: commentary on wickets/sixes (async), Q&A over last 60 balls, chat moderation. All have fallbacks.
- Trade-offs: one instance (scaling needs Redis pub/sub), tokens do not expire, in-memory rate limit.

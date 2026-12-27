# Krikbuzz Live
Real-time cricket match centre (Spring Boot, WebSocket, SQL, Gemini).
## Run
Open pom.xml in IntelliJ, run `App`, visit http://localhost:8080
## Environment
GEMINI_API_KEY, GEMINI_MODEL (optional). Production DB: SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD
## API
POST /api/auth, GET /api/matches, POST /api/predictions, GET /api/leaderboard, GET|POST /api/chat, POST /api/ask, WS /ws?after=seq
## Limits
No wides/no-balls or strike rotation; single server instance.

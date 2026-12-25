# EduQuest – Gamified Learning Platform for Rural Education

An offline-first, bilingual (**English + Tamil**), AI-assisted gamified learning platform built for rural schools with intermittent internet connectivity.

> **Important Security Notice:** Earlier revisions of this repository contained hardcoded development credentials in `application.properties` and `AuthService.java`. Those have been removed and replaced with environment variables. **Rotate any previously committed database, SMTP, JWT, and API credentials before deploying or sharing.**

---

## Technology Stack (Actual Verified Versions)

- **Backend (`gamified-platform-backend/`):** Java 17, Spring Boot 3.2.5, Spring Security (stateless JWT via `jjwt` 0.11.5), Spring Data JPA, MySQL 8.0, Spring Mail, Springdoc OpenAPI 2.5.0, OpenPDF 1.3.39, ZXing 3.5.3, H2 2.2.224 (isolated test DB).
- **Frontend (`gamified-platform-frontend/`):** React `^19.2.8`, React Router `^7.18.1`, Axios `^1.18.1`, `react-scripts` `5.0.1`, IndexedDB (`EduQuestOfflineDB` v3), PWA Service Worker (`eduquest-pwa-v2`), Web Audio API, Web Speech Synthesis API.
- **Deployment Config (Local Only):** `docker-compose.yml` (MySQL 8.0 + Spring Boot + Nginx reverse proxy), `deploy.bat`, `deploy.sh`. *(No external cloud deployment performed.)*

---

## Key Features Implemented

1. **Four Role Portals with Backend RBAC & Resource Ownership:**
   - **Admin:** User/content management, platform-wide real DB analytics, bootstrap admin via env vars (`ADMIN_BOOTSTRAP_EMAIL`, `ADMIN_BOOTSTRAP_PASSWORD`, BCrypt-hashed).
   - **Teacher:** Scoped strictly to own courses, assigned students, own lesson authoring, AI quiz generation/approval, and real chapter mastery analytics. Teachers with zero assigned courses receive zero/empty metrics.
   - **Student:** Grade-appropriate courses, 5 educational games (**Balloon Pop, Treasure Hunt, Word Builder, Memory Match, Puzzle Challenge** — *Math Adventure intentionally excluded/unwired*), XP/coins/levels, streaks, missions, weekly challenges, reward shop, certificates, analytics, and adaptive recommendations.
   - **Parent:** Multi-child verified parent linking via one-time hashed expiring tokens (`/activate-parent`), child analytics (real trailing 7-day DB records), and permitted AI doubt/recommendation oversight.
2. **Server-Authoritative Quiz Scoring & Idempotency:**
   - Official marks, XP, and coins are calculated strictly on the backend (`QuizAttemptScoringService`) from stored `Quiz` records.
   - Unique `attemptId` (`quiz_attempt`) and `reward_transaction` ledger prevent duplicate XP/coin rewards, duplicate game history, and XP farming.
   - Online quiz endpoint (`GET /student/quiz/{lessonId}`) returns `QuizQuestionDto` without `correctAnswer`.
   - Direct client XP endpoint (`POST /student/syncRewards`) is disabled.
3. **Privacy-Safe Leaderboard:** `GET /leaderboard` returns `LeaderboardEntryDto` (`rank`, `displayName`, `xp`, `level`, `avatar`, `profileFrame`) only — zero email, school, village, or parent PII.
4. **Offline-First PWA & Sync Engine:**
   - `EduQuestOfflineDB` v3 with user-scoped `offline_sync_queue`, `offline_progress`, `offline_recommendations`, `offline_drafts`, plus `offline_lessons`, `offline_courses`, `offline_stories`, `offline_profile`.
   - Storage quota inspection in Settings (`navigator.storage.estimate()`).
   - `syncEngine.js` uses unique operation IDs, exponential backoff retries, per-item server acknowledgments (never deletes unacknowledged items), and preserves queue across `401` token expiration.
   - `service-worker.js` (`eduquest-pwa-v2`) strictly excludes all API paths (`/student/`, `/teacher/`, `/parent/`, `/admin/`, `/notifications`, `/api/`, `/login`, `/leaderboard`) from caching.
5. **AI & RAG Subsystem:**
   - **Vidyabot Doubt Assistant:** RAG pipeline with configurable `similarity-threshold` (`0.18`), `top-k` (`3`), `passage-max-chars` (`350`), prompt-injection filtering, rate limiting (`20/min`), max length (`500` chars), atomic embedding provider consistency (prevents mixing Gemini and 512-dim local vectors), and `ContextGuard`.
   - **Offline Vidyabot (`offlineDoubtAssistant.js`):** Local TF-IDF + cosine similarity retrieval over downloaded lessons (English + Tamil Unicode), transparently labeled `OfflineLocalRetrieval`.
   - **Personalized Recommendations:** Weighted multi-factor engine (`weak-topic: 0.35`, `quiz: 0.25`, `completion: 0.15`, `games: 0.10`, `recency: 0.10`, `progression: 0.05`; mastery threshold `85%`) with offline local fallback.
   - **Adaptive Learning Engine (`AdaptiveLearningService`):** Deterministic rules (`mastery >= 85%`, `struggling < 60%`, `variance >= 25`) recommending `EASY`/`MEDIUM`/`HARD` real eligible practice lessons with explanations.
   - **AI Quiz Generator & Story Mode:** Teacher preview/edit/approval workflow, strict JSON validation & Markdown fence extraction, configurable `GEMINI_MODEL` (default `gemini-2.0-flash`), connect/read timeouts, bounded retry, and transparent fallback to `RuleBasedEducationalAIProvider`.
   - **AI Reading Assistant:** Play/pause/resume/stop, speed, sentence highlight, saved position, cleanup on unmount, and explicit warnings when Tamil or online voices are unavailable.
6. **Real QR Certificates & Notifications:**
   - Backend OpenPDF + ZXing PDF certificates and `GET /api/public/verify-certificate/{code}/qr` PNG endpoint rendered directly inside `CertificateModal.js` (no emoji placeholder).
7. **Bilingual English & Tamil Support:** Reactive `useTranslation()` across UI, Unicode/Tamil grapheme-safe `WordBuilder.js` (using `Intl.Segmenter`), and theme engine fixing `--bg-base` across all 6 themes including **Rural Sunshine** light mode.
8. **Performance Optimizations:** Route-based `React.lazy` + `Suspense` code splitting in `App.js`, offline-safe system font stack, reduced-motion CSS support, Gzip & immutable asset caching in `nginx.conf`.

---

## Local Setup & Configuration

1. Copy `.env.example` to `.env` and fill in local values (never commit `.env`).
2. Run the additive MySQL migration script on an existing database (preserves existing data):
   ```sql
   SOURCE gamified-platform-backend/src/main/resources/db/migration/V2__eduquest_phase2_hardening.sql;
   ```
3. **Backend:**
   ```powershell
   $env:JAVA_HOME='C:\Program Files\Java\jdk-17'
   $env:SPRING_DATASOURCE_USERNAME='root'
   $env:SPRING_DATASOURCE_PASSWORD='your_password'
   $env:JWT_SECRET='your_at_least_32_character_random_secret'
   $env:ADMIN_BOOTSTRAP_EMAIL='admin@eduquest.local'
   $env:ADMIN_BOOTSTRAP_PASSWORD='StrongPassword!123'
   cd gamified-platform-backend
   .\mvnw.cmd spring-boot:run
   ```
4. **Frontend:**
   ```bash
   cd gamified-platform-frontend
   npm install
   npm start
   ```
   *(Uses `REACT_APP_API_BASE_URL` if set, otherwise same-origin requests via CRA `proxy` in dev or Nginx reverse proxy in Docker.)*

---

## Automated Tests

- **Backend:** Unit tests (`RecommendationModuleTest`, `GeminiAIProviderTest`, `DoubtAssistantModuleTest`, `QuizGenerationModuleTest`, `AdaptiveLearningServiceTest`, `QuizAttemptScoringServiceTest`, `OfflineSyncServiceTest`, `AchievementServiceTest`, `StreakServiceTest`, `MissionAndWeeklyChallengeTest`, `AnalyticsServiceTest`, `LeaderboardPrivacyTest`, `CertificateServiceTest`) + MockMvc security test (`AiModulesSecurityIntegrationTest`) + isolated H2 context test (`GamifiedPlatformBackendApplicationTests`).
- **Frontend:** `offlineRecommendationEngine.test.js`, `eduquestUtils.test.js`, `App.test.js` (games, Tamil graphemes, QR certificate modal).

---

## Known Limitations

- `WordBuilder`, `MemoryMatch`, and `PuzzleChallenge` currently fetch the lesson bundle (including answer strings) so the browser can construct scrambled letter tiles and matching pairs; official scores and rewards are still strictly recalculated server-side on submit.
- Live Gemini API accuracy/latency depends on supplying a valid `GEMINI_API_KEY`; automated tests mock Gemini responses and verify fallback behavior without external credentials.
- Tamil text-to-speech depends on OS/browser availability of a `ta-IN` voice.

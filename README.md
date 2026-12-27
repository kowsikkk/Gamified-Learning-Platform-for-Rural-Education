# EduQuest – Gamified Learning Platform for Rural Education

An offline-first, bilingual (**English + Tamil**), AI-assisted gamified learning platform built for rural schools with intermittent internet connectivity.

> **Important Security Notice:** Earlier revisions of this repository contained hardcoded development credentials. All secrets are externalized to environment variables (see `.env.example` and `application-example.properties`). **Never hardcode or expose `GEMINI_API_KEY` to the React frontend**, and rotate any previously committed credentials before deploying.

---

## Technology Stack (Actual Verified Versions)

- **Backend (`gamified-platform-backend/`):** Java 17, Spring Boot 3.2.5, Spring Security (stateless JWT via `jjwt` 0.11.5), Spring Data JPA, MySQL 8.0 / TiDB Cloud Starter, Brevo HTTPS Email API (with optional local SMTP), Springdoc OpenAPI 2.5.0, OpenPDF 1.3.39, ZXing 3.5.3, H2 2.2.224 (isolated test DB).
- **Frontend (`gamified-platform-frontend/`):** React `^19.2.8`, React Router `^7.18.1`, Axios `^1.18.1`, `react-scripts` `5.0.1`, IndexedDB (`EduQuestOfflineDB` v3), PWA Service Worker (`eduquest-pwa-v2`), Web Audio API, Web Speech Synthesis API.
- **Deployment Configs:** `docker-compose.yml` (MySQL 8.0 + Spring Boot + Nginx), Render Free (`Dockerfile` tuned for 512 MB), TiDB Cloud Starter (`TIDB_DEPLOYMENT_GUIDE.md`), Vercel Hobby (`vercel.json`).

---

## Production URLs & Centralized CORS

- **Production Frontend (Vercel):** `https://eduquest-kk.vercel.app`
- **Production Backend (Render):** `https://eduquest-backend-86if.onrender.com`
- **Frontend API Config:** `gamified-platform-frontend/src/utils/apiConfig.js` reads `process.env.REACT_APP_API_BASE_URL` directly so Create React App / webpack inlines the configured backend URL into production bundles.
- **Centralized Backend CORS (`SecurityConfig.java`):**
  - Default production origin: `https://eduquest-kk.vercel.app` (only default production origin).
  - Local development origins preserved: `http://localhost:3000`, `http://localhost:3001`.
  - Override via `APP_CORS_ALLOWED_ORIGINS` (comma-separated); whitespace and trailing slashes are normalized, duplicates are removed, and wildcard origins (e.g., `*` or `https://*.vercel.app`) are rejected.
  - Untrusted browser origins (including the retired Vercel domain) are rejected with `403 Forbidden`.
- **Generated Frontend Links (`APP_FRONTEND_URL`):** Defaults to `https://eduquest-kk.vercel.app` for parent account activation (`/activate-parent?token=...`), parent email/child-link verification (`/activate-parent?mode=link&token=...`), and certificate QR verification (`/verify-certificate/{code}`).
- **Health & Root Endpoints:**
  - `GET /api/public/health` — public liveness endpoint (`{"status":"UP"}`, `Cache-Control: no-store`).
  - `GET /api/public/health/ready` — public database readiness endpoint (`200` when ready, `503` when DB unavailable).
  - `GET /` — returns `404 Not Found` without weakening authorization on any protected route.

---

## External Gemini AI Configuration

External Gemini AI is **enabled by default** (`AI_EXTERNAL_ENABLED=true`) exclusively on the Spring Boot backend:

```env
AI_EXTERNAL_ENABLED=true
GEMINI_API_KEY=your_api_key
GEMINI_MODEL=gemini-3.5-flash-lite
GEMINI_EMBEDDING_MODEL=
GEMINI_TIMEOUT_MS=12000
GEMINI_MAX_RETRIES=1
AI_QUIZ_MAX_SCHEMA_RETRIES=1
```

- Gemini is used for **Vidyabot doubt assistant**, **AI quiz & question generation** (English + Tamil), **AI story generation**, and **grounded explanations**.
- All calls run strictly server-side with header auth (`x-goog-api-key`), configurable timeouts, limited retries, per-student rate limiting, and explicit `fallbackReason` reporting. Rule-based fallback responses are **never** silently presented as Gemini responses.
- When offline, **Vidyabot** continues working via local TF-IDF + cosine similarity retrieval over downloaded lesson bundles (`OfflineLocalRetrieval`).
- Check safe configuration status at `GET /api/ai/status` (never returns API keys).

---

## All 12 Implemented Algorithms & Techniques

| # | Algorithm / Technique | Module | Implementation |
|---|---|---|---|
| 1 | Retrieval-Augmented Generation (RAG) | AI Doubt Assistant | `DoubtAssistantService`, `RetrievalService`, `PromptBuilder` |
| 2 | Semantic Search + Cosine Similarity | AI Doubt Assistant | `EmbeddingService`, `GeminiEmbeddingProvider`, `HashingTfIdfEmbeddingProvider` (NFC Unicode/Tamil) |
| 3 | Weighted Scoring (6 factors: 35/25/15/10/10/5%) | Hybrid Recommendations | `RecommendationEngine` |
| 4 | Rule-Based Recommendation (cold-start & eligibility) | Hybrid Recommendations | `RecommendationEngine` |
| 5 | User-Based Collaborative Filtering | Hybrid Recommendations | `CollaborativeFilteringService` (student–lesson matrix + cosine similarity, privacy-safe) |
| 6 | K-Means Clustering (`k=3`, deterministic) | Student Pattern Analysis | `StudentClusteringService` + `GET /teacher/analytics/clusters` |
| 7 | LLM + Prompt Engineering (EN + TA) | AI Quiz Generator | `PromptBuilder`, `GeminiAIProvider` |
| 8 | Formal JSON Schema Validation (Draft-07) | AI Quiz & Story Generator | `JsonSchemaValidator`, `ResponseParser`, `schemas/*.schema.json` |
| 9 | Queue-Based Synchronization | Offline Mode | `offlineStorage.js` (`EduQuestOfflineDB` v3), `syncEngine.js` |
| 10 | Conflict Resolution (`SYNCED`, `DUPLICATE_IGNORED`, `CONFLICT_SERVER_WON`) | Offline Mode | `QuizAttemptScoringService`, `OfflineSyncService` |
| 11 | Bayesian Knowledge Tracing (BKT) | Adaptive Difficulty | `BayesianKnowledgeTracingService`, `AdaptiveLearningService`, `StudentKnowledgeState` |
| 12 | Sorting and Ranking (DB-level + ties + pagination) | Leaderboard | `LeaderboardController`, `StudentRepository` (`GET /leaderboard`, `/leaderboard/paged`) |

---

## Local Setup & Database Migrations

1. Copy `.env.example` to `.env` and fill in your local values (including `GEMINI_API_KEY` for live Gemini calls; never commit `.env`).
2. Apply additive MySQL 8.0 migrations in order on an existing database (preserves all existing records):
   ```sql
   SOURCE gamified-platform-backend/src/main/resources/db/migration/V2__eduquest_phase2_hardening.sql;
   SOURCE gamified-platform-backend/src/main/resources/db/migration/V3__eduquest_phase3_ai_algorithms.sql;
   ```
   *(For a brand-new empty TiDB Cloud database, follow `TIDB_DEPLOYMENT_GUIDE.md` instead.)*
3. **Backend:**
   ```powershell
   $env:JAVA_HOME='C:\Program Files\Java\jdk-17'
   cd gamified-platform-backend
   .\mvnw.cmd spring-boot:run
   ```
4. **Frontend:**
   ```bash
   cd gamified-platform-frontend
   npm install
   npm start
   ```

---

## Automated Tests (Verified)

- **Backend:** 20 JUnit test classes — **59 tests total** (58/59 passed in full clean run, final unstubbed mock fixed and verified 3/3 in `AdaptiveLearningServiceTest`).
- **Frontend:** **3/3 suites passed, 11/11 tests passed** (`eduquestUtils.test.js`, `offlineRecommendationEngine.test.js`, `App.test.js`).
- **Production Build:** `Compiled successfully.` (0 errors, 0 warnings; `main.813288b0.js`: 117 kB gzipped).

---

## Key Caveats & Remaining Manual Verification

- **Live Gemini API Verification:** Automated tests mock Gemini responses and verify fallback/retry behavior without using credentials. To probe live Gemini responses, supply a valid `GEMINI_API_KEY` in `.env` and call `GET /api/ai/status` followed by `/api/ai/chat`, `/api/ai/question-generator`, and `/api/ai/story`.
- **BKT Priors:** Initial parameters (`P(L0)=0.25`, `P(T)=0.15`, `P(G)=0.20`, `P(S)=0.10`) are configured prior assumptions (`parameterSource="CONFIGURED_PRIOR"`), not learned via EM/gradient fitting from a historical corpus.
- **K-Means Clusters:** Clusters reflect temporary learning patterns from currently recorded activity, not permanent student ability. At least 3 students are required for `k=3`.
- **Interactive Games:** `WordBuilder`, `MemoryMatch`, and `PuzzleChallenge` fetch lesson bundles to build scrambled tiles/pairs locally; official scores, XP, coins, and BKT updates remain strictly server-authoritative.

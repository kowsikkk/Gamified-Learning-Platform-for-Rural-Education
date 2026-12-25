# EduQuest – Gamified Learning Platform for Rural Education
## Final Engineering Project Documentation (Phase I & Phase II)

---

## 1. Executive Summary

**EduQuest** is an offline-first, bilingual (**English + Tamil**), AI-assisted educational platform built for rural schools with limited or intermittent internet connectivity. Students download self-contained lesson bundles, complete interactive educational games offline, ask doubts through online RAG-grounded Vidyabot or offline local retrieval, and synchronize attempts with server-authoritative scoring and idempotent reward calculation once reconnected.

> **Credential Rotation Notice:** Prior repository commits contained hardcoded database, JWT, SMTP, and admin credentials. All secrets have been externalized to environment variables (see `.env.example` and `application-example.properties`). Rotate any previously exposed credentials immediately.

---

## 2. Verified Technology Stack

| Layer | Technology & Version |
|---|---|
| Frontend | React `^19.2.8`, React Router `^7.18.1`, Axios `^1.18.1`, `react-scripts` `5.0.1` |
| Offline / PWA | IndexedDB (`EduQuestOfflineDB` v3), Service Worker (`eduquest-pwa-v2`), Web Storage API |
| Accessibility / Media | Web Audio API synthesizer, Web Speech Synthesis API, Tamil Unicode (`Intl.Segmenter`) |
| Backend | Java 17, Spring Boot `3.2.5`, Spring Security (stateless JWT, `jjwt 0.11.5`), Spring Data JPA |
| PDF / QR / Docs | OpenPDF `1.3.39`, ZXing `3.5.3`, Springdoc OpenAPI `2.5.0` |
| AI | Configurable Gemini API (`GEMINI_MODEL`, default `gemini-2.0-flash`), `RuleBasedEducationalAIProvider`, local TF-IDF / hashed n-gram vectorizer |
| Database | MySQL 8.0 (production/local); H2 `2.2.224` (isolated test profile) |
| Packaging (Local) | Docker multi-stage builds, `docker-compose.yml`, Nginx reverse proxy + Gzip |

---

## 3. System Architecture

```mermaid
flowchart TB
    subgraph Client["React 19 PWA Client"]
        UI["Role Portals (Student / Teacher / Parent / Admin)"]
        Games["5 Game Templates\n(Balloon Pop, Treasure Hunt, Word Builder, Memory Match, Puzzle Challenge)"]
        IDB["IndexedDB (EduQuestOfflineDB v3)\nUser-scoped queue, progress, drafts, bundles, stories"]
        SW["Service Worker (eduquest-pwa-v2)\nApp shell + static only (NO API caching)"]
        OffAI["Offline Vidyabot\n(Local TF-IDF + Cosine Similarity)"]
    end

    subgraph API["Spring Boot 3.2.5 Backend"]
        Sec["Spring Security + JWT Filter\n401/403 JSON + Resource Ownership"]
        Score["QuizAttemptScoringService\nServer-side marks, idempotency, reward ledger"]
        Gamify["Gamification Services\nStreaks, Missions, Weekly Challenges, Achievements, Shop"]
        AI["AI / RAG Subsystem\nAtomic Embeddings + ContextGuard + Gemini / Fallback"]
        Adapt["AdaptiveLearningService\nExplainable EASY/MEDIUM/HARD recommendations"]
        Cert["CertificateService\nOpenPDF + ZXing QR PNG"]
        Analytics["AnalyticsService\nPure DB aggregations (zero mock data)"]
    end

    DB[("MySQL 8.0\n27 Tables + Additive Indexes")]

    UI --> Games
    UI --> IDB
    UI --> OffAI
    UI --> SW
    UI -->|"REST / JWT (same-origin)"| Sec
    Sec --> Score
    Sec --> Gamify
    Sec --> AI
    Sec --> Adapt
    Sec --> Cert
    Sec --> Analytics
    Score --> DB
    Gamify --> DB
    AI --> DB
    Adapt --> DB
    Cert --> DB
    Analytics --> DB
```

---

## 4. Database Schema & Additive Migration

Migration script: [V2__eduquest_phase2_hardening.sql](gamified-platform-backend/src/main/resources/db/migration/V2__eduquest_phase2_hardening.sql) (safe, additive, preserves existing rows).

New tables introduced in Phase II hardening:
- `admin_user` — BCrypt-hashed administrator accounts bootstrapped once from env vars.
- `parent_activation_token` — SHA-256-hashed one-time expiring tokens (`ACTIVATION`, `LINK_CHILD`).
- `quiz_attempt` — unique `attempt_id` audit log for server-side score calculation & idempotency.
- `reward_transaction` — unique `idempotency_key` ledger preventing duplicate XP/coin rewards.

Modified relationships & columns:
- `student.parent_id` changed from `@OneToOne` to `@ManyToOne` to support multiple children per verified parent account.
- Added `student.pending_parent_email`, `student.parent_link_verified`, `parent.account_activated`, `parent.email_verified`.
- Seeded missing `ACH_XP_500` and `ACH_XP_1000` achievements idempotently in `data.sql`.
- Normalized course `difficulty` values to uppercase (`EASY`, `MEDIUM`, `HARD`).

---

## 5. Sequence Diagram: Server-Authoritative Offline Sync

```mermaid
sequenceDiagram
    actor Student
    participant PWA as React PWA / IndexedDB
    participant Sync as SyncEngine (Backoff)
    participant API as OfflineSyncService
    participant Scorer as QuizAttemptScoringService
    participant DB as MySQL

    Student->>PWA: Download Lesson Bundle (Online)
    PWA->>API: GET /student/downloadLesson/{lessonId}
    API-->>PWA: OfflineLessonBundleDto (v2.0.0 + contentVersion)
    Student->>PWA: Plays game offline
    PWA->>PWA: Saves answers + unique clientSyncId in offline_sync_queue
    Note over Student,PWA: Rewards shown as Pending until verified
    PWA->>Sync: Online event / manual Sync Now
    Sync->>API: POST /student/syncProgress (batch items)
    loop Per item
        API->>Scorer: processAttempt(student, clientSyncId, answers, ...)
        Scorer->>DB: Check quiz_attempt.attempt_id uniqueness
        alt Duplicate
            Scorer-->>API: DUPLICATE_IGNORED (no rewards/events)
        else Server best > offline score
            Scorer-->>API: CONFLICT_SERVER_WON (no rewards/events)
        else Valid new/improved attempt
            Scorer->>DB: Score from stored Quiz table + RewardTransaction delta
            Scorer-->>API: SYNCED
        end
    end
    API-->>Sync: SyncResponseDto (itemStatuses map)
    Sync->>PWA: Remove ONLY acknowledged IDs; retain retryable items with exponential backoff
```

---

## 6. Algorithms, Weights & Thresholds

### 6.1 AI Personalized Recommendation Engine (`RecommendationEngine`)
Weights (`application.properties`, sum = `1.00`):
- Weak Topic Factor: `0.35`
- Quiz Performance Factor: `0.25`
- Completion Factor: `0.15`
- Game Performance Factor: `0.10`
- Recency Factor: `0.10`
- Progression Factor: `0.05`
- Mastery Threshold: `85%`

### 6.2 Adaptive Learning Engine (`AdaptiveLearningService`)
Thresholds (`application.properties`):
- Mastery Threshold: `>= 85%` (with score spread `< 25`) → `ADVANCE_CHALLENGE` (step up difficulty)
- Struggling Threshold: `< 60%` → `PRACTICE_EASIER` (step down difficulty)
- Variance Threshold: `>= 25` points across recent attempts (or `60–84%`) → `MAINTAIN_AND_REVISE`
- Never fabricates fake questions; returns real eligible lessons matching target difficulty and grade.

### 6.3 RAG Retrieval (`RetrievalService` + `EmbeddingService`)
- `ai.rag.similarity-threshold`: `0.18`
- `ai.rag.top-k`: `3`
- `ai.rag.passage-max-chars`: `350`
- Atomic provider selection per lesson: if `GeminiEmbeddingProvider` fails on any passage, all passages and query consistently fall back to `HashingTfIdfEmbeddingProvider` (512-dim Unicode/Tamil n-gram vectorizer) so incompatible vector dimensions are never compared.
- Quiz answer keys are excluded from RAG retrieval passages.
- Rate limit: `20` questions/minute per student; max question length: `500` chars.

### 6.4 Reward & Anti-Farming Policy (`QuizAttemptScoringService`)
- Each correctly answered stored question awards `clamp(quiz.xpReward, 1, 50)` XP and `2` coins.
- Retaking a lesson records `QuizAttempt` and `GameHistory`, awarding only `max(0, newCalculated - prevAwarded)` XP and coins.
- Daily mission `COMPLETE_LESSON` counts only on first completion per lesson; `MATH_LESSON` triggers only for Mathematics lessons.
- Weekly challenge `HIGH_SCORE` triggers once per lesson reaching `>= 80%`.

---

## 7. Corrected REST API Specification

| Method | Endpoint | Access | Notes |
|---|---|---|---|
| `POST` | `/login` | Public | Returns `{ token, role, name, email }` |
| `POST` | `/student/register` | Public | Creates student + sends parent activation/child-link token email |
| `POST` | `/api/public/parent/activate` | Public | One-time token sets parent password |
| `POST` | `/api/public/parent/confirm-link` | Public | One-time token approves linking additional child |
| `GET` | `/leaderboard` | Public | Privacy-safe `LeaderboardEntryDto` only |
| `GET` | `/api/public/verify-certificate/{code}` | Public | Certificate authenticity lookup |
| `GET` | `/api/public/verify-certificate/{code}/qr` | Public | ZXing PNG QR code |
| `GET` | `/student/quiz/{lessonId}` | STUDENT, TEACHER, ADMIN | Returns `QuizQuestionDto` (omits `correctAnswer`) |
| `POST` | `/student/quiz/submit` | STUDENT, ADMIN | Server-side scoring + `attemptId` idempotency |
| `GET` | `/student/analytics` | STUDENT, ADMIN | Real DB student analytics |
| `GET` | `/student/adaptive/overview` & `/{lessonId}` | STUDENT, ADMIN | Adaptive learning recommendations |
| `GET` | `/student/downloadLesson/{lessonId}` | STUDENT, ADMIN | Bundle v2.0.0 with `contentVersion` |
| `POST` | `/student/syncProgress` | STUDENT, ADMIN | Batch verified sync with per-item statuses |
| `POST` | `/student/syncRewards` | STUDENT, ADMIN | Deprecated (returns 400 error; rewards are server-calculated) |
| `GET` | `/teacher/courses`, `/teacher/students`, `/teacher/analytics` | TEACHER, ADMIN | Strictly scoped to teacher's assigned courses/students |
| `GET` | `/teacher/student/{id}/adaptive` | TEACHER, ADMIN | Enforces `StudentAccessService` |
| `GET` | `/parent/children` | PARENT, ADMIN | Lists all verified linked children |
| `GET` | `/parent/child`, `/progress`, `/xp`, `/badges`, `/analytics` | PARENT, ADMIN | Optional `?studentId=` for multi-child parents |
| `POST` | `/api/ai/chat`, `/api/ai/story` | STUDENT, TEACHER, ADMIN | Parents blocked from direct student chat/story endpoints |
| `POST` | `/api/ai/question-generator` | TEACHER, ADMIN | Enforces lesson ownership when `lessonId` supplied |
| `POST` | `/api/ai/question-generator/approve` | TEACHER, ADMIN | Explicit teacher approval & persistence; enforces ownership |
| `GET` | `/api/ai/chat/history/student/{studentId}` | Authenticated | Enforces `StudentAccessService` ownership check |
| `GET` | `/api/recommendation/student/{studentId}` | Authenticated | Enforces `StudentAccessService` ownership check |

---

## 8. Phase I vs Phase II Comparison

| Area | Phase I Baseline | Phase II Hardened |
|---|---|---|
| Secrets & Admin | Hardcoded in `application.properties` & `AuthService` | Env vars + BCrypt `admin_user` bootstrap |
| Parent Linking | `@OneToOne`, plaintext temp password email | `@ManyToOne` multi-child + one-time hashed expiring tokens |
| Leaderboard | Raw `Student` entity (leaked email/parent) | Safe `LeaderboardEntryDto` |
| Quiz Scoring | Trusted client XP/coins/score | Server-authoritative `QuizAttemptScoringService` + ledger |
| Offline Sync | Deleted whole queue on HTTP 200 | Per-item ACK, exponential backoff, conflict-safe |
| Service Worker | Only bypassed `/student/` and `/api/` | Bypasses all API/auth prefixes (`eduquest-pwa-v2`) |
| AI Doubt Assistant | Online-only RAG; mixed vector risk | Atomic embeddings + rate limits + offline TF-IDF Vidyabot |
| Adaptive Learning | Not present | Deterministic `AdaptiveLearningService` |
| Analytics | Hardcoded demo fallback arrays | Pure database aggregations + honest empty states |
| Theme Engine | `--bg-primary` mismatch broke light mode | Synced `--bg-base` + `data-theme="sunshine"` light mode |
| Certificate Modal | Emoji placeholder (`📱`) | Real ZXing PNG QR code |
| Game Templates | 5 active + 1 unused `MathAdventure` | 5 active (Math Adventure kept unwired) + Tamil Unicode graphemes |

---

## 9. Accurate Test Suite Status

- **Backend tests:** `RecommendationModuleTest`, `GeminiAIProviderTest`, `DoubtAssistantModuleTest`, `QuizGenerationModuleTest`, `AdaptiveLearningServiceTest`, `QuizAttemptScoringServiceTest`, `OfflineSyncServiceTest`, `AchievementServiceTest`, `StreakServiceTest`, `MissionAndWeeklyChallengeTest`, `AnalyticsServiceTest`, `LeaderboardPrivacyTest`, `CertificateServiceTest`, `AiModulesSecurityIntegrationTest`, `GamifiedPlatformBackendApplicationTests` (isolated H2 profile).
- **Frontend tests:** `offlineRecommendationEngine.test.js`, `eduquestUtils.test.js`, `App.test.js`.
- **Actual measured outcomes** are reported in the final verification summary upon execution.

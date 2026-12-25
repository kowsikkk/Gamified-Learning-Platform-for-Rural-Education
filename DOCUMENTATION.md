# EduQuest – Gamified Learning Platform for Rural Education
## Final Engineering Documentation (Phase I, II & III AI/Algorithm Upgrade)

---

## 1. Executive Summary

**EduQuest** is an offline-first, bilingual (**English + Tamil**), AI-assisted educational platform designed for rural schools with limited or intermittent internet connectivity. Phase III upgrades the backend and React PWA with external Gemini AI integration (`AI_EXTERNAL_ENABLED=true`, default model `gemini-3.5-flash-lite`) and **12 verified algorithms and techniques**, replacing rule-based adaptive difficulty with **Bayesian Knowledge Tracing (BKT)** while retaining weighted scoring + rule-based cold-start recommendations combined with **user-based Collaborative Filtering** and **K-Means student learning pattern clustering**.

---

## 2. All 12 Implemented Algorithms & Mathematical Formulations

| # | Algorithm | Module | File(s) | Status |
|---|---|---|---|---|
| 1 | Retrieval-Augmented Generation (RAG) | AI Doubt Assistant | `DoubtAssistantService.java`, `RetrievalService.java`, `PromptBuilder.java` | Verified & Enhanced |
| 2 | Semantic Search + Cosine Similarity | AI Doubt Assistant | `EmbeddingService.java`, `GeminiEmbeddingProvider.java`, `HashingTfIdfEmbeddingProvider.java` | Verified & Enhanced |
| 3 | Weighted Scoring | Hybrid Recommendations | `RecommendationEngine.java` | Verified |
| 4 | Rule-Based Recommendation | Hybrid Recommendations (Cold-Start / Eligibility) | `RecommendationEngine.java` | Verified & Scoped |
| 5 | User-Based Collaborative Filtering | Hybrid Recommendations | `CollaborativeFilteringService.java` | **Newly Implemented** |
| 6 | K-Means Clustering | Teacher Pattern Analysis | `StudentClusteringService.java`, `TeacherController.java`, `AdminController.java` | **Newly Implemented** |
| 7 | LLM + Prompt Engineering (EN + TA) | AI Quiz Generator | `PromptBuilder.java`, `GeminiAIProvider.java` | Verified & Enhanced |
| 8 | Formal JSON Schema Validation (Draft-07) | AI Quiz & Story Generator | `JsonSchemaValidator.java`, `ResponseParser.java`, `schemas/*.schema.json` | **Newly Implemented** |
| 9 | Queue-Based Synchronization | Offline Mode | `offlineStorage.js`, `syncEngine.js` | Verified |
| 10 | Conflict Resolution | Offline Mode | `QuizAttemptScoringService.java`, `OfflineSyncService.java` | Verified |
| 11 | Bayesian Knowledge Tracing (BKT) | Adaptive Difficulty | `BayesianKnowledgeTracingService.java`, `AdaptiveLearningService.java`, `StudentKnowledgeState.java` | **Newly Implemented** |
| 12 | Sorting and Ranking | Leaderboard | `LeaderboardController.java`, `StudentRepository.java` | Verified & Hardened |

### 2.1 Cosine Similarity (RAG, Embeddings & Collaborative Filtering)
$$\text{sim}(\mathbf{a}, \mathbf{b}) = \frac{\mathbf{a} \cdot \mathbf{b}}{\|\mathbf{a}\|_2 \, \|\mathbf{b}\|_2}$$
- **RAG (`ai.rag.*`):** `similarity-threshold=0.18`, `top-k=3`, `passage-max-chars=350`, NFC Unicode normalization (supports Tamil), prompt-injection filter, quiz answer-key exclusion, and atomic provider selection (prevents comparing incompatible Gemini vs 512-dim local hashed n-gram vectors).
- **Retrieval Mode Distinction:** `AIChatResponseDto.retrievalMode` explicitly returns `SEMANTIC_EMBEDDING`, `LOCAL_TFIDF_LEXICAL`, or `CONTEXT_GUARD_NO_MATCH`.

### 2.2 Six-Factor Weighted Scoring + Hybrid Collaborative Filtering
$$S_{\text{weighted}} = \frac{0.35 f_{\text{weak}} + 0.25 f_{\text{quiz}} + 0.15 f_{\text{comp}} + 0.10 f_{\text{game}} + 0.10 f_{\text{rec}} + 0.05 f_{\text{prog}}}{\sum w_i} \times 100$$

**User-Based Collaborative Filtering (`CollaborativeFilteringService`):**
- Interaction strength for student $u$ and lesson $l$:
  $$r_{u,l} = 0.40 \cdot c_{u,l} + 0.45 \cdot s_{u,l} + 0.15 \cdot \min\left(1, \frac{\text{plays}_{u,l}}{3}\right)$$
- Top-$K$ similar peers (`collab.top-k=5`, `collab.min-similarity=0.10`) using cosine similarity.
- Predicted relevance for unfinished eligible lesson $l$:
  $$\hat{r}_{u,l} = \frac{\sum_{v \in N_K(u)} \text{sim}(u,v) \cdot r_{v,l}}{\sum_{v \in N_K(u)} \text{sim}(u,v)} \times 100$$
- Hybrid blending (`collab.hybrid.*`):
  $$S_{\text{hybrid}} = 0.75 \cdot S_{\text{weighted}} + 0.25 \cdot \hat{r}_{u,l}$$
- Cold-start students fall back transparently to rule-based grade-eligible starter lessons (`RULE_BASED_COLD_START`). **Zero peer PII is ever exposed.**

### 2.3 K-Means Clustering (`StudentClusteringService`)
Normalized 5-D student feature vector $\mathbf{x}_i \in [0, 1]^5$: `[quizAccuracy, lessonCompletionRate, gamePerformance, learningConsistency, recentProgress]`.
- **Initialization:** Deterministic farthest-first (deterministic k-means++) anchored at lowest mean score.
- **Distance:** Euclidean $d(\mathbf{x}, \boldsymbol{\mu}) = \sqrt{\sum_{j=1}^5 (x_j - \mu_j)^2}$.
- **Objective (Inertia):** $\sum_{i=1}^n \|\mathbf{x}_i - \boldsymbol{\mu}_{c(i)}\|_2^2$.
- **Safeguards:** Convergence when assignment unchanged or max centroid shift `< epsilon` (`0.001`), max `50` iterations, empty-cluster recovery (reassign farthest observation), and `INSUFFICIENT_DATA` when $n < k$ (`kmeans.clusters=3`).
- **Interpretation:** Clusters are labeled as *temporary learning patterns* (`Needs Additional Practice`, `Steady Learner`, `Ready for Advanced Content`), never permanent ability labels.

### 2.4 Bayesian Knowledge Tracing (BKT) (`BayesianKnowledgeTracingService`)
Configured initial priors (`parameterSource="CONFIGURED_PRIOR"`, not fitted from corpus): $P(L_0)=0.25$, $P(T)=0.15$, $P(G)=0.20$, $P(S)=0.10$.

- Given correct observation ($O_t = 1$):
  $$P(L_{t-1} \mid O_t = 1) = \frac{P(L_{t-1})(1 - P(S))}{P(L_{t-1})(1 - P(S)) + (1 - P(L_{t-1})) P(G)}$$
- Given incorrect observation ($O_t = 0$):
  $$P(L_{t-1} \mid O_t = 0) = \frac{P(L_{t-1}) P(S)}{P(L_{t-1}) P(S) + (1 - P(L_{t-1}))(1 - P(G))}$$
- Transition update (clamped to $[0.001, 0.999]$):
  $$P(L_t) = P(L_{t-1} \mid O_t) + (1 - P(L_{t-1} \mid O_t)) \cdot P(T)$$
- **Adaptive Difficulty Selection:** `observationCount == 0` → `EASY` (`START_FOUNDATION`), $P(L_t) < 0.45$ → `EASY` (`PRACTICE_EASIER`), $0.45 \le P(L_t) < 0.80$ → `MEDIUM` (`MAINTAIN_AND_REVISE`), $P(L_t) \ge 0.80$ → `HARD` (`ADVANCE_CHALLENGE`).
- **Idempotency:** Updates only execute for `SYNCED` server-verified attempts and check `last_attempt_id` so duplicate offline sync retries never double-update mastery.

### 2.5 Leaderboard Standard Competition Ranking
Database-level deterministic sorting: `ORDER BY xp DESC, level DESC, studentId ASC`.
Rank formula: $\text{rank}(s) = |\{t : t.\text{xp} > s.\text{xp}\}| + 1$ (produces `1, 1, 3` for tied scores).

---

## 3. System Architecture (Mermaid)

```mermaid
flowchart TB
    subgraph Client["React 19 PWA Client"]
        UI["Role Portals (Student / Teacher / Parent / Admin)"]
        Games["5 Active Game Templates"]
        IDB["IndexedDB (EduQuestOfflineDB v3)"]
        SW["Service Worker (eduquest-pwa-v2, NO API caching)"]
        OffAI["Offline Vidyabot (TF-IDF + Cosine)"]
    end

    subgraph Backend["Spring Boot 3.2.5 Backend"]
        Sec["Spring Security + Stateless JWT"]
        AI["AI / RAG Subsystem (Gemini + Fallback + Schema Validator)"]
        Rec["Hybrid Recommendation Engine (Weighted + Rule + CF)"]
        Cluster["K-Means Clustering Service"]
        Score["QuizAttemptScoringService (Idempotent Ledger)"]
        BKT["BKT Adaptive Learning Engine"]
        LB["Leaderboard (DB Sort + Tie-Aware Rank + Pagination)"]
    end

    DB[("MySQL 8.0 / TiDB Cloud\n28 Tables")]

    UI --> Games
    UI --> IDB
    UI --> OffAI
    UI --> SW
    UI -->|"REST / JWT"| Sec
    Sec --> AI
    Sec --> Rec
    Sec --> Cluster
    Sec --> Score
    Sec --> BKT
    Sec --> LB
    Score --> BKT
    AI --> DB
    Rec --> DB
    Cluster --> DB
    Score --> DB
    BKT --> DB
    LB --> DB
```

---

## 4. Database Schema Modifications (Additive)

Migration file: [V3__eduquest_phase3_ai_algorithms.sql](gamified-platform-backend/src/main/resources/db/migration/V3__eduquest_phase3_ai_algorithms.sql) (MySQL 8.0 & TiDB Cloud compatible):
- **New table `student_knowledge_state`:** stores BKT `mastery_probability`, `p_init`, `p_learn`, `p_guess`, `p_slip`, `observation_count`, `correct_count`, `last_attempt_id`, `parameter_source`, unique `(student_id, topic_key)`.
- **Additive columns on `learning_recommendation`:** nullable `collaborative_score DOUBLE` and `recommendation_source VARCHAR(48)`.

Total JPA entities / tables: **28 tables** (previous 27 + `student_knowledge_state`).

---

## 5. New & Updated API Endpoints

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/ai/status` | Authenticated | Safe AI config status (`externalEnabled`, `geminiConfigured`, `model`, `retrievalMode`); never exposes API keys |
| `POST` | `/api/ai/chat` | STUDENT, TEACHER, ADMIN | RAG Vidyabot returning `provider`, `fallbackUsed`, `fallbackReason`, `retrievalMode`, `matchedPassages` |
| `POST` | `/api/ai/question-generator` | TEACHER, ADMIN | Supports `language` (`en`/`ta`), Draft-07 JSON Schema validation + 1 bounded repair retry |
| `GET` | `/teacher/analytics/clusters?k=3` | TEACHER, ADMIN | Scoped K-Means student learning pattern clusters + disclaimer |
| `GET` | `/admin/analytics/clusters?k=3` | ADMIN | Platform-wide K-Means clusters |
| `GET` | `/student/adaptive/overview` | STUDENT, ADMIN | BKT topic mastery probabilities & adaptive difficulty recommendations |
| `GET` | `/parent/child/mastery?studentId=` | PARENT, ADMIN | Verified linked child's BKT mastery summary |
| `GET` | `/leaderboard?page=0&size=50` | Public | Privacy-safe DB-sorted leaderboard with competition ranks (`1, 1, 3`) |
| `GET` | `/leaderboard/paged?page=0&size=20` | Public | Paginated wrapper `{ content, page, size, totalElements, totalPages, hasNext, hasPrevious }` |

---

## 6. Online & Offline AI Workflows

```mermaid
flowchart LR
    Q["Student Question (EN / TA)"] --> Net{"Online?"}
    Net -->|"Yes"| RAG["RetrievalService (NFC + Embeddings + Cosine >= 0.18)"]
    RAG --> Guard{"Context Found?"}
    Guard -->|"No"| Refuse["ContextGuard Refusal"]
    Guard -->|"Yes"| Gem{"Gemini Available?"}
    Gem -->|"Yes"| GemAns["GoogleGeminiAI Grounded Answer"]
    Gem -->|"No / Error"| RuleAns["RuleBasedEducationalAI (fallbackUsed=true + fallbackReason)"]
    Net -->|"No"| OffDB["IndexedDB Downloaded Lesson Bundle"]
    OffDB --> OffRet["OfflineLocalRetrieval (Client TF-IDF + Cosine)"]
```

---

## 7. Deployment & Environment Variables

See `.env.example` and `application-example.properties`:
- `AI_EXTERNAL_ENABLED=true`, `GEMINI_API_KEY=...`, `GEMINI_MODEL=gemini-3.5-flash-lite`, `GEMINI_EMBEDDING_MODEL=...`, `GEMINI_TIMEOUT_MS=12000`, `GEMINI_MAX_RETRIES=1`, `AI_QUIZ_MAX_SCHEMA_RETRIES=1`.
- `COLLAB_TOP_K=5`, `COLLAB_MIN_SIMILARITY=0.10`, `COLLAB_WEIGHT_CONTENT=0.75`, `COLLAB_WEIGHT_CF=0.25`.
- `KMEANS_CLUSTERS=3`, `KMEANS_MAX_ITERATIONS=50`, `KMEANS_EPSILON=0.001`, `KMEANS_MIN_STUDENTS=3`.
- `BKT_P_INIT=0.25`, `BKT_P_LEARN=0.15`, `BKT_P_GUESS=0.20`, `BKT_P_SLIP=0.10`, `BKT_MASTERY_THRESHOLD=0.80`, `BKT_DEVELOPING_THRESHOLD=0.45`.

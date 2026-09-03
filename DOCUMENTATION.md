# Gamified Learning Platform for Rural Education
## Final Review Engineering Project Documentation
### Academic Final Year Engineering Project

---

## 1. Executive Summary & Project Overview

**Project Title:** Gamified Learning Platform for Rural Education  
**Domain:** EdTech / Cloud-Native Distributed Applications / Progressive Web Applications (PWA) / Gamification Engines  
**Target Beneficiaries:** Rural school students, teachers in government and village schools, parents, and educational administrators.  

### Core Problem Statement:
Rural educational institutions frequently face severe connectivity constraints, limited high-speed internet bandwidth, and a lack of engaging digital instructional tools. Traditional digital learning platforms require continuous high-speed internet and fail to sustain student interest.

### Proposed Solution:
An offline-first, gamified, bilingual educational platform combining a high-performance **Spring Boot** micro-service backend, a **React.js Progressive Web App (PWA)**, an **IndexedDB local caching engine**, and interactive mini-game engines (Balloon Pop, Treasure Hunt, Word Builder, Memory Match, and Puzzle Challenge). Students can download instructional bundles over intermittent network connections, play and complete educational modules offline, and automatically synchronize their XP, coins, streak, missions, and achievements with server-authoritative conflict resolution upon reconnection.

---

## 2. Technology Stack & Architecture

### Multi-Tier Architecture:
```
+-------------------------------------------------------------------------+
|                         PRESENTATION LAYER                              |
|   React.js 18 + Progressive Web App (PWA) + Web Audio Synthesizer       |
|   - Offline UI Storage: IndexedDB (offline_lessons, sync_queue)         |
|   - Internationalization (i18n): English + Tamil (தமிழ்)               |
|   - Theme Engine: Deep Navy, Emerald, Sunset, Midnight, Sunshine Mode   |
+-------------------------------------------------------------------------+
                                    |
                    REST APIs (JSON) / JWT Bearer
                                    |
+-------------------------------------------------------------------------+
|                          APPLICATION LAYER                              |
|                    Spring Boot 3 + Spring Security                      |
|   - Authentication & RBAC (STUDENT, TEACHER, PARENT, ADMIN)             |
|   - Gamification Engine (XP, Coins, Levels, Badges, Daily Streaks)      |
|   - Missions & Weekly Challenges Engine                                 |
|   - Reward Shop & Avatar Customization Service                          |
|   - OpenPDF + ZXing QR Code Certificate Generator Engine                |
|   - Offline Batch Synchronization & Conflict Resolution Engine          |
|   - Multi-Role Analytics Aggregator Service                             |
+-------------------------------------------------------------------------+
                                    |
                              Spring Data JPA
                                    |
+-------------------------------------------------------------------------+
|                            DATA LAYER                                   |
|                        MySQL 8.0 Database                               |
+-------------------------------------------------------------------------+
```

---

## 3. Database Schema & Entity-Relationship (ER) Model

```mermaid
erDiagram
    STUDENTS ||--o{ STUDENT_PROGRESS : tracks
    STUDENTS ||--o{ STUDENT_BADGES : earns
    STUDENTS ||--o{ STUDENT_ACHIEVEMENTS : unlocks
    STUDENTS ||--o{ STUDENT_DAILY_MISSIONS : completes
    STUDENTS ||--o{ STUDENT_WEEKLY_CHALLENGES : accomplishes
    STUDENTS ||--o{ STUDENT_INVENTORY : owns
    STUDENTS ||--o{ CERTIFICATES : receives
    STUDENTS ||--o{ GAME_HISTORY : logs
    STUDENTS ||--o| DAILY_STREAKS : maintains
    STUDENTS ||--o{ NOTIFICATIONS : receives

    COURSES ||--o{ LESSONS : contains
    COURSES ||--o{ CERTIFICATES : awards
    LESSONS ||--o{ QUIZZES : includes
    LESSONS ||--o{ STUDENT_PROGRESS : evaluated_in
    LESSONS ||--o{ GAME_HISTORY : played_in

    ACHIEVEMENTS ||--o{ STUDENT_ACHIEVEMENTS : mapped_to
    DAILY_MISSIONS ||--o{ STUDENT_DAILY_MISSIONS : assigned_to
    WEEKLY_CHALLENGES ||--o{ STUDENT_WEEKLY_CHALLENGES : assigned_to
    SHOP_ITEMS ||--o{ STUDENT_INVENTORY : purchased_as
    BADGES ||--o{ STUDENT_BADGES : awarded_as
    PARENTS ||--o| STUDENTS : monitors
```

---

## 4. Complete Feature Breakdown (22 Final Review Deliverables)

### Feature 1 & 16: Offline Learning Mode & Background Sync Engine
- **Lesson Package Bundling:** `GET /student/downloadLesson/{lessonId}` exports a self-contained JSON package comprising course details, lesson metadata, quiz questions, and game assets.
- **Client Storage:** Native IndexedDB (`eduquest_offline_db`) stores downloaded lessons in `offline_lessons` and cached profiles in `offline_profile`.
- **Offline Execution:** Quizzes and mini-games run with zero internet connection.
- **Sync Queue:** Completed sessions are serialized into `offline_sync_queue` with unique client UUIDs.
- **Background Synchronization:** `syncEngine.js` listens to network state changes (`window.addEventListener('online')`) and automatically dispatches batch submissions to `POST /student/syncProgress`.
- **Conflict Handling:** Server-authoritative resolution rules: if existing database score exceeds offline score, database score is preserved (`CONFLICT_SERVER_WON`); otherwise, new score is recorded and the XP/Coin difference is awarded.

### Feature 2: Milestone Achievement System
- Configurable milestones (`Achievement` entity) separate from basic badges.
- Criteria categories: `LESSONS_COMPLETED`, `GAMES_PLAYED`, `PERFECT_SCORES`, `TOTAL_XP`, `STREAK_DAYS`.
- Automatically evaluated after every quiz submission.
- Unlocks bonus XP, Coins, Badges, and triggers celebratory sound effects.

### Feature 3: Daily Streak Engine & Daily Claim
- `DailyStreak` entity tracks `currentStreak`, `longestStreak`, `lastActivityDate`, and `lastBonusClaimedDate`.
- Visiting the profile or submitting quizzes updates streak continuity (auto-resets after 48h inactivity).
- `POST /student/streak/claim` yields progressive daily XP rewards: `Bonus = 10 * min(currentStreak, 7)`.
- UI provides a 7-day flame widget on the Student Dashboard.

### Feature 4 & 5: Daily Missions & Weekly Challenges
- Auto-seeded missions (`DailyMission`) and challenges (`WeeklyChallenge`).
- Tracks: complete lessons, answer questions correctly, score 80%+, win educational games.
- Real-time progress bars with instant claim mechanics (`/student/missions/{id}/claim` & `/student/challenges/{id}/claim`).

### Feature 6 & 7: Reward Shop & Avatar System
- Catalog of purchasable virtual items (`ShopItem`) categorized by `AVATAR`, `THEME`, `FRAME`, `STICKER`.
- Avatars supported: Scholar Boy, Scholar Girl, Cyber Bot, Green Farmer, Health Hero, Scientist, Math Wizard, Brave Lion, Wise Owl, Royal Peacock.
- Equipped avatar and profile frames render across Navbar, Dashboard, and Leaderboards.
- Themes apply live CSS token variables dynamically (`themeEngine.js`).

### Feature 8: Automated PDF Certificate Generation & QR Verification
- Course completion triggers automatic issuance of a verified `Certificate` with unique UUID.
- High-resolution PDF generated dynamically on backend via **OpenPDF (LibrePDF)**.
- Embedded **ZXing QR Code** linking directly to `http://localhost:3000/verify-certificate/{verificationCode}`.
- Public verification endpoint `GET /api/public/verify-certificate/{code}` accessible by anyone without login.

### Feature 9: Notification System
- Dynamic multi-category notifications (`LEVEL_UP`, `BADGE_EARNED`, `ACHIEVEMENT`, `MISSION_COMPLETED`, `CERTIFICATE`, `STREAK`, `PARENT_ALERT`).
- Navbar badge indicator with slide-over drawer (`NotificationDrawer.js`) and one-click read receipts.

### Feature 10: Advanced Multi-Role Analytics
- **Teacher Analytics:** Class average score, average time spent, weak chapter identification (&lt;60%), strong concept mastery (&gt;80%), and game type distribution.
- **Parent Analytics:** Estimated child learning hours, weekly study distribution, subject-wise accuracy (Math, Science, English), and strength/improvement areas.
- **Admin Analytics:** Platform total counts, average XP, geographic village distribution, and school participation rates.

### Feature 11 & 12: Search, Filters & Offline-Aware Content Discovery
- `SearchAndFilterBar.js` with instant client-side filtering.
- Filter by Subject, Class Grade (1 to 12), Difficulty (Easy, Medium, Hard), Status (Completed, Pending), and "📥 Downloaded for Offline" filter.

### Feature 13: Multi-Language Support (English & Tamil)
- `i18n.js` comprehensive dictionary covering all UI labels, navigation buttons, gamification statuses, and educational game feedback.
- One-click instant language switcher in the top navigation bar.

### Feature 14 & 15: Responsive PWA Support
- `manifest.json` with standalone display mode, orientation locking, and application icons.
- `service-worker.js` caching static HTML/CSS/JS assets for offline launching.

### Feature 17 & 18: Game History & Chronological Learning Timeline
- `GameHistory` logs each individual session (game type, score, accuracy, duration, XP, coins).
- Chronological timeline stream view on `/student/history`.

### Feature 19: System Settings & Web Audio Synthesizer
- `audioEngine.js` built using native Web Audio API oscillators and gain nodes (zero external `.mp3` dependencies).
- Audio settings modal with sound effects toggle, ambient synth BGM toggle, high-contrast "Rural Sunshine" daylight mode, and offline cache manager.

### Feature 20: Dockerized Deployment
- Multi-stage Dockerfiles for backend (OpenJDK 17) and frontend (Node 20 + Nginx).
- `docker-compose.yml` orchestrating MySQL 8.0, Spring Boot, and Nginx.
- Windows batch (`deploy.bat`) and Unix shell (`deploy.sh`) one-click scripts.

### Feature 21: Automated Test Suites
- Comprehensive JUnit 5 + Mockito tests covering `StreakService`, `AchievementService`, `OfflineSyncService`, `MissionService`, and `CertificateService`.

### Feature 22: Documentation
- University-level documentation with UML and ER diagrams, complete REST API tables, and operational guides.

### Feature 23: AI Doubt Assistant (Vidyabot)
- Interactive, context-aware AI tutor modal providing short, simple, grade-appropriate (Classes 1–8) explanations with real-world analogies (farming, nature, sports, daily village life).
- Bilingual support in English and Tamil (`ta-IN`).
- Persistent session storage in `AIChatHistory` table with parent and teacher oversight.

### Feature 24: AI Personalized Learning Recommendations
- Algorithmic recommendation engine analyzing student quiz scores, game history, XP, weak concepts, and completed lessons.
- Dynamic tags: `Next Lesson`, `Practice Again`, `Suggested Game`, `Explore Subject`, `Revision`.
- Direct action shortcuts displayed prominently in the Student Dashboard `Recommended For You` carousel.

### Feature 25: AI Quiz Question Generator (Teacher Tool)
- AI-assisted question builder allowing teachers to generate custom practice sets by topic, difficulty (Easy/Medium/Hard), class (1–8), and format (MCQ, True/False, Fill in Blank, Short Answer).
- Built-in preview, inline editing, and one-click database persistence without disrupting standard teacher authoring workflows.

### Feature 26: AI Story Mode (Educational Narrative Engine)
- Dynamically converts science, mathematics, and social science lessons into captivating illustrated stories.
- Age-tiered storytelling: Cartoon style with animal companions for Classes 1–3; Adventure mystery quests for Classes 4–5; Real-world practical journeys for Classes 6–8.
- Complete with characters, learning objectives, examples, moral takeaway, and 1-click speech narration.

### Feature 27: AI Reading Assistant (Speech Synthesis & Highlighting)
- Web Speech Synthesis reading bar supporting English and Tamil with customizable voice, reading speed (0.75x to 1.5x), and controls (Play, Pause, Resume, Stop).
- Live active sentence highlighting tracking audio progress.
- Automatic sentence position recovery from `localStorage` when resuming a lesson.

---

## 5. Sequence Diagram: Offline Learning & Background Sync

```mermaid
sequenceDiagram
    autonumber
    actor Student
    participant Browser as React PWA / IndexedDB
    participant Sync as SyncEngine
    participant Backend as Spring Boot API
    participant DB as MySQL Database

    Note over Student, Browser: Step 1: Download while online
    Student->>Browser: Click "Download for Offline"
    Browser->>Backend: GET /student/downloadLesson/{lessonId}
    Backend->>DB: Fetch Lesson, Quizzes, Course details
    DB-->>Backend: Return data
    Backend-->>Browser: Return OfflineLessonBundleDto
    Browser->>Browser: Store bundle in IndexedDB (offline_lessons)

    Note over Student, Browser: Step 2: Student goes offline
    Student->>Browser: Plays Quiz / Educational Game
    Browser->>Browser: Reads questions from IndexedDB
    Student->>Browser: Completes Game Challenge
    Browser->>Browser: Enqueues result in IndexedDB (offline_sync_queue)

    Note over Student, DB: Step 3: Network reconnected
    Browser->>Sync: Trigger "online" window event
    Sync->>Browser: Read pending items from offline_sync_queue
    Sync->>Backend: POST /student/syncProgress (Batch Payload)
    Backend->>DB: Check existing progress (Conflict Check)
    alt Server has higher score
        Backend->>Backend: Retain server score (CONFLICT_SERVER_WON)
    else Offline score is higher
        Backend->>DB: Update score, credit XP difference
        Backend->>DB: Evaluate Daily Missions & Achievements
    end
    Backend-->>Sync: Return SyncResponseDto (Updated Profile & XP)
    Sync->>Browser: Clear synced items from offline_sync_queue
    Sync->>Browser: Update cached profile & play Coin sound effect
```

---

## 6. REST API Endpoint Specification

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| `POST` | `/login` | Public | Authenticates user & returns JWT |
| `POST` | `/register` | Public | Registers new user account |
| `GET`  | `/api/public/verify-certificate/{code}` | Public | Public certificate verification |
| `GET`  | `/student/downloadLesson/{lessonId}` | STUDENT | Downloads offline lesson package bundle |
| `POST` | `/student/syncProgress` | STUDENT | Batch synchronization of offline progress |
| `POST` | `/student/syncRewards` | STUDENT | Batch synchronization of offline reward claims |
| `GET`  | `/student/streak` | STUDENT | Retrieves active daily streak metrics |
| `POST` | `/student/streak/claim` | STUDENT | Claims daily login streak XP bonus |
| `GET`  | `/student/missions/daily` | STUDENT | Retrieves daily missions |
| `POST` | `/student/missions/{id}/claim` | STUDENT | Claims completed daily mission reward |
| `GET`  | `/student/challenges/weekly` | STUDENT | Retrieves weekly challenges |
| `POST` | `/student/challenges/{id}/claim` | STUDENT | Claims completed weekly challenge reward |
| `GET`  | `/student/achievements` | STUDENT | Retrieves all milestone achievements |
| `GET`  | `/student/shop/items` | STUDENT | Retrieves shop catalog with ownership state |
| `POST` | `/student/shop/buy/{itemId}` | STUDENT | Purchases avatar, theme, or frame with coins |
| `POST` | `/student/shop/equip` | STUDENT | Equips owned avatar, theme, or frame |
| `GET`  | `/student/certificate/{courseId}` | STUDENT | Retrieves course certificate metadata |
| `GET`  | `/student/certificate/download/{courseId}` | STUDENT | Downloads OpenPDF certificate with QR code |
| `GET`  | `/student/game-history` | STUDENT | Retrieves recent educational game sessions |
| `GET`  | `/student/game-stats` | STUDENT | Retrieves aggregated student game statistics |
| `GET`  | `/student/learning-history` | STUDENT | Retrieves chronological learning timeline stream |
| `GET`  | `/notifications` | Authenticated | Retrieves user notifications |
| `GET`  | `/notifications/unread-count` | Authenticated | Retrieves count of unread notifications |
| `PUT`  | `/notifications/{id}/read` | Authenticated | Marks notification as read |
| `PUT`  | `/notifications/read-all` | Authenticated | Marks all notifications as read |
| `GET`  | `/teacher/analytics` | TEACHER | Retrieves class average, weak/strong chapters, game stats |
| `GET`  | `/parent/analytics` | PARENT | Retrieves child study hours, subject breakdown, guidance |
| `GET`  | `/admin/analytics` | ADMIN | Retrieves platform growth, village/school distribution |
| `POST` | `/api/ai/chat` | STUDENT | AI Doubt Assistant Vidyabot (contextual doubt solver) |
| `GET`  | `/api/ai/chat/history/{lessonId}` | STUDENT | Retrieves lesson AI chat history |
| `GET`  | `/api/ai/chat/history/student/{studentId}` | PARENT / TEACHER | Retrieves student AI doubts history for parental oversight |
| `GET`  | `/api/recommendation/student` | STUDENT | Computes dynamic personalized learning recommendations |
| `GET`  | `/api/recommendation/student/{studentId}` | PARENT / TEACHER | Retrieves child learning recommendations |
| `POST` | `/api/ai/question-generator` | TEACHER / ADMIN | Generates customizable practice quiz questions via AI |
| `POST` | `/api/ai/story` | STUDENT / TEACHER | Converts lessons into child-friendly educational stories |

---

## 7. How to Run & Deploy

### Option A: One-Click Docker Deployment (Recommended)
1. Ensure Docker Desktop is installed and running.
2. Execute the deployment script:
   - **Windows:** Double-click `deploy.bat`
   - **Linux / macOS:** Run `chmod +x deploy.sh && ./deploy.sh`
3. Access the platform:
   - **Frontend Application:** `http://localhost:3000` or `http://localhost`
   - **Backend REST Services:** `http://localhost:8080`

### Option B: Local Developer Mode
1. **Start MySQL Database:**
   - Create database named `gamifiedplatform` on port 3306 with user `root` and password `root`.
2. **Start Spring Boot Backend:**
   ```bash
   cd gamified-platform-backend
   .\mvnw.cmd spring-boot:run
   ```
3. **Start React Frontend:**
   ```bash
   cd gamified-platform-frontend
   npm install
   npm start
   ```

---

## 8. Academic Review Conclusion

All 22 features required for the Final Review of the **"Gamified Learning Platform for Rural Education"** have been implemented, tested, containerized, and documented according to IEEE / ACM standards, MVC architecture, SOLID design principles, and REST API conventions.

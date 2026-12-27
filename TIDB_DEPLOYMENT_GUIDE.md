# EduQuest — Safe TiDB Cloud Starter Initialization Guide

This guide separates **one-time schema & seed initialization** from **normal production runtime configuration** so automatic schema changes are disabled after initialization.

> **Do not** run these steps against a database containing live user data without taking a backup first.  
> **Do not** run `V2__eduquest_phase2_hardening.sql` on a brand-new empty TiDB database — it contains `ALTER TABLE` and `INSERT` statements that assume the base tables already exist.

---

## 1. Create the TiDB Cloud Starter Cluster & Database

1. Create a free **TiDB Cloud Starter** cluster.
2. Note the cluster connection details:
   - Host: `<tidb-host>` (port **`4000`**)
   - TLS: **Required** (`sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3`)
   - Username / Password: generated in TiDB Cloud console (store only in Render env vars).
3. Create an empty database (UTF-8 / `utf8mb4` default in TiDB):
   ```sql
   CREATE DATABASE IF NOT EXISTS gamifiedplatform
     CHARACTER SET utf8mb4
     COLLATE utf8mb4_unicode_ci;
   ```

---

## 2. All 27 JPA Entities / Tables Expected

Hibernate creates all 27 tables cleanly from the JPA entities using `GenerationType.IDENTITY` (`AUTO_INCREMENT`), standard column types, and `TEXT`:

| Group | Tables |
|---|---|
| **Users & Auth (5)** | `admin_user`, `teacher`, `parent`, `student`, `parent_activation_token` |
| **Curriculum & Attempts (5)** | `course`, `lesson`, `quiz`, `progress`, `quiz_attempt` |
| **Gamification & Ledger (12)** | `reward_transaction`, `badge`, `student_badge`, `achievement`, `student_achievement`, `daily_streak`, `daily_mission`, `student_daily_mission`, `weekly_challenge`, `student_weekly_challenge`, `shop_item`, `student_inventory` |
| **History, Certs & AI (5)** | `game_history`, `certificate`, `notification`, `ai_chat_history`, `learning_recommendation` |

*(Count check: 5 + 5 + 12 + 5 = **27 tables**.)*

### Seed Data Inserted by `data.sql` (Idempotent `WHERE NOT EXISTS`)
- `badge`: 5 badges
- `achievement`: 11 achievements (includes `ACH_XP_500`, `ACH_XP_1000`)
- `daily_mission`: 4 missions
- `weekly_challenge`: 3 challenges
- `shop_item`: 22 items (10 avatars, 6 themes, 6 profile frames)
- **Total seed rows:** 45 idempotent rows (includes Tamil/Unicode & emoji icons; requires `utf8mb4`).

### Initial Administrator Seed
`AdminBootstrapRunner` runs automatically on startup **only if `admin_user` has 0 rows**, creating one BCrypt-hashed `ADMIN` account using `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD` (minimum 8 characters).

---

## 3. Phase 1 — One-Time Initial Schema Creation & Seeding

Configure the **initial** Render environment variables for the **first boot only**:

```env
SPRING_DATASOURCE_URL=jdbc:mysql://<tidb-host>:4000/gamifiedplatform?sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3&serverTimezone=UTC
SPRING_DATASOURCE_USERNAME=<tidb-user>
SPRING_DATASOURCE_PASSWORD=<tidb-password>
SPRING_JPA_HIBERNATE_DDL_AUTO=update
SPRING_SQL_INIT_MODE=always
SPRING_JPA_OPEN_IN_VIEW=false
ADMIN_BOOTSTRAP_EMAIL=<your-admin-email>
ADMIN_BOOTSTRAP_PASSWORD=<strong-unique-password-min-8-chars>
APP_FRONTEND_URL=https://eduquest-kk.vercel.app
APP_CORS_ALLOWED_ORIGINS=https://eduquest-kk.vercel.app
```

Deploy the Render backend **once** and wait for logs to confirm:
1. HikariCP pool `EduQuestPool` connects over TLS to port `4000`.
2. Hibernate creates the 27 tables.
3. `data.sql` completes without errors.
4. `AdminBootstrapRunner` logs: `Initialized bootstrap administrator account for email: ...`
5. `GET https://eduquest-backend-86if.onrender.com/api/public/health` returns `{"status":"UP"}` and `GET https://eduquest-backend-86if.onrender.com/api/public/health/ready` returns `200` with `"database":"UP"`.
6. `GET https://eduquest-backend-86if.onrender.com/` returns `404 Not Found`.

On **Vercel**, set `REACT_APP_API_BASE_URL=https://eduquest-backend-86if.onrender.com` (no trailing slash) for the production frontend `https://eduquest-kk.vercel.app`. On Render, wildcard origins in `APP_CORS_ALLOWED_ORIGINS` are rejected, and whitespace/trailing slashes are normalized.

### Verify Initialization (Read-Only SQL Check)
In the TiDB Cloud SQL Editor, verify:
```sql
USE gamifiedplatform;
SHOW TABLES; -- expect 27 tables
SELECT COUNT(*) AS badges FROM badge;                 -- expect 5
SELECT COUNT(*) AS achievements FROM achievement;     -- expect 11
SELECT COUNT(*) AS missions FROM daily_mission;       -- expect 4
SELECT COUNT(*) AS challenges FROM weekly_challenge;  -- expect 3
SELECT COUNT(*) AS shop_items FROM shop_item;         -- expect 22
SELECT COUNT(*) AS admins FROM admin_user;            -- expect 1
```

---

## 4. Phase 2 — Normal Production Runtime (Disable Automatic Schema Changes)

Once verification passes, update these **two** Render environment variables and redeploy/restart:

```env
SPRING_JPA_HIBERNATE_DDL_AUTO=validate
SPRING_SQL_INIT_MODE=never
```

Why this matters:
- `validate` verifies the live TiDB schema matches the JPA entities at boot **without ever running `ALTER TABLE` or `CREATE TABLE`**.
- `never` skips re-running `data.sql` on every Render cold-start wake-up, making cold starts faster and preventing accidental seed mutations.

*(If `validate` reports any TiDB-specific DDL/type mismatch on first run, keep note of the exact column mismatch before changing entity mappings; do not leave `update` enabled permanently in production.)*

---

## 5. Future Schema Changes
For any future entity changes after launch:
1. Back up the TiDB database.
2. Author a reviewed, additive SQL migration file in `gamified-platform-backend/src/main/resources/db/migration/`.
3. Apply the SQL migration explicitly in TiDB Cloud SQL Editor (or switch temporarily in a controlled maintenance window).
4. Keep `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` and `SPRING_SQL_INIT_MODE=never` for normal production operation.

---

## 6. Note on Existing Local MySQL Upgrades
If migrating existing data from local MySQL instead of starting fresh:
1. Back up local MySQL with `mysqldump --default-character-set=utf8mb4`.
2. Ensure `V2__eduquest_phase2_hardening.sql` has been applied locally first.
3. Import into TiDB Cloud Starter with `--default-character-set=utf8mb4` over TLS.
4. Verify `course.difficulty` values are uppercase (`EASY`, `MEDIUM`, `HARD`) and confirm Tamil text & emojis rendered intact.
5. Then boot Render directly in **Phase 2** mode (`validate` / `never`).

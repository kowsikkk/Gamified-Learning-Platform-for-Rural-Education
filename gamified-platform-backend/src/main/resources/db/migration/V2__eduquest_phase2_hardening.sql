-- ============================================================================
-- EduQuest Phase II Additive Database Migration (MySQL 8.0 compatible)
-- Safe & non-destructive: preserves all existing records.
-- Always back up existing data before running migrations:
--   mysqldump -u <user> -p gamifiedplatform > backup_before_v2.sql
-- ============================================================================

-- 1. Administrator accounts table (replaces hardcoded credentials)
CREATE TABLE IF NOT EXISTS admin_user (
    admin_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'ADMIN',
    active BOOLEAN DEFAULT TRUE,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 2. One-time parent activation & additional child-link verification tokens
CREATE TABLE IF NOT EXISTS parent_activation_token (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT NOT NULL,
    student_id BIGINT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    token_type VARCHAR(32) NOT NULL,
    expires_at DATETIME NOT NULL,
    used_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_pat_token_hash (token_hash),
    INDEX idx_pat_parent_id (parent_id),
    CONSTRAINT fk_pat_parent FOREIGN KEY (parent_id) REFERENCES parent(parent_id),
    CONSTRAINT fk_pat_student FOREIGN KEY (student_id) REFERENCES student(student_id)
);

-- 3. Authoritative Quiz Attempts table (idempotency & server-side scoring audit)
CREATE TABLE IF NOT EXISTS quiz_attempt (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id VARCHAR(100) NOT NULL UNIQUE,
    student_id BIGINT NOT NULL,
    lesson_id BIGINT NOT NULL,
    content_version VARCHAR(64) NULL,
    source VARCHAR(24) NOT NULL,
    status VARCHAR(32) NOT NULL,
    score_percentage INT NULL,
    correct_answers INT NULL,
    total_questions INT NULL,
    xp_calculated INT NULL,
    xp_awarded INT NULL,
    coins_calculated INT NULL,
    coins_awarded INT NULL,
    time_spent_seconds INT NULL,
    submitted_answers_json TEXT NULL,
    completed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_qa_attempt_id (attempt_id),
    INDEX idx_qa_student_lesson (student_id, lesson_id),
    CONSTRAINT fk_qa_student FOREIGN KEY (student_id) REFERENCES student(student_id),
    CONSTRAINT fk_qa_lesson FOREIGN KEY (lesson_id) REFERENCES lesson(lesson_id)
);

-- 4. Reward Transaction Ledger (prevents duplicate XP/coin rewards)
CREATE TABLE IF NOT EXISTS reward_transaction (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    idempotency_key VARCHAR(150) NOT NULL UNIQUE,
    student_id BIGINT NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    source_id VARCHAR(100) NULL,
    xp_delta INT NOT NULL,
    coins_delta INT NOT NULL,
    reason VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_rt_idempotency_key (idempotency_key),
    INDEX idx_rt_student_id (student_id),
    CONSTRAINT fk_rt_student FOREIGN KEY (student_id) REFERENCES student(student_id)
);

-- 5. MySQL 8.0-safe idempotent additive columns (MySQL 8 does not support ADD COLUMN IF NOT EXISTS)
SET @db = DATABASE();

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE student ADD COLUMN pending_parent_email VARCHAR(255) NULL', 'SELECT 1')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'student' AND COLUMN_NAME = 'pending_parent_email');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE student ADD COLUMN parent_link_verified BOOLEAN DEFAULT TRUE', 'SELECT 1')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'student' AND COLUMN_NAME = 'parent_link_verified');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE parent ADD COLUMN account_activated BOOLEAN DEFAULT TRUE', 'SELECT 1')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'parent' AND COLUMN_NAME = 'account_activated');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE parent ADD COLUMN email_verified BOOLEAN DEFAULT TRUE', 'SELECT 1')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'parent' AND COLUMN_NAME = 'email_verified');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 6. Seed missing XP milestone achievements idempotently
INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_XP_500', 'XP Achiever', 'Reach 500 total XP points', '⚡', 'MASTERY', 100, 30, 'Quiz Master', 500, 'TOTAL_XP'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_XP_500');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_XP_1000', 'XP Legend', 'Reach 1,000 total XP points', '👑', 'MASTERY', 300, 100, NULL, 1000, 'TOTAL_XP'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_XP_1000');

-- 7. Normalize existing course difficulty values to uppercase (non-destructive)
UPDATE course SET difficulty = UPPER(TRIM(difficulty)) WHERE difficulty IS NOT NULL;

-- ============================================================================
-- EduQuest Phase III Additive Migration (MySQL 8.0 / TiDB Cloud Compatible)
-- Preserves all existing tables and rows; introduces:
--   1. student_knowledge_state (Bayesian Knowledge Tracing mastery state)
--   2. learning_recommendation.collaborative_score & recommendation_source
-- ============================================================================

-- 1. Create student_knowledge_state table for BKT topic mastery tracking
CREATE TABLE IF NOT EXISTS student_knowledge_state (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    lesson_id BIGINT NULL,
    topic_key VARCHAR(128) NOT NULL,
    subject VARCHAR(128) NULL,
    mastery_probability DOUBLE NOT NULL,
    p_init DOUBLE NOT NULL,
    p_learn DOUBLE NOT NULL,
    p_guess DOUBLE NOT NULL,
    p_slip DOUBLE NOT NULL,
    observation_count INT NOT NULL DEFAULT 0,
    correct_count INT NOT NULL DEFAULT 0,
    last_attempt_id VARCHAR(100) NULL,
    parameter_source VARCHAR(32) NOT NULL DEFAULT 'CONFIGURED_PRIOR',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sks_student_topic (student_id, topic_key),
    KEY idx_sks_student (student_id),
    KEY idx_sks_lesson (lesson_id),
    CONSTRAINT fk_sks_student FOREIGN KEY (student_id) REFERENCES student(student_id),
    CONSTRAINT fk_sks_lesson FOREIGN KEY (lesson_id) REFERENCES lesson(lesson_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Add collaborative_score to learning_recommendation (guarded for MySQL 8.0)
SET @col_exists := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'learning_recommendation'
      AND COLUMN_NAME = 'collaborative_score'
);
SET @sql := IF(@col_exists = 0,
    'ALTER TABLE learning_recommendation ADD COLUMN collaborative_score DOUBLE NULL',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 3. Add recommendation_source to learning_recommendation (guarded for MySQL 8.0)
SET @col_exists := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'learning_recommendation'
      AND COLUMN_NAME = 'recommendation_source'
);
SET @sql := IF(@col_exists = 0,
    'ALTER TABLE learning_recommendation ADD COLUMN recommendation_source VARCHAR(48) NULL',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

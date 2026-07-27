INSERT INTO badge (badge_name, description, image)
SELECT 'Beginner', 'Complete your first quiz', '🌱'
WHERE NOT EXISTS (SELECT 1 FROM badge WHERE badge_name = 'Beginner');

INSERT INTO badge (badge_name, description, image)
SELECT 'Perfect Score', 'Score 100% on a quiz', '💯'
WHERE NOT EXISTS (SELECT 1 FROM badge WHERE badge_name = 'Perfect Score');

INSERT INTO badge (badge_name, description, image)
SELECT 'Learning Champion', 'Complete 10 lessons', '🏆'
WHERE NOT EXISTS (SELECT 1 FROM badge WHERE badge_name = 'Learning Champion');

INSERT INTO badge (badge_name, description, image)
SELECT 'Quiz Master', 'Earn 500 XP from quizzes', '🎯'
WHERE NOT EXISTS (SELECT 1 FROM badge WHERE badge_name = 'Quiz Master');

INSERT INTO badge (badge_name, description, image)
SELECT 'Streak Hero', 'Login 7 days in a row', '🔥'
WHERE NOT EXISTS (SELECT 1 FROM badge WHERE badge_name = 'Streak Hero');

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

-- Seed Achievements
INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_FIRST_LESSON', 'First Lesson Completed', 'Complete your first lesson on the platform', '🌱', 'LESSONS', 50, 20, 'Beginner', 1, 'LESSONS_COUNT'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_FIRST_LESSON');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_FIRST_GAME', 'First Game Won', 'Win your first educational mini-game', '🎮', 'GAMES', 50, 20, 'Beginner', 1, 'GAMES_COUNT'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_FIRST_GAME');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_10_LESSONS', '10 Lessons Completed', 'Complete 10 comprehensive lessons', '📚', 'LESSONS', 150, 50, 'Learning Champion', 10, 'LESSONS_COUNT'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_10_LESSONS');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_50_CORRECT', '50 Correct Answers', 'Answer 50 questions correctly across all games', '🎯', 'QUIZZES', 200, 60, 'Quiz Master', 50, 'CORRECT_ANSWERS'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_50_CORRECT');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_PERFECT_SCORE', 'Perfect Score', 'Score a 100% on any quiz or mini-game', '💯', 'QUIZZES', 100, 40, 'Perfect Score', 1, 'PERFECT_SCORE'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_PERFECT_SCORE');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_STREAK_7', '7 Day Learning Streak', 'Learn for 7 consecutive days', '🔥', 'STREAK', 250, 80, 'Streak Hero', 7, 'STREAK_DAYS'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_STREAK_7');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_MATH_CHAMP', 'Math Champion', 'Master 5 Mathematics lessons and puzzles', '📐', 'MASTERY', 180, 60, 'Quiz Master', 5, 'SUBJECT_MATH'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_MATH_CHAMP');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_SCIENCE_CHAMP', 'Science Champion', 'Master 5 Science and Nature lessons', '🔬', 'MASTERY', 180, 60, 'Learning Champion', 5, 'SUBJECT_SCIENCE'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_SCIENCE_CHAMP');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_ENGLISH_EXPERT', 'English Expert', 'Master 5 English and Vocabulary lessons', '📖', 'MASTERY', 180, 60, 'Quiz Master', 5, 'SUBJECT_ENGLISH'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_ENGLISH_EXPERT');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_XP_500', 'XP Achiever', 'Reach 500 total XP points', '⚡', 'MASTERY', 100, 30, 'Quiz Master', 500, 'TOTAL_XP'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_XP_500');

INSERT INTO achievement (code, title, description, icon, category, xp_reward, coins_reward, badge_reward, target_value, metric_type)
SELECT 'ACH_XP_1000', 'XP Legend', 'Reach 1,000 total XP points', '👑', 'MASTERY', 300, 100, NULL, 1000, 'TOTAL_XP'
WHERE NOT EXISTS (SELECT 1 FROM achievement WHERE code = 'ACH_XP_1000');

-- Seed Daily Missions
INSERT INTO daily_mission (mission_code, title, description, icon, mission_type, target_count, xp_reward, coins_reward)
SELECT 'DM_LESSON_1', 'Complete 1 Lesson', 'Finish any 1 interactive lesson today', '📖', 'COMPLETE_LESSON', 1, 30, 10
WHERE NOT EXISTS (SELECT 1 FROM daily_mission WHERE mission_code = 'DM_LESSON_1');

INSERT INTO daily_mission (mission_code, title, description, icon, mission_type, target_count, xp_reward, coins_reward)
SELECT 'DM_GAMES_2', 'Solve 2 Games', 'Play and complete 2 educational games', '🎮', 'WIN_GAMES', 2, 40, 15
WHERE NOT EXISTS (SELECT 1 FROM daily_mission WHERE mission_code = 'DM_GAMES_2');

INSERT INTO daily_mission (mission_code, title, description, icon, mission_type, target_count, xp_reward, coins_reward)
SELECT 'DM_EARN_XP', 'Earn 100 XP', 'Earn at least 100 XP through quizzes and games today', '⚡', 'EARN_XP', 100, 50, 20
WHERE NOT EXISTS (SELECT 1 FROM daily_mission WHERE mission_code = 'DM_EARN_XP');

INSERT INTO daily_mission (mission_code, title, description, icon, mission_type, target_count, xp_reward, coins_reward)
SELECT 'DM_MATH_LESSON', 'Math Master', 'Complete 1 Math or Science challenge', '🧮', 'MATH_LESSON', 1, 35, 15
WHERE NOT EXISTS (SELECT 1 FROM daily_mission WHERE mission_code = 'DM_MATH_LESSON');

-- Seed Weekly Challenges
INSERT INTO weekly_challenge (challenge_code, title, description, icon, challenge_type, target_count, xp_reward, coins_reward, badge_reward)
SELECT 'WC_LESSONS_10', 'Complete 10 Lessons', 'Finish 10 lessons across any subjects this week', '📚', 'COMPLETE_LESSONS', 10, 200, 50, 'Learning Champion'
WHERE NOT EXISTS (SELECT 1 FROM weekly_challenge WHERE challenge_code = 'WC_LESSONS_10');

INSERT INTO weekly_challenge (challenge_code, title, description, icon, challenge_type, target_count, xp_reward, coins_reward, badge_reward)
SELECT 'WC_GAMES_20', 'Win 20 Games', 'Successfully complete 20 educational mini-games', '🏆', 'WIN_GAMES', 20, 250, 60, 'Quiz Master'
WHERE NOT EXISTS (SELECT 1 FROM weekly_challenge WHERE challenge_code = 'WC_GAMES_20');

INSERT INTO weekly_challenge (challenge_code, title, description, icon, challenge_type, target_count, xp_reward, coins_reward, badge_reward)
SELECT 'WC_SCORE_80', 'Score Above 80%', 'Score 80% or higher in at least 5 different quizzes', '🎯', 'HIGH_SCORE', 5, 300, 75, 'Perfect Score'
WHERE NOT EXISTS (SELECT 1 FROM weekly_challenge WHERE challenge_code = 'WC_SCORE_80');

-- Seed Shop Items
INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_BOY', 'Village Scholar (Boy)', 'Energetic student ready to learn', 'AVATAR', 0, 'boy', '👦', true
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_BOY');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_GIRL', 'Bright Scholar (Girl)', 'Enthusiastic explorer of knowledge', 'AVATAR', 0, 'girl', '👧', true
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_GIRL');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_ROBOT', 'Cyber Bot 3000', 'High-tech learning companion', 'AVATAR', 50, 'robot', '🤖', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_ROBOT');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_FARMER', 'Green Farmer', 'Master of nature and agriculture', 'AVATAR', 60, 'farmer', '👨‍🌾', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_FARMER');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_DOCTOR', 'Health Hero Doctor', 'Saving lives through science', 'AVATAR', 80, 'doctor', '👩‍⚕️', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_DOCTOR');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_SCIENTIST', 'Cosmic Scientist', 'Discovering laws of the universe', 'AVATAR', 100, 'scientist', '🧑‍🔬', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_SCIENTIST');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_WIZARD', 'Math Wizard', 'Solving puzzles with magic and logic', 'AVATAR', 120, 'wizard', '🧙‍♂️', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_WIZARD');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_LION', 'Brave Lion', 'King of bravery and courage', 'AVATAR', 70, 'lion', '🦁', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_LION');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_OWL', 'Wise Owl', 'Knowledgeable guide of the night', 'AVATAR', 75, 'owl', '🦉', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_OWL');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'AV_PEACOCK', 'Royal Peacock', 'Pride of Indian flora and fauna', 'AVATAR', 90, 'peacock', '🦚', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'AV_PEACOCK');

-- Themes
INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'TH_DEFAULT', 'Classic Deep Navy', 'Balanced dark-mode learning theme', 'THEME', 0, 'default', '🌌', true
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'TH_DEFAULT');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'TH_EMERALD', 'Emerald Valley', 'Lush rural farm greenery theme', 'THEME', 40, 'emerald', '🌿', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'TH_EMERALD');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'TH_SUNSET', 'Sunset Amber', 'Warm radiant harvest glow', 'THEME', 60, 'sunset', '🌅', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'TH_SUNSET');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'TH_MIDNIGHT', 'Midnight Ocean', 'Deep sapphire tranquility', 'THEME', 80, 'midnight', '🌊', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'TH_MIDNIGHT');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'TH_COSMIC', 'Cosmic Purple', 'Futuristic nebula aesthetic', 'THEME', 100, 'cosmic', '✨', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'TH_COSMIC');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'TH_SUNSHINE', 'Rural Sunshine (High Contrast)', 'High contrast sunlight readability', 'THEME', 30, 'sunshine', '☀️', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'TH_SUNSHINE');

-- Profile Frames
INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'FR_NONE', 'No Frame', 'Clean minimal look', 'FRAME', 0, 'none', '⭕', true
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'FR_NONE');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'FR_BRONZE', 'Bronze Ring', 'Marks first learning milestones', 'FRAME', 25, 'bronze', '🥉', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'FR_BRONZE');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'FR_SILVER', 'Silver Laurel', 'Awarded to diligent scholars', 'FRAME', 50, 'silver', '🥈', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'FR_SILVER');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'FR_GOLD', 'Golden Crown', 'Gleaming golden royalty border', 'FRAME', 100, 'gold', '👑', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'FR_GOLD');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'FR_DIAMOND', 'Diamond Sparkle', 'Rare shimmering gem frame', 'FRAME', 150, 'diamond', '💎', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'FR_DIAMOND');

INSERT INTO shop_item (item_code, name, description, category, price_coins, asset_value, icon, is_default)
SELECT 'FR_FLORAL', 'Village Floral Garland', 'Festive traditional floral border', 'FRAME', 60, 'floral', '🌸', false
WHERE NOT EXISTS (SELECT 1 FROM shop_item WHERE item_code = 'FR_FLORAL');


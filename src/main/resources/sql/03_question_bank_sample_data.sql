-- ==============================================================================
-- Optional Local / Testing Sample Data for Question Bank Module (QB-BE-01..07)
-- ==============================================================================
-- NOTE: Not required by production SRS; run manually against nps_feedback_local
-- in MySQL Workbench / CLI when testing APIs or frontend UI locally.
-- Safe & idempotent: re-running this script skips already-inserted rows.
-- ==============================================================================

SET @seed_user_id := COALESCE(
    (SELECT user_id FROM app_user WHERE role = 'SUPER_ADMIN' ORDER BY user_id LIMIT 1),
    1
);

-- ------------------------------------------------------------------------------
-- 1. Sample Question Banks (2 Shared Banks + 1 CoE-Scoped Bank)
-- ------------------------------------------------------------------------------
INSERT INTO question_bank (name, coe_id, semester_id, created_by, updated_by, is_archived, version, created_at, updated_at)
SELECT 'Semester 3 Common Bank', NULL, 3, @seed_user_id, @seed_user_id, FALSE, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (
    SELECT 1 FROM question_bank WHERE name = 'Semester 3 Common Bank' AND coe_id IS NULL AND semester_id = 3
);

INSERT INTO question_bank (name, coe_id, semester_id, created_by, updated_by, is_archived, version, created_at, updated_at)
SELECT 'Semester 5 Common Bank', NULL, 5, @seed_user_id, @seed_user_id, FALSE, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (
    SELECT 1 FROM question_bank WHERE name = 'Semester 5 Common Bank' AND coe_id IS NULL AND semester_id = 5
);

INSERT INTO question_bank (name, coe_id, semester_id, created_by, updated_by, is_archived, version, created_at, updated_at)
SELECT 'PCCOE Semester 3 Custom Bank', 1001, 3, @seed_user_id, @seed_user_id, FALSE, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (
    SELECT 1 FROM question_bank WHERE name = 'PCCOE Semester 3 Custom Bank' AND coe_id = 1001 AND semester_id = 3
);

SET @s3_bank_id := (SELECT bank_id FROM question_bank WHERE name = 'Semester 3 Common Bank' AND coe_id IS NULL AND semester_id = 3 LIMIT 1);
SET @s5_bank_id := (SELECT bank_id FROM question_bank WHERE name = 'Semester 5 Common Bank' AND coe_id IS NULL AND semester_id = 5 LIMIT 1);
SET @coe_bank_id := (SELECT bank_id FROM question_bank WHERE name = 'PCCOE Semester 3 Custom Bank' AND coe_id = 1001 AND semester_id = 3 LIMIT 1);

-- ------------------------------------------------------------------------------
-- 2. Semester 3 Common Bank Questions (covers all core STEP + UI types)
-- ------------------------------------------------------------------------------
INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q1_EMAIL', 'Email', 'EMAIL', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q1_EMAIL');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q2_RECOMMEND', 'How likely are you to recommend the STEP session to a fellow student?', 'LINEAR_SCALE',
       '{"min":0,"max":10,"minLabel":"Definitely will not","maxLabel":"Definitely will"}',
       TRUE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q2_RECOMMEND');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q3_LIKED', 'What did you like most about the STEP session?', 'PARAGRAPH', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q3_LIKED');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q4_IMPROVE', 'What could be better in the STEP session?', 'PARAGRAPH', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q4_IMPROVE');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q5_COVERAGE', 'Session coverage checklist', 'GRID', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q5_COVERAGE');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q6_PACE', 'How was the pace of this week''s sessions?', 'MCQ', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q6_PACE');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q7_MENTOR_CLARITY', 'How clearly did your mentor explain this week''s concepts?', 'LINEAR_SCALE',
       '{"min":1,"max":5,"minLabel":"Not clear","maxLabel":"Very clear"}',
       FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q7_MENTOR_CLARITY');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q8_LAB_INFRA', 'How did the lab systems work this week?', 'DROPDOWN', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q8_LAB_INFRA');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s3_bank_id, 'Q9_MENTOR_NAME', 'Mentor name for this session', 'SHORT_TEXT', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s3_bank_id AND code = 'Q9_MENTOR_NAME');

-- Options for S3 Q5_COVERAGE (7 rows + 2 columns)
SET @s3_q5_id := (SELECT question_id FROM question WHERE bank_id = @s3_bank_id AND code = 'Q5_COVERAGE' LIMIT 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'Practice test difficulty felt appropriate', NULL, 'GRID_ROW', 1
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_ROW' AND sort_order = 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'Practice review was conducted by the mentor', NULL, 'GRID_ROW', 2
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_ROW' AND sort_order = 2);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'Pseudocode / approach was discussed for each problem', NULL, 'GRID_ROW', 3
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_ROW' AND sort_order = 3);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'Concept session for the upcoming session was covered', NULL, 'GRID_ROW', 4
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_ROW' AND sort_order = 4);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'Assignment for the next day was given and explained', NULL, 'GRID_ROW', 5
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_ROW' AND sort_order = 5);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'I was able to complete the last assignment', NULL, 'GRID_ROW', 6
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_ROW' AND sort_order = 6);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'I am clear on the program objective and why it matters', NULL, 'GRID_ROW', 7
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_ROW' AND sort_order = 7);

INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'Yes', 'YES', 'GRID_COLUMN', 1
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_COLUMN' AND sort_order = 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q5_id, 'No', 'NO', 'GRID_COLUMN', 2
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q5_id AND option_role = 'GRID_COLUMN' AND sort_order = 2);

-- Options for S3 Q6_PACE (MCQ)
SET @s3_q6_id := (SELECT question_id FROM question WHERE bank_id = @s3_bank_id AND code = 'Q6_PACE' LIMIT 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q6_id, 'Too slow', 'TOO_SLOW', 'CHOICE', 1
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q6_id AND option_role = 'CHOICE' AND sort_order = 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q6_id, 'Just right', 'JUST_RIGHT', 'CHOICE', 2
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q6_id AND option_role = 'CHOICE' AND sort_order = 2);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q6_id, 'Too fast', 'TOO_FAST', 'CHOICE', 3
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q6_id AND option_role = 'CHOICE' AND sort_order = 3);

-- Options for S3 Q8_LAB_INFRA (DROPDOWN)
SET @s3_q8_id := (SELECT question_id FROM question WHERE bank_id = @s3_bank_id AND code = 'Q8_LAB_INFRA' LIMIT 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q8_id, 'Worked well', 'WORKED_WELL', 'CHOICE', 1
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q8_id AND option_role = 'CHOICE' AND sort_order = 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q8_id, 'Minor issues', 'MINOR_ISSUES', 'CHOICE', 2
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q8_id AND option_role = 'CHOICE' AND sort_order = 2);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s3_q8_id, 'Major issues', 'MAJOR_ISSUES', 'CHOICE', 3
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s3_q8_id AND option_role = 'CHOICE' AND sort_order = 3);

-- ------------------------------------------------------------------------------
-- 3. Semester 5 Common Bank Questions (adds CHECKBOX + Capstone MCQ)
-- ------------------------------------------------------------------------------
INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s5_bank_id, 'Q1_EMAIL', 'Email', 'EMAIL', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s5_bank_id AND code = 'Q1_EMAIL');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s5_bank_id, 'Q2_RECOMMEND', 'How likely are you to recommend the STEP session to a fellow student?', 'LINEAR_SCALE',
       '{"min":0,"max":10,"minLabel":"Definitely will not","maxLabel":"Definitely will"}',
       TRUE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s5_bank_id AND code = 'Q2_RECOMMEND');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s5_bank_id, 'Q10_REVISION_TOPICS', 'Which topics need another session?', 'CHECKBOX', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s5_bank_id AND code = 'Q10_REVISION_TOPICS');

INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @s5_bank_id, 'Q11_PROJECT_READY', 'How ready do you feel for the capstone project?', 'MCQ', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @s5_bank_id AND code = 'Q11_PROJECT_READY');

SET @s5_q10_id := (SELECT question_id FROM question WHERE bank_id = @s5_bank_id AND code = 'Q10_REVISION_TOPICS' LIMIT 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q10_id, 'Data structures', 'DSA', 'CHOICE', 1
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q10_id AND option_role = 'CHOICE' AND sort_order = 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q10_id, 'Spring Boot', 'SPRING_BOOT', 'CHOICE', 2
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q10_id AND option_role = 'CHOICE' AND sort_order = 2);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q10_id, 'React', 'REACT', 'CHOICE', 3
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q10_id AND option_role = 'CHOICE' AND sort_order = 3);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q10_id, 'SQL joins', 'SQL_JOINS', 'CHOICE', 4
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q10_id AND option_role = 'CHOICE' AND sort_order = 4);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q10_id, 'System design', 'SYSTEM_DESIGN', 'CHOICE', 5
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q10_id AND option_role = 'CHOICE' AND sort_order = 5);

SET @s5_q11_id := (SELECT question_id FROM question WHERE bank_id = @s5_bank_id AND code = 'Q11_PROJECT_READY' LIMIT 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q11_id, 'Not ready', 'NOT_READY', 'CHOICE', 1
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q11_id AND option_role = 'CHOICE' AND sort_order = 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q11_id, 'Somewhat ready', 'SOMEWHAT_READY', 'CHOICE', 2
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q11_id AND option_role = 'CHOICE' AND sort_order = 2);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @s5_q11_id, 'Ready', 'READY', 'CHOICE', 3
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @s5_q11_id AND option_role = 'CHOICE' AND sort_order = 3);

-- ------------------------------------------------------------------------------
-- 4. CoE-Scoped Bank Question (for CoE 1001 RBAC testing)
-- ------------------------------------------------------------------------------
INSERT INTO question (bank_id, code, text, type, config_json, is_nps, is_archived, created_by, updated_by, version, created_at, updated_at)
SELECT @coe_bank_id, 'Q_PCCOE_LAB_TIMING', 'Were PCCOE lab timings convenient this week?', 'MCQ', NULL, FALSE, FALSE, @seed_user_id, @seed_user_id, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM question WHERE bank_id = @coe_bank_id AND code = 'Q_PCCOE_LAB_TIMING');

SET @coe_q1_id := (SELECT question_id FROM question WHERE bank_id = @coe_bank_id AND code = 'Q_PCCOE_LAB_TIMING' LIMIT 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @coe_q1_id, 'Yes', 'YES', 'CHOICE', 1
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @coe_q1_id AND option_role = 'CHOICE' AND sort_order = 1);
INSERT INTO question_option (question_id, label, value, option_role, sort_order)
SELECT @coe_q1_id, 'No', 'NO', 'CHOICE', 2
WHERE NOT EXISTS (SELECT 1 FROM question_option WHERE question_id = @coe_q1_id AND option_role = 'CHOICE' AND sort_order = 2);

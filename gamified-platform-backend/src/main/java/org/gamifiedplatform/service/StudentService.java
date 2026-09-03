package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.ChangePasswordRequest;
import org.gamifiedplatform.dto.QuizSubmitRequest;
import org.gamifiedplatform.dto.StudentRegisterRequest;
import org.gamifiedplatform.dto.UpdateProfileRequest;
import org.gamifiedplatform.entity.*;
import org.gamifiedplatform.mail.MailService;
import org.gamifiedplatform.repository.*;
import org.gamifiedplatform.util.PasswordGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final StudentRepository studentRepo;
    private final ProgressRepository progressRepo;
    private final StudentBadgeRepository studentBadgeRepo;
    private final BadgeRepository badgeRepo;
    private final LessonRepository lessonRepo;
    private final PasswordEncoder encoder;
    private final MailService mailService;
    private final StreakService streakService;
    private final MissionService missionService;
    private final WeeklyChallengeService weeklyChallengeService;
    private final AchievementService achievementService;
    private final GameHistoryService gameHistoryService;
    private final NotificationService notificationService;

    @Transactional
    public Student register(StudentRegisterRequest req) {
        if (studentRepo.existsByEmail(req.getEmail()))
            throw new RuntimeException("Email already registered: " + req.getEmail());

        String tempPassword = PasswordGenerator.generate();
        Parent parent = Parent.builder()
                .name(req.getParentName()).email(req.getParentEmail())
                .mobile(req.getParentMobile()).relationship(req.getParentRelationship())
                .password(encoder.encode(tempPassword)).role(Role.PARENT).build();

        Student student = Student.builder()
                .name(req.getName()).email(req.getEmail())
                .password(encoder.encode(req.getPassword()))
                .school(req.getSchool()).studentClass(req.getStudentClass())
                .village(req.getVillage()).parent(parent).role(Role.STUDENT).build();

        Student saved = studentRepo.save(student);
        try {
            mailService.sendParentCredentials(req.getParentEmail(), req.getParentName(), tempPassword);
        } catch (Exception e) {
            System.err.println("Mail send failed: " + e.getMessage());
        }
        return saved;
    }

    public Student getProfile(String email) {
        Student s = studentRepo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        try {
            streakService.checkAndUpdateStreak(s);
        } catch (Exception ignored) {}
        return s;
    }

    @Transactional
    public Student updateProfile(String email, UpdateProfileRequest req) {
        Student student = getProfile(email);
        if (req.getName() != null && !req.getName().isBlank()) student.setName(req.getName());
        if (req.getSchool() != null && !req.getSchool().isBlank()) student.setSchool(req.getSchool());
        if (req.getStudentClass() != null && !req.getStudentClass().isBlank()) student.setStudentClass(req.getStudentClass());
        if (req.getVillage() != null) student.setVillage(req.getVillage());
        return studentRepo.save(student);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest req) {
        Student student = getProfile(email);
        if (!encoder.matches(req.getCurrentPassword(), student.getPassword()))
            throw new RuntimeException("Current password is incorrect");
        student.setPassword(encoder.encode(req.getNewPassword()));
        studentRepo.save(student);
    }

    @Transactional
    public Student submitQuiz(String email, QuizSubmitRequest req) {
        Student student = getProfile(email);

        if (req.getLessonId() != null) {
            lessonRepo.findById(req.getLessonId()).ifPresent(lesson -> {
                int pct = req.getTotalQuestions() > 0
                        ? (req.getCorrectAnswers() * 100 / req.getTotalQuestions()) : 0;

                // Fetch all progress rows for this student+lesson (handles old duplicates)
                List<Progress> allRows = progressRepo
                        .findByStudent_StudentIdAndLesson_LessonId(
                                student.getStudentId(), req.getLessonId());

                // Keep the one with highest bestScore, delete the rest
                Progress existing = null;
                if (!allRows.isEmpty()) {
                    existing = allRows.stream()
                            .max(java.util.Comparator.comparingInt(
                                    p -> p.getBestScore() != null ? p.getBestScore() : (p.getScore() != null ? p.getScore() : 0)))
                            .orElse(allRows.get(0));
                    for (Progress dup : allRows) {
                        if (!dup.getProgressId().equals(existing.getProgressId())) {
                            progressRepo.delete(dup);
                        }
                    }
                }

                int prevXp    = existing != null && existing.getXpAwarded()    != null ? existing.getXpAwarded()    : 0;
                int prevCoins = existing != null && existing.getCoinsAwarded() != null ? existing.getCoinsAwarded() : 0;
                int prevBest  = existing != null && existing.getBestScore()    != null ? existing.getBestScore()
                              : existing != null && existing.getScore()        != null ? existing.getScore() : 0;

                int newXp    = req.getXpEarned()    != null ? req.getXpEarned()    : 0;
                int newCoins = req.getCoinsEarned() != null ? req.getCoinsEarned() : 0;

                int xpDiff    = Math.max(0, newXp    - prevXp);
                int coinsDiff = Math.max(0, newCoins - prevCoins);

                student.setXp(student.getXp() + xpDiff);
                student.setCoins(student.getCoins() + coinsDiff);
                student.setLevel(Math.max(1, student.getXp() / 100 + 1));

                int newBest       = Math.max(prevBest, pct);
                int totalXpNow    = Math.max(prevXp,    newXp);
                int totalCoinsNow = Math.max(prevCoins, newCoins);

                if (existing != null) {
                    existing.setScore(pct);
                    existing.setBestScore(newBest);
                    existing.setXpAwarded(totalXpNow);
                    existing.setCoinsAwarded(totalCoinsNow);
                    existing.setStatus("COMPLETED");
                    existing.setCompletedAt(LocalDateTime.now());
                    progressRepo.save(existing);
                } else {
                    progressRepo.save(Progress.builder()
                            .student(student).lesson(lesson)
                            .status("COMPLETED").score(pct)
                            .bestScore(pct).xpAwarded(newXp).coinsAwarded(newCoins)
                            .completedAt(LocalDateTime.now()).build());
                }

                // Log game history
                try {
                    gameHistoryService.logGamePlay(
                            student,
                            lesson,
                            lesson.getGameType() != null ? lesson.getGameType() : GameType.BALLOON_POP,
                            pct,
                            req.getCorrectAnswers() != null ? req.getCorrectAnswers() : 0,
                            req.getTotalQuestions() != null ? req.getTotalQuestions() : 0,
                            newXp,
                            newCoins,
                            120
                    );
                } catch (Exception ignored) {}

                // Notify parent if student has parent linked
                try {
                    if (student.getParent() != null && student.getParent().getEmail() != null) {
                        notificationService.send(
                                student.getParent().getEmail(),
                                "PARENT",
                                "🌟 Lesson Completed by " + student.getName(),
                                student.getName() + " completed '" + lesson.getTitle() + "' with score " + pct + "% (+" + newXp + " XP)!",
                                "PARENT_ALERT",
                                "/parent/dashboard"
                        );
                    }
                } catch (Exception ignored) {}
            });
        }

        Student saved = studentRepo.save(student);

        if (req.getLessonId() != null) {
            int pct = req.getTotalQuestions() > 0
                    ? (req.getCorrectAnswers() * 100 / req.getTotalQuestions()) : 0;
            int correct = req.getCorrectAnswers() != null ? req.getCorrectAnswers() : 0;
            int total = req.getTotalQuestions() != null ? req.getTotalQuestions() : 0;

            checkAndAwardBadges(saved, correct, total, pct);

            try {
                missionService.trackEvent(saved, "COMPLETE_LESSON", 1);
                missionService.trackEvent(saved, "WIN_GAMES", 1);
                missionService.trackEvent(saved, "EARN_XP", req.getXpEarned() != null ? req.getXpEarned() : 0);
                weeklyChallengeService.trackEvent(saved, "COMPLETE_LESSONS", 1);
                weeklyChallengeService.trackEvent(saved, "WIN_GAMES", 1);
                achievementService.evaluateAndAwardAchievements(saved, pct, total, correct);
            } catch (Exception ignored) {}
        }

        return saved;
    }

    private void awardBadgeIfEligible(Student student, String badgeName) {
        if (studentBadgeRepo.existsByStudent_StudentIdAndBadge_BadgeName(student.getStudentId(), badgeName)) return;
        badgeRepo.findByBadgeName(badgeName).ifPresent(badge ->
            studentBadgeRepo.save(StudentBadge.builder()
                    .student(student).badge(badge).earnedDate(LocalDate.now()).build())
        );
    }

    private void checkAndAwardBadges(Student student, int correctAnswers, int totalQuestions, int score) {
        long completedLessons = progressRepo.findByStudent_StudentId(student.getStudentId())
                .stream().filter(p -> "COMPLETED".equals(p.getStatus())).count();

        // Beginner — first quiz completed
        if (completedLessons >= 1)
            awardBadgeIfEligible(student, "Beginner");

        // Perfect Score — 100% on a quiz
        if (score == 100)
            awardBadgeIfEligible(student, "Perfect Score");

        // Learning Champion — 10 lessons completed
        if (completedLessons >= 10)
            awardBadgeIfEligible(student, "Learning Champion");

        // Quiz Master — XP milestone (50 correct answers worth ~500 XP)
        if (student.getXp() >= 500)
            awardBadgeIfEligible(student, "Quiz Master");
    }

    public List<Student> getAllStudents() { return studentRepo.findAll(); }
    public List<Progress> getProgress(Long studentId) { return progressRepo.findByStudent_StudentId(studentId); }
    public List<StudentBadge> getBadges(Long studentId) { return studentBadgeRepo.findByStudent_StudentId(studentId); }
}

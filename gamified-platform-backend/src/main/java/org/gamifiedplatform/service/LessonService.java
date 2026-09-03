package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.LessonRequest;
import org.gamifiedplatform.entity.Course;
import org.gamifiedplatform.entity.GameType;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.repository.CourseRepository;
import org.gamifiedplatform.repository.LessonRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LessonService {

    private final LessonRepository lessonRepo;
    private final CourseRepository courseRepo;

    public Lesson create(LessonRequest req) {
        Course course = courseRepo.findById(req.getCourseId())
                .orElseThrow(() -> new RuntimeException("Course not found: " + req.getCourseId()));
        Lesson lesson = Lesson.builder()
                .title(req.getTitle())
                .description(req.getDescription())
                .videoUrl(req.getVideoUrl())
                .gameType(req.getGameType() != null ? req.getGameType() : GameType.BALLOON_POP)
                .course(course)
                .build();
        return lessonRepo.save(lesson);
    }

    public List<Lesson> getByCourse(Long courseId) {
        return lessonRepo.findByCourse_CourseId(courseId);
    }

    public Lesson getById(Long id) {
        return lessonRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Lesson not found: " + id));
    }
}

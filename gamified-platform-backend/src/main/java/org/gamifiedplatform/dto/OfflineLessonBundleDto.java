package org.gamifiedplatform.dto;

import lombok.*;
import org.gamifiedplatform.entity.Lesson;
import org.gamifiedplatform.entity.Quiz;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfflineLessonBundleDto {
    private Lesson lesson;
    private Long courseId;
    private String courseTitle;
    private String subject;
    private Integer grade;
    private List<Quiz> quizzes;
    private String gameType;
    private String bundleVersion;
    private Long downloadedAtTimestamp;
}

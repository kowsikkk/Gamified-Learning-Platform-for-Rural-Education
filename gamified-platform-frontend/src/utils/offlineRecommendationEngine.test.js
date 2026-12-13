import { computeOfflineRecommendations } from './offlineRecommendationEngine';

describe('offlineRecommendationEngine', () => {
  const sampleCourses = [
    {
      courseId: 1,
      title: 'Science',
      grade: 5,
      lessons: [
        { lessonId: 10, title: 'Photosynthesis', gameType: 'BALLOON_POP' },
        { lessonId: 11, title: 'Water Cycle', gameType: 'TREASURE_HUNT' }
      ]
    }
  ];

  test('computes offline recommendations using cached progress and queued sync items', () => {
    const result = computeOfflineRecommendations({
      courses: sampleCourses,
      downloadedLessons: [{ lessonId: 11, bundle: { lesson: { lessonId: 11, title: 'Water Cycle', gameType: 'TREASURE_HUNT' } } }],
      progressList: [{ lessonId: 10, status: 'COMPLETED', score: 50, bestScore: 50 }],
      syncQueue: [],
      profile: { studentClass: '5' }
    });

    expect(result.source).toBe('OFFLINE_LOCAL');
    expect(result.weakChapters).toHaveLength(1);
    expect(result.weakChapters[0].bestScore).toBe(50);

    const types = result.recommendations.map(r => r.recommendationType);
    expect(types).toContain('PRACTICE_AGAIN');
    expect(types).toContain('NEXT_LESSON');
    result.recommendations.forEach(rec => {
      expect(rec.source).toBe('OFFLINE_LOCAL');
      expect(rec.reason).toBeTruthy();
      expect(rec.score).toBeGreaterThan(0);
    });
  });

  test('returns empty list when no offline courses or downloaded lessons exist', () => {
    const result = computeOfflineRecommendations({
      courses: [],
      downloadedLessons: [],
      progressList: [],
      syncQueue: []
    });
    expect(result.recommendations).toEqual([]);
    expect(result.weakChapters).toEqual([]);
  });

  test('avoids recommending mastered lessons for practice again', () => {
    const result = computeOfflineRecommendations({
      courses: sampleCourses,
      downloadedLessons: [],
      progressList: [
        { lessonId: 10, status: 'COMPLETED', score: 92, bestScore: 92 },
        { lessonId: 11, status: 'COMPLETED', score: 90, bestScore: 90 }
      ],
      syncQueue: []
    });

    const practice = result.recommendations.filter(r => r.recommendationType === 'PRACTICE_AGAIN');
    expect(practice).toHaveLength(0);
  });
});

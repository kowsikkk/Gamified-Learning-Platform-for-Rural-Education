// Offline Weighted Rule-Based Recommendation Engine
// Mirrors server RecommendationEngine weights and types using IndexedDB cached data.

const WEIGHTS = {
  weakTopic: 0.35,
  quizPerformance: 0.25,
  completion: 0.15,
  gamePerformance: 0.10,
  recency: 0.10,
  progression: 0.05
};

const MASTERY_THRESHOLD = 85;
const ALL_GAME_TYPES = ['BALLOON_POP', 'TREASURE_HUNT', 'WORD_BUILDER', 'MEMORY_MATCH', 'PUZZLE_CHALLENGE'];

const clamp01 = (v) => Math.max(0, Math.min(1, v));

const combineNormalized = (weak, quiz, comp, game, recency, prog) => {
  const sum = WEIGHTS.weakTopic + WEIGHTS.quizPerformance + WEIGHTS.completion
    + WEIGHTS.gamePerformance + WEIGHTS.recency + WEIGHTS.progression;
  const raw = (
    WEIGHTS.weakTopic * clamp01(weak) +
    WEIGHTS.quizPerformance * clamp01(quiz) +
    WEIGHTS.completion * clamp01(comp) +
    WEIGHTS.gamePerformance * clamp01(game) +
    WEIGHTS.recency * clamp01(recency) +
    WEIGHTS.progression * clamp01(prog)
  ) / sum;
  return Math.round(raw * 1000) / 10;
};

const formatGameName = (raw) => {
  if (!raw) return 'Game';
  return raw.split('_').filter(Boolean)
    .map(w => w.charAt(0).toUpperCase() + w.slice(1).toLowerCase())
    .join(' ');
};

const daysBetweenNow = (isoOrDate) => {
  if (!isoOrDate) return null;
  const ts = new Date(isoOrDate).getTime();
  if (Number.isNaN(ts)) return null;
  return Math.max(0, Math.floor((Date.now() - ts) / (1000 * 60 * 60 * 24)));
};

export function computeOfflineRecommendations({
  courses = [],
  downloadedLessons = [],
  progressList = [],
  syncQueue = [],
  profile = null
} = {}) {
  // Build catalog of available offline lessons/courses
  const lessonMap = new Map();
  const courseMap = new Map();

  courses.forEach(c => {
    if (!c || !c.courseId) return;
    courseMap.set(Number(c.courseId), c);
    (c.lessons || []).forEach(l => {
      if (l && l.lessonId) {
        lessonMap.set(Number(l.lessonId), {
          ...l,
          course: l.course || { courseId: c.courseId, title: c.title, grade: c.grade },
          isDownloaded: false
        });
      }
    });
  });

  downloadedLessons.forEach(item => {
    const bundle = item?.bundle || item;
    const lesson = bundle?.lesson;
    if (!lesson || !lesson.lessonId) return;
    const lid = Number(lesson.lessonId);
    const existing = lessonMap.get(lid) || {};
    lessonMap.set(lid, {
      ...existing,
      ...lesson,
      course: lesson.course || existing.course || {
        courseId: bundle.courseId,
        title: bundle.courseTitle || 'Offline Course'
      },
      isDownloaded: true
    });
  });

  if (lessonMap.size === 0) {
    return { recommendations: [], weakChapters: [], source: 'OFFLINE_LOCAL' };
  }

  // Merge cached server progress with pending offline sync queue completions
  const effectiveProgress = new Map();
  progressList.forEach(p => {
    const lid = Number(p.lessonId || p.lesson?.lessonId);
    if (!lid) return;
    const best = Math.max(Number(p.bestScore ?? -1), Number(p.score ?? -1));
    effectiveProgress.set(lid, {
      lessonId: lid,
      status: p.status,
      score: p.score ?? null,
      bestScore: best >= 0 ? best : null,
      completedAt: p.completedAt || null,
      attempts: 1
    });
  });

  syncQueue.forEach(q => {
    const lid = Number(q.lessonId);
    if (!lid) return;
    const prev = effectiveProgress.get(lid);
    const qScore = Number(q.score ?? 0);
    const prevBest = prev?.bestScore ?? -1;
    effectiveProgress.set(lid, {
      lessonId: lid,
      status: 'COMPLETED',
      score: qScore,
      bestScore: Math.max(prevBest, qScore),
      completedAt: q.completedAtIso || new Date().toISOString(),
      attempts: (prev?.attempts || 0) + 1
    });
  });

  const allLessons = Array.from(lessonMap.values());
  const candidates = [];
  const selectedLessonIds = new Set();
  const seenKeys = new Set();
  const weakChapters = [];

  const addCandidate = (rec) => {
    const lid = rec.lesson?.lessonId || null;
    const key = `${rec.recommendationType}:${lid ?? rec.title}`;
    if (!seenKeys.has(key)) {
      seenKeys.add(key);
      if (lid) selectedLessonIds.add(lid);
      candidates.push(rec);
    }
  };

  // 1. PRACTICE_AGAIN for attempted lessons with bestScore < 70%
  const weakItems = [];
  effectiveProgress.forEach((p, lid) => {
    const lesson = lessonMap.get(lid);
    if (!lesson || p.bestScore === null || p.bestScore >= 70) return;
    weakItems.push({ lesson, progress: p });
    weakChapters.push({
      lessonId: lid,
      title: lesson.title,
      subject: lesson.course?.title || 'Subject',
      bestScore: p.bestScore
    });
  });
  weakItems.sort((a, b) => a.progress.bestScore - b.progress.bestScore);

  weakItems.forEach(({ lesson, progress }) => {
    const gt = lesson.gameType || 'BALLOON_POP';
    const weakFactor = clamp01((70 - progress.bestScore) / 70);
    const quizFactor = clamp01((100 - progress.bestScore) / 100);
    const days = daysBetweenNow(progress.completedAt);
    const recencyFactor = days === null ? 0.7 : clamp01(days / 7);
    const score = combineNormalized(weakFactor, quizFactor, 0.5, 0.5, recencyFactor, 0.85);

    addCandidate({
      id: `offline-practice-${lesson.lessonId}`,
      recommendationType: 'PRACTICE_AGAIN',
      title: `Practice: ${lesson.title}`,
      description: `Offline targeted practice to improve your score from ${progress.bestScore}% toward mastery.`,
      reason: `Your cached best score on ${lesson.title} is ${progress.bestScore}%. Replay with ${formatGameName(gt)} offline and sync later.`,
      subject: lesson.course?.title || 'Subject',
      suggestedGame: gt,
      lesson,
      score,
      priority: Math.round(score),
      source: 'OFFLINE_LOCAL',
      createdAt: new Date().toISOString()
    });
  });

  // 2. NEXT_LESSON for incomplete lessons (prefer downloaded offline lessons & student's grade)
  const studentGrade = profile?.studentClass ? String(profile.studentClass).replace(/[^0-9]/g, '') : '';
  const orderedLessons = [...allLessons].sort((a, b) => {
    const aDl = a.isDownloaded ? 0 : 1;
    const bDl = b.isDownloaded ? 0 : 1;
    if (aDl !== bDl) return aDl - bDl;
    const aGradeMatch = studentGrade && String(a.course?.grade || '') === studentGrade ? 0 : 1;
    const bGradeMatch = studentGrade && String(b.course?.grade || '') === studentGrade ? 0 : 1;
    return aGradeMatch - bGradeMatch;
  });

  const nextLesson = orderedLessons.find(l => {
    const p = effectiveProgress.get(Number(l.lessonId));
    return (!p || p.status !== 'COMPLETED') && !selectedLessonIds.has(l.lessonId);
  });

  if (nextLesson) {
    const gt = nextLesson.gameType || 'BALLOON_POP';
    const score = combineNormalized(0.5, 0.5, 1.0, 0.6, 0.6, 1.0);
    addCandidate({
      id: `offline-next-${nextLesson.lessonId}`,
      recommendationType: 'NEXT_LESSON',
      title: `Next: ${nextLesson.title}`,
      description: `Continue learning ${nextLesson.course?.title || 'your course'}${nextLesson.isDownloaded ? ' (available offline)' : ''}.`,
      reason: nextLesson.isDownloaded
        ? `${nextLesson.title} is downloaded for offline study and has not been completed yet.`
        : `${nextLesson.title} is the next uncompleted lesson in ${nextLesson.course?.title || 'your curriculum'}.`,
      subject: nextLesson.course?.title || 'Curriculum',
      suggestedGame: gt,
      lesson: nextLesson,
      score,
      priority: Math.round(score),
      source: 'OFFLINE_LOCAL',
      createdAt: new Date().toISOString()
    });
  }

  // 3. REVISION_LESSON for older completed lessons below mastery threshold
  for (const [lid, p] of effectiveProgress.entries()) {
    const l = lessonMap.get(lid);
    if (!l || selectedLessonIds.has(l.lessonId)) continue;
    if (p.status !== 'COMPLETED' || (p.bestScore !== null && p.bestScore >= MASTERY_THRESHOLD)) continue;
    const days = daysBetweenNow(p.completedAt);
    if (days !== null && days >= 2) {
      const gt = l.gameType || 'BALLOON_POP';
      const quizFactor = p.bestScore !== null ? clamp01((100 - p.bestScore) / 100) : 0.4;
      const score = combineNormalized(0.3, quizFactor, 0.35, 0.4, clamp01(days / 7), 0.5);
      addCandidate({
        id: `offline-rev-${l.lessonId}`,
        recommendationType: 'REVISION_LESSON',
        title: `Revise: ${l.title}`,
        description: 'Spaced-repetition review from your offline study history.',
        reason: `Completed ${days} days ago${p.bestScore !== null ? ` (best score: ${p.bestScore}%)` : ''}. A quick review keeps concepts sharp.`,
        subject: l.course?.title || 'Revision',
        suggestedGame: gt,
        lesson: l,
        score,
        priority: Math.round(score),
        source: 'OFFLINE_LOCAL',
        createdAt: new Date().toISOString()
      });
      break;
    }
  }

  // 4. SUGGESTED_GAME on non-mastered lessons
  const gamePlayCounts = new Map(ALL_GAME_TYPES.map(gt => [gt, 0]));
  effectiveProgress.forEach((p, lid) => {
    const l = lessonMap.get(lid);
    if (l?.gameType) {
      gamePlayCounts.set(l.gameType, (gamePlayCounts.get(l.gameType) || 0) + (p.attempts || 1));
    }
  });
  const leastPlayedGame = [...gamePlayCounts.entries()].sort((a, b) => a[1] - b[1])[0]?.[0] || 'BALLOON_POP';
  const gameLesson = orderedLessons.find(l => {
    const p = effectiveProgress.get(Number(l.lessonId));
    const mastered = p?.status === 'COMPLETED' && p?.bestScore !== null && p.bestScore >= MASTERY_THRESHOLD;
    return l.gameType === leastPlayedGame && !mastered && !selectedLessonIds.has(l.lessonId);
  }) || orderedLessons.find(l => {
    const p = effectiveProgress.get(Number(l.lessonId));
    const mastered = p?.status === 'COMPLETED' && p?.bestScore !== null && p.bestScore >= MASTERY_THRESHOLD;
    return !mastered && !selectedLessonIds.has(l.lessonId);
  });

  if (gameLesson) {
    const gt = gameLesson.gameType || leastPlayedGame;
    const score = combineNormalized(0.35, 0.45, 0.7, 0.75, 0.55, 0.75);
    addCandidate({
      id: `offline-game-${gameLesson.lessonId}`,
      recommendationType: 'SUGGESTED_GAME',
      title: `Play ${formatGameName(gt)}`,
      description: `Interactive ${formatGameName(gt)} challenge in ${gameLesson.title}.`,
      reason: `You have played ${formatGameName(gt)} least often (${gamePlayCounts.get(gt) || 0} cached sessions). Try it in ${gameLesson.title}!`,
      subject: gameLesson.course?.title || 'Interactive Game',
      suggestedGame: gt,
      lesson: gameLesson,
      score,
      priority: Math.round(score),
      source: 'OFFLINE_LOCAL',
      createdAt: new Date().toISOString()
    });
  }

  // 5. SUGGESTED_SUBJECT fallback for incomplete course exploration
  const exploreLesson = orderedLessons.find(l => {
    const p = effectiveProgress.get(Number(l.lessonId));
    return !p && !selectedLessonIds.has(l.lessonId);
  });
  if (exploreLesson) {
    const gt = exploreLesson.gameType || 'BALLOON_POP';
    const score = combineNormalized(0.25, 0.45, 1.0, 0.5, 0.5, 0.7);
    addCandidate({
      id: `offline-subj-${exploreLesson.lessonId}`,
      recommendationType: 'SUGGESTED_SUBJECT',
      title: `Explore: ${exploreLesson.course?.title || exploreLesson.title}`,
      description: `Start exploring ${exploreLesson.title} offline.`,
      reason: `You have not attempted ${exploreLesson.title} yet. Try it to broaden your subject progress.`,
      subject: exploreLesson.course?.title || 'Explore',
      suggestedGame: gt,
      lesson: exploreLesson,
      score,
      priority: Math.round(score),
      source: 'OFFLINE_LOCAL',
      createdAt: new Date().toISOString()
    });
  }

  candidates.sort((a, b) => (b.score || 0) - (a.score || 0));
  return {
    recommendations: candidates.slice(0, 5),
    weakChapters,
    source: 'OFFLINE_LOCAL'
  };
}

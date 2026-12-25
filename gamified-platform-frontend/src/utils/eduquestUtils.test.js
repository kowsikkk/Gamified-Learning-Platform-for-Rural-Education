import { applyTheme, THEMES } from './themeEngine';
import { setLanguage, t } from './i18n';
import { answerDoubtOffline } from './offlineDoubtAssistant';
import { getLevel, getLevelProgress } from './helpers';

beforeEach(() => {
  localStorage.clear();
});

test('themeEngine updates both --bg-base and --bg-primary including sunshine light theme', () => {
  applyTheme('sunshine');
  expect(document.documentElement.style.getPropertyValue('--bg-base')).toBe(THEMES.sunshine.vars['--bg-base']);
  expect(document.documentElement.style.getPropertyValue('--bg-primary')).toBe(THEMES.sunshine.vars['--bg-primary']);
  expect(document.documentElement.getAttribute('data-theme')).toBe('sunshine');
});

test('i18n switches cleanly between English and Tamil', () => {
  setLanguage('en');
  expect(t('dashboard')).toBe('Dashboard');
  setLanguage('ta');
  expect(t('dashboard')).toBe('முகப்புப்பலகை');
});

test('offlineDoubtAssistant retrieves relevant lesson notes and identifies itself as OfflineLocalRetrieval', () => {
  const bundle = {
    lesson: {
      title: 'Photosynthesis',
      description: 'Green plants use chlorophyll and sunlight to make glucose food and release oxygen.'
    },
    offlineExplanations: ['Chlorophyll gives leaves their green color and absorbs sunlight.'],
    quizzes: [{ question: 'Which gas do plants release?', correctAnswer: 'Oxygen' }]
  };

  const res = answerDoubtOffline(bundle, 'How does chlorophyll use sunlight?', 'en');
  expect(res.provider).toBe('OfflineLocalRetrieval');
  expect(res.contextGrounded).toBe(true);
  expect(res.answer.toLowerCase()).toContain('chlorophyll');

  const unrelated = answerDoubtOffline(bundle, 'Who won the football championship?', 'en');
  expect(unrelated.provider).toBe('OfflineLocalRetrieval');
  expect(unrelated.contextGrounded).toBe(false);
});

test('helpers compute consistent levels and progress percentages', () => {
  expect(getLevel(0)).toBe(1);
  expect(getLevel(150)).toBe(2);
  expect(getLevelProgress(100)).toBeGreaterThanOrEqual(0);
  expect(getLevelProgress(100)).toBeLessThanOrEqual(100);
});

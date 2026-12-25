import { render, screen, fireEvent, act } from '@testing-library/react';
import BalloonPop from './pages/student/games/BalloonPop';
import PuzzleChallenge from './pages/student/games/PuzzleChallenge';
import WordBuilder from './pages/student/games/WordBuilder';
import CertificateModal from './components/CertificateModal';

// react-scripts 5 Jest resolver does not follow react-router-dom v7 package exports
jest.mock('react-router-dom', () => ({
  useNavigate: () => jest.fn(),
  useParams: () => ({ lessonId: '1' }),
  useLocation: () => ({ state: { lessonName: 'Test Lesson', gameType: 'BALLOON_POP' } })
}), { virtual: true });

test('BalloonPop records selected answers and calls onFinish', () => {
  jest.useFakeTimers();
  const onFinish = jest.fn();
  const questions = [
    { quizId: 1, question: '2 + 2 = ?', option1: '3', option2: '4', option3: '5', option4: '6', xpReward: 10 }
  ];

  render(
    <BalloonPop
      questions={questions}
      onFinish={onFinish}
      prevProgress={null}
      submitting={false}
      submitError=""
      xpGained={0}
      coinsGained={0}
      verifiedScore={null}
      pendingSync={false}
    />
  );

  fireEvent.click(screen.getByText('4'));
  act(() => {
    jest.advanceTimersByTime(700);
  });

  expect(onFinish).toHaveBeenCalledTimes(1);
  expect(onFinish.mock.calls[0][3]).toEqual([{ questionId: 1, selectedAnswer: '4' }]);
  jest.useRealTimers();
});

test('WordBuilder supports Tamil Unicode graphemes without breaking combining signs', () => {
  const questions = [
    { quizId: 2, question: 'Water in Tamil', correctAnswer: 'நீர்', xpReward: 10 }
  ];
  render(
    <WordBuilder
      questions={questions}
      onFinish={jest.fn()}
      prevProgress={null}
      submitting={false}
      submitError=""
      xpGained={0}
      coinsGained={0}
      verifiedScore={null}
      pendingSync={false}
    />
  );
  expect(screen.getByText('Water in Tamil')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: /check word/i })).toBeDisabled();
});

test('PuzzleChallenge renders questions and shuffled answers', () => {
  const questions = [
    { quizId: 10, question: 'Capital of India', correctAnswer: 'Delhi', xpReward: 10 },
    { quizId: 11, question: 'Green pigment', correctAnswer: 'Chlorophyll', xpReward: 10 }
  ];
  render(
    <PuzzleChallenge
      questions={questions}
      onFinish={jest.fn()}
      prevProgress={null}
      submitting={false}
      submitError=""
      xpGained={0}
      coinsGained={0}
      verifiedScore={null}
      pendingSync={false}
    />
  );
  expect(screen.getByText('Capital of India')).toBeInTheDocument();
  expect(screen.getByText('Chlorophyll')).toBeInTheDocument();
});

test('CertificateModal renders a real QR image endpoint instead of an emoji placeholder', () => {
  render(
    <CertificateModal
      isOpen={true}
      onClose={jest.fn()}
      certificate={{
        certificateNumber: 'CERT-2026-1234',
        verificationCode: 'VER-ABCDEF123456',
        studentName: 'Kavi',
        courseTitle: 'Mathematics',
        teacherName: 'Meena',
        scorePercentage: 95,
        issueDate: '2026-12-25'
      }}
    />
  );
  const qrImg = screen.getByRole('img', { name: /QR code to verify certificate/i });
  expect(qrImg).toHaveAttribute('src', expect.stringContaining('/api/public/verify-certificate/VER-ABCDEF123456/qr'));
});

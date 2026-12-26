import { useState, useEffect } from 'react';

// Multi-language localization dictionary (English & Tamil) for Rural Education Platform
export const translations = {
  en: {
    // Navigation & Common
    appName: "EduQuest",
    appTitle: "Gamified Learning Platform for Rural Education",
    dashboard: "Dashboard",
    courses: "Courses",
    leaderboard: "Leaderboard",
    rewards: "Rewards",
    students: "Students",
    teachers: "Teachers",
    gamification: "Gamification",
    reports: "Reports",
    logout: "Logout",
    profile: "Profile",
    settings: "Settings",
    notifications: "Notifications",
    back: "Back",
    loading: "Loading...",
    save: "Save",
    cancel: "Cancel",
    close: "Close",
    edit: "Edit",
    password: "Password",
    stats: "Stats",
    start: "Start",
    saveChanges: "Save Changes",

    // Status & Offline
    online: "Online",
    offlineMode: "Offline Mode (Learning Available)",
    syncing: "Syncing...",
    allSynced: "All offline progress synced!",
    pendingSync: "item(s) pending sync",
    syncNow: "Sync Now",
    downloadForOffline: "Download for Offline",
    downloaded: "Offline Ready",
    downloading: "Downloading...",
    removeDownload: "Remove Download",
    cachedLessons: "Cached Lessons for Offline",
    cachedDataNotice: "Showing saved offline data until the server is ready.",
    serverWakingDisabledHint: "Server is waking up. Please wait before submitting.",

    // Backend Wake-up & Readiness Banner
    backendStartingTitle: "Starting server. Please wait...",
    backendWakingSub: "Waking up the backend service (attempt {attempt}). You can browse freely while it starts.",
    backendDbConnecting: "Server is running. Connecting to the database...",
    backendAttemptLabel: "Checking database readiness (attempt {attempt}).",
    backendUnavailableTitle: "Backend temporarily unavailable. Please try again.",
    retryConnection: "Retry Connection",

    // Student Dashboard
    welcomeBack: "Welcome back",
    keepLearning: "Keep learning and earning XP!",
    totalXp: "Total XP",
    currentLevel: "Current Level",
    currentRank: "Current Rank",
    coins: "Coins",
    badges: "Badges",
    levelProgress: "Level Progress",
    quickStats: "Quick Stats",
    lessonsCompleted: "Lessons Completed",
    school: "School",
    village: "Village",
    class: "Class",
    myBadges: "My Badges",
    continueLearning: "Continue Learning",
    viewAllCourses: "View All Courses",
    learningTimeline: "Learning Timeline",
    noBadgesYet: "No badges yet. Complete quizzes to earn badges!",

    // Daily Streak & Missions
    dailyStreak: "Daily Streak",
    streakActive: "Days Streak Active! Keep learning every day!",
    claimStreakBonus: "Claim Streak Bonus",
    claimBonus: "🎁 Claim Bonus",
    claimed: "Claimed",
    dailyMissions: "Daily Missions",
    weeklyChallenges: "Weekly Challenges",
    claim: "Claim",
    completed: "Completed",
    inProgress: "In Progress",
    resetsMidnight: "Resets midnight",

    // Reward Shop, Avatars, Themes, Frames
    rewardShop: "Reward Shop",
    avatars: "Avatars",
    themes: "Themes",
    frames: "Frames",
    stickers: "Stickers",
    allItems: "All Items",
    buyFor: "Unlock for",
    equip: "Equip",
    equipped: "Equipped",
    unlocked: "Unlocked",
    availableCoins: "Available Coins",
    rewardsAndShop: "Rewards, Achievements & Shop",
    achievements: "Achievements",
    milestoneAchievements: "Milestone Achievements",
    levelSystem: "Level System",

    // Games & Quizzes
    playGame: "Play Game",
    score: "Score",
    accuracy: "Accuracy",
    correct: "Correct",
    wrong: "Incorrect",
    nextQuestion: "Next Question",
    finishQuiz: "Finish Challenge",
    youEarned: "You Earned",
    playAgain: "Play Again",
    lessonLessons: "Course Lessons",
    backToCourses: "Back to Courses",
    startQuiz: "Start Quiz",

    // Leaderboard
    leaderboardTitle: "Leaderboard",
    rank: "Rank",
    student: "Student",
    leaderboardEmpty: "Leaderboard will appear once students complete quizzes!",

    // Search & Filter
    searchPlaceholder: "Search subjects, lessons, games...",
    allSubjects: "All Subjects",
    allGrades: "All Grades",
    allDifficulties: "All Difficulties",
    allStatus: "All Status",
    filterOffline: "Downloaded (Offline Ready)",

    // Certificates
    certificateOfCompletion: "Certificate of Completion",
    viewCertificate: "View Certificate",
    downloadPdf: "Download PDF Certificate",
    scanToVerify: "Scan QR to verify authenticity",
    copyVerifyLink: "Copy Verification Link",
    verifiedCertificate: "Official Certificate Verification",

    // Settings
    systemSettings: "System Settings",
    themeMode: "Display Theme",
    soundEffects: "Sound Effects",
    music: "Study Music (Ambient Synth)",
    language: "Language",
    storageUsage: "Offline Storage",
    clearOfflineData: "Clear Cached Lessons",
    audioSettings: "Audio Settings",

    // History
    learningAndGameHistory: "Learning & Game History",
    gamesPlayed: "Games Played",
    bestScore: "Best Score",
    averageScore: "Average Score",
    gameXpGained: "Game XP Gained",
    chronologicalTimeline: "Chronological Timeline",
    recentGamesPlayed: "Recent Games Played",
    learningJourneyStream: "Learning Journey Stream"
  },
  ta: {
    // Navigation & Common
    appName: "எஜுகுவெஸ்ட்",
    appTitle: "கிராமப்புற கல்விக்கான விளையாட்டு வழி கற்றல் தளம்",
    dashboard: "முகப்புப்பலகை",
    courses: "பாடங்கள்",
    leaderboard: "தரவரிசை",
    rewards: "பரிசுகள்",
    students: "மாணவர்கள்",
    teachers: "ஆசிரியர்கள்",
    gamification: "விளையாட்டுகள்",
    reports: "அறிக்கைகள்",
    logout: "வெளியேறு",
    profile: "சுயவிவரம்",
    settings: "அமைப்புகள்",
    notifications: "அறிவிப்புகள்",
    back: "பின்செல்ல",
    loading: "ஏற்றப்படுகிறது...",
    save: "சேமி",
    cancel: "ரத்து செய்",
    close: "மூடு",
    edit: "திருத்து",
    password: "கடவுச்சொல்",
    stats: "புள்ளிவிவரம்",
    start: "தொடங்கு",
    saveChanges: "மாற்றங்களைச் சேமி",

    // Status & Offline
    online: "இணையத்தில் உள்ளது",
    offlineMode: "ஆஃப்லைன் பயன்முறை (கற்கலாம்)",
    syncing: "ஒத்திசைக்கப்படுகிறது...",
    allSynced: "அனைத்து முன்னேற்றங்களும் சேமிக்கப்பட்டன!",
    pendingSync: "ஒத்திசைக்க வேண்டியவை",
    syncNow: "இப்போது ஒத்திசை",
    downloadForOffline: "ஆஃப்லைனில் பதிவிறக்கு",
    downloaded: "ஆஃப்லைனில் தயாராக உள்ளது",
    downloading: "பதிவிறக்குகிறது...",
    removeDownload: "பதிவிறக்கத்தை நீக்கு",
    cachedLessons: "சேமிக்கப்பட்ட பாடங்கள்",
    cachedDataNotice: "சேவையகம் தயாராகும் வரை சேமிக்கப்பட்ட ஆஃப்லைன் தரவு காட்டப்படுகிறது.",
    serverWakingDisabledHint: "சேவையகம் தொடங்குகிறது. சமர்ப்பிக்கும் முன் சிறிது காத்திருக்கவும்.",

    // Backend Wake-up & Readiness Banner
    backendStartingTitle: "சேவையகம் தொடங்கப்படுகிறது. தயவுசெய்து காத்திருக்கவும்...",
    backendWakingSub: "பின்னணி சேவை எழுப்பப்படுகிறது (முயற்சி {attempt}). அது தொடங்கும் வரை நீங்கள் சுதந்திரமாக உலாவலாம்.",
    backendDbConnecting: "சேவையகம் இயங்குகிறது. தரவுத்தளத்துடன் இணைகிறது...",
    backendAttemptLabel: "தரவுத்தள தயார்நிலை சரிபார்க்கப்படுகிறது (முயற்சி {attempt}).",
    backendUnavailableTitle: "சேவையகம் தற்காலிகமாக கிடைக்கவில்லை. மீண்டும் முயற்சிக்கவும்.",
    retryConnection: "மீண்டும் இணைக்க முயற்சி செய்",

    // Student Dashboard
    welcomeBack: "மீண்டும் வருக",
    keepLearning: "தொடர்ந்து கற்று XP புள்ளிகளைப் பெறுங்கள்!",
    totalXp: "மொத்த XP",
    currentLevel: "தற்போதைய நிலை",
    currentRank: "தற்போதைய தரம்",
    coins: "நாணயங்கள்",
    badges: "பதக்கங்கள்",
    levelProgress: "நிலை முன்னேற்றம்",
    quickStats: "சுருக்கமான புள்ளிவிவரம்",
    lessonsCompleted: "முடிக்கப்பட்ட பாடங்கள்",
    school: "பள்ளி",
    village: "கிராமம்",
    class: "வகுப்பு",
    myBadges: "எனது பதக்கங்கள்",
    continueLearning: "தொடர்ந்து கற்கவும்",
    viewAllCourses: "அனைத்து பாடங்களையும் காண்க",
    learningTimeline: "கற்றல் காலவரிசை",
    noBadgesYet: "பதக்கங்கள் எதுவும் இல்லை. வினாடி வினாக்களை முடித்து பதக்கம் வெல்லுங்கள்!",

    // Daily Streak & Missions
    dailyStreak: "தினசரி தொடர் கற்றல்",
    streakActive: "நாட்கள் தொடர் கற்றல்! தினமும் கற்று மகிழுங்கள்!",
    claimStreakBonus: "தொடர் போனஸ் பெறுக",
    claimBonus: "🎁 போனஸ் பெறு",
    claimed: "பெறப்பட்டது",
    dailyMissions: "இன்றைய இலக்குகள்",
    weeklyChallenges: "வாராந்திர சவால்கள்",
    claim: "பரிசைப் பெறு",
    completed: "முடிந்தது",
    inProgress: "நடைபெறுகிறது",
    resetsMidnight: "நள்ளிரவில் மாறும்",

    // Reward Shop, Avatars, Themes, Frames
    rewardShop: "பரிசுக் கடை",
    avatars: "அவதாரங்கள்",
    themes: "வண்ண தீம்கள்",
    frames: "சுயவிவர சட்டங்கள்",
    stickers: "ஸ்டிக்கர்கள்",
    allItems: "அனைத்து பொருட்கள்",
    buyFor: "நாணயங்கள் கொடுத்து திறக்க",
    equip: "பயன்படுத்து",
    equipped: "பயன்பாட்டில் உள்ளது",
    unlocked: "திறக்கப்பட்டது",
    availableCoins: "உள்ள நாணயங்கள்",
    rewardsAndShop: "பரிசுகள், சாதனைகள் மற்றும் கடை",
    achievements: "சாதனைகள்",
    milestoneAchievements: "மைல்கல் சாதனைகள்",
    levelSystem: "நிலை அமைப்பு",

    // Games & Quizzes
    playGame: "விளையாடத் தொடங்கு",
    score: "மதிப்பெண்",
    accuracy: "துல்லியம்",
    correct: "சரி",
    wrong: "தவறு",
    nextQuestion: "அடுத்த கேள்வி",
    finishQuiz: "முடிவுக்கு வரவும்",
    youEarned: "நீங்கள் வென்றது",
    playAgain: "மீண்டும் விளையாடு",
    lessonLessons: "பாடப் பாடங்கள்",
    backToCourses: "பாடங்களுக்குத் திரும்பு",
    startQuiz: "வினாடி வினா தொடங்கு",

    // Leaderboard
    leaderboardTitle: "தரவரிசை பட்டியல்",
    rank: "தரம்",
    student: "மாணவர்",
    leaderboardEmpty: "வினாடி வினாக்களை முடித்த பிறகு தரவரிசை காட்டப்படும்!",

    // Search & Filter
    searchPlaceholder: "பாடங்கள், விளையாட்டுகளைத் தேடுக...",
    allSubjects: "அனைத்துப் பாடங்கள்",
    allGrades: "அனைத்து வகுப்புகள்",
    allDifficulties: "அனைத்து நிலைகள்",
    allStatus: "அனைத்து நிலை",
    filterOffline: "பதிவிறக்கப்பட்டவை (ஆஃப்லைன்)",

    // Certificates
    certificateOfCompletion: "பாட நிறைவுச் சான்றிதழ்",
    viewCertificate: "சான்றிதழைக் காண்க",
    downloadPdf: "PDF சான்றிதழைப் பதிவிறக்கு",
    scanToVerify: "சரிபார்க்க QR ஸ்கேன் செய்க",
    copyVerifyLink: "சரிபார்ப்பு இணைப்பை நகலெடு",
    verifiedCertificate: "அதிகாரப்பூர்வ சான்றிதழ் சரிபார்ப்பு",

    // Settings
    systemSettings: "கணினி அமைப்புகள்",
    themeMode: "காட்சி தீம்",
    soundEffects: "ஒலி விளைவுகள்",
    music: "கற்றல் இசை (மெல்லிய சிந்த்)",
    language: "மொழி",
    storageUsage: "ஆஃப்லைன் சேமிப்பகம்",
    clearOfflineData: "சேமிக்கப்பட்ட பாடங்களை அழிக்க",
    audioSettings: "ஒலி அமைப்புகள்",

    // History
    learningAndGameHistory: "கற்றல் & விளையாட்டு வரலாறு",
    gamesPlayed: "விளையாடியவை",
    bestScore: "சிறந்த மதிப்பெண்",
    averageScore: "சராசரி மதிப்பெண்",
    gameXpGained: "விளையாட்டு XP பெற்றவை",
    chronologicalTimeline: "காலவரிசைப் பதிவு",
    recentGamesPlayed: "சமீபத்திய விளையாட்டுகள்",
    learningJourneyStream: "கற்றல் பயணப் பாதை"
  }
};

export const getLanguage = () => {
  return localStorage.getItem('eduquest_lang') || 'en';
};

export const setLanguage = (lang) => {
  localStorage.setItem('eduquest_lang', lang);
  window.dispatchEvent(new Event('languagechange'));
  window.dispatchEvent(new Event('storage'));
};

export const t = (key) => {
  const lang = getLanguage();
  return translations[lang]?.[key] || translations['en']?.[key] || key;
};

// React Hook for reactive translation updates across components
export const useTranslation = () => {
  const [lang, setLangState] = useState(getLanguage);

  useEffect(() => {
    const handleLanguageChange = () => {
      setLangState(getLanguage());
    };

    window.addEventListener('languagechange', handleLanguageChange);
    window.addEventListener('storage', handleLanguageChange);

    return () => {
      window.removeEventListener('languagechange', handleLanguageChange);
      window.removeEventListener('storage', handleLanguageChange);
    };
  }, []);

  const translate = (key) => {
    return translations[lang]?.[key] || translations['en']?.[key] || key;
  };

  const changeLanguage = (newLang) => {
    setLanguage(newLang);
    setLangState(newLang);
  };

  return {
    t: translate,
    lang,
    setLanguage: changeLanguage
  };
};

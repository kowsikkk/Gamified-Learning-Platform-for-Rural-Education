// Lightweight Offline Vidyabot Retrieval Engine (TF-IDF + Cosine Similarity + Keyword Matching)
// Supports English and Tamil Unicode tokens over downloaded IndexedDB lesson bundles & stories.
// Always transparently labels responses as Offline Local Retrieval (never pretends to be Gemini).

const STOP_WORDS = new Set([
  'the', 'is', 'a', 'an', 'of', 'in', 'to', 'for', 'on', 'with', 'at', 'by', 'from',
  'what', 'why', 'how', 'when', 'where', 'this', 'that', 'it', 'and', 'or', 'are', 'was',
  'be', 'can', 'do', 'does', 'tell', 'me', 'about', 'explain'
]);

const tokenize = (text) => {
  if (!text) return [];
  const matches = String(text).toLowerCase().match(/[\p{L}\p{M}\p{N}]+/gu) || [];
  return matches.filter((t) => t.length > 1 && !STOP_WORDS.has(t));
};

const toTermFreq = (tokens) => {
  const tf = new Map();
  tokens.forEach((tok) => tf.set(tok, (tf.get(tok) || 0) + 1));
  return tf;
};

const cosineSimilarity = (vecA, vecB) => {
  let dot = 0;
  let normA = 0;
  let normB = 0;
  vecA.forEach((val, key) => {
    normA += val * val;
    if (vecB.has(key)) dot += val * vecB.get(key);
  });
  vecB.forEach((val) => { normB += val * val; });
  if (normA === 0 || normB === 0) return 0;
  return dot / (Math.sqrt(normA) * Math.sqrt(normB));
};

const buildPassagesFromBundle = (bundle) => {
  const passages = [];
  if (!bundle) return passages;

  const lesson = bundle.lesson || bundle;
  if (lesson?.description) {
    lesson.description
      .split(/(?<=[.!?।])\s+/)
      .filter((s) => s && s.trim().length > 8)
      .forEach((sentence) => {
        passages.push({ source: 'Downloaded Lesson Content', snippet: sentence.trim() });
      });
  }
  if (Array.isArray(bundle.offlineExplanations)) {
    bundle.offlineExplanations.forEach((exp) => {
      if (exp && exp.trim().length > 5) {
        passages.push({ source: 'Offline Study Note', snippet: exp.trim() });
      }
    });
  }
  if (Array.isArray(bundle.quizzes)) {
    bundle.quizzes.forEach((q) => {
      if (q?.question) {
        passages.push({
          source: 'Practice Concept',
          snippet: `${q.question}${q.correctAnswer ? ` — Key fact: ${q.correctAnswer}` : ''}`
        });
      }
    });
  }
  return passages;
};

export const answerDoubtOffline = (bundle, question, language = 'en') => {
  const isTamil = language === 'ta';
  const qTokens = tokenize(question);
  const passages = buildPassagesFromBundle(bundle);

  if (!bundle || passages.length === 0) {
    return {
      answer: isTamil
        ? 'இந்தப் பாடம் இன்னும் ஆஃப்லைனில் பதிவிறக்கப்படவில்லை. இணையம் இருக்கும்போது பாடத்தைப் பதிவிறக்கவும்.'
        : 'This lesson is not downloaded for offline access yet. Please connect to the internet to download it first.',
      relatedTips: [],
      provider: 'OfflineLocalRetrieval',
      fallbackUsed: false,
      contextGrounded: false,
      matchedPassages: []
    };
  }

  // Compute IDF across passages
  const df = new Map();
  const docTfs = passages.map((p) => {
    const tf = toTermFreq(tokenize(p.snippet));
    tf.forEach((_, term) => df.set(term, (df.get(term) || 0) + 1));
    return tf;
  });

  const N = passages.length;
  const toTfIdf = (tf) => {
    const vec = new Map();
    tf.forEach((count, term) => {
      const docFreq = df.get(term) || 0;
      const idf = Math.log((N + 1) / (docFreq + 1)) + 1;
      vec.set(term, count * idf);
    });
    return vec;
  };

  const qVec = toTfIdf(toTermFreq(qTokens));
  const scored = passages
    .map((p, idx) => ({
      source: p.source,
      snippet: p.snippet,
      similarity: cosineSimilarity(qVec, toTfIdf(docTfs[idx]))
    }))
    .sort((a, b) => b.similarity - a.similarity);

  const matches = scored.filter((s) => s.similarity >= 0.08).slice(0, 3);
  if (matches.length === 0) {
    const lessonTitle = bundle.lesson?.title || 'this lesson';
    return {
      answer: isTamil
        ? `இணையம் இல்லாத நிலையில் "${lessonTitle}" பதிவிறக்கப்பட்ட குறிப்புகளில் இந்தக் கேள்விக்குப் பொருத்தமான பதில் இல்லை. பாடக் கருத்துகளைப் பற்றிக் கேளுங்கள் அல்லது இணையம் வந்ததும் மீண்டும் முயற்சிக்கவும்.`
        : `Offline search could not find a close match in "${lessonTitle}". Try asking with keywords from the lesson title/notes, or reconnect for online AI tutoring.`,
      relatedTips: [],
      provider: 'OfflineLocalRetrieval',
      fallbackUsed: false,
      contextGrounded: false,
      matchedPassages: []
    };
  }

  const combined = matches.map((m) => `• ${m.snippet}`).join('\n');
  const header = isTamil
    ? '📴 ஆஃப்லைன் பாடத் தேடல் (இணையம் இல்லாமல் பதிவிறக்கப்பட்ட குறிப்புகளிலிருந்து):'
    : '📴 Offline Retrieval Answer (from your downloaded lesson notes — no internet required):';

  return {
    answer: `${header}\n\n${combined}`,
    relatedTips: [
      isTamil
        ? 'விரிவான விளக்கத்திற்கு இணையம் இணைந்ததும் ஆன்லைன் வித்யாபாட்டைப் பயன்படுத்தவும்.'
        : 'Reconnect to the internet anytime for full online generative AI explanations.'
    ],
    provider: 'OfflineLocalRetrieval',
    fallbackUsed: false,
    contextGrounded: true,
    embeddingProvider: 'LocalTFIDF-Cosine',
    matchedPassages: matches.map((m) => ({
      source: m.source,
      snippet: m.snippet,
      similarity: Math.round(m.similarity * 1000) / 1000
    }))
  };
};

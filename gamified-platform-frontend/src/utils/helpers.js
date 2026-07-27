export const getLevel = (xp) => {
  if (xp <= 100) return 1;
  if (xp <= 300) return 2;
  if (xp <= 600) return 3;
  if (xp <= 1000) return 4;
  return 5;
};

export const getLevelProgress = (xp) => {
  const thresholds = [0, 100, 300, 600, 1000];
  const level = getLevel(xp);
  if (level >= 5) return 100;
  const start = thresholds[level - 1];
  const end = thresholds[level];
  return Math.round(((xp - start) / (end - start)) * 100);
};

export const formatDate = (dateStr) =>
  dateStr ? new Date(dateStr).toLocaleDateString() : '-';

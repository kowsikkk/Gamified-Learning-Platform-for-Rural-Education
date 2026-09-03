import React from 'react';
import { useTranslation } from '../utils/i18n';
import './SearchAndFilterBar.css';

const SearchAndFilterBar = ({
  searchQuery,
  onSearchChange,
  selectedGrade,
  onGradeChange,
  selectedDifficulty,
  onDifficultyChange,
  selectedStatus,
  onStatusChange,
  showOfflineOnly,
  onOfflineOnlyChange,
  gradeOptions = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12],
  difficultyOptions = ['EASY', 'MEDIUM', 'HARD'],
  statusOptions = ['ALL', 'COMPLETED', 'PENDING']
}) => {
  const { t } = useTranslation();
  return (
    <div className="search-filter-card">
      <div className="search-input-wrap">
        <span className="search-icon">🔍</span>
        <input
          type="text"
          className="search-input"
          placeholder={t('searchPlaceholder')}
          value={searchQuery}
          onChange={(e) => onSearchChange(e.target.value)}
        />
        {searchQuery && (
          <button className="clear-search" onClick={() => onSearchChange('')}>✕</button>
        )}
      </div>

      <div className="filter-controls-row">
        {onGradeChange && (
          <select
            className="filter-select"
            value={selectedGrade}
            onChange={(e) => onGradeChange(e.target.value)}
          >
            <option value="">{t('allGrades')}</option>
            {gradeOptions.map(g => (
              <option key={g} value={g}>Class {g}</option>
            ))}
          </select>
        )}

        {onDifficultyChange && (
          <select
            className="filter-select"
            value={selectedDifficulty}
            onChange={(e) => onDifficultyChange(e.target.value)}
          >
            <option value="">{t('allDifficulties')}</option>
            {difficultyOptions.map(d => (
              <option key={d} value={d}>{d}</option>
            ))}
          </select>
        )}

        {onStatusChange && (
          <select
            className="filter-select"
            value={selectedStatus}
            onChange={(e) => onStatusChange(e.target.value)}
          >
            <option value="ALL">{t('allStatus')}</option>
            <option value="COMPLETED">Completed</option>
            <option value="PENDING">Pending</option>
          </select>
        )}

        {onOfflineOnlyChange && (
          <label className="offline-checkbox-label">
            <input
              type="checkbox"
              checked={showOfflineOnly}
              onChange={(e) => onOfflineOnlyChange(e.target.checked)}
            />
            <span>📥 {t('filterOffline')}</span>
          </label>
        )}
      </div>
    </div>
  );
};

export default SearchAndFilterBar;

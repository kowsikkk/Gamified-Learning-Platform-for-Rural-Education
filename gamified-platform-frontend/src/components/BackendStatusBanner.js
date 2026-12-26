import React from 'react';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import { READINESS_STATUS } from '../utils/backendReadiness';
import { useTranslation } from '../utils/i18n';
import './BackendStatusBanner.css';

const BackendStatusBanner = () => {
  const { status, attempt, retryConnection } = useBackendReadiness();
  const { t } = useTranslation();

  if (
    status === READINESS_STATUS.READY ||
    status === READINESS_STATUS.IDLE ||
    status === READINESS_STATUS.OFFLINE
  ) {
    return null;
  }

  const isUnavailable = status === READINESS_STATUS.UNAVAILABLE;
  const isDbInit = status === READINESS_STATUS.DATABASE_INITIALIZING;
  const attemptNumber = Math.max(1, attempt || 1);

  const subMessage = t('backendWakingSub').replace('{attempt}', String(attemptNumber));

  return (
    <div
      className={`backend-status-banner ${
        isUnavailable
          ? 'bsb-unavailable'
          : isDbInit
            ? 'bsb-db-init'
            : 'bsb-waking'
      }`}
      role={isUnavailable ? 'alert' : 'status'}
      aria-live={isUnavailable ? 'assertive' : 'polite'}
    >
      <div className="bsb-inner">
        <div className="bsb-lead">
          {!isUnavailable ? (
            <span className="bsb-spinner" aria-hidden="true" />
          ) : (
            <span className="bsb-icon" aria-hidden="true">⚠️</span>
          )}

          <div className="bsb-text">
            {isUnavailable ? (
              <strong className="bsb-title">{t('backendUnavailableTitle')}</strong>
            ) : isDbInit ? (
              <>
                <strong className="bsb-title">{t('backendDbConnecting')}</strong>
                <span className="bsb-sub">
                  {t('backendAttemptLabel').replace('{attempt}', String(attemptNumber))}
                </span>
              </>
            ) : (
              <>
                <strong className="bsb-title">{t('backendStartingTitle')}</strong>
                <span className="bsb-sub">{subMessage}</span>
              </>
            )}
          </div>
        </div>

        {isUnavailable && (
          <button
            type="button"
            className="bsb-retry-btn"
            onClick={() => retryConnection()}
          >
            {t('retryConnection')}
          </button>
        )}
      </div>
    </div>
  );
};

export default BackendStatusBanner;

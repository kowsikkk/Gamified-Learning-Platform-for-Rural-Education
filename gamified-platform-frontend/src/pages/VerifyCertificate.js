import React, { useState, useEffect, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { verifyCertificate } from '../services/analyticsService';
import { useBackendReadiness } from '../context/BackendReadinessContext';
import { useTranslation } from '../utils/i18n';
import { getFriendlyErrorMessage } from '../utils/errorMessages';
import './Auth.css';

const VerifyCertificate = () => {
  const { t } = useTranslation();
  const { isReady, isOnline, isBackendBusy } = useBackendReadiness();
  const { certificateId } = useParams();
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(Boolean(certificateId));
  const [searchCode, setSearchCode] = useState(certificateId || '');
  const [verifyError, setVerifyError] = useState('');

  const doVerify = useCallback(async (code) => {
    const trimmed = (code || '').trim();
    if (!trimmed) return;
    setLoading(true);
    setVerifyError('');
    try {
      const res = await verifyCertificate(trimmed);
      setResult(res.data.data);
    } catch (e) {
      if (e?.classified?.isBackendUnavailable) {
        setVerifyError(getFriendlyErrorMessage(e, 'Server is currently unavailable. Please try again shortly.'));
      } else {
        setResult({ valid: false, message: getFriendlyErrorMessage(e, 'Invalid or unverified certificate code.') });
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (certificateId && isReady && isOnline) {
      doVerify(certificateId);
    } else if (!certificateId) {
      setLoading(false);
    }
  }, [certificateId, isReady, isOnline, doVerify]);

  const submitDisabled = loading || !isOnline || isBackendBusy;

  return (
    <div className="auth-page">
      <div className="card verify-cert-card" style={{ maxWidth: 540, width: '100%', padding: '28px 24px', textAlign: 'center' }}>
        <div style={{ fontSize: '3rem', marginBottom: 12 }}>🏛️</div>
        <h2 style={{ marginBottom: 6 }}>Official Certificate Verification</h2>
        <p style={{ color: 'var(--text-secondary)', fontSize: '0.88rem', marginBottom: 24 }}>
          Gamified Learning Platform for Rural Education
        </p>

        <form className="verify-cert-form" onSubmit={(e) => { e.preventDefault(); if (!submitDisabled) doVerify(searchCode); }}>
          <input
            type="text"
            placeholder="Enter Certificate Number or QR Code..."
            value={searchCode}
            onChange={(e) => setSearchCode(e.target.value)}
            className="verify-cert-input"
          />
          <button className="btn btn-primary" type="submit" disabled={submitDisabled}>
            {loading ? t('loading') : 'Verify'}
          </button>
        </form>
        {isBackendBusy && (
          <p className="auth-helper-note" style={{ marginBottom: 16 }}>{t('serverWakingDisabledHint')}</p>
        )}
        {verifyError && (
          <div className="alert alert-error" role="alert">{verifyError}</div>
        )}

        {loading && !isBackendBusy ? (
          <div style={{ color: 'var(--text-secondary)', padding: 20 }}>Verifying certificate with secure server...</div>
        ) : result ? (
          result.valid ? (
            <div style={{
              background: 'rgba(16, 185, 129, 0.1)', border: '1px solid #10b981',
              borderRadius: 10, padding: 20, textAlign: 'left'
            }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 14 }}>
                <span style={{ fontSize: '1.8rem', color: '#10b981' }}>✅</span>
                <div>
                  <h4 style={{ margin: 0, color: '#10b981' }}>AUTHENTIC &amp; VERIFIED</h4>
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>Certificate officially recognized</span>
                </div>
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: '0.88rem' }}>
                <div><strong>Student:</strong> {result.studentName}</div>
                <div><strong>Subject/Course:</strong> {result.courseTitle}</div>
                <div><strong>Instructor:</strong> {result.teacherName}</div>
                <div><strong>Academic Score:</strong> {result.scorePercentage}%</div>
                <div><strong>Certificate No:</strong> {result.certificateNumber}</div>
                <div><strong>Date Issued:</strong> {result.issueDate}</div>
              </div>
            </div>
          ) : (
            <div style={{
              background: 'rgba(239, 68, 68, 0.1)', border: '1px solid #ef4444',
              borderRadius: 10, padding: 20
            }}>
              <span style={{ fontSize: '2rem' }}>❌</span>
              <h4 style={{ color: '#ef4444', marginTop: 8, marginBottom: 4 }}>Certificate Not Found</h4>
              <p style={{ fontSize: '0.85rem', color: 'var(--text-secondary)', margin: 0 }}>
                {result.message || 'The specified verification code does not correspond to an authentic issued certificate.'}
              </p>
            </div>
          )
        ) : null}

        <div style={{ marginTop: 24, fontSize: '0.85rem' }}>
          <Link to="/login" style={{ color: 'var(--accent)', textDecoration: 'none' }}>← Back to EduQuest Platform</Link>
        </div>
      </div>
    </div>
  );
};

export default VerifyCertificate;

import React, { useState } from 'react';
import { downloadCertificatePdf } from '../services/studentService';
import { useTranslation } from '../utils/i18n';
import './CertificateModal.css';

const CertificateModal = ({ certificate, isOpen, onClose }) => {
  const { t } = useTranslation();
  const [downloading, setDownloading] = useState(false);
  const [qrFailed, setQrFailed] = useState(false);

  if (!isOpen || !certificate) return null;

  const verifyCode = certificate.verificationCode || certificate.certificateNumber;
  const verifyUrl = `${window.location.origin}/verify-certificate/${verifyCode}`;
  const baseUrl = process.env.REACT_APP_API_BASE_URL || '';
  const qrSrc = `${baseUrl}/api/public/verify-certificate/${encodeURIComponent(verifyCode)}/qr`;

  const handleDownload = async () => {
    try {
      setDownloading(true);
      const courseId = certificate.course?.courseId || certificate.courseId || 1;
      const res = await downloadCertificatePdf(courseId);

      const blob = new Blob([res.data], { type: 'application/pdf' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', `Certificate-${certificate.certificateNumber || 'Course'}.pdf`);
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to download certificate PDF. Please ensure all course lessons are completed.');
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="cert-overlay" onClick={onClose}>
      <div className="cert-modal" onClick={e => e.stopPropagation()} role="dialog" aria-modal="true" aria-label={t('certificateOfCompletion')}>
        <div className="cert-top-bar">
          <h3>📜 {t('certificateOfCompletion')}</h3>
          <button className="cert-close-btn" onClick={onClose} aria-label="Close">✕</button>
        </div>

        <div className="cert-frame">
          <div className="cert-inner-border">
            <div className="cert-org">GAMIFIED LEARNING PLATFORM FOR RURAL EDUCATION</div>
            <h1 className="cert-headline">CERTIFICATE OF ACHIEVEMENT</h1>
            <p className="cert-presented">This is proudly presented to</p>
            <div className="cert-student-name">{certificate.studentName || certificate.student?.name}</div>
            <p className="cert-text">
              for successfully completing the coursework, quizzes, and educational game challenges in
            </p>
            <div className="cert-course-name">{certificate.courseTitle || certificate.course?.title}</div>
            <div className="cert-score-badge">
              Mastery Score: {certificate.scorePercentage}%
            </div>

            <div className="cert-footer-row">
              <div className="cert-meta-col">
                <div><strong>Issue Date:</strong> {certificate.issueDate || new Date().toLocaleDateString()}</div>
                <div><strong>Certificate ID:</strong> {certificate.certificateNumber}</div>
                <div style={{ fontSize: '0.75rem', color: '#64748b' }}>Verification: {certificate.verificationCode}</div>
              </div>

              <div className="cert-qr-col">
                <div className="cert-qr-box" style={{ background: '#ffffff', padding: 4 }}>
                  {!qrFailed ? (
                    <img
                      src={qrSrc}
                      alt={`QR code to verify certificate ${certificate.certificateNumber}`}
                      width={88}
                      height={88}
                      onError={() => setQrFailed(true)}
                      style={{ display: 'block', borderRadius: 4 }}
                    />
                  ) : (
                    <div style={{ fontSize: '0.68rem', color: '#334155', textAlign: 'center', padding: 6 }}>
                      QR unavailable offline.<br />Use code:<br /><strong>{verifyCode}</strong>
                    </div>
                  )}
                </div>
                <div style={{ fontSize: '0.7rem', color: '#64748b', marginTop: 4 }}>{t('scanToVerify')}</div>
              </div>

              <div className="cert-sign-col">
                <div className="cert-signature-line" />
                <div className="cert-teacher-name">{certificate.teacherName || 'Rural Education Board'}</div>
                <div style={{ fontSize: '0.75rem', color: '#64748b' }}>Course Instructor</div>
              </div>
            </div>
          </div>
        </div>

        <div className="cert-actions-bar">
          <button
            type="button"
            className="cert-download-btn"
            onClick={handleDownload}
            disabled={downloading}
          >
            📥 {downloading ? t('loading') : t('downloadPdf')}
          </button>
          <button
            type="button"
            className="cert-copy-link-btn"
            onClick={() => {
              navigator.clipboard?.writeText(verifyUrl);
              alert('Verification link copied to clipboard:\n' + verifyUrl);
            }}
          >
            🔗 Copy Verification Link
          </button>
        </div>
      </div>
    </div>
  );
};

export default CertificateModal;

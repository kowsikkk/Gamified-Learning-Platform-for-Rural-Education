import React, { useState, useEffect } from 'react';
import { useParams, Link } from 'react-router-dom';
import { verifyCertificate } from '../services/analyticsService';
import './Auth.css';

const VerifyCertificate = () => {
  const { certificateId } = useParams();
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [searchCode, setSearchCode] = useState(certificateId || '');

  const doVerify = async (code) => {
    if (!code) return;
    setLoading(true);
    try {
      const res = await verifyCertificate(code);
      setResult(res.data.data);
    } catch (e) {
      setResult({ valid: false, message: 'Invalid or unverified certificate code.' });
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (certificateId) {
      doVerify(certificateId);
    } else {
      setLoading(false);
    }
  }, [certificateId]);

  return (
    <div className="auth-container" style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 20 }}>
      <div className="card" style={{ maxWidth: 540, width: '100%', padding: 32, textAlign: 'center' }}>
        <div style={{ fontSize: '3rem', marginBottom: 12 }}>🏛️</div>
        <h2 style={{ marginBottom: 6 }}>Official Certificate Verification</h2>
        <p style={{ color: 'var(--text-secondary)', fontSize: '0.88rem', marginBottom: 24 }}>
          Gamified Learning Platform for Rural Education
        </p>

        <form onSubmit={(e) => { e.preventDefault(); doVerify(searchCode); }} style={{ display: 'flex', gap: 8, marginBottom: 24 }}>
          <input
            type="text"
            placeholder="Enter Certificate Number or QR Code..."
            value={searchCode}
            onChange={(e) => setSearchCode(e.target.value)}
            style={{
              flex: 1, padding: '10px 14px', borderRadius: 8,
              background: 'var(--bg-surface)', border: '1px solid var(--border)',
              color: 'var(--text-primary)', outline: 'none'
            }}
          />
          <button className="btn btn-primary" type="submit">Verify</button>
        </form>

        {loading ? (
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

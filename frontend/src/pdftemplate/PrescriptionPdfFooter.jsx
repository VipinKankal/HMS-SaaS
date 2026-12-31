import QRCode from 'qrcode';
import React, { useState, useEffect } from 'react';

import {
  localizePrescriptionFollowUp,
  normalizePrescriptionLanguage,
} from './prescriptionLocalization';

const PdfFooter = ({
  hospital = {},
  pageNumber = 1,
  totalPages = 1,
  signatory,
  followUpLabel,
  followUpDate,
  nextVisitDate,
  followUpTime,
  nextVisitTime,
  advice = [],
  pdfUrl,
  language,
}) => {
  const [qrCodeUrl, setQrCodeUrl] = useState('');
  const [qrError, setQrError] = useState(false);

  useEffect(() => {
    let active = true;
    let targetUrl;
    try {
      targetUrl = new URL(pdfUrl || '/pdf-template', window.location.origin);
    } catch {
      setQrError(true);
      return undefined;
    }

    if (!['http:', 'https:'].includes(targetUrl.protocol)) {
      setQrError(true);
      return undefined;
    }

    QRCode.toDataURL(targetUrl.href, {
      width: 150,
      margin: 1,
      color: { dark: '#0f172a', light: '#ffffff' },
    })
      .then((url) => {
        if (active) {
          setQrCodeUrl(url);
          setQrError(false);
        }
      })
      .catch(() => {
        if (active) setQrError(true);
      });

    return () => {
      active = false;
    };
  }, [pdfUrl]);

  return (
    <footer className="pdf-footer">
      {/* Upper Footer Row: QR on Left (as marked) + Authorized Signatory on Right */}
      <div className="pdf-footer-top-row">
        <div className="pdf-qr-spotlight">
          {qrCodeUrl && (
            <div className="pdf-footer-qr">
              <img src={qrCodeUrl} alt="QR code to open this patient PDF" />
              <span>Scan for Patient UHID</span>
            </div>
          )}
          {qrError && <span role="alert">PDF QR unavailable</span>}
        </div>

        {(() => {
          const normalizedLanguage = normalizePrescriptionLanguage(language);
          const followUp = localizePrescriptionFollowUp({
            followUpDate,
            nextVisitDate,
            followUpTime,
            nextVisitTime,
            followUpLabel,
          }, normalizedLanguage);
          const hasFollowUp = Boolean(followUp.text);
          return (hasFollowUp || advice.length > 0) && (
          <div className="pdf-footer-clinical-notes">
            {hasFollowUp && (
              <p className="pdf-footer-follow-up" style={{ color: '#b91c1c' }}>
                <strong>{followUp.label} :</strong> {followUp.text}
              </p>
            )}
            {advice.length > 0 && (
              <div className="pdf-footer-advice" style={{ color: '#161617' }}>
                <strong style={{ color: '#161617' }}>Care advice :</strong>
                <ul style={{ color: '#161617' }}>
                  {advice.map((item, index) => (
                    <li key={`${index}-${item}`} style={{ color: '#161617' }}>{item}</li>
                  ))}
                </ul>
              </div>
            )}
          </div>
          );
        })()}

        <div className="pdf-signature-box">
          <div className="pdf-signature-line" />
          <strong style={{ fontSize: '0.6rem', padding: '0.2rem 0.2rem',fontFamily: 'revert-layer' }}>
            {signatory || 'Dr. Aarav Kulkarni (MD Medicine)'}
          </strong>
          <span style={{ fontSize: '0.6rem' }} >Authorized Signatory</span>
        </div>
      </div>

      <div className="pdf-footer-divider" />

      {/* Compact OPD and facility details */}
      <div className="pdf-footer-bottom-grid">
        <div className="pdf-footer-hours">
          <p className="pdf-footer-col-title">OPD & Facility Hours</p>
          <p>
            <strong>OPD:</strong> {hospital.openingTime || '09:00 AM'} –{' '}
            {hospital.closingTime || '09:00 PM'}
          </p>
          <p>
            <strong>Weekly Off:</strong> {hospital.weeklyOff || 'Sunday'}
          </p>
          <p>
            <strong>Emergency:</strong> {hospital.emergencyAvailability || '24x7'}
          </p>
          {hospital.registrationNumber && (
            <p>
              <strong>Reg. No:</strong> {hospital.registrationNumber}
            </p>
          )}
        </div>
        
      </div>

      <div className="pdf-footer-meta-bar">
        <span>Generated via Hospital Management System</span>
        <span className="pdf-page-number">
          Page {pageNumber} of {totalPages}
        </span>
      </div>
    </footer>
  );
};

export default PdfFooter;
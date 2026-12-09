import QRCode from 'qrcode';
import React, { useState, useEffect } from 'react';

const PdfFooter = ({
  hospital = {},
  pageNumber = 1,
  totalPages = 1,
  signatory,
  followUpLabel,
  advice = [],
  pdfUrl,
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

        {(followUpLabel || advice.length > 0) && (
          <div className="pdf-footer-clinical-notes">
            {followUpLabel && (
              <p className="pdf-footer-follow-up">{followUpLabel}</p>
            )}
            {advice.length > 0 && (
              <ul className="pdf-footer-advice">
                {advice.map((item, index) => (
                  <li key={`${index}-${item}`}>{item}</li>
                ))}
              </ul>
            )}
          </div>
        )}

        <div className="pdf-signature-box">
          <div className="pdf-signature-line" />
          <strong>{signatory || 'Dr. Aarav Kulkarni (MD Medicine)'}</strong>
          <span>Authorized Signatory</span>
          <p className="pdf-disclaimer">
            Computer-generated clinical document. Valid with authorized signature/stamp.
          </p>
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
import QRCode from 'qrcode';
import React, { useState, useEffect } from 'react';

const PatientProfileFooter = ({
  hospital = {},
  pageNumber = 1,
  totalPages = 1,
  signatory,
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
          <div className="pdf-footer-qr">
            <div className="pdf-footer-qr-code-slot">
              {qrCodeUrl ? (
                <img src={qrCodeUrl} alt="QR code to open this patient PDF" />
              ) : (
                qrError && <span role="alert">PDF QR unavailable</span>
              )}
            </div>
            <span>Scan for Patient UHID</span>
          </div>
        </div>

        <div className="pdf-signature-box">
          <div className="pdf-signature-line" />
          <span>Authorized Signatory</span>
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

export default PatientProfileFooter;

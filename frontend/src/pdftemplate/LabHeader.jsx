import QRCode from 'qrcode';
import React, { useState, useEffect } from 'react';

const LabHeader = ({ hospital = {}, doctor = {}, patient = {}, sampleInfo = {}, pdfUrl }) => {
  const barcodeCode = sampleInfo.regNo || sampleInfo.labId || patient.uhid || '1003';
  const [qrCodeUrl, setQrCodeUrl] = useState('');

  useEffect(() => {
    let active = true;
    const targetUrl = new URL(pdfUrl || '/lab-report-pdf', window.location.origin);

    QRCode.toDataURL(targetUrl.href, {
      width: 140,
      margin: 1,
      color: { dark: '#0f172a', light: '#ffffff' },
    })
      .then((url) => {
        if (active) setQrCodeUrl(url);
      })
      .catch((error) => {
        console.error('Unable to generate lab report QR code.', error);
      });

    return () => {
      active = false;
    };
  }, [pdfUrl]);

  return (
    <header className="a4sd-header">
      {hospital.registrationNumber && (
        <div className="a4sd-top-reg">Regd. No.: {hospital.registrationNumber}</div>
      )}

      <div className="a4sd-letterhead-banner">
        <div className="a4sd-banner-left">
          {hospital.logo ? (
            <img
              className="a4sd-banner-logo"
              src={hospital.logo}
              alt={`${hospital.name || 'Lab'} logo`}
            />
          ) : (
            <svg
              className="a4sd-banner-microscope"
              viewBox="0 0 64 64"
              width="52"
              height="52"
              aria-hidden="true"
            >
              <g
                fill="none"
                stroke="#ffffff"
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth="4"
              >
                <path d="M24 9h15v6h-4v12l11 11a13 13 0 0 1-9 22H13v-6h23a7 7 0 0 0 5-12L28 30V15h-4z" />
                <path d="m34 17 10-8M21 39h14M14 60h34" />
              </g>
            </svg>
          )}

          <div className="a4sd-banner-titles">
            <h1 className="a4sd-banner-title">{hospital.name || 'Labsmart Software'}</h1>
            <div className="a4sd-banner-subtitle">{hospital.tagline || 'Sample Letterhead'}</div>
          </div>
        </div>

        <div className="a4sd-banner-right">
          {hospital.phone && (
            <div className="a4sd-contact-item">
              <span className="a4sd-contact-icon">📞</span>
              <span>{hospital.phone}</span>
            </div>
          )}
          {hospital.email && (
            <div className="a4sd-contact-item">
              <span className="a4sd-contact-icon">✉</span>
              <span>{hospital.email}</span>
            </div>
          )}
          {hospital.website && (
            <div className="a4sd-contact-item">
              <span className="a4sd-contact-icon">🌐</span>
              <span>{hospital.website}</span>
            </div>
          )}
        </div>
      </div>

      <div className="a4sd-patient-meta-grid">
        <div className="a4sd-patient-left">
          <div className="a4sd-meta-line a4sd-meta-line a4sd-tat-line">
            <span className="a4sd-meta-key">Name</span>
            <span className="a4sd-meta-colon">:</span>
            <span className="a4sd-meta-val">{patient.name || 'Patient'}</span>
          </div>
          <div className="a4sd-meta-line a4sd-meta-line a4sd-tat-line">
            <span className="a4sd-meta-key">Age / Sex</span>
            <span className="a4sd-meta-colon">:</span>
            <span className="a4sd-meta-val">{patient.ageGender || '98 YRS / F'}</span>
          </div>
          <div className="a4sd-meta-line">
            <span className="a4sd-meta-key">Referred by</span>
            <span className="a4sd-meta-colon">:</span>
            <span className="a4sd-meta-val">{doctor.name || 'Self'}</span>
          </div>
          <div className="a4sd-meta-line">
            <span className="a4sd-meta-key">Reg. no.</span>
            <span className="a4sd-meta-colon">:</span>
            <span className="a4sd-meta-val">{barcodeCode}</span>
          </div>
        </div>

        <div className="a4sd-patient-center">
          <div className="a4sd-tat-list">
            <div className="a4sd-meta-line a4sd-tat-line">
              <span className="a4sd-tat-key">Registered on</span>
              <span className="a4sd-meta-colon">:</span>
              <span className="a4sd-meta-val">
                {sampleInfo.registeredAt || '16/10/2024 05:28 PM'}
              </span>
            </div>
            <div className="a4sd-meta-line a4sd-tat-line">
              <span className="a4sd-tat-key">Collected on</span>
              <span className="a4sd-meta-colon">:</span>
              <span className="a4sd-meta-val">{sampleInfo.collectedAt || '16/10/2024'}</span>
            </div>
            <div className="a4sd-meta-line a4sd-tat-line">
              <span className="a4sd-tat-key">Received on</span>
              <span className="a4sd-meta-colon">:</span>
              <span className="a4sd-meta-val">{sampleInfo.receivedAt || '16/10/2024'}</span>
            </div>
            <div className="a4sd-meta-line a4sd-tat-line">
              <span className="a4sd-tat-key">Reported on</span>
              <span className="a4sd-meta-colon">:</span>
              <span className="a4sd-meta-val">
                {sampleInfo.reportedAt || '16/10/2024 05:31 PM'}
              </span>
            </div>
          </div>
        </div>

        <div className="a4sd-patient-right">
          <div className="a4sd-scan-label-Barcode">Barcode Code</div>
          <div className="a4sd-qr-frame">
          <div className="a4sd-barcode-wrap">
          <div className="a4sd-barcode-stripes" aria-hidden="true" />
          <span className="a4sd-barcode-num">{barcodeCode}</span>
        </div>
          </div>
        </div>
      </div>
    </header>
  );
};

export default LabHeader;

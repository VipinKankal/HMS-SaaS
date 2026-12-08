import QRCode from 'qrcode';
import React, { useState, useEffect } from 'react';

const LabFooter = ({
  hospital = {},
  sampleInfo = {},
  patient = {},
  pageNumber = 1,
  totalPages = 1,
  signatory,
  labInCharge,
  pdfUrl,
}) => {
  const [generatedQrCodeUrl, setGeneratedQrCodeUrl] = useState('');
  const [qrError, setQrError] = useState(false);
  const resolvedLabInCharge = labInCharge || sampleInfo.labTechnician || 'Mr. Sachin Sharma';
  const resolvedLabDegree = sampleInfo.labTechnicianDegree || 'DMLT, Lab Incharge';
  const resolvedPathologist = signatory || sampleInfo.pathologist || 'Dr. A. K. Asthana';
  const resolvedPathDegree = sampleInfo.pathologistDegree || 'MBBS, MD Pathologist';
  const qrCodeUrl = sampleInfo.qrCodeUrl || patient.qrCodeUrl || generatedQrCodeUrl;

  useEffect(() => {
    let active = true;

    if (sampleInfo.qrCodeUrl || patient.qrCodeUrl) {
      setGeneratedQrCodeUrl('');
      setQrError(false);
      return () => {
        active = false;
      };
    }

    let targetUrl;
    try {
      targetUrl = new URL(pdfUrl || '/lab-report-pdf', window.location.origin);
    } catch {
      if (active) setQrError(true);
      return () => {
        active = false;
      };
    }

    if (!['http:', 'https:'].includes(targetUrl.protocol)) {
      if (active) setQrError(true);
      return () => {
        active = false;
      };
    }

    QRCode.toDataURL(targetUrl.href, {
      width: 150,
      margin: 1,
      color: { dark: '#0f172a', light: '#ffffff' },
    })
      .then((url) => {
        if (active) {
          setGeneratedQrCodeUrl(url);
          setQrError(false);
        }
      })
      .catch(() => {
        if (active) setQrError(true);
      });

    return () => {
      active = false;
    };
  }, [pdfUrl, patient.qrCodeUrl, sampleInfo.qrCodeUrl]);

  return (
    <footer className="a4sd-footer">
      <div className="a4sd-end-of-report">--- End of report ---</div>

      <div className="a4sd-sig-row">
        <div className="a4sd-sig-left">
          <div className="a4sd-sig-handwriting a4sd-sig-sachin">
            Sachin
            <span className="a4sd-sig-watermark">SAMPLE</span>
          </div>
          <div className="a4sd-sig-name">{resolvedLabInCharge}</div>
          <div className="a4sd-sig-deg">{resolvedLabDegree}</div>
        </div>
        <div className="a4sd-barcode-wrap">
          {qrCodeUrl && (
            <div className="pdf-footer-qr-ld pdf-footer-qr">
              <img src={qrCodeUrl} alt="QR code to open this patient PDF" />
              <span>Scan for Patient UHID</span>
            </div>
          )}
          {qrError && <span role="alert">PDF QR unavailable</span>}
        </div>

        <div className="a4sd-sig-right">
          <div className="a4sd-sig-handwriting a4sd-sig-asthana">
            Ak Astha
            <span className="a4sd-sig-watermark">SAMPLE</span>
          </div>
          <div className="a4sd-sig-name">{resolvedPathologist}</div>
          <div className="a4sd-sig-deg">{resolvedPathDegree}</div>
        </div>
      </div>

      <div className="a4sd-footer-bottom-band">
        <div className="a4sd-medico-legal">NOT VALID FOR MEDICO LEGAL PURPOSE</div>
        <div className="a4sd-work-timings">
          Work timings: <strong>{hospital.workTimings || 'Monday to Sunday, 8 am to 8 pm'}</strong>
        </div>
        <p className="a4sd-footer-note">
          Please correlate clinically. Although the test results are checked thoroughly, in case of
          any unexpected test results which could be due to machine error or typing error or any
          other reason please contact the lab immediately for a free evaluation.
        </p>
      </div>
    </footer>
  );
};

export default LabFooter;

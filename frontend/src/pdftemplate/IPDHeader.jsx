import React from 'react';

const valueOrFallback = (value) => value || '—';

const IPDHeader = ({
  hospital = {},
  documentTitle,
  subBranch,
}) => (
  <header className="pdf-header">
    {/* Brand Row */}
    <div className="pdf-hospital-brand">
      {hospital.logo && (
        <div className="pdf-hospital-logo-wrap">
          <img
            className="pdf-hospital-logo"
            src={hospital.logo}
            alt={`${hospital.name || 'Hospital'} logo`}
          />
        </div>
      )}

      <div className="pdf-hospital-info">
        <div className="pdf-hospital-title-row">
          <h1 className="pdf-hospital-name">
            <span className="pdf-hospital-name-en">
              {valueOrFallback(hospital.name)}
            </span>
            {hospital.nameMr && (
              <span className="pdf-hospital-name-mr">{hospital.nameMr}</span>
            )}
          </h1>
          {hospital.registrationNumber && (
            <span className="pdf-reg-badge">
              Reg No: {hospital.registrationNumber}
            </span>
          )}
        </div>

        {hospital.tagline && (
          <p className="pdf-hospital-tagline">{hospital.tagline}</p>
        )}

        {hospital.address && (
          <p className="pdf-hospital-address">{hospital.address}</p>
        )}

        <div className="pdf-hospital-contact">
          {hospital.phone && (
            <span>
              <strong>Ph:</strong> {hospital.phone}
            </span>
          )}
          {hospital.emergencyNumber && (
            <span className="pdf-contact-emergency">
              <strong>Emergency:</strong> {hospital.emergencyNumber}
            </span>
          )}
          {hospital.email && (
            <span>
              <strong>Email:</strong> {hospital.email}
            </span>
          )}
          {hospital.website && (
            <span>
              <strong>Web:</strong> {hospital.website}
            </span>
          )}
        </div>
      </div>
    </div>

    {/* Document Title & Sub-branch Banner */}
    {(documentTitle || subBranch) && (
      <div className="pdf-title-banner">
        {documentTitle && (
          <h2 className="pdf-document-title">{documentTitle}</h2>
        )}
        {subBranch && (
          <span className="pdf-sub-branch">
            <strong>Branch:</strong> {subBranch}
          </span>
        )}
      </div>
    )}

  </header>
);

export default IPDHeader;
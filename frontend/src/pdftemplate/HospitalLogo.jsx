import React from 'react';

const getHospitalInitials = (name = 'Hospital') =>
  String(name || 'Hospital')
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => word.charAt(0))
    .join('')
    .toUpperCase() || 'H';

const HospitalLogo = ({ hospital = {} }) => {
  const [logoFailed, setLogoFailed] = React.useState(false);

  return (
    <div className="pdf-hospital-logo-wrap">
      {hospital.logo && !logoFailed ? (
        <img
          className="pdf-hospital-logo"
          src={hospital.logo}
          alt={`${hospital.name || 'Hospital'} logo`}
          onError={() => setLogoFailed(true)}
        />
      ) : (
        <span className="pdf-hospital-logo-fallback" aria-hidden="true">
          {getHospitalInitials(hospital.name)}
        </span>
      )}
    </div>
  );
};

export default HospitalLogo;

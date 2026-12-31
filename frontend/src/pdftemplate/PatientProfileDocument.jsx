import './patient-profile-document.css';

import React from 'react';

import PatientProfileFooter from './PatientProfileFooter';
import PatientProfileHeader from '../pdftemplate/PatientProfileHeader';

const defaultHospital = {
  name: 'Gajanan Hospital',
  nameMr: 'गजानन हॉस्पिटल',
  tagline: 'Multi-Speciality Healthcare & Critical Care Center',
  address: 'Building 12, MG Road, Chhatrapati Sambhajinagar, Maharashtra, 431001',
  phone: '+91 0240 000000',
  email: 'info@gajananhospital.com',
  website: 'https://www.gajananhospital.com',
  emergencyNumber: '+91 98220 00000',
  registrationNumber: 'MH-HOS-REG-000123',
  openingTime: '09:00 AM',
  closingTime: '09:00 PM',
  weeklyOff: 'Sunday (Emergency Open)',
  emergencyAvailability: '24 x 7 Available',
};

const PatientProfileDocument = ({
  hospital = defaultHospital,
  documentTitle = 'Patient Profile',
  subBranch = 'Main Branch — MG Road',
  signatory,
  pdfUrl = '/patient-profile',
  children,
}) => (
  <div className="patient-profile-document pdf-viewer-stage">
    <div className="pdf-pages-wrapper">
      <div className="pdf-document pdf-back-to-back a4sd-sheet" data-pdf-page={1}>
        <div className="pdf-top-accent" />

        <PatientProfileHeader
          hospital={hospital}
          documentTitle={documentTitle}
          subBranch={subBranch}
        />

        <main className="pdf-content">{children}</main>

        <PatientProfileFooter
          hospital={hospital}
          pageNumber={1}
          totalPages={1}
          signatory={signatory}
          pdfUrl={pdfUrl}
        />
      </div>
    </div>
  </div>
);

export default PatientProfileDocument;
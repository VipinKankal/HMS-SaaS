'use client';

import { useState, useEffect } from 'react';
import { ChevronLeft, ShieldCheck, Stethoscope, CalendarDays, ChevronRight } from 'lucide-react';

const visitsPerPage = 5;

const visits = [
  {
    id: 'visit-1',
    title: 'Follow-up · Fever & cold',
    date: '26 Apr 2025 · 10:30 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Follow up',
  },
  {
    id: 'visit-2',
    title: 'General check-up',
    date: '15 Apr 2025 · 09:15 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Report',
  },
  {
    id: 'visit-3',
    title: 'Medication review',
    date: '05 Apr 2025 · 11:00 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Follow up',
  },
  {
    id: 'visit-4',
    title: 'Blood pressure follow-up',
    date: '29 Mar 2025 · 10:15 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Follow up',
  },
  {
    id: 'visit-5',
    title: 'Diabetes care review',
    date: '15 Mar 2025 · 09:45 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Review',
  },
  {
    id: 'visit-6',
    title: 'Respiratory follow-up',
    date: '01 Mar 2025 · 10:30 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Follow up',
  },
  {
    id: 'visit-7',
    title: 'General health check',
    date: '18 Feb 2025 · 09:15 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Check-up',
  },
  {
    id: 'visit-8',
    title: 'Lab results review',
    date: '03 Feb 2025 · 11:30 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Report',
  },
  {
    id: 'visit-9',
    title: 'Medication follow-up',
    date: '20 Jan 2025 · 10:00 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Follow up',
  },
  {
    id: 'visit-10',
    title: 'Seasonal illness review',
    date: '06 Jan 2025 · 09:30 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Review',
  },
  {
    id: 'visit-11',
    title: 'Follow-up consultation',
    date: '21 Dec 2024 · 10:45 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Follow up',
  },
  {
    id: 'visit-12',
    title: 'Wellness check',
    date: '05 Dec 2024 · 09:00 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Check-up',
  },
  {
    id: 'visit-13',
    title: 'Blood pressure review',
    date: '18 Nov 2024 · 11:15 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Review',
  },
  {
    id: 'visit-14',
    title: 'Care plan review',
    date: '04 Nov 2024 · 10:00 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'Review',
  },
  {
    id: 'visit-15',
    title: 'Initial consultation',
    date: '19 Oct 2024 · 09:30 AM',
    clinician: 'Dr. Rahul Sharma',
    tag: 'New visit',
  },
];
export default function PatientProfile({ patient, onStartConsultation }) {
  const [currentPage, setCurrentPage] = useState(1);

  useEffect(() => {
    setCurrentPage(1);
  }, [patient]);

  if (!patient) {
    return <p className="portal-empty">No patient history is available yet.</p>;
  }

  const totalPages = Math.ceil(visits.length / visitsPerPage);
  const firstVisitIndex = (currentPage - 1) * visitsPerPage;
  const visibleVisits = visits.slice(firstVisitIndex, firstVisitIndex + visitsPerPage);
  const lastVisitIndex = Math.min(firstVisitIndex + visibleVisits.length, visits.length);

  return (
    <div className="history-page">
      <div className="patient-profile-heading">
        <p className="portal-kicker">YOUR PATIENTS / PATIENT HISTORY</p>
        <button className="portal-row-button-ph" onClick={onStartConsultation}>
          <Stethoscope size={14} /> Start consultation
        </button>
      </div>

      <div className="patient-profile-combined-card">
        <section className="patient-profile-identity" aria-label="Patient identity">
          <div className="patient-profile-identity-main">
            <span className="portal-patient-avatar">
              {(patient.name || 'Patient')
                .split(' ')
                .map((part) => part[0])
                .join('')}
            </span>
            <div className="patient-profile-name">
              <h3
                style={{
                  display: 'flex',
                  alignItems: 'flex-start',
                  justifyContent: 'flex-start',
                  gap: '6px',
                  margin: 0,
                  fontSize: '10px',
                }}
              >
                <>{patient.name || 'Patient'}</>
                <ShieldCheck size={10} style={{ color: '#197b74', flexShrink: 0, margin: 0 }} />
              </h3>
              <p style={{ fontSize: '10px', margin: 0 }}>
                {patient.id || '—'}
                <span> · </span>
                {patient.age ?? '—'} years
                <span> · </span>
                {patient.gender || '—'}
              </p>
            </div>
          </div>

          <ol className="patient-profile-timeline">
            {visibleVisits.map((visit) => (
              <li key={visit.id}>
                <div className="patient-profile-visit">
                  <span className="history-timeline-icon">
                    <CalendarDays size={17} />
                  </span>
                  <div className="patient-profile-visit-content">
                    <div className="patient-profile-visit-title">
                      <strong   style={{
                  display: 'flex',
                  alignItems: 'flex-start',
                  justifyContent: 'flex-start',
                  gap: '6px',
                  margin: 0,
                  fontSize: '10px',
                }}>{visit.title}</strong>
                      <span className="patient-profile-record-tag">{visit.tag}</span>
                    </div>
                    <span   style={{
                  display: 'flex',
                  alignItems: 'flex-start',
                  justifyContent: 'flex-start',
                  gap: '6px',
                  margin: 0,
                  fontSize: '10px',
                }}>{visit.date}</span>
                    <span   style={{
                  display: 'flex',
                  alignItems: 'flex-start',
                  justifyContent: 'flex-start',
                  gap: '6px',
                  margin: 0,
                  fontSize: '10px',
                }}>
                      {visit.clinician} <span>·</span> General Medicine
                    </span>
                  </div>
                </div>
              </li>
            ))}
          </ol>
          <nav className="patient-profile-pagination" aria-label="Visit history pagination">
            <span className="patient-profile-pagination-summary" aria-live="polite">
              Showing {firstVisitIndex + 1}–{lastVisitIndex} of {visits.length} visits
            </span>
            <div className="patient-profile-pagination-controls">
              <button
                className="patient-profile-page-button"
                type="button"
                disabled={currentPage === 1}
                onClick={() => setCurrentPage((page) => Math.max(1, page - 1))}
              >
                <ChevronLeft size={15} aria-hidden="true" />
                Previous
              </button>
              <span className="patient-profile-page-indicator" aria-current="page">
                Page {currentPage} of {totalPages}
              </span>
              <button
                className="patient-profile-page-button"
                type="button"
                disabled={currentPage === totalPages}
                onClick={() => setCurrentPage((page) => Math.min(totalPages, page + 1))}
              >
                Next
                <ChevronRight size={15} aria-hidden="true" />
              </button>
            </div>
          </nav>
        </section>

        <section
          className="patient-profile-card patient-profile-visits"
          aria-labelledby="patient-visits-title"
        >
          <div className="patient-profile-card-heading">
            <div>
              <p className="portal-kicker">Patient Files</p>
              <p>Documents for visit date: Dec 05, 2026</p>
            </div>
            <span className="patient-profile-count">{visits.length} visits</span>
          </div>
        </section>
        
      </div>
    </div>
  );
}

'use client'
import {
  Activity,
  ArrowUpRight,
  CalendarDays,
  FileText,
  ShieldCheck,
  Stethoscope,
} from 'lucide-react'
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
]
const documents = [
  {
    name: 'Prescription',
    date: '26 Apr 2025',
    size: '5 KB',
    report: {
      date: '26 Apr 2025',
      name: 'Prescription',
      department: 'General Medicine',
      result: 'Paracetamol 500 mg · Take as directed by your clinician',
      status: 'Completed',
    },
  },
  {
    name: 'Blood test results',
    date: '15 Apr 2025',
    size: '128 KB',
    report: {
      date: '15 Apr 2025',
      name: 'Complete Blood Count (CBC)',
      department: 'Pathology',
      result: 'WBC 7,800 /µL',
      status: 'Completed',
    },
  },
]
export default function PatientProfile({ patient, onStartConsultation, onViewDocument }) {
  return (
    <div className="history-page">
      <div className="patient-profile-heading">
        <div>
          <p className="portal-kicker">YOUR PATIENTS / PATIENT HISTORY</p>
          <h1>Patient history</h1>
          <p>A complete picture of your patient&apos;s care, all in one place.</p>
        </div>
        <button className="portal-primary-button" onClick={onStartConsultation}>
          <Stethoscope size={17} /> Start consultation
        </button>
      </div>

      <section className="patient-profile-identity" aria-label="Patient identity">
        <div className="patient-profile-identity-main">
          <span className="portal-patient-avatar">
            {patient.name
              .split(' ')
              .map((part) => part[0])
              .join('')}
          </span>
          <div className="patient-profile-name">
            <div className="history-name-row">
              <h2>{patient.name}</h2>
              <span className="patient-profile-status">
                <span aria-hidden="true">●</span> {patient.status}
              </span>
            </div>
            <p>
              {patient.id} <span>·</span> {patient.age} years <span>·</span> {patient.gender}
            </p>
          </div>
          <div className="history-record-label">
            <ShieldCheck size={16} /> Patient record
          </div>
        </div>
        <div className="patient-profile-meta">
          <span>
            <small>DEPARTMENT</small>
            <b>{patient.department}</b>
          </span>
          <span>
            <small>LAST VISIT</small>
            <b>{patient.lastVisit}</b>
          </span>
          <span>
            <small>CONTACT</small>
            <b>{patient.phone}</b>
          </span>
        </div>
      </section>

      <div className="history-overview" aria-label="Clinical overview">
        <div className="history-overview-item">
          <span className="history-overview-icon">
            <Activity size={18} />
          </span>
          <div>
            <small>LATEST VITALS</small>
            <strong>{patient.vitals}</strong>
          </div>
        </div>
        <div className="history-overview-item">
          <span className="history-overview-icon">
            <ShieldCheck size={18} />
          </span>
          <div>
            <small>ALLERGIES</small>
            <strong>{patient.allergy}</strong>
          </div>
        </div>
      </div>

      <div className="patient-profile-columns">
        <section
          className="patient-profile-card patient-profile-visits"
          aria-labelledby="patient-visits-title"
        >
          <div className="patient-profile-card-heading">
            <div>
              <p className="portal-kicker">CARE JOURNEY</p>
              <h2 id="patient-visits-title">Visit history</h2>
              <p>Previous appointments and clinical encounters</p>
            </div>
            <span className="patient-profile-count">{visits.length} visits</span>
          </div>
          <ol className="patient-profile-timeline">
            {visits.map((visit) => (
              <li key={visit.id}>
                <span className="history-timeline-icon">
                  <CalendarDays size={17} />
                </span>
                <div className="patient-profile-visit-content">
                  <div className="patient-profile-visit-title">
                    <h3>{visit.title}</h3>
                    <span className="patient-profile-record-tag">{visit.tag}</span>
                  </div>
                  <p className="patient-profile-visit-date">{visit.date}</p>
                  <p className="history-clinician">
                    {visit.clinician} <span>·</span> General Medicine
                  </p>
                </div>
              </li>
            ))}
          </ol>
        </section>

        <section
          className="patient-profile-card patient-profile-documents"
          aria-labelledby="patient-documents-title"
        >
          <div className="patient-profile-card-heading">
            <div>
              <p className="portal-kicker">PATIENT FILES</p>
              <h2 id="patient-documents-title">Documents</h2>
              <p>Files linked to patient visits</p>
            </div>
            <span className="patient-profile-count">{documents.length} files</span>
          </div>
          <div className="patient-profile-document-list">
            {documents.map((document) => (
              <button
                className="patient-profile-document"
                key={document.name}
                onClick={() => onViewDocument(document.report)}
                aria-label={`View ${document.name}`}
              >
                <span className="patient-profile-file-icon">
                  <FileText size={19} />
                </span>
                <span className="patient-profile-document-info">
                  <strong>{document.name}</strong>
                  <small>
                    {document.date} · PDF · {document.size}
                  </small>
                </span>
                <ArrowUpRight className="history-document-arrow" size={17} />
              </button>
            ))}
          </div>
        </section>
      </div>
    </div>
  )
}

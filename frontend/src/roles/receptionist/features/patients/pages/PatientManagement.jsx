import '../styles/PatientManagement.css';

import { useState, useEffect } from 'react';
import {
  Plus,
  Users,
  Search,
  FileText,
  UserPlus,
  ShieldCheck,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
} from 'lucide-react';

import { toUiPatient } from '../services/patientMappers';
import { fetchPatientProfile, fetchPatientDirectory } from '../services/patientApi';

const PAGE_SIZE = 10;
const MAX_VISIBLE_PAGES = 5;

function getVisiblePageNumbers(page, totalPages) {
  const firstPage = Math.max(
    0,
    Math.min(page - Math.floor(MAX_VISIBLE_PAGES / 2), totalPages - MAX_VISIBLE_PAGES),
  );
  const lastPage = Math.min(totalPages, firstPage + MAX_VISIBLE_PAGES);
  return Array.from({ length: lastPage - firstPage }, (_, index) => firstPage + index);
}

function masterName(masters, id) {
  return masters.find((master) => master.id === id)?.name || '—';
}

function PatientProfileDialog({ profile, loading, error, onClose }) {
  if (!loading && !error && !profile) return null;
  const patient = profile?.patient;
  const contacts = profile?.contacts ?? [];
  const identifiers = profile?.identifiers ?? [];
  return (
    <div className="patient-profile-backdrop">
      <section
        className="patient-profile-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="patient-profile-title"
      >
        <div className="patient-profile-heading">
          <div>
            <p>SECURE PATIENT RECORD</p>
            <h2 id="patient-profile-title">Patient profile</h2>
          </div>
          <button type="button" aria-label="Close patient profile" onClick={onClose}>×</button>
        </div>
        {loading && <p role="status">Loading patient profile…</p>}
        {error && <p className="patient-profile-error" role="alert">{error}</p>}
        {patient && (
          <>
            <div className="patient-profile-summary">
              <strong>{[patient.firstName, patient.middleName, patient.lastName].filter(Boolean).join(' ')}</strong>
              <span>{patient.uhid || 'Patient ID unavailable'}</span>
            </div>
            <dl className="patient-profile-details">
              <div><dt>Date of birth</dt><dd>{patient.dateOfBirth || '—'}</dd></div>
              <div><dt>Gender</dt><dd>{masterName(profile.genders, patient.genderId)}</dd></div>
              <div><dt>Blood group</dt><dd>{masterName(profile.bloodGroups, patient.bloodGroupId)}</dd></div>
              <div><dt>Marital status</dt><dd>{patient.maritalStatus || '—'}</dd></div>
              {contacts.map((contact) => (
                <div key={contact.id}>
                  <dt>{contact.contactType.replace(/_/g, ' ').toLowerCase()}</dt>
                  <dd>{contact.contactValue}</dd>
                </div>
              ))}
              {identifiers.map((identifier) => (
                <div key={identifier.id}>
                  <dt>{identifier.identifierType}</dt>
                  <dd>{identifier.identifierValue}</dd>
                </div>
              ))}
            </dl>
          </>
        )}
      </section>
    </div>
  );
}

export function PatientManagement({
  onNewPatient,
  onEmergencyRegistration,
  initialProfilePatientId = null,
  onProfileOpened = () => {},
  onProfileClosed = () => {},
}) {
  const [records, setRecords] = useState([]);
  const [totalRecords, setTotalRecords] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [selectedPatientId, setSelectedPatientId] = useState(initialProfilePatientId);
  const [profile, setProfile] = useState(null);
  const [profileLoading, setProfileLoading] = useState(false);
  const [profileError, setProfileError] = useState('');

  useEffect(() => {
    setSelectedPatientId(initialProfilePatientId);
    if (!initialProfilePatientId) {
      setProfile(null);
      setProfileError('');
      setProfileLoading(false);
    }
  }, [initialProfilePatientId]);

  useEffect(() => {
    if (!selectedPatientId) return undefined;
    let active = true;
    const controller = new AbortController();
    setProfile(null);
    setProfileError('');
    setProfileLoading(true);
    fetchPatientProfile(selectedPatientId, { signal: controller.signal })
      .then((result) => {
        if (active) setProfile(result);
      })
      .catch((failure) => {
        if (active) setProfileError(failure?.message || 'Patient profile could not be loaded.');
      })
      .finally(() => {
        if (active) setProfileLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [selectedPatientId]);

  function closeProfile() {
    setSelectedPatientId(null);
    setProfile(null);
    setProfileError('');
    onProfileClosed();
  }

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setLoading(true);
    setError('');
    const timer = setTimeout(() => {
      fetchPatientDirectory({
        query: query.trim(),
        page,
        size: PAGE_SIZE,
        signal: controller.signal,
      })
        .then((page) => {
          if (active) {
            setRecords((page?.content ?? []).map(toUiPatient));
            setTotalRecords(page?.totalElements ?? page?.content?.length ?? 0);
            setTotalPages(page?.totalPages ?? 1);
          }
        })
        .catch((failure) => {
          if (active) {
            setRecords([]);
            setTotalRecords(0);
            setTotalPages(0);
            setError(failure?.message || 'Patient directory load nahi hua.');
          }
        })
        .finally(() => {
          if (active) setLoading(false);
        });
    }, query.trim() ? 300 : 0);
    return () => {
      active = false;
      clearTimeout(timer);
      controller.abort();
    };
  }, [query, reloadKey, page]);

  const handleSearch = (value) => {
    setQuery(value);
    setPage(0);
  };
  const pageNumbers = getVisiblePageNumbers(page, totalPages);

  return (
    <div className="patients-page">
      <section className="welcome-row patient-welcome">
        <div>
          <div className="eyebrow">
            PATIENT MANAGEMENT <span className="live-dot" /> SECURE RECORDS
          </div>
          <h1>Patients</h1>
          <p className="welcome-sub">Manage patient records and registration workflows.</p>
        </div>
        <button className="primary-action" onClick={onNewPatient}>
          <Plus size={16} /> Register patient
        </button>
      </section>
      <div className="patient-summary-grid">
        <article className="patient-summary">
          <span className="patient-summary-icon">
            <Users size={17} />
          </span>
          <div>
            <span>Total records</span>
            <strong>{totalRecords.toString().padStart(2, '0')}</strong>
          </div>
        </article>
        <article className="patient-summary">
          <span className="patient-summary-icon">
            <UserPlus size={17} />
          </span>
          <div>
            <span>Loaded on this page</span>
            <strong>{records.length.toString().padStart(2, '0')}</strong>
          </div>
        </article>
        <article className="patient-summary">
          <span className="patient-summary-icon">
            <ShieldCheck size={17} />
          </span>
          <div>
            <span>Privacy status</span>
            <strong className="privacy-status">Protected</strong>
          </div>
        </article>
      </div>
      <section className="appointments-panel patient-records">
        <div className="panel-heading">
          <div>
            <div className="heading-title">
              <h2>Patient records</h2>
              <span className="today-pill">{records.length} records</span>
            </div>
            <p>Search and review registered patients.</p>
          </div>
          <div className="patient-actions">
            <button className="secondary-action" onClick={onEmergencyRegistration}>
              <AlertCircle size={15} /> Emergency registration
            </button>
            <button className="primary-action" onClick={onNewPatient}>
              <Plus size={15} /> New patient
            </button>
          </div>
        </div>
        <div className="table-controls patient-controls">
          <div className="record-count">
            <Users size={15} /> All patient records
          </div>
          <label className="search-box">
            <Search size={15} />
            <input
              aria-label="Search patient records"
              placeholder="Search by name, UHID or mobile..."
              value={query}
              onChange={(event) => handleSearch(event.target.value)}
            />
          </label>
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>PATIENT</th>
                <th>PATIENT ID</th>
                <th>LAST VISIT</th>
                <th>STATUS</th>
                <th>
                  <span className="sr-only">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {records.map((patient) => (
                <tr key={patient.id}>
                  <td>
                    <div className="patient-cell">
                      <div className={`patient-avatar ${patient.color}`}>{patient.initials}</div>
                      <div className="patient-name">
                        <strong>{patient.name}</strong>
                        <span>{patient.provider}</span>
                      </div>
                    </div>
                  </td>
                  <td className="visit-cell">{patient.id}</td>
                  <td className="provider-cell">
                    {patient.time ? `Today · ${patient.time}` : '—'}
                  </td>
                  <td>
                    <span
                      className={`status-pill ${patient.status.toLowerCase().replace(' ', '-')}`}
                    >
                      <i />
                      {patient.status}
                    </span>
                  </td>
                  <td>
                    <button
                      className="more-button"
                      aria-label={`View ${patient.name} profile`}
                      onClick={() => {
                        setSelectedPatientId(patient.backendId);
                        onProfileOpened(patient.backendId);
                      }}
                    >
                      <FileText size={16} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          {loading && (
            <div className="no-results">
              <Users size={22} />
              <strong>Loading patient directory…</strong>
              <span>Fetching registered patients from the hospital.</span>
            </div>
          )}
          {!loading && error && (
            <div className="no-results">
              <AlertCircle size={22} />
              <strong>Patient directory load nahi hua</strong>
              <span>{error}</span>
              <button className="text-action" onClick={() => setReloadKey((key) => key + 1)}>
                Retry
              </button>
            </div>
          )}
          {!loading && !error && records.length === 0 && (
            <div className="no-results">
              <Users size={22} />
              <strong>No patient records found</strong>
              <span>Try a different search.</span>
            </div>
          )}
        </div>
        {!loading && !error && totalPages > 1 && (
          <nav className="patient-pagination" aria-label="Patient records pagination">
            <span>
              Showing {page * PAGE_SIZE + 1}-{Math.min((page + 1) * PAGE_SIZE, totalRecords)} of{' '}
              {totalRecords}
            </span>
            <div className="patient-page-controls">
              <button
                type="button"
                aria-label="Previous page"
                disabled={page === 0}
                onClick={() => setPage((currentPage) => currentPage - 1)}
              >
                <ChevronLeft size={15} />
              </button>
              {pageNumbers.map((pageNumber) => (
                <button
                  type="button"
                  key={pageNumber}
                  aria-label={`Page ${pageNumber + 1}`}
                  aria-current={page === pageNumber ? 'page' : undefined}
                  onClick={() => setPage(pageNumber)}
                >
                  {pageNumber + 1}
                </button>
              ))}
              <button
                type="button"
                aria-label="Next page"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((currentPage) => currentPage + 1)}
              >
                <ChevronRight size={15} />
              </button>
            </div>
          </nav>
        )}
        <div className="patient-record-footer">
          <ShieldCheck size={14} /> Patient information is confidential and access is audited.
        </div>
      </section>
      <PatientProfileDialog
        profile={profile}
        loading={profileLoading}
        error={profileError}
        onClose={closeProfile}
      />
    </div>
  );
}

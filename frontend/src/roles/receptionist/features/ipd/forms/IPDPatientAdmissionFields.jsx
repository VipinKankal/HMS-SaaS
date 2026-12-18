import React, { useState, useEffect } from 'react';
import { Search, CheckCircle2 } from 'lucide-react';

import { fetchPatient, searchPatients, fetchAdmissions } from '../services/ipdApi';

function patientName(patient) {
  return [patient?.firstName, patient?.middleName, patient?.lastName]
    .filter((part) => typeof part === 'string' && part.trim())
    .join(' ') || patient?.patientName || '';
}

export default function IPDPatientAdmissionFields({
  sessionRole,
  initialAdmission = null,
  initialPatient = null,
  onSelectionChange = () => {},
}) {
  const [patientQuery, setPatientQuery] = useState(() =>
    initialPatient ? patientName(initialPatient) || initialPatient.uhid || '' : initialAdmission?.patientName || '',
  );
  const [patientResults, setPatientResults] = useState([]);
  const [selectedPatient, setSelectedPatient] = useState(initialPatient);
  const [admissions, setAdmissions] = useState(() => (initialAdmission ? [initialAdmission] : []));
  const [admissionId, setAdmissionId] = useState(initialAdmission?.id ?? '');
  const [searching, setSearching] = useState(false);
  const [error, setError] = useState('');
  const activeAdmission = admissions.find((admission) => admission.id === admissionId);

  useEffect(() => {
    const query = patientQuery.trim();
    if (selectedPatient || query.length < 2) {
      setPatientResults([]);
      setSearching(false);
      return undefined;
    }

    let active = true;
    setSearching(true);
    setError('');
    const timer = window.setTimeout(async () => {
      try {
        const results = await searchPatients(query, sessionRole);
        if (!active) return;
        setPatientResults(results);
        if (results.length === 0) setError('No matching patients were found.');
      } catch (requestError) {
        if (active) {
          setPatientResults([]);
          setError(requestError.message || 'Patient search failed.');
        }
      } finally {
        if (active) setSearching(false);
      }
    }, 250);

    return () => {
      active = false;
      window.clearTimeout(timer);
    };
  }, [patientQuery, selectedPatient, sessionRole]);

  async function handleSelectPatient(patient) {
    if (!patient?.id) {
      setError('The selected patient record does not include a patient ID.');
      return;
    }
    setError('');
    try {
      const verifiedPatient = await fetchPatient(patient.id, sessionRole);
      if (verifiedPatient?.id !== patient.id) {
        throw new Error('The patient profile could not be verified.');
      }
      const patientAdmissions = await fetchAdmissions(
        { patientId: verifiedPatient.id, status: 'ADMITTED' },
        sessionRole,
      );
      const autoAdmission = patientAdmissions.length === 1 ? patientAdmissions[0] : null;
      setSelectedPatient(verifiedPatient);
      setPatientResults([]);
      setPatientQuery(patientName(verifiedPatient) || verifiedPatient.uhid || '');
      setAdmissions(patientAdmissions);
      setAdmissionId(autoAdmission?.id ?? '');
      onSelectionChange({ patient: verifiedPatient, admission: autoAdmission });
    } catch (requestError) {
      setError(requestError.message || 'The selected patient could not be loaded.');
    }
  }

  function handleAdmissionChange(nextAdmissionId) {
    const nextAdmission = admissions.find((admission) => admission.id === nextAdmissionId) || null;
    setAdmissionId(nextAdmissionId);
    onSelectionChange({ patient: selectedPatient, admission: nextAdmission });
  }

  return (
    <section className="ipd-discharge-from" aria-label="Admission details">
      <div className="ipd-discharge-from-header">
        <h4>Admission Details</h4>
      </div>
      <div className="ipd-discharge-field">
        <label htmlFor="ipd-active-admission-patient-search">Search patient</label>
        <div className="ipd-patient-search">
          <Search size={15} className="ipd-patient-search-icon" />
          <input
            id="ipd-active-admission-patient-search"
            placeholder="Patient name, UHID, or mobile"
            value={patientQuery}
            autoComplete="off"
            onChange={(event) => {
              const query = event.target.value;
              setPatientQuery(query);
              setSelectedPatient(null);
              setPatientResults([]);
              setAdmissions([]);
              setAdmissionId('');
              setError('');
              onSelectionChange({ patient: null, admission: null });
            }}
          />
          {searching && <span className="ipd-patient-searching">Searching…</span>}
          {patientResults.length > 0 && (
            <div className="ipd-patient-dropdown" role="listbox">
              {patientResults.map((patient) => (
                <button
                  type="button"
                  role="option"
                  key={patient.id}
                  onClick={() => handleSelectPatient(patient)}
                >
                  <span>
                    <strong>{patientName(patient) || 'Patient'}</strong>
                    <small>{patient.uhid || patient.id}</small>
                  </span>
                  <CheckCircle2 size={16} />
                </button>
              ))}
            </div>
          )}
        </div>
      </div>
      <div className="ipd-form-grid-2">
        <div className="ipd-form-group ipd-patient-verified">
          <label htmlFor="ipd-active-admission-patient-name">Patient Name (Auto-filled)</label>
          <div className="ipd-patient-name">
            <input
              id="ipd-active-admission-patient-name"
              value={selectedPatient ? patientName(selectedPatient) || selectedPatient.uhid : ''}
              placeholder="Select a patient above"
              readOnly
            />
            {selectedPatient && <CheckCircle2 size={18} aria-label="Verified patient" />}
          </div>
        </div>
        <div className="ipd-discharge-field">
          <label htmlFor="ipd-active-admission">
            Active admission{admissions.length === 1 ? ' (Auto-filled)' : ''}
          </label>
          {admissions.length === 1 ? (
            <input
              id="ipd-active-admission"
              value={admissions[0].admissionNumber || admissions[0].id}
              readOnly
            />
          ) : admissions.length > 1 ? (
            <select
              id="ipd-active-admission"
              value={admissionId}
              onChange={(event) => handleAdmissionChange(event.target.value)}
            >
              <option value="">Select an active admission</option>
              {admissions.map((admission) => (
                <option key={admission.id} value={admission.id}>
                  {admission.admissionNumber || admission.id}
                </option>
              ))}
            </select>
          ) : (
            <input
              id="ipd-active-admission"
              value={selectedPatient ? 'No active admission found' : 'Select a patient above'}
              readOnly
            />
          )}
        </div>
      </div>
      {error && <div role="alert">{error}</div>}
    </section>
  );
}

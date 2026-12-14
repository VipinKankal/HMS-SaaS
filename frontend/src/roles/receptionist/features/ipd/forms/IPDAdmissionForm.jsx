import React, { useState } from 'react';
import { BedDouble, X, Plus, ChevronDown } from 'lucide-react';

export default function IPDAdmissionForm({ availableBeds, onClose, onSubmit }) {
  const [patientName, setPatientName] = useState('');
  const [age, setAge] = useState('35');
  const [sex, setSex] = useState('Female');
  const [admissionType, setAdmissionType] = useState('Medical');
  const [diagnosis, setDiagnosis] = useState('');
  const [bedId, setBedId] = useState('');

  const isValid = patientName.trim().length > 0 && bedId !== '';

  const handleFormSubmit = (e) => {
    e.preventDefault();
    if (!isValid) return;
    onSubmit({
      patientName,
      age,
      sex,
      admissionType,
      diagnosis,
      bedId,
    });
  };

  return (
    <div className="ipd-modal-backdrop" onClick={onClose}>
      <div className="ipd-modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="ipd-modal-header">
          <div className="ipd-modal-title-group">
            <span className="ipd-modal-icon">
              <BedDouble size={18} />
            </span>
            <div>
              <div className="ipd-modal-eyebrow">IPD DEMO WORKFLOW</div>
              <h3 className="ipd-modal-title">New IPD admission</h3>
              <p className="ipd-modal-subtitle">
                Create a fictional admission and assign a free bed.
              </p>
            </div>
          </div>
          <button type="button" className="ipd-modal-close" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <form onSubmit={handleFormSubmit} className="ipd-modal-body">
          <div className="ipd-form-grid-2">
            <div className="ipd-form-group">
              <label>Patient name</label>
              <input
                type="text"
                placeholder="e.g. Riya Kapoor"
                value={patientName}
                onChange={(e) => setPatientName(e.target.value)}
                autoFocus
              />
            </div>

            <div className="ipd-form-group">
              <label>Age</label>
              <input
                type="number"
                min="0"
                max="120"
                value={age}
                onChange={(e) => setAge(e.target.value)}
              />
            </div>
          </div>

          <div className="ipd-form-grid-2">
            <div className="ipd-form-group">
              <label>Sex</label>
              <div className="ipd-select-wrap full">
                <select value={sex} onChange={(e) => setSex(e.target.value)}>
                  <option value="Female">Female</option>
                  <option value="Male">Male</option>
                  <option value="Other">Other</option>
                </select>
                <ChevronDown size={15} className="ipd-select-chevron" />
              </div>
            </div>

            <div className="ipd-form-group">
              <label>Admission type</label>
              <div className="ipd-select-wrap full">
                <select
                  value={admissionType}
                  onChange={(e) => setAdmissionType(e.target.value)}
                >
                  <option value="Medical">Medical</option>
                  <option value="Surgical">Surgical</option>
                  <option value="Emergency">Emergency</option>
                  <option value="Critical Care">Critical Care</option>
                </select>
                <ChevronDown size={15} className="ipd-select-chevron" />
              </div>
            </div>
          </div>

          <div className="ipd-form-group">
            <label>Diagnosis / reason</label>
            <input
              type="text"
              placeholder="Enter a demo diagnosis"
              value={diagnosis}
              onChange={(e) => setDiagnosis(e.target.value)}
            />
          </div>

          <div className="ipd-form-group">
            <label>Available bed</label>
            <div className="ipd-select-wrap full">
              <select value={bedId} onChange={(e) => setBedId(e.target.value)}>
                <option value="">Select a bed</option>
                {availableBeds.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.ward} · Room {b.room} · {b.id} ({b.type})
                  </option>
                ))}
              </select>
              <ChevronDown size={15} className="ipd-select-chevron" />
            </div>
          </div>

          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button
              type="submit"
              className="ipd-btn-primary"
              disabled={!isValid}
            >
              <Plus size={15} />
              <span>Create demo admission</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
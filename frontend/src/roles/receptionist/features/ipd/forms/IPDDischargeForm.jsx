import React, { useState } from 'react';
import { BedDouble, X, LogOut } from 'lucide-react';

export default function IPDDischargeForm({ admission, onClose, onSubmit }) {
  const [summaryNote, setSummaryNote] = useState('');

  const handleSubmit = (e) => {
    e.preventDefault();
    onSubmit(admission.id, summaryNote);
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
              <h3 className="ipd-modal-title">Discharge patient</h3>
              <p className="ipd-modal-subtitle">
                A draft stays active until medical and billing checks are complete.
              </p>
            </div>
          </div>
          <button type="button" className="ipd-modal-close" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="ipd-modal-body">
          <div className="ipd-placement-box">
            <span className="ipd-placement-label">Patient · {admission.id}</span>
            <div className="ipd-placement-value">
              {admission.patientName} · {admission.uhid}
            </div>
          </div>

          <div className="ipd-form-group">
            <label>Discharge summary / handover note</label>
            <textarea
              rows={3}
              placeholder="Optional fictional summary"
              value={summaryNote}
              onChange={(e) => setSummaryNote(e.target.value)}
            />
          </div>

          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="ipd-btn-primary">
              <LogOut size={15} />
              <span>Create discharge draft</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
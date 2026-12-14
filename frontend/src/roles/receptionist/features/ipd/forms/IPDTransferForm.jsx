import React, { useState } from 'react';
import { BedDouble, X, ArrowLeftRight, ChevronDown } from 'lucide-react';

export default function IPDTransferForm({ admission, availableBeds, onClose, onConfirm }) {
  const [destinationBedId, setDestinationBedId] = useState('');
  const [transferReason, setTransferReason] = useState('');

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!destinationBedId) return;
    onConfirm(admission.id, destinationBedId, transferReason);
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
              <h3 className="ipd-modal-title">Transfer bed</h3>
              <p className="ipd-modal-subtitle">
                Move {admission.patientName} to an available demo bed.
              </p>
            </div>
          </div>
          <button type="button" className="ipd-modal-close" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="ipd-modal-body">
          <div className="ipd-placement-box">
            <span className="ipd-placement-label">Current placement</span>
            <div className="ipd-placement-value">
              {admission.ward} · {admission.room} · {admission.bedId}
            </div>
          </div>

          <div className="ipd-form-group">
            <label>Destination bed</label>
            <div className="ipd-select-wrap full">
              <select
                value={destinationBedId}
                onChange={(e) => setDestinationBedId(e.target.value)}
              >
                <option value="">Choose another available bed</option>
                {availableBeds.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.ward} · {b.room} · {b.id} ({b.type})
                  </option>
                ))}
              </select>
              <ChevronDown size={15} className="ipd-select-chevron" />
            </div>
          </div>

          <div className="ipd-form-group">
            <label>Transfer reason</label>
            <textarea
              rows={3}
              placeholder="Optional demo note"
              value={transferReason}
              onChange={(e) => setTransferReason(e.target.value)}
            />
          </div>

          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button
              type="submit"
              className="ipd-btn-primary"
              disabled={!destinationBedId}
            >
              <ArrowLeftRight size={15} />
              <span>Confirm demo transfer</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
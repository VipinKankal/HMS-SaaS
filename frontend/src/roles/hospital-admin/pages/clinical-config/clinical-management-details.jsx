'use client';

import { ChevronRight, Edit3, FileText, ShieldCheck, Trash2, X } from 'lucide-react';
import { recordFields } from '../../services/clinical-config-data';
const recordLabels = {
  'lab-tests': 'Laboratory test',
  'lab-categories': 'Test category',
  'lab-samples': 'Sample type',
  'lab-equipment': 'Laboratory equipment',
  'radiology-services': 'Radiology service',
  'radiology-categories': 'Service category',
  'radiology-modalities': 'Modality',
  'radiology-equipment': 'Radiology equipment',
  'ipd-packages': 'IPD package',
  'ipd-categories': 'Package category',
};
export function ClinicalManagementDetails({ type, record, onClose, onEdit, onStatus, onRemove }) {
  const entries = recordFields[type]
    .filter((field) => !field.showWhen || record[field.showWhen.key] === field.showWhen.value)
    .map((field) => ({
      label: field.label,
      value: formatValue(record[field.key]),
    }))
    .filter((entry) => entry.value !== '—');
  return (
    <div
      className="drawer-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      {
        <aside
          className="details-drawer"
          role="dialog"
          aria-modal="true"
          aria-labelledby="clinical-details-title"
        >
          {
            <div className="drawer-topline">
              {<span className="eyebrow">CONFIGURATION RECORD</span>}
              {
                <button className="icon-button" onClick={onClose} aria-label="Close details">
                  {<X size={18} />}
                </button>
              }
            </div>
          }
          {
            <div className="drawer-title">
              {<div className="drawer-title-icon">{<FileText size={19} />}</div>}
              {
                <div>
                  {<h2 id="clinical-details-title">{record.name}</h2>}
                  {
                    <span>
                      {record.code}
                      {<i>·</i>}
                      {recordLabels[type]}
                    </span>
                  }
                </div>
              }
            </div>
          }
          {
            <div className="drawer-status-row">
              {<StatusPill status={record.status} />}
              {<span className="last-updated">Static preview record</span>}
            </div>
          }
          {
            <div className="drawer-section-title">
              {<span>RECORD ACTIONS</span>}
              {<span>4 available</span>}
            </div>
          }
          {
            <div className="drawer-actions">
              {
                <button
                  onClick={() =>
                    document.querySelector('.clinical-details-list')?.scrollIntoView({
                      behavior: 'smooth',
                      block: 'start',
                    })
                  }
                >
                  {
                    <span className="drawer-action-icon view-action-icon">
                      {<FileText size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>View</strong>}
                      {<small>Review record details</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
              {
                <button onClick={onEdit}>
                  {
                    <span className="drawer-action-icon edit-action-icon">
                      {<Edit3 size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>Edit</strong>}
                      {<small>Update configuration</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
              {
                <button onClick={onStatus}>
                  {
                    <span className="drawer-action-icon status-action-icon">
                      {<ShieldCheck size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>Change status</strong>}
                      {<small>Activate or deactivate</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
              {
                <button className="remove-action" onClick={onRemove}>
                  {
                    <span className="drawer-action-icon remove-action-icon">
                      {<Trash2 size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>Remove</strong>}
                      {<small>Remove this configuration</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
            </div>
          }
          {<div className="drawer-divider" />}
          {<div className="drawer-section-title detail-section-title">{<span>DETAILS</span>}</div>}
          {
            <div className="details-list clinical-details-list">
              {<DetailRow label="Configuration code" value={record.code} />}
              {<DetailRow label="Name" value={record.name} />}
              {entries.map((entry) => (
                <DetailRow label={entry.label} value={entry.value} />
              ))}
              {
                <DetailRow
                  label="Configuration status"
                  value={<StatusPill status={record.status} />}
                />
              }
            </div>
          }
          {
            <div className="drawer-footnote">
              {<ShieldCheck size={15} />}
              {
                <span>
                  This is static preview data. Changes are not saved to a live hospital system.
                </span>
              }
            </div>
          }
        </aside>
      }
    </div>
  );
}
function DetailRow({ label, value }) {
  return (
    <div className="detail-row">
      {<span>{label}</span>}
      {<strong>{value}</strong>}
    </div>
  );
}
function StatusPill({ status }) {
  return (
    <span className={`status-pill status-${status.toLowerCase()}`}>
      {<span className="status-dot" />}
      {status}
    </span>
  );
}
function formatValue(value) {
  if (Array.isArray(value)) return value.length ? value.join(', ') : '—';
  if (value === undefined || value === null || value === '') return '—';
  if (typeof value === 'number') return `${value}`;
  return value;
}

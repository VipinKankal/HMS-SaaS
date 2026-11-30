import { X, Edit3, Trash2, FileText, ShieldCheck, ChevronRight } from 'lucide-react';

import { recordFields } from '../../../lib/clinical-config-data';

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
<<<<<<< HEAD
export function ClinicalManagementDetails({
  type,
  record,
  onClose,
  onEdit,
  onStatus,
  onRemove,
  onHardDelete,
}) {
  const isLive = Boolean(record.isLive);
  const isArchived = record.status === 'Archived';
  const canHardDelete = isLive && isArchived;
  const availableActions = isArchived ? (canHardDelete ? 3 : 2) : 4;
=======
export function ClinicalManagementDetails({ type, record, onClose, onEdit, onStatus, onRemove }) {
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  const entries = recordFields[type]
    .filter((field) => !field.showWhen || record[field.showWhen.key] === field.showWhen.value)
    .map((field) => ({ label: field.label, value: formatValue(record[field.key]) }))
    .filter((entry) => entry.value !== '—');
<<<<<<< HEAD
  const packageEntries =
    isLive && type === 'ipd-packages'
      ? [
          ['Department', record.departmentName],
          ['Room category', record.roomCategory],
          ['Bed category', record.bedCategory],
          ['Coverage start rule', record.coverageStartRule],
          ['Accommodation notes', record.accommodationNotes],
          ['Clinical eligibility notes', record.clinicalEligibilityNotes],
          ['Exclusions', record.exclusions],
          ['Additional charges notes', record.additionalChargesNotes],
          ['Internal notes', record.internalNotes],
        ]
          .map(([label, value]) => ({ label, value: formatValue(value) }))
          .filter((entry) => entry.value !== '—')
      : [];
=======
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  return (
    <div
      className="drawer-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <aside
        className="details-drawer"
        role="dialog"
        aria-modal="true"
        aria-labelledby="clinical-details-title"
      >
        <div className="drawer-topline">
          <span className="eyebrow">CONFIGURATION RECORD</span>
          <button className="icon-button" onClick={onClose} aria-label="Close details">
            <X size={18} />
          </button>
        </div>
        <div className="drawer-title">
          <div className="drawer-title-icon">
            <FileText size={19} />
          </div>
          <div>
            <h2 id="clinical-details-title">{record.name}</h2>
            <span>
              {record.code}
              <i>{'\u00B7'}</i>
              {recordLabels[type]}
            </span>
          </div>
        </div>
        <div className="drawer-status-row">
          <StatusPill status={record.status} />
<<<<<<< HEAD
          <span className="last-updated">
            {isLive ? 'Live branch record' : 'Static preview record'}
          </span>
        </div>
        <div className="drawer-section-title">
          <span>RECORD ACTIONS</span>
          <span>{availableActions} available</span>
=======
          <span className="last-updated">Static preview record</span>
        </div>
        <div className="drawer-section-title">
          <span>RECORD ACTIONS</span>
          <span>4 available</span>
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
        </div>
        <div className="drawer-actions">
          <button
            onClick={() =>
              document
                .querySelector('.clinical-details-list')
                ?.scrollIntoView({ behavior: 'smooth', block: 'start' })
            }
          >
            <span className="drawer-action-icon view-action-icon">
              <FileText size={16} />
            </span>
            <span>
              <strong>View</strong>
              <small>Review record details</small>
            </span>
            <ChevronRight size={15} />
          </button>
<<<<<<< HEAD
          {!isArchived && (
            <button onClick={onEdit}>
              <span className="drawer-action-icon edit-action-icon">
                <Edit3 size={16} />
              </span>
              <span>
                <strong>Edit</strong>
                <small>Update configuration</small>
              </span>
              <ChevronRight size={15} />
            </button>
          )}
=======
          <button onClick={onEdit}>
            <span className="drawer-action-icon edit-action-icon">
              <Edit3 size={16} />
            </span>
            <span>
              <strong>Edit</strong>
              <small>Update configuration</small>
            </span>
            <ChevronRight size={15} />
          </button>
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
          <button onClick={onStatus}>
            <span className="drawer-action-icon status-action-icon">
              <ShieldCheck size={16} />
            </span>
            <span>
<<<<<<< HEAD
              <strong>{record.status === 'Active' ? 'Mark inactive' : 'Reactivate'}</strong>
              <small>
                {record.status === 'Active'
                  ? 'Stop new operational use'
                  : 'Restore operational use'}
              </small>
            </span>
            <ChevronRight size={15} />
          </button>
          {!isArchived && (
            <button className="remove-action" onClick={onRemove}>
              <span className="drawer-action-icon remove-action-icon">
                <Trash2 size={16} />
              </span>
              <span>
                <strong>{isLive ? 'Archive' : 'Remove'}</strong>
                <small>
                  {isLive
                    ? `Archive this ${type === 'ipd-packages' ? 'package' : 'category'}`
                    : 'Remove this configuration'}
                </small>
              </span>
              <ChevronRight size={15} />
            </button>
          )}
          {canHardDelete && (
            <button className="remove-action" onClick={onHardDelete}>
              <span className="drawer-action-icon remove-action-icon">
                <Trash2 size={16} />
              </span>
              <span>
                <strong>Delete permanently</strong>
                <small>Permanently delete this record</small>
              </span>
              <ChevronRight size={15} />
            </button>
          )}
=======
              <strong>Change status</strong>
              <small>Activate or deactivate</small>
            </span>
            <ChevronRight size={15} />
          </button>
          <button className="remove-action" onClick={onRemove}>
            <span className="drawer-action-icon remove-action-icon">
              <Trash2 size={16} />
            </span>
            <span>
              <strong>Remove</strong>
              <small>Remove this configuration</small>
            </span>
            <ChevronRight size={15} />
          </button>
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
        </div>
        <div className="drawer-divider" />
        <div className="drawer-section-title detail-section-title">
          <span>DETAILS</span>
        </div>
        <div className="details-list clinical-details-list">
          <DetailRow label="Configuration code" value={record.code} />
          <DetailRow label="Name" value={record.name} />
          {entries.map((entry) => (
            <DetailRow label={entry.label} value={entry.value} key={entry.label} />
          ))}
<<<<<<< HEAD
          {packageEntries.map((entry) => (
            <DetailRow label={entry.label} value={entry.value} key={entry.label} />
          ))}
=======
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
          <DetailRow label="Configuration status" value={<StatusPill status={record.status} />} />
        </div>
        <div className="drawer-footnote">
          <ShieldCheck size={15} />
          <span>
<<<<<<< HEAD
            {isLive
              ? `This ${type === 'ipd-packages' ? 'package' : 'category'} is saved for the active hospital branch.`
              : 'This is static preview data. Changes are not saved to a live hospital system.'}
=======
            This is static preview data. Changes are not saved to a live hospital system.
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
          </span>
        </div>
      </aside>
    </div>
  );
}
function DetailRow({ label, value }) {
  return (
    <div className="detail-row">
      <span>{label}</span>
      <strong>{value}</strong>
    </div>
  );
}
function StatusPill({ status }) {
  return (
    <span className={`status-pill status-${status.toLowerCase()}`}>
      <span className="status-dot" />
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

'use client';

import { useState } from 'react';
import { X, Info, Check, Trash2, ArrowLeft, ShieldAlert, AlertTriangle } from 'lucide-react';

<<<<<<< HEAD
const recordLabels = {
  'lab-tests': 'laboratory test',
  'lab-categories': 'test category',
  'lab-samples': 'sample type',
  'lab-equipment': 'laboratory equipment',
  'radiology-services': 'radiology service',
  'radiology-categories': 'radiology category',
  'radiology-modalities': 'radiology modality',
  'radiology-equipment': 'radiology equipment',
  'ipd-packages': 'package',
  'ipd-categories': 'package category',
};

export function ClinicalWorkflowDialog({
  action,
  record,
  recordType,
  blocker,
  onCancel,
  onConfirm,
}) {
  const [reason, setReason] = useState('');
  const [confirmationName, setConfirmationName] = useState('');
  const [acknowledged, setAcknowledged] = useState(false);
  const [review, setReview] = useState(false);
  const [error, setError] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const isLive = Boolean(record.isLive);
  const isRemove = action === 'remove';
  const isHardDelete = action === 'hard-delete';
  const isDestructive = isRemove || isHardDelete;
  const recordLabel = recordLabels[recordType] ?? 'configuration';
  const newStatus = record.status === 'Active' ? 'Inactive' : 'Active';
  const proposedStatus = isHardDelete ? 'Delete permanently' : isRemove ? 'Archived' : newStatus;
  const canConfirm = isHardDelete
    ? confirmationName === record.name
    : reason.trim().length >= 4 && (!isRemove || isLive || acknowledged);
  const goToReview = () => {
    if (isHardDelete && confirmationName !== record.name) {
      setError('Type the record name exactly to confirm permanent deletion.');
      return;
    }
    if (!isHardDelete && reason.trim().length < 4) {
      setError('Enter a reason with at least four characters.');
      return;
    }
    if (isRemove && !isLive && !acknowledged) {
=======
export function ClinicalWorkflowDialog({ action, record, blocker, onCancel, onConfirm }) {
  const [reason, setReason] = useState('');
  const [acknowledged, setAcknowledged] = useState(false);
  const [review, setReview] = useState(false);
  const [error, setError] = useState('');
  const isRemove = action === 'remove';
  const newStatus = record.status === 'Active' ? 'Inactive' : 'Active';
  const canConfirm = reason.trim().length >= 4 && (!isRemove || acknowledged);
  const goToReview = () => {
    if (reason.trim().length < 4) {
      setError('Enter a reason with at least four characters.');
      return;
    }
    if (isRemove && !acknowledged) {
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
      setError('Acknowledge the preview-data notice to continue.');
      return;
    }
    setError('');
    setReview(true);
  };
<<<<<<< HEAD
  const confirmAction = async () => {
    setError('');
    setIsSaving(true);
    try {
      await onConfirm(isHardDelete ? undefined : reason.trim());
    } catch (actionError) {
      setError(
        actionError instanceof Error ? actionError.message : `Unable to update this ${recordLabel}.`
      );
    } finally {
      setIsSaving(false);
    }
  };
  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCancel();
      }}
    >
      <section
        className="workflow-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="clinical-workflow-title"
      >
        <div className="dialog-header">
          <div className={`dialog-heading-icon ${isDestructive ? 'danger-heading' : 'warning-heading'}`}>
            {isDestructive ? <Trash2 size={17} /> : <ShieldAlert size={18} />}
          </div>
          <div>
            <span className="eyebrow">
              {isHardDelete
                ? 'PERMANENT DELETION'
                : isRemove
                ? isLive
                  ? `${recordLabel.toUpperCase()} ARCHIVE`
                  : 'RECORD REMOVAL'
                : 'STATUS CHANGE'}
            </span>
            <h2 id="clinical-workflow-title">
              {blocker
                ? 'Action unavailable'
                : review
                  ? 'Confirm your changes'
                  : isHardDelete
                    ? `Delete ${recordLabel} permanently`
                    : isRemove
                    ? isLive
                      ? `Archive ${recordLabel}`
                      : 'Remove configuration'
                    : isLive
                      ? `Change ${recordLabel} status`
                      : 'Change configuration status'}
            </h2>
          </div>
          <button
            className="dialog-close icon-button"
            onClick={onCancel}
            aria-label="Close"
            disabled={isSaving}
          >
            <X size={18} />
          </button>
        </div>
        {blocker ? (
          <div className="dialog-body workflow-body">
            <div className="dependency-alert">
              <AlertTriangle size={18} />
              <div>
                <strong>Action blocked by dependencies</strong>
                <span>{blocker}</span>
              </div>
            </div>
            <div className="workflow-record">
              <span>{record.code}</span>
              <strong>{record.name}</strong>
              <small>{record.status}</small>
            </div>
            <div className="dialog-actions">
              <button className="secondary-button" onClick={onCancel}>
                Close
              </button>
            </div>
          </div>
        ) : !review ? (
          <div className="dialog-body workflow-body">
            <div className="workflow-record">
              <div>
                <span>RECORD CODE</span>
                <strong>{record.code}</strong>
              </div>
              <div>
                <span>NAME</span>
                <strong>{record.name}</strong>
              </div>
              <div>
                <span>CURRENT STATUS</span>
                <strong>
                  <StatusPill status={record.status} />
                </strong>
              </div>
              {!isRemove && !isHardDelete && (
                <div>
                  <span>PROPOSED STATUS</span>
                  <strong>
                    <StatusPill status={newStatus} />
                  </strong>
                </div>
              )}
            </div>
            {isHardDelete ? (
              <>
                <label className="form-field">
                  <span>
                    Type the record name to confirm
                    <i>Required</i>
                  </span>
                  <input
                    autoComplete="off"
                    autoFocus
                    value={confirmationName}
                    onChange={(event) => {
                      setConfirmationName(event.target.value);
                      setError('');
                    }}
                    aria-label="Type the record name to confirm"
                  />
                </label>
                <div className="workflow-info hard-delete-warning" role="alert">
                  <AlertTriangle size={15} />
                  <span>
                    This permanently deletes the archived record. Linked records and history must
                    be removed first; they will not be deleted automatically.
                  </span>
                </div>
              </>
            ) : (
              <label className="form-field">
                <span>
                  {isRemove ? 'Reason for archiving' : 'Reason for status change'}
                  <i>Required</i>
                </span>
                <textarea
                  autoFocus
                  value={reason}
                  onChange={(event) => {
                    setReason(event.target.value);
                    setError('');
                  }}
                  placeholder={isRemove ? 'Why should this record be archived?' : 'Enter a reason for this status change'}
                  rows={3}
                />
              </label>
            )}
            {isRemove && !isLive && (
              <label className="acknowledgement">
                <input
                  type="checkbox"
                  checked={acknowledged}
                  onChange={(event) => setAcknowledged(event.target.checked)}
                />
                <span>
                  I understand this only changes the static preview and does not delete live or
                  historical records.
                </span>
              </label>
            )}
            {isHardDelete ? null : isLive ? (
              <div className="workflow-info">
                <Info size={15} />
                <span>
                  {isRemove
                    ? `Archiving hides this ${recordLabel} from the branch list while preserving its historical record.`
                    : 'This status change is saved for the active hospital branch.'}
                </span>
              </div>
            ) : !isRemove ? (
              <div className="workflow-info">
                <Info size={15} />
                <span>
                  Only the local preview configuration changes. No operational or historical data is
                  connected.
                </span>
              </div>
            ) : null}
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="dialog-actions">
              <button className="secondary-button" onClick={onCancel}>
                Cancel
              </button>
              <button
                className={`primary-button ${isDestructive ? 'danger-button' : ''}`}
                onClick={goToReview}
                disabled={isSaving}
              >
                {isHardDelete
                  ? 'Review permanent deletion'
                  : isRemove
                    ? isLive
                      ? 'Review archive'
                      : 'Review removal'
                    : 'Review changes'}
                <ArrowLeft size={14} className="arrow-turn" />
              </button>
            </div>
          </div>
        ) : (
          <div className="dialog-body workflow-body">
            <div className={`review-callout ${isDestructive ? 'review-danger' : ''}`}>
              <Check size={16} />
              <span>
                {isHardDelete
                  ? 'Verify this permanent deletion before confirming.'
                  : isRemove
                  ? isLive
                    ? `Review the ${recordLabel} before archiving it from this branch.`
                    : 'Review the record and reason before removing it from this preview.'
                  : 'Review the proposed status change before confirming.'}
              </span>
            </div>
            <div className="workflow-review-grid">
              <div>
                <span>Record</span>
                <strong>
                  {record.code}
                  {' \u00B7 '}
                  {record.name}
                </strong>
              </div>
              <div>
                <span>Configuration status</span>
                <strong>
                  {record.status} <b className="review-arrow">{'\u2192'}</b> {proposedStatus}
                </strong>
              </div>
              {!isHardDelete && (
                <div>
                  <span>Change reason</span>
                  <strong className="reason-review">{reason.trim()}</strong>
                </div>
              )}
            </div>
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className={`preserve-notice ${isHardDelete ? 'hard-delete-warning' : ''}`}>
              <Info size={15} />
              <span>
                {isHardDelete
                  ? 'Only this archived record will be deleted. No related records will be cascade deleted.'
                  : isLive
                  ? isRemove
                    ? `The ${recordLabel} is deactivated; its historical record is retained.`
                    : 'The change will persist to the active branch.'
                  : 'These changes affect preview-only sample data. They do not affect a live system or historical records.'}
              </span>
            </div>
            <div className="dialog-actions">
              <button
                className="secondary-button"
                onClick={() => setReview(false)}
                disabled={isSaving}
              >
                <ArrowLeft size={15} />
                {' Back'}
              </button>
              <button
                className={`primary-button ${isDestructive ? 'danger-button' : ''}`}
                disabled={!canConfirm}
                onClick={confirmAction}
              >
                {isDestructive ? <Trash2 size={15} /> : <Check size={15} />}
                {isSaving
                  ? 'Saving...'
                  : isHardDelete
                    ? `Delete ${recordLabel} permanently`
                    : isRemove
                    ? isLive
                      ? `Archive ${recordLabel}`
                      : 'Confirm removal'
                    : isLive
                      ? 'Confirm status change'
                      : 'Confirm status change'}
              </button>
            </div>
          </div>
        )}
      </section>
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
=======
  return <div className="modal-backdrop" role="presentation" onMouseDown={(event) => {
    if (event.target === event.currentTarget)
      onCancel();
  }}><section className="workflow-dialog" role="dialog" aria-modal="true" aria-labelledby="clinical-workflow-title"><div className="dialog-header"><div className={`dialog-heading-icon ${isRemove ? 'danger-heading' : 'warning-heading'}`}>{isRemove ? <Trash2 size={17} /> : <ShieldAlert size={18} />}</div><div><span className="eyebrow">{isRemove ? 'RECORD REMOVAL' : 'STATUS CHANGE'}</span><h2 id="clinical-workflow-title">{blocker ? 'Action unavailable' : review ? 'Confirm your changes' : isRemove ? 'Remove configuration' : 'Change configuration status'}</h2></div><button className="dialog-close icon-button" onClick={onCancel} aria-label="Close"><X size={18} /></button></div>{blocker ? <div className="dialog-body workflow-body"><div className="dependency-alert"><AlertTriangle size={18} /><div><strong>Action blocked by dependencies</strong><span>{blocker}</span></div></div><div className="workflow-record"><span>{record.code}</span><strong>{record.name}</strong><small>{record.status}</small></div><div className="dialog-actions"><button className="secondary-button" onClick={onCancel}>Close</button></div></div> : !review ? <div className="dialog-body workflow-body"><div className="workflow-record"><div><span>RECORD CODE</span><strong>{record.code}</strong></div><div><span>NAME</span><strong>{record.name}</strong></div><div><span>CURRENT STATUS</span><strong><StatusPill status={record.status} /></strong></div>{!isRemove && <div><span>PROPOSED STATUS</span><strong><StatusPill status={newStatus} /></strong></div>}</div><label className="form-field"><span>{isRemove ? 'Removal reason' : 'Reason for status change'}<i>Required</i></span><textarea autoFocus value={reason} onChange={(event) => { setReason(event.target.value); setError(''); }} placeholder={isRemove ? 'Why should this preview record be removed?' : 'Enter a reason for this status change'} rows={3} /></label>{isRemove && <label className="acknowledgement"><input type="checkbox" checked={acknowledged} onChange={(event) => setAcknowledged(event.target.checked)} /><span>I understand this only changes the static preview and does not delete live or historical records.</span></label>}{!isRemove && <div className="workflow-info"><Info size={15} /><span>Only the local preview configuration changes. No operational or historical data is connected.</span></div>}{error && <div className="form-error" role="alert">{error}</div>}<div className="dialog-actions"><button className="secondary-button" onClick={onCancel}>Cancel</button><button className={`primary-button ${isRemove ? 'danger-button' : ''}`} onClick={goToReview}>{isRemove ? 'Review removal' : 'Review changes'}<ArrowLeft size={14} className="arrow-turn" /></button></div></div> : <div className="dialog-body workflow-body"><div className={`review-callout ${isRemove ? 'review-danger' : ''}`}><Check size={16} /><span>{isRemove ? 'Review the record and reason before removing it from this preview.' : 'Review the proposed status change before confirming.'}</span></div><div className="workflow-review-grid"><div><span>Record</span><strong>{record.code}{" \u00B7 "}{record.name}</strong></div><div><span>Configuration status</span><strong>{record.status}{" "}<b className="review-arrow">{"\u2192"}</b>{" "}{isRemove ? 'Remove' : newStatus}</strong></div><div><span>{isRemove ? 'Removal' : 'Change'}{" reason"}</span><strong className="reason-review">{reason.trim()}</strong></div></div><div className="preserve-notice"><Info size={15} /><span>These changes affect preview-only sample data. They do not affect a live system or historical records.</span></div><div className="dialog-actions"><button className="secondary-button" onClick={() => setReview(false)}><ArrowLeft size={15} />{" Back"}</button><button className={`primary-button ${isRemove ? 'danger-button' : ''}`} disabled={!canConfirm} onClick={onConfirm}>{isRemove ? <Trash2 size={15} /> : <Check size={15} />}{isRemove ? 'Confirm removal' : 'Confirm status change'}</button></div></div>}</section></div>;
}
function StatusPill({ status }) {
  return <span className={`status-pill status-${status.toLowerCase()}`}><span className="status-dot" />{status}</span>;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
}

'use client';

import { useState } from 'react';
import { X, Info, Check, Trash2, ArrowLeft, ShieldAlert, AlertTriangle } from 'lucide-react';

export function WorkflowDialog({ action, kind, record, blocker, onCancel, onConfirm }) {
  const [reason, setReason] = useState('');
<<<<<<< HEAD
  const [confirmationName, setConfirmationName] = useState('');
  const [acknowledged, setAcknowledged] = useState(false);
  const [review, setReview] = useState(false);
  const [error, setError] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const isRemove = action === 'remove';
  const isHardDelete = action === 'hard-delete';
  const isDestructive = isRemove || isHardDelete;
  const label = kind[0].toUpperCase() + kind.slice(1);
  const newStatus = record.status === 'Active' ? 'Inactive' : 'Active';
  const canConfirm =
    !blocker &&
    !isSaving &&
    (isHardDelete || reason.trim().length >= 4) &&
    (!isRemove || acknowledged) &&
    (!isHardDelete || confirmationName === record.name);
  const confirmAction = async () => {
    setError('');
    setIsSaving(true);
    try {
      await onConfirm(isHardDelete ? undefined : reason.trim());
    } catch (actionError) {
      setError(
        actionError instanceof Error ? actionError.message : `Unable to update this ${label}.`
      );
    } finally {
      setIsSaving(false);
    }
  };
  const goToReview = () => {
    if (blocker) return;
    if (!isHardDelete && reason.trim().length < 4) {
=======
  const [acknowledged, setAcknowledged] = useState(false);
  const [review, setReview] = useState(false);
  const [error, setError] = useState('');
  const isRemove = action === 'remove';
  const label = kind[0].toUpperCase() + kind.slice(1);
  const newStatus = record.status === 'Active' ? 'Inactive' : 'Active';
  const canConfirm = !blocker && reason.trim().length >= 4 && (!isRemove || acknowledged);
  const goToReview = () => {
    if (blocker)
      return;
    if (reason.trim().length < 4) {
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
      setError('Enter a reason with at least four characters.');
      return;
    }
    if (isRemove && !acknowledged) {
      setError('Acknowledge the removal and preservation notice to continue.');
      return;
    }
<<<<<<< HEAD
    if (isHardDelete && confirmationName !== record.name) {
      setError('Type the record name exactly to confirm permanent deletion.');
      return;
    }
    setError('');
    setReview(true);
  };
  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !isSaving) onCancel();
      }}
    >
      <section
        className="workflow-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="workflow-title"
      >
        <div className="dialog-header">
          <div
            className={`dialog-heading-icon ${isDestructive ? 'danger-heading' : 'warning-heading'}`}
          >
            {isDestructive ? <Trash2 size={17} /> : <ShieldAlert size={18} />}
          </div>
          <div>
            <span className="eyebrow">
              {isHardDelete ? 'PERMANENT DELETION' : isRemove ? 'RECORD REMOVAL' : 'STATUS CHANGE'}
            </span>
            <h2 id="workflow-title">
              {review
                ? 'Confirm your changes'
                : isHardDelete
                  ? `Delete ${label.toLowerCase()} permanently`
                  : isRemove
                    ? `Remove ${label.toLowerCase()}`
                    : `Change ${label.toLowerCase()} status`}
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
              <small>
                {label}
                {' \u00B7 '}
                {record.status}
              </small>
            </div>
            <div className="dialog-actions">
              <button className="secondary-button" onClick={onCancel} disabled={isSaving}>
                Close
              </button>
            </div>
          </div>
        ) : !review ? (
          <div className="dialog-body workflow-body">
            <div className="workflow-record">
              <div>
                <span>RECORD</span>
                <strong>{record.code}</strong>
              </div>
              <div>
                <span>NAME</span>
                <strong>{record.name}</strong>
              </div>
              <div>
                <span>TYPE</span>
                <strong>{label}</strong>
              </div>
              <div>
                <span>CONFIGURATION</span>
                <strong>
                  <StatusPill status={record.status} />
                </strong>
              </div>
              {kind === 'bed' && (
                <div>
                  <span>OCCUPANCY</span>
                  <strong>
                    <StatusPill status={record.occupancy} />
                  </strong>
                </div>
              )}
              {!isRemove && !isHardDelete && (
                <div>
                  <span>NEW STATUS</span>
                  <strong>
                    <StatusPill status={newStatus} />
                  </strong>
                </div>
              )}
            </div>
            {!isHardDelete && (
              <label className="form-field">
                <span>
                  {isRemove ? 'Removal reason' : 'Reason for status change'}
                  <i>Required</i>
                </span>
                <textarea
                  autoFocus
                  value={reason}
                  onChange={(event) => {
                    setReason(event.target.value);
                    setError('');
                  }}
                  placeholder={
                    isRemove
                      ? 'Why does this record need to be removed?'
                      : 'Enter the reason for this status change'
                  }
                  rows={3}
                  maxLength={500}
                />
              </label>
            )}
            {isHardDelete && (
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
                    This permanently deletes the archived record. Linked records and history must be
                    removed first; they will not be deleted automatically.
                  </span>
                </div>
              </>
            )}
            {isRemove && (
              <label className="acknowledgement">
                <input
                  type="checkbox"
                  checked={acknowledged}
                  onChange={(event) => setAcknowledged(event.target.checked)}
                />
                <span>
                  I understand that historical references are preserved and related records will not
                  be deleted.
                </span>
              </label>
            )}
            {!isRemove && !isHardDelete && (
              <div className="workflow-info">
                <Info size={15} />
                <span>Occupancy status is separate and will not be changed by this action.</span>
              </div>
            )}
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="dialog-actions">
              <button className="secondary-button" onClick={onCancel} disabled={isSaving}>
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
                    ? 'Review removal'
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
                    ? 'Review the record and reason before final removal.'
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
                  {record.status} <b className="review-arrow">{'\u2192'}</b>{' '}
                  {isHardDelete ? 'Delete permanently' : isRemove ? 'Remove' : newStatus}
                </strong>
              </div>
              {!isHardDelete && (
                <div>
                  <span>{isRemove ? 'Removal reason' : 'Change reason'}</span>
                  <strong className="reason-review">{reason.trim()}</strong>
                </div>
              )}
              {kind === 'bed' && (
                <div>
                  <span>Occupancy remains</span>
                  <strong>
                    <StatusPill status={record.occupancy} />
                  </strong>
                </div>
              )}
            </div>
            {isHardDelete ? (
              <div className="preserve-notice">
                <AlertTriangle size={15} />
                <span>
                  Only this archived record will be deleted. No related records will be cascade
                  deleted.
                </span>
              </div>
            ) : isRemove ? (
              <div className="preserve-notice">
                <Info size={15} />
                <span>
                  This removes the record from the active branch while preserving related historical
                  records.
                </span>
              </div>
            ) : null}
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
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
                {isSaving ? null : isDestructive ? <Trash2 size={15} /> : <Check size={15} />}
                {isSaving
                  ? 'Saving...'
                  : isHardDelete
                    ? 'Delete permanently'
                    : isRemove
                      ? 'Confirm removal'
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
}
=======
    setError('');
    setReview(true);
  };
  return <div className="modal-backdrop" role="presentation" onMouseDown={(event) => {
    if (event.target === event.currentTarget)
      onCancel();
  }}><section className="workflow-dialog" role="dialog" aria-modal="true" aria-labelledby="workflow-title"><div className="dialog-header"><div className={`dialog-heading-icon ${isRemove ? 'danger-heading' : 'warning-heading'}`}>{isRemove ? <Trash2 size={17} /> : <ShieldAlert size={18} />}</div><div><span className="eyebrow">{isRemove ? 'RECORD REMOVAL' : 'STATUS CHANGE'}</span><h2 id="workflow-title">{review ? 'Confirm your changes' : isRemove ? `Remove ${label.toLowerCase()}` : `Change ${label.toLowerCase()} status`}</h2></div><button className="dialog-close icon-button" onClick={onCancel} aria-label="Close"><X size={18} /></button></div>{blocker ? <div className="dialog-body workflow-body"><div className="dependency-alert"><AlertTriangle size={18} /><div><strong>Action blocked by dependencies</strong><span>{blocker}</span></div></div><div className="workflow-record"><span>{record.code}</span><strong>{record.name}</strong><small>{label}{" \u00B7 "}{record.status}</small></div><div className="dialog-actions"><button className="secondary-button" onClick={onCancel}>Close</button></div></div> : !review ? <div className="dialog-body workflow-body"><div className="workflow-record"><div><span>RECORD</span><strong>{record.code}</strong></div><div><span>NAME</span><strong>{record.name}</strong></div><div><span>TYPE</span><strong>{label}</strong></div><div><span>CONFIGURATION</span><strong><StatusPill status={record.status} /></strong></div>{kind === 'bed' && <div><span>OCCUPANCY</span><strong><StatusPill status={record.occupancy} /></strong></div>}{!isRemove && <div><span>NEW STATUS</span><strong><StatusPill status={newStatus} /></strong></div>}</div><label className="form-field"><span>{isRemove ? 'Removal reason' : 'Reason for status change'}<i>Required</i></span><textarea autoFocus value={reason} onChange={(event) => { setReason(event.target.value); setError(''); }} placeholder={isRemove ? 'Why does this record need to be removed?' : 'Enter the reason for this status change'} rows={3} /></label>{isRemove && <label className="acknowledgement"><input type="checkbox" checked={acknowledged} onChange={(event) => setAcknowledged(event.target.checked)} /><span>I understand that historical references are preserved and related records will not be deleted.</span></label>}{!isRemove && <div className="workflow-info"><Info size={15} /><span>Occupancy status is separate and will not be changed by this action.</span></div>}{error && <div className="form-error" role="alert">{error}</div>}<div className="dialog-actions"><button className="secondary-button" onClick={onCancel}>Cancel</button><button className={`primary-button ${isRemove ? 'danger-button' : ''}`} onClick={goToReview}>{isRemove ? 'Review removal' : 'Review changes'}<ArrowLeft size={14} className="arrow-turn" /></button></div></div> : <div className="dialog-body workflow-body"><div className={`review-callout ${isRemove ? 'review-danger' : ''}`}><Check size={16} /><span>{isRemove ? 'Review the record and reason before final removal.' : 'Review the proposed status change before confirming.'}</span></div><div className="workflow-review-grid"><div><span>Record</span><strong>{record.code}{" \u00B7 "}{record.name}</strong></div><div><span>Configuration status</span><strong>{record.status}{" "}<b className="review-arrow">{"\u2192"}</b>{" "}{isRemove ? 'Remove' : newStatus}</strong></div><div><span>{isRemove ? 'Removal' : 'Change'}{" reason"}</span><strong className="reason-review">{reason.trim()}</strong></div>{kind === 'bed' && <div><span>Occupancy remains</span><strong><StatusPill status={record.occupancy} /></strong></div>}</div>{isRemove && <div className="preserve-notice"><Info size={15} /><span>Removal affects only this static preview. No production or historical data is connected.</span></div>}<div className="dialog-actions"><button className="secondary-button" onClick={() => setReview(false)}><ArrowLeft size={15} />{" Back"}</button><button className={`primary-button ${isRemove ? 'danger-button' : ''}`} disabled={!canConfirm} onClick={onConfirm}>{isRemove ? <Trash2 size={15} /> : <Check size={15} />}{isRemove ? 'Confirm removal' : 'Confirm status change'}</button></div></div>}</section></div>;
}
function StatusPill({ status }) { return <span className={`status-pill status-${status.toLowerCase()}`}><span className="status-dot" />{status}</span>; }
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

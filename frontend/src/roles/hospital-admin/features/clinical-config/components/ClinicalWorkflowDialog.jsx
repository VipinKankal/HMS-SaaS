'use client';

import { useState } from 'react';
import { X, Info, Check, Trash2, ArrowLeft, ShieldAlert, AlertTriangle } from 'lucide-react';

export function ClinicalWorkflowDialog({
  action,
  record,
  recordType,
  blocker,
  onCancel,
  onConfirm,
}) {
  const [reason, setReason] = useState('');
  const [acknowledged, setAcknowledged] = useState(false);
  const [review, setReview] = useState(false);
  const [error, setError] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const isLive = Boolean(record.isLive);
  const isRemove = action === 'remove';
  const recordLabel = recordType === 'ipd-packages' ? 'package' : 'package category';
  const newStatus = record.status === 'Active' ? 'Inactive' : 'Active';
  const canConfirm = isLive || (reason.trim().length >= 4 && (!isRemove || acknowledged));
  const goToReview = () => {
    if (!isLive && reason.trim().length < 4) {
      setError('Enter a reason with at least four characters.');
      return;
    }
    if (isRemove && !isLive && !acknowledged) {
      setError('Acknowledge the preview-data notice to continue.');
      return;
    }
    setError('');
    setReview(true);
  };
  const confirmAction = async () => {
    setError('');
    setIsSaving(true);
    try {
      await onConfirm();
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
          <div className={`dialog-heading-icon ${isRemove ? 'danger-heading' : 'warning-heading'}`}>
            {isRemove ? <Trash2 size={17} /> : <ShieldAlert size={18} />}
          </div>
          <div>
            <span className="eyebrow">
              {isRemove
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
              {!isRemove && (
                <div>
                  <span>PROPOSED STATUS</span>
                  <strong>
                    <StatusPill status={newStatus} />
                  </strong>
                </div>
              )}
            </div>
            {!isLive && (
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
                      ? 'Why should this preview record be removed?'
                      : 'Enter a reason for this status change'
                  }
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
            {isLive ? (
              <div className="workflow-info">
                <Info size={15} />
                <span>
                  {isRemove
                    ? recordType === 'ipd-packages'
                      ? 'Archiving hides this package from the branch list while preserving its historical record.'
                      : 'Archiving hides this category from the branch list; existing package references are retained.'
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
                className={`primary-button ${isRemove ? 'danger-button' : ''}`}
                onClick={goToReview}
                disabled={isSaving}
              >
                {isRemove ? (isLive ? 'Review archive' : 'Review removal') : 'Review changes'}
                <ArrowLeft size={14} className="arrow-turn" />
              </button>
            </div>
          </div>
        ) : (
          <div className="dialog-body workflow-body">
            <div className={`review-callout ${isRemove ? 'review-danger' : ''}`}>
              <Check size={16} />
              <span>
                {isRemove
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
                  {record.status} <b className="review-arrow">{'\u2192'}</b>{' '}
                  {isRemove ? 'Remove' : newStatus}
                </strong>
              </div>
              {!isLive && (
                <div>
                  <span>
                    {isRemove ? 'Removal' : 'Change'}
                    {' reason'}
                  </span>
                  <strong className="reason-review">{reason.trim()}</strong>
                </div>
              )}
            </div>
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="preserve-notice">
              <Info size={15} />
              <span>
                {isLive
                  ? isRemove
                    ? recordType === 'ipd-packages'
                      ? 'The package is soft-archived; its historical definition is retained.'
                      : 'Archiving does not remove existing package references.'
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
                className={`primary-button ${isRemove ? 'danger-button' : ''}`}
                disabled={!canConfirm}
                onClick={confirmAction}
              >
                {isRemove ? <Trash2 size={15} /> : <Check size={15} />}
                {isSaving
                  ? 'Saving...'
                  : isRemove
                    ? isLive
                      ? `Archive ${recordType === 'ipd-packages' ? 'package' : 'category'}`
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
}

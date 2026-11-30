'use client';

import { useState, useEffect } from 'react';
import { X, Check, UserRoundX, ShieldCheck, AlertTriangle } from 'lucide-react';

import { fullName } from '../../../lib/staff-management-data';

export function StaffWorkflowDialog({ action, member, onCancel, onConfirm }) {
  const [acknowledged, setAcknowledged] = useState(false);
  const [reason, setReason] = useState('');
<<<<<<< HEAD
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const isRemoval = action === 'remove';
  const nextStatus = member.status === 'Active' ? 'Inactive' : 'Active';

  useEffect(() => {
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onCancel();
=======
  const isRemoval = action === 'remove';
  const nextStatus = member.status === 'Active' ? 'Inactive' : 'Active';
  useEffect(() => {
    const handleKeyDown = (event) => {
      if (event.key === 'Escape')
        onCancel();
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onCancel]);
<<<<<<< HEAD

  const confirm = async () => {
    setSaving(true);
    setError('');
    try {
      await onConfirm(reason);
    } catch (requestError) {
      setError(requestError.message || 'Unable to update this staff member.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCancel();
      }}
    >
      <section
        className="workflow-dialog staff-workflow-dialog"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="staff-workflow-title"
        aria-describedby="staff-workflow-description"
      >
        <div className="dialog-header">
          <span className={`dialog-heading-icon ${isRemoval ? 'danger-heading' : 'warning-heading'}`}>
            {isRemoval ? <UserRoundX size={17} /> : <ShieldCheck size={17} />}
          </span>
          <div>
            <h2 id="staff-workflow-title">
              {isRemoval
                ? 'Revoke staff access?'
                : nextStatus === 'Active'
                  ? 'Reactivate staff?'
                  : 'Deactivate staff?'}
            </h2>
            <p className="staff-dialog-subtitle">
              {member.staffId} {'\u00B7'} {fullName(member)}
            </p>
          </div>
          <button className="icon-button dialog-close" onClick={onCancel} aria-label="Close confirmation">
            <X size={17} />
          </button>
        </div>
        <div className="dialog-body workflow-body staff-workflow-body">
          <div
            id="staff-workflow-description"
            className={isRemoval ? 'dependency-alert' : 'workflow-info'}
          >
            {isRemoval ? <AlertTriangle size={16} /> : <ShieldCheck size={15} />}
            <span>
              {isRemoval
                ? 'This retains the staff record, marks employment inactive, and revokes account access.'
                : `This changes employment status from ${member.status} to ${nextStatus}. The API may also update account access.`}
            </span>
          </div>
          <div className="workflow-record">
            <div>
              <span>Staff member</span>
              <strong>{fullName(member)}</strong>
            </div>
            <div>
              <span>Role</span>
              <strong>{member.role}</strong>
            </div>
            <div>
              <span>Current status</span>
              <span className={`status-pill status-${member.status.toLowerCase()}`}>
                <span className="status-dot" />
                {member.status}
              </span>
            </div>
            <div>
              <span>Next status</span>
              {isRemoval ? (
                <strong className="staff-removed-text">Inactive / access disabled</strong>
              ) : (
                <span className={`status-pill status-${nextStatus.toLowerCase()}`}>
                  <span className="status-dot" />
                  {nextStatus}
                </span>
              )}
            </div>
          </div>
          <label className="form-field staff-form-field">
            <span>
              Reason <i>Required</i>
            </span>
            <textarea
              rows={3}
              maxLength={500}
              required
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Enter a reason for this change..."
            />
          </label>
          {isRemoval && (
            <label className="acknowledgement">
              <input
                type="checkbox"
                checked={acknowledged}
                onChange={(event) => setAcknowledged(event.target.checked)}
              />
              <span>I understand access will be revoked and the staff record will be retained.</span>
            </label>
          )}
          {error && (
            <div className="form-error" role="alert">
              {error}
            </div>
          )}
          <div className="dialog-actions">
            <button type="button" className="secondary-button" onClick={onCancel} disabled={saving}>
              Cancel
            </button>
            <button
              type="button"
              className={`primary-button ${isRemoval ? 'danger-button' : ''}`}
              disabled={saving || !reason.trim() || (isRemoval && !acknowledged)}
              onClick={confirm}
            >
              {saving
                ? 'Saving…'
                : isRemoval
                  ? 'Revoke access'
                  : nextStatus === 'Active'
                    ? 'Reactivate staff'
                    : 'Deactivate staff'}
              {!isRemoval && !saving && <Check size={14} />}
            </button>
          </div>
        </div>
      </section>
    </div>
  );
=======
  return <div className="modal-backdrop" onMouseDown={(event) => {
    if (event.target === event.currentTarget)
      onCancel();
  }}><section className="workflow-dialog staff-workflow-dialog" role="alertdialog" aria-modal="true" aria-labelledby="staff-workflow-title" aria-describedby="staff-workflow-description"><div className="dialog-header"><span className={`dialog-heading-icon ${isRemoval ? 'danger-heading' : 'warning-heading'}`}>{isRemoval ? <UserRoundX size={17} /> : <ShieldCheck size={17} />}</span><div><h2 id="staff-workflow-title">{isRemoval ? 'Remove staff profile?' : nextStatus === 'Active' ? 'Reactivate staff?' : 'Deactivate staff?'}</h2><p className="staff-dialog-subtitle">{member.staffId}{" \u00B7 "}{fullName(member)}</p></div><button className="icon-button dialog-close" onClick={onCancel} aria-label="Close confirmation"><X size={17} /></button></div><div className="dialog-body workflow-body staff-workflow-body"><div id="staff-workflow-description" className={isRemoval ? 'dependency-alert' : 'workflow-info'}>{isRemoval ? <AlertTriangle size={16} /> : <ShieldCheck size={15} />}<span>{isRemoval ? 'This profile will be marked removed and hidden from the current staff directory. This change affects only this preview session.' : `This will change the local preview status from ${member.status} to ${nextStatus}. No account access or external record will be changed.`}</span></div><div className="workflow-record"><div><span>Staff member</span><strong>{fullName(member)}</strong></div><div><span>Role</span><strong>{member.role}</strong></div><div><span>Current status</span><span className={`status-pill status-${member.status.toLowerCase()}`}><span className="status-dot" />{member.status}</span></div><div><span>Next status</span>{isRemoval ? <strong className="staff-removed-text">Removed</strong> : <span className={`status-pill status-${nextStatus.toLowerCase()}`}><span className="status-dot" />{nextStatus}</span>}</div></div>{isRemoval && <><label className="form-field staff-form-field"><span>{"Removal reason "}<i>Optional</i></span><textarea rows={3} maxLength={300} value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Add a reason for this prototype action..." /></label><label className="acknowledgement"><input type="checkbox" checked={acknowledged} onChange={(event) => setAcknowledged(event.target.checked)} /><span>I understand this is a local preview action and the profile will be marked removed, not deleted from a live system.</span></label></>}<div className="dialog-actions"><button className="secondary-button" onClick={onCancel}>Cancel</button><button className={`primary-button ${isRemoval ? 'danger-button' : ''}`} disabled={isRemoval && !acknowledged} onClick={() => onConfirm(reason)}>{isRemoval ? 'Mark removed' : nextStatus === 'Active' ? 'Reactivate staff' : 'Deactivate staff'}{!isRemoval && <Check size={14} />}</button></div></div></section></div>;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
}

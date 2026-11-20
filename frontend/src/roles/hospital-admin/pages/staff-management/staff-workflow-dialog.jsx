import { useState, useEffect } from 'react';
import { Check, AlertTriangle, X, UserRoundX, ShieldCheck } from 'lucide-react';
import { fullName } from '../../services/staff-management-data';
export function StaffWorkflowDialog({ action, member, onCancel, onConfirm }) {
  const [acknowledged, setAcknowledged] = useState(false);
  const [reason, setReason] = useState('');
  const isRemoval = action === 'remove';
  const nextStatus = member.status === 'Active' ? 'Inactive' : 'Active';
  useEffect(() => {
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onCancel();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onCancel]);
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCancel();
      }}
    >
      {
        <section
          className="workflow-dialog staff-workflow-dialog"
          role="alertdialog"
          aria-modal="true"
          aria-labelledby="staff-workflow-title"
          aria-describedby="staff-workflow-description"
        >
          {
            <div className="dialog-header">
              {
                <span
                  className={`dialog-heading-icon ${isRemoval ? 'danger-heading' : 'warning-heading'}`}
                >
                  {isRemoval ? <UserRoundX size={17} /> : <ShieldCheck size={17} />}
                </span>
              }
              {
                <div>
                  {
                    <h2 id="staff-workflow-title">
                      {isRemoval
                        ? 'Remove staff profile?'
                        : nextStatus === 'Active'
                          ? 'Reactivate staff?'
                          : 'Deactivate staff?'}
                    </h2>
                  }
                  {
                    <p className="staff-dialog-subtitle">
                      {member.staffId} · {fullName(member)}
                    </p>
                  }
                </div>
              }
              {
                <button
                  className="icon-button dialog-close"
                  onClick={onCancel}
                  aria-label="Close confirmation"
                >
                  {<X size={17} />}
                </button>
              }
            </div>
          }
          {
            <div className="dialog-body workflow-body staff-workflow-body">
              {
                <div
                  id="staff-workflow-description"
                  className={isRemoval ? 'dependency-alert' : 'workflow-info'}
                >
                  {isRemoval ? <AlertTriangle size={16} /> : <ShieldCheck size={15} />}
                  {
                    <span>
                      {isRemoval
                        ? 'This profile will be marked removed and hidden from the current staff directory. This change affects only this preview session.'
                        : `This will change the local preview status from ${member.status} to ${nextStatus}. No account access or external record will be changed.`}
                    </span>
                  }
                </div>
              }
              {
                <div className="workflow-record">
                  {
                    <div>
                      {<span>Staff member</span>}
                      {<strong>{fullName(member)}</strong>}
                    </div>
                  }
                  {
                    <div>
                      {<span>Role</span>}
                      {<strong>{member.role}</strong>}
                    </div>
                  }
                  {
                    <div>
                      {<span>Current status</span>}
                      {
                        <span className={`status-pill status-${member.status.toLowerCase()}`}>
                          {<span className="status-dot" />}
                          {member.status}
                        </span>
                      }
                    </div>
                  }
                  {
                    <div>
                      {<span>Next status</span>}
                      {isRemoval ? (
                        <strong className="staff-removed-text">Removed</strong>
                      ) : (
                        <span className={`status-pill status-${nextStatus.toLowerCase()}`}>
                          {<span className="status-dot" />}
                          {nextStatus}
                        </span>
                      )}
                    </div>
                  }
                </div>
              }
              {isRemoval && (
                <>
                  {
                    <label className="form-field staff-form-field">
                      {<span>Removal reason {<i>Optional</i>}</span>}
                      {
                        <textarea
                          rows={3}
                          maxLength={300}
                          value={reason}
                          onChange={(event) => setReason(event.target.value)}
                          placeholder="Add a reason for this prototype action..."
                        />
                      }
                    </label>
                  }
                  {
                    <label className="acknowledgement">
                      {
                        <input
                          type="checkbox"
                          checked={acknowledged}
                          onChange={(event) => setAcknowledged(event.target.checked)}
                        />
                      }
                      {
                        <span>
                          I understand this is a local preview action and the profile will be marked
                          removed, not deleted from a live system.
                        </span>
                      }
                    </label>
                  }
                </>
              )}
              {
                <div className="dialog-actions">
                  {
                    <button className="secondary-button" onClick={onCancel}>
                      Cancel
                    </button>
                  }
                  {
                    <button
                      className={`primary-button ${isRemoval ? 'danger-button' : ''}`}
                      disabled={isRemoval && !acknowledged}
                      onClick={() => onConfirm(reason)}
                    >
                      {isRemoval
                        ? 'Mark removed'
                        : nextStatus === 'Active'
                          ? 'Reactivate staff'
                          : 'Deactivate staff'}
                      {!isRemoval && <Check size={14} />}
                    </button>
                  }
                </div>
              }
            </div>
          }
        </section>
      }
    </div>
  );
}

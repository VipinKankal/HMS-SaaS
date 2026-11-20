'use client';

import { useMemo, useState } from 'react';
import {
  Building2,
  ChevronRight,
  ClipboardList,
  FilePlus2,
  Filter,
  FlaskConical,
  Search,
  ScanLine,
  ShieldCheck,
  Sparkles,
  Stethoscope,
  UserRound,
  UsersRound,
  X,
} from 'lucide-react';
import {
  fullName,
  initialStaff,
  rolePosition,
  staffRoles,
} from '../../services/staff-management-data';
import { StaffFormDialog } from './staff-form-dialog';
import { StaffProfilePanel } from './staff-profile-panel';
import { StaffWorkflowDialog } from './staff-workflow-dialog';
const roleIcons = {
  Doctor: Stethoscope,
  Receptionist: ClipboardList,
  'Lab staff': FlaskConical,
  'Radiology staff': ScanLine,
};
export function StaffManagement() {
  const [staff, setStaff] = useState(initialStaff);
  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('All roles');
  const [statusFilter, setStatusFilter] = useState('Current staff');
  const [selectedId, setSelectedId] = useState(null);
  const [formRecord, setFormRecord] = useState(undefined);
  const [workflow, setWorkflow] = useState(null);
  const [notice, setNotice] = useState('');
  const selectedMember = staff.find((member) => member.id === selectedId) ?? null;
  const activeCount = staff.filter((member) => member.status === 'Active').length;
  const inactiveCount = staff.filter((member) => member.status === 'Inactive').length;
  const removedCount = staff.filter((member) => member.status === 'Removed').length;
  const filteredStaff = useMemo(() => {
    const query = search.trim().toLowerCase();
    return staff.filter((member) => {
      const matchesQuery =
        !query ||
        [
          member.staffId,
          fullName(member),
          member.email,
          member.mobile,
          member.role,
          rolePosition(member),
        ]
          .join(' ')
          .toLowerCase()
          .includes(query);
      const matchesRole = roleFilter === 'All roles' || member.role === roleFilter;
      const matchesStatus =
        statusFilter === 'Current staff'
          ? member.status !== 'Removed'
          : statusFilter === 'All statuses' || member.status === statusFilter;
      return matchesQuery && matchesRole && matchesStatus;
    });
  }, [roleFilter, search, staff, statusFilter]);
  const showNotice = (message) => {
    setNotice(message);
    window.setTimeout(() => setNotice(''), 3400);
  };
  const saveStaff = (draft, invitationRequested) => {
    if (formRecord) {
      setStaff((current) =>
        current.map((member) =>
          member.id === formRecord.id
            ? {
                ...member,
                ...draft,
              }
            : member
        )
      );
      showNotice('Staff profile updated in this preview.');
    } else {
      const nextNumber =
        Math.max(0, ...staff.map((member) => Number(member.staffId.split('-').at(-1)) || 0)) + 1;
      const newMember = {
        ...draft,
        id: crypto.randomUUID(),
        staffId: `STF-${String(nextNumber).padStart(3, '0')}`,
        status: 'Active',
        invitationRequested,
      };
      setStaff((current) => [newMember, ...current]);
      showNotice(
        invitationRequested
          ? 'Staff profile added in this preview. No invitation was sent.'
          : 'Staff profile added in this preview.'
      );
    }
    setFormRecord(undefined);
  };
  const applyWorkflow = (reason) => {
    if (!workflow) return;
    const { action, member } = workflow;
    setStaff((current) =>
      current.map((item) =>
        item.id === member.id
          ? {
              ...item,
              status:
                action === 'remove' ? 'Removed' : item.status === 'Active' ? 'Inactive' : 'Active',
            }
          : item
      )
    );
    if (action === 'status') {
      showNotice(`${member.staffId} status changed in this preview.`);
    } else {
      setSelectedId(null);
      showNotice(
        reason.trim()
          ? `${member.staffId} marked removed in this preview. Removal reason stored only in this session.`
          : `${member.staffId} marked removed in this preview.`
      );
    }
    setWorkflow(null);
  };
  const resetFilters = () => {
    setSearch('');
    setRoleFilter('All roles');
    setStatusFilter('Current staff');
  };
  return (
    <div className="page-content staff-page">
      {
        <div className="breadcrumbs">
          {<span>Hospital Admin</span>}
          {<ChevronRight size={13} />}
          {<span>Staff & teams</span>}
          {<ChevronRight size={13} />}
          {<strong>Staff Management</strong>}
        </div>
      }
      {
        <section className="page-heading">
          {
            <div>
              {
                <div className="title-line">
                  {<h1>Staff Management</h1>}
                  {<span className="management-badge">{<ShieldCheck size={12} />} Management</span>}
                </div>
              }
              {<p>Manage staff profiles and role-specific information for this branch.</p>}
            </div>
          }
          {
            <button className="primary-button" onClick={() => setFormRecord(null)}>
              {<FilePlus2 size={16} />} Add staff
            </button>
          }
        </section>
      }
      {
        <div className="prototype-note">
          {<Sparkles size={14} />}
          {
            <span>
              {<strong>Static-data prototype</strong>}
              {<span className="note-divider">·</span>} Sample records only; changes reset when you
              leave. No API or invitation is connected.
            </span>
          }
        </div>
      }
      {
        <section className="summary-grid staff-summary-grid" aria-label="Staff summary">
          {
            <SummaryCard
              icon={<UsersRound size={17} />}
              label="Total staff"
              value={activeCount + inactiveCount}
              supporting="Current branch"
              tint="blue"
            />
          }
          {
            <SummaryCard
              icon={<ShieldCheck size={17} />}
              label="Active"
              value={activeCount}
              supporting="Current staff"
              tint="teal"
            />
          }
          {
            <SummaryCard
              icon={<UserRound size={17} />}
              label="Inactive"
              value={inactiveCount}
              supporting="Not in active roster"
              tint="violet"
            />
          }
          {
            <SummaryCard
              icon={<Building2 size={17} />}
              label="Removed"
              value={removedCount}
              supporting="Hidden from current list"
              tint="amber"
            />
          }
        </section>
      }
      {
        <section
          className="records-panel staff-records-panel"
          aria-labelledby="staff-directory-title"
        >
          {
            <div className="records-topline">
              {
                <div>
                  {<span className="eyebrow">BRANCH DIRECTORY</span>}
                  {<h2 id="staff-directory-title">Staff directory</h2>}
                </div>
              }
              {
                <span className="record-total">
                  {filteredStaff.length} {filteredStaff.length === 1 ? 'profile' : 'profiles'}
                </span>
              }
            </div>
          }
          {
            <div className="staff-role-filters" role="group" aria-label="Filter staff by role">
              {['All roles', ...staffRoles].map((role) => {
                const count =
                  role === 'All roles'
                    ? staff.filter((member) => member.status !== 'Removed').length
                    : staff.filter((member) => member.role === role && member.status !== 'Removed')
                        .length;
                return (
                  <button
                    type="button"
                    className={`staff-role-filter ${roleFilter === role ? 'is-active' : ''}`}
                    aria-pressed={roleFilter === role}
                    onClick={() => setRoleFilter(role)}
                  >
                    {role !== 'All roles' &&
                      (() => {
                        const Icon = roleIcons[role];
                        return <Icon size={14} />;
                      })()}
                    {<span>{role}</span>}
                    {<small>{count}</small>}
                  </button>
                );
              })}
            </div>
          }
          {
            <div className="filters-row staff-filters-row">
              {
                <label className="search-field">
                  {<Search size={16} />}
                  {<span className="sr-only">Search staff profiles</span>}
                  {
                    <input
                      value={search}
                      onChange={(event) => setSearch(event.target.value)}
                      placeholder="Search by name, ID, email, or mobile..."
                    />
                  }
                </label>
              }
              {
                <label className="filter-select">
                  {<Filter size={15} />}
                  {<span className="sr-only">Staff status</span>}
                  {
                    <select
                      value={statusFilter}
                      onChange={(event) => setStatusFilter(event.target.value)}
                    >
                      {<option>Current staff</option>}
                      {<option>All statuses</option>}
                      {<option>Active</option>}
                      {<option>Inactive</option>}
                      {<option>Removed</option>}
                    </select>
                  }
                </label>
              }
              {
                <button className="filter-reset" onClick={resetFilters}>
                  Reset
                </button>
              }
            </div>
          }
          {filteredStaff.length ? (
            <div className="table-scroll">
              {
                <table className="record-table staff-table">
                  {
                    <thead>
                      {
                        <tr>
                          {<th>Staff member</th>}
                          {<th>Role</th>}
                          {<th>Contact</th>}
                          {<th>Assignment</th>}
                          {<th>Status</th>}
                          {<th>{<span className="sr-only">Actions</span>}</th>}
                        </tr>
                      }
                    </thead>
                  }
                  {
                    <tbody>
                      {filteredStaff.map((member) => {
                        const Icon = roleIcons[member.role];
                        return (
                          <tr>
                            {
                              <td>
                                {
                                  <div className="record-primary">
                                    {
                                      <span
                                        className={`row-icon staff-row-icon staff-icon-${member.role.toLowerCase().replaceAll(' ', '-')}`}
                                      >
                                        {<Icon size={16} />}
                                      </span>
                                    }
                                    {
                                      <span>
                                        {<strong>{fullName(member)}</strong>}
                                        {<small>{member.staffId}</small>}
                                      </span>
                                    }
                                  </div>
                                }
                              </td>
                            }
                            {<td>{<span className="staff-role-label">{member.role}</span>}</td>}
                            {
                              <td>
                                {
                                  <div className="staff-contact">
                                    {<strong>{member.email}</strong>}
                                    {<small>{member.mobile}</small>}
                                  </div>
                                }
                              </td>
                            }
                            {
                              <td>
                                {
                                  <span className="staff-assignment" title={rolePosition(member)}>
                                    {rolePosition(member) || '—'}
                                  </span>
                                }
                              </td>
                            }
                            {<td>{<StatusPill status={member.status} />}</td>}
                            {
                              <td>
                                {
                                  <button
                                    className="view-action"
                                    onClick={() => setSelectedId(member.id)}
                                  >
                                    {<span>View profile</span>}
                                    {<ChevronRight size={14} />}
                                  </button>
                                }
                              </td>
                            }
                          </tr>
                        );
                      })}
                    </tbody>
                  }
                </table>
              }
            </div>
          ) : (
            <div className="empty-state">
              {<div className="empty-icon">{<Search size={20} />}</div>}
              {<strong>No staff profiles found</strong>}
              {
                <span>
                  {search || roleFilter !== 'All roles' || statusFilter !== 'Current staff'
                    ? 'Try another search or reset the filters.'
                    : 'Add a staff profile to get started.'}
                </span>
              }
              {
                <button className="secondary-button" onClick={resetFilters}>
                  Reset filters
                </button>
              }
            </div>
          )}
          {
            <div className="table-footer">
              {
                <span>
                  Showing {<strong>{filteredStaff.length}</strong>} of{' '}
                  {
                    <strong>
                      {
                        staff.filter((member) =>
                          statusFilter === 'All statuses'
                            ? true
                            : statusFilter === 'Current staff'
                              ? member.status !== 'Removed'
                              : member.status === statusFilter
                        ).length
                      }
                    </strong>
                  }{' '}
                  profiles
                </span>
              }
              {<span className="static-caption">Sample data · local preview only</span>}
            </div>
          }
        </section>
      }
      {
        <footer className="page-footer">
          {<span>Careflow Hospital Administration</span>}
          {<span>Staff Management {<i>·</i>} Static prototype</span>}
        </footer>
      }
      {notice && (
        <div className="toast-message" role="status">
          {<span className="toast-check">✓</span>}
          {notice}
          {
            <button onClick={() => setNotice('')} aria-label="Dismiss notification">
              {<X size={15} />}
            </button>
          }
        </div>
      )}
      {selectedMember && (
        <StaffProfilePanel
          member={selectedMember}
          onClose={() => setSelectedId(null)}
          onEdit={() => setFormRecord(selectedMember)}
          onStatus={() =>
            setWorkflow({
              action: 'status',
              member: selectedMember,
            })
          }
          onRemove={() =>
            setWorkflow({
              action: 'remove',
              member: selectedMember,
            })
          }
        />
      )}
      {formRecord !== undefined && (
        <StaffFormDialog
          existing={formRecord ?? undefined}
          onCancel={() => setFormRecord(undefined)}
          onSave={saveStaff}
        />
      )}
      {workflow && (
        <StaffWorkflowDialog
          action={workflow.action}
          member={workflow.member}
          onCancel={() => setWorkflow(null)}
          onConfirm={applyWorkflow}
        />
      )}
    </div>
  );
}
function SummaryCard({ icon, label, value, supporting, tint }) {
  return (
    <article className="summary-card">
      {<div className={`summary-icon tint-${tint}`}>{icon}</div>}
      {
        <div className="summary-copy">
          {<span>{label}</span>}
          {<strong>{value}</strong>}
          {<small>{supporting}</small>}
        </div>
      }
      {
        <div className="summary-spark" aria-hidden="true">
          {<span />}
          {<span />}
          {<span />}
          {<span />}
          {<span />}
        </div>
      }
    </article>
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

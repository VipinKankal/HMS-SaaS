'use client';

<<<<<<< HEAD
import { useRef, useMemo, useState, useEffect, useCallback } from 'react';
import {
  X,
  Filter,
  Search,
  ScanLine,
  Sparkles,
  Building2,
  FilePlus2,
  UserRound,
  UsersRound,
  ShieldCheck,
  Stethoscope,
  ChevronRight,
  FlaskConical,
  ClipboardList,
} from 'lucide-react';
=======
import { useMemo, useState } from 'react';
import { X, Filter, Search, ScanLine, Sparkles, Building2, FilePlus2, UserRound, UsersRound, ShieldCheck, Stethoscope, ChevronRight, FlaskConical, ClipboardList, } from 'lucide-react';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

import { StaffFormDialog } from './components/StaffFormDialog';
import { StaffProfilePanel } from './components/StaffProfilePanel';
import { StaffWorkflowDialog } from './components/StaffWorkflowDialog';
<<<<<<< HEAD
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';
import { fullName, staffRoles, rolePosition } from '../../lib/staff-management-data';
import {
  createStaff,
  removeStaff,
  updateStaff,
  getStaffProfile,
  getStaffDirectory,
  changeStaffEmploymentStatus,
} from './services/staffApi';
=======
import { fullName, staffRoles, initialStaff, rolePosition, } from '../../lib/staff-management-data';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

const roleIcons = {
  Doctor: Stethoscope,
  Receptionist: ClipboardList,
  'Lab staff': FlaskConical,
  'Radiology staff': ScanLine,
};
export function StaffManagement() {
<<<<<<< HEAD
  const [staff, setStaff] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [page, setPage] = useState(0);
  const [pageCount, setPageCount] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [profileDetails, setProfileDetails] = useState(null);
  const [profileError, setProfileError] = useState('');
=======
  const [staff, setStaff] = useState(initialStaff);
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('All roles');
  const [statusFilter, setStatusFilter] = useState('Current staff');
  const [selectedId, setSelectedId] = useState(null);
  const [formRecord, setFormRecord] = useState(undefined);
  const [workflow, setWorkflow] = useState(null);
  const [notice, setNotice] = useState('');
<<<<<<< HEAD
  const loadSequence = useRef(0);
  const activeCount = staff.filter((member) => member.status === 'Active').length;
  const inactiveCount = staff.filter((member) => member.status === 'Inactive').length;
  const disabledCount = staff.filter((member) => member.accountStatus === 'Disabled').length;
  const selectedMember = staff.find((member) => member.id === selectedId) ?? null;
  const displayedMember =
    profileDetails?.id === selectedId ? { ...selectedMember, ...profileDetails } : selectedMember;

  const loadStaff = useCallback(async () => {
    const sequence = ++loadSequence.current;
    try {
      setLoading(true);
      setLoadError('');
      const result = await getStaffDirectory({
        page,
        size: 20,
        query: search.trim(),
        status: ['Active', 'Inactive'].includes(statusFilter) ? statusFilter.toUpperCase() : undefined,
        roleCode:
          roleFilter !== 'All roles'
            ? {
                Doctor: 'DOCTOR',
                Receptionist: 'RECEPTIONIST',
                'Lab staff': 'LABORATORY_STAFF',
                'Radiology staff': 'RADIOLOGY_STAFF',
              }[roleFilter]
            : undefined,
      });
      if (sequence === loadSequence.current) {
        setStaff(Array.isArray(result) ? result : result?.content ?? []);
        setPageCount(result?.totalPages ?? 0);
        setTotalElements(result?.totalElements ?? result?.content?.length ?? 0);
      }
    } catch (error) {
      if (sequence === loadSequence.current) {
        setLoadError(error.message || 'Unable to load staff directory.');
      }
    } finally {
      if (sequence === loadSequence.current) setLoading(false);
    }
  }, [page, roleFilter, search, statusFilter]);

  useEffect(() => {
    const timer = window.setTimeout(loadStaff, 250);
    return () => window.clearTimeout(timer);
  }, [loadStaff]);

  useEffect(() => {
    if (!selectedId) {
      setProfileDetails(null);
      setProfileError('');
      return undefined;
    }
    let cancelled = false;
    setProfileDetails(null);
    setProfileError('');
    getStaffProfile(selectedId)
      .then((profile) => {
        if (!cancelled) setProfileDetails(profile);
      })
      .catch((error) => {
        if (!cancelled) setProfileError(error.message || 'Unable to load staff profile details.');
      });
    return () => {
      cancelled = true;
    };
  }, [selectedId]);

  const filteredStaff = useMemo(() => {
    const query = search.trim().toLowerCase();
    return staff.filter((member) => {
      const matchesQuery =
        !query ||
        [
          member.staffId,
          fullName(member),
          member.email,
        ]
          .join(' ')
          .toLowerCase()
          .includes(query);
      const matchesRole = roleFilter === 'All roles' || member.role === roleFilter;
      const matchesStatus =
        statusFilter === 'All statuses' ||
        statusFilter === 'Current staff' ||
        member.status === statusFilter;
=======
  const selectedMember = staff.find((member) => member.id === selectedId) ?? null;
  const activeCount = staff.filter((member) => member.status === 'Active').length;
  const inactiveCount = staff.filter((member) => member.status === 'Inactive').length;
  const removedCount = staff.filter((member) => member.status === 'Removed').length;
  const filteredStaff = useMemo(() => {
    const query = search.trim().toLowerCase();
    return staff.filter((member) => {
      const matchesQuery = !query || [member.staffId, fullName(member), member.email, member.mobile, member.role, rolePosition(member)]
        .join(' ').toLowerCase().includes(query);
      const matchesRole = roleFilter === 'All roles' || member.role === roleFilter;
      const matchesStatus = statusFilter === 'Current staff'
        ? member.status !== 'Removed'
        : statusFilter === 'All statuses' || member.status === statusFilter;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
      return matchesQuery && matchesRole && matchesStatus;
    });
  }, [roleFilter, search, staff, statusFilter]);
  const showNotice = (message) => {
    setNotice(message);
    window.setTimeout(() => setNotice(''), 3400);
  };
<<<<<<< HEAD
  const refreshProfile = async (staffId) => {
    try {
      const profile = await getStaffProfile(staffId);
      if (selectedId === staffId) {
        setProfileDetails(profile);
        setProfileError('');
      }
    } catch (error) {
      if (selectedId === staffId) {
        setProfileDetails(null);
        setProfileError(error.message || 'Unable to refresh staff profile details.');
      }
    }
  };
  const openEdit = async () => {
    const staffId = selectedId;
    if (!staffId) return;
    let profile = profileDetails?.id === staffId ? profileDetails : null;
    if (!profile) {
      try {
        profile = await getStaffProfile(staffId);
        if (selectedId !== staffId) return;
        setProfileDetails(profile);
        setProfileError('');
      } catch (error) {
        if (selectedId === staffId) {
          setProfileError(error.message || 'Unable to load address for editing.');
        }
        return;
      }
    }
    setFormRecord(profile);
  };
  const saveStaff = async (draft, invitationRequested, requestKey) => {
    if (formRecord) {
      await updateStaff(formRecord.id, draft);
      await loadStaff();
      if (selectedId === formRecord.id) await refreshProfile(formRecord.id);
      showNotice('Staff profile updated.');
    } else {
      await createStaff(draft, invitationRequested, requestKey);
      if (page === 0) await loadStaff();
      else setPage(0);
      showNotice(
        invitationRequested
          ? 'Staff profile created and invitation requested.'
          : 'Staff profile created. No invitation was sent.'
      );
    }
    setFormRecord(undefined);
  };
  const applyWorkflow = async (reason) => {
    if (!workflow) return;
    const { action, member } = workflow;
    if (action === 'remove') {
      await removeStaff(member.id, reason);
    } else {
      await changeStaffEmploymentStatus(
        member.id,
        member.status === 'Active' ? 'INACTIVE' : 'ACTIVE',
        reason,
        member
      );
    }
    await loadStaff();
    if (action === 'status') {
      if (selectedId === member.id) await refreshProfile(member.id);
      showNotice(`${member.staffId} employment status updated.`);
    } else {
      setSelectedId(null);
      showNotice(`${member.staffId} access revoked and profile marked inactive.`);
=======
  const saveStaff = (draft, invitationRequested) => {
    if (formRecord) {
      setStaff((current) => current.map((member) => member.id === formRecord.id
        ? { ...member, ...draft }
        : member));
      showNotice('Staff profile updated in this preview.');
    }
    else {
      const nextNumber = Math.max(0, ...staff.map((member) => Number(member.staffId.split('-').at(-1)) || 0)) + 1;
      const newMember = {
        ...draft,
        id: crypto.randomUUID(),
        staffId: `STF-${String(nextNumber).padStart(3, '0')}`,
        status: 'Active',
        invitationRequested,
      };
      setStaff((current) => [newMember, ...current]);
      showNotice(invitationRequested
        ? 'Staff profile added in this preview. No invitation was sent.'
        : 'Staff profile added in this preview.');
    }
    setFormRecord(undefined);
  };
  const applyWorkflow = (reason) => {
    if (!workflow)
      return;
    const { action, member } = workflow;
    setStaff((current) => current.map((item) => item.id === member.id
      ? { ...item, status: action === 'remove' ? 'Removed' : item.status === 'Active' ? 'Inactive' : 'Active' }
      : item));
    if (action === 'status') {
      showNotice(`${member.staffId} status changed in this preview.`);
    }
    else {
      setSelectedId(null);
      showNotice(reason.trim()
        ? `${member.staffId} marked removed in this preview. Removal reason stored only in this session.`
        : `${member.staffId} marked removed in this preview.`);
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    }
    setWorkflow(null);
  };
  const resetFilters = () => {
    setSearch('');
    setRoleFilter('All roles');
    setStatusFilter('Current staff');
<<<<<<< HEAD
    setPage(0);
  };
  return (
    <div className="page-content staff-page">
      <div className="breadcrumbs">
        <span>Hospital Admin</span>
        <ChevronRight size={13} />
        <span>Staff & teams</span>
        <ChevronRight size={13} />
        <strong>Staff Management</strong>
      </div>
      <section className="page-heading">
        <div>
          <div className="title-line">
            <h1>Staff Management</h1>
            <span className="management-badge">
              <ShieldCheck size={12} />
              {' Management'}
            </span>
          </div>
          <p>Manage staff profiles and role-specific information for this branch.</p>
        </div>
        <button className="primary-button" onClick={() => setFormRecord(null)}>
          <FilePlus2 size={16} />
          {' Add staff'}
        </button>
      </section>
      <div className="prototype-note">
        <Sparkles size={14} />
        <span>
          <strong>Connected staff directory</strong>
          <span className="note-divider">{'\u00B7'}</span>
          {' Changes are saved to the hospital staff API.'}
        </span>
      </div>
      <section className="summary-grid staff-summary-grid" aria-label="Staff summary">
        <SummaryCard
          icon={<UsersRound size={17} />}
          label="Total staff"
          value={staff.length}
          supporting="On this page"
          tint="blue"
        />
        <SummaryCard
          icon={<ShieldCheck size={17} />}
          label="Active"
          value={activeCount}
          supporting="On this page"
          tint="teal"
        />
        <SummaryCard
          icon={<UserRound size={17} />}
          label="Inactive"
          value={inactiveCount}
          supporting="On this page"
          tint="violet"
        />
        <SummaryCard
          icon={<Building2 size={17} />}
          label="Access disabled"
          value={disabledCount}
          supporting="Unable to sign in"
          tint="amber"
        />
      </section>
      <section
        className="records-panel staff-records-panel"
        aria-labelledby="staff-directory-title"
      >
        <div className="records-topline">
          <div>
            <span className="eyebrow">BRANCH DIRECTORY</span>
            <h2 id="staff-directory-title">Staff directory</h2>
          </div>
          <span className="record-total">
            {filteredStaff.length} {filteredStaff.length === 1 ? 'profile' : 'profiles'}
          </span>
        </div>
        <div className="staff-role-filters">
          <PopupFilterMenu
            ariaLabel="Filter staff by role"
            className="staff-role-filter-menu"
            label="Role"
            onChange={(role) => {
              setPage(0);
              setRoleFilter(role);
            }}
            options={['All roles', ...staffRoles].map((role) => ({
              value: role,
              label: role,
              count: role === 'All roles' ? staff.length : staff.filter((member) => member.role === role).length,
            }))}
            value={roleFilter}
          />
        </div>
        <div className="filters-row staff-filters-row">
          <label className="search-field">
            <Search size={16} />
            <span className="sr-only">Search staff profiles</span>
            <input
              value={search}
              onChange={(event) => {
                setPage(0);
                setSearch(event.target.value);
              }}
              placeholder="Search by name, ID, or email..."
            />
          </label>
          <PopupFilterMenu
            ariaLabel="Staff status"
            className="filter-menu-button"
            label="Status"
            onChange={(status) => {
              setPage(0);
              setStatusFilter(status);
            }}
            options={['Current staff', 'All statuses', 'Active', 'Inactive'].map((status) => ({
              value: status,
              label: status,
            }))}
            startIcon={<Filter size={15} />}
            value={statusFilter}
          />
          <button type="button" className="filter-reset" onClick={resetFilters}>
            Reset
          </button>
        </div>
        {loading ? (
          <div className="empty-state" role="status">Loading staff directory…</div>
        ) : loadError ? (
          <div className="empty-state" role="alert">
            <strong>Staff directory could not be loaded</strong>
            <span>{loadError}</span>
            <button type="button" className="secondary-button" onClick={loadStaff}>
              Try again
            </button>
          </div>
        ) : filteredStaff.length ? (
          <div className="table-scroll">
            <table className="record-table staff-table">
              <thead>
                <tr>
                  <th>Staff member</th>
                  <th>Role</th>
                  <th>Contact</th>
                  <th>Assignment</th>
                  <th>Status</th>
                  <th>
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {filteredStaff.map((member) => {
                 const role = member.role || member.roleCode || '';
                 const Icon = roleIcons[role] || UsersRound;
                 const roleClass = role.toLowerCase().replaceAll('_', '-').replaceAll(' ', '-');
                  return (
                    <tr key={member.id}>
                      <td>
                        <div className="record-primary">
                          <span
                            className={`row-icon staff-row-icon staff-icon-${roleClass}`}
                          >
                            <Icon size={16} />
                          </span>
                          <span>
                            <strong>{fullName(member)}</strong>
                            <small>{member.staffId}</small>
                          </span>
                        </div>
                      </td>
                      <td>
                        <span className="staff-role-label">{role || '_'}</span>
                      </td>
                      <td>
                        <div className="staff-contact">
                          <strong>{member.email}</strong>
                          <small>{member.mobile}</small>
                        </div>
                      </td>
                      <td>
                        <span className="staff-assignment" title={rolePosition(member)}>
                          {rolePosition(member) || '—'}
                        </span>
                      </td>
                      <td>
                        <StatusPill status={member.status} />
                      </td>
                      <td>
                        <button
                          type="button"
                          className="view-action"
                          onClick={() => setSelectedId(member.id)}
                        >
                          <span>View profile</span>
                          <ChevronRight size={14} />
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="empty-state">
            <div className="empty-icon">
              <Search size={20} />
            </div>
            <strong>No staff profiles found</strong>
            <span>
              {search || roleFilter !== 'All roles' || statusFilter !== 'Current staff'
                ? 'Try another search or reset the filters.'
                : 'Add a staff profile to get started.'}
            </span>
            <button type="button" className="secondary-button" onClick={resetFilters}>
              Reset filters
            </button>
          </div>
        )}
        <div className="table-footer">
          <span>
            {'Showing '}
            <strong>{filteredStaff.length}</strong>
            {' of '}
            <strong>{totalElements}</strong>
            {' profiles'}
          </span>
          <span className="static-caption">
            {pageCount ? `Page ${page + 1} of ${pageCount}` : 'Page 0 of 0'}
          </span>
          <div className="table-pagination">
            <button
              type="button"
              className="filter-reset"
              disabled={page === 0 || loading}
              onClick={() => setPage((current) => Math.max(0, current - 1))}
            >
              Previous
            </button>
            <button
              type="button"
              className="filter-reset"
              disabled={page + 1 >= pageCount || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              Next
            </button>
          </div>
        </div>
      </section>
      <footer className="page-footer">
        <span>Careflow Hospital Administration</span>
        <span>
          {'Staff Management '}
          <i>{'\u00B7'}</i>
          {' Connected to staff API'}
        </span>
      </footer>
      {notice && (
        <div className="toast-message" role="status">
          <span className="toast-check">{'\u2713'}</span>
          {notice}
          <button onClick={() => setNotice('')} aria-label="Dismiss notification">
            <X size={15} />
          </button>
        </div>
      )}
      {displayedMember && (
        <StaffProfilePanel
          member={displayedMember}
          error={profileError}
          onClose={() => setSelectedId(null)}
          onEdit={openEdit}
          onStatus={() => setWorkflow({ action: 'status', member: displayedMember })}
          onRemove={() => setWorkflow({ action: 'remove', member: displayedMember })}
        />
      )}
      {formRecord !== undefined && (
        <StaffFormDialog
          existing={formRecord ?? undefined}
          onCancel={() => setFormRecord(undefined)}
          onSave={saveStaff}
          key={formRecord?.id ?? 'new-staff'}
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
      <div className={`summary-icon tint-${tint}`}>{icon}</div>
      <div className="summary-copy">
        <span>{label}</span>
        <strong>{value}</strong>
        <small>{supporting}</small>
      </div>
      <div className="summary-spark" aria-hidden="true">
        <span />
        <span />
        <span />
        <span />
        <span />
      </div>
    </article>
  );
}
function StatusPill({ status }) {
  const normalizedStatus = status || 'Pending';
  const statusClass = normalizedStatus
    .toLowerCase()
    .replaceAll('_', '-')
    .replaceAll(' ', '-');

  return (
    <span className={`status-pill status-${statusClass}`}>
      <span className="status-dot" />
      {normalizedStatus.replaceAll('_', ' ')}
    </span>
  );
=======
  };
  return <div className="page-content staff-page"><div className="breadcrumbs"><span>Hospital Admin</span><ChevronRight size={13} /><span>Staff & teams</span><ChevronRight size={13} /><strong>Staff Management</strong></div><section className="page-heading"><div><div className="title-line"><h1>Staff Management</h1><span className="management-badge"><ShieldCheck size={12} />{" Management"}</span></div><p>Manage staff profiles and role-specific information for this branch.</p></div><button className="primary-button" onClick={() => setFormRecord(null)}><FilePlus2 size={16} />{" Add staff"}</button></section><div className="prototype-note"><Sparkles size={14} /><span><strong>Static-data prototype</strong><span className="note-divider">{"\u00B7"}</span>{" Sample records only; changes reset when you leave. No API or invitation is connected."}</span></div><section className="summary-grid staff-summary-grid" aria-label="Staff summary"><SummaryCard icon={<UsersRound size={17} />} label="Total staff" value={activeCount + inactiveCount} supporting="Current branch" tint="blue" /><SummaryCard icon={<ShieldCheck size={17} />} label="Active" value={activeCount} supporting="Current staff" tint="teal" /><SummaryCard icon={<UserRound size={17} />} label="Inactive" value={inactiveCount} supporting="Not in active roster" tint="violet" /><SummaryCard icon={<Building2 size={17} />} label="Removed" value={removedCount} supporting="Hidden from current list" tint="amber" /></section><section className="records-panel staff-records-panel" aria-labelledby="staff-directory-title"><div className="records-topline"><div><span className="eyebrow">BRANCH DIRECTORY</span><h2 id="staff-directory-title">Staff directory</h2></div><span className="record-total">{filteredStaff.length}{" "}{filteredStaff.length === 1 ? 'profile' : 'profiles'}</span></div><div className="staff-role-filters" role="group" aria-label="Filter staff by role">{['All roles', ...staffRoles].map((role) => {
    const count = role === 'All roles'
      ? staff.filter((member) => member.status !== 'Removed').length
      : staff.filter((member) => member.role === role && member.status !== 'Removed').length;
    return <button type="button" className={`staff-role-filter ${roleFilter === role ? 'is-active' : ''}`} aria-pressed={roleFilter === role} onClick={() => setRoleFilter(role)} key={role}>{role !== 'All roles' && (() => { const Icon = roleIcons[role]; return <Icon size={14} />; })()}<span>{role}</span><small>{count}</small></button>;
  })}</div><div className="filters-row staff-filters-row"><label className="search-field"><Search size={16} /><span className="sr-only">Search staff profiles</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search by name, ID, email, or mobile..." /></label><label className="filter-select"><Filter size={15} /><span className="sr-only">Staff status</span><select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}><option>Current staff</option><option>All statuses</option><option>Active</option><option>Inactive</option><option>Removed</option></select></label><button className="filter-reset" onClick={resetFilters}>Reset</button></div>{filteredStaff.length ? <div className="table-scroll"><table className="record-table staff-table"><thead><tr><th>Staff member</th><th>Role</th><th>Contact</th><th>Assignment</th><th>Status</th><th><span className="sr-only">Actions</span></th></tr></thead><tbody>{filteredStaff.map((member) => {
    const Icon = roleIcons[member.role];
    return <tr key={member.id}><td><div className="record-primary"><span className={`row-icon staff-row-icon staff-icon-${member.role.toLowerCase().replaceAll(' ', '-')}`}><Icon size={16} /></span><span><strong>{fullName(member)}</strong><small>{member.staffId}</small></span></div></td><td><span className="staff-role-label">{member.role}</span></td><td><div className="staff-contact"><strong>{member.email}</strong><small>{member.mobile}</small></div></td><td><span className="staff-assignment" title={rolePosition(member)}>{rolePosition(member) || '—'}</span></td><td><StatusPill status={member.status} /></td><td><button className="view-action" onClick={() => setSelectedId(member.id)}><span>View profile</span><ChevronRight size={14} /></button></td></tr>;
  })}</tbody></table></div> : <div className="empty-state"><div className="empty-icon"><Search size={20} /></div><strong>No staff profiles found</strong><span>{search || roleFilter !== 'All roles' || statusFilter !== 'Current staff' ? 'Try another search or reset the filters.' : 'Add a staff profile to get started.'}</span><button className="secondary-button" onClick={resetFilters}>Reset filters</button></div>}<div className="table-footer"><span>{"Showing "}<strong>{filteredStaff.length}</strong>{" of "}<strong>{staff.filter((member) => statusFilter === 'All statuses' ? true : statusFilter === 'Current staff' ? member.status !== 'Removed' : member.status === statusFilter).length}</strong>{" profiles"}</span><span className="static-caption">{"Sample data \u00B7 local preview only"}</span></div></section><footer className="page-footer"><span>Careflow Hospital Administration</span><span>{"Staff Management "}<i>{"\u00B7"}</i>{" Static prototype"}</span></footer>{notice && <div className="toast-message" role="status"><span className="toast-check">{"\u2713"}</span>{notice}<button onClick={() => setNotice('')} aria-label="Dismiss notification"><X size={15} /></button></div>}{selectedMember && <StaffProfilePanel member={selectedMember} onClose={() => setSelectedId(null)} onEdit={() => setFormRecord(selectedMember)} onStatus={() => setWorkflow({ action: 'status', member: selectedMember })} onRemove={() => setWorkflow({ action: 'remove', member: selectedMember })} />}{formRecord !== undefined && <StaffFormDialog existing={formRecord ?? undefined} onCancel={() => setFormRecord(undefined)} onSave={saveStaff} key={formRecord?.id ?? 'new-staff'} />}{workflow && <StaffWorkflowDialog action={workflow.action} member={workflow.member} onCancel={() => setWorkflow(null)} onConfirm={applyWorkflow} />}</div>;
}
function SummaryCard({ icon, label, value, supporting, tint }) {
  return <article className="summary-card"><div className={`summary-icon tint-${tint}`}>{icon}</div><div className="summary-copy"><span>{label}</span><strong>{value}</strong><small>{supporting}</small></div><div className="summary-spark" aria-hidden="true"><span /><span /><span /><span /><span /></div></article>;
}
function StatusPill({ status }) {
  return <span className={`status-pill status-${status.toLowerCase()}`}><span className="status-dot" />{status}</span>;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
}

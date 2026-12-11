import { useMemo, useState } from 'react';
import {
  X,
  Search,
  ScanLine,
  Building2,
  HeartPulse,
  UsersRound,
  ShieldCheck,
  Stethoscope,
  FlaskConical,
  ClipboardList,
} from 'lucide-react';

import PricingStats from '../services-pricing/common/PricingStats';
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';

const roleIcons = {
  Doctor: Stethoscope,
  Nurse: HeartPulse,
  Receptionist: ClipboardList,
  'Lab technician': FlaskConical,
  'Radiology technician': ScanLine,
  Pharmacist: Building2,
};

export default function OwnerStaffManagement({
  branch,
  branches = [],
  liveStaff = [],
  liveLoading = false,
}) {
  const branchNamesById = new Map(branches.map((item) => [String(item.id), item.name]));
  const staffMembers = liveLoading
    ? []
    : liveStaff.map((member) => {
        const roleCode = Array.isArray(member.roleCodes) ? member.roleCodes[0] : '';
        const branchNames = Array.isArray(member.branchIds)
          ? member.branchIds.map((id) => branchNamesById.get(String(id))).filter(Boolean)
          : [];
        const roleLabels = {
          DOCTOR: 'Doctor',
          RECEPTIONIST: 'Receptionist',
          LABORATORY_STAFF: 'Lab technician',
          RADIOLOGY_STAFF: 'Radiology technician',
          PHARMACIST: 'Pharmacist',
          NURSE: 'Nurse',
        };
        return {
          id: member.employeeCode || member.id,
          name: [member.firstName, member.lastName].filter(Boolean).join(' ') || 'Staff member',
          role: roleLabels[roleCode] || roleCode || 'Staff',
          department: member.departmentNames || 'General',
          branchNames,
          status: member.employmentStatus === 'ACTIVE'
            ? 'Active'
            : member.employmentStatus === 'ON_LEAVE'
              ? 'On leave'
              : 'Inactive',
          email: member.email || 'Not provided',
          phone: member.phone || 'Not provided',
          employment: String(member.employmentStatus || 'Not provided')
            .replaceAll('_', '-')
            .replace(/\b\w/g, (letter) => letter.toUpperCase()),
          joined: member.joiningDate || 'Not provided',
        };
      });
  const [query, setQuery] = useState('');
  const [branchFilter, setBranchFilter] = useState('All branches');
  const [roleFilter, setRoleFilter] = useState('All roles');
  const [statusFilter, setStatusFilter] = useState('All statuses');
  const [selectedMember, setSelectedMember] = useState(null);

  const branchStaff = useMemo(
    () => staffMembers.filter((member) => member.branchNames.includes(branch)),
    [staffMembers, branch]
  );
  const roles = [...new Set(staffMembers.map((member) => member.role))];
  const branchOptions = [...new Set([
    ...branches.map((item) => item.name),
    ...staffMembers.flatMap((member) => member.branchNames),
  ])];
  const filteredStaff = staffMembers.filter((member) => {
    const searchText =
      `${member.name} ${member.id} ${member.role} ${member.department} ${member.branchNames.join(' ')}`.toLowerCase();
    return (
      searchText.includes(query.toLowerCase()) &&
      (branchFilter === 'All branches' || member.branchNames.includes(branchFilter)) &&
      (roleFilter === 'All roles' || member.role === roleFilter) &&
      (statusFilter === 'All statuses' || member.status === statusFilter)
    );
  });
  const activeCount = branchStaff.filter((member) => member.status === 'Active').length;
  const leaveCount = branchStaff.filter((member) => member.status === 'On leave').length;
  const inactiveCount = branchStaff.filter((member) => member.status === 'Inactive').length;

  return (
    <>
      <PricingStats
        cards={[
          {
            icon: UsersRound,
            label: 'Total staff',
            value: String(branchStaff.length).padStart(2, '0'),
            note: `Across ${branch}`,
            tone: 'blue',
          },
          {
            icon: ShieldCheck,
            label: 'Active',
            value: String(activeCount).padStart(2, '0'),
            note: 'Currently assigned',
            tone: 'green',
          },
          {
            icon: HeartPulse,
            label: 'On leave',
            value: String(leaveCount).padStart(2, '0'),
            note: 'Current staff',
            tone: 'orange',
          },
          {
            icon: Building2,
            label: 'Inactive',
            value: String(inactiveCount).padStart(2, '0'),
            note: 'Not currently active',
            tone: 'violet',
          },
        ]}
      />
      <section className="panel doctor-directory owner-staff-directory">
        <div className="panel-header">
          <div>
            <h2>Staff directory</h2>
            <p>Read-only staff profiles and branch assignments</p>
          </div>
          <div className="panel-tools">
            <label className="table-search">
              <Search size={16} />
              <input
                type="search"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Search staff..."
                aria-label="Search staff"
              />
            </label>
            <PopupFilterMenu
              ariaLabel="Filter staff by branch"
              className="owner-staff-filter-button"
              label="Branch"
              menuClassName="owner-staff-filter-menu"
              onChange={setBranchFilter}
              options={['All branches', ...branchOptions].map((option) => ({
                value: option,
                label: option,
              }))}
              value={branchFilter}
            />
            <PopupFilterMenu
              ariaLabel="Filter staff by role"
              className="owner-staff-filter-button"
              label="Role"
              menuClassName="owner-staff-filter-menu"
              onChange={setRoleFilter}
              options={['All roles', ...roles].map((option) => ({
                value: option,
                label: option,
              }))}
              value={roleFilter}
            />
            <PopupFilterMenu
              ariaLabel="Filter staff by status"
              className="owner-staff-filter-button"
              label="Status"
              menuClassName="owner-staff-filter-menu"
              onChange={setStatusFilter}
              options={['All statuses', 'Active', 'On leave', 'Inactive'].map((option) => ({
                value: option,
                label: option,
              }))}
              value={statusFilter}
            />
          </div>
        </div>
        <div className="table-scroll">
          <table>
            <thead>
              <tr>
                <th>STAFF MEMBER</th>
                <th>ROLE</th>
                <th>DEPARTMENT</th>
                <th>BRANCH</th>
                <th>STATUS</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {filteredStaff.map((member) => {
                const RoleIcon = roleIcons[member.role] || UsersRound;
                return (
                  <tr key={member.id}>
                    <td>
                      <div className="record-name">
                        <div className="record-avatar">
                          <RoleIcon size={16} />
                        </div>
                        <div>
                          <b>{member.name}</b>
                          <span>{member.id}</span>
                        </div>
                      </div>
                    </td>
                    <td>{member.role}</td>
                    <td>{member.department}</td>
                    <td>{member.branchNames.join(', ') || 'Unassigned'}</td>
                    <td>
                      <StaffStatus status={member.status} />
                    </td>
                    <td>
                      <button
                        type="button"
                        className="manage-action"
                        aria-label={`View ${member.name} staff profile`}
                        onClick={() => setSelectedMember(member)}
                      >
                        View
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
          {!filteredStaff.length && (
            <div className="empty-state">
              <Search size={24} />
              <b>No staff found</b>
              <span>Try changing your search or filters.</span>
            </div>
          )}
        </div>
        <div className="table-footer">
          <span>
            Showing <b>{filteredStaff.length}</b> of <b>{staffMembers.length}</b> staff members
          </span>
          <span className="view-only-tag">
            <ShieldCheck size={13} />
            Read only
          </span>
        </div>
      </section>
      {selectedMember && (
        <div className="modal-backdrop" onClick={() => setSelectedMember(null)}>
          <section
            className="dialog details-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="owner-staff-profile-title"
            onClick={(event) => event.stopPropagation()}
          >
            <div className="dialog-head">
              <div>
                <span className="eyebrow">HOSPITAL OWNER · VIEW ONLY</span>
                <h2 id="owner-staff-profile-title">Staff profile</h2>
                <p>{selectedMember.name}</p>
              </div>
              <button
                className="icon-button"
                onClick={() => setSelectedMember(null)}
                aria-label="Close staff profile"
              >
                <X size={18} />
              </button>
            </div>
            <div className="detail-grid">
              <StaffDetail label="Staff ID" value={selectedMember.id} />
              <StaffDetail label="Role" value={selectedMember.role} />
              <StaffDetail label="Department" value={selectedMember.department} />
              <StaffDetail label="Branch" value={selectedMember.branchNames.join(', ') || 'Unassigned'} />
              <StaffDetail label="Status" value={selectedMember.status} />
              <StaffDetail label="Employment" value={selectedMember.employment} />
              <StaffDetail label="Official email" value={selectedMember.email} />
              <StaffDetail label="Phone" value={selectedMember.phone} />
              <StaffDetail label="Joining date" value={selectedMember.joined} />
            </div>
            <div className="dialog-actions">
              <button className="primary-button" onClick={() => setSelectedMember(null)}>
                Close profile
              </button>
            </div>
          </section>
        </div>
      )}
    </>
  );
}

function StaffStatus({ status }) {
  const statusClass =
    status === 'Active'
      ? 'status-priced'
      : status === 'Inactive'
        ? 'status-inactive'
        : 'status-unpriced';

  return (
    <span className={`status-pill ${statusClass}`}>
      <i />
      {status}
    </span>
  );
}

function StaffDetail({ label, value }) {
  return (
    <div className="detail-item">
      <span>{label}</span>
      <b>{value}</b>
    </div>
  );
}


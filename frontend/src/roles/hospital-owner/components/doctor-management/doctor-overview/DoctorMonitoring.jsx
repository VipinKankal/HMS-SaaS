import { useRef, useState, useEffect } from 'react';
import {
  X,
  Clock3,
  Search,
  Activity,
  Building2,
  HeartPulse,
  ChevronDown,
  ShieldCheck,
  ArrowUpRight,
} from 'lucide-react';

import PopupFilterMenu from '../../../../../components/common/PopupFilterMenu';

function StatCard({ icon: Icon, label, value, note, tone, trend }) {
  return (
    <div className="stat-card">
      <div className={`stat-icon stat-${tone}`}>
        <Icon size={18} />
      </div>
      <span className="stat-label">{label}</span>
      <div className="stat-value">
        {value}
        {trend && (
          <span className="trend">
            <ArrowUpRight size={15} />
          </span>
        )}
      </div>
      <div className="stat-note">{note}</div>
    </div>
  );
}
function Status({ status }) {
  return (
    <span className={`status-pill status-${status.toLowerCase()}`}>
      <i />
      {status}
    </span>
  );
}
function Detail({ label, value }) {
  return (
    <div className="detail-item">
      <span>{label}</span>
      <b>{value}</b>
    </div>
  );
}

function DoctorMonitoring({ branch, subTab = 'Doctor Overview', profileTab, setProfileTab, liveDoctors = [], liveLoading = false }) {
  const [doctor, setDoctor] = useState('');
  const [branchFilter, setBranchFilter] = useState('All branches');
  const [selectedDoctor, setSelectedDoctor] = useState('');
  const prototypeDoctorData = [
    {
      name: 'Dr. Aanya Mehta',
      code: 'DOC-1042',
      specialty: 'Cardiology',
      opd: 128,
      ipd: 24,
      status: 'On Duty',
      workload: 'High',
      initials: 'AM',
      color: 'violet',
      branch,
    },
    {
      name: 'Dr. Rohan Kapoor',
      code: 'DOC-1088',
      specialty: 'Orthopedics',
      opd: 96,
      ipd: 18,
      status: 'Available',
      workload: 'Normal',
      initials: 'RK',
      color: 'blue',
      branch,
    },
    {
      name: 'Dr. Mira Shah',
      code: 'DOC-1121',
      specialty: 'Pediatrics',
      opd: 74,
      ipd: 12,
      status: 'On Approved Leave',
      workload: 'Normal',
      initials: 'MS',
      color: 'rose',
      branch: 'Westside Branch',
    },
    {
      name: 'Dr. Arjun Nair',
      code: 'DOC-1157',
      specialty: 'Neurology',
      opd: 42,
      ipd: 8,
      status: 'Off Duty',
      workload: 'Low',
      initials: 'AN',
      color: 'amber',
      branch: 'City Center Branch',
    },
  ];
  const doctorData = liveLoading
    ? []
    : liveDoctors.length
      ? liveDoctors.map((doctor, index) => ({
          name: doctor.name || 'Doctor',
          code: `DOC-${String(doctor.doctorId).slice(0, 8).toUpperCase()}`,
          specialty: doctor.specialization || 'General',
          opd: Number(doctor.appointmentsToday || 0),
          ipd: Number(doctor.activeAdmissions || 0),
          status: String(doctor.status || '').toUpperCase() === 'ACTIVE' ? 'Available' : (doctor.status || 'Inactive'),
          workload: Number(doctor.completedVisits30d || 0) >= 100
            ? 'High'
            : Number(doctor.completedVisits30d || 0) >= 30
              ? 'Normal'
              : 'Low',
          initials: String(doctor.name || 'D').split(/\s+/).map((part) => part[0]).join('').slice(0, 2).toUpperCase(),
          color: ['violet', 'blue', 'rose', 'amber'][index % 4],
          branch,
          email: doctor.email,
          qualification: doctor.qualification,
          openQueueToday: doctor.openQueueToday,
          completedToday: doctor.completedToday,
          completedVisits30d: doctor.completedVisits30d,
        }))
      : [];
  const branchOptions = ['All branches', ...new Set([branch, 'Westside Branch', 'City Center Branch'])];
  const filteredDoctors = doctorData.filter((item) => {
    const matchesBranch = branchFilter === 'All branches' || item.branch === branchFilter;
    const matchesSearch = `${item.name} ${item.code} ${item.specialty}`
      .toLowerCase()
      .includes(doctor.trim().toLowerCase());
    return matchesBranch && matchesSearch;
  });
  const currentDoctor = doctorData.find((item) => item.code === selectedDoctor);
  const activeDoctorCount = doctorData.filter((item) =>
    String(item.status).toUpperCase() === 'ACTIVE' || item.status === 'Available'
  ).length;
  const onDutyCount = doctorData.filter((item) => item.status === 'On Duty' || item.status === 'Available').length;
  const leaveCount = doctorData.filter((item) => String(item.status).toLowerCase().includes('leave')).length;
  const totalAppointments = doctorData.reduce((sum, item) => sum + Number(item.opd || 0), 0);
  const totalAdmissions = doctorData.reduce((sum, item) => sum + Number(item.ipd || 0), 0);
  const profileDrawerRef = useRef(null);
  const profileTabs = [
    'Professional Information',
    'Employment & Branch Information',
    'Contact Information',
  ];

  useEffect(() => {
    const drawer = profileDrawerRef.current;
    if (selectedDoctor && drawer && !drawer.open) drawer.showModal();
  }, [selectedDoctor]);

  useEffect(() => {
    setBranchFilter('All branches');
  }, [branch]);

  return (
    <>
      {subTab === 'Doctor Overview' ? (
        <section className="panel doctor-directory">
            <div className="panel-header">
              <div>
                <h2>Doctor directory</h2>
                <p>View-only doctor profiles and operational activity</p>
              </div>
              <div className="panel-tools">
                <div className="table-search">
                  <Search size={16} />
                  <input
                    value={doctor}
                    onChange={(event) => setDoctor(event.target.value)}
                    placeholder="Search doctors..."
                    aria-label="Search doctors"
                  />
                  <kbd>/</kbd>
                </div>
                <PopupFilterMenu
                  ariaLabel="Filter doctors by branch"
                  className="owner-staff-filter-button"
                  label="Branch"
                  menuClassName="owner-staff-filter-menu"
                  onChange={setBranchFilter}
                  options={branchOptions.map((option) => ({ value: option, label: option }))}
                  value={branchFilter}
                />
              </div>
            </div>
            <DoctorTable doctors={filteredDoctors} onSelect={setSelectedDoctor} />
          </section>
      ) : (
        <>
          <div className="stats-grid doctor-stats">
            <StatCard
              icon={Activity}
              label="Monthly OPD activity"
              value={totalAppointments.toLocaleString('en-IN')}
              note="Across authorized branches"
              tone="blue"
              trend="up"
            />
            <StatCard
              icon={HeartPulse}
              label="Monthly IPD activity"
              value={totalAdmissions.toLocaleString('en-IN')}
              note="Admissions and rounds"
              tone="violet"
              trend="up"
            />
            <StatCard
              icon={ArrowUpRight}
              label="High workload"
              value="04"
              note="Based on activity records"
              tone="orange"
            />
            <StatCard
              icon={Clock3}
              label="On duty now"
              value={String(onDutyCount).padStart(2, '0')}
              note="Current availability"
              tone="green"
            />
          </div>
          <div className="monitor-grid">
            <section className="panel workload-panel">
              <div className="panel-header simple-header">
                <div>
                  <h2>Automatic workload</h2>
                  <p>Activity distribution · this month</p>
                </div>
                <span className="period-label">
                  This month <ChevronDown size={13} />
                </span>
              </div>
              <div className="workload-row">
                <div>
                  <span className="workload-dot high-dot" />
                  <b>High</b>
                  <span>4 doctors</span>
                </div>
                <div className="progress-track">
                  <i className="progress-high" />
                </div>
                <strong>17%</strong>
              </div>
              <div className="workload-row">
                <div>
                  <span className="workload-dot normal-dot" />
                  <b>Normal</b>
                  <span>14 doctors</span>
                </div>
                <div className="progress-track">
                  <i className="progress-normal" />
                </div>
                <strong>58%</strong>
              </div>
              <div className="workload-row">
                <div>
                  <span className="workload-dot low-dot" />
                  <b>Low</b>
                  <span>6 doctors</span>
                </div>
                <div className="progress-track">
                  <i className="progress-low" />
                </div>
                <strong>25%</strong>
              </div>
              <div className="prototype-note">
                Illustrative workload categories. Thresholds should follow an approved hospital
                rule.
              </div>
            </section>
            <section className="panel activity-panel">
              <div className="panel-header simple-header">
                <div>
                  <h2>Branch activity</h2>
                  <p>Monthly OPD and IPD</p>
                </div>
                <span className="period-label">
                  November <ChevronDown size={13} />
                </span>
              </div>
              <div className="activity-branch">
                <div>
                  <Building2 size={15} />
                  <b>{branch}</b>
                </div>
                <div>
                  <span>OPD</span>
                  <b>864</b>
                  <span>IPD</span>
                  <b>142</b>
                </div>
                <div className="activity-bars">
                  <i />
                  <i />
                </div>
              </div>
              <div className="activity-branch">
                <div>
                  <Building2 size={15} />
                  <b>Westside Branch</b>
                </div>
                <div>
                  <span>OPD</span>
                  <b>420</b>
                  <span>IPD</span>
                  <b>74</b>
                </div>
                <div className="activity-bars bars-alt">
                  <i />
                  <i />
                </div>
              </div>
              <div className="activity-legend">
                <span>
                  <i />
                  OPD visits
                </span>
                <span>
                  <i />
                  IPD activity
                </span>
              </div>
            </section>
          </div>
          <section className="panel doctor-directory monitoring-directory">
            <div className="panel-header">
              <div>
                <h2>Doctor-wise activity</h2>
                <p>Operational activity · no patient-level data</p>
              </div>
              <div className="panel-tools">
                <div className="table-search">
                  <Search size={16} />
                  <input
                    value={doctor}
                    onChange={(event) => setDoctor(event.target.value)}
                    placeholder="Search doctors..."
                    aria-label="Search doctors"
                  />
                </div>
                <PopupFilterMenu
                  ariaLabel="Filter doctors by branch"
                  className="owner-staff-filter-button"
                  label="Branch"
                  menuClassName="owner-staff-filter-menu"
                  onChange={setBranchFilter}
                  options={branchOptions.map((option) => ({ value: option, label: option }))}
                  value={branchFilter}
                />
              </div>
            </div>
            <DoctorTable doctors={filteredDoctors} onSelect={setSelectedDoctor} monitoring />
          </section>
        </>
      )}
      {currentDoctor && (
        <dialog
          ref={profileDrawerRef}
          className="doctor-profile-drawer"
          aria-labelledby="doctor-profile-title"
          onCancel={(event) => {
            event.preventDefault();
            setSelectedDoctor('');
          }}
          onClick={(event) => {
            if (event.target === profileDrawerRef.current) setSelectedDoctor('');
          }}
        >
          <header className="profile-drawer-header">
            <div>
              <span className="eyebrow">HOSPITAL OWNER · VIEW ONLY</span>
              <h2 id="doctor-profile-title">Doctor Profile</h2>
              <p>Professional, employment and contact information</p>
            </div>
            <button
              className="icon-button"
              onClick={() => setSelectedDoctor('')}
              aria-label="Close doctor profile"
            >
              <X size={18} />
            </button>
          </header>
          <div className="profile-drawer-content">
            <div className="history-doctor profile-drawer-identity">
              <div className={`doctor-avatar ${currentDoctor.color}`}>{currentDoctor.initials}</div>
              <div>
                <b>{currentDoctor.name}</b>
                <span>
                  {currentDoctor.code} · {currentDoctor.specialty}
                </span>
              </div>
              <span className="view-only-tag">
                <ShieldCheck size={13} />
                Read only
              </span>
            </div>
            <div className="profile-drawer-meta">
              <span>
                <Building2 size={14} />
                {branch}
              </span>
              <span className="duty-status duty-active">
                <i />
                {currentDoctor.status}
              </span>
            </div>
            <div className="profile-tabs" role="tablist" aria-label="Doctor profile sections">
              {profileTabs.map((tab, index) => (
                <button
                  key={tab}
                  id={`doctor-profile-tab-${index}`}
                  role="tab"
                  aria-selected={profileTab === tab}
                  aria-controls="doctor-profile-content"
                  className={profileTab === tab ? 'profile-tab-active' : ''}
                  onClick={() => setProfileTab(tab)}
                >
                  {tab}
                </button>
              ))}
            </div>
            <div
              id="doctor-profile-content"
              className="profile-drawer-panel"
              role="tabpanel"
              aria-labelledby={`doctor-profile-tab-${profileTabs.indexOf(profileTab)}`}
            >
              <div className="profile-fields">
                {(currentDoctor && profileTab === 'Professional Information'
                  ? [
                      ['Full Name', currentDoctor.name],
                      ['Specialization', currentDoctor.specialty],
                      ['Qualification', 'Not Available'],
                      ['Medical Registration Number', 'Not Available'],
                      ['Registration Council', 'Not Available'],
                      ['Years of Experience', 'Not Available'],
                      ['Department', 'Not Available'],
                      ['Sub-specialty', 'Not Available'],
                    ]
                  : profileTab === 'Employment & Branch Information'
                    ? [
                        ['Doctor ID', currentDoctor.code],
                        ['Employee Code', 'Not Available'],
                        ['Hospital', 'Not Available'],
                        ['Primary Branch', branch],
                        ['Department', 'Not Available'],
                        ['Designation', 'Not Available'],
                        ['Employment Type', 'Not Available'],
                        ['Joining Date', 'Not Available'],
                        ['Reporting Department', 'Not Available'],
                        ['Employment Status', 'Not Available'],
                      ]
                    : [
                        ['Official Email', 'Not Available'],
                        ['Official Phone', 'Not Available'],
                        ['Work Location', 'Not Available'],
                        ['Consultation Location', 'Not Available'],
                        ['Communication Status', 'Not Available'],
                      ]
                ).map(([label, value]) => (
                  <Detail key={label} label={label} value={value} />
                ))}
              </div>
            </div>
          </div>
        </dialog>
      )}
    </>
  );
}

function DoctorTable({ doctors, onSelect, monitoring = false }) {
  return (
    <div className="table-scroll">
      <table>
        <thead>
          <tr>
            <th>DOCTOR</th>
            <th>BRANCH</th>
            {monitoring ? (
              <>
                <th>OPD ACTIVITY</th>
                <th>IPD ACTIVITY</th>
                <th>WORKLOAD</th>
              </>
            ) : (
              <>
                <th>EMPLOYMENT</th>
                <th>OPD / IPD</th>
                <th>WORKLOAD</th>
              </>
            )}
            <th>DUTY STATUS</th>
          </tr>
        </thead>
        <tbody>
          {doctors.map((item) => (
            <tr key={item.code}>
              <td>
                <button className="doctor-cell" onClick={() => onSelect(item.code)}>
                  <span className={`doctor-avatar ${item.color}`}>{item.initials}</span>
                  <span>
                    <b>{item.name}</b>
                    <small>
                      {item.code} · {item.specialty}
                    </small>
                  </span>
                </button>
              </td>
              <td>Main Branch</td>
              {monitoring ? (
                <>
                  <td>
                    {item.opd}
                    <small className="table-sub">OPD visits</small>
                  </td>
                  <td>
                    {item.ipd}
                    <small className="table-sub">IPD activity</small>
                  </td>
                </>
              ) : (
                <>
                  <td>
                    <Status status="Priced" />
                  </td>
                  <td>
                    {item.opd} OPD <span className="table-sub-inline">/ {item.ipd} IPD</span>
                  </td>
                </>
              )}
              <td>
                <span className={`workload-tag workload-${item.workload.toLowerCase()}`}>
                  <i />
                  {item.workload}
                </span>
              </td>
              <td>
                <span
                  className={`duty-status duty-${item.status === 'On Duty' ? 'active' : item.status === 'On Approved Leave' ? 'leave' : 'available'}`}
                >
                  <i />
                  {item.status}
                </span>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
export default DoctorMonitoring;

import '../styles/IPDManagement.css';

import React, { useMemo, useState } from 'react';
import {
  Plus,
  LogOut,
  Search,
  BedDouble,
  Building2,
  ShieldCheck,
  ChevronDown,
  ArrowLeftRight,
} from 'lucide-react';

import IPDTransferForm from '../forms/IPDTransferForm';
import IPDAdmissionForm from '../forms/IPDAdmissionForm';
import IPDDischargeForm from '../forms/IPDDischargeForm';

const INITIAL_BEDS = [
  { id: '101-A', room: '101', ward: 'North Medical', type: 'Private', status: 'Occupied' },
  { id: '101-B', room: '101', ward: 'North Medical', type: 'Semi-private', status: 'Occupied' },
  { id: '102-A', room: '102', ward: 'North Medical', type: 'General', status: 'Available' },
  { id: '102-B', room: '102', ward: 'North Medical', type: 'General', status: 'Available' },
  { id: '201-A', room: '201', ward: 'South Surgical', type: 'Private', status: 'Occupied' },
  { id: '201-B', room: '201', ward: 'South Surgical', type: 'Semi-private', status: 'Available' },
  { id: '202-A', room: '202', ward: 'South Surgical', type: 'General', status: 'Occupied' },
  { id: '202-B', room: '202', ward: 'South Surgical', type: 'General', status: 'Available' },
  { id: '301-A', room: '301', ward: 'Critical Care', type: 'ICU', status: 'Occupied' },
  { id: '301-B', room: '301', ward: 'Critical Care', type: 'ICU', status: 'Occupied' },
  { id: '302-A', room: '302', ward: 'Critical Care', type: 'Step-down', status: 'Available' },
  { id: '302-B', room: '302', ward: 'Critical Care', type: 'Step-down', status: 'Available' },
];

const INITIAL_ADMISSIONS = [
  {
    id: 'IPD-260142',
    uhid: 'CP-10482',
    patientName: 'Aarav Sharma',
    initials: 'AS',
    age: 34,
    sex: 'Male',
    diagnosis: 'Acute appendicitis',
    ward: 'South Surgical',
    room: '201',
    bedId: '201-A',
    admittedAt: 'Today, 08:42 AM',
    balance: 16400,
    status: 'Admitted',
  },
  {
    id: 'IPD-260141',
    uhid: 'CP-10375',
    patientName: 'Meera Patel',
    initials: 'MP',
    age: 29,
    sex: 'Female',
    diagnosis: 'Post-operative observation',
    ward: 'South Surgical',
    room: '202',
    bedId: '202-A',
    admittedAt: 'Today, 07:18 AM',
    balance: 0,
    status: 'Admitted',
  },
  {
    id: 'IPD-260138',
    uhid: 'CP-10129',
    patientName: 'Kabir Reddy',
    initials: 'KR',
    age: 52,
    sex: 'Male',
    diagnosis: 'Community-acquired pneumonia',
    ward: 'North Medical',
    room: '101',
    bedId: '101-A',
    admittedAt: 'Yesterday, 05:25 PM',
    balance: 21800,
    status: 'Admitted',
  },
  {
    id: 'IPD-260135',
    uhid: 'CP-09841',
    patientName: 'Diya Nair',
    initials: 'DN',
    age: 41,
    sex: 'Female',
    diagnosis: 'Dehydration',
    ward: 'North Medical',
    room: '101',
    bedId: '101-B',
    admittedAt: 'Yesterday, 03:06 PM',
    balance: 0,
    status: 'Admitted',
  },
  {
    id: 'IPD-260131',
    uhid: 'CP-09604',
    patientName: 'Ishaan Gupta',
    initials: 'IG',
    age: 61,
    sex: 'Male',
    diagnosis: 'Acute coronary syndrome',
    ward: 'Critical Care',
    room: '301',
    bedId: '301-A',
    admittedAt: '12 Dec, 11:34 PM',
    balance: 29500,
    status: 'Admitted',
  },
  {
    id: 'IPD-260127',
    uhid: 'CP-09112',
    patientName: 'Ananya Iyer',
    initials: 'AI',
    age: 47,
    sex: 'Female',
    diagnosis: 'Sepsis - monitoring',
    ward: 'Critical Care',
    room: '301',
    bedId: '301-B',
    admittedAt: '12 Dec, 08:17 PM',
    balance: 0,
    status: 'Admitted',
  },
];

export function IPDManagement() {
  const [beds, setBeds] = useState(INITIAL_BEDS);
  const [admissions, setAdmissions] = useState(INITIAL_ADMISSIONS);
  const [discharges, setDischarges] = useState([]);

  // Tabs & Filters
  const [mainTab, setMainTab] = useState('census'); // 'census' | 'admissions' | 'discharges'
  const [censusSubTab, setCensusSubTab] = useState('beds'); // 'wards' | 'rooms' | 'beds'
  const [searchQuery, setSearchQuery] = useState('');
  const [wardFilter, setWardFilter] = useState('All wards');

  // Modal States
  const [showAdmissionModal, setShowAdmissionModal] = useState(false);
  const [transferTarget, setTransferTarget] = useState(null);
  const [dischargeTarget, setDischargeTarget] = useState(null);

  // Derived KPI metrics
  const totalBeds = beds.length;
  const occupiedBedsCount = beds.filter((b) => b.status === 'Occupied').length;
  const availableBedsCount = totalBeds - occupiedBedsCount;
  const occupancyPercent = Math.round((occupiedBedsCount / totalBeds) * 100);
  const activeAdmissionsCount = admissions.length;
  const dischargeDraftsCount = admissions.filter((a) => a.status === 'Discharge Draft').length;

  const availableBedsList = useMemo(
    () => beds.filter((b) => b.status === 'Available'),
    [beds]
  );

 

  // Create New Admission
  const handleCreateAdmission = (formData) => {
    const selectedBed = beds.find((b) => b.id === formData.bedId);
    if (!selectedBed) return;

    const initials = formData.patientName
      .trim()
      .split(' ')
      .map((n) => n[0])
      .join('')
      .toUpperCase()
      .slice(0, 2);

    const newAdmission = {
      id: `IPD-${Math.floor(260143 + Math.random() * 800)}`,
      uhid: `CP-${Math.floor(10500 + Math.random() * 8999)}`,
      patientName: formData.patientName.trim(),
      initials: initials || 'PT',
      age: Number(formData.age) || 35,
      sex: formData.sex,
      diagnosis: formData.diagnosis.trim() || 'General observation',
      ward: selectedBed.ward,
      room: selectedBed.room,
      bedId: selectedBed.id,
      admittedAt: 'Just now',
      balance: 0,
      status: 'Admitted',
    };

    setAdmissions((prev) => [newAdmission, ...prev]);
    setBeds((prev) =>
      prev.map((b) => (b.id === selectedBed.id ? { ...b, status: 'Occupied' } : b))
    );
    setShowAdmissionModal(false);
  };

  // Confirm Bed Transfer
  const handleConfirmTransfer = (admissionId, destinationBedId) => {
    const admission = admissions.find((a) => a.id === admissionId);
    const destBed = beds.find((b) => b.id === destinationBedId);
    if (!admission || !destBed) return;

    const oldBedId = admission.bedId;

    setBeds((prev) =>
      prev.map((b) => {
        if (b.id === oldBedId) return { ...b, status: 'Available' };
        if (b.id === destBed.id) return { ...b, status: 'Occupied' };
        return b;
      })
    );

    setAdmissions((prev) =>
      prev.map((a) =>
        a.id === admissionId
          ? { ...a, ward: destBed.ward, room: destBed.room, bedId: destBed.id }
          : a
      )
    );

    setTransferTarget(null);
  };

  // Create Discharge Draft / Complete Discharge
  const handleCreateDischargeDraft = (admissionId, summaryNote) => {
    const target = admissions.find((a) => a.id === admissionId);
    if (!target) return;

    setAdmissions((prev) =>
      prev.map((a) =>
        a.id === admissionId
          ? { ...a, status: 'Discharge Draft', dischargeNote: summaryNote }
          : a
      )
    );
    setDischargeTarget(null);
  };

  const handleFinalizeDischarge = (admissionId) => {
    const target = admissions.find((a) => a.id === admissionId);
    if (!target) return;

    setAdmissions((prev) => prev.filter((a) => a.id !== admissionId));
    setBeds((prev) =>
      prev.map((b) => (b.id === target.bedId ? { ...b, status: 'Available' } : b))
    );
    setDischarges((prev) => [
      { ...target, dischargedAt: 'Today, Just now', status: 'Discharged' },
      ...prev,
    ]);
  };

  // Census Data Grouping (Rooms & Wards)
  const roomsData = useMemo(() => {
    const map = new Map();
    beds.forEach((bed) => {
      if (!map.has(bed.room)) {
        map.set(bed.room, {
          room: bed.room,
          ward: bed.ward,
          types: new Set(),
          total: 0,
          occupied: 0,
        });
      }
      const entry = map.get(bed.room);
      entry.types.add(bed.type);
      entry.total += 1;
      if (bed.status === 'Occupied') entry.occupied += 1;
    });

    return Array.from(map.values())
      .map((r) => ({
        ...r,
        bedTypesLabel: Array.from(r.types).join(', '),
        available: r.total - r.occupied,
      }))
      .filter((r) => {
        const matchesWard = wardFilter === 'All wards' || r.ward === wardFilter;
        const q = searchQuery.toLowerCase();
        const matchesSearch =
          !q || r.room.toLowerCase().includes(q) || r.ward.toLowerCase().includes(q);
        return matchesWard && matchesSearch;
      });
  }, [beds, wardFilter, searchQuery]);

  const wardsData = useMemo(() => {
    const map = new Map();
    beds.forEach((bed) => {
      if (!map.has(bed.ward)) {
        map.set(bed.ward, { ward: bed.ward, rooms: new Set(), total: 0, occupied: 0 });
      }
      const entry = map.get(bed.ward);
      entry.rooms.add(bed.room);
      entry.total += 1;
      if (bed.status === 'Occupied') entry.occupied += 1;
    });

    return Array.from(map.values())
      .map((w) => ({
        ...w,
        roomCount: w.rooms.size,
        available: w.total - w.occupied,
        occupancy: Math.round((w.occupied / w.total) * 100),
      }))
      .filter((w) => {
        const matchesWard = wardFilter === 'All wards' || w.ward === wardFilter;
        const q = searchQuery.toLowerCase();
        return matchesWard && (!q || w.ward.toLowerCase().includes(q));
      });
  }, [beds, wardFilter, searchQuery]);

  const filteredBeds = useMemo(() => beds
      .map((b) => {
        const occupant = admissions.find((a) => a.bedId === b.id);
        return { ...b, assignedPatient: occupant ? occupant.patientName : 'Unassigned' };
      })
      .filter((b) => {
        const matchesWard = wardFilter === 'All wards' || b.ward === wardFilter;
        const q = searchQuery.toLowerCase();
        const matchesSearch =
          !q ||
          b.id.toLowerCase().includes(q) ||
          b.room.toLowerCase().includes(q) ||
          b.ward.toLowerCase().includes(q) ||
          b.assignedPatient.toLowerCase().includes(q);
        return matchesWard && matchesSearch;
      }), [beds, admissions, wardFilter, searchQuery]);

  const filteredAdmissions = useMemo(() => {
    const q = searchQuery.toLowerCase();
    return admissions.filter(
      (a) =>
        !q ||
        a.patientName.toLowerCase().includes(q) ||
        a.uhid.toLowerCase().includes(q) ||
        a.id.toLowerCase().includes(q) ||
        a.diagnosis.toLowerCase().includes(q)
    );
  }, [admissions, searchQuery]);

  return (
    <div className="ipd-page">
      {/* Top Page Header */}
      <div className="ipd-header">
        <div className="ipd-header-left">
          <div className="ipd-eyebrow">
            <span className="ipd-eyebrow-dot" />
            INPATIENT SERVICES
          </div>
          <h1 className="ipd-title">IPD management</h1>
          <p className="ipd-subtitle">
            Ward census, admissions, bed movement, and discharge workflow.
          </p>
        </div>

        <div className="ipd-header-actions">
          <button
            type="button"
            className="ipd-btn-primary"
            onClick={() => setShowAdmissionModal(true)}
          >
            <Plus size={16} />
            <span>New admission</span>
          </button>
        </div>
      </div>

      {/* Fictional Demo Banner */}
      <div className="ipd-demo-banner">
        <ShieldCheck size={16} className="ipd-banner-icon" />
        <span>
          <strong>Fictional demo data</strong> — this IPD module does not connect to the
          hospital system. Changes are temporary and reset when you reload.
        </span>
      </div>

      {/* 4 KPI Summary Cards */}
      <div className="ipd-kpi-grid">
        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Occupied beds</span>
            <span className="ipd-kpi-icon ipd-icon-green">
              <BedDouble size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">{occupiedBedsCount}</span>
            <span className="ipd-kpi-total">/ {totalBeds} beds</span>
          </div>
          <div className="ipd-kpi-foot ipd-foot-green">{occupancyPercent}% occupancy</div>
        </div>

        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Available beds</span>
            <span className="ipd-kpi-icon ipd-icon-slate">
              <BedDouble size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">{availableBedsCount}</span>
          </div>
          <div className="ipd-kpi-foot">Across 3 wards</div>
        </div>

        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Active admissions</span>
            <span className="ipd-kpi-icon ipd-icon-amber">
              <Building2 size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">{activeAdmissionsCount}</span>
          </div>
          <div className="ipd-kpi-foot">
            {dischargeDraftsCount} discharge drafts in progress
          </div>
        </div>

        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Discharges today</span>
            <span className="ipd-kpi-icon ipd-icon-rose">
              <LogOut size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">{discharges.length}</span>
          </div>
          <div className="ipd-kpi-foot">Completed in this demo session</div>
        </div>
      </div>

      {/* Inpatient Workspace Main Container */}
      <div className="ipd-workspace-card">
        <div className="ipd-workspace-header">
          <div>
            <div className="ipd-workspace-title-row">
              <h2 className="ipd-workspace-title">Inpatient workspace</h2>
              <span className="ipd-pill-badge">Demo census</span>
            </div>
            <p className="ipd-workspace-subtitle">
              Explore sample records and simulate common IPD tasks.
            </p>
          </div>

          {/* Primary Right Segmented Control */}
          <div className="ipd-segmented-control">
            <button
              type="button"
              className={`ipd-seg-btn ${mainTab === 'census' ? 'active' : ''}`}
              onClick={() => {
                setMainTab('census');
                setSearchQuery('');
              }}
            >
              Census
            </button>
            <button
              type="button"
              className={`ipd-seg-btn ${mainTab === 'admissions' ? 'active' : ''}`}
              onClick={() => {
                setMainTab('admissions');
                setSearchQuery('');
              }}
            >
              Admissions
              <span className="ipd-seg-count">{admissions.length}</span>
            </button>
            <button
              type="button"
              className={`ipd-seg-btn ${mainTab === 'discharges' ? 'active' : ''}`}
              onClick={() => {
                setMainTab('discharges');
                setSearchQuery('');
              }}
            >
              Discharges
              <span className="ipd-seg-count">{discharges.length}</span>
            </button>
          </div>
        </div>

        {/* Toolbar Row */}
        {mainTab === 'census' ? (
          <div className="ipd-toolbar">
            <div className="ipd-subtabs">
              {['wards', 'rooms', 'beds'].map((tab) => (
                <button
                  key={tab}
                  type="button"
                  className={`ipd-subtab-btn ${censusSubTab === tab ? 'active' : ''}`}
                  onClick={() => setCensusSubTab(tab)}
                >
                  {tab.charAt(0).toUpperCase() + tab.slice(1)}
                </button>
              ))}
            </div>

            <div className="ipd-toolbar-filters">
              <div className="ipd-search-box">
                <Search size={14} className="ipd-search-icon" />
                <input
                  type="text"
                  placeholder="Search ward, room, or bed"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                />
              </div>

              <div className="ipd-select-wrap">
                <select
                  value={wardFilter}
                  onChange={(e) => setWardFilter(e.target.value)}
                >
                  <option value="All wards">All wards</option>
                  <option value="North Medical">North Medical</option>
                  <option value="South Surgical">South Surgical</option>
                  <option value="Critical Care">Critical Care</option>
                </select>
                <ChevronDown size={14} className="ipd-select-chevron" />
              </div>
            </div>
          </div>
        ) : (
          <div className="ipd-toolbar ipd-toolbar-right-only">
            <div className="ipd-search-box ipd-search-wide">
              <Search size={14} className="ipd-search-icon" />
              <input
                type="text"
                placeholder="Search patient, UHID, or admission"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
              />
            </div>
            <span className="ipd-record-count">
              {mainTab === 'admissions'
                ? `${filteredAdmissions.length} active records`
                : `${discharges.length} discharged records`}
            </span>
          </div>
        )}

        {/* TAB 1: CENSUS VIEW */}
        {mainTab === 'census' && (
          <div className="ipd-census-content">
            {censusSubTab === 'wards' && (
              <div className="ipd-grid-3">
                {wardsData.map((w) => (
                  <div key={w.ward} className="ipd-entity-card">
                    <div className="ipd-entity-card-top">
                      <div>
                        <span className="ipd-micro-label">WARD</span>
                        <h3 className="ipd-entity-title">{w.ward}</h3>
                        <p className="ipd-entity-sub">{w.roomCount} rooms configured</p>
                      </div>
                      <span className="ipd-ward-tag">{w.occupancy}% full</span>
                    </div>
                    <div className="ipd-entity-divider" />
                    <div className="ipd-entity-stats-3">
                      <div>
                        <span className="ipd-stat-num">{w.total}</span>
                        <span className="ipd-stat-lbl">Beds</span>
                      </div>
                      <div>
                        <span className="ipd-stat-num">{w.occupied}</span>
                        <span className="ipd-stat-lbl">Occupied</span>
                      </div>
                      <div>
                        <span className="ipd-stat-num">{w.available}</span>
                        <span className="ipd-stat-lbl">Available</span>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {censusSubTab === 'rooms' && (
              <div className="ipd-grid-3">
                {roomsData.map((r) => (
                  <div key={r.room} className="ipd-entity-card">
                    <div className="ipd-entity-card-top">
                      <div>
                        <span className="ipd-micro-label">ROOM</span>
                        <h3 className="ipd-entity-title">{r.room}</h3>
                      </div>
                      <span className="ipd-ward-tag">{r.ward}</span>
                    </div>
                    <div className="ipd-room-type-block">
                      <span className="ipd-meta-muted">Bed type</span>
                      <span className="ipd-meta-strong">{r.bedTypesLabel}</span>
                    </div>
                    <div className="ipd-entity-stats-3">
                      <div>
                        <span className="ipd-stat-num">{r.total}</span>
                        <span className="ipd-stat-lbl">Beds</span>
                      </div>
                      <div>
                        <span className="ipd-stat-num">{r.occupied}</span>
                        <span className="ipd-stat-lbl">Occupied</span>
                      </div>
                      <div>
                        <span className="ipd-stat-num">{r.available}</span>
                        <span className="ipd-stat-lbl">Available</span>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {censusSubTab === 'beds' && (
              <div className="ipd-grid-3">
                {filteredBeds.map((b) => {
                  const isOccupied = b.status === 'Occupied';
                  return (
                    <div key={b.id} className="ipd-entity-card">
                      <div className="ipd-entity-card-top">
                        <div>
                          <span className="ipd-micro-label">BED</span>
                          <h3 className="ipd-entity-title">{b.id}</h3>
                          <p className="ipd-entity-sub">
                            {b.ward} · Room {b.room}
                          </p>
                        </div>
                        <span
                          className={`ipd-status-pill ${
                            isOccupied ? 'occupied' : 'available'
                          }`}
                        >
                          <span className="ipd-status-dot" />
                          {b.status}
                        </span>
                      </div>
                      <div className="ipd-entity-divider" />
                      <div className="ipd-bed-meta-2">
                        <div>
                          <span className="ipd-meta-muted">Bed type</span>
                          <span className="ipd-meta-strong">{b.type}</span>
                        </div>
                        <div>
                          <span className="ipd-meta-muted">Assigned patient</span>
                          <span className="ipd-meta-strong">{b.assignedPatient}</span>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        )}

        {/* TAB 2: ADMISSIONS TABLE */}
        {mainTab === 'admissions' && (
          <div className="ipd-table-wrap">
            <table className="ipd-table">
              <thead>
                <tr>
                  <th>ADMISSION / PATIENT</th>
                  <th>DIAGNOSIS</th>
                  <th>BED PLACEMENT</th>
                  <th>ADMITTED</th>
                  <th>BALANCE</th>
                  <th>STATUS</th>
                  <th aria-label="Actions" />
                </tr>
              </thead>
              <tbody>
                {filteredAdmissions.map((adm) => (
                  <tr key={adm.id}>
                    <td>
                      <div className="ipd-patient-cell">
                        <div className="ipd-avatar">{adm.initials}</div>
                        <div>
                          <div className="ipd-patient-name">{adm.patientName}</div>
                          <div className="ipd-patient-ids">
                            {adm.id} · {adm.uhid}
                          </div>
                        </div>
                      </div>
                    </td>
                    <td className="ipd-cell-muted">{adm.diagnosis}</td>
                    <td className="ipd-cell-muted">
                      {adm.ward} · {adm.room} · {adm.bedId}
                    </td>
                    <td className="ipd-cell-muted">{adm.admittedAt}</td>
                    <td className="ipd-cell-strong">
                      ₹{adm.balance.toLocaleString('en-IN')}
                    </td>
                    <td>
                      <span
                        className={`ipd-status-pill ${
                          adm.status === 'Discharge Draft' ? 'draft' : 'available'
                        }`}
                      >
                        <span className="ipd-status-dot" />
                        {adm.status}
                      </span>
                    </td>
                    <td>
                      <div className="ipd-row-actions">
                        <button
                          type="button"
                          className="ipd-icon-action"
                          title="Transfer bed"
                          onClick={() => setTransferTarget(adm)}
                        >
                          <ArrowLeftRight size={15} />
                        </button>
                        {adm.status === 'Discharge Draft' ? (
                          <button
                            type="button"
                            className="ipd-complete-discharge-btn"
                            title="Complete discharge"
                            onClick={() => handleFinalizeDischarge(adm.id)}
                          >
                            Finalize
                          </button>
                        ) : (
                          <button
                            type="button"
                            className="ipd-icon-action"
                            title="Discharge patient"
                            onClick={() => setDischargeTarget(adm)}
                          >
                            <LogOut size={15} />
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* TAB 3: DISCHARGES TABLE */}
        {mainTab === 'discharges' && (
          <div className="ipd-table-wrap">
            {discharges.length === 0 ? (
              <div className="ipd-empty-state">
                No discharges completed in this demo session yet. Use the discharge icon on
                an admitted patient to start a draft.
              </div>
            ) : (
              <table className="ipd-table">
                <thead>
                  <tr>
                    <th>ADMISSION / PATIENT</th>
                    <th>DIAGNOSIS</th>
                    <th>PREVIOUS BED</th>
                    <th>DISCHARGED</th>
                    <th>FINAL BALANCE</th>
                    <th>STATUS</th>
                  </tr>
                </thead>
                <tbody>
                  {discharges.map((dis) => (
                    <tr key={dis.id}>
                      <td>
                        <div className="ipd-patient-cell">
                          <div className="ipd-avatar">{dis.initials}</div>
                          <div>
                            <div className="ipd-patient-name">{dis.patientName}</div>
                            <div className="ipd-patient-ids">
                              {dis.id} · {dis.uhid}
                            </div>
                          </div>
                        </div>
                      </td>
                      <td className="ipd-cell-muted">{dis.diagnosis}</td>
                      <td className="ipd-cell-muted">
                        {dis.ward} · {dis.room} · {dis.bedId}
                      </td>
                      <td className="ipd-cell-muted">{dis.dischargedAt}</td>
                      <td className="ipd-cell-strong">
                        ₹{dis.balance.toLocaleString('en-IN')}
                      </td>
                      <td>
                        <span className="ipd-status-pill neutral">
                          <span className="ipd-status-dot" />
                          Discharged
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}

        {/* Workspace Footer */}
        <div className="ipd-workspace-footer">
          <div className="ipd-footer-left">
            <ShieldCheck size={14} />
            <span>All patient and billing details above are fictional sample records.</span>
          </div>
          <div className="ipd-footer-right">
            {totalBeds} beds · {admissions.length} admissions
          </div>
        </div>
      </div>

      {/* Modals */}
      {showAdmissionModal && (
        <IPDAdmissionForm
          availableBeds={availableBedsList}
          onClose={() => setShowAdmissionModal(false)}
          onSubmit={handleCreateAdmission}
        />
      )}

      {transferTarget && (
        <IPDTransferForm
          admission={transferTarget}
          availableBeds={availableBedsList}
          onClose={() => setTransferTarget(null)}
          onConfirm={handleConfirmTransfer}
        />
      )}

      {dischargeTarget && (
        <IPDDischargeForm
          admission={dischargeTarget}
          onClose={() => setDischargeTarget(null)}
          onSubmit={handleCreateDischargeDraft}
        />
      )}
    </div>
  );
}

export default IPDManagement;
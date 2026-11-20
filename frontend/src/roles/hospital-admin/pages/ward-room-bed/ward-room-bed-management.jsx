'use client';

import { useMemo, useState } from 'react';
import {
  Activity,
  BedDouble,
  Bell,
  Building2,
  ChevronDown,
  ChevronRight,
  CircleHelp,
  ClipboardList,
  FilePlus2,
  Filter,
  FlaskConical,
  LayoutDashboard,
  LifeBuoy,
  Menu,
  MoreHorizontal,
  Package,
  ScanLine,
  Search,
  Settings2,
  ShieldCheck,
  SlidersHorizontal,
  Sparkles,
  Stethoscope,
  UserRound,
  UserRoundCog,
  X,
} from 'lucide-react';
import {
  bedTypeOptions,
  initialBeds,
  initialRooms,
  initialWards,
  occupancyOptions,
  roomTypeOptions,
  wardTypeOptions,
} from '../../services/ward-room-bed-data';
import { RecordFormDialog } from './record-form-dialog';
import { RecordDetailsPanel } from './record-details-panel';
import { WorkflowDialog } from './workflow-dialog';
import { ClinicalConfigManagement } from '../clinical-config/clinical-config-management';
import { StaffManagement } from '../staff-management/staff-management';
const tabs = [
  {
    id: 'ward',
    label: 'Wards',
    icon: Building2,
  },
  {
    id: 'room',
    label: 'Rooms',
    icon: ClipboardList,
  },
  {
    id: 'bed',
    label: 'Beds',
    icon: BedDouble,
  },
];
const HospitalAdminDashboard = () => null;
const HospitalAdminProfile = () => null;
const HospitalAdminNotifications = () => null;
const HospitalAdminAuxiliaryScreen = () => null;
const getInitialRecord = (kind, code) => {
  if (kind === 'ward')
    return {
      id: crypto.randomUUID(),
      code,
      name: '',
      type: wardTypeOptions[0],
      customType: '',
      description: '',
      status: 'Active',
    };
  if (kind === 'room')
    return {
      id: crypto.randomUUID(),
      code,
      name: '',
      wardId: '',
      type: roomTypeOptions[0],
      customType: '',
      capacity: 1,
      description: '',
      status: 'Active',
    };
  return {
    id: crypto.randomUUID(),
    code,
    name: '',
    wardId: '',
    roomId: '',
    type: bedTypeOptions[0],
    customType: '',
    status: 'Active',
    occupancy: 'Available',
  };
};
export function WardRoomBedManagement() {
  const [wards, setWards] = useState(initialWards);
  const [rooms, setRooms] = useState(initialRooms);
  const [beds, setBeds] = useState(initialBeds);
  const [activeTab, setActiveTab] = useState('ward');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('All statuses');
  const [occupancyFilter, setOccupancyFilter] = useState('All occupancy');
  const [selected, setSelected] = useState(null);
  const [formState, setFormState] = useState(null);
  const [workflow, setWorkflow] = useState(null);
  const [notice, setNotice] = useState('');
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [activeModule, setActiveModule] = useState('facilities');
  const [clinicalOpen, setClinicalOpen] = useState(true);
  const [facilitiesOpen, setFacilitiesOpen] = useState(true);
  const selectedRecord = useMemo(() => {
    if (!selected) return null;
    const rows = selected.kind === 'ward' ? wards : selected.kind === 'room' ? rooms : beds;
    return rows.find((row) => row.id === selected.id) ?? null;
  }, [selected, wards, rooms, beds]);
  const occupancyCounts = useMemo(
    () =>
      occupancyOptions.reduce((counts, status) => {
        counts[status] = beds.filter((bed) => bed.occupancy === status).length;
        return counts;
      }, {}),
    [beds]
  );
  const totalBeds = beds.length;
  const percentages = occupancyOptions.reduce((counts, status) => {
    counts[status] = totalBeds
      ? Number(((occupancyCounts[status] / totalBeds) * 100).toFixed(1))
      : 0;
    return counts;
  }, {});
  const currentRows = useMemo(() => {
    if (activeTab === 'ward') return wards;
    if (activeTab === 'room') return rooms;
    return beds;
  }, [activeTab, wards, rooms, beds]);
  const filteredRows = currentRows.filter((record) => {
    const term = search.trim().toLowerCase();
    const configMatches = statusFilter === 'All statuses' || record.status === statusFilter;
    const occupancyMatches =
      activeTab !== 'bed' ||
      occupancyFilter === 'All occupancy' ||
      record.occupancy === occupancyFilter;
    let contentMatches = true;
    if (term) {
      const common = [record.code, record.name, record.type, record.customType];
      if (activeTab === 'ward') contentMatches = common.join(' ').toLowerCase().includes(term);
      if (activeTab === 'room') {
        const room = record;
        const wardName = wards.find((ward) => ward.id === room.wardId)?.name ?? '';
        contentMatches = [...common, wardName].join(' ').toLowerCase().includes(term);
      }
      if (activeTab === 'bed') {
        const bed = record;
        const wardName = wards.find((ward) => ward.id === bed.wardId)?.name ?? '';
        const roomName = rooms.find((room) => room.id === bed.roomId)?.name ?? '';
        contentMatches = [...common, wardName, roomName, bed.occupancy]
          .join(' ')
          .toLowerCase()
          .includes(term);
      }
    }
    return contentMatches && configMatches && occupancyMatches;
  });
  const openCreate = () =>
    setFormState({
      kind: activeTab,
    });
  const openEdit = (kind, record) =>
    setFormState({
      kind,
      record,
    });
  const selectModule = (module) => {
    setActiveModule(module);
    setSidebarOpen(false);
    setSelected(null);
    setFormState(null);
    setWorkflow(null);
  };
  const saveRecord = (kind, record, isEdit) => {
    const prefix = kind === 'ward' ? 'WRD' : kind === 'room' ? 'ROM' : 'BED';
    const allCodes = [...wards, ...rooms, ...beds].map((item) => item.code);
    const sequence =
      Math.max(
        0,
        ...allCodes
          .filter((code) => code.startsWith(`${prefix}-`))
          .map((code) => Number(code.split('-')[1]) || 0)
      ) + 1;
    const savedRecord = {
      ...record,
      code: isEdit ? record.code : `${prefix}-${String(sequence).padStart(3, '0')}`,
    };
    if (kind === 'ward') {
      const ward = savedRecord;
      setWards((current) =>
        isEdit ? current.map((item) => (item.id === ward.id ? ward : item)) : [...current, ward]
      );
    } else if (kind === 'room') {
      const room = savedRecord;
      setRooms((current) =>
        isEdit ? current.map((item) => (item.id === room.id ? room : item)) : [...current, room]
      );
    } else {
      const bed = savedRecord;
      setBeds((current) =>
        isEdit ? current.map((item) => (item.id === bed.id ? bed : item)) : [...current, bed]
      );
    }
    setFormState(null);
    setNotice(
      `${kind[0].toUpperCase()}${kind.slice(1)} ${isEdit ? 'updated' : 'added'} in this preview.`
    );
    window.setTimeout(() => setNotice(''), 3200);
  };
  const createRecord = (kind) => getInitialRecord(kind, '');
  const getDependencyMessage = (kind, record, operation) => {
    if (kind === 'ward') {
      const ward = record;
      const wardRooms = rooms.filter((room) => room.wardId === ward.id);
      const wardBeds = beds.filter((bed) => bed.wardId === ward.id);
      if (operation === 'remove' && wardRooms.length)
        return `This ward contains ${wardRooms.length} room${wardRooms.length === 1 ? '' : 's'}. Remove or reassign those rooms first.`;
      if (operation === 'status' && wardRooms.some((room) => room.status === 'Active'))
        return 'This ward has active rooms. Deactivate its rooms before changing the ward status.';
      if (operation === 'remove' && wardBeds.length)
        return 'Beds are still linked to this ward. Historical links are preserved; this record cannot be removed.';
    }
    if (kind === 'room') {
      const room = record;
      const roomBeds = beds.filter((bed) => bed.roomId === room.id);
      if (operation === 'remove' && roomBeds.length)
        return `This room has ${roomBeds.length} configured bed${roomBeds.length === 1 ? '' : 's'}. Reassign or remove them first.`;
      if (operation === 'status' && roomBeds.some((bed) => bed.status === 'Active'))
        return 'This room has active beds. Deactivate its beds before changing the room status.';
    }
    if (kind === 'bed') {
      const bed = record;
      if (operation === 'remove' && bed.occupancy !== 'Available')
        return `Bed is ${bed.occupancy.toLowerCase()}; operationally linked beds cannot be removed.`;
      if (operation === 'status' && bed.occupancy !== 'Available')
        return `Bed is ${bed.occupancy.toLowerCase()}; resolve the operational status before deactivation.`;
    }
    return '';
  };
  const applyWorkflow = (action, kind, record) => {
    if (action === 'status') {
      const updated = {
        ...record,
        status: record.status === 'Active' ? 'Inactive' : 'Active',
      };
      if (kind === 'ward')
        setWards((current) => current.map((item) => (item.id === record.id ? updated : item)));
      if (kind === 'room')
        setRooms((current) => current.map((item) => (item.id === record.id ? updated : item)));
      if (kind === 'bed')
        setBeds((current) => current.map((item) => (item.id === record.id ? updated : item)));
      setNotice(`${record.code} status changed in this preview.`);
      setSelected({
        kind,
        id: record.id,
      });
    } else {
      if (kind === 'ward') setWards((current) => current.filter((item) => item.id !== record.id));
      if (kind === 'room') setRooms((current) => current.filter((item) => item.id !== record.id));
      if (kind === 'bed') setBeds((current) => current.filter((item) => item.id !== record.id));
      setSelected(null);
      setNotice(`${record.code} removed from this preview.`);
    }
    window.setTimeout(() => setNotice(''), 3200);
    setWorkflow(null);
  };
  const wardCounts = wards.map((ward) => ({
    ...ward,
    roomCount: rooms.filter((room) => room.wardId === ward.id).length,
    bedCount: beds.filter((bed) => bed.wardId === ward.id).length,
  }));
  return (
    <div className="hms-shell">
      {
        <aside className={`hms-sidebar ${sidebarOpen ? 'is-open' : ''}`}>
          {
            <div className="brand-lockup">
              {<div className="brand-symbol">{<Activity size={18} strokeWidth={2.4} />}</div>}
              {
                <div>
                  {<strong>care{<span>flow</span>}</strong>}
                  {<small>HOSPITAL ADMIN</small>}
                </div>
              }
              {
                <button
                  className="sidebar-close icon-button"
                  onClick={() => setSidebarOpen(false)}
                  aria-label="Close navigation"
                >
                  {<X size={18} />}
                </button>
              }
            </div>
          }
          {<div className="sidebar-label">WORKSPACE</div>}
          {
            <nav className="side-nav" aria-label="Main navigation">
              {
                <button
                  className={`nav-item ${activeModule === 'dashboard' ? 'nav-item-active' : ''}`}
                  aria-current={activeModule === 'dashboard' ? 'page' : undefined}
                  onClick={() => selectModule('dashboard')}
                >
                  {<LayoutDashboard size={17} />}
                  {<span>Overview</span>}
                </button>
              }
              {
                <button
                  className={`nav-item ${activeModule === 'laboratory' || activeModule === 'radiology' ? 'nav-item-active' : ''}`}
                  aria-expanded={clinicalOpen}
                  onClick={() => setClinicalOpen((open) => !open)}
                >
                  {<Stethoscope size={17} />}
                  {<span>Clinical operations</span>}
                  {<ChevronDown size={14} className="nav-chevron" />}
                </button>
              }
              {clinicalOpen && (
                <div className="nav-group">
                  {
                    <button
                      className={`nav-subitem ${activeModule === 'laboratory' ? 'nav-subitem-active' : ''}`}
                      aria-current={activeModule === 'laboratory' ? 'page' : undefined}
                      onClick={() => selectModule('laboratory')}
                    >
                      {<FlaskConical size={14} />}Laboratory Management
                    </button>
                  }
                  {
                    <button
                      className={`nav-subitem ${activeModule === 'radiology' ? 'nav-subitem-active' : ''}`}
                      aria-current={activeModule === 'radiology' ? 'page' : undefined}
                      onClick={() => selectModule('radiology')}
                    >
                      {<ScanLine size={14} />}Radiology Services
                    </button>
                  }
                </div>
              )}
              {
                <button
                  className={`nav-item ${activeModule === 'facilities' || activeModule === 'ipd-packages' ? 'nav-item-active' : ''}`}
                  aria-expanded={facilitiesOpen}
                  onClick={() => setFacilitiesOpen((open) => !open)}
                >
                  {<Building2 size={17} />}
                  {<span>Facilities</span>}
                  {<ChevronDown size={14} className="nav-chevron" />}
                </button>
              }
              {facilitiesOpen && (
                <div className="nav-group">
                  {
                    <button
                      className={`nav-subitem ${activeModule === 'facilities' ? 'nav-subitem-active' : ''}`}
                      aria-current={activeModule === 'facilities' ? 'page' : undefined}
                      onClick={() => selectModule('facilities')}
                    >
                      Ward / Room / Bed
                    </button>
                  }
                  {
                    <button
                      className={`nav-subitem ${activeModule === 'ipd-packages' ? 'nav-subitem-active' : ''}`}
                      aria-current={activeModule === 'ipd-packages' ? 'page' : undefined}
                      onClick={() => selectModule('ipd-packages')}
                    >
                      {<Package size={14} />}IPD Packages
                    </button>
                  }
                </div>
              )}
              {
                <button
                  className={`nav-item ${activeModule === 'staff' ? 'nav-item-active' : ''}`}
                  aria-current={activeModule === 'staff' ? 'page' : undefined}
                  onClick={() => selectModule('staff')}
                >
                  {<UserRoundCog size={17} />}
                  {<span>Staff & teams</span>}
                </button>
              }
              {
                <button className="nav-item">
                  {<ShieldCheck size={17} />}
                  {<span>Access control</span>}
                </button>
              }
              {
                <button className="nav-item">
                  {<Settings2 size={17} />}
                  {<span>Configuration</span>}
                </button>
              }
              {<div className="sidebar-label sidebar-label-secondary">ACCOUNT</div>}
              {
                <button
                  className={`nav-item ${activeModule === 'notifications' ? 'nav-item-active' : ''}`}
                  aria-current={activeModule === 'notifications' ? 'page' : undefined}
                  onClick={() => selectModule('notifications')}
                >
                  {<Bell size={17} />}
                  {<span>Notifications</span>}
                </button>
              }
              {
                <button
                  className={`nav-item ${activeModule === 'profile' ? 'nav-item-active' : ''}`}
                  aria-current={activeModule === 'profile' ? 'page' : undefined}
                  onClick={() => selectModule('profile')}
                >
                  {<UserRound size={17} />}
                  {<span>My Profile</span>}
                </button>
              }
            </nav>
          }
          {<div className="sidebar-spacer" />}
          {
            <div className="sidebar-help">
              {<div className="help-icon">{<LifeBuoy size={16} />}</div>}
              {
                <div>
                  {<strong>Need a hand?</strong>}
                  {<span>Visit the help center</span>}
                </div>
              }
              {<ChevronRight size={15} />}
            </div>
          }
          {
            <div className="profile-row">
              {<div className="profile-avatar">HA</div>}
              {
                <div className="profile-copy">
                  {<strong>Hospital Admin</strong>}
                  {<span>Branch administrator</span>}
                </div>
              }
              {<MoreHorizontal size={18} />}
            </div>
          }
        </aside>
      }
      {
        <main className="hms-main">
          {
            <header className="topbar">
              {
                <button
                  className="mobile-menu icon-button"
                  onClick={() => setSidebarOpen(true)}
                  aria-label="Open navigation"
                >
                  {<Menu size={19} />}
                </button>
              }
              {
                <div className="topbar-context">
                  {<span className="context-dot" />} Branch workspace {<ChevronDown size={14} />}
                </div>
              }
              {
                <div className="topbar-actions">
                  {<span className="preview-indicator">{<span />} Preview workspace</span>}
                  {
                    <button className="icon-button help-button" aria-label="Help">
                      {<CircleHelp size={17} />}
                    </button>
                  }
                  {<div className="top-avatar">HA</div>}
                </div>
              }
            </header>
          }
          {activeModule === 'dashboard' ? (
            <HospitalAdminDashboard onNavigate={selectModule} />
          ) : activeModule === 'profile' ? (
            <HospitalAdminProfile />
          ) : activeModule === 'notifications' ? (
            <HospitalAdminNotifications onNavigate={selectModule} />
          ) : activeModule === 'branches' ||
            activeModule === 'departments' ||
            activeModule === 'price-management' ? (
            <HospitalAdminAuxiliaryScreen module={activeModule} />
          ) : activeModule === 'staff' ? (
            <StaffManagement />
          ) : activeModule === 'facilities' ? (
            <div className="page-content">
              {
                <div className="breadcrumbs">
                  {<span>Hospital Admin</span>}
                  {<ChevronRight size={13} />}
                  {<span>Facilities</span>}
                  {<ChevronRight size={13} />}
                  {<strong>Ward / Room / Bed Management</strong>}
                </div>
              }
              {
                <section className="page-heading">
                  {
                    <div>
                      {
                        <div className="title-line">
                          {<h1>Ward / Room / Bed Management</h1>}
                          {
                            <span className="management-badge">
                              {<ShieldCheck size={12} />} Management
                            </span>
                          }
                        </div>
                      }
                      {<p>Configure your care spaces and keep bed capacity in view.</p>}
                    </div>
                  }
                  {
                    <button className="primary-button" onClick={openCreate}>
                      {<FilePlus2 size={16} />} Add{' '}
                      {activeTab === 'ward' ? 'Ward' : activeTab === 'room' ? 'Room' : 'Bed'}
                    </button>
                  }
                </section>
              }
              {
                <div className="prototype-note">
                  {<Sparkles size={14} />}
                  {
                    <span>
                      {<strong>Interactive prototype</strong>}
                      {<span className="note-divider">·</span>} Sample records only; changes reset
                      when you leave this preview.
                    </span>
                  }
                </div>
              }
              {
                <section className="summary-grid" aria-label="Facility summary">
                  {
                    <SummaryCard
                      icon={<Building2 size={17} />}
                      label="Total wards"
                      value={wards.length}
                      supporting={`${wards.filter((ward) => ward.status === 'Active').length} active`}
                      tint="blue"
                    />
                  }
                  {
                    <SummaryCard
                      icon={<ClipboardList size={17} />}
                      label="Total rooms"
                      value={rooms.length}
                      supporting={`${rooms.filter((room) => room.status === 'Active').length} active`}
                      tint="violet"
                    />
                  }
                  {
                    <SummaryCard
                      icon={<BedDouble size={17} />}
                      label="Total beds"
                      value={totalBeds}
                      supporting={`${occupancyCounts.Available} available now`}
                      tint="teal"
                    />
                  }
                </section>
              }
              {
                <section className="occupancy-panel">
                  {
                    <div className="occupancy-head">
                      {
                        <div>
                          {<span className="eyebrow">CAPACITY SNAPSHOT</span>}
                          {<h2>Bed occupancy overview</h2>}
                        </div>
                      }
                      {
                        <span className="updated-label">
                          {<span className="live-dot" />} Sample unit status
                        </span>
                      }
                    </div>
                  }
                  {
                    <div className="occupancy-content">
                      {
                        <div
                          className="occupancy-track"
                          role="img"
                          aria-label={occupancyOptions
                            .map((status) => `${status}: ${occupancyCounts[status]}`)
                            .join(', ')}
                        >
                          {occupancyOptions.map((status) => (
                            <span
                              className={`occupancy-segment segment-${status.toLowerCase()}`}
                              style={{
                                width: `${totalBeds ? (occupancyCounts[status] / totalBeds) * 100 : 0}%`,
                              }}
                            />
                          ))}
                        </div>
                      }
                      {
                        <div className="occupancy-legend">
                          {occupancyOptions.map((status) => (
                            <div className="occupancy-stat">
                              {<span className={`legend-dot dot-${status.toLowerCase()}`} />}
                              {<span className="legend-name">{status}</span>}
                              {<strong>{occupancyCounts[status]}</strong>}
                              {<span className="legend-percent">{percentages[status]}%</span>}
                            </div>
                          ))}
                        </div>
                      }
                    </div>
                  }
                </section>
              }
              {
                <section className="records-panel">
                  {
                    <div className="records-topline">
                      {
                        <div>
                          {<span className="eyebrow">FACILITY DIRECTORY</span>}
                          {<h2>Manage your spaces</h2>}
                        </div>
                      }
                      {
                        <span className="record-total">
                          {filteredRows.length} {filteredRows.length === 1 ? 'record' : 'records'}
                        </span>
                      }
                    </div>
                  }
                  {
                    <div className="tabs-row" role="tablist" aria-label="Facility type">
                      {tabs.map(({ id, label, icon: Icon }) => (
                        <button
                          role="tab"
                          aria-selected={activeTab === id}
                          className={`tab-button ${activeTab === id ? 'tab-active' : ''}`}
                          onClick={() => {
                            setActiveTab(id);
                            setSearch('');
                            setStatusFilter('All statuses');
                            setOccupancyFilter('All occupancy');
                          }}
                        >
                          {<Icon size={15} />}
                          {label}
                          {
                            <span className="tab-count">
                              {id === 'ward'
                                ? wards.length
                                : id === 'room'
                                  ? rooms.length
                                  : beds.length}
                            </span>
                          }
                        </button>
                      ))}
                    </div>
                  }
                  {
                    <div className="filters-row">
                      {
                        <label className="search-field">
                          {<Search size={16} />}
                          {<span className="sr-only">Search {activeTab}s</span>}
                          {
                            <input
                              value={search}
                              onChange={(event) => setSearch(event.target.value)}
                              placeholder={
                                activeTab === 'ward'
                                  ? 'Search by ward name or code...'
                                  : activeTab === 'room'
                                    ? 'Search rooms, wards or codes...'
                                    : 'Search beds, rooms or codes...'
                              }
                            />
                          }
                        </label>
                      }
                      {
                        <label className="filter-select">
                          {<Filter size={15} />}
                          {<span className="sr-only">Configuration status</span>}
                          {
                            <select
                              value={statusFilter}
                              onChange={(event) => setStatusFilter(event.target.value)}
                            >
                              {<option>All statuses</option>}
                              {<option>Active</option>}
                              {<option>Inactive</option>}
                            </select>
                          }
                        </label>
                      }
                      {activeTab === 'bed' && (
                        <label className="filter-select occupancy-filter">
                          {<SlidersHorizontal size={15} />}
                          {<span className="sr-only">Occupancy status</span>}
                          {
                            <select
                              value={occupancyFilter}
                              onChange={(event) => setOccupancyFilter(event.target.value)}
                            >
                              {<option>All occupancy</option>}
                              {occupancyOptions.map((status) => (
                                <option>{status}</option>
                              ))}
                            </select>
                          }
                        </label>
                      )}
                      {
                        <button
                          className="filter-reset"
                          onClick={() => {
                            setSearch('');
                            setStatusFilter('All statuses');
                            setOccupancyFilter('All occupancy');
                          }}
                        >
                          Reset
                        </button>
                      }
                    </div>
                  }
                  {
                    <RecordTable
                      kind={activeTab}
                      rows={filteredRows}
                      wards={wardCounts}
                      rooms={rooms}
                      beds={beds}
                      onOpen={(record) =>
                        setSelected({
                          kind: activeTab,
                          id: record.id,
                        })
                      }
                    />
                  }
                  {
                    <div className="table-footer">
                      {
                        <span>
                          Showing {<strong>{filteredRows.length}</strong>} of{' '}
                          {<strong>{currentRows.length}</strong>} {activeTab} records
                        </span>
                      }
                      {
                        <span className="static-caption">
                          Sample data · not connected to a live system
                        </span>
                      }
                    </div>
                  }
                </section>
              }
              {
                <footer className="page-footer">
                  {<span>Careflow Hospital Administration</span>}
                  {<span>Ward / Room / Bed Management {<i>·</i>} Prototype</span>}
                </footer>
              }
            </div>
          ) : (
            <ClinicalConfigManagement module={activeModule} />
          )}
        </main>
      }
      {sidebarOpen && (
        <button
          className="sidebar-scrim"
          onClick={() => setSidebarOpen(false)}
          aria-label="Close navigation overlay"
        />
      )}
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
      {selectedRecord && selected && (
        <RecordDetailsPanel
          kind={selected.kind}
          record={selectedRecord}
          wards={wards}
          rooms={rooms}
          beds={beds}
          onClose={() => setSelected(null)}
          onEdit={() => openEdit(selected.kind, selectedRecord)}
          onStatus={() =>
            setWorkflow({
              action: 'status',
              kind: selected.kind,
              record: selectedRecord,
            })
          }
          onRemove={() =>
            setWorkflow({
              action: 'remove',
              kind: selected.kind,
              record: selectedRecord,
            })
          }
        />
      )}
      {formState && (
        <RecordFormDialog
          kind={formState.kind}
          existing={formState.record}
          wards={wards}
          rooms={rooms}
          beds={beds}
          initialRecord={() => createRecord(formState.kind)}
          onCancel={() => setFormState(null)}
          onSave={(record, isEdit) => saveRecord(formState.kind, record, isEdit)}
        />
      )}
      {workflow && (
        <WorkflowDialog
          action={workflow.action}
          kind={workflow.kind}
          record={workflow.record}
          blocker={getDependencyMessage(workflow.kind, workflow.record, workflow.action)}
          onCancel={() => setWorkflow(null)}
          onConfirm={() => applyWorkflow(workflow.action, workflow.kind, workflow.record)}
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
function RecordTable({ kind, rows, wards, rooms, beds, onOpen }) {
  if (!rows.length)
    return (
      <div className="empty-state">
        {<div className="empty-icon">{<Search size={20} />}</div>}
        {<strong>No {kind} records found</strong>}
        {<span>Try a different search or clear your filters.</span>}
      </div>
    );
  return (
    <div className="table-scroll">
      {
        <table className="record-table">
          {
            <thead>
              {
                <tr>
                  {kind === 'ward' ? (
                    <>
                      {<th>Ward</th>}
                      {<th>Ward type</th>}
                      {<th>Rooms</th>}
                      {<th>Beds</th>}
                      {<th>Status</th>}
                      {<th>{<span className="sr-only">Actions</span>}</th>}
                    </>
                  ) : kind === 'room' ? (
                    <>
                      {<th>Room</th>}
                      {<th>Ward</th>}
                      {<th>Room type</th>}
                      {<th>Capacity</th>}
                      {<th>Bed mix</th>}
                      {<th>Status</th>}
                      {<th>{<span className="sr-only">Actions</span>}</th>}
                    </>
                  ) : (
                    <>
                      {<th>Bed</th>}
                      {<th>Ward / room</th>}
                      {<th>Bed type</th>}
                      {<th>Occupancy</th>}
                      {<th>Status</th>}
                      {<th>{<span className="sr-only">Actions</span>}</th>}
                    </>
                  )}
                </tr>
              }
            </thead>
          }
          {
            <tbody>
              {rows.map((record) => {
                if (kind === 'ward') {
                  const ward = record;
                  const counts = wards.find((item) => item.id === ward.id);
                  return (
                    <tr>
                      {
                        <td>
                          {
                            <div className="record-primary">
                              {
                                <span className="row-icon ward-row-icon">
                                  {<Building2 size={16} />}
                                </span>
                              }
                              {
                                <span>
                                  {<strong>{ward.name}</strong>}
                                  {<small>{ward.code}</small>}
                                </span>
                              }
                            </div>
                          }
                        </td>
                      }
                      {
                        <td>
                          {
                            <TypeLabel
                              value={ward.type === 'Other' ? ward.customType : ward.type}
                            />
                          }
                        </td>
                      }
                      {<td>{counts?.roomCount ?? 0}</td>}
                      {
                        <td>
                          {<strong className="numeric-strong">{counts?.bedCount ?? 0}</strong>}
                        </td>
                      }
                      {<td>{<StatusPill status={ward.status} />}</td>}
                      {
                        <td>
                          {
                            <button className="view-action" onClick={() => onOpen(ward)}>
                              {<span>View details</span>}
                              {<ChevronRight size={14} />}
                            </button>
                          }
                        </td>
                      }
                    </tr>
                  );
                }
                if (kind === 'room') {
                  const room = record;
                  const ward = wards.find((item) => item.id === room.wardId);
                  const roomBeds = beds.filter((bed) => bed.roomId === room.id);
                  const stats = roomBeds.reduce(
                    (acc, bed) => {
                      acc[bed.occupancy] += 1;
                      return acc;
                    },
                    {
                      Available: 0,
                      Occupied: 0,
                      Reserved: 0,
                      Maintenance: 0,
                    }
                  );
                  return (
                    <tr>
                      {
                        <td>
                          {
                            <div className="record-primary">
                              {
                                <span className="row-icon room-row-icon">
                                  {<ClipboardList size={16} />}
                                </span>
                              }
                              {
                                <span>
                                  {<strong>{room.name}</strong>}
                                  {<small>{room.code}</small>}
                                </span>
                              }
                            </div>
                          }
                        </td>
                      }
                      {<td>{<span className="muted-cell">{ward?.name ?? '—'}</span>}</td>}
                      {
                        <td>
                          {
                            <TypeLabel
                              value={room.type === 'Other' ? room.customType : room.type}
                            />
                          }
                        </td>
                      }
                      {<td>{<strong className="numeric-strong">{room.capacity} beds</strong>}</td>}
                      {
                        <td>
                          {
                            <div className="mini-bed-mix">
                              {<span className="mix-available">{stats.Available} avl</span>}
                              {<span className="mix-occupied">{stats.Occupied} occ</span>}
                              {stats.Reserved > 0 && (
                                <span className="mix-reserved">{stats.Reserved} res</span>
                              )}
                              {stats.Maintenance > 0 && (
                                <span className="mix-maintenance">{stats.Maintenance} mnt</span>
                              )}
                            </div>
                          }
                        </td>
                      }
                      {<td>{<StatusPill status={room.status} />}</td>}
                      {
                        <td>
                          {
                            <button className="view-action" onClick={() => onOpen(room)}>
                              {<span>View details</span>}
                              {<ChevronRight size={14} />}
                            </button>
                          }
                        </td>
                      }
                    </tr>
                  );
                }
                const bed = record;
                const ward = wards.find((item) => item.id === bed.wardId);
                const room = rooms.find((item) => item.id === bed.roomId);
                return (
                  <tr>
                    {
                      <td>
                        {
                          <div className="record-primary">
                            {
                              <span className="row-icon bed-row-icon">
                                {<BedDouble size={16} />}
                              </span>
                            }
                            {
                              <span>
                                {<strong>{bed.name}</strong>}
                                {<small>{bed.code}</small>}
                              </span>
                            }
                          </div>
                        }
                      </td>
                    }
                    {
                      <td>
                        {
                          <div className="hierarchy-cell">
                            {<strong>{ward?.name ?? '—'}</strong>}
                            {<small>{room?.name ?? '—'}</small>}
                          </div>
                        }
                      </td>
                    }
                    {
                      <td>
                        {<TypeLabel value={bed.type === 'Other' ? bed.customType : bed.type} />}
                      </td>
                    }
                    {<td>{<StatusPill status={bed.occupancy} />}</td>}
                    {<td>{<StatusPill status={bed.status} />}</td>}
                    {
                      <td>
                        {
                          <button className="view-action" onClick={() => onOpen(bed)}>
                            {<span>View details</span>}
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
  );
}
function TypeLabel({ value }) {
  return <span className="type-label">{value}</span>;
}

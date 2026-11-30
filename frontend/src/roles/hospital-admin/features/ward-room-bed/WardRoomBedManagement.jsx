<<<<<<< HEAD
import { useState, useEffect } from 'react';
import {
  Filter,
  Search,
  Sparkles,
  BedDouble,
  Building2,
  FilePlus2,
  ShieldCheck,
  LockKeyhole,
  ChevronRight,
  ClipboardList,
  SlidersHorizontal,
} from 'lucide-react';
=======
import { Filter, Search, Sparkles, BedDouble, Building2, FilePlus2, ShieldCheck, ChevronRight, ClipboardList, SlidersHorizontal } from 'lucide-react';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

import BedList from './components/BedList';
import WardList from './components/WardList';
import RoomList from './components/RoomList';
<<<<<<< HEAD
import { getFacilitySetup } from './services/wardRoomBedApi';
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';
=======
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

const tabs = [
  { id: 'ward', label: 'Wards', icon: Building2 },
  { id: 'room', label: 'Rooms', icon: ClipboardList },
  { id: 'bed', label: 'Beds', icon: BedDouble },
];

<<<<<<< HEAD
export default function WardRoomBedManagement({
  activeTab,
  setActiveTab,
  openCreate,
  wards,
  rooms,
  beds,
  totalBeds,
  occupancyCounts,
  occupancyOptions,
  filteredRows,
  wardCounts,
  currentRows,
  search,
  setSearch,
  statusFilter,
  setStatusFilter,
  occupancyFilter,
  setOccupancyFilter,
  onSelectRecord,
  loading,
  error,
  onRetry,
}) {
  const [facilitySetup, setFacilitySetup] = useState(null);
  const [setupLoading, setSetupLoading] = useState(true);
  const [setupError, setSetupError] = useState('');
  useEffect(() => {
    let active = true;
    getFacilitySetup()
      .then((setup) => {
        if (active) setFacilitySetup(setup);
      })
      .catch((error) => {
        if (active) setSetupError(error instanceof Error ? error.message : 'Unable to load setup status.');
      })
      .finally(() => {
        if (active) setSetupLoading(false);
      });
    return () => {
      active = false;
    };
  }, [wards, rooms, beds]);

  const retryFacilitySetup = async () => {
    setSetupError('');
    setSetupLoading(true);
    try {
      setFacilitySetup(await getFacilitySetup());
    } catch (error) {
      setSetupError(error instanceof Error ? error.message : 'Unable to load setup status.');
    } finally {
      setSetupLoading(false);
    }
  };

  return (
    <div className="page-content">
      <div className="breadcrumbs">
        <span>Hospital Admin</span>
        <ChevronRight size={13} />
        <span>Facilities</span>
        <ChevronRight size={13} />
        <strong>Ward / Room / Bed Management</strong>
      </div>
      <section className="page-heading">
        <div>
          <div className="title-line">
            <h1>Ward / Room / Bed Management</h1>
            <span className="management-badge">
              <ShieldCheck size={12} />
              {' Management'}
            </span>
          </div>
          <p>Configure your care spaces and keep bed capacity in view.</p>
        </div>
        <button
          className="primary-button"
          onClick={openCreate}
          disabled={loading || Boolean(error)}
        >
          <FilePlus2 size={16} />
          {' Add '}
          {activeTab === 'ward' ? 'Ward' : activeTab === 'room' ? 'Room' : 'Bed'}
        </button>
      </section>
      <div className="prototype-note">
        <Sparkles size={14} />
        <span>
          <strong>Live facility inventory</strong>
          <span className="note-divider">{'\u00B7'}</span>
          {' Wards, rooms, and beds are loaded from the active hospital branch.'}
        </span>
      </div>
      {setupLoading ? (
        <div className="facility-setup-panel" role="status">Loading facility setup status...</div>
      ) : setupError && !facilitySetup ? (
        <div className="facility-setup-panel facility-setup-error" role="alert">
          <strong>Facility setup status unavailable</strong>
          <span>{setupError}</span>
          <button type="button" className="secondary-button" onClick={retryFacilitySetup}>Retry</button>
        </div>
      ) : facilitySetup?.setupStatus === 'NOT_STARTED' ? (
        <div className="facility-setup-panel" role="status">
          <LockKeyhole size={18} />
          <div>
            <strong>No facility addition in progress</strong>
            <span>New records stay private until the required ward, room, and available bed are added.</span>
          </div>
        </div>
      ) : null}
      <section className="summary-grid" aria-label="Facility summary">
        <SummaryCard
          icon={<Building2 size={17} />}
          label="Total wards"
          value={wards.length}
          supporting={`${wards.filter((ward) => ward.status === 'Active').length} active`}
          tint="blue"
        />
        <SummaryCard
          icon={<ClipboardList size={17} />}
          label="Total rooms"
          value={rooms.length}
          supporting={`${rooms.filter((room) => room.status === 'Active').length} active`}
          tint="violet"
        />
        <SummaryCard
          icon={<BedDouble size={17} />}
          label="Active beds"
          value={totalBeds}
          supporting={`${occupancyCounts.Available} available now`}
          tint="teal"
        />
      </section>
      <section className="records-panel">
        <div className="records-topline">
          <div>
            <span className="eyebrow">FACILITY DIRECTORY</span>
            <h2>Manage your spaces</h2>
          </div>
          <span className="record-total">
            {filteredRows.length} {filteredRows.length === 1 ? 'record' : 'records'}
          </span>
        </div>
        <div className="tabs-row" role="tablist" aria-label="Facility type">
          {tabs.map(({ id, label, icon: Icon }) => (
            <button
              role="tab"
              aria-selected={activeTab === id}
              className={`tab-button ${activeTab === id ? 'tab-active' : ''}`}
              onClick={() => {
                setActiveTab(id);
                setSearch('');
                setStatusFilter('Active');
                setOccupancyFilter('All occupancy');
              }}
              key={id}
            >
              <Icon size={15} />
              {label}
              <span className="tab-count">
                {id === 'ward' ? wards.length : id === 'room' ? rooms.length : beds.length}
              </span>
            </button>
          ))}
        </div>
        <div className="filters-row">
          <label className="search-field">
            <Search size={16} />
            <span className="sr-only">
              {'Search '}
              {activeTab}s
            </span>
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
          </label>
          <PopupFilterMenu
            ariaLabel="Configuration status"
            className="filter-menu-button"
            label="Status"
            onChange={setStatusFilter}
            options={['All statuses', 'Active', 'Inactive', 'Archived'].map((status) => ({
              value: status,
              label: status,
            }))}
            startIcon={<Filter size={15} />}
            value={statusFilter}
          />
          {activeTab === 'bed' && (
            <PopupFilterMenu
              ariaLabel="Occupancy status"
              className="filter-menu-button occupancy-filter"
              label="Occupancy"
              onChange={setOccupancyFilter}
              options={['All occupancy', ...occupancyOptions].map((status) => ({
                value: status,
                label: status,
              }))}
              startIcon={<SlidersHorizontal size={15} />}
              value={occupancyFilter}
            />
          )}
          <button
            className="filter-reset"
            onClick={() => {
              setSearch('');
              setStatusFilter('Active');
              setOccupancyFilter('All occupancy');
            }}
          >
            Reset
          </button>
        </div>
        {loading ? (
          <div className="empty-state" role="status">
            <strong>Loading facility inventory</strong>
            <span>Retrieving wards, rooms, and beds for this branch.</span>
          </div>
        ) : error ? (
          <div className="empty-state" role="alert">
            <strong>Facility inventory could not be loaded</strong>
            <span>{error}</span>
            <button className="filter-reset" onClick={onRetry}>
              Retry
            </button>
          </div>
        ) : activeTab === 'ward' ? (
          <WardList
            rows={filteredRows}
            wards={wardCounts}
            rooms={rooms}
            beds={beds}
            onOpen={onSelectRecord}
          />
        ) : activeTab === 'room' ? (
          <RoomList
            rows={filteredRows}
            wards={wardCounts}
            rooms={rooms}
            beds={beds}
            onOpen={onSelectRecord}
          />
        ) : (
          <BedList
            rows={filteredRows}
            wards={wardCounts}
            rooms={rooms}
            beds={beds}
            onOpen={onSelectRecord}
          />
        )}
        <div className="table-footer">
          <span>
            {'Showing '}
            <strong>{filteredRows.length}</strong>
            {' of '}
            <strong>{currentRows.length}</strong> {activeTab}
            {' records'}
          </span>
          <span className="static-caption">{'Live data \u00B7 scoped to the active branch'}</span>
        </div>
      </section>
      <footer className="page-footer">
        <span>Careflow Hospital Administration</span>
        <span>
          {'Ward / Room / Bed Management '}
          <i>{'\u00B7'}</i>
          Live branch data
        </span>
      </footer>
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
=======
export default function WardRoomBedManagement({ activeTab, setActiveTab, openCreate, wards, rooms, beds, totalBeds, occupancyCounts, occupancyOptions, percentages, filteredRows, wardCounts, currentRows, search, setSearch, statusFilter, setStatusFilter, occupancyFilter, setOccupancyFilter, onSelectRecord }) {
  return (<div className="page-content"><div className="breadcrumbs"><span>Hospital Admin</span><ChevronRight size={13} /><span>Facilities</span><ChevronRight size={13} /><strong>Ward / Room / Bed Management</strong></div><section className="page-heading"><div><div className="title-line"><h1>Ward / Room / Bed Management</h1><span className="management-badge"><ShieldCheck size={12} />{" Management"}</span></div><p>Configure your care spaces and keep bed capacity in view.</p></div><button className="primary-button" onClick={openCreate}><FilePlus2 size={16} />{" Add "}{activeTab === 'ward' ? 'Ward' : activeTab === 'room' ? 'Room' : 'Bed'}</button></section><div className="prototype-note"><Sparkles size={14} /><span><strong>Interactive prototype</strong><span className="note-divider">{"\u00B7"}</span>{" Sample records only; changes reset when you leave this preview."}</span></div><section className="summary-grid" aria-label="Facility summary"><SummaryCard icon={<Building2 size={17} />} label="Total wards" value={wards.length} supporting={`${wards.filter((ward) => ward.status === 'Active').length} active`} tint="blue" /><SummaryCard icon={<ClipboardList size={17} />} label="Total rooms" value={rooms.length} supporting={`${rooms.filter((room) => room.status === 'Active').length} active`} tint="violet" /><SummaryCard icon={<BedDouble size={17} />} label="Total beds" value={totalBeds} supporting={`${occupancyCounts.Available} available now`} tint="teal" /></section><section className="occupancy-panel"><div className="occupancy-head"><div><span className="eyebrow">CAPACITY SNAPSHOT</span><h2>Bed occupancy overview</h2></div><span className="updated-label"><span className="live-dot" />{" Sample unit status"}</span></div><div className="occupancy-content"><div className="occupancy-track" role="img" aria-label={occupancyOptions.map((status) => `${status}: ${occupancyCounts[status]}`).join(', ')}>{occupancyOptions.map((status) => <span className={`occupancy-segment segment-${status.toLowerCase()}`} style={{ width: `${totalBeds ? (occupancyCounts[status] / totalBeds) * 100 : 0}%` }} key={status} />)}</div><div className="occupancy-legend">{occupancyOptions.map((status) => <div className="occupancy-stat" key={status}><span className={`legend-dot dot-${status.toLowerCase()}`} /><span className="legend-name">{status}</span><strong>{occupancyCounts[status]}</strong><span className="legend-percent">{percentages[status]}{"%"}</span></div>)}</div></div></section><section className="records-panel"><div className="records-topline"><div><span className="eyebrow">FACILITY DIRECTORY</span><h2>Manage your spaces</h2></div><span className="record-total">{filteredRows.length}{" "}{filteredRows.length === 1 ? 'record' : 'records'}</span></div><div className="tabs-row" role="tablist" aria-label="Facility type">{tabs.map(({ id, label, icon: Icon }) => <button role="tab" aria-selected={activeTab === id} className={`tab-button ${activeTab === id ? 'tab-active' : ''}`} onClick={() => { setActiveTab(id); setSearch(''); setStatusFilter('All statuses'); setOccupancyFilter('All occupancy'); }} key={id}><Icon size={15} />{label}<span className="tab-count">{id === 'ward' ? wards.length : id === 'room' ? rooms.length : beds.length}</span></button>)}</div><div className="filters-row"><label className="search-field"><Search size={16} /><span className="sr-only">{"Search "}{activeTab}{"s"}</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder={activeTab === 'ward' ? 'Search by ward name or code...' : activeTab === 'room' ? 'Search rooms, wards or codes...' : 'Search beds, rooms or codes...'} /></label><label className="filter-select"><Filter size={15} /><span className="sr-only">Configuration status</span><select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}><option>All statuses</option><option>Active</option><option>Inactive</option></select></label>{activeTab === 'bed' && <label className="filter-select occupancy-filter"><SlidersHorizontal size={15} /><span className="sr-only">Occupancy status</span><select value={occupancyFilter} onChange={(event) => setOccupancyFilter(event.target.value)}><option>All occupancy</option>{occupancyOptions.map((status) => <option key={status}>{status}</option>)}</select></label>}<button className="filter-reset" onClick={() => { setSearch(''); setStatusFilter('All statuses'); setOccupancyFilter('All occupancy'); }}>Reset</button></div>{activeTab === 'ward' ? <WardList rows={filteredRows} wards={wardCounts} rooms={rooms} beds={beds} onOpen={onSelectRecord} /> : activeTab === 'room' ? <RoomList rows={filteredRows} wards={wardCounts} rooms={rooms} beds={beds} onOpen={onSelectRecord} /> : <BedList rows={filteredRows} wards={wardCounts} rooms={rooms} beds={beds} onOpen={onSelectRecord} />}<div className="table-footer"><span>{"Showing "}<strong>{filteredRows.length}</strong>{" of "}<strong>{currentRows.length}</strong>{" "}{activeTab}{" records"}</span><span className="static-caption">{"Sample data \u00B7 not connected to a live system"}</span></div></section><footer className="page-footer"><span>Careflow Hospital Administration</span><span>{"Ward / Room / Bed Management "}<i>{"\u00B7"}</i>{" Prototype"}</span></footer></div>);
}

function SummaryCard({ icon, label, value, supporting, tint }) {
  return <article className="summary-card"><div className={`summary-icon tint-${tint}`}>{icon}</div><div className="summary-copy"><span>{label}</span><strong>{value}</strong><small>{supporting}</small></div><div className="summary-spark" aria-hidden="true"><span /><span /><span /><span /><span /></div></article>;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
}

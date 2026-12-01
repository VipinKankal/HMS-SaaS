import { useEffect, useState } from 'react';
import {
  Filter,
  Search,
  Sparkles,
  BedDouble,
  Building2,
  FilePlus2,
  ShieldCheck,
  ChevronRight,
  ClipboardList,
  SlidersHorizontal,
  CircleCheck,
  CircleAlert,
} from 'lucide-react';

import BedList from './components/BedList';
import WardList from './components/WardList';
import RoomList from './components/RoomList';
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';
import { completeFacilitySetup, getFacilitySetup } from './services/wardRoomBedApi';

const tabs = [
  { id: 'ward', label: 'Wards', icon: Building2 },
  { id: 'room', label: 'Rooms', icon: ClipboardList },
  { id: 'bed', label: 'Beds', icon: BedDouble },
];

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
  const [facilitySetupLoading, setFacilitySetupLoading] = useState(true);
  const [facilitySetupError, setFacilitySetupError] = useState('');

  const reloadFacilitySetup = async () => {
    setFacilitySetupLoading(true);
    setFacilitySetupError('');
    try {
      setFacilitySetup(await getFacilitySetup());
    } catch (setupError) {
      setFacilitySetupError(setupError instanceof Error ? setupError.message : 'Unable to load setup status.');
    } finally {
      setFacilitySetupLoading(false);
    }
  };

  useEffect(() => {
    reloadFacilitySetup();
  }, [wards.length, rooms.length, beds.length]);

  const finishFacilitySetup = async () => {
    setFacilitySetupLoading(true);
    setFacilitySetupError('');
    try {
      setFacilitySetup(await completeFacilitySetup());
    } catch (setupError) {
      setFacilitySetupError(setupError instanceof Error ? setupError.message : 'Unable to complete facility setup.');
    } finally {
      setFacilitySetupLoading(false);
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
      {!facilitySetupLoading && !facilitySetupError && facilitySetup && (
        facilitySetup.setupStatus === 'SETUP_COMPLETED' ? (
          <div className="facility-setup-complete" role="status">
            <CircleCheck size={18} />
            <div>
              <strong>Facility setup completed</strong>
              <span>Ward, room, and bed configuration is ready for completed-setup users.</span>
            </div>
          </div>
        ) : (
          <section className="facility-setup-panel" aria-label="Facility setup progress">
            <div className="facility-setup-header">
              <div className="facility-setup-title">
                <CircleAlert size={18} />
                <div>
                  <span className="eyebrow">FACILITY SETUP</span>
                  <h2>Complete branch setup</h2>
                  <p>All requirements must be active and complete.</p>
                </div>
              </div>
              <button
                type="button"
                className="primary-button"
                disabled={!facilitySetup.canComplete}
                onClick={finishFacilitySetup}
              >
                Complete Setup
              </button>
            </div>
            <ul className="facility-setup-checklist">
              {facilitySetup.requirements.map((requirement) => (
                <li key={requirement.key} className={requirement.complete ? 'is-ready' : ''}>
                  {requirement.complete ? <CircleCheck size={14} /> : <CircleAlert size={14} />}
                  <span>{requirement.label} ({requirement.count})</span>
                </li>
              ))}
            </ul>
          </section>
        )
      )}
      {facilitySetupError && (
        <div className="facility-setup-panel facility-setup-error" role="alert">
          <strong>Facility setup status unavailable</strong>
          <span className="facility-setup-error-text">{facilitySetupError}</span>
          <button type="button" className="secondary-button" onClick={reloadFacilitySetup}>Retry</button>
        </div>
      )}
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
}

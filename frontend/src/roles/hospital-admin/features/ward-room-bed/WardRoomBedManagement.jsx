import {
  Filter,
  Search,
  Sparkles,
  BedDouble,
  Building2,
  FilePlus2,
  RefreshCw,
  ShieldCheck,
  ChevronRight,
  ClipboardList,
  SlidersHorizontal,
} from 'lucide-react';

import BedList from './components/BedList';
import WardList from './components/WardList';
import RoomList from './components/RoomList';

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
  percentages,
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
      <section className="occupancy-panel">
        <div className="occupancy-head">
          <div>
            <span className="eyebrow">CAPACITY SNAPSHOT</span>
            <h2>Bed occupancy overview</h2>
          </div>
          <button
            type="button"
            className="updated-label occupancy-refresh"
            onClick={onRetry}
            disabled={loading}
            aria-label="Refresh bed occupancy"
          >
            <RefreshCw size={12} className={loading ? 'is-spinning' : ''} />
            <span className="live-dot" />
            {loading ? 'Refreshing...' : 'Refresh live status'}
          </button>
        </div>
        <div className="occupancy-content">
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
                style={{ width: `${totalBeds ? (occupancyCounts[status] / totalBeds) * 100 : 0}%` }}
                key={status}
              />
            ))}
          </div>
          <div className="occupancy-legend">
            {occupancyOptions.map((status) => (
              <button
                type="button"
                className={`occupancy-stat ${
                  activeTab === 'bed' && occupancyFilter === status ? 'is-selected' : ''
                }`}
                aria-pressed={activeTab === 'bed' && occupancyFilter === status}
                onClick={() => {
                  setActiveTab('bed');
                  setSearch('');
                  setStatusFilter('All statuses');
                  setOccupancyFilter(occupancyFilter === status ? 'All occupancy' : status);
                }}
                key={status}
              >
                <span className={`legend-dot dot-${status.toLowerCase()}`} />
                <span className="legend-name">{status}</span>
                <strong>{occupancyCounts[status]}</strong>
                <span className="legend-percent">{percentages[status]}%</span>
              </button>
            ))}
          </div>
        </div>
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
                setStatusFilter('All statuses');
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
          <label className="filter-select">
            <Filter size={15} />
            <span className="sr-only">Configuration status</span>
            <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
              <option>All statuses</option>
              <option>Active</option>
              <option>Inactive</option>
            </select>
          </label>
          {activeTab === 'bed' && (
            <label className="filter-select occupancy-filter">
              <SlidersHorizontal size={15} />
              <span className="sr-only">Occupancy status</span>
              <select
                value={occupancyFilter}
                onChange={(event) => setOccupancyFilter(event.target.value)}
              >
                <option>All occupancy</option>
                {occupancyOptions.map((status) => (
                  <option key={status}>{status}</option>
                ))}
              </select>
            </label>
          )}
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

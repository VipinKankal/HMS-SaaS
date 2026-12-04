'use client';

import './CarePointWardPricing.css';

import { useMemo, useState } from 'react';
import {
  Clock3,
  Search,
  DoorOpen,
  BedDouble,
  Building2,
  HeartPulse,
  LayoutGrid,
  ChevronDown,
  CircleCheck,
} from 'lucide-react';

export default function CarePointWardPricing({
  data,
  loading,
  branchName,
  onHistory,
  onManage,
}) {
  const [query, setQuery] = useState('');
  const [wardFilter, setWardFilter] = useState('all');
  const [bedFilter, setBedFilter] = useState('all');
  const [openWards, setOpenWards] = useState(() => new Set());

  const wards = useMemo(
    () => data.filter((record) => record.kind === 'IPD_WARD'),
    [data]
  );
  const rooms = useMemo(
    () => data.filter((record) => record.kind === 'IPD_ROOM'),
    [data]
  );
  const beds = useMemo(
    () => data.filter((record) => record.kind === 'IPD_BED'),
    [data]
  );
  const configured = useMemo(() => beds.filter((bed) => bed.price != null).length, [beds]);
  const pending = beds.length - configured;
  const formatStatus = (value) =>
    String(value || 'Active')
      .toLowerCase()
      .replace(/(^|[\s_])\S/g, (letter) => letter.toUpperCase())
      .replace(/_/g, ' ');

  const normalizedQuery = query.trim().toLowerCase();
  const matchesRecord = (record) =>
    [record.name, record.code, record.category, record.wardName, record.roomNumber].some(
      (value) => value?.toLowerCase().includes(normalizedQuery)
    );
  const matchesBedFilter = (bed) => {
    if (bedFilter === 'all') return true;
    if (bedFilter === 'pending') return bed.price == null;
    return (bed.inventoryStatus || bed.operationalStatus || '').toLowerCase() === bedFilter;
  };
  const visibleWards = wards.filter((ward) => {
    if (wardFilter !== 'all' && ward.serviceId !== wardFilter) return false;
    if (!normalizedQuery) {
      return (
        bedFilter === 'all' ||
        beds.some((bed) => bed.wardId === ward.serviceId && matchesBedFilter(bed))
      );
    }
    return (
      matchesRecord(ward) ||
      rooms.some((room) => room.wardId === ward.serviceId && matchesRecord(room)) ||
      beds.some(
        (bed) =>
          bed.wardId === ward.serviceId &&
          matchesBedFilter(bed) &&
          matchesRecord(bed)
      )
    );
  });
  const visibleBedCount = visibleWards.reduce(
    (count, ward) =>
      count + beds.filter((bed) => bed.wardId === ward.serviceId && matchesBedFilter(bed)).length,
    0
  );

  const formatPrice = (value, currencyCode = 'INR') =>
    value == null
      ? 'Not set'
      : `${currencyCode === 'INR' ? '₹' : `${currencyCode} `}${Number(value).toLocaleString('en-IN')}`;

  const toggleWard = (serviceId) => {
    setOpenWards((current) => {
      const next = new Set(current);
      if (next.has(serviceId)) next.delete(serviceId);
      else next.add(serviceId);
      return next;
    });
  };

  return (
    <section className="carepoint-preview" aria-labelledby="carepoint-preview-title">
      <div className="carepoint-stats" aria-label="Pricing overview">
        <div className="carepoint-stat blue">
          <span className="carepoint-stat-icon"><BedDouble size={20} /></span>
          <div>
            <small>Total beds</small>
            <strong>{beds.length}</strong>
            <em>
              Across {wards.length} {wards.length === 1 ? 'ward' : 'wards'} · {rooms.length}{' '}
              {rooms.length === 1 ? 'room' : 'rooms'}
            </em>
          </div>
        </div>
        <div className="carepoint-stat green">
          <span className="carepoint-stat-icon"><CircleCheck size={20} /></span>
          <div>
            <small>Price configured</small>
            <strong>{configured}</strong>
            <em>{Math.round((configured / Math.max(beds.length, 1)) * 100)}% of total beds</em>
          </div>
        </div>
        <div className="carepoint-stat amber">
          <span className="carepoint-stat-icon"><Clock3 size={20} /></span>
          <div>
            <small>Pending price</small>
            <strong>{pending}</strong>
            <em>{Math.round((pending / Math.max(beds.length, 1)) * 100)}% of total beds</em>
          </div>
        </div>
      </div>

      <div className="carepoint-section-heading">
        <div>
          <h2 id="carepoint-preview-title">Wards &amp; beds</h2>
          <p>Browse by ward and room to manage individual bed prices.</p>
        </div>
        <span>
          {wards.length} {wards.length === 1 ? 'ward' : 'wards'} · {rooms.length}{' '}
          {rooms.length === 1 ? 'room' : 'rooms'} · {beds.length}{' '}
          {beds.length === 1 ? 'bed' : 'beds'}
          {branchName ? ` · ${branchName}` : ''}
        </span>
      </div>

      <div className="carepoint-toolbar">
        <label className="carepoint-search">
          <Search size={16} aria-hidden="true" />
          <span className="sr-only">Search ward, room, or bed</span>
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search ward, room or bed..."
          />
        </label>
        <div className="carepoint-controls">
          <label>
            <span className="sr-only">Filter by ward</span>
            <select value={wardFilter} onChange={(event) => setWardFilter(event.target.value)}>
              <option value="all">All wards</option>
              {wards.map((ward) => (
                <option key={ward.serviceId} value={ward.serviceId}>{ward.name}</option>
              ))}
            </select>
          </label>
          <label>
            <span className="sr-only">Filter beds</span>
            <select value={bedFilter} onChange={(event) => setBedFilter(event.target.value)}>
              <option value="all">All beds</option>
              <option value="available">Available</option>
              <option value="occupied">Occupied</option>
              <option value="pending">Pending price</option>
            </select>
          </label>
          <span className="carepoint-view-label">
            <LayoutGrid size={15} />
            Card view
          </span>
        </div>
      </div>

      {loading ? (
        <div className="carepoint-empty" role="status">Loading live ward, room, and bed pricing…</div>
      ) : visibleWards.length === 0 ? (
        <div className="carepoint-empty">
          <Search size={24} />
          <b>No matching wards or beds</b>
          <span>Try changing your search or filters.</span>
        </div>
      ) : (
        <div className="carepoint-wards">
          {visibleWards.map((ward) => {
            const wardRooms = rooms.filter((room) => room.wardId === ward.serviceId);
            const wardBeds = beds.filter(
              (bed) => bed.wardId === ward.serviceId && matchesBedFilter(bed)
            );
            const wardMatches = Boolean(normalizedQuery && matchesRecord(ward));
            const visibleRooms = wardRooms.filter((room) => {
              if (!normalizedQuery || wardMatches) return true;
              return (
                matchesRecord(room) ||
                wardBeds.some(
                  (bed) =>
                    bed.roomId === room.serviceId &&
                    (matchesRecord(bed) || !normalizedQuery)
                )
              );
            });
            const expanded =
              openWards.has(ward.serviceId) ||
              Boolean(normalizedQuery) ||
              bedFilter !== 'all';
            const operationalStatus = (ward.operationalStatus || 'Active')
              .toLowerCase()
              .replace(/_/g, '-');

            return (
              <article
                className={`carepoint-ward ${expanded ? 'expanded' : ''}`}
                key={ward.serviceId}
              >
                <button
                  type="button"
                  className="carepoint-ward-header"
                  aria-expanded={expanded}
                  onClick={() => toggleWard(ward.serviceId)}
                >
                  <span className="carepoint-ward-icon"><Building2 size={19} /></span>
                  <span className="carepoint-ward-info">
                    <strong>{ward.name}</strong>
                    <small>
                      {ward.code} · {wardRooms.length}{' '}
                      {wardRooms.length === 1 ? 'room' : 'rooms'} shown
                    </small>
                  </span>
                  <span className="carepoint-ward-meta">
                    <b>{wardBeds.length} {wardBeds.length === 1 ? 'bed' : 'beds'} shown</b>
                    <em className={`carepoint-ward-status ${operationalStatus}`}>
                      {formatStatus(ward.operationalStatus)}
                    </em>
                  </span>
                  <ChevronDown size={18} className="carepoint-chevron" />
                </button>

                {expanded && (
                  <div className="carepoint-ward-content">
                    {visibleRooms.map((room) => {
                      const roomMatches = Boolean(normalizedQuery && matchesRecord(room));
                      const roomBeds = wardBeds.filter(
                        (bed) =>
                          bed.roomId === room.serviceId &&
                          (!normalizedQuery ||
                            wardMatches ||
                            roomMatches ||
                            matchesRecord(bed))
                      );
                      if (bedFilter !== 'all' && roomBeds.length === 0) return null;

                      return (
                        <section className="carepoint-room" key={room.serviceId}>
                          <header className="carepoint-room-header">
                            <span className="carepoint-room-title">
                              <DoorOpen size={17} />
                              <strong>{room.name}</strong>
                              <small>{room.code} · {room.category}</small>
                            </span>
                            <span>{roomBeds.length} {roomBeds.length === 1 ? 'bed' : 'beds'}</span>
                          </header>
                          <div className="carepoint-beds">
                            {roomBeds.map((bed) => {
                              const pendingPrice = bed.price == null;
                              const bedStatus = pendingPrice
                                ? 'pending'
                                : (bed.inventoryStatus || bed.operationalStatus || 'available')
                                    .toLowerCase();
                              return (
                                <article className="carepoint-bed" key={bed.serviceId}>
                                  <div className="carepoint-bed-top">
                                    <span className="carepoint-bed-label">
                                      <span className="carepoint-bed-icon"><BedDouble size={16} /></span>
                                      <span>
                                        <strong>{bed.name}</strong>
                                        <small>{bed.code}</small>
                                      </span>
                                    </span>
                                    <span className={`carepoint-status ${bedStatus}`}>
                                      {pendingPrice
                                        ? 'Pending price'
                                        : formatStatus(bed.operationalStatus)}
                                    </span>
                                  </div>
                                  <div className="carepoint-bed-bottom">
                                    <div className="carepoint-price-details">
                                      <div className="carepoint-rate">
                                        <small>DAILY RATE</small>
                                        <strong>
                                          {formatPrice(bed.price, bed.currencyCode)}
                                          {bed.price != null && <em> / day</em>}
                                        </strong>
                                      </div>
                                      <div className="carepoint-version">
                                        <small>PRICE VERSION</small>
                                        <strong className={bed.version ? 'carepoint-version-tag' : 'carepoint-version-empty'}>
                                          {bed.version || 'No version'}
                                        </strong>
                                      </div>
                                    </div>
                                    <div className="carepoint-actions">
                                      <button type="button" onClick={() => onHistory(bed)}>
                                        Price history
                                      </button>
                                      <button type="button" onClick={() => onManage(bed)}>
                                        {pendingPrice ? 'Set price' : 'Edit price'}
                                      </button>
                                    </div>
                                  </div>
                                </article>
                              );
                            })}
                          </div>
                        </section>
                      );
                    })}
                  </div>
                )}
              </article>
            );
          })}
        </div>
      )}

      {!loading && visibleWards.length > 0 && (
        <p className="carepoint-footnote">
          <HeartPulse size={14} />
          Showing {visibleBedCount} {visibleBedCount === 1 ? 'bed' : 'beds'} across{' '}
          {visibleWards.length}{' '}
          {visibleWards.length === 1 ? 'ward' : 'wards'} for {branchName}.
        </p>
      )}
    </section>
  );
}

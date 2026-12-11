import '../ward-room-bed/CarePointWardPricing.css';
import './CarePointIpdPricing.css';

import { useMemo, useState } from 'react';
import { Clock3, Search, BedDouble, CircleCheck } from 'lucide-react';

export default function CarePointIpdPricing({
  data,
  loading,
  branchName,
  onHistory,
  onManage,
}) {
  const [query, setQuery] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('all');
  const [statusFilter, setStatusFilter] = useState('all');

  const categories = useMemo(
    () => [...new Set(data.map((record) => record.category).filter(Boolean))].sort(),
    [data]
  );
  const priced = data.filter((record) => record.status === 'Priced').length;
  const unpriced = data.filter((record) => record.status === 'Unpriced').length;
  const normalizedQuery = query.trim().toLowerCase();
  const visibleRecords = data.filter((record) => {
    const matchesQuery = [record.name, record.code, record.category].some((value) =>
      value?.toLowerCase().includes(normalizedQuery)
    );
    const matchesCategory =
      categoryFilter === 'all' || record.category === categoryFilter;
    const matchesStatus =
      statusFilter === 'all' || record.status.toLowerCase() === statusFilter;
    return matchesQuery && matchesCategory && matchesStatus;
  });

  const formatPrice = (record) =>
    record.price == null
      ? 'Not set'
      : `₹${Number(record.price).toLocaleString('en-IN')} / admission`;

  return (
    <section className="carepoint-preview" aria-labelledby="carepoint-ipd-title">
      <div className="carepoint-stats" aria-label="IPD package pricing overview">
        <div className="carepoint-stat blue">
          <span className="carepoint-stat-icon"><BedDouble size={20} /></span>
          <div>
            <small>Total packages</small>
            <strong>{data.length}</strong>
            <em>For {branchName}</em>
          </div>
        </div>
        <div className="carepoint-stat green">
          <span className="carepoint-stat-icon"><CircleCheck size={20} /></span>
          <div>
            <small>Price configured</small>
            <strong>{priced}</strong>
            <em>{Math.round((priced / Math.max(data.length, 1)) * 100)}% of packages</em>
          </div>
        </div>
        <div className="carepoint-stat amber">
          <span className="carepoint-stat-icon"><Clock3 size={20} /></span>
          <div>
            <small>Pending price</small>
            <strong>{unpriced}</strong>
            <em>{Math.round((unpriced / Math.max(data.length, 1)) * 100)}% of packages</em>
          </div>
        </div>
      </div>

      <div className="carepoint-section-heading">
        <div>
          <h2 id="carepoint-ipd-title">IPD packages</h2>
          <p>Browse admission packages and manage their published prices.</p>
        </div>
        <span>
          {data.length} {data.length === 1 ? 'package' : 'packages'} · {branchName}
        </span>
      </div>

      <div className="carepoint-toolbar">
        <label className="carepoint-search">
          <Search size={16} aria-hidden="true" />
          <span className="sr-only">Search IPD packages</span>
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search package, code, or category..."
          />
        </label>
        <div className="carepoint-controls">
          <label>
            <span className="sr-only">Filter by category</span>
            <select
              value={categoryFilter}
              onChange={(event) => setCategoryFilter(event.target.value)}
            >
              <option value="all">All categories</option>
              {categories.map((category) => (
                <option key={category} value={category}>{category}</option>
              ))}
            </select>
          </label>
          <label>
            <span className="sr-only">Filter by pricing status</span>
            <select
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value)}
            >
              <option value="all">All pricing</option>
              <option value="priced">Price configured</option>
              <option value="unpriced">Pending price</option>
              <option value="inactive">Inactive</option>
            </select>
          </label>
          <span className="carepoint-view-label">Card view</span>
        </div>
      </div>

      {loading ? (
        <div className="carepoint-empty" role="status">Loading IPD package pricing…</div>
      ) : visibleRecords.length === 0 ? (
        <div className="carepoint-empty">
          <Search size={24} />
          <b>No matching IPD packages</b>
          <span>Try changing your search or filters.</span>
        </div>
      ) : (
        <div className="carepoint-package-grid">
          {visibleRecords.map((record) => {
            const statusClass =
              record.status === 'Priced'
                ? 'priced'
                : record.status === 'Inactive'
                  ? 'inactive'
                  : 'pending';
            return (
              <article className="carepoint-package-card" key={record.serviceId}>
                <div className="carepoint-package-header">
                  <span className="carepoint-package-icon"><BedDouble size={18} /></span>
                  <div className="carepoint-package-name">
                    <strong>{record.name}</strong>
                    <small>{record.code} · {record.category}</small>
                  </div>
                  <span className={`carepoint-package-status ${statusClass}`}>
                    {record.status === 'Unpriced' ? 'Pending price' : record.status}
                  </span>
                </div>
                <div className="carepoint-package-footer">
                  <div className="carepoint-package-price-details">
                    <div>
                      <small>PACKAGE RATE</small>
                      <strong>{formatPrice(record)}</strong>
                    </div>
                    <div className="carepoint-version">
                      <small>PRICE VERSION</small>
                      <strong className={record.version ? 'carepoint-version-tag' : 'carepoint-version-empty'}>
                        {record.version || 'No version'}
                      </strong>
                    </div>
                  </div>
                  <div className="carepoint-package-actions">
                    <button type="button" onClick={() => onHistory(record)}>Price history</button>
                    {record.status !== 'Inactive' && (
                      <button
                        type="button"
                        className="carepoint-primary-action"
                        onClick={() => onManage(record)}
                      >
                        {record.price == null ? 'Set price' : 'Edit price'}
                      </button>
                    )}
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}

      {!loading && visibleRecords.length > 0 && (
        <p className="carepoint-footnote">
          Showing {visibleRecords.length} of {data.length} IPD packages for {branchName}.
        </p>
      )}
    </section>
  );
}

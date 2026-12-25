import { useMemo, useState, useEffect } from 'react';
import { X, Clock3, Search, ChevronDown, ChevronLeft, ChevronRight, CheckCircle2, FlaskConical, ClipboardList } from 'lucide-react';

export function PatientRequestsWorkflow({
  requests,
  accessions,
  onCreateSample,
  onNotice
}) {
  const [query, setQuery] = useState('');
  const [priorityFilter, setPriorityFilter] = useState('All priorities');
  const [statusFilter, setStatusFilter] = useState('All statuses');
  const [page, setPage] = useState(1);
  const pageSize = 8;
  const counts = useMemo(() => {
    const accessioned = requests.filter(request => accessions[request.id]).length;
    return {
      total: requests.length,
      awaiting: requests.length - accessioned,
      accessioned,
      stat: requests.filter(request => request.priority === 'STAT').length,
      urgent: requests.filter(request => request.priority === 'Urgent').length
    };
  }, [requests, accessions]);
  const visible = useMemo(() => {
    const term = query.trim().toLowerCase();
    return requests.filter(request => {
      const accessioned = Boolean(accessions[request.id]);
      if (priorityFilter !== 'All priorities' && request.priority !== priorityFilter) return false;
      if (statusFilter === 'Awaiting collection' && accessioned) return false;
      if (statusFilter === 'Sample created' && !accessioned) return false;
      if (!term) return true;
      return [request.id, request.patient, request.patientId, request.test, request.department].some(value => value.toLowerCase().includes(term));
    });
  }, [requests, accessions, query, priorityFilter, statusFilter]);
  const totalPages = Math.max(1, Math.ceil(visible.length / pageSize));
  const paged = visible.slice((page - 1) * pageSize, page * pageSize);
  const rangeStart = visible.length ? (page - 1) * pageSize + 1 : 0;
  const rangeEnd = Math.min(page * pageSize, visible.length);
  useEffect(() => {
    setPage(1);
  }, [query, priorityFilter, statusFilter]);
  useEffect(() => {
    setPage(current => Math.min(current, totalPages));
  }, [totalPages]);
  return <section className="sample-workspace request-workspace" aria-label="Patient requests">
    <div className="sample-page-heading">
      <div>
        <div className="sample-page-eyebrow">ORDER QUEUE <i /> CENTRAL LAB</div>
        <h2>Patient Requests</h2>
        <p>Review incoming test orders and create samples for collection.</p>
      </div>
      <div className="sample-heading-actions">
        <button type="button" className="button button-secondary" onClick={() => onNotice(`${counts.awaiting} patient requests awaiting sample collection.`)}><ClipboardList size={15} />Awaiting {counts.awaiting}</button>
      </div>
    </div>
    <div className="collection-metrics" aria-label="Patient requests summary">
      <article><span>Total Requests</span><strong>{counts.total}</strong><small><ClipboardList size={13} />Received today</small></article>
      <article><span>Awaiting Collection</span><strong>{counts.awaiting}</strong><small><Clock3 size={13} />No sample yet</small></article>
      <article><span>Samples Created</span><strong>{counts.accessioned}</strong><small><FlaskConical size={13} />Accessioned</small></article>
      <article className="metric-urgent"><span>STAT Priority</span><strong>{counts.stat}</strong><small><Clock3 size={13} />Collect first</small></article>
      <article><span>Urgent</span><strong>{counts.urgent}</strong><small><Clock3 size={13} />Priority queue</small></article>
    </div>
    <section className="sample-panel">
      <div className="sample-toolbar">
        <label className="sample-search"><Search size={16} /><input aria-label="Search patient requests" placeholder="Search request, patient or test" value={query} onChange={event => setQuery(event.target.value)} />{query && <button type="button" aria-label="Clear search" onClick={() => setQuery('')}><X size={14} /></button>}</label>
        <label className="sample-filter"><span className="sr-only">Priority filter</span><select value={priorityFilter} onChange={event => setPriorityFilter(event.target.value)}><option>All priorities</option><option>STAT</option><option>Urgent</option><option>Routine</option></select><ChevronDown size={14} /></label>
        <label className="sample-filter"><span className="sr-only">Status filter</span><select value={statusFilter} onChange={event => setStatusFilter(event.target.value)}><option>All statuses</option><option>Awaiting collection</option><option>Sample created</option></select><ChevronDown size={14} /></label>
      </div>
      <div className="sample-table-scroll">
        <table className="sample-table request-table">
          <thead><tr><th>Request</th><th>Patient</th><th>Test</th><th>Priority</th><th>Requested</th><th>Status</th><th>Action</th></tr></thead>
          <tbody>
            {paged.length === 0 && <tr><td colSpan={7} className="request-empty">No patient requests match the current filters.</td></tr>}
            {paged.map(request => {
              const accession = accessions[request.id];
              return <tr key={request.id}>
                <td><strong className="sample-queue-accession">{request.id}</strong><small className="sample-department">{request.patientId}</small></td>
                <td><strong className="sample-patient-name">{request.patient}</strong><small className="sample-department">{request.age} yrs · {request.sex}</small></td>
                <td className="sample-tests-cell">{request.test}<small className="sample-department">{request.department}</small></td>
                <td><span className={`sample-priority ${request.priority.toLowerCase()}`}><i />{request.priority}</span></td>
                <td>{request.requestedAt}</td>
                <td>{accession ? <span className="collection-status collected">Accessioned</span> : <span className="collection-status pending">Awaiting collection</span>}</td>
                <td>{accession ? <span className="request-created" title={`Sample ${accession} created`}><CheckCircle2 size={13} />{accession}</span> : <button type="button" className="request-create-button" aria-label={`Open new sample form for ${request.patient}, ${request.id}`} onClick={() => onCreateSample(request)}>New sample</button>}</td>
              </tr>;
            })}
          </tbody>
        </table>
      </div>
      <div className="sample-table-footer">
        <span className="sample-page-count">Showing {rangeStart}–{rangeEnd} of {visible.length} patient requests{visible.length > pageSize && <> · Page {page} of {totalPages}</>}</span>
        {visible.length > pageSize && <nav className="sample-pagination" aria-label="Patient requests pagination">
          <button type="button" aria-label="Previous page" disabled={page === 1} onClick={() => setPage(current => Math.max(1, current - 1))}><ChevronLeft size={14} /></button>
          {Array.from({ length: totalPages }, (_, index) => index + 1).map(pageNumber => <button type="button" key={pageNumber} aria-label={`Page ${pageNumber}`} aria-current={page === pageNumber ? 'page' : undefined} onClick={() => setPage(pageNumber)}>{pageNumber}</button>)}
          <button type="button" aria-label="Next page" disabled={page === totalPages} onClick={() => setPage(current => Math.min(totalPages, current + 1))}><ChevronRight size={14} /></button>
        </nav>}
      </div>
    </section>
  </section>;
}
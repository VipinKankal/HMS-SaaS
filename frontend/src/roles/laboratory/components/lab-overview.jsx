import { useState } from 'react';
import { Search, FileText, UsersRound, ArrowUpRight, ChevronRight, ArrowDownRight, MoreHorizontal } from 'lucide-react';

import { metrics, requests, resultQueue, availableTests } from '../services/overviewService';

export function LabOverview({
  onNavigate,
  onRejectSample,
  onCollectSample,
  onNotice,
  pendingSamples
}) {
  const sampleQueue = pendingSamples.slice(0, 3);
  const resultQueuePreview = resultQueue.slice(0, 5);
  const [recentPage, setRecentPage] = useState(1);
  const recentPageSize = 4;
  const recentPageCount = Math.max(1, Math.ceil(requests.length / recentPageSize));
  const recentPageRequests = requests.slice((recentPage - 1) * recentPageSize, recentPage * recentPageSize);
  const recentRangeStart = recentPageRequests.length ? (recentPage - 1) * recentPageSize + 1 : 0;
  const recentRangeEnd = Math.min(recentPage * recentPageSize, requests.length);

  return (
    <div className="lab-overview">
      <div className="overview-intro">
        <div>
          <span className="overview-kicker">TUESDAY, OCTOBER 21 <i /> CENTRAL LAB</span>
          <h2>
            Good morning, Rachel <span>—</span> here’s your lab at a glance.
          </h2>
          <p>Stay on top of samples, results, and the work that needs your attention.</p>
        </div>
      </div>

      <section className="overview-metrics" aria-label="Laboratory overview metrics">
        {metrics.map(({ label, value, change, trend, icon: Icon, color, caption }) => (
          <article className="overview-metric" key={label}>
            <div className="metric-top">
              <span className={`metric-icon ${color}`}>
                <Icon size={17} />
              </span>
              <button
                aria-label={`Options for ${label}`}
                className="overview-more"
                onClick={() => onNotice(`${label} options`)}
              >
                <MoreHorizontal size={18} />
              </button>
            </div>
            <span className="metric-label">{label}</span>
            <div className="metric-value-row">
              <strong>{value}</strong>
              {!['Today’s orders', 'Collected', 'Awaiting results'].includes(label) && (
                <span className={`metric-change ${trend}`}>
                  {trend === 'down' ? (
                    <ArrowDownRight size={13} />
                  ) : trend === 'up' ? (
                    <ArrowUpRight size={13} />
                  ) : null}
                  {change}
                </span>
              )}
            </div>
            {!['Today’s orders', 'Collected', 'Awaiting results'].includes(label) && (
              <div className="metric-caption">{caption}</div>
            )}
          </article>
        ))}
      </section>

      <div className="overview-panels dashboard-feature-panels">
        <section className="overview-panel dashboard-result-panel" aria-labelledby="dashboard-result-title">
          <header className="overview-panel-header result-panel-header">
            <div>
              <span className="panel-eyebrow">RESULTS WORKFLOW</span>
              <h3 id="dashboard-result-title">
                Result Entry <span className="result-pending-count">8 pending</span>
              </h3>
              <p>Continue entering and validating collected results</p>
            </div>
            <button className="recent-link result-open-link" onClick={() => onNavigate('Result Entry')}>
              Open Result Entry <ChevronRight size={14} />
            </button>
          </header>
          <div className="dashboard-result-list">
            {resultQueuePreview.map(item => (
              <article className="dashboard-result-row" key={item.accession}>
                <span className="result-file-icon">
                  <FileText size={16} />
                </span>
                <div className="dashboard-result-info">
                  <strong>
                    {item.accession} <span>{item.patient}</span>
                  </strong>
                  <small>
                    {item.test} <i /> {item.department} <i /> Collected {item.collected}
                  </small>
                </div>
                <span className={`request-status ${item.tone}`}>
                  <i />
                  {item.state}
                </span>
                <button
                  className="result-enter-button"
                  aria-label={`Enter results for ${item.patient}, ${item.accession}`}
                  onClick={() => onNavigate('Result Entry')}
                >
                  Enter results <ChevronRight size={13} />
                </button>
              </article>
            ))}
          </div>
          <footer className="result-queue-footer">
            <span>
              Showing {resultQueuePreview.length ? `1–${resultQueuePreview.length}` : '0'} of 8 orders awaiting entry
            </span>
            <button onClick={() => onNavigate('Result Entry')}>
              View full queue <ChevronRight size={13} />
            </button>
          </footer>
        </section>

        <section className="overview-panel test-catalog-panel" aria-labelledby="dashboard-test-catalog-title">
          <header className="overview-panel-header test-catalog-header">
            <div>
              <span className="panel-eyebrow">LAB CONFIGURATION</span>
              <h3 id="dashboard-test-catalog-title">Available tests</h3>
              <p>{availableTests.length} active tests ready to order.</p>
            </div>
            <button className="recent-link" onClick={() => onNavigate('Test Master')}>
              Open Test Master <ChevronRight size={14} />
            </button>
          </header>
          <ul className="test-catalog-available-list" aria-label="Available tests">
            {availableTests.map(test => (
              <li className="test-catalog-row" key={test.code}>
                <span className="test-catalog-code">{test.code}</span>
                <span className="test-catalog-test-details">
                  <strong>{test.name}</strong>
                  <small>{test.department}</small>
                </span>
                <span className="test-catalog-status">
                  <i />
                  Available
                </span>
              </li>
            ))}
          </ul>
        </section>

        <section
          className="overview-panel sample-collection-panel"
          aria-labelledby="dashboard-sample-collection-title"
        >
          <header className="overview-panel-header sample-collection-header">
            <div>
              <span className="panel-eyebrow">COLLECTION WORKFLOW</span>
              <h3 id="dashboard-sample-collection-title">
                Sample Collection <span className="sample-pending-count">{pendingSamples.length} pending</span>
              </h3>
              <p>Collect and label samples waiting at intake</p>
            </div>
            <button className="recent-link" onClick={() => onNavigate('Sample Collection')}>
              Open Collection <ChevronRight size={14} />
            </button>
          </header>
          <div className="sample-collection-table-wrap">
            <table className="sample-collection-table">
              <thead>
                <tr>
                  <th scope="col">Sample</th>
                  <th scope="col">Test</th>
                  <th scope="col">Tube</th>
                  <th scope="col">Priority</th>
                  <th scope="col" className="sample-action-heading">Action</th>
                </tr>
              </thead>
              <tbody>
                {sampleQueue.length === 0 && (
                  <tr>
                    <td colSpan={5} className="sample-collection-empty">
                      No samples awaiting collection.
                    </td>
                  </tr>
                )}
                {sampleQueue.map(item => (
                  <tr key={item.accession}>
                    <td>
                      <strong className="sample-queue-accession">{item.accession}</strong>
                      <span className="sample-queue-secondary">{item.patient}</span>
                    </td>
                    <td>
                      <strong className="sample-queue-test">{item.tests}</strong>
                      <span className="sample-queue-secondary">{item.department}</span>
                    </td>
                    <td>{item.container}</td>
                    <td>
                      <span className={`sample-priority ${item.priority.toLowerCase()}`}>
                        <i />
                        {item.priority}
                      </span>
                    </td>
                    <td>
                      <div className="sample-collection-actions">
                        <button
                          type="button"
                          className="sample-collection-action"
                          aria-label={`Collect sample ${item.accession}`}
                          onClick={() => onCollectSample(item.accession)}
                        >
                          Collect
                        </button>
                        <button
                          type="button"
                          className="sample-collection-action reject"
                          aria-label={`Reject sample ${item.accession}`}
                          onClick={() => onRejectSample(item.accession)}
                        >
                          Reject
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <footer className="result-queue-footer">
            <span>
              Showing {sampleQueue.length} of {pendingSamples.length} samples awaiting collection
            </span>
            <button onClick={() => onNavigate('Sample Collection')}>
              View full queue <ChevronRight size={13} />
            </button>
          </footer>
        </section>
      </div>

      <section className="overview-panel recent-panel">
        <header className="overview-panel-header recent-header">
          <div>
            <span className="panel-eyebrow">LIVE QUEUE</span>
            <h3>Recent requests</h3>
            <p>Latest activity across your laboratory</p>
          </div>
          <div className="recent-actions">
            <button
              className="recent-search"
              aria-label="Search requests"
              onClick={() => onNotice('Use Result Entry to search all requests')}
            >
              <Search size={15} />
            </button>
          </div>
        </header>
        <div className="recent-table-wrap">
          <table className="recent-table">
            <thead>
              <tr>
                <th>REQUEST</th>
                <th>PATIENT</th>
                <th>TEST</th>
                <th>DEPARTMENT</th>
                <th>TIME</th>
                <th>STATUS</th>
              </tr>
            </thead>
            <tbody>
              {recentPageRequests.map(request => (
                <tr key={request.id}>
                  <td>
                    <button className="request-id" onClick={() => onNavigate('Result Entry')}>
                      {request.id}
                    </button>
                  </td>
                  <td>
                    <span className="request-patient">
                      <i>{request.initials}</i>
                      {request.patient}
                    </span>
                  </td>
                  <td>{request.test}</td>
                  <td>
                    <span className="request-department">{request.department}</span>
                  </td>
                  <td>{request.time}</td>
                  <td>
                    <span className={`request-status ${request.tone}`}>
                      <i />
                      {request.status}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <footer className="queue-footer recent-queue-footer">
          <div className="recent-queue-summary">
            <span>
              Showing {recentRangeStart}–{recentRangeEnd} of {requests.length} · Page {recentPage} of {recentPageCount}
            </span>
            <span className="recent-queue-meta">
              <UsersRound size={14} /> 4 departments active <i /> Updated just now
            </span>
          </div>
          <div className="recent-footer-actions">
            <nav className="recent-pagination" aria-label="Recent requests pagination">
              <button
                type="button"
                disabled={recentPage === 1}
                onClick={() => setRecentPage(page => Math.max(1, page - 1))}
              >
                ‹ Prev
              </button>
              <button
                type="button"
                disabled={recentPage === recentPageCount}
                onClick={() => setRecentPage(page => Math.min(recentPageCount, page + 1))}
              >
                Next ›
              </button>
            </nav>
            <button className="recent-link" onClick={() => onNavigate('Result Entry')}>
              View all requests <ChevronRight size={14} />
            </button>
          </div>
        </footer>
      </section>

      <footer className="overview-footer">
        <span>
          <i /> All systems operational
        </span>
        <span>Auto-refreshing every 2 minutes</span>
      </footer>
    </div>
  );
}

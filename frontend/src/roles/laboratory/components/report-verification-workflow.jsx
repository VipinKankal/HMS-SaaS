import { useMemo, useState, useEffect } from 'react';
import { X, Mail, Check, Search, Printer, FileText, CheckCheck, ChevronLeft, CircleCheck, ShieldCheck, ChevronRight, AlertTriangle } from 'lucide-react';

import { reportSeed } from '../services/reportService';
import { LaboratoryReportPreview } from './laboratory-report-preview';

const tabs = ['Pending Verify', 'Verified', 'Released', 'Amended'];
export function ReportVerificationWorkflow({
  onNotice,
  demoReports = []
}) {
  const [reports, setReports] = useState(() => [...demoReports, ...reportSeed.filter(seed => !demoReports.some(item => item.accession === seed.accession))]);
  const [activeTab, setActiveTab] = useState('Pending Verify');
  const [selectedId, setSelectedId] = useState('ACC-1042');
  const [previewOpen, setPreviewOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [selectedBatch, setSelectedBatch] = useState([]);
  const [dialog, setDialog] = useState(null);
  const [signPassword, setSignPassword] = useState('');
  const [signError, setSignError] = useState('');
  const [notifiedPerson, setNotifiedPerson] = useState('');
  const [notifyMethod, setNotifyMethod] = useState('Phone');
  const [releaseMethod, setReleaseMethod] = useState('PDF');
  const [changeLog, setChangeLog] = useState(false);
  const [queuePage, setQueuePage] = useState(1);
  const queuePageSize = 8;
  const visible = useMemo(() => reports.filter(item => item.status === activeTab && `${item.accession} ${item.patient} ${item.department}`.toLowerCase().includes(query.toLowerCase())), [reports, activeTab, query]);
  const queueTotalPages = Math.max(1, Math.ceil(visible.length / queuePageSize));
  const pagedVisible = visible.slice((queuePage - 1) * queuePageSize, queuePage * queuePageSize);
  const queueRangeStart = visible.length ? (queuePage - 1) * queuePageSize + 1 : 0;
  const queueRangeEnd = Math.min(queuePage * queuePageSize, visible.length);
  useEffect(() => {
    setQueuePage(1);
  }, [query, activeTab]);
  useEffect(() => {
    setQueuePage(current => Math.min(current, queueTotalPages));
  }, [queueTotalPages]);
  const report = reports.find(item => item.accession === selectedId && item.status === activeTab) || visible[0];
  const previewData = report ? {
    accession: report.accession,
    patient: report.patient,
    ageSex: report.ageSex,
    department: report.department,
    test: report.results.map(row => row.name).join(', '),
    collected: report.collected,
    sample: 'Laboratory specimen',
    referredBy: report.referredBy || 'Dr. K. Rao',
    status: report.status,
    priority: report.priority,
    results: report.results.map(row => ({
      ...row,
      method: 'Reviewed laboratory result'
    })),
    version: report.version
  } : null;
  const selectTab = tab => {
    setActiveTab(tab);
    setSelectedBatch([]);
    setChangeLog(tab === 'Amended');
  };
  const verify = ids => {
    const rows = reports.filter(item => ids.includes(item.accession));
    if (rows.some(item => item.critical)) {
      setDialog('critical');
      return;
    }
    setReports(current => current.map(item => ids.includes(item.accession) ? {
      ...item,
      status: 'Verified'
    } : item));
    setActiveTab('Verified');
    setSelectedBatch([]);
    onNotice(`${ids.length} report${ids.length === 1 ? '' : 's'} verified and electronically signed.`);
  };
  const logCritical = () => {
    if (!notifiedPerson.trim()) {
      onNotice('Enter the person notified before continuing.');
      return;
    }
    const ids = selectedBatch.length ? selectedBatch : [selectedId];
    setReports(current => current.map(item => ids.includes(item.accession) ? {
      ...item,
      status: 'Verified',
      critical: false
    } : item));
    setDialog(null);
    setActiveTab('Verified');
    setSelectedBatch([]);
    onNotice(`Callback logged with ${notifiedPerson} via ${notifyMethod}; report verified.`);
  };
  const release = () => {
    if (!report) return;
    setReports(current => current.map(item => item.accession === report.accession ? {
      ...item,
      status: 'Released'
    } : item));
    setDialog(null);
    setActiveTab('Released');
    onNotice(`${report.accession} released via ${releaseMethod}.`);
  };
  const signSingle = () => {
    if (!signPassword.trim()) {
      setSignError('Enter your password or one-time code to e-sign.');
      return;
    }
    setSignError('');
    setDialog(null);
    verify(selectedBatch.length ? selectedBatch : [selectedId]);
    setSignPassword('');
  };
  if (previewOpen && previewData) return <LaboratoryReportPreview data={previewData} backLabel="Back to Reports" onBack={() => setPreviewOpen(false)} />;
  return <section className="report-workspace" aria-label="Report verification">
    <div className="report-heading"><div><div className="sample-page-eyebrow">PATHOLOGY WORKFLOW <i /> REVIEW & RELEASE</div><h2 style={{
          fontSize: '18px'
        }}>Report &amp; Verification</h2><p>Review results, apply an electronic signature, and release verified reports.</p></div></div>
    <div className="report-panel"><nav className="report-tabs" aria-label="Report status">{tabs.map(tab => <button key={tab} className={activeTab === tab ? 'active' : ''} onClick={() => selectTab(tab)}>{tab}<span>{reports.filter(item => item.status === tab).length}</span></button>)}</nav><div className="report-body"><aside className="report-queue"><label className="report-search"><Search size={14} /><input aria-label="Search reports" placeholder="Search accession or patient" value={query} onChange={event => setQuery(event.target.value)} /></label><div className="report-queue-tools"><span>{activeTab.toUpperCase()}</span><button onClick={() => setQuery('')}>Clear</button></div>{pagedVisible.map(item => <button key={item.accession} className={`report-queue-item ${report?.accession === item.accession ? 'selected' : ''}`} onClick={() => {
            setSelectedId(item.accession);
            setChangeLog(item.status === 'Amended');
          }}><span className="report-select-mark" onClick={event => {
              event.stopPropagation();
              setSelectedBatch(current => current.includes(item.accession) ? current.filter(id => id !== item.accession) : [...current, item.accession]);
            }} role="checkbox" aria-checked={selectedBatch.includes(item.accession)} tabIndex={0} aria-label={`Select ${item.accession}`}>{selectedBatch.includes(item.accession) && <Check size={12} />}</span><span className="report-queue-main"><span><strong>{item.accession}</strong><i className={`report-priority ${item.priority.toLowerCase()}`}>{item.priority}</i></span><b>{item.patient}</b><small>{item.department} · {item.collected}</small></span>{item.critical && <AlertTriangle size={15} className="report-critical-icon" />}</button>)}{visible.length === 0 && <p className="report-empty">No reports in this queue.</p>}
        <div className="report-queue-footer">
          <span>{queueRangeStart}–{queueRangeEnd} of {visible.length}{visible.length > queuePageSize && <> · {queuePage}/{queueTotalPages}</>}</span>
          {visible.length > queuePageSize && <nav className="report-pagination" aria-label="Report queue pagination">
            <button type="button" aria-label="Previous report page" disabled={queuePage === 1} onClick={() => setQueuePage(current => Math.max(1, current - 1))}><ChevronLeft size={12} /></button>
            {Array.from({ length: queueTotalPages }, (_, index) => index + 1).map(pageNumber => <button type="button" key={pageNumber} aria-label={`Report page ${pageNumber}`} aria-current={queuePage === pageNumber ? 'page' : undefined} onClick={() => setQueuePage(pageNumber)}>{pageNumber}</button>)}
            <button type="button" aria-label="Next report page" disabled={queuePage === queueTotalPages} onClick={() => setQueuePage(current => Math.min(queueTotalPages, current + 1))}><ChevronRight size={12} /></button>
          </nav>}
        </div>
        {activeTab === 'Pending Verify' && <button className={`report-batch-action ${selectedBatch.length ? 'selected' : ''}`} disabled={!selectedBatch.length} onClick={() => setDialog('sign')}><CheckCheck size={14} />Sign selected ({selectedBatch.length})</button>}</aside>
      {report ? <article className="report-preview"><div className="report-preview-top"><div><span className="report-doc-label"><FileText size={14} /> FINAL LABORATORY REPORT</span><h3>ClarityLab Diagnostics</h3><p>Central Laboratory · 24-hour diagnostic services</p></div><span className={`report-status-pill ${report.status.toLowerCase().replaceAll(' ', '-')}`}>{report.status}</span></div><div className="report-patient-info"><div><small>PATIENT</small><strong>{report.patient} · {report.ageSex}</strong></div><div><small>ACCESSION NO</small><strong>{report.accession}</strong></div><div><small>COLLECTED</small><strong>Today, {report.collected}</strong></div><div><small>REF DOCTOR</small><strong>{report.referredBy || 'Dr. K. Rao'}</strong></div></div><div className="report-results"><table><thead><tr><th>TEST</th><th style={{
                    textAlign: 'center'
                  }}>RESULT</th><th style={{
                    textAlign: 'right'
                  }}>UNIT</th><th style={{
                    textAlign: 'center'
                  }}>REFERENCE</th><th style={{
                    textAlign: 'right'
                  }}>METHOD</th></tr></thead><tbody>{report.results.map(row => <tr key={row.name}><td>{row.name}</td><td style={{
                    textAlign: 'center'
                  }}><div className="report-result-cell"><strong className={row.flag === 'Normal' ? '' : 'report-result-abnormal'}>{row.value}</strong><small className={`report-result-flag ${row.flag.toLowerCase()}`}>{row.flag}</small></div></td><td style={{
                    textAlign: 'right'
                  }}>{row.unit}</td><td style={{
                    textAlign: 'center'
                  }}>{row.range}</td><td /></tr>)}</tbody></table></div>{changeLog && <div className="report-change-log"><strong>Amendment change log · {report.version || 'v1 → v2'}</strong><p>Corrected result after analyzer review. Updated by P. Nair · Oct 21, 2025 at 10:14 AM.</p><p><b>Previous:</b> 9.8 g/dL &nbsp; <b>Current:</b> {report.results[0]?.value} g/dL</p></div>}<div className="report-interpretation"><small>INTERPRETATION</small><p>{report.critical ? 'Mild leukocytosis. Correlate clinically; critical callback documentation required before release.' : 'Results reviewed against patient-specific reference intervals. Correlate clinically.'}</p></div><div className="report-signature"><span>Electronically verified by</span><strong>{report.status === 'Pending Verify' ? 'Pending signature' : 'Dr. Priya Menon, Pathologist'}</strong><small>Medical license · Signed with secure e-signature</small></div><div className="report-preview-footer"><span><ShieldCheck size={14} />Audit trail enabled</span><div><button className="button button-secondary" onClick={() => {
                setReleaseMethod('Email');
                setDialog('release');
              }}><Mail size={14} />Email</button><button className="button button-secondary" onClick={() => window.print()}><Printer size={14} />Print</button><button className="button button-secondary" onClick={() => {
                setReleaseMethod('PDF');
                setDialog('release');
              }}><FileText size={14} />PDF</button></div></div></article> : <div className="report-preview report-preview-empty"><FileText size={28} /><strong>Select a report to preview</strong></div>}</div></div>
    {dialog && <div className="report-overlay" role="presentation" onMouseDown={event => {
      if (event.target === event.currentTarget) setDialog(null);
    }}><section className={`report-dialog ${dialog === 'critical' ? 'critical-dialog' : ''}`} role={dialog === 'critical' ? 'alertdialog' : 'dialog'} aria-modal="true" aria-labelledby="report-dialog-title"><header><div><span className="report-dialog-kicker">{dialog === 'critical' ? 'CALLBACK REQUIRED' : dialog === 'release' ? 'DELIVERY OPTIONS' : 'SECURE SIGNATURE'}</span><h3 id="report-dialog-title">{dialog === 'critical' ? 'Critical value detected' : dialog === 'release' ? 'Release report' : 'E-sign reports'}</h3></div><button aria-label="Close dialog" onClick={() => setDialog(null)}><X size={17} /></button></header>{dialog === 'critical' ? <div className="report-dialog-content"><div className="critical-value-line"><AlertTriangle size={17} /><strong>{report?.results.find(row => row.flag !== 'Normal')?.name || 'Critical result'} · {report?.results.find(row => row.flag !== 'Normal')?.value} {report?.results.find(row => row.flag !== 'Normal')?.unit}</strong></div><p>{report?.accession} · {report?.patient}</p><label>Notified person<input autoFocus value={notifiedPerson} onChange={event => setNotifiedPerson(event.target.value)} placeholder="Clinician or patient name" /></label><label>Notification method<select value={notifyMethod} onChange={event => setNotifyMethod(event.target.value)}><option>Phone</option><option>In-person</option><option>SMS</option></select></label><label>Time notified<input type="datetime-local" defaultValue={new Date().toISOString().slice(0, 16)} /></label><label>Callback notes<textarea placeholder="Document the conversation" /></label></div> : dialog === 'release' ? <div className="report-dialog-content"><p>Choose how to deliver <strong>{report?.accession}</strong> for {report?.patient}.</p><label>Delivery method<select value={releaseMethod} onChange={event => setReleaseMethod(event.target.value)}><option>PDF</option><option>Print</option><option>Email</option><option>Patient portal</option><option>HL7 to EMR</option></select></label><div className="release-summary"><CircleCheck size={15} />Only verified reports can be released. Delivery is recorded in the audit trail.</div></div> : <div className="report-dialog-content"><p>Confirm your identity to sign {selectedBatch.length > 1 ? `${selectedBatch.length} selected reports` : report?.accession}.</p><label>Password or one-time code<input autoFocus type="password" value={signPassword} onChange={event => {
              setSignPassword(event.target.value);
              setSignError('');
            }} placeholder="Enter credentials" aria-invalid={Boolean(signError)} /></label>{signError && <small className="report-sign-error">{signError}</small>}<div className="release-summary"><ShieldCheck size={15} />Your signature, name, and timestamp will be attached to the report.</div></div>}<footer><button className="button button-secondary" onClick={() => setDialog(null)}>Cancel</button><button className={`button ${dialog === 'critical' ? 'button-danger' : 'button-primary'}`} onClick={dialog === 'critical' ? logCritical : dialog === 'release' ? release : signSingle}>{dialog === 'critical' ? 'Log callback & verify' : dialog === 'release' ? `Release via ${releaseMethod}` : 'Sign & verify'}</button></footer></section></div>}
  </section>;
}
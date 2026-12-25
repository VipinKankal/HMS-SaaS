import { useRef, useMemo, useState, useEffect } from 'react';
import { X, Clock3, Import, Search, History, AlertCircle, ChevronDown, ChevronLeft, ShieldCheck, ChevronRight, CheckCircle2, AlertTriangle } from 'lucide-react';

import { LaboratoryReportPreview } from './laboratory-report-preview';
import { baseOrders, analytesByTest, startingValues, previousValues, analyzerResults, departmentsForResults } from '../services/resultService';

function calculatedValue(_analyte, _values, _order) {
  return '';
}
function validateValue(analyte, value) {
  if (!value || !Number.isFinite(Number(value))) return 'empty';
  const numeric = Number(value);
  if (analyte.criticalLow !== undefined && numeric < analyte.criticalLow || analyte.criticalHigh !== undefined && numeric > analyte.criticalHigh) return 'critical';
  if (numeric < analyte.low) return 'low';
  if (numeric > analyte.high) return 'high';
  return 'normal';
}
function flagLabel(flag) {
  if (flag === 'normal') return 'Within range';
  if (flag === 'high') return 'High';
  if (flag === 'low') return 'Low';
  if (flag === 'critical') return 'Critical value';
  return 'Not entered';
}
export function ResultEntryWorkflow({
  onNotice,
  onComplete,
  collectedSamples = []
}) {
  const orders = useMemo(() => [...baseOrders, ...collectedSamples.filter(sample => !baseOrders.some(order => order.accession === sample.accession)).map(sample => ({
    accession: sample.accession,
    patient: sample.patient,
    initials: sample.patient.split(/\\s+/).map(part => part.replace(/\\W/g, '').charAt(0)).join('').slice(0, 2),
    age: sample.age,
    sex: sample.sex,
    test: sample.tests === 'Complete Blood Count' ? 'CBC' : sample.tests,
    department: sample.department,
    sample: sample.container,
    collectedAt: sample.collectedAt ? new Date(sample.collectedAt).toLocaleTimeString('en-US', {
      hour: '2-digit',
      minute: '2-digit'
    }) : '—',
    collector: sample.collector,
    status: 'In progress'
  }))], [collectedSamples]);
  const [selectedId, setSelectedId] = useState('ACC-1042');
  const [previewOpen, setPreviewOpen] = useState(false);
  const [valuesByOrder, setValuesByOrder] = useState(startingValues);
  const [statusByOrder, setStatusByOrder] = useState({});
  const [query, setQuery] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('All departments');
  const [statusFilter, setStatusFilter] = useState('All statuses');
  const [resultPage, setResultPage] = useState(1);
  const resultPageSize = 8;
  const [sourceByOrder, setSourceByOrder] = useState({});
  const [fieldErrors, setFieldErrors] = useState({});
  const [touchedFields, setTouchedFields] = useState([]);
  const [comments, setComments] = useState('');
  const [historyOpen, setHistoryOpen] = useState(false);
  const [criticalPrompt, setCriticalPrompt] = useState(null);
  const [notificationModalOpen, setNotificationModalOpen] = useState(false);
  const [submitAfterNotification, setSubmitAfterNotification] = useState(false);
  const [notifiedOrders, setNotifiedOrders] = useState([]);
  const [notificationClinician, setNotificationClinician] = useState('');
  const [notificationMethod, setNotificationMethod] = useState('Phone');
  const [notificationTime, setNotificationTime] = useState(() => new Date().toISOString().slice(0, 16));
  const [notificationError, setNotificationError] = useState('');
  const importActionRef = useRef(() => {});
  const saveActionRef = useRef(() => {});
  const selectedOrder = orders.find(order => order.accession === selectedId) || orders[0];
  const currentValues = valuesByOrder[selectedOrder.accession] || {};
  const analytes = analytesByTest[selectedOrder.test] || [];
  const currentCritical = analytes.filter(analyte => validateValue(analyte, analyte.calculated ? calculatedValue(analyte, currentValues, selectedOrder) : currentValues[analyte.key]) === 'critical');
  const visibleOrders = useMemo(() => orders.filter(order => {
    const status = statusByOrder[order.accession] || order.status;
    const matchesQuery = `${order.accession} ${order.patient} ${order.test}`.toLowerCase().includes(query.trim().toLowerCase());
    const matchesDepartment = departmentFilter === 'All departments' || order.department === departmentFilter;
    const matchesStatus = statusFilter === 'All statuses' || status === statusFilter;
    return matchesQuery && matchesDepartment && matchesStatus;
  }), [orders, query, departmentFilter, statusFilter, statusByOrder]);
  const resultTotalPages = Math.max(1, Math.ceil(visibleOrders.length / resultPageSize));
  const pagedOrders = visibleOrders.slice((resultPage - 1) * resultPageSize, resultPage * resultPageSize);
  const resultRangeStart = visibleOrders.length ? (resultPage - 1) * resultPageSize + 1 : 0;
  const resultRangeEnd = Math.min(resultPage * resultPageSize, visibleOrders.length);
  useEffect(() => {
    setResultPage(1);
  }, [query, departmentFilter, statusFilter]);
  useEffect(() => {
    setResultPage(current => Math.min(current, resultTotalPages));
  }, [resultTotalPages]);
  const importAnalyzer = () => {
    const incoming = analyzerResults[selectedOrder.accession];
    if (!incoming) {
      onNotice(`No unassigned analyzer results for ${selectedOrder.accession}.`);
      return;
    }
    setValuesByOrder(current => ({
      ...current,
      [selectedOrder.accession]: {
        ...(current[selectedOrder.accession] || {}),
        ...incoming
      }
    }));
    setSourceByOrder(current => ({
      ...current,
      [selectedOrder.accession]: 'Analyzer · 09:12 AM'
    }));
    setFieldErrors({});
    onNotice(`Latest analyzer result imported for ${selectedOrder.accession}.`);
  };
  const saveDraft = () => {
    setStatusByOrder(current => ({
      ...current,
      [selectedOrder.accession]: 'Draft'
    }));
    onNotice(`Draft saved for ${selectedOrder.accession}.`);
  };
  const completeEntry = () => {
    const missing = analytes.filter(analyte => !analyte.calculated && !currentValues[analyte.key]?.trim());
    if (missing.length) {
      setFieldErrors(Object.fromEntries(missing.map(analyte => [analyte.key, 'Required to complete result entry'])));
      onNotice(`${missing.length} required result${missing.length === 1 ? '' : 's'} missing. Complete the highlighted fields or preview with warnings.`);
      document.getElementById(`result-${missing[0].key}`)?.focus();
      return;
    }
    const results = analytes.map(analyte => {
      const value = analyte.calculated ? calculatedValue(analyte, currentValues, selectedOrder) : currentValues[analyte.key] || '';
      const flag = validateValue(analyte, value);
      return {
        name: analyte.label,
        value,
        unit: analyte.unit,
        range: analyte.reference,
        flag: flag === 'high' ? 'High' : flag === 'low' ? 'Low' : flag === 'critical' ? 'Critical' : 'Normal',
        method: analyte.calculated ? 'Calculated · demo' : sourceByOrder[selectedOrder.accession] ? 'Analyzer' : 'Manual'
      };
    });
    const report = {
      accession: selectedOrder.accession,
      patient: selectedOrder.patient,
      ageSex: `${selectedOrder.age}/${selectedOrder.sex}`,
      department: selectedOrder.department,
      collected: selectedOrder.collectedAt,
      referredBy: 'Dr. K. Rao',
      status: 'Pending Verify',
      priority: selectedOrder.accession === 'ACC-1042' ? 'STAT' : selectedOrder.accession === 'ACC-1041' ? 'Urgent' : 'Routine',
      results,
      critical: results.some(result => result.flag === 'Critical')
    };
    setStatusByOrder(current => ({
      ...current,
      [selectedOrder.accession]: 'Completed'
    }));
    onComplete(report);
    onNotice(`${selectedOrder.accession} result entry completed and added to Reports & Verification. No verification or release was performed.`);
  };
  const previewData = {
    accession: selectedOrder.accession,
    patient: selectedOrder.patient,
    ageSex: `${selectedOrder.age}/${selectedOrder.sex}`,
    department: selectedOrder.department,
    test: selectedOrder.test,
    collected: selectedOrder.collectedAt,
    sample: selectedOrder.sample,
    referredBy: 'Dr. K. Rao',
    status: statusByOrder[selectedOrder.accession] === 'Completed' ? 'Pending Verify' : statusByOrder[selectedOrder.accession] || 'Draft',
    results: analytes.map(analyte => {
      const value = analyte.calculated ? calculatedValue(analyte, currentValues, selectedOrder) : currentValues[analyte.key] || '';
      const flag = validateValue(analyte, value);
      return {
        name: analyte.label,
        value,
        unit: analyte.unit,
        range: analyte.reference,
        flag: flag === 'high' ? 'High' : flag === 'low' ? 'Low' : flag === 'critical' ? 'Critical' : value ? 'Normal' : 'Pending',
        method: analyte.calculated ? `Calculated · ${analyte.formula || 'formula unavailable'}` : sourceByOrder[selectedOrder.accession] ? 'Analyzer' : 'Manual'
      };
    }),
    comments,
    warnings: analytes.filter(analyte => !analyte.calculated && !currentValues[analyte.key]?.trim()).map(analyte => `Missing required result: ${analyte.label}`)
  };
  importActionRef.current = importAnalyzer;
  saveActionRef.current = saveDraft;
  useEffect(() => {
    const onShortcut = event => {
      if (event.key === 'F2') {
        event.preventDefault();
        importActionRef.current();
      }
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
        event.preventDefault();
        saveActionRef.current();
      }
    };
    window.addEventListener('keydown', onShortcut);
    return () => window.removeEventListener('keydown', onShortcut);
  }, []);
  const updateValue = (key, value) => {
    setValuesByOrder(current => ({
      ...current,
      [selectedOrder.accession]: {
        ...(current[selectedOrder.accession] || {}),
        [key]: value
      }
    }));
    setFieldErrors(current => {
      const next = {
        ...current
      };
      delete next[key];
      return next;
    });
  };
  const markForVerification = () => {
    setStatusByOrder(current => ({
      ...current,
      [selectedOrder.accession]: 'For verification'
    }));
    setSubmitAfterNotification(false);
    setNotificationModalOpen(false);
    onNotice(`${selectedOrder.accession} submitted to the verification queue.`);
  };
  const submitForVerification = event => {
    event.preventDefault();
    const missing = analytes.filter(analyte => !analyte.calculated && !currentValues[analyte.key]?.trim());
    if (missing.length) {
      const nextErrors = Object.fromEntries(missing.map(analyte => [analyte.key, 'Required before verification']));
      setFieldErrors(nextErrors);
      onNotice(`Complete ${missing.length} required analyte${missing.length === 1 ? '' : 's'} before submitting.`);
      document.getElementById(`result-${missing[0].key}`)?.focus();
      return;
    }
    if (currentCritical.length && !notifiedOrders.includes(selectedOrder.accession)) {
      setSubmitAfterNotification(true);
      setNotificationModalOpen(true);
      setCriticalPrompt(null);
      return;
    }
    markForVerification();
  };
  const saveNotification = () => {
    if (!notificationClinician.trim()) {
      setNotificationError('Enter the clinician or recipient who was notified.');
      return;
    }
    setNotifiedOrders(current => Array.from(new Set([...current, selectedOrder.accession])));
    setNotificationError('');
    setNotificationModalOpen(false);
    setCriticalPrompt(null);
    onNotice(`Critical value notification logged for ${selectedOrder.accession}.`);
    if (submitAfterNotification) markForVerification();
  };
  if (previewOpen) return <LaboratoryReportPreview data={previewData} backLabel="Back to Result Entry" onBack={() => setPreviewOpen(false)} onSaveDraft={saveDraft} />;
  return <section className="result-workspace" aria-label="Result entry">
    <div className="result-page-heading"><div><div className="sample-page-eyebrow">RESULTS WORKFLOW <i /> TEST CATALOG</div><h2 style={{
          fontSize: '18px'
        }}>Result Entry</h2><p>Enter, validate, and submit results for verification.</p></div></div>
    <div className="result-shortcut-note"><span><b>Tab</b> next field</span><span><b>Enter</b> next analyte</span><span><b>⌘S</b> save draft</span></div>
    <div className="result-workspace-panel">
      <aside className="result-worklist"><div className="result-worklist-heading"><div><span className="result-worklist-kicker">WORKLIST</span><strong>Pending results</strong></div><span className="result-worklist-count">{visibleOrders.length}</span></div><label className="result-search"><Search size={14} /><input aria-label="Search results worklist" placeholder="Search accession or patient" value={query} onChange={event => setQuery(event.target.value)} /></label><label className="result-filter"><select aria-label="Department" value={departmentFilter} onChange={event => setDepartmentFilter(event.target.value)}><option>All departments</option>{departmentsForResults.map(department => <option key={department}>{department}</option>)}</select><ChevronDown size={14} /></label><label className="result-filter"><span className="sr-only">Status</span><select value={statusFilter} onChange={event => setStatusFilter(event.target.value)}><option>All statuses</option><option>Draft</option><option>In progress</option><option>Completed</option><option>For verification</option></select><ChevronDown size={14} /></label><div className="result-order-list">{pagedOrders.map(order => {
            const status = statusByOrder[order.accession] || order.status;
            return <button type="button" key={order.accession} className={`result-order ${selectedId === order.accession ? 'active' : ''}`} onClick={() => {
              setSelectedId(order.accession);
              setFieldErrors({});
              setComments('');
            }}><span className="result-order-top"><strong>{order.accession}</strong><span className={`result-order-status ${status === 'Completed' ? 'complete' : status === 'For verification' ? 'verify' : ''}`}>{status === 'Completed' ? <CheckCircle2 size={12} /> : status === 'For verification' ? <ShieldCheck size={12} /> : <Clock3 size={12} />}</span></span><span className="result-order-patient">{order.patient}</span><span className="result-order-test">{order.test}<i>{order.department}</i></span></button>;
          })}{visibleOrders.length === 0 && <div className="result-worklist-empty">No matching orders.</div>}</div>
        <div className="result-worklist-footer">
          <span>{resultRangeStart}–{resultRangeEnd} of {visibleOrders.length}{visibleOrders.length > resultPageSize && <> · {resultPage}/{resultTotalPages}</>}</span>
          {visibleOrders.length > resultPageSize && <nav className="result-pagination" aria-label="Pending results pagination">
            <button type="button" aria-label="Previous pending results page" disabled={resultPage === 1} onClick={() => setResultPage(current => Math.max(1, current - 1))}><ChevronLeft size={12} /></button>
            {Array.from({ length: resultTotalPages }, (_, index) => index + 1).map(pageNumber => <button type="button" key={pageNumber} aria-label={`Pending results page ${pageNumber}`} aria-current={resultPage === pageNumber ? 'page' : undefined} onClick={() => setResultPage(pageNumber)}>{pageNumber}</button>)}
            <button type="button" aria-label="Next pending results page" disabled={resultPage === resultTotalPages} onClick={() => setResultPage(current => Math.min(resultTotalPages, current + 1))}><ChevronRight size={12} /></button>
          </nav>}
        </div>
        <div className="result-legend"><strong>Legend</strong><span><Clock3 size={12} />In progress</span><span><CheckCircle2 size={12} />Completed</span><span><AlertCircle size={12} />Critical</span></div></aside>
      <form id="result-entry-form" className="result-entry-form" onSubmit={submitForVerification} noValidate>
        <div className="result-patient-card"><div className="result-avatar">{selectedOrder.initials}</div><div className="result-patient-main"><div className="result-patient-title"><strong>{selectedOrder.accession}</strong><span>·</span><b>{selectedOrder.patient}</b><span>·</span><span>{selectedOrder.age}/{selectedOrder.sex}</span><span className="result-test-chip">{selectedOrder.test}</span></div><div className="result-sample-meta"><span>Sample: <b>{selectedOrder.sample}</b></span><i /><span>Collected {selectedOrder.collectedAt}</span><i /><span>By: <b>{selectedOrder.collector}</b></span></div></div><div className="result-status-indicator"><span className="secure-dot" />{statusByOrder[selectedOrder.accession] || selectedOrder.status}</div></div>
        {sourceByOrder[selectedOrder.accession] && <div className="analyzer-source"><Import size={14} /><span>Imported from analyzer</span><b>{sourceByOrder[selectedOrder.accession]}</b><button type="button" aria-label="Clear analyzer source" onClick={() => setSourceByOrder(current => {
            const next = {
              ...current
            };
            delete next[selectedOrder.accession];
            return next;
          })}><X size={13} /></button></div>}
        <div className="result-analyte-table-wrap"><table className="result-analyte-table"><thead><tr><th>Test Description&nbsp;</th><th style={{
                  textAlign: 'center'
                }}>Result</th><th>Unit</th><th>Reference</th><th>Method</th></tr></thead><tbody>{analytes.map(analyte => {
                const value = analyte.calculated ? calculatedValue(analyte, currentValues, selectedOrder) : currentValues[analyte.key] || '';
                const flag = touchedFields.includes(`${selectedOrder.accession}:${analyte.key}`) || value ? validateValue(analyte, value) : 'empty';
                const previous = previousValues[selectedOrder.accession]?.[analyte.key];
                const delta = previous && value ? Number(value) - Number(previous.value) : null;
                const deltaAlert = delta !== null && Math.abs(delta) > (analyte.deltaThreshold ?? Number.POSITIVE_INFINITY);
                return <tr key={analyte.key} className={flag === 'critical' ? 'critical-row' : ''}><td><span className="analyte-name">{analyte.label}{analyte.calculated && <span className="calculated-pill" title={`Simulation only — calculation disabled. Formula reference: ${analyte.formula}`}>Calculated · disabled</span>}</span>{fieldErrors[analyte.key] && <small className="analyte-error">{fieldErrors[analyte.key]}</small>}</td><td style={{
                    textAlign: 'center'
                  }}><input id={`result-${analyte.key}`} data-analyte={analyte.key} type="number" step="any" inputMode="decimal" readOnly={Boolean(analyte.calculated)} value={value} placeholder={analyte.calculated ? 'Auto' : 'Enter result'} className={`analyte-input ${analyte.calculated ? 'calculated-input' : ''} ${flag === 'critical' ? 'critical-input' : ''} ${fieldErrors[analyte.key] ? 'error-input' : ''}`} aria-label={`${analyte.label} result${analyte.calculated ? ' calculated automatically' : ''}`} aria-invalid={Boolean(fieldErrors[analyte.key])} title={analyte.formula ? `Formula: ${analyte.formula}` : undefined} onChange={event => updateValue(analyte.key, event.target.value)} onBlur={() => {
                      setTouchedFields(current => Array.from(new Set([...current, `${selectedOrder.accession}:${analyte.key}`])));
                      const nextFlag = validateValue(analyte, value);
                      if (nextFlag === 'critical' && !notifiedOrders.includes(selectedOrder.accession)) setCriticalPrompt({
                        analyte: analyte.label,
                        value
                      });
                    }} onKeyDown={event => {
                      if (event.key === 'Enter' && !event.nativeEvent.isComposing && event.keyCode !== 229 && !analyte.calculated) {
                        event.preventDefault();
                        const fields = Array.from(event.currentTarget.closest('form')?.querySelectorAll('input[data-analyte]:not([readonly])') || []);
                        const next = fields[fields.indexOf(event.currentTarget) + 1];
                        next?.focus();
                      }
                    }} /></td><td className="analyte-unit">{analyte.unit}</td><td className="analyte-reference">{analyte.reference}</td><td>{flag === 'normal' ? <span className={`result-flag ${flag}`} aria-label={flagLabel(flag)} /> : flag === 'high' ? null : flag === 'low' ? <span className={`result-flag ${flag}`} aria-label={flagLabel(flag)}><AlertTriangle size={14} /><span>L</span></span> : flag === 'critical' ? <span className={`result-flag ${flag}`} aria-label={flagLabel(flag)}><AlertCircle size={14} /><span>Critical</span></span> : <span className={`result-flag ${flag}`} aria-label={flagLabel(flag)}>—</span>}{previous && !deltaAlert && <small className="result-delta">Prev {previous.value}{delta !== null && <> · Δ {delta > 0 ? '+' : ''}{delta.toFixed(1)}</>}</small>}</td></tr>;
              })}</tbody></table></div>
        <label className="result-comments"><span>Comments</span><textarea rows={2} placeholder="Add a note for the verification team…" value={comments} onChange={event => setComments(event.target.value)} /></label>
        <div className="result-form-footer"><span><CheckCircle2 size={14} />Auto-validation runs when you leave a result field.</span><div><button type="button" className="result-save-button" onClick={saveDraft}>Save Draft</button><button type="submit" className="result-submit-button"><ShieldCheck size={14} />Submit for Verify</button></div></div>
      </form>
    </div>
    {criticalPrompt && <div className="result-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) setCriticalPrompt(null);
    }}><section className="result-dialog critical-prompt-dialog" role="alertdialog" aria-modal="true" aria-labelledby="critical-prompt-title"><div className="result-dialog-icon critical"><AlertCircle size={20} /></div><button type="button" className="result-dialog-close" aria-label="Close critical value prompt" onClick={() => setCriticalPrompt(null)}><X size={18} /></button><div className="result-dialog-copy"><h3 id="critical-prompt-title">Critical value — notify clinician?</h3><p><strong>{criticalPrompt.analyte}: {criticalPrompt.value}</strong> is outside the critical limits for this test. Record the notification before submitting for verification.</p></div><div className="result-dialog-actions"><button type="button" className="result-dialog-secondary" onClick={() => setCriticalPrompt(null)}>Not now</button><button type="button" className="result-dialog-primary" onClick={() => {
            setSubmitAfterNotification(false);
            setNotificationModalOpen(true);
            setCriticalPrompt(null);
          }}>Log notification</button></div></section></div>}
    {notificationModalOpen && <div className="result-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) setNotificationModalOpen(false);
    }}><section className="result-dialog notification-dialog" role="dialog" aria-modal="true" aria-labelledby="notification-title"><div className="result-dialog-heading"><div className="result-dialog-icon critical"><AlertCircle size={20} /></div><div><h3 id="notification-title">Log critical value notification</h3><p>{selectedOrder.accession} · {currentCritical.map(analyte => analyte.label).join(', ') || criticalPrompt?.analyte}</p></div><button type="button" className="result-dialog-close" aria-label="Close notification form" onClick={() => setNotificationModalOpen(false)}><X size={18} /></button></div><label className="notification-field"><span>Clinician or recipient <b>*</b></span><input autoFocus value={notificationClinician} onChange={event => setNotificationClinician(event.target.value)} placeholder="Name of person notified" /></label><label className="notification-field"><span>Method</span><span className="notification-select-wrap"><select value={notificationMethod} onChange={event => setNotificationMethod(event.target.value)}><option>Phone</option><option>Secure message</option><option>In person</option></select><ChevronDown size={14} /></span></label><label className="notification-field"><span>Date and time</span><input type="datetime-local" value={notificationTime} onChange={event => setNotificationTime(event.target.value)} /></label>{notificationError && <p className="notification-error" role="alert">{notificationError}</p>}<div className="result-dialog-actions"><button type="button" className="result-dialog-secondary" onClick={() => setNotificationModalOpen(false)}>Cancel</button><button type="button" className="result-dialog-primary" onClick={saveNotification}>Save notification{submitAfterNotification ? ' & submit' : ''}</button></div></section></div>}
    {historyOpen && <div className="result-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) setHistoryOpen(false);
    }}><section className="result-dialog history-dialog" role="dialog" aria-modal="true" aria-labelledby="history-title"><div className="result-dialog-heading"><div className="result-dialog-icon history"><History size={19} /></div><div><h3 id="history-title">Result history</h3><p>{selectedOrder.patient} · {selectedOrder.accession}</p></div><button type="button" className="result-dialog-close" aria-label="Close result history" onClick={() => setHistoryOpen(false)}><X size={18} /></button></div><div className="history-list">{Object.entries(previousValues[selectedOrder.accession] || {}).map(([key, result]) => <div key={key}><span>{analytes.find(analyte => analyte.key === key)?.label || key}</span><strong>{result.value}</strong><small>{result.date}</small></div>)}{!previousValues[selectedOrder.accession] && <p>No previous results are available for this order.</p>}</div><div className="result-dialog-actions"><button type="button" className="result-dialog-primary" onClick={() => setHistoryOpen(false)}>Done</button></div></section></div>}
  </section>;
}

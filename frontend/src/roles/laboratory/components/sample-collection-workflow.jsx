import JsBarcode from 'jsbarcode';
import { useRef, useMemo, useState, useEffect } from 'react';
import { X, Eye, Plus, Check, Clock3, Search, Barcode, Printer, Activity, AlertCircle, ChevronDown, ChevronLeft, ChevronRight, CheckCircle2, FlaskConical } from 'lucide-react';

import { seed, patients, testMaster, sampleTypes, localDateTimeValue, nextAccessionNumber } from '../services/sampleService';

export function SampleCollectionWorkflow({
  onNotice,
  showWorkflow = true,
  rejectAccession = null,
  onRejectAccessionHandled,
  collectAccession = null,
  onCollectAccessionHandled,
  accessionRequest = null,
  onAccessionRequestHandled,
  onRequestAccessioned,
  onSamplesChange,
  testConfiguration = testMaster
}) {
  const availableTests = testConfiguration.filter(test => test.active !== false).map(test => ({
    name: test.name,
    sample: test.sample,
    department: test.department
  }));
  const sampleOptions = useMemo(() => Array.from(new Set([...sampleTypes, ...availableTests.map(test => test.sample)])), [availableTests]);
  const [rows, setRows] = useState(seed);
  const [activeTab, setActiveTab] = useState('Pending');
  const [query, setQuery] = useState('');
  const [sampleFilter, setSampleFilter] = useState('All sample types');
  const [priorityFilter, setPriorityFilter] = useState('All priorities');
  const [sortBy, setSortBy] = useState('newest');
  const [page, setPage] = useState(1);
  const pageSize = 8;
  const [formOpen, setFormOpen] = useState(false);
  const [details, setDetails] = useState(null);
  const [barcodeRecord, setBarcodeRecord] = useState(null);
  const [rejectTarget, setRejectTarget] = useState(null);
  const [rejectReason, setRejectReason] = useState('Hemolyzed');
  const [rejectNotes, setRejectNotes] = useState('');
  const [recollect, setRecollect] = useState(true);
  const [collectTarget, setCollectTarget] = useState(null);
  const [collectorName, setCollectorName] = useState('P. Nair');
  const [collectDateTime, setCollectDateTime] = useState('');
  const [collectSite, setCollectSite] = useState('Outpatient');
  const [collectNotes, setCollectNotes] = useState('');
  const barcodeRef = useRef(null);
  const [patientSearch, setPatientSearch] = useState('');
  const [selectedPatientId, setSelectedPatientId] = useState('');
  const [selectedTest, setSelectedTest] = useState(testMaster[0].name);
  const [sampleType, setSampleType] = useState(() => availableTests[0]?.sample || sampleTypes[0]);
  const [priority, setPriority] = useState('Routine');
  const [site, setSite] = useState('Outpatient');
  const [collectionDate, setCollectionDate] = useState(() => new Date().toISOString().slice(0, 16));
  const [notes, setNotes] = useState('');
  const [newFormError, setNewFormError] = useState('');
  const [intakeRequest, setIntakeRequest] = useState(null);
  useEffect(() => {
    onSamplesChange?.(rows);
  }, [rows, onSamplesChange]);
  useEffect(() => {
    if (!accessionRequest) return;
    setNewFormError('');
    setPatientSearch(`${accessionRequest.patient} · ${accessionRequest.patientId}`);
    setSelectedPatientId(accessionRequest.patientId);
    const test = availableTests.find(item => item.name === accessionRequest.test) || availableTests[0];
    setPriority(accessionRequest.priority);
    if (test) {
      setSelectedTest(test.name);
      setSampleType(test.sample);
    }
    setSite('Outpatient');
    setNotes('');
    setIntakeRequest(accessionRequest);
    setFormOpen(true);
    onAccessionRequestHandled?.(null);
  }, [accessionRequest, availableTests, onAccessionRequestHandled]);
  useEffect(() => {
    if (barcodeRecord && barcodeRef.current) JsBarcode(barcodeRef.current, barcodeRecord.barcode, {
      format: 'CODE128',
      displayValue: false,
      margin: 0,
      width: 1.5,
      height: 54
    });
  }, [barcodeRecord]);
  const counts = useMemo(() => ({
    Pending: rows.filter(row => row.status === 'Pending').length,
    Collected: rows.filter(row => row.status === 'Collected').length,
    Rejected: rows.filter(row => row.status === 'Rejected').length,
    urgent: rows.filter(row => row.status === 'Pending' && row.priority !== 'Routine').length,
    today: rows.filter(row => row.status === 'Collected' && row.collectedAt && new Date(row.collectedAt).toDateString() === new Date().toDateString()).length
  }), [rows]);
  const visibleRows = useMemo(() => rows.filter(row => {
    const matchesQuery = `${row.accession} ${row.patientId} ${row.patient} ${row.tests} ${row.department}`.toLowerCase().includes(query.trim().toLowerCase());
    return row.status === activeTab && matchesQuery && (sampleFilter === 'All sample types' || row.container === sampleFilter) && (priorityFilter === 'All priorities' || row.priority === priorityFilter);
  }).sort((a, b) => sortBy === 'oldest' ? a.accession.localeCompare(b.accession) : sortBy === 'priority' ? ['STAT', 'Urgent', 'Routine'].indexOf(a.priority) - ['STAT', 'Urgent', 'Routine'].indexOf(b.priority) : b.accession.localeCompare(a.accession)), [rows, activeTab, query, sampleFilter, priorityFilter, sortBy]);
  const totalPages = Math.max(1, Math.ceil(visibleRows.length / pageSize));
  const pagedRows = visibleRows.slice((page - 1) * pageSize, page * pageSize);
  const rangeStart = visibleRows.length ? (page - 1) * pageSize + 1 : 0;
  const rangeEnd = Math.min(page * pageSize, visibleRows.length);
  useEffect(() => {
    setPage(1);
  }, [activeTab, query, sampleFilter, priorityFilter, sortBy]);
  useEffect(() => {
    setPage(current => Math.min(current, totalPages));
  }, [totalPages]);
  const createSample = event => {
    event.preventDefault();
    const patient = patients.find(item => item.id === selectedPatientId);
    if (!patient) {
      setNewFormError('Select a patient to continue.');
      return;
    }
    const test = availableTests.find(item => item.name === selectedTest) || availableTests[0] || testMaster[0];
    const container = sampleOptions.includes(sampleType) ? sampleType : test.sample;
    const nextNumber = nextAccessionNumber(rows);
    const accession = `ACC-${nextNumber}`;
    const record = {
      accession,
      barcode: accession,
      patientId: patient.id,
      patient: patient.name,
      age: patient.age,
      sex: patient.sex,
      tests: test.name,
      container,
      priority,
      department: test.department,
      collector: 'Unassigned',
      status: 'Pending',
      collectionSite: site,
      collectedAt: collectionDate,
      collectionNotes: notes,
      requestId: intakeRequest?.id
    };
    setRows(current => [record, ...current]);
    setActiveTab('Pending');
    setFormOpen(false);
    setNewFormError('');
    setPatientSearch('');
    if (intakeRequest) {
      onRequestAccessioned?.(intakeRequest, accession);
      onNotice(`${accession} created for ${patient.name} · ${intakeRequest.id} accessioned. Barcode generated.`);
      setIntakeRequest(null);
    } else {
      onNotice(`${accession} created for ${patient.name}. Barcode generated.`);
    }
  };
  const openCollect = record => {
    if (record.status !== 'Pending') return;
    setCollectTarget(record);
    setCollectorName(record.collector && record.collector !== 'Unassigned' ? record.collector : 'P. Nair');
    setCollectDateTime(localDateTimeValue());
    setCollectSite(record.collectionSite || 'Outpatient');
    setCollectNotes('');
  };
  const confirmCollect = event => {
    event.preventDefault();
    if (!collectTarget) return;
    const collector = collectorName.trim();
    if (!collector) {
      onNotice('Enter the collector name.');
      return;
    }
    if (!collectDateTime) {
      onNotice('Select the collection date and time.');
      return;
    }
    const collected = {
      ...collectTarget,
      status: 'Collected',
      collector,
      collectedAt: collectDateTime,
      collectionSite: collectSite,
      collectionNotes: collectNotes.trim() || undefined
    };
    setRows(current => current.map(row => row.accession === collectTarget.accession ? collected : row));
    setCollectTarget(null);
    setBarcodeRecord(collected);
    onNotice(`${collected.accession} marked collected.`);
  };
  const rejectSample = () => {
    if (!rejectTarget) return;
    const rejected = {
      ...rejectTarget,
      status: 'Rejected',
      rejectionReason: rejectReason,
      rejectionNotes: rejectNotes
    };
    let replacement;
    if (recollect) {
      const nextNumber = nextAccessionNumber(rows);
      replacement = {
        ...rejectTarget,
        accession: `ACC-${nextNumber}`,
        barcode: `ACC-${nextNumber}`,
        status: 'Pending',
        collector: 'Unassigned',
        collectedAt: collectionDate,
        rejectionReason: undefined,
        rejectionNotes: undefined
      };
    }
    setRows(current => current.flatMap(row => row.accession === rejected.accession ? [rejected, ...(replacement ? [replacement] : [])] : [row]));
    setRejectTarget(null);
    onNotice(replacement ? `${rejected.accession} rejected. Recollection ${replacement.accession} created.` : `${rejected.accession} rejected.`);
  };
  useEffect(() => {
    if (!rejectAccession) return;
    const target = rows.find(row => row.accession === rejectAccession && row.status === 'Pending');
    if (target) {
      setRejectTarget(target);
      setRejectReason('Hemolyzed');
      setRejectNotes('');
    }
    onRejectAccessionHandled?.(null);
  }, [rejectAccession, rows, onRejectAccessionHandled]);
  useEffect(() => {
    if (!collectAccession) return;
    const target = rows.find(row => row.accession === collectAccession && row.status === 'Pending');
    if (target) openCollect(target);
    onCollectAccessionHandled?.(null);
  }, [collectAccession, rows, onCollectAccessionHandled]);
  return <>
    {showWorkflow && <section className="sample-workspace" aria-label="Sample collection">
      <div className="sample-page-heading"><div><div className="sample-page-eyebrow">SPECIMEN WORKFLOW <i /> CENTRAL LAB</div><h2>Sample Collection</h2><p>Track intake, specimen quality, and collection status.</p></div><div className="sample-heading-actions"><button type="button" className="button button-secondary" onClick={() => {
            setFormOpen(true);
            setNewFormError('');
            setIntakeRequest(null);
            setSampleType(availableTests.find(test => test.name === selectedTest)?.sample || sampleOptions[0]);
          }}><Plus size={15} />New sample</button></div></div>
      <div className="collection-metrics" aria-label="Collection summary">
        <article><span>Today&apos;s Collections</span><strong>{counts.today}</strong><small><Clock3 size={13} />Collected today</small></article>
        <article><span>Pending Collection</span><strong>{counts.Pending}</strong><small><Clock3 size={13} />Awaiting intake</small></article>
        <article><span>Collected Samples</span><strong>{counts.Collected}</strong><small><CheckCircle2 size={13} />Ready for results</small></article>
        <article><span>Rejected Samples</span><strong>{counts.Rejected}</strong><small><AlertCircle size={13} />Quality exceptions</small></article>
        <article className="metric-urgent"><span>Urgent / STAT</span><strong>{counts.urgent}</strong><small><Activity size={13} />Priority queue</small></article>
      </div>
      <section className="sample-panel">
        <div className="sample-tabs" role="tablist" aria-label="Sample status">{['Pending', 'Collected', 'Rejected'].map(tab => <button type="button" role="tab" aria-selected={activeTab === tab} className={`sample-tab ${activeTab === tab ? 'active' : ''}`} key={tab} onClick={() => setActiveTab(tab)}>{tab}<span>{counts[tab]}</span></button>)}</div>
        <div className="sample-toolbar"><label className="sample-search"><Search size={16} /><input aria-label="Search sample collections" placeholder="Search accession, patient or test" value={query} onChange={event => setQuery(event.target.value)} />{query && <button type="button" aria-label="Clear search" onClick={() => setQuery('')}><X size={14} /></button>}</label><label className="sample-filter"><span className="sr-only">Sample type filter</span><select value={sampleFilter} onChange={event => setSampleFilter(event.target.value)}><option>All sample types</option>{sampleTypes.map(type => <option key={type}>{type}</option>)}</select><ChevronDown size={14} /></label><label className="sample-filter"><span className="sr-only">Priority filter</span><select value={priorityFilter} onChange={event => setPriorityFilter(event.target.value)}><option>All priorities</option><option>Routine</option><option>Urgent</option><option>STAT</option></select><ChevronDown size={14} /></label><label className="sample-filter"><span className="sr-only">Sort samples</span><select value={sortBy} onChange={event => setSortBy(event.target.value)}><option value="newest">Newest first</option><option value="oldest">Oldest first</option><option value="priority">Priority first</option></select><ChevronDown size={14} /></label></div>
        <div className="sample-table-scroll"><table className="sample-table collection-table"><thead><tr><th>Accession</th><th>Patient</th><th>Age / Sex</th><th>Test name</th><th>Sample</th><th>Collection date &amp; time</th><th>Priority</th><th>Status</th><th>Actions</th></tr></thead><tbody>{pagedRows.map(row => <tr key={row.accession}><td><button type="button" className="sample-accession" onClick={() => setDetails(row)}>{row.accession}</button><small className="sample-department">{row.patientId}</small></td><td><strong className="sample-patient-name">{row.patient}</strong><small className="sample-department">{row.department}</small></td><td>{row.age} / {row.sex}</td><td className="sample-tests-cell">{row.tests}</td><td><span className="master-sample">{row.container}</span></td><td>{row.collectedAt ? new Date(row.collectedAt).toLocaleString('en-US', {
                    month: 'short',
                    day: 'numeric',
                    hour: 'numeric',
                    minute: '2-digit'
                  }) : '—'}</td><td><span className={`sample-priority ${row.priority.toLowerCase()}`}><i />{row.priority}</span></td><td><span className={`collection-status ${row.status.toLowerCase()}`}>{row.status}</span></td><td><div className="collection-row-actions"><button type="button" aria-label={`View ${row.accession} details`} title="View details" onClick={() => setDetails(row)}><Eye size={14} /></button><button type="button" aria-label={`View ${row.accession} barcode`} title="View barcode" onClick={() => setBarcodeRecord(row)}><Barcode size={14} /></button>{row.status === 'Pending' && <><button type="button" aria-label={`Mark ${row.accession} collected`} title="Mark collected" onClick={() => openCollect(row)}><Check size={14} /></button><button type="button" aria-label={`Reject ${row.accession}`} title="Reject sample" onClick={() => {
                        setRejectTarget(row);
                        setRejectReason('Hemolyzed');
                        setRejectNotes('');
                      }}><X size={14} /></button></>}{row.status === 'Rejected' && <button type="button" title="Recollect sample" onClick={() => {
                      const nextNumber = nextAccessionNumber(rows);
                      const recollection = {
                        ...row,
                        accession: `ACC-${nextNumber}`,
                        barcode: `ACC-${nextNumber}`,
                        status: 'Pending',
                        collector: 'Unassigned',
                        collectedAt: collectionDate,
                        rejectionReason: undefined,
                        rejectionNotes: undefined
                      };
                      setRows(current => [recollection, ...current]);
                      onNotice(`Recollection ${recollection.accession} created.`);
                    }}><FlaskConical size={14} /></button>}</div></td></tr>)}</tbody></table>{visibleRows.length === 0 && <div className="master-empty">No samples match these filters.</div>}</div>
        <div className="sample-table-footer">
          <span className="sample-page-count">Showing {rangeStart}–{rangeEnd} of {visibleRows.length} samples{visibleRows.length > pageSize && <> · Page {page} of {totalPages}</>}</span>
          {visibleRows.length > pageSize && <nav className="sample-pagination" aria-label="Sample collection pagination">
            <button type="button" aria-label="Previous page" disabled={page === 1} onClick={() => setPage(current => Math.max(1, current - 1))}><ChevronLeft size={14} /></button>
            {Array.from({ length: totalPages }, (_, index) => index + 1).map(pageNumber => <button type="button" key={pageNumber} aria-label={`Page ${pageNumber}`} aria-current={page === pageNumber ? 'page' : undefined} onClick={() => setPage(pageNumber)}>{pageNumber}</button>)}
            <button type="button" aria-label="Next page" disabled={page === totalPages} onClick={() => setPage(current => Math.min(totalPages, current + 1))}><ChevronRight size={14} /></button>
          </nav>}
        </div>
      </section>
    </section>}
    {formOpen && <div className="sample-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) {
        setFormOpen(false);
        setIntakeRequest(null);
      }
    }}><section className="sample-dialog sample-intake-dialog" role="dialog" aria-modal="true" aria-labelledby="new-sample-title"><div className="sample-dialog-header"><div className="scan-dialog-icon"><FlaskConical size={19} /></div><div><h3 id="new-sample-title">New sample collection</h3><p>Patient, test, and specimen details</p></div><button type="button" aria-label="Close new sample form" onClick={() => {
            setFormOpen(false);
            setIntakeRequest(null);
          }}><X size={18} /></button></div><form onSubmit={createSample} className="sample-intake-form"><label>Search / select patient<input required aria-label="Search or select patient" list="sample-patients" value={patientSearch} onChange={event => {
              setIntakeRequest(null);
              setPatientSearch(event.target.value);
              setSelectedPatientId(patients.find(patient => `${patient.name} · ${patient.id}` === event.target.value)?.id || '');
            }} placeholder="Type a patient name or ID" /><datalist id="sample-patients">{patients.map(patient => <option key={patient.id} value={`${patient.name} · ${patient.id}`} />)}</datalist></label>{selectedPatientId && (() => {
            const patient = patients.find(item => item.id === selectedPatientId);
            return patient ? <div className="intake-patient-summary"><strong>{patient.name}</strong><span>{patient.id}</span><span>{patient.age} years · {patient.sex}</span></div> : null;
          })()}<label>Select test<select value={selectedTest} onChange={event => {
              const testName = event.target.value;
              setIntakeRequest(null);
              setSelectedTest(testName);
              const nextTest = availableTests.find(test => test.name === testName);
              if (nextTest) setSampleType(nextTest.sample);
            }}>{availableTests.map(test => <option key={test.name} value={test.name}>{test.name} · {test.department}</option>)}</select></label><div className="intake-field-grid"><label>Sample type<select aria-label="Sample type" value={sampleType} onChange={event => setSampleType(event.target.value)}>{sampleOptions.map(type => <option key={type} value={type}>{type}</option>)}</select></label><label>Priority<select value={priority} onChange={event => setPriority(event.target.value)}><option>Routine</option><option>Urgent</option><option>STAT</option></select></label><label>Collection date &amp; time<input type="datetime-local" value={collectionDate} onChange={event => setCollectionDate(event.target.value)} required /></label><label>Collection site<select value={site} onChange={event => setSite(event.target.value)}><option>Outpatient</option><option>Ward</option><option>Emergency</option><option>ICU</option><option>Home collection</option></select></label></div><div className="intake-barcode-note"><Barcode size={15} /><span>Barcode generated automatically from the accession number</span></div><label>Collection notes<textarea rows={3} value={notes} onChange={event => setNotes(event.target.value)} placeholder="Optional collection notes" /></label>{newFormError && <p className="intake-error" role="alert">{newFormError}</p>}<div className="sample-dialog-actions"><button type="button" className="sample-dialog-secondary" onClick={() => {
              setFormOpen(false);
              setIntakeRequest(null);
            }}>Cancel</button><button type="submit" className="sample-dialog-primary"><Plus size={14} />Create sample</button></div></form></section></div>}
    {details && <div className="sample-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) setDetails(null);
    }}><section className="sample-dialog" role="dialog" aria-modal="true" aria-labelledby="sample-details-title"><div className="sample-dialog-header"><div className="scan-dialog-icon"><Eye size={18} /></div><div><h3 id="sample-details-title">Sample details · {details.accession}</h3><p>{details.patient} · {details.patientId}</p></div><button type="button" aria-label="Close details" onClick={() => setDetails(null)}><X size={18} /></button></div><dl className="sample-detail-grid"><div><dt>Patient</dt><dd>{details.patient} ({details.age}/{details.sex})</dd></div><div><dt>Test</dt><dd>{details.tests}</dd></div><div><dt>Sample type</dt><dd>{details.container}</dd></div><div><dt>Collection site</dt><dd>{details.collectionSite}</dd></div><div><dt>Priority</dt><dd>{details.priority}</dd></div><div><dt>Status</dt><dd>{details.status}</dd></div><div><dt>Collected at</dt><dd>{details.collectedAt || 'Not collected'}</dd></div><div><dt>Collector</dt><dd>{details.collector}</dd></div><div><dt>Barcode</dt><dd>{details.barcode}</dd></div>{details.rejectionReason && <div><dt>Rejection reason</dt><dd>{details.rejectionReason}{details.rejectionNotes ? ` — ${details.rejectionNotes}` : ''}</dd></div>}{details.collectionNotes && <div className="detail-wide"><dt>Collection notes</dt><dd>{details.collectionNotes}</dd></div>}</dl><div className="sample-dialog-actions"><button type="button" className="sample-dialog-secondary" onClick={() => setDetails(null)}>Close</button></div></section></div>}
    {barcodeRecord && <div className="sample-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) setBarcodeRecord(null);
    }}><section className="sample-dialog barcode-label-dialog" role="dialog" aria-modal="true" aria-labelledby="barcode-title"><div className="sample-dialog-header"><div className="scan-dialog-icon"><Barcode size={19} /></div><div><h3 id="barcode-title">Sample barcode</h3><p>{barcodeRecord.accession} · {barcodeRecord.patient}</p></div><button type="button" aria-label="Close barcode" onClick={() => setBarcodeRecord(null)}><X size={18} /></button></div><div className="single-barcode-label"><strong>{barcodeRecord.accession}</strong><span>{barcodeRecord.tests} · {barcodeRecord.container}</span><svg ref={barcodeRef} role="img" aria-label={`Barcode for ${barcodeRecord.accession}`} /><small>{barcodeRecord.barcode}</small></div><div className="sample-dialog-actions"><button type="button" className="sample-dialog-secondary" onClick={() => setBarcodeRecord(null)}>Close</button><button type="button" className="sample-dialog-primary" onClick={() => window.print()}><Printer size={14} />Print barcode</button></div></section></div>}
    {collectTarget && <div className="sample-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) setCollectTarget(null);
    }}><section className="sample-dialog collect-dialog" role="dialog" aria-modal="true" aria-labelledby="collect-title"><div className="sample-dialog-header"><div className="sample-success-icon"><CheckCircle2 size={19} /></div><div><h3 id="collect-title">Mark collected · {collectTarget.accession}</h3><p>{collectTarget.patient} · {collectTarget.tests}</p></div><button type="button" aria-label="Close collect sample dialog" onClick={() => setCollectTarget(null)}><X size={18} /></button></div><form className="sample-intake-form" onSubmit={confirmCollect}><div className="intake-patient-summary"><strong>{collectTarget.container}</strong><span>{collectTarget.department}</span><span>{collectTarget.priority} priority</span></div><div className="intake-field-grid"><label>Collector<input required list="sample-collectors" value={collectorName} onChange={event => setCollectorName(event.target.value)} placeholder="Staff name" /><datalist id="sample-collectors"><option value="P. Nair" /><option value="S. Rao" /><option value="A. Mehta" /></datalist></label><label>Collection date &amp; time<input required type="datetime-local" value={collectDateTime} onChange={event => setCollectDateTime(event.target.value)} /></label></div><label>Collection site<select value={collectSite} onChange={event => setCollectSite(event.target.value)}><option>Outpatient</option><option>Ward</option><option>Emergency</option><option>ICU</option><option>Home collection</option></select></label><label>Collection notes<textarea rows={2} value={collectNotes} onChange={event => setCollectNotes(event.target.value)} placeholder="Optional notes for this collection" /></label><p className="collect-confirm-note" style={{
            margin: 0
          }}><CheckCircle2 size={13} />A barcode label will be ready to print once this sample is collected.</p><div className="sample-dialog-actions"><button type="button" className="sample-dialog-secondary" onClick={() => setCollectTarget(null)}>Cancel</button><button type="submit" className="sample-dialog-primary"><Check size={14} />Confirm collection</button></div></form></section></div>}
    {rejectTarget && <div className="sample-modal-backdrop" onMouseDown={event => {
      if (event.target === event.currentTarget) setRejectTarget(null);
    }}><section className="sample-dialog reject-dialog" role="dialog" aria-modal="true" aria-labelledby="reject-title"><div className="sample-dialog-header"><div className="sample-alert-icon"><AlertCircle size={19} /></div><div><h3 id="reject-title">Reject sample · {rejectTarget.accession}</h3><p>{rejectTarget.patient} · {rejectTarget.tests}</p></div><button type="button" aria-label="Close reject sample dialog" onClick={() => setRejectTarget(null)}><X size={18} /></button></div><label className="reject-field"><span>Rejection reason <b>*</b></span><span className="reject-select-wrap"><select value={rejectReason} onChange={event => setRejectReason(event.target.value)}><option>Hemolyzed</option><option>Insufficient</option><option>Clotted</option><option>Wrong tube</option><option>Other</option></select><ChevronDown size={14} /></span></label><label className="reject-field"><span>Notes</span><textarea rows={3} placeholder="Add details for the rejection record…" value={rejectNotes} onChange={event => setRejectNotes(event.target.value)} /></label><label className="recollect-option"><input type="checkbox" checked={recollect} onChange={event => setRecollect(event.target.checked)} /><span>Trigger recollection request</span></label><div className="sample-dialog-actions"><button type="button" className="sample-dialog-secondary" onClick={() => setRejectTarget(null)}>Cancel</button><button type="button" className="sample-dialog-danger" onClick={rejectSample}>Confirm rejection</button></div></section></div>}
  </>;
}
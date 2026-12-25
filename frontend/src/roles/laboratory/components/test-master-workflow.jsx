import { useMemo, useState, useEffect } from 'react';
import { X, Plus, Check, Clock3, Search, ChevronDown, ChevronLeft, ShieldCheck, ChevronRight } from 'lucide-react';

import { KftDemoWorkspace } from './kft-demo-workspace';
import { initialTests, referenceAnalytes, initialSampleTypes } from '../services/testService';

export function TestMasterWorkflow({
  onNotice,
  onSaveResult,
  onTestsChange
}) {
  const [tests, setTests] = useState(initialTests);
  useEffect(() => {
    onTestsChange?.(tests);
  }, [tests, onTestsChange]);
  const [sampleTypes, setSampleTypes] = useState(initialSampleTypes);
  const [rangeRows, setRangeRows] = useState(referenceAnalytes);
  const [query, setQuery] = useState('');
  const [department, setDepartment] = useState('All departments');
  const [sampleType, setSampleType] = useState('All sample types');
  const [activeFilter, setActiveFilter] = useState('All tests');
  const [page, setPage] = useState(1);
  const pageSize = 8;
  const [editing, setEditing] = useState(null);
  const [tab, setTab] = useState('General');
  const [menu, setMenu] = useState(null);
  const [saved, setSaved] = useState(false);
  const [sampleTypeError, setSampleTypeError] = useState('');
  const [showKftDemo, setShowKftDemo] = useState(false);
  const activeSampleTypes = sampleTypes.filter(item => item.active);
  const inactiveSelectedSampleType = editing ? sampleTypes.find(item => item.name === editing.sampleChoice && !item.active) : undefined;
  const visible = useMemo(() => tests.filter(item => {
    const matchesQuery = `${item.code} ${item.name} ${item.department}`.toLowerCase().includes(query.toLowerCase());
    const matchesSample = sampleType === 'All sample types' || (sampleType === 'Other' ? item.sampleIsCustom ?? !sampleTypes.some(type => type.name === item.sample && type.name !== 'Other') : item.sample === sampleType);
    return matchesQuery && (department === 'All departments' || item.department === department) && matchesSample && (activeFilter === 'All tests' || (activeFilter === 'Active' ? item.active : !item.active));
  }), [tests, sampleTypes, query, department, sampleType, activeFilter]);
  const totalPages = Math.max(1, Math.ceil(visible.length / pageSize));
  const pagedTests = visible.slice((page - 1) * pageSize, page * pageSize);
  const rangeStart = visible.length ? (page - 1) * pageSize + 1 : 0;
  const rangeEnd = Math.min(page * pageSize, visible.length);
  useEffect(() => {
    setPage(1);
  }, [query, department, sampleType, activeFilter]);
  useEffect(() => {
    setPage(current => Math.min(current, totalPages));
  }, [totalPages]);
  const startEdit = item => {
    const isCustomSample = item ? item.sampleIsCustom ?? !sampleTypes.some(type => type.name === item.sample && type.name !== 'Other') : false;
    setEditing(item ? {
      ...item,
      sampleChoice: isCustomSample ? 'Other' : item.sample,
      customSampleType: isCustomSample ? item.sample : ''
    } : {
      code: '',
      name: '',
      department: 'Biochemistry',
      sampleChoice: '',
      customSampleType: '',
      tat: '4h',
      active: true,
      method: '',
      price: '',
      version: 0
    });
    setSampleTypeError('');
    setTab('General');
    setSaved(false);
  };
  const save = () => {
    if (!editing?.code.trim() || !editing.name.trim()) {
      onNotice('Test code and name are required.');
      return;
    }
    if (!editing.sampleChoice) {
      setSampleTypeError('Select a sample type.');
      onNotice('Sample type is required.');
      return;
    }
    const sample = editing.sampleChoice === 'Other' ? editing.customSampleType.trim() : editing.sampleChoice;
    if (!sample) {
      setSampleTypeError('Enter a custom sample type.');
      onNotice('Custom sample type is required.');
      return;
    }
    const {
      sampleChoice,
      customSampleType,
      ...testFields
    } = editing;
    const next = {
      ...testFields,
      sample,
      sampleIsCustom: sampleChoice === 'Other',
      version: (tests.find(item => item.code === editing.code)?.version || 0) + 1
    };
    setTests(current => current.some(item => item.code === next.code) ? current.map(item => item.code === next.code ? next : item) : [next, ...current]);
    setPage(1);
    setSaved(true);
    setSampleTypeError('');
    onNotice(`${next.code} saved as version ${next.version}, effective today.`);
    setEditing(null);
  };
  const toggleActive = item => setTests(current => current.map(row => row.code === item.code ? {
    ...row,
    active: !row.active,
    version: row.version + 1
  } : row));
  return <section className="master-workspace" aria-label="Test master">
    <div className="master-heading"><div><div className="sample-page-eyebrow">LAB CONFIGURATION <i /> TEST CATALOG</div><h2 style={{
          fontSize: '18px'
        }}>Test Master</h2><p>Configure tests, reference ranges, panels, and instrument mappings.</p></div><div className="heading-actions"><button className="button button-primary" onClick={() => setShowKftDemo(true)}><Plus size={15} />New Test</button></div></div>
    <div className="panel master-panel"><div className="master-toolbar"><label className="master-search"><Search size={15} /><input aria-label="Search tests" placeholder="Search by code or test name" value={query} onChange={event => setQuery(event.target.value)} /></label><label className="master-select"><select aria-label="Department" value={department} onChange={event => setDepartment(event.target.value)}><option>All departments</option><option>Hematology</option><option>Biochemistry</option><option>Immunology</option></select><ChevronDown size={13} /></label><label className="master-select"><span className="sr-only">Sample type</span><select value={sampleType} onChange={event => setSampleType(event.target.value)}><option>All sample types</option>{activeSampleTypes.map(item => <option key={item.name} value={item.name}>{item.name}</option>)}</select><ChevronDown size={13} /></label><label className="master-select"><span className="sr-only">Status</span><select value={activeFilter} onChange={event => setActiveFilter(event.target.value)}><option>All tests</option><option>Active</option><option>Inactive</option></select><ChevronDown size={13} /></label></div>
      <div className="master-table-scroll"><table className="master-table"><thead><tr><th>CODE</th><th>TEST NAME</th><th>DEPARTMENT</th><th>SAMPLE</th><th>TAT</th><th>ACTIVE</th><th>VERSION</th><th className="master-actions-heading">ACTIONS</th></tr></thead><tbody>{pagedTests.map(item => <tr key={item.code}><td><button className="master-code" onClick={() => item.code === 'KFT001' || item.name === 'Kidney Function Test' ? setShowKftDemo(true) : startEdit(item)}>{item.code}</button></td><td><strong>{item.name}</strong><small>{item.method || 'Method not set'} · ₹{item.price || '—'}</small></td><td>{item.department}</td><td><span className="master-sample">{item.sample}</span></td><td><span className="master-tat"><Clock3 size={12} />{item.tat}</span></td><td><button className={`master-active ${item.active ? 'is-active' : ''}`} aria-label={`${item.active ? 'Deactivate' : 'Activate'} ${item.code}`} onClick={() => toggleActive(item)}><i /></button></td><td><span className="master-version">v{item.version}</span></td><td className="master-menu-cell"><button className="master-more" aria-label={`More options for ${item.code}`} onClick={() => setMenu(menu === item.code ? null : item.code)}>•••</button>{menu === item.code && <div className="master-row-menu"><button onClick={() => {
                    item.code === 'KFT001' || item.name === 'Kidney Function Test' ? setShowKftDemo(true) : startEdit(item);
                    setMenu(null);
                  }}>Edit test</button><button onClick={() => {
                    onNotice(`${item.code} version history: v1–v${item.version}.`);
                    setMenu(null);
                  }}>Version history</button><button onClick={() => {
                    toggleActive(item);
                    setMenu(null);
                  }}>{item.active ? 'Deactivate' : 'Activate'}</button></div>}</td></tr>)}</tbody></table>{visible.length === 0 && <div className="master-empty">No tests match these filters.</div>}</div><div className="master-footer master-table-footer"><span>Showing {rangeStart}–{rangeEnd} of {visible.length} tests{visible.length > pageSize && <> · Page {page} of {totalPages}</>}</span>{visible.length > pageSize && <nav className="master-pagination" aria-label="Test master pagination"><button type="button" disabled={page === 1} onClick={() => setPage(current => Math.max(1, current - 1))}><ChevronLeft size={13} />Prev</button>{Array.from({ length: totalPages }, (_, index) => index + 1).map(pageNumber => <button type="button" key={pageNumber} aria-label={`Page ${pageNumber}`} aria-current={page === pageNumber ? 'page' : undefined} onClick={() => setPage(pageNumber)}>{pageNumber}</button>)}<button type="button" disabled={page === totalPages} onClick={() => setPage(current => Math.min(totalPages, current + 1))}>Next<ChevronRight size={13} /></button></nav>}<span className="master-footer-note"><ShieldCheck size={13} />Versioned changes preserve historical result ranges</span></div></div>
    {editing && <div className="master-overlay" role="presentation" onMouseDown={event => {
      if (event.target === event.currentTarget) setEditing(null);
    }}><section className="master-editor" role="dialog" aria-modal="true" aria-labelledby="master-editor-title"><header className="master-editor-header"><div><span className="master-editor-kicker">TEST CONFIGURATION · {editing.version ? `VERSION ${editing.version + 1}` : 'NEW TEST'}</span><h3 id="master-editor-title">{editing.code ? `Edit ${editing.name}` : 'Create test'}</h3></div><button aria-label="Close editor" className="master-close" onClick={() => setEditing(null)}><X size={18} /></button></header><nav className="master-editor-tabs" aria-label="Test settings">{['General', 'Analytes & Ranges', 'Panels', 'QC', 'Instruments'].map(name => <button key={name} className={tab === name ? 'selected' : ''} onClick={() => setTab(name)}>{name}</button>)}</nav><div className="master-editor-body">{tab === 'General' ? <div className="master-fields"><label>Test name<input value={editing.name} onChange={event => setEditing({
                ...editing,
                name: event.target.value
              })} placeholder="e.g. Complete Blood Count" /></label><label>Test code<input value={editing.code} onChange={event => setEditing({
                ...editing,
                code: event.target.value.toUpperCase()
              })} placeholder="e.g. CBC" /></label><label>Department<select value={editing.department} onChange={event => setEditing({
                ...editing,
                department: event.target.value
              })}><option>Hematology</option><option>Biochemistry</option><option>Immunology</option><option>Microbiology</option></select></label><label>Sample type<select required value={editing.sampleChoice} aria-invalid={sampleTypeError ? true : undefined} aria-describedby={sampleTypeError ? 'sample-type-error' : undefined} onChange={event => {
                setEditing({
                  ...editing,
                  sampleChoice: event.target.value,
                  customSampleType: event.target.value === 'Other' ? editing.customSampleType : ''
                });
                setSampleTypeError('');
              }}><option value="" disabled>Select sample type</option>{activeSampleTypes.map(item => <option key={item.name} value={item.name}>{item.name}</option>)}{inactiveSelectedSampleType && <option value={inactiveSelectedSampleType.name} disabled>{inactiveSelectedSampleType.name} (inactive · existing assignment)</option>}</select></label>{editing.sampleChoice === 'Other' && <label>Custom sample type<input required value={editing.customSampleType} aria-invalid={sampleTypeError ? true : undefined} aria-describedby={sampleTypeError ? 'sample-type-error' : undefined} onChange={event => {
                setEditing({
                  ...editing,
                  customSampleType: event.target.value
                });
                setSampleTypeError('');
              }} placeholder="Enter sample type" /></label>}{sampleTypeError && <p className="master-helper" id="sample-type-error" role="alert">{sampleTypeError}</p>}<label>Turnaround time<input value={editing.tat} onChange={event => setEditing({
                ...editing,
                tat: event.target.value
              })} /></label><label>Method<input value={editing.method} onChange={event => setEditing({
                ...editing,
                method: event.target.value
              })} /></label><label>Price (₹)<input value={editing.price} onChange={event => setEditing({
                ...editing,
                price: event.target.value
              })} /></label><label className="master-switch-label">Active<input type="checkbox" checked={editing.active} onChange={event => setEditing({
                ...editing,
                active: event.target.checked
              })} /><span className="master-switch" /></label><p className="master-version-note"><ShieldCheck size={15} />Saving creates a new effective version. Existing reports keep their original ranges.</p></div> : tab === 'Analytes & Ranges' ? <div className="master-referenceAnalytes"><div className="master-section-title"><div><strong>Reference ranges & critical limits</strong><small>Ranges are matched by age band and sex.</small></div><button className="button button-secondary" onClick={() => setRangeRows(current => [...current, {
                name: 'New analyte',
                unit: '',
                low: '',
                high: '',
                sex: 'All',
                critical: ''
              }])}><Plus size={14} />Add Analyte</button></div><div className="master-range-table"><div className="master-range-head"><span>ANALYTE</span><span>UNIT</span><span>LOW</span><span>HIGH</span><span>AGE BAND</span><span>SEX</span><span>CRITICAL</span></div>{rangeRows.map((row, index) => <div className="master-range-row" key={`${row.name}-${row.sex}-${index}`}><input aria-label={`Analyte name ${index + 1}`} value={row.name} onChange={event => setRangeRows(current => current.map((item, itemIndex) => itemIndex === index ? {
                  ...item,
                  name: event.target.value
                } : item))} /><span>{row.unit}</span><input aria-label={`${row.name} low range`} value={row.low} onChange={event => setRangeRows(current => current.map((item, itemIndex) => itemIndex === index ? {
                  ...item,
                  low: event.target.value
                } : item))} /><input aria-label={`${row.name} high range`} value={row.high} onChange={event => setRangeRows(current => current.map((item, itemIndex) => itemIndex === index ? {
                  ...item,
                  high: event.target.value
                } : item))} /><span>All ages</span><span>{row.sex}</span><input aria-label={`${row.name} critical thresholds`} value={row.critical} onChange={event => setRangeRows(current => current.map((item, itemIndex) => itemIndex === index ? {
                  ...item,
                  critical: event.target.value
                } : item))} /></div>)}</div><p className="master-helper">Critical thresholds trigger result-entry alerts and require a documented callback.</p></div> : tab === 'Panels' ? <div className="master-config"><h4>Panel composition</h4><p>Include component tests in this panel; each child analyte retains its own effective range.</p><label><input type="checkbox" defaultChecked /> Hemoglobin (Hb)</label><label><input type="checkbox" defaultChecked /> White blood cells (WBC)</label><label><input type="checkbox" defaultChecked /> Platelets (Plt)</label><label><input type="checkbox" /> Hematocrit (Hct)</label></div> : tab === 'Instruments' ? <div className="master-config"><h4>Analyzer code mapping</h4><p>Map incoming analyzer codes to LIS referenceAnalytes.</p>{['WBC', 'RBC', 'HGB', 'PLT'].map((code, index) => <label className="master-mapping" key={code}><span>Sysmex XN-1000 · {code}</span><select defaultValue={['WBC', 'RBC', 'Hemoglobin', 'Platelets'][index]}><option>WBC</option><option>RBC</option><option>Hemoglobin</option><option>Platelets</option><option>Unmapped</option></select></label>)}</div> : <div className="master-config"><h4>Quality control schedule</h4><p>Define QC checkpoints before patient testing.</p><label>QC frequency<select defaultValue="Every 8 hours"><option>Every 8 hours</option><option>Every shift</option><option>Daily</option></select></label><label>Required control levels<select defaultValue="Normal + Abnormal"><option>Normal + Abnormal</option><option>Normal only</option><option>Three levels</option></select></label><label><input type="checkbox" defaultChecked /> Block results when QC is overdue</label></div>}</div><footer className="master-editor-footer"><span>{saved ? <><Check size={14} />Saved</> : editing.version ? `Current version v${editing.version} · effective now` : 'New test setup'}</span><button className="button button-secondary" onClick={() => setEditing(null)}>Cancel</button><button className="button button-primary" onClick={save}>Save changes</button></footer></section></div>}
    {showKftDemo && <KftDemoWorkspace onClose={() => setShowKftDemo(false)} onNotice={onNotice} onSaveResult={onSaveResult} onSaveTest={savedTest => setTests(current => current.map(item => item.code === 'KFT001' || item.name === 'Kidney Function Test' ? {
      ...item,
      ...savedTest,
      version: item.version + 1
    } : item))} />}
  </section>;
}
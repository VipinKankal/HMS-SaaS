import '../styles/test-master.css';

import { useRef, useMemo, useState, useEffect } from 'react';
import { Eye, Clock3, Pencil, Search, AlertCircle, FilePenLine, LockKeyhole, ChevronDown, ShieldCheck, CheckCircle2, MoreVertical } from 'lucide-react';

import { KftDemoWorkspace } from './kft-demo-workspace';
import { getInHouseTests, saveTestTemplate, getBranchTestPricing, getSavedTestTemplates } from '../services/testMasterService';

export function TestMasterWorkflow({ onNotice, onOpenResultEntry }) {
  const [tests, setTests] = useState([]);
  const [pricing, setPricing] = useState([]);
  const [templates, setTemplates] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [pricingError, setPricingError] = useState('');
  const [templateError, setTemplateError] = useState('');
  const [retryCount, setRetryCount] = useState(0);
  const [selectedTest, setSelectedTest] = useState(null);
  const [previewTest, setPreviewTest] = useState(null);
  const [openActionCode, setOpenActionCode] = useState(null);
  const rowActionsRef = useRef(null);
  const [query, setQuery] = useState('');
  const [department, setDepartment] = useState('All departments');
  const [sampleType, setSampleType] = useState('All sample types');
  const [activeFilter, setActiveFilter] = useState('All tests');

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');
    setPricingError('');
    try {
      setTemplates(getSavedTestTemplates());
      setTemplateError('');
    } catch (loadError) {
      setTemplateError(loadError instanceof Error ? loadError.message : 'Unexpected error loading saved templates.');
    }
    getInHouseTests()
      .then(records => {
        if (!cancelled) setTests(records);
        return getBranchTestPricing(records)
          .then(prices => {
            if (!cancelled) setPricing(prices);
          })
          .catch(loadError => {
            if (!cancelled) {
              setPricing([]);
              setPricingError(loadError instanceof Error
                ? loadError.message
                : 'Unexpected error loading laboratory pricing.');
            }
          });
      })
      .catch(loadError => {
        if (!cancelled) {
          setTests([]);
          setError(loadError instanceof Error ? loadError.message : 'Unexpected error loading in-house tests.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [retryCount]);

  useEffect(() => {
    if (!openActionCode) return undefined;
    rowActionsRef.current?.querySelector('[role="menuitem"]:not(:disabled)')?.focus();
    const closeOutside = event => {
      if (!rowActionsRef.current?.contains(event.target)) setOpenActionCode(null);
    };
    const closeOnEscape = event => {
      if (event.key === 'Escape') {
        rowActionsRef.current?.querySelector('[aria-haspopup="menu"]')?.focus();
        setOpenActionCode(null);
      }
    };
    document.addEventListener('pointerdown', closeOutside);
    document.addEventListener('keydown', closeOnEscape);
    return () => {
      document.removeEventListener('pointerdown', closeOutside);
      document.removeEventListener('keydown', closeOnEscape);
    };
  }, [openActionCode]);

  const departments = useMemo(
    () => [...new Set(tests.map(test => test.department).filter(value => value && value !== '—'))].sort(),
    [tests],
  );
  const sampleTypes = useMemo(
    () => [...new Set(tests.map(test => test.sample).filter(value => value && value !== '—'))].sort(),
    [tests],
  );
  const visible = useMemo(() => tests.filter(test => {
    const matchesQuery = `${test.code} ${test.name} ${test.department}`.toLowerCase().includes(query.toLowerCase());
    const matchesDepartment = department === 'All departments' || test.department === department;
    const matchesSample = sampleType === 'All sample types' || test.sample === sampleType;
    const matchesStatus = activeFilter === 'All tests' || (activeFilter === 'Active' ? test.active : !test.active);
    return matchesQuery && matchesDepartment && matchesSample && matchesStatus;
  }), [tests, query, department, sampleType, activeFilter]);
  const pricingByTest = useMemo(() => new Map(pricing.flatMap(record => [
    ...(record.code ? [[`code:${record.code}`, record]] : []),
    ...(record.testId ? [[`id:${record.testId}`, record]] : []),
  ])), [pricing]);
  const templatesByTestId = useMemo(() => new Map(templates.map(template => [template.testId, template])), [templates]);
  const priceForTest = test => pricingByTest.get(`id:${test.id}`) || pricingByTest.get(`code:${test.code}`);
  const formatPrice = price => price == null
    ? 'Not set'
    : new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2, minimumFractionDigits: 0 }).format(price);
  const saveTemplate = template => {
    if (!selectedTest?.id) throw new Error('Select a test before saving its result template.');
    const saved = saveTestTemplate(selectedTest.id, template);
    setTemplates(current => [...current.filter(item => item.testId !== saved.testId), saved]);
    setSelectedTest(current => current ? { ...current, template: saved } : current);
    setTemplateError('');
    return saved;
  };

  return <section className="master-workspace" aria-label="Test master">
    <div className="master-heading"><div><div className="sample-page-eyebrow">LAB CONFIGURATION <i /> TEST CATALOG</div><h2 style={{ fontSize: '18px' }}>Test Master</h2><p>In-house tests from your laboratory catalog.</p></div></div>
    <div className="panel master-panel">
      <div className="master-toolbar">
        <label className="master-search"><Search size={15} /><input aria-label="Search tests" placeholder="Search by code or test name" value={query} onChange={event => setQuery(event.target.value)} /></label>
        <label className="master-select"><span className="sr-only">Department</span><select aria-label={`Department: ${department}`} title={department} value={department} onChange={event => setDepartment(event.target.value)}><option>All departments</option>{departments.map(value => <option key={value}>{value}</option>)}</select><ChevronDown size={13} /></label>
        <label className="master-select"><span className="sr-only">Sample type</span><select aria-label={`Sample type: ${sampleType}`} title={sampleType} value={sampleType} onChange={event => setSampleType(event.target.value)}><option>All sample types</option>{sampleTypes.map(value => <option key={value}>{value}</option>)}</select><ChevronDown size={13} /></label>
        <label className="master-select"><span className="sr-only">Status</span><select aria-label={`Status: ${activeFilter}`} title={activeFilter} value={activeFilter} onChange={event => setActiveFilter(event.target.value)}><option>All tests</option><option>Active</option><option>Inactive</option></select><ChevronDown size={13} /></label>
      </div>
      <div className="master-table-scroll">
        <table className="master-table">
          <thead><tr><th>CODE</th><th>TEST NAME</th><th>DEPARTMENT</th><th>SAMPLE</th><th>TAT</th><th>PRICE</th><th>STATUS</th><th>VERSION</th><th /></tr></thead>
          <tbody>{visible.map(test => {
            const catalogPrice = priceForTest(test);
            const savedTemplate = templatesByTestId.get(test.id);
            const hasActivePrice = !pricingError && catalogPrice?.active && catalogPrice.price != null;
            const isTemplateReady = test.active && hasActivePrice;
            const status = pricingError ? 'Pricing unavailable' : !hasActivePrice ? 'Pending Pricing' : !test.active ? 'Inactive' : 'Pricing Set';
            const StatusIcon = status === 'Pricing Set' ? CheckCircle2 : status === 'Pending Pricing' ? Clock3 : AlertCircle;
            const statusClass = status === 'Pricing Set' ? 'ready' : status === 'Pending Pricing' ? 'pending' : status === 'Inactive' ? 'inactive' : 'unavailable';
            const actionIcon = savedTemplate ? (isTemplateReady ? Pencil : LockKeyhole) : (isTemplateReady ? FilePenLine : LockKeyhole);
            const ActionIcon = actionIcon;
            const actionTitle = !isTemplateReady
              ? status === 'Pending Pricing' ? 'Pricing required — Set pricing in Owner → Laboratory Pricing' : 'Template configuration unavailable'
              : savedTemplate ? 'Edit result entry template' : 'Configure result entry template';
            const testRecord = {
              ...test,
              isTemplateReady,
              price: catalogPrice?.price ?? null,
              priceLabel: formatPrice(catalogPrice?.price),
              template: savedTemplate,
            };
            const menuOpen = openActionCode === test.code;
            const menuIndex = visible.findIndex(row => row.code === test.code);
            const menuPlacement = visible.length > 1 && menuIndex >= visible.length - 2 ? 'is-above' : '';
            const editHint = status === 'Pending Pricing'
              ? 'Set pricing in Owner → Laboratory Pricing to enable editing.'
              : 'Template configuration unavailable.';
            return <tr key={test.code}>
            <td><span className="master-code">{test.code}</span></td>
            <td><strong>{test.name}</strong><small>{test.method || 'Method not set'}</small></td>
            <td>{test.department}</td>
            <td><span className="master-sample">{test.sample}</span></td>
            <td><span className="master-tat"><Clock3 size={12} />{test.tat}</span></td>
            <td>{catalogPrice?.price == null ? <span className="master-price-unset"><LockKeyhole size={12} aria-hidden="true" />Not set</span> : formatPrice(catalogPrice.price)}</td>
            <td><span className={`master-status master-status-${statusClass}`}><StatusIcon size={13} aria-hidden="true" /><span>{status}</span></span></td>
            <td><span className="master-version">{savedTemplate ? `v${savedTemplate.version}` : test.version === null || test.version === undefined ? '—' : `v${test.version}`}</span></td>
            <td className="master-action-cell"><div className="master-action-group">
              <button type="button" className={`button button-secondary master-template-action${savedTemplate ? ' is-icon-only' : ''}${!isTemplateReady ? ' is-locked' : ''}`} aria-label={savedTemplate ? 'Edit template' : undefined} title={actionTitle} onClick={() => setSelectedTest(testRecord)}>{savedTemplate ? <ActionIcon size={15} aria-hidden="true" /> : <><ActionIcon size={14} aria-hidden="true" /><span>Configure template</span></>}</button>
              <div className="master-row-actions" ref={menuOpen ? rowActionsRef : null}>
                <button type="button" className="master-row-actions-trigger" aria-label={`Row actions for ${test.code}`} aria-haspopup="menu" aria-expanded={menuOpen} aria-controls={`test-actions-${test.code}`} title={`Row actions for ${test.code}`} onClick={() => setOpenActionCode(menuOpen ? null : test.code)}><MoreVertical size={17} aria-hidden="true" /></button>
                {menuOpen && <div className={`master-row-menu ${menuPlacement}`} id={`test-actions-${test.code}`} role="menu" aria-label={`Actions for ${test.code}`} onKeyDown={event => {
                  if (!['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) return;
                  const items = Array.from(event.currentTarget.querySelectorAll('[role="menuitem"]:not(:disabled)'));
                  const currentIndex = items.indexOf(document.activeElement);
                  const nextIndex = event.key === 'Home' ? 0
                    : event.key === 'End' ? items.length - 1
                      : (currentIndex + (event.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length;
                  event.preventDefault();
                  items[nextIndex]?.focus();
                }}>
                  <button type="button" role="menuitem" onClick={() => { setOpenActionCode(null); setPreviewTest(testRecord); }}><Eye size={14} aria-hidden="true" />View</button>
                  <button type="button" role="menuitem" disabled={!isTemplateReady} title={isTemplateReady ? actionTitle : editHint} onClick={() => { setOpenActionCode(null); setSelectedTest(testRecord); }}><Pencil size={14} aria-hidden="true" />Edit</button>
                  {!isTemplateReady && <p className="master-row-menu-hint">{editHint}</p>}
                </div>}
              </div>
            </div></td>
            </tr>;
          })}</tbody>
        </table>
        {loading && <div className="master-empty" role="status">Loading in-house tests…</div>}
        {!loading && error && <div className="master-empty" role="alert"><p>Unable to load in-house tests: {error}</p><button className="button button-secondary" onClick={() => setRetryCount(count => count + 1)}>Retry</button></div>}
        {!loading && !error && pricingError && <div className="master-empty" role="alert"><p>Unable to verify Owner pricing: {pricingError}. Template editing is locked until pricing is available.</p><button className="button button-secondary" onClick={() => setRetryCount(count => count + 1)}>Retry pricing</button></div>}
        {!loading && !error && templateError && <div className="master-empty" role="alert">Unable to load saved result templates: {templateError}</div>}
        {!loading && !error && visible.length === 0 && <div className="master-empty">{tests.length === 0 ? 'No in-house tests are configured.' : 'No tests match these filters.'}</div>}
      </div>
      <div className="master-footer"><span>{loading ? 'Loading tests…' : `${visible.length} of ${tests.length} tests`}</span><span><ShieldCheck size={13} />Live in-house catalog</span></div>
    </div>
    {selectedTest && <KftDemoWorkspace key={selectedTest.code} testRecord={selectedTest} onSaveTest={saveTemplate} onOpenResultEntry={onOpenResultEntry} onClose={() => setSelectedTest(null)} onNotice={onNotice} />}
    {previewTest && <TestMasterPreview testRecord={previewTest} onClose={() => setPreviewTest(null)} />}
  </section>;
}

function TestMasterPreview({ testRecord, onClose }) {
  const template = testRecord.template?.template;
  const analytes = Array.isArray(template?.analytes) ? template.analytes : [];
  const templateTest = template?.test || {};
  const panels = Array.isArray(template?.panelIds)
    ? analytes.filter(item => template.panelIds.includes(item.id))
    : analytes;
  const display = value => value == null || value === '' ? '—' : value;
  const range = item => item.referenceRange || item.reference || (
    item.low != null && item.high != null ? `${item.low}–${item.high}` : '—'
  );

  useEffect(() => {
    const closeOnEscape = event => {
      if (event.key === 'Escape') onClose();
    };
    document.addEventListener('keydown', closeOnEscape);
    return () => document.removeEventListener('keydown', closeOnEscape);
  }, [onClose]);

  return <div className="master-preview-backdrop" role="presentation" onMouseDown={event => {
    if (event.target === event.currentTarget) onClose();
  }}>
    <section className="master-preview-dialog" role="dialog" aria-modal="true" aria-labelledby="master-preview-title">
      <header><div><span className="master-preview-kicker">TEST MASTER · READ ONLY</span><h2 id="master-preview-title">View test {testRecord.code}</h2></div><button type="button" aria-label="Close test preview" onClick={onClose}><span aria-hidden="true">×</span></button></header>
      <div className="master-preview-content">
        <section aria-label="Test metadata"><h3>Test details</h3><dl className="master-preview-metadata">
          <div><dt>Code</dt><dd>{testRecord.code}</dd></div>
          <div><dt>Test name</dt><dd>{testRecord.name}</dd></div>
          <div><dt>Department</dt><dd>{testRecord.department}</dd></div>
          <div><dt>Sample</dt><dd>{testRecord.sample}</dd></div>
          <div><dt>TAT</dt><dd>{testRecord.tat}</dd></div>
          <div><dt>Price</dt><dd>{testRecord.priceLabel}</dd></div>
        </dl></section>
        {template ? <section aria-label="Saved result template"><h3>Result Entry Template <span>v{testRecord.template.version}</span></h3>
            <dl className="master-preview-metadata">
              <div><dt>Method</dt><dd>{display(templateTest.method)}</dd></div>
              <div><dt>Panel</dt><dd>{display(template.panelName)}</dd></div>
              <div><dt>Specimen container</dt><dd>{display(templateTest.container)}</dd></div>
              <div className="wide"><dt>Specimen instructions</dt><dd>{display(templateTest.instructions)}</dd></div>
            </dl>
            <h4>Analytes &amp; Ranges</h4>
            {analytes.length ? <ul className="master-preview-analytes">{analytes.map((item, index) => <li key={item.id || `${item.name}-${index}`}>
              <strong>{display(item.name)}</strong><span>{display(item.unit)}</span><span>{range(item)}</span><small>{display(item.type)}{item.disabled ? ' · Disabled' : ''}{item.calculationRule || item.formula ? ` · ${item.calculationRule || item.formula}` : ''}</small>
            </li>)}</ul> : <p>No analytes configured.</p>}
            <h4>Panel analytes</h4><p>{panels.map(item => item.name).filter(Boolean).join(', ') || 'None assigned'}</p>
            <h4>Instrument mappings</h4><p>{Array.isArray(template.mappings) && template.mappings.length
              ? template.mappings.map(item => `${display(item.analyzerCode)} → ${analytes.find(analyte => analyte.id === item.analyteId)?.name || 'Unmapped'}`).join('; ')
              : 'None configured'}</p>
            <h4>QC &amp; Verification</h4><dl className="master-preview-metadata">
              <div><dt>QC frequency</dt><dd>{display(template.qc?.frequency)}</dd></div>
              <div><dt>QC status</dt><dd>{display(template.qc?.status)}</dd></div>
              <div className="wide"><dt>Control levels</dt><dd>{Array.isArray(template.qc?.levels) ? template.qc.levels.join(', ') || '—' : '—'}</dd></div>
              <div className="wide"><dt>Delta rule / notes</dt><dd>{display(template.verification?.deltaRule)}</dd></div>
              <div className="wide"><dt>Interpretation notes</dt><dd>{display(template.verification?.interpretationNotes)}</dd></div>
              <div className="wide"><dt>Sign-off instructions</dt><dd>{display(template.verification?.signOffInstructions)}</dd></div>
            </dl>
          </section> : <p className="master-preview-empty">No Result Entry Template has been configured for this test.</p>}
      </div>
      <footer><button type="button" className="button button-secondary" onClick={onClose}>Close</button></footer>
    </section>
  </div>;
}

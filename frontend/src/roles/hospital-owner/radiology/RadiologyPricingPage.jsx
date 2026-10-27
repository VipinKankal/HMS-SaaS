import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { branchService } from '../../../api/branch.api';
import { radiologyPricingApi as api } from '../../../api/radiologyPricing.api';

const field = 'rounded border border-slate-300 bg-white p-2';
const views = [
  'Overview',
  'Pending Initial Pricing',
  'All Imaging Services',
  'Initial Pricing',
  'Bulk Initial Pricing',
  'Single Price Revision',
  'Bulk Price Revision',
  'Package Pricing',
  'Discounts & Taxes',
  'Upcoming Prices',
  'Price History',
  'Import & Export',
  'Pricing Analytics',
];
const money = (value, currency) =>
  value == null ? 'Pricing pending' : `${currency || ''} ${value}`;
export default function RadiologyPricingPage() {
  const client = useQueryClient();
  const [view, setView] = useState('Overview');
  const [branch, setBranch] = useState('');
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('');
  const [modality, setModality] = useState('');
  const [selected, setSelected] = useState({});
  const [overrides, setOverrides] = useState({});
  const [page, setPage] = useState(0);
  const [effective, setEffective] = useState('');
  const [reason, setReason] = useState('');
  const [mode, setMode] = useState('INITIAL');
  const [adjustment, setAdjustment] = useState('EXACT');
  const [commonAmount, setCommonAmount] = useState('');
  const [preview, setPreview] = useState(null);
  const [confirmed, setConfirmed] = useState(false);
  const [historyId, setHistoryId] = useState('');
  const [file, setFile] = useState(null);
  const [downloadError, setDownloadError] = useState(null);
  const [dates, setDates] = useState({ from: '', to: '' });
  const [service, setService] = useState('');
  // shortcut: load up to 100 branches; add branch search for larger hospitals.
  const branches = useQuery({
    queryKey: ['radiology-pricing', 'branches'],
    queryFn: () => branchService.list({ size: 100 }),
  });
  const catalog = useQuery({
    queryKey: ['radiology-pricing', 'catalog', branch, search],
    queryFn: () => api.catalog({ branchId: branch || undefined, search }),
  });
  const history = useQuery({
    queryKey: ['radiology-pricing', 'history', branch, historyId],
    queryFn: () =>
      api.history({ branchId: branch || undefined, procedureId: historyId || undefined }),
    enabled: view === 'Price History',
  });
  const analytics = useQuery({
    queryKey: ['radiology-pricing', 'analytics', branch, service, modality, dates],
    queryFn: () =>
      api.analytics({
        branchId: branch || undefined,
        procedureId: service || undefined,
        modalityId: modality || undefined,
        from: dates.from ? new Date(dates.from).toISOString() : undefined,
        to: dates.to ? new Date(dates.to).toISOString() : undefined,
      }),
    enabled: view === 'Pricing Analytics',
  });
  const validate = useMutation({ mutationFn: api.preview, onSuccess: setPreview });
  const upload = useMutation({ mutationFn: api.validate, onSuccess: setPreview });
  const publish = useMutation({
    mutationFn: () => api.publish(preview.operationId),
    onSuccess: () => {
      setPreview(null);
      setSelected({});
      setOverrides({});
      setConfirmed(false);
      client.invalidateQueries({ queryKey: ['radiology-pricing'] });
    },
  });
  const resetPreview = () => {
    setPreview(null);
    setConfirmed(false);
  };
  const chooseView = (value) => {
    setView(value);
    setPage(0);
    setSelected({});
    setOverrides({});
    resetPreview();
    if (value.includes('Revision')) setMode('REVISION');
    if (value.includes('Initial')) {
      setMode('INITIAL');
      setAdjustment('EXACT');
    }
  };
  const rows = catalog.data || [];
  const categories = [...new Set(rows.map((r) => r.category).filter(Boolean))];
  const modalities = [
    ...new Map(rows.filter((r) => r.modality_id).map((r) => [r.modality_id, r.modality])).entries(),
  ];
  // shortcut: paginate the loaded catalog locally; use server pagination when catalog volume requires it.
  const filtered = rows.filter(
    (r) =>
      (!category || category === r.category) &&
      (!modality || modality === r.modality_id) &&
      (view !== 'Pending Initial Pricing' || r.current_price == null) &&
      (view !== 'Upcoming Prices' || r.scheduled_price != null),
  );
  const error =
    catalog.error ||
    branches.error ||
    validate.error ||
    upload.error ||
    publish.error ||
    history.error ||
    analytics.error ||
    downloadError;
  const edit = (id, value) => {
    setSelected((old) => ({ ...old, [id]: value }));
    resetPreview();
  };
  function submit(event) {
    event.preventDefault();
    resetPreview();
    validate.mutate({
      mode,
      adjustment,
      rows: Object.entries(selected).map(([id, amount]) => ({
        procedureId: id,
        branchId: branch || null,
        amount,
        effectiveFrom: new Date(effective).toISOString(),
        reason,
        overridePrice: mode === 'REVISION' && adjustment !== 'EXACT' ? overrides[id] || null : null,
        baseVersionId: rows.find((r) => r.id === id)?.latest_version_id || null,
      })),
    });
  }
  async function download(type) {
    try {
      setDownloadError(null);
      const blob = await api.download(type, branch);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `radiology-${type.toLowerCase()}.csv`;
      link.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setDownloadError(err);
    }
  }
  const pricingViews = ![
    'Package Pricing',
    'Discounts & Taxes',
    'Price History',
    'Import & Export',
    'Pricing Analytics',
  ].includes(view);
  return (
    <main className="space-y-5">
      <header>
        <p className="text-sm text-slate-500">Service & Pricing Management</p>
        <h1 className="text-2xl font-bold">Radiology & Imaging Pricing</h1>
        <p>
          Publish central prices and branch overrides, with effective dates and immutable history.
        </p>
      </header>
      <nav aria-label="Radiology pricing screens" className="flex flex-wrap gap-2">
        {views.map((v) => (
          <button
            key={v}
            type="button"
            aria-pressed={view === v}
            className={`${field} ${view === v ? 'font-bold ring-2 ring-blue-500' : ''}`}
            onClick={() => chooseView(v)}
          >
            {v}
          </button>
        ))}
      </nav>
      {error && (
        <p role="alert" className="rounded bg-red-50 p-3 text-red-800">
          {error.response?.data?.message || error.message}
        </p>
      )}
      {publish.isSuccess && <p role="status">Imaging prices published successfully.</p>}
      <section className="grid gap-4 rounded-xl border bg-white p-4 sm:grid-cols-2 xl:grid-cols-4">
        <label className="grid gap-1 text-sm font-medium">
          Pricing scope
          <select
            className={field}
            value={branch}
            onChange={(e) => {
              setBranch(e.target.value);
              setOverrides({});
              setSelected({});
              setHistoryId('');
              setPage(0);
              resetPreview();
            }}
          >
            <option value="">Hospital central</option>
            {(branches.data?.items || branches.data?.content || []).map((b) => (
              <option key={b.id} value={b.id}>
                {b.name} — branch override
              </option>
            ))}
          </select>
        </label>
        <label className="grid gap-1 text-sm font-medium">
          Search services
          <input
            className={field}
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setOverrides({});
              setSelected({});
              setPage(0);
              resetPreview();
            }}
          />
        </label>
        <label className="grid gap-1 text-sm font-medium">
          Category
          <select
            className={field}
            value={category}
            onChange={(e) => {
              setCategory(e.target.value);
              setPage(0);
            }}
          >
            <option value="">All categories</option>
            {categories.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </label>
        <label className="grid gap-1 text-sm font-medium">
        Modality
        <select
          className={field}
          value={modality}
          onChange={(e) => {
            setModality(e.target.value);
            setPage(0);
            setSelected({});
            setOverrides({});
            resetPreview();
          }}
        >
          <option value="">All modalities</option>
          {modalities.map(([id, name]) => (
            <option key={id} value={id}>
              {name || 'Unnamed modality'}
            </option>
          ))}
        </select>
        </label>
      </section>
      {view === 'Overview' && (
        <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
          {[
            ['Services', filtered.length],
            ['Pricing pending', filtered.filter((r) => r.current_price == null).length],
            ['Priced', filtered.filter((r) => r.current_price != null).length],
            ['Scheduled', filtered.filter((r) => r.scheduled_price != null).length],
          ].map(([label, count]) => (
            <div className="rounded border bg-white p-4" key={label}>
              {label}
              <strong className="block text-2xl">{count}</strong>
            </div>
          ))}
        </div>
      )}
      {view === 'Pricing Analytics' && analytics.data?.collections?.length > 0 && (
        <div className="flex flex-wrap gap-4">
          {analytics.data.collections.map((r) => (
            <p className="rounded border bg-white p-3" key={`${r.metric}:${r.currency_code}`}>
              {r.metric}: {money(r.amount, r.currency_code)}
            </p>
          ))}
        </div>
      )}
      {pricingViews && (
        <form onSubmit={submit} className="space-y-4">
          {catalog.isLoading ? (
            <p role="status">Loading imaging services…</p>
          ) : (
            <div className="overflow-auto rounded border bg-white">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr>
                    <th>Select</th>
                    <th>Service / code</th>
                    <th>Category</th>
                    <th>Modality</th>
                    <th>Scope</th>
                    <th>Current price</th>
                    <th>Scheduled price</th>
                    <th>Status / effective date</th>
                    <th>Publisher</th>
                    <th>Proposed amount</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filtered.slice(page * 20, page * 20 + 20).map((r) => (
                    <tr className="border-t" key={r.id}>
                      <td className="p-2">
                        <input
                          type="checkbox"
                          aria-label={`Select ${r.name}`}
                          disabled={r.status !== 'ACTIVE'}
                          checked={Object.hasOwn(selected, r.id)}
                          onChange={(e) => {
                            setSelected((old) => {
                              const next = { ...old };
                              if (e.target.checked) next[r.id] = '';
                              else delete next[r.id];
                              return next;
                            });
                            resetPreview();
                          }}
                        />
                      </td>
                      <td>
                        {r.name}
                        <small className="block">{r.code}</small>
                      </td>
                      <td>{r.category || 'Uncategorized'}</td>
                      <td>{r.modality || 'Unconfigured'}</td>
                      <td>{r.applied_branch_id ? 'Branch override' : 'Central fallback'}</td>
                      <td>{money(r.current_price, r.currency_code)}</td>
                      <td>
                        {r.scheduled_price == null
                          ? 'None'
                          : money(r.scheduled_price, r.currency_code)}
                        {r.scheduled_from && (
                          <small className="block">
                            {new Date(r.scheduled_from).toLocaleString()}
                          </small>
                        )}
                      </td>
                      <td>
                        {r.pricing_status}
                        {r.effective_from && (
                          <small className="block">
                            {new Date(r.effective_from).toLocaleString()}
                          </small>
                        )}
                      </td>
                      <td className="max-w-32 break-all">{r.created_by || '—'}</td>
                      <td>
                        <input
                          className={`${field} w-28`}
                          aria-label={`Amount ${r.name}`}
                          type="number"
                          min="0"
                          step="0.0001"
                          required={Object.hasOwn(selected, r.id)}
                          disabled={!Object.hasOwn(selected, r.id)}
                          value={selected[r.id] ?? ''}
                          onChange={(e) => edit(r.id, e.target.value)}
                        />
                      </td>
                      <td>
                        <button
                          type="button"
                          onClick={() => {
                            chooseView('Price History');
                            setHistoryId(r.id);
                          }}
                        >
                          History
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {!filtered.length && <p className="p-4">No imaging services match these filters.</p>}
            </div>
          )}
          <div className="flex gap-3">
            <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>
              Previous
            </button>
            <span>Page {page + 1}</span>
            <button
              type="button"
              disabled={(page + 1) * 20 >= filtered.length}
              onClick={() => setPage(page + 1)}
            >
              Next
            </button>
            <span>{Object.keys(selected).length} selected</span>
          </div>
          <div className="flex flex-wrap gap-3">
            <label>
              Publication type{' '}
              <select
                className={field}
                value={mode}
                onChange={(e) => {
                  setMode(e.target.value);
                  setAdjustment('EXACT');
                  resetPreview();
                }}
              >
                <option value="INITIAL">Initial pricing</option>
                <option value="REVISION">Price revision</option>
              </select>
            </label>
            <label>
              Adjustment{' '}
              <select
                className={field}
                value={adjustment}
                onChange={(e) => {
                  setAdjustment(e.target.value);
                  resetPreview();
                }}
              >
                <option value="EXACT">Exact new amount</option>
                {mode === 'REVISION' && (
                  <>
                    <option value="INCREASE">Fixed increase</option>
                    <option value="DECREASE">Fixed decrease</option>
                    <option value="PERCENT_INCREASE">Percentage increase</option>
                    <option value="PERCENT_DECREASE">Percentage decrease</option>
                  </>
                )}
              </select>
            </label>
            <label>
              Amount for selected rows{' '}
              <input
                className={`${field} w-28`}
                type="number"
                min="0"
                step="0.0001"
                value={commonAmount}
                onChange={(e) => setCommonAmount(e.target.value)}
              />
            </label>
            <button
              type="button"
              onClick={() => {
                setSelected((old) =>
                  Object.fromEntries(Object.keys(old).map((id) => [id, commonAmount])),
                );
                resetPreview();
              }}
            >
              Apply amount
            </button>
          </div>
          <p className="text-sm text-slate-600">
            Revisions use the latest published version in the selected scope, including scheduled
            versions. A new branch override starts with Initial pricing. Amounts round to four
            decimals using half-up rounding.
          </p>
          {mode === 'REVISION' && adjustment !== 'EXACT' && (
            <fieldset className="rounded border p-3">
              <legend>Optional exact row overrides</legend>
              <p>These amounts replace the selected adjustment for the named service.</p>
              {Object.keys(selected).map((id) => (
                <label className="m-2 inline-block" key={id}>
                  {rows.find((r) => r.id === id)?.name}
                  <input
                    className={`${field} ml-2 w-28`}
                    aria-label={`Exact override ${rows.find((r) => r.id === id)?.name}`}
                    type="number"
                    min="0"
                    step="0.0001"
                    value={overrides[id] || ''}
                    onChange={(e) => {
                      setOverrides((old) => ({ ...old, [id]: e.target.value }));
                      resetPreview();
                    }}
                  />
                </label>
              ))}
            </fieldset>
          )}
          <label className="block">
            Effective date (local time){' '}
            <input
              className={field}
              type="datetime-local"
              required
              value={effective}
              onChange={(e) => {
                setEffective(e.target.value);
                resetPreview();
              }}
            />
          </label>
          <label className="block">
            Publication reason{' '}
            <textarea
              className={field}
              required
              maxLength={500}
              value={reason}
              onChange={(e) => {
                setReason(e.target.value);
                resetPreview();
              }}
            />
          </label>
          <button
            className="rounded bg-blue-700 px-4 py-2 text-white"
            disabled={!Object.keys(selected).length || validate.isPending}
          >
            Validate & preview selected prices
          </button>
        </form>
      )}
      {view === 'Package Pricing' && (
        <section className="rounded border bg-white p-4">
          <h2 className="font-bold">Imaging package pricing requires catalog definitions</h2>
          <p>
            No authorized imaging package composition or billed membership is configured. Define
            those policies before publishing package prices. Existing IPD and laboratory packages
            retain their own inclusion rules.
          </p>
        </section>
      )}
      {view === 'Discounts & Taxes' && (
        <section className="rounded border bg-white p-4">
          <h2 className="font-bold">Approved imaging policy required</h2>
          <p>
            Imaging tax classification and discount approval rules are not configured. No rate,
            exemption or restricted-discount authority is assumed. Imaging bills reject nonzero
            discount or tax input until this policy is implemented.
          </p>
        </section>
      )}
      {view === 'Price History' && (
        <section>
          <h2 className="text-lg font-bold">Immutable price history</h2>
          {history.isLoading ? (
            <p>Loading history…</p>
          ) : (
            <div className="overflow-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr>
                    <th>Service</th>
                    <th>Version</th>
                    <th>Old amount</th>
                    <th>New amount</th>
                    <th>Effective</th>
                    <th>State</th>
                    <th>Publisher / audit time</th>
                    <th>Reason</th>
                  </tr>
                </thead>
                <tbody>
                  {history.data?.map((v) => (
                    <tr className="border-t" key={v.id}>
                      <td>{v.name}</td>
                      <td>
                        {v.version_number || 'Legacy'}
                        <small className="block">{v.id}</small>
                      </td>
                      <td>{v.previous_price ?? 'Initial'}</td>
                      <td>{money(v.price, v.currency_code)}</td>
                      <td>{new Date(v.effective_from).toLocaleString()}</td>
                      <td>{v.temporal_status}</td>
                      <td>
                        {v.created_by}
                        <small className="block">{new Date(v.created_at).toLocaleString()}</small>
                      </td>
                      <td>{v.change_reason}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {!history.data?.length && <p>No versions in this scope.</p>}
            </div>
          )}
        </section>
      )}
      {view === 'Import & Export' && (
        <section className="space-y-4">
          <h2 className="text-lg font-bold">CSV / XLSX validation</h2>
          <p>
            Use the eight-column template. Uploads are limited to 2 MB and 500 rows. Formula cells
            are rejected. Effective dates must use ISO timestamps with timezone.
          </p>
          <div className="flex flex-wrap gap-3">
            {['TEMPLATE', 'CURRENT', 'PENDING', 'UPCOMING', 'HISTORY'].map((type) => (
              <button className={field} key={type} onClick={() => download(type)}>
                {type === 'TEMPLATE' ? 'Download template' : `Export ${type.toLowerCase()}`}
              </button>
            ))}
          </div>
          <label>
            Import type{' '}
            <select
              className={field}
              value={mode}
              onChange={(e) => {
                setMode(e.target.value);
                resetPreview();
              }}
            >
              <option value="INITIAL">Initial pricing</option>
              <option value="REVISION">Revision</option>
            </select>
          </label>
          <label className="block">
            Upload CSV or XLSX{' '}
            <input
              type="file"
              accept=".csv,.xlsx"
              onChange={(e) => {
                setFile(e.target.files[0] || null);
                resetPreview();
              }}
            />
          </label>
          <button
            className={field}
            disabled={!file || upload.isPending}
            onClick={() => {
              resetPreview();
              upload.mutate({ file, mode });
            }}
          >
            Validate upload only
          </button>
        </section>
      )}
      {preview && (
        <section aria-label="Pricing preview" className="space-y-3 rounded border bg-white p-4">
          <h2 className="text-lg font-bold">Review prices before publication</h2>
          <div className="overflow-auto">
            <table className="w-full text-left">
              <thead>
                <tr>
                  <th>Row / service</th>
                  <th>Scope</th>
                  <th>Old price</th>
                  <th>New price</th>
                  <th>Difference</th>
                  <th>Effective</th>
                  <th>Reason</th>
                  <th>Validation</th>
                </tr>
              </thead>
              <tbody>
                {preview.rows.map((r, i) => (
                  <tr key={i}>
                    <td>
                      {rows.find((s) => s.id === r.change?.procedureId)?.name ||
                        r.change?.procedureId ||
                        `Row ${i + 1}`}
                    </td>
                    <td>{r.change?.branchId || 'Central'}</td>
                    <td>{r.oldPrice ?? 'Initial'}</td>
                    <td>{money(r.proposedPrice, r.currency)}</td>
                    <td>{r.difference ?? '—'}</td>
                    <td>{r.change?.effectiveFrom}</td>
                    <td>{r.change?.reason}</td>
                    <td>{r.errors.join('; ') || 'Valid'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {preview.valid && (
            <>
              <label className="flex gap-2">
                <input
                  type="checkbox"
                  checked={confirmed}
                  onChange={(e) => setConfirmed(e.target.checked)}
                />
                I confirm all amounts, scopes and effective dates above.
              </label>
              <button
                className="rounded bg-blue-700 px-4 py-2 text-white"
                disabled={!confirmed || publish.isPending}
                onClick={() => publish.mutate()}
              >
                {publish.isPending ? 'Publishing…' : 'Confirm and publish all rows'}
              </button>
            </>
          )}
        </section>
      )}
      {view === 'Pricing Analytics' && (
        <section className="space-y-3">
          <h2 className="text-lg font-bold">Imaging orders and billed amounts</h2>
          <div className="flex flex-wrap gap-3">
            <label>
              Service{' '}
              <select
                className={field}
                value={service}
                onChange={(e) => setService(e.target.value)}
              >
                <option value="">All services</option>
                {rows.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.name}
                  </option>
                ))}
              </select>
            </label>
            {['from', 'to'].map((key) => (
              <label key={key}>
                {key === 'from' ? 'From' : 'To (exclusive)'}{' '}
                <input
                  className={field}
                  type="datetime-local"
                  value={dates[key]}
                  onChange={(e) => setDates((old) => ({ ...old, [key]: e.target.value }))}
                />
              </label>
            ))}
          </div>
          {analytics.isLoading ? (
            <p>Loading analytics…</p>
          ) : (
            <>
              <p>{analytics.data?.collectionAttribution}</p>
              <p>
                Order cohort by order date. Price history supports before/after review; these
                figures do not establish a causal effect of pricing changes.
              </p>
              <div className="overflow-auto">
                <table className="w-full text-left">
                  <thead>
                    <tr>
                      <th>Service</th>
                      <th>Branch</th>
                      <th>Order volume</th>
                      <th>Charged amount</th>
                      <th>Billed amount</th>
                    </tr>
                  </thead>
                  <tbody>
                    {analytics.data?.services?.map((r) => (
                      <tr key={`${r.procedure_id}:${r.branch_id}`}>
                        <td>{r.name}</td>
                        <td>{r.branch_id}</td>
                        <td>{r.order_volume}</td>
                        <td>{r.charged_amount}</td>
                        <td>{r.billed_amount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {!analytics.data?.services?.length && <p>No orders in the selected period.</p>}
              </div>
            </>
          )}
        </section>
      )}
    </main>
  );
}

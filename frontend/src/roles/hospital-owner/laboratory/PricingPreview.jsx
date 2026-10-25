export default function PricingPreview({ preview, publish, pending }) {
  if (!preview) return null;
  return <section className="rounded-xl border bg-white p-4" aria-label="Pricing preview">
    <h2 className="text-lg font-semibold">Review persisted pricing preview</h2>
    <p>Publication creates immutable versions for every selected row in one transaction.</p>
    <div className="overflow-auto"><table className="w-full text-left text-sm"><thead><tr>
      <th>Test</th><th>Scope</th><th>Old effective price</th><th>New effective price</th><th>Difference</th><th>Test price</th><th>Selling price</th><th>Effective from</th><th>Reason</th><th>Validation</th>
    </tr></thead><tbody>{preview.rows.map((row, i) => <tr key={i} className="border-t">
      <td>{row.change?.testId}</td><td>{row.change?.branchId || 'Central hospital'}</td><td>{row.oldPrice ?? 'Initial setup'}</td><td>{row.newPrice ?? '?'}</td><td>{row.difference ?? '?'}</td><td>{row.change?.price}</td><td>{row.change?.sellingPrice ?? 'Uses test price'}</td>
      <td>{row.change?.effectiveFrom}</td><td>{row.change?.reason}</td><td>{row.errors.join('; ') || 'Valid'}</td>
    </tr>)}</tbody></table></div>
    {preview.valid && <button className="mt-4 rounded bg-blue-700 px-4 py-2 text-white" disabled={pending} onClick={publish}>
      {pending ? 'Publishing...' : 'Confirm and publish all rows'}</button>}
  </section>;
}

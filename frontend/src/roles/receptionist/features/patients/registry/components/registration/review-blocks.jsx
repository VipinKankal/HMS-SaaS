'use strict';

import { Pencil } from 'lucide-react';

export function SummaryBlock({ title, onEdit, children }) {
  return (
    <section className="border-b border-line-soft pb-5 last:border-0 last:pb-0">
      <div className="mb-3.5 flex items-center justify-between gap-4">
        <h3 className="text-[13.5px] font-semibold text-ink">{title}</h3>
        {onEdit && (
          <button
            type="button"
            onClick={onEdit}
            aria-label={`Edit ${title}`}
            className="inline-flex cursor-pointer items-center gap-1.5 rounded text-[12.5px] font-semibold text-brand transition-colors hover:text-brand-strong focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand"
          >
            <Pencil size={12} aria-hidden="true" />
            Edit
          </button>
        )}
      </div>
      {children}
    </section>
  );
}
export function ReviewPairs({ items }) {
  return (
    <dl className="grid grid-cols-2 gap-x-8 gap-y-4">
      {items.map(([label, value]) => (
        <div key={label} className="min-w-0">
          <dt className="eyebrow">{label}</dt>
          <dd className="m-0 mt-1 break-words text-[13.5px] leading-relaxed text-ink">
            {value?.trim() ? value : '\u2014'}
          </dd>
        </div>
      ))}
    </dl>
  );
}

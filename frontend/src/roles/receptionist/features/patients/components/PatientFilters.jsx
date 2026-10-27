import { Filter, Search, X } from 'lucide-react'
import { Button } from '../../../components/ui/Button.jsx'

const initialFilters = { search: '', abhaStatus: 'all', documentsStatus: 'all', status: 'all', sort: 'recent' }

export default function PatientFilters({ filters, onChange }) {
  const hasFilters = Object.entries(filters).some(([key, value]) => value !== initialFilters[key])
  const update = (event) => onChange({ ...filters, [event.target.name]: event.target.value })

  return (
    <section aria-label="Filter patients" className="flex flex-col gap-3 rounded-xl border border-border bg-white p-4 lg:flex-row lg:items-end">
      <div className="min-w-0 flex-1">
        <label className="mb-1.5 block text-xs font-semibold text-slate-700" htmlFor="patient-search">Search patient records</label>
        <div className="flex h-10 items-center gap-2 rounded-lg border border-border bg-white px-3 focus-within:border-primary focus-within:ring-2 focus-within:ring-primary/10">
          <Search aria-hidden="true" className="shrink-0 text-muted" size={16} />
          <input
            className="h-full min-w-0 flex-1 border-0 bg-transparent p-0 text-sm outline-none placeholder:text-slate-400 focus:ring-0"
            id="patient-search"
            name="search"
            onChange={update}
            placeholder="Name, MRN, or mobile"
            type="search"
            value={filters.search}
          />
        </div>
      </div>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:w-[580px]">
        <label className="flex flex-col gap-1.5 text-xs font-semibold text-slate-700">
          ABHA status
          <select className="h-10 rounded-lg border border-border bg-white px-3 text-sm font-normal outline-none focus:border-primary focus:ring-2 focus:ring-primary/10" name="abhaStatus" onChange={update} value={filters.abhaStatus}>
            <option value="all">All statuses</option>
            <option value="provided">Number provided</option>
            <option value="follow-up">Follow-up / unverified</option>
            <option value="exception">Exception pending</option>
          </select>
        </label>
        <label className="flex flex-col gap-1.5 text-xs font-semibold text-slate-700">
          Documents
          <select className="h-10 rounded-lg border border-border bg-white px-3 text-sm font-normal outline-none focus:border-primary focus:ring-2 focus:ring-primary/10" name="documentsStatus" onChange={update} value={filters.documentsStatus}>
            <option value="all">All records</option>
            <option value="Pending review">Pending review</option>
            <option value="Not submitted">Not submitted</option>
          </select>
        </label>
        <label className="flex flex-col gap-1.5 text-xs font-semibold text-slate-700">
          Record status
          <select className="h-10 rounded-lg border border-border bg-white px-3 text-sm font-normal outline-none focus:border-primary focus:ring-2 focus:ring-primary/10" name="status" onChange={update} value={filters.status}>
            <option value="all">All records</option>
            <option value="Active">Active</option>
            <option value="Inactive">Inactive</option>
          </select>
        </label>
        <label className="flex flex-col gap-1.5 text-xs font-semibold text-slate-700">
          Sort by
          <select className="h-10 rounded-lg border border-border bg-white px-3 text-sm font-normal outline-none focus:border-primary focus:ring-2 focus:ring-primary/10" name="sort" onChange={update} value={filters.sort}>
            <option value="recent">Recently added</option>
            <option value="name">Patient name</option>
            <option value="mrn">MRN</option>
          </select>
        </label>
      </div>

      <div className="flex items-center gap-2 pb-0.5 text-xs text-muted lg:ml-auto">
        <Filter aria-hidden="true" size={14} />
        {hasFilters ? (
          <Button onClick={() => onChange(initialFilters)} size="sm" variant="ghost">
            <X aria-hidden="true" size={14} />
            Clear
          </Button>
        ) : <span>Filters update instantly</span>}
      </div>
    </section>
  )
}

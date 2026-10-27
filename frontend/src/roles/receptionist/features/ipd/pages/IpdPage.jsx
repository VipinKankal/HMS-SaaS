import { useMemo, useState } from 'react'
import { BedDouble, Search, ArrowUpRight, ShieldAlert, ClipboardCheck } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import toast from 'react-hot-toast'
import { useAdmissions } from '../hooks/useAdmissions.js'
import { formatDate } from '../../../utils/formatters.js'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'

export default function IpdPage() {
  const navigate = useNavigate()
  const admissionsQuery = useAdmissions()
  const admissions = admissionsQuery.data ?? []
  const [search, setSearch] = useState('')
  const [filter, setFilter] = useState('current')
  const visibleAdmissions = useMemo(() => admissions.filter((admission) => {
    const searchMatch = `${admission.id} ${admission.patientName} ${admission.patientId} ${admission.ward} ${admission.bed}`.toLowerCase().includes(search.toLowerCase())
    const statusMatch = filter === 'all' || (filter === 'current' ? admission.status === 'Admitted' : admission.status.toLowerCase().includes('pending'))
    return searchMatch && statusMatch
  }), [admissions, filter, search])

  if (admissionsQuery.isPending) return <LoadingState label="Loading inpatient records" />
  if (admissionsQuery.isError) return <ErrorState message={admissionsQuery.error.message} onRetry={admissionsQuery.refetch} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader title="Inpatient (IPD)" description="Review admission and bed assignment records. Clinical actions remain with authorized teams." />
      <InfoBanner variant="warning" title="Read-only receptionist view">
        Admission, transfer, discharge, and clinical decisions require a connected backend and an authorized clinical role. This page records none of those actions.
      </InfoBanner>

      <section aria-label="Inpatient summary" className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <IpdMetric label="Admissions in view" value={admissions.length} icon={BedDouble} />
        <IpdMetric label="Currently admitted" value={admissions.filter((item) => item.status === 'Admitted').length} icon={ClipboardCheck} />
        <IpdMetric label="Review required" value={admissions.filter((item) => item.status.toLowerCase().includes('pending')).length} icon={ShieldAlert} />
      </section>

      <Card>
        <CardHeader className="flex-row flex-wrap items-center justify-between gap-3">
          <div><CardTitle>Admission board</CardTitle><p className="mt-1 text-sm text-muted">Admission and bed assignment records returned by the configured backend.</p></div>
          <div className="flex flex-wrap gap-2">
            <label className="relative">
              <Search aria-hidden="true" className="absolute left-3 top-1/2 -translate-y-1/2 text-muted" size={16} />
              <span className="sr-only">Search admissions</span>
              <input aria-label="Search admissions" className="h-10 w-56 rounded-lg border border-border bg-white pl-9 pr-3 text-sm outline-none focus:border-primary" onChange={(event) => setSearch(event.target.value)} placeholder="Search admissions…" type="search" value={search} />
            </label>
            <label className="rounded-lg border border-border bg-white px-3 py-2 text-sm text-slate-700">
              <span className="sr-only">Filter admissions</span>
              <select aria-label="Filter admissions" className="border-0 bg-transparent text-sm outline-none" onChange={(event) => setFilter(event.target.value)} value={filter}>
                <option value="current">Current admissions</option><option value="review">Pending review</option><option value="all">All records</option>
              </select>
            </label>
          </div>
        </CardHeader>
        <CardContent className="p-0">
          {visibleAdmissions.length ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[780px] text-left text-sm">
                <caption className="sr-only">Inpatient admissions and room assignments</caption>
                <thead className="bg-slate-50 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">
                  <tr><th className="px-5 py-3">Admission</th><th className="px-5 py-3">Patient</th><th className="px-5 py-3">Ward / bed</th><th className="px-5 py-3">Admitted</th><th className="px-5 py-3">Status</th><th className="px-5 py-3 text-right">Actions</th></tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {visibleAdmissions.map((admission) => (
                    <tr key={admission.id} className="hover:bg-slate-50/70">
                      <td className="px-5 py-3.5 font-mono text-xs font-semibold text-ink">{admission.id}</td>
                      <td className="px-5 py-3.5"><p className="font-semibold text-ink">{admission.patientName}</p><p className="mt-0.5 text-xs text-muted">{admission.patientId}</p></td>
                      <td className="px-5 py-3.5 text-slate-700">{admission.ward} · {admission.bed}</td>
                      <td className="px-5 py-3.5 text-slate-700">{formatDate(admission.admittedAt)}</td>
                      <td className="px-5 py-3.5"><StatusBadge status={admission.status} /></td>
                      <td className="px-5 py-3.5">
                        <div className="flex justify-end gap-2">
                          <Button onClick={() => navigate(`/receptionist/patients/${encodeURIComponent(admission.patientId)}`)} size="sm" variant="secondary">Patient profile <ArrowUpRight aria-hidden="true" size={14} /></Button>
                          <Button onClick={() => toast('Discharge and bed actions require authorized clinical roles. No admission record was changed.')} size="sm" variant="ghost">Request review</Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <div className="p-6"><EmptyState icon={BedDouble} title="No admissions match" description="Change the search or selected status to review other records." /></div>}
        </CardContent>
      </Card>
    </div>
  )
}

function IpdMetric({ label, value, icon: Icon }) {
  return <Card className="p-4"><div className="flex items-center justify-between gap-3"><div><p className="text-xs font-semibold text-muted">{label}</p><p className="mt-1 text-2xl font-bold tracking-tight text-ink">{value}</p></div><span className="inline-flex size-10 items-center justify-center rounded-xl bg-blue-50 text-primary"><Icon aria-hidden="true" size={18} /></span></div></Card>
}

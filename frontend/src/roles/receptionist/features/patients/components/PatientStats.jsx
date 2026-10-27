import { FileText, UserRoundCheck, Users, TriangleAlert } from 'lucide-react'
import StatCard from '../../../components/ui/StatCard.jsx'
import { getPatientStats } from '../utils/patientUtils.js'

export default function PatientStats({ patients }) {
  const stats = getPatientStats(patients)

  return (
    <section aria-label="Patient directory summary" className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
      <StatCard icon={Users} label="Total patients" sublabel="Branch-scoped records" value={stats.total} />
      <StatCard icon={UserRoundCheck} label="Active records" sublabel="Available for desk workflows" value={stats.active} />
      <StatCard icon={TriangleAlert} label="ABHA follow-up" sublabel="Missing, pending, or unverified" tone="warning" value={stats.abhaFollowUp} />
      <StatCard icon={FileText} label="Documents pending" sublabel="Require authorized review" tone="info" value={stats.documentsPending} />
    </section>
  )
}

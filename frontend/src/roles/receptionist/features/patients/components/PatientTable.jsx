import { Eye, ExternalLink } from 'lucide-react'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import Pagination from '../../../components/common/Pagination.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { Card } from '../../../components/ui/Card.jsx'
import { formatDate } from '../../../utils/formatters.js'

export default function PatientTable({ patients, page, onPageChange, onPreview, onOpenProfile, pageSize = 8 }) {
  const pageCount = Math.max(1, Math.ceil(patients.length / pageSize))
  const startIndex = (page - 1) * pageSize
  const pageRows = patients.slice(startIndex, startIndex + pageSize)

  if (patients.length === 0) {
    return (
      <Card>
        <EmptyState
          title="No patient records match"
          description="Try adjusting the search or filters. New registrations will appear in this branch once added."
        />
      </Card>
    )
  }

  return (
    <Card className="overflow-hidden">
      <div className="overflow-x-auto">
        <table className="w-full min-w-[900px] text-left">
          <caption className="sr-only">Patient records for the current branch</caption>
          <thead className="border-b border-border bg-slate-50 text-[11px] font-semibold uppercase tracking-wide text-muted">
            <tr>
              <th className="px-5 py-3.5" scope="col">Patient</th>
              <th className="px-4 py-3.5" scope="col">MRN / UHID</th>
              <th className="px-4 py-3.5" scope="col">Mobile</th>
              <th className="px-4 py-3.5" scope="col">ABHA</th>
              <th className="px-4 py-3.5" scope="col">Documents</th>
              <th className="px-4 py-3.5" scope="col">Registered</th>
              <th className="px-4 py-3.5 text-right" scope="col"><span className="sr-only">Actions</span></th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border">
            {pageRows.map((patient) => (
              <tr className="group hover:bg-slate-50/70" key={patient.id}>
                <td className="px-5 py-4">
                  <button
                    className="text-left text-sm font-semibold text-ink underline-offset-4 hover:text-primary hover:underline"
                    onClick={() => onOpenProfile(patient)}
                    type="button"
                  >
                    {patient.name}
                  </button>
                  <p className="mt-1 text-xs text-muted">{patient.gender} · DOB {formatDate(patient.dob)}</p>
                </td>
                <td className="px-4 py-4 font-mono text-xs text-slate-700">{patient.mrn}</td>
                <td className="px-4 py-4 text-sm text-slate-700">{patient.mobile}</td>
                <td className="px-4 py-4"><StatusBadge status={patient.abhaStatus} /></td>
                <td className="px-4 py-4"><StatusBadge status={patient.documentsStatus} /></td>
                <td className="px-4 py-4 text-sm text-slate-600">{formatDate(patient.createdAt)}</td>
                <td className="px-4 py-4">
                  <div className="flex justify-end gap-1">
                    <Button
                      aria-label={`Quick preview ${patient.name}`}
                      onClick={() => onPreview(patient)}
                      size="icon"
                      variant="ghost"
                    >
                      <Eye aria-hidden="true" size={17} />
                    </Button>
                    <Button
                      aria-label={`Open profile for ${patient.name}`}
                      onClick={() => onOpenProfile(patient)}
                      size="icon"
                      variant="ghost"
                    >
                      <ExternalLink aria-hidden="true" size={16} />
                    </Button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pagination
        onPageChange={onPageChange}
        page={page}
        pageCount={pageCount}
        pageSize={pageSize}
        total={patients.length}
      />
    </Card>
  )
}

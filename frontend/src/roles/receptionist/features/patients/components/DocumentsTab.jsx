import { useState } from 'react'
import { FileText, Plus } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { FormField } from '../../../components/ui/FormField.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { PATIENT_DOCUMENT_TYPES } from '../../../constants/clinic.js'
import { usePatientActions } from '../hooks/usePatients.js'
import { formatDate } from '../../../utils/formatters.js'

const selectClass = 'w-full rounded-lg border border-border bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-primary focus:ring-4 focus:ring-primary/10'

export default function DocumentsTab({ patient }) {
  const [documentType, setDocumentType] = useState('')
  const actions = usePatientActions()
  const documents = patient.documents || []

  async function addDocument(event) {
    event.preventDefault()
    if (!documentType) return
    try {
      await actions.addDocument.mutateAsync({ patientId: patient.id, documentType })
      toast.success('Document metadata saved by the API.')
      setDocumentType('')
    } catch (error) {
      toast.error(error.message || 'Unable to add document metadata.')
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <InfoBanner variant="warning" title="Demo mode stores metadata only">
        This screen does not upload file contents. Production uploads must use approved private storage with server-side authorization, malware checks, and audit logging.
      </InfoBanner>

      <Card>
        <CardHeader>
          <CardTitle>Documents</CardTitle>
          <p className="text-sm text-muted">No identity numbers are displayed here.</p>
        </CardHeader>
        <CardContent>
          {documents.length ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[600px] text-left text-sm">
                <thead className="border-b border-border text-xs uppercase tracking-wide text-muted">
                  <tr><th className="py-3 pr-4 font-semibold">Document type</th><th className="py-3 pr-4 font-semibold">Demo file label</th><th className="py-3 pr-4 font-semibold">Added</th><th className="py-3 font-semibold">Review status</th></tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {documents.map((document) => (
                    <tr key={document.id}>
                      <td className="py-3 pr-4 font-medium text-ink">{document.type}</td>
                      <td className="py-3 pr-4 text-muted">{document.fileName || 'Metadata record'}</td>
                      <td className="py-3 pr-4 text-muted">{formatDate(document.addedAt)}</td>
                      <td className="py-3"><StatusBadge status={document.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState icon={FileText} title="No documents selected" description="Add a document type to record that it was provided. File storage is not connected in this preview." />
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Add document metadata</CardTitle>
          <p className="text-sm text-muted">Selecting a type creates a demo metadata row, not an upload.</p>
        </CardHeader>
        <CardContent>
          <form onSubmit={addDocument} className="flex flex-col gap-4 sm:flex-row sm:items-end">
            <FormField id="document-type" label="Document type" required className="flex-1">
              <select id="document-type" className={selectClass} value={documentType} onChange={(event) => setDocumentType(event.target.value)} required>
                <option value="">Select a document</option>
                {PATIENT_DOCUMENT_TYPES.map((item) => <option key={item} value={item}>{item}</option>)}
              </select>
            </FormField>
            <Button type="submit" disabled={!documentType || actions.addDocument.isPending}>
              <Plus size={16} aria-hidden="true" />
              {actions.addDocument.isPending ? 'Adding…' : 'Add metadata'}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  )
}

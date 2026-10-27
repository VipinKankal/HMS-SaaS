import { useState } from 'react'
import { Link2, Users } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { FormField } from '../../../components/ui/FormField.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { usePatients, usePatientActions } from '../hooks/usePatients.js'
import { getFamilyMembers } from '../services/familyService.js'

const inputClass = 'w-full rounded-lg border border-border bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-primary focus:ring-4 focus:ring-primary/10'
const relationships = ['Parent', 'Child', 'Spouse', 'Sibling', 'Guardian', 'Other']

export default function FamilyTab({ patient }) {
  const { data: patients = [] } = usePatients()
  const actions = usePatientActions()
  const [familyPatientId, setFamilyPatientId] = useState('')
  const [relationship, setRelationship] = useState('')
  const [authorizationConfirmed, setAuthorizationConfirmed] = useState(false)
  const linkedMembers = getFamilyMembers(patient, patients)
  const candidates = patients.filter((item) => item.id !== patient.id)

  async function linkMember(event) {
    event.preventDefault()
    try {
      await actions.linkFamily.mutateAsync({
        patientId: patient.id,
        payload: { familyPatientId, relationship, authorizationConfirmed },
      })
      toast.success('Family relationship saved by the API.')
      setFamilyPatientId('')
      setRelationship('')
      setAuthorizationConfirmed(false)
    } catch (error) {
      toast.error(error.message || 'Unable to link this family member.')
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <InfoBanner variant="info" title="Patient authorization is required">
        Family links can expose sensitive patient relationships. Confirm authorization before submitting; the live service must enforce branch scope and role permissions.
      </InfoBanner>

      <Card>
        <CardHeader>
          <CardTitle>Linked family members</CardTitle>
          <p className="text-sm text-muted">Only records in the current branch are shown.</p>
        </CardHeader>
        <CardContent>
          {linkedMembers.length ? (
            <ul className="divide-y divide-border">
              {linkedMembers.map((member) => (
                <li key={member.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                  <div>
                    <p className="font-semibold text-ink">{member.name}</p>
                    <p className="mt-1 text-sm text-muted">{member.mrn} · {member.familyRelation || 'Family member'}</p>
                  </div>
                  <StatusBadge status={member.status} />
                </li>
              ))}
            </ul>
          ) : (
            <EmptyState icon={Users} title="No family links yet" description="Add a related patient only after confirming their authorization." />
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Link a family member</CardTitle>
          <p className="text-sm text-muted">A mobile number shared by multiple patients is not treated as a duplicate by itself.</p>
        </CardHeader>
        <CardContent>
          <form onSubmit={linkMember} className="flex flex-col gap-4">
            <div className="grid gap-4 md:grid-cols-2">
              <FormField id="family-target" label="Existing patient" required>
                <select id="family-target" className={inputClass} value={familyPatientId} onChange={(event) => setFamilyPatientId(event.target.value)} required>
                  <option value="">Choose a patient</option>
                  {candidates.map((candidate) => <option key={candidate.id} value={candidate.id}>{candidate.name} · {candidate.mrn}</option>)}
                </select>
              </FormField>
              <FormField id="family-relationship" label="Relationship" required>
                <select id="family-relationship" className={inputClass} value={relationship} onChange={(event) => setRelationship(event.target.value)} required>
                  <option value="">Select relationship</option>
                  {relationships.map((item) => <option key={item} value={item}>{item}</option>)}
                </select>
              </FormField>
            </div>
            <label className="flex items-start gap-3 rounded-lg border border-border bg-slate-50 p-3 text-sm text-muted">
              <input type="checkbox" checked={authorizationConfirmed} onChange={(event) => setAuthorizationConfirmed(event.target.checked)} className="mt-0.5 size-4 accent-primary" />
              <span>I confirm the patient has authorized this relationship to be linked.</span>
            </label>
            <div className="flex justify-end">
              <Button type="submit" disabled={actions.linkFamily.isPending || !familyPatientId || !relationship || !authorizationConfirmed}>
                <Link2 size={16} aria-hidden="true" />
                {actions.linkFamily.isPending ? 'Linking…' : 'Link family member'}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>
    </div>
  )
}

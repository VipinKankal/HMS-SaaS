import { CheckCircle2, ShieldCheck, Server, GitBranch, UserRound, Settings2, LockKeyhole } from 'lucide-react'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { Badge } from '../../../components/ui/Badge.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'

function getDataModeConfigurationError() {
  const baseUrl = String(import.meta.env.VITE_API_BASE_URL || '').trim()
  if (!baseUrl) return 'API mode requires VITE_API_BASE_URL to be configured.'
  return ''
}

function SettingRow({ label, value, note, icon: Icon }) {
  return (
    <div className="flex items-start gap-3 border-b border-border py-4 last:border-0 last:pb-0 first:pt-0">
      <span className="inline-flex size-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-600"><Icon aria-hidden="true" size={17} /></span>
      <div className="min-w-0 flex-1">
        <p className="text-sm font-semibold text-ink">{label}</p>
        <p className="mt-1 break-all text-sm text-slate-700">{value}</p>
        {note ? <p className="mt-1 text-xs leading-5 text-muted">{note}</p> : null}
      </div>
    </div>
  )
}

export default function SettingsPage() {
  const apiBaseUrl = String(import.meta.env.VITE_API_BASE_URL ?? '').trim()
  const branchId = String(import.meta.env.VITE_BRANCH_ID ?? 'branch-a').trim()
  const configurationError = getDataModeConfigurationError()

  return (
    <div className="flex flex-col gap-6">
      <PageHeader title="Profile & settings" description="Review the current workspace connection and access boundaries." />

      {configurationError ? <InfoBanner variant="error" title="API configuration required">{configurationError}</InfoBanner> : null}
      <InfoBanner variant="info" title="API mode — live backend">
        The backend authenticates the session, enforces role and branch access, and authorizes every patient, schedule, billing, IPD, and token action.
      </InfoBanner>

      <section className="grid grid-cols-1 gap-5 xl:grid-cols-2">
        <Card>
          <CardHeader><CardTitle>Workspace</CardTitle><p className="mt-1 text-sm text-muted">Runtime configuration only; secrets are not shown here.</p></CardHeader>
          <CardContent>
            <SettingRow label="Data mode" value="API" note="Uses the configured API service; errors never fall back to demo data." icon={CheckCircle2} />
            <SettingRow label="API base URL" value={apiBaseUrl || 'Not configured'} note="Must be provided through VITE_API_BASE_URL in API mode." icon={Server} />
            <SettingRow label="Branch context" value={branchId || 'Not configured'} note="Client branch context is not an authorization control; the backend must verify scope." icon={GitBranch} />
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle>Identity & access</CardTitle><p className="mt-1 text-sm text-muted">No mock sign-in or role elevation is implemented.</p></CardHeader>
          <CardContent>
            <SettingRow label="Current identity" value="Provided by the connected auth layer" note="This prototype does not collect, store, or display session tokens." icon={UserRound} />
            <SettingRow label="Permission enforcement" value="Backend required" note="Patient registration, ABHA exceptions, appointment check-in, payments, IPD actions, and token operations must be authorized server-side." icon={ShieldCheck} />
            <SettingRow label="Session handling" value="In-memory bearer token hook" note="An auth integration may call the API client’s setApiAuthToken function. Tokens are not persisted in localStorage." icon={LockKeyhole} />
          </CardContent>
        </Card>
      </section>

      <Card>
        <CardHeader className="flex-row items-center justify-between gap-3">
          <div><CardTitle>Connection readiness</CardTitle><p className="mt-1 text-sm text-muted">API service contracts are client-side adapters, not a provisioned backend.</p></div>
          <Badge variant={configurationError ? 'warning' : 'success'}>{configurationError ? 'Needs setup' : 'API mode'}</Badge>
        </CardHeader>
        <CardContent className="grid grid-cols-1 gap-3 md:grid-cols-3">
          <ReadinessCard icon={Server} title="API server" description={apiBaseUrl ? 'A base URL is configured. Each service still requires its matching server route.' : 'Configure an API base URL before using live data.'} />
          <ReadinessCard icon={ShieldCheck} title="Authentication" description="Connect a server-verified session and inject its short-lived token in memory." />
          <ReadinessCard icon={Settings2} title="Workflow authorization" description="The server must enforce ABHA approval, branch scope, billing access, check-in, and token issuance." />
        </CardContent>
      </Card>
    </div>
  )
}

function ReadinessCard({ icon: Icon, title, description }) {
  return <div className="rounded-xl border border-border bg-slate-50 p-4"><div className="flex items-center gap-2 text-ink"><Icon aria-hidden="true" size={17} /><h3 className="text-sm font-semibold">{title}</h3></div><p className="mt-2 text-xs leading-5 text-muted">{description}</p></div>
}

import { RefreshCw, ShieldCheck } from 'lucide-react'
import { Button } from '../../../components/ui/Button.jsx'
import InfoBanner from '../../../components/ui/InfoBanner.jsx'

export default function ExceptionApprovalStatus({ result, onRefresh, isRefreshing }) {
  if (!result) return null
  const status = String(result.status || 'Pending authorized review')
  const isApproved = status.toLowerCase() === 'approved'

  return (
    <InfoBanner title={`ABHA exception: ${status}`} variant={isApproved ? 'success' : 'warning'}>
      <div className="flex flex-col gap-3">
        <p>{result.message || 'No patient record is created while the exception is pending.'}</p>
        {result.requestId ? <p className="text-xs">Request reference: {result.requestId}</p> : null}
        {!isApproved ? (
          <Button disabled={isRefreshing} onClick={onRefresh} size="sm" variant="secondary">
            <RefreshCw aria-hidden="true" size={14} />
            {isRefreshing ? 'Checking status…' : 'Refresh approval status'}
          </Button>
        ) : (
          <p className="flex items-center gap-1 text-xs font-medium"><ShieldCheck aria-hidden="true" size={14} />Approval was returned by the configured service.</p>
        )}
      </div>
    </InfoBanner>
  )
}

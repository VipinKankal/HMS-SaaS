import { useState, useEffect, useCallback } from 'react'

import { laboratoryPricingApi } from '../../services/api/services-pricing/laboratoryPricingApi'

export function useLaboratoryPricing(branchId) {
  const [data, setData] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const refresh = useCallback(async () => {
    if (!branchId) return
    setLoading(true); setError(null)
    try { const result = await laboratoryPricingApi.list(branchId); setData(Array.isArray(result) ? result : []) }
    catch (err) { setError(err); } finally { setLoading(false) }
  }, [branchId])
  useEffect(() => { refresh() }, [refresh])
  return {
    data,
    loading,
    error,
    refresh,
    preview: laboratoryPricingApi.preview,
    publish: laboratoryPricingApi.publish,
    history: (record) => laboratoryPricingApi.history(branchId, record),
  }
}

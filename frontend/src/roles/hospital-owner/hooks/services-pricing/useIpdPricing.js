import { useState, useEffect, useCallback } from 'react'

import { ipdPricingApi } from '../../services/api/services-pricing/ipdPricingApi'

export function useIpdPricing(branchId) {
  const [data, setData] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const refresh = useCallback(async () => {
    if (!branchId) return
    setLoading(true); setError(null)
    try { const result = await ipdPricingApi.list(branchId); setData(Array.isArray(result) ? result : []) }
    catch (err) { setError(err); } finally { setLoading(false) }
  }, [branchId])
  useEffect(() => { refresh() }, [refresh])
  return {
    data,
    loading,
    error,
    refresh,
    preview: ipdPricingApi.preview,
    publish: ipdPricingApi.publish,
    history: (record) => ipdPricingApi.history(branchId, record),
  }
}

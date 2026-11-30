import { useState, useEffect, useCallback } from 'react'

import { radiologyPricingApi } from '../../services/api/services-pricing/radiologyPricingApi'

export function useRadiologyPricing(branchId) {
  const [data, setData] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const refresh = useCallback(async () => {
    if (!branchId) return
    setLoading(true); setError(null)
    try { const result = await radiologyPricingApi.list(branchId); setData(Array.isArray(result) ? result : []) }
    catch (err) { setError(err); } finally { setLoading(false) }
  }, [branchId])
  useEffect(() => { refresh() }, [refresh])
  return {
    data,
    loading,
    error,
    refresh,
    preview: radiologyPricingApi.preview,
    publish: radiologyPricingApi.publish,
    history: (record) => radiologyPricingApi.history(branchId, record),
  }
}

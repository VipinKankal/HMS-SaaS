import { useState, useEffect, useCallback } from 'react'

import { doctorFeeApi } from '../../services/api/services-pricing/doctorFeeApi'

export function useDoctorFees(branchId) {
  const [data, setData] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const refresh = useCallback(async () => {
    if (!branchId) return
    setLoading(true); setError(null)
    try { const result = await doctorFeeApi.list(branchId); setData(Array.isArray(result) ? result : []) }
    catch (err) { setError(err); } finally { setLoading(false) }
  }, [branchId])
  useEffect(() => { refresh() }, [refresh])
  return {
    data,
    loading,
    error,
    refresh,
    preview: doctorFeeApi.preview,
    publish: doctorFeeApi.publish,
    history: (record) => doctorFeeApi.history(branchId, record),
  }
}

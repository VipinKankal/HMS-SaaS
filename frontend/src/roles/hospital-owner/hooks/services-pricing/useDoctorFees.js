import { useState, useEffect, useCallback } from 'react'

import { doctorFeeApi } from '../../services/api/services-pricing/doctorFeeApi'

export function useDoctorFees(branchId) {
  const [data, setData] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [drafts, setDrafts] = useState([])
  const [draftsLoading, setDraftsLoading] = useState(false)
  const refresh = useCallback(async () => {
    if (!branchId) return
    setLoading(true); setError(null)
    try { const result = await doctorFeeApi.list(branchId); setData(Array.isArray(result) ? result : []) }
    catch (err) { setError(err); } finally { setLoading(false) }
  }, [branchId])
  const loadDrafts = useCallback(async () => {
    setDraftsLoading(true)
    try {
      const result = await doctorFeeApi.drafts()
      setDrafts(result)
      return result
    } finally {
      setDraftsLoading(false)
    }
  }, [])
  useEffect(() => { refresh() }, [refresh])
  return {
    data,
    loading,
    error,
    drafts,
    draftsLoading,
    refresh,
    loadDrafts,
    getDraft: doctorFeeApi.draft,
    saveDraft: doctorFeeApi.saveDraft,
    updateDraft: doctorFeeApi.updateDraft,
    preview: doctorFeeApi.preview,
    publish: doctorFeeApi.publish,
    deactivate: doctorFeeApi.deactivate,
    history: (record) => doctorFeeApi.history(branchId, record),
  }
}

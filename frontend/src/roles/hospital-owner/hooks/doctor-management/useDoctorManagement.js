import { useState, useEffect } from 'react'

import { doctorManagementApi } from '../../services/api/doctor-management/doctorManagementApi'

export function useDoctorManagement(branchId) {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  useEffect(() => {
    let active = true;
    if (!branchId) {
      setData(null);
      setLoading(false);
      return () => { active = false };
    }
    setLoading(true);
    doctorManagementApi.getOverview(branchId)
      .then(value => { if (active) setData(value) })
      .finally(() => { if (active) setLoading(false) });
    return () => { active = false };
  }, [branchId])
  return { data, loading }
}

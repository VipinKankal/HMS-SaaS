import { useState, useEffect, useCallback } from 'react';

import { wardRoomBedApi } from '../../services/api/services-pricing/wardRoomBedApi';

export function useWardRoomBedPricing(enabled) {
  const [branches, setBranches] = useState([]);
  const [branchId, setBranchId] = useState('');
  const [data, setData] = useState([]);
  const [branchesLoading, setBranchesLoading] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const refreshBranches = useCallback(async () => {
    setBranchesLoading(true);
    setError(null);
    try {
      const result = await wardRoomBedApi.branches();
      setBranches(result);
      setBranchId((current) =>
        result.some((branch) => branch.id === current) ? current : (result[0]?.id ?? '')
      );
      return result;
    } catch (requestError) {
      setError(requestError);
      throw requestError;
    } finally {
      setBranchesLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!enabled) return undefined;

    setError(null);
    refreshBranches().catch(() => undefined);

    return undefined;
  }, [enabled, refreshBranches]);

  const refresh = useCallback(async () => {
    if (!enabled || !branchId) return null;
    setLoading(true);
    setError(null);
    try {
      const result = await wardRoomBedApi.list(branchId);
      setData(result);
      return result;
    } catch (requestError) {
      setError(requestError);
      throw requestError;
    } finally {
      setLoading(false);
    }
  }, [branchId, enabled]);

  useEffect(() => {
    if (!enabled || !branchId) {
      setData([]);
      return undefined;
    }

    let active = true;
    setLoading(true);
    setError(null);
    wardRoomBedApi
      .list(branchId)
      .then((result) => {
        if (active) setData(result);
      })
      .catch((requestError) => {
        if (active) setError(requestError);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [branchId, enabled]);

  return {
    branches,
    branchesLoading,
    refreshBranches,
    branchId,
    setBranchId,
    data,
    loading,
    error,
    refresh,
    history: (record) => wardRoomBedApi.history(branchId, record),
    preview: (batch) => wardRoomBedApi.preview(batch),
    publish: (operationId) => wardRoomBedApi.publish(operationId),
  };
}

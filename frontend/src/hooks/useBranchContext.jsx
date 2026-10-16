import { useState, useCallback } from 'react';
import { selectSessionBranch, getSession } from '../lib/session';

export function useBranchContext() {
  const [selectedBranch, setSelectedBranch] = useState(() => {
    const session = getSession();
    return session.selectedBranch || null;
  });

  const setBranch = useCallback((branch) => {
    setSelectedBranch(branch);
    selectSessionBranch(branch);
  }, []);

  const getCurrentBranch = useCallback(() => {
    const session = getSession();
    return session.selectedBranch || null;
  }, []);

  return {
    selectedBranch,
    setSelectedBranch: setBranch,
    getCurrentBranch,
  };
}
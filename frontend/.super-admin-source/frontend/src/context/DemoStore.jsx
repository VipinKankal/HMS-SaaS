import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { apiClient, unwrapApiResponse } from '../../../../src/lib/axios';
import { organizationService } from '../../../../src/services/organization';
import { branchService } from '../../../../src/services/branch';
import { planService } from '../../../../src/services/plan';
import { subscriptionService } from '../../../../src/services/subscription';
import { userService } from '../../../../src/services/user';
import { getSession } from '../../../../src/lib/session';

const StoreContext = createContext(null);
export const useStore = () => useContext(StoreContext);
const content = (value) => value?.content || value?.items || [];
const statusLabel = (value) => String(value || 'UNKNOWN').replaceAll('_', ' ');
const get = async (path, params) => unwrapApiResponse(await apiClient.get(path, { params }));

function toHospital(organization, branches, subscriptions, plans, users) {
  const related = subscriptions.filter((item) => item.organizationId === organization.id);
  const mappedBranches = branches.filter((item) => item.organizationId === organization.id).map((branch) => {
    const subscription = related.find((item) => item.branchId === branch.id);
    const plan = plans.find((item) => item.id === subscription?.planId);
    return { ...branch, plan: plan?.name || 'No active plan', subscription };
  });
  return {
    ...organization, slug: organization.code, branches: mappedBranches,
    subscription: related.find((item) => !item.branchId),
    flow: related.some((item) => !item.branchId) ? 'FLOW-01' : 'FLOW-02',
    owner: users.find((user) => user.organizationId === organization.id && (user.roles || []).some((role) => role.code === 'HOSPITAL_OWNER')),
  };
}

export function StoreProvider({ children }) {
  const [state, setState] = useState({ hospitals: [], plans: [], subscriptions: [], users: [], audit: [], alerts: [], profile: null, loading: true, error: null });
  const [selectedId, setSelectedId] = useState(null);
  const [toast, setToast] = useState('');
  const refresh = useCallback(async () => {
    setState((current) => ({ ...current, loading: true, error: null }));
    const requests = await Promise.allSettled([
      organizationService.list({ page: 0, size: 200 }), branchService.list({ page: 0, size: 500 }),
      planService.list({ page: 0, size: 200 }), subscriptionService.list({ page: 0, size: 500 }),
      userService.list({ page: 0, size: 500 }), get('/audit-logs', { page: 0, size: 100 }),
      get('/notifications', { page: 0, size: 100 }), get('/me'),
    ]);
    const value = (index, fallback = []) => requests[index].status === 'fulfilled' ? content(requests[index].value) : fallback;
    const organizations = value(0); const branches = value(1); const plans = value(2); const subscriptions = value(3); const users = value(4);
    const rawProfile = requests[7].status === 'fulfilled' ? requests[7].value : getSession()?.auth?.user || null;
    const profile = rawProfile ? { ...rawProfile, name: rawProfile.name || [rawProfile.firstName, rawProfile.lastName].filter(Boolean).join(' ') || rawProfile.email } : null;
    setState({
      hospitals: organizations.map((organization) => toHospital(organization, branches, subscriptions, plans, users)),
      plans, subscriptions, users, audit: value(5), alerts: value(6),
      profile,
      loading: false, error: requests.some((result) => result.status === 'rejected') ? 'Some platform data could not be loaded. Check your access and retry.' : null,
    });
  }, []);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => { if (!selectedId && state.hospitals[0]) setSelectedId(state.hospitals[0].id); }, [selectedId, state.hospitals]);
  const markAlertRead = useCallback(async (id) => { await apiClient.post(`/notifications/${id}/read`); await refresh(); }, [refresh]);
  const selected = state.hospitals.find((hospital) => hospital.id === selectedId) || state.hospitals[0] || null;
  const store = useMemo(() => ({ ...state, selectedId, setSelectedId, selected, toast, setToast, notify: setToast, refresh, markAlertRead, signedIn: true, logout: () => setToast(''), statusLabel, record: () => {} }), [state, selectedId, selected, toast, refresh, markAlertRead]);
  return <StoreContext.Provider value={store}>{children}</StoreContext.Provider>;
}

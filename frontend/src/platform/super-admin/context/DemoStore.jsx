import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { apiClient, unwrapApiResponse } from '../../../lib/axios';
import { organizationService } from '../../../services/organization';
import { branchService } from '../../../services/branch';
import { planService } from '../../../services/plan';
import { subscriptionService } from '../../../services/subscription';
import { getSession } from '../../../lib/session';

const StoreContext = createContext(null);
export const useStore = () => useContext(StoreContext);
const content = (value) => value?.content || value?.items || [];
const total = (value) => Number(value?.totalElements ?? content(value).length);
const statusLabel = (value) => String(value || 'UNKNOWN').replaceAll('_', ' ');
const get = async (path, params) => unwrapApiResponse(await apiClient.get(path, { params }));

function toHospital(organization, branches, subscriptions, plans) {
  const related = subscriptions.filter((item) => item.organizationId === organization.id);
  const currentFirst = (items) => [...items].sort((left, right) => {
    const rank = (item) => ({ ACTIVE: 0, TRIAL: 0, PENDING: 1, PAUSED: 2, EXPIRED: 3, CANCELLED: 4 }[item.status] ?? 5);
    const statusOrder = rank(left) - rank(right);
    if (statusOrder) return statusOrder;
    return new Date(right.updatedAt || right.startAt || 0) - new Date(left.updatedAt || left.startAt || 0);
  })[0];
  const mappedBranches = branches.filter((item) => item.organizationId === organization.id).map((branch) => {
    // FLOW-01 has one organization subscription (branchId null); display it for the main
    // branch instead of incorrectly saying there is no plan.
    const subscription = currentFirst(related.filter((item) => item.branchId === branch.id))
      || currentFirst(related.filter((item) => !item.branchId));
    const plan = plans.find((item) => item.id === subscription?.planId);
    return { ...branch, plan: plan?.name || (subscription ? 'Historical plan unavailable' : 'No subscription'), subscription };
  });
  return {
    ...organization, branches: mappedBranches,
    subscription: related.find((item) => !item.branchId),
    flow: related.some((item) => !item.branchId) ? 'FLOW-01' : 'FLOW-02',
  };
}

export function StoreProvider({ children }) {
  const [state, setState] = useState({ hospitals: [], plans: [], subscriptions: [], users: [], audit: [], alerts: [], totals: {}, availability: {}, profile: null, loading: true, error: null });
  const [selectedId, setSelectedId] = useState(null);
  const [toast, setToast] = useState('');
  const refresh = useCallback(async () => {
    setState((current) => ({ ...current, loading: true, error: null }));
    const requests = await Promise.allSettled([
      organizationService.list({ page: 0, size: 200 }), branchService.list({ page: 0, size: 500 }),
      planService.list({ page: 0, size: 200 }), subscriptionService.list({ page: 0, size: 500 }),
      get('/me'), get('/audit-logs', { page: 0, size: 10 }), get('/notifications', { page: 0, size: 100 }),
    ]);
    const value = (index, fallback = []) => requests[index].status === 'fulfilled' ? content(requests[index].value) : fallback;
    const organizations = value(0); const branches = value(1); const plans = value(2); const subscriptions = value(3);
    const rawProfile = requests[4].status === 'fulfilled' ? requests[4].value : getSession()?.auth?.user || null;
    const profile = rawProfile ? { ...rawProfile, name: rawProfile.name || [rawProfile.firstName, rawProfile.lastName].filter(Boolean).join(' ') || rawProfile.email } : null;
    const optional = (index) => requests[index].status === 'fulfilled';
    setState({
      hospitals: organizations.map((organization) => toHospital(organization, branches, subscriptions, plans)),
      plans, subscriptions, users: [],
      audit: optional(5) ? content(requests[5].value) : [],
      alerts: optional(6) ? content(requests[6].value) : [],
      totals: { hospitals: total(requests[0].value), branches: total(requests[1].value), plans: total(requests[2].value), subscriptions: total(requests[3].value) },
      availability: { audit: optional(5), alerts: optional(6) },
      profile,
      loading: false,
      // Directory data is usable when its four required APIs succeeded. Profile is optional.
      error: requests.slice(0, 4).some((result) => result.status === 'rejected')
        ? 'Hospital directory data could not be loaded. Check access and retry.' : null,
    });
  }, []);
  useEffect(() => { refresh(); }, [refresh]);
  useEffect(() => { if (!selectedId && state.hospitals[0]) setSelectedId(state.hospitals[0].id); }, [selectedId, state.hospitals]);
  const markAlertRead = useCallback(async (id) => { await apiClient.post(`/notifications/${id}/read`); await refresh(); }, [refresh]);
  const selected = state.hospitals.find((hospital) => hospital.id === selectedId) || state.hospitals[0] || null;
  const store = useMemo(() => ({ ...state, selectedId, setSelectedId, selected, toast, setToast, notify: setToast, refresh, markAlertRead, signedIn: true, logout: () => setToast(''), statusLabel, record: () => {} }), [state, selectedId, selected, toast, refresh, markAlertRead]);
  return <StoreContext.Provider value={store}>{children}</StoreContext.Provider>;
}

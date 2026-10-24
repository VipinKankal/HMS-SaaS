import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { apiClient, unwrapApiResponse } from '../../../api/client';
import { organizationService } from '../../../api/organization.api';
import { branchService } from '../../../api/branch.api';
import { planService } from '../../../api/plan.api';
import { subscriptionService } from '../../../api/subscription.api';
import { getSession, subscribeToSession } from '../../../auth/session';

const StoreContext = createContext(null);
export const useStore = () => useContext(StoreContext);
const content = (value) => value?.content || value?.items || [];
const total = (value) => Number(value?.totalElements ?? content(value).length);
const statusLabel = (value) => String(value || 'UNKNOWN').replaceAll('_', ' ');
const get = async (path, params) => unwrapApiResponse(await apiClient.get(path, { params }));
const sessionIdentity = () => {
  const session = getSession();
  const branch = session?.selectedBranch;
  return [session?.auth?.user?.id, session?.auth?.organization?.id, branch?.id || branch || 'ORG'].join(':');
};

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
  const [state, setState] = useState({ hospitals: [], plans: [], subscriptions: [], users: [], audit: [], totals: {}, availability: {}, profile: null, loading: true, error: null });
  const [selectedId, setSelectedIdState] = useState(() => {
    const userId = getSession()?.auth?.user?.id;
    if (!userId) return null;
    try { return window.sessionStorage.getItem(`hms:selected-hospital:${userId}`); } catch { return null; }
  });
  const setSelectedId = useCallback((value) => {
    setSelectedIdState((current) => {
      const next = typeof value === 'function' ? value(current) : value;
      const userId = getSession()?.auth?.user?.id;
      if (userId) {
        try {
          const key = `hms:selected-hospital:${userId}`;
          if (next) window.sessionStorage.setItem(key, next);
          else window.sessionStorage.removeItem(key);
        } catch { /* Selection still works for this session if storage is unavailable. */ }
      }
      return next;
    });
  }, []);
  const [toast, setToast] = useState('');
  const refreshSequence = useRef(0);
  const identity = useRef(sessionIdentity());
  const refresh = useCallback(async () => {
    const sequence = ++refreshSequence.current;
    const requestIdentity = sessionIdentity();
    setState((current) => ({ ...current, loading: true, error: null }));
    const requests = await Promise.allSettled([
      organizationService.list({ page: 0, size: 200 }), branchService.list({ page: 0, size: 500 }),
      planService.list({ page: 0, size: 200 }), subscriptionService.list({ page: 0, size: 500 }),
      get('/me'), get('/audit-logs', { page: 0, size: 10 }),
    ]);
    if (sequence !== refreshSequence.current || requestIdentity !== sessionIdentity()) return;
    const value = (index, fallback = []) => requests[index].status === 'fulfilled' ? content(requests[index].value) : fallback;
    const organizations = value(0); const branches = value(1); const plans = value(2); const subscriptions = value(3);
    const rawProfile = requests[4].status === 'fulfilled' ? requests[4].value : getSession()?.auth?.user || null;
    const profile = rawProfile ? { ...rawProfile, name: rawProfile.name || [rawProfile.firstName, rawProfile.lastName].filter(Boolean).join(' ') || rawProfile.email } : null;
    const optional = (index) => requests[index].status === 'fulfilled';
    setState(() => ({
      hospitals: organizations.map((organization) => toHospital(organization, branches, subscriptions, plans)),
      plans, subscriptions, users: [],
      audit: optional(5) ? content(requests[5].value) : [],
      totals: { hospitals: total(requests[0].value), branches: total(requests[1].value), plans: total(requests[2].value), subscriptions: total(requests[3].value) },
      availability: { audit: optional(5) },
      profile,
      loading: false,
      // Directory data is usable when its four required APIs succeeded. Profile is optional.
      error: requests.slice(0, 4).some((result) => result.status === 'rejected')
        ? 'Hospital directory data could not be loaded. Check access and retry.' : null,
    }));
  }, []);
  useEffect(() => {
    refresh();
    return subscribeToSession(() => {
      const nextIdentity = sessionIdentity();
      if (identity.current === nextIdentity) return;
      identity.current = nextIdentity;
      refreshSequence.current += 1;
      setSelectedId(null);
      setState({ hospitals: [], plans: [], subscriptions: [], users: [], audit: [], totals: {}, availability: {}, profile: null, loading: Boolean(getSession()?.accessToken), error: null });
      if (getSession()?.accessToken) refresh();
    });
  }, [refresh]);
  useEffect(() => {
    if (state.hospitals.length && !state.hospitals.some((hospital) => hospital.id === selectedId)) {
      setSelectedId(state.hospitals[0].id);
    }
  }, [selectedId, setSelectedId, state.hospitals]);
  const selected = state.hospitals.find((hospital) => hospital.id === selectedId) || state.hospitals[0] || null;
  const store = useMemo(() => ({ ...state, selectedId, setSelectedId, selected, toast, setToast, notify: setToast, refresh, signedIn: true, logout: () => setToast(''), statusLabel, record: () => {} }), [state, selectedId, selected, toast, refresh]);
  return <StoreContext.Provider value={store}>{children}</StoreContext.Provider>;
}

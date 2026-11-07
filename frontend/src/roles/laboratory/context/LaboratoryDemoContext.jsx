/* eslint-disable perfectionist/sort-imports */
import { useState, useEffect, useContext, createContext } from 'react';
import { isDemoDataReset, listenForDemoDataReset } from '../../../services/demoDataReset';
import { laboratoryApi } from '../services/laboratoryApiService';

const STORAGE_KEY = 'hms-laboratory-demo-v1';
const emptyDemoState = (value) =>
  Array.isArray(value)
    ? []
    : value && typeof value === 'object'
      ? Object.fromEntries(Object.entries(value).map(([key, entry]) => [key, emptyDemoState(entry)]))
      : value;

const initialState = (() => {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY)) || (isDemoDataReset() ? emptyDemoState({}) : emptyDemoState({}));
  } catch {
    return emptyDemoState({});
  }
})();

const LaboratoryDemoContext = createContext(null);

export function LaboratoryDemoProvider({ children }) {
  const [state, setState] = useState({
    samples: [],
    submissions: [],
    reports: [],
    notifications: [],
    drafts: [],
    orders: [],
    ...initialState,
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const loadOrders = async () => {
    setLoading(true);
    try {
      const response = await laboratoryApi.listOrders({ size: 100 });
      const body = await response.json().catch(() => ({}));
      if (response.ok && body.data) {
        setState((prev) => ({ ...prev, orders: body.data.content || [] }));
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadOrders();
    const unsub = listenForDemoDataReset(() => {
      setState(emptyDemoState({}));
    });
    return () => unsub && unsub();
  }, []);

  const dispatch = async (action) => {
    setError(null);
    try {
      switch (action.type) {
        case 'collect': {
          const response = await laboratoryApi.collectSample(action.sampleId, {});
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Sample collection failed');
          setState((prev) => ({
            ...prev,
            samples: prev.samples.map((s) => (s.id === action.sampleId ? { ...s, status: 'Collected' } : s)),
            notifications: [
              { id: `NTF-${Date.now()}`, type: 'Sample Collected', title: 'Sample collected', message: `Sample ${action.sampleId} has been collected.`, read: false, createdAt: new Date().toISOString() },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: body.data };
        }
        case 'submit': {
          const response = await laboratoryApi.enterResult(action.payload.orderItemId || action.payload.orderId, {
            resultValue: action.payload.resultValue || '',
            status: 'Submitted',
          });
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Result submission failed');
          setState((prev) => ({
            ...prev,
            submissions: [
              { ...action.payload, id: `SUB-${Date.now()}`, status: 'Submitted for Verification', submittedAt: new Date().toISOString() },
              ...prev.submissions,
            ],
            notifications: [
              { id: `NTF-${Date.now()}`, type: 'Result Submitted', title: 'Result submitted', message: `${action.payload.templateName || action.payload.testName} is awaiting verification.`, read: false, createdAt: new Date().toISOString() },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: body.data };
        }
        case 'returnForCorrection': {
          const response = await laboratoryApi.verifyResult(action.submissionId);
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Return for correction failed');
          setState((prev) => ({
            ...prev,
            submissions: prev.submissions.map((s) =>
              s.id === action.submissionId ? { ...s, status: 'Returned for Correction', correctionReason: action.reason, returnedBy: action.verifier, returnedAt: new Date().toISOString() } : s
            ),
          }));
          return { ok: true, result: body.data };
        }
        case 'verify': {
          const response = await laboratoryApi.verifyResult(action.submissionId);
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Verification failed');
          setState((prev) => ({
            ...prev,
            submissions: prev.submissions.map((s) =>
              s.id === action.submissionId ? { ...s, status: 'Verified', verifier: action.verifier, verifiedAt: new Date().toISOString() } : s
            ),
            notifications: [
              { id: `NTF-${Date.now()}`, type: 'Result Verified', title: 'Result verified', message: `${action.payload?.templateName || 'Result'} is verified and awaiting authorized release.`, read: false, createdAt: new Date().toISOString() },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: body.data };
        }
        case 'release': {
          const response = await laboratoryApi.finalizeResult(action.submissionId);
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Release failed');
          setState((prev) => ({
            ...prev,
            submissions: prev.submissions.map((s) =>
              s.id === action.submissionId ? { ...s, status: 'Released', releasedBy: action.releaser, releasedAt: new Date().toISOString() } : s
            ),
            reports: [
              { ...action.payload, reportId: `RPT-${Date.now()}`, status: 'Released', version: 1, releasedAt: new Date().toISOString(), releasedBy: action.releaser },
              ...prev.reports,
            ],
            notifications: [
              { id: `NTF-${Date.now()}`, type: 'Report Released', title: 'Laboratory Report Ready', message: `${action.payload?.templateName || 'Result'} report is now available.`, read: false, createdAt: new Date().toISOString() },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: body.data };
        }
        case 'read': {
          setState((prev) => ({
            ...prev,
            notifications: prev.notifications.map((n) => (n.id === action.id ? { ...n, read: true } : n)),
          }));
          return { ok: true };
        }
        case 'readAll': {
          setState((prev) => ({
            ...prev,
            notifications: prev.notifications.map((n) => ({ ...n, read: true })),
          }));
          return { ok: true };
        }
        case 'reset': {
          setState(emptyDemoState({}));
          return { ok: true };
        }
        default:
          throw new Error('Unknown laboratory action');
      }
    } catch (err) {
      setError(err.message);
      return { ok: false, error: err.message };
    }
  };

  const reset = () => {
    setState(emptyDemoState({}));
  };

  const value = {
    ...state,
    dispatch,
    loading,
    error,
    reset,
    collectCanonicalSample: async (sampleId) => {
      const result = await dispatch({ type: 'collect', sampleId });
      return result;
    },
    submitCanonicalResult: async (payload) => {
      const result = await dispatch({ type: 'submit', payload });
      return result;
    },
  };

  return <LaboratoryDemoContext.Provider value={value}>{children}</LaboratoryDemoContext.Provider>;
}

export function useLaboratoryDemo() {
  const context = useContext(LaboratoryDemoContext);
  if (!context) throw new Error('useLaboratoryDemo must be used inside LaboratoryDemoProvider');
  return context;
}

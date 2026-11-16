import { useState, useEffect, useContext, createContext } from 'react';

import { radiologyApi } from '../services/radiologyApiService';

const emptyDemoState = (value) =>
  Array.isArray(value)
    ? []
    : value && typeof value === 'object'
      ? Object.fromEntries(Object.entries(value).map(([key, entry]) => [key, emptyDemoState(entry)]))
      : value;

const RadiologyDemoContext = createContext(null);

export function RadiologyDemoProvider({ children }) {
  const [state, setState] = useState({
    studies: [],
    images: [],
    reports: [],
    notifications: [],
    ...emptyDemoState({}),
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const loadStudies = async () => {
    setLoading(true);
    try {
      const response = await radiologyApi.listStudies();
      const body = await response.json().catch(() => ({}));
      if (response.ok && body.data) {
        setState((prev) => ({ ...prev, studies: body.data.content || [] }));
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadStudies();
  }, []);

  const dispatch = async (action) => {
    setError(null);
    try {
      switch (action.type) {
        case 'upload': {
          const study = state.studies.find((s) => s.id === action.studyId);
          if (!study) throw new Error('Study not found');
          const formData = new FormData();
          action.files.forEach((f) => formData.append('files', f));
          const response = await radiologyApi.uploadImages(study.id, formData);
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Image upload failed');
          setState((prev) => ({
            ...prev,
            studies: prev.studies.map((s) =>
              s.id === study.id ? { ...s, status: 'QC Pending', attempt: (s.attempt || 0) + 1 } : s
            ),
            notifications: [
              { id: `RN-${Date.now()}`, title: 'Images shared', message: `${study.id} is now available to the ordering doctor.`, type: 'Images shared', read: false, studyId: study.id },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: body.data };
        }
        case 'pass': {
          const response = await radiologyApi.completeStudy(action.studyId);
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'QC pass failed');
          setState((prev) => ({
            ...prev,
            studies: prev.studies.map((s) =>
              s.id === action.studyId ? { ...s, status: 'Images Shared', sharingStatus: 'Shared', qcStatus: 'Passed' } : s
            ),
            notifications: [
              { id: `RN-${Date.now()}`, title: 'Images shared', message: `${action.studyId} is now available to the ordering doctor.`, type: 'Images shared', read: false, studyId: action.studyId },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: body.data };
        }
        case 'fail': {
          const response = await radiologyApi.completeStudy(action.studyId);
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'QC fail failed');
          setState((prev) => ({
            ...prev,
            studies: prev.studies.map((s) =>
              s.id === action.studyId ? { ...s, status: 'Re-upload Required', qcStatus: 'Failed', qcReason: action.reason } : s
            ),
            notifications: [
              { id: `RN-${Date.now()}`, title: 'QC failed', message: `${action.studyId}: ${action.reason}`, type: 'Re-upload required', read: false, studyId: action.studyId },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: body.data };
        }
        case 'draftReport': {
          const study = state.studies.find((s) => s.id === action.studyId);
          if (!study || study.status !== 'Images Shared') throw new Error('Study must be shared first');
          const report = {
            reportId: `RPT-${action.studyId}`,
            studyId: action.studyId,
            patientId: action.patientId,
            findings: action.findings || '',
            impression: action.impression || '',
            status: 'Draft',
            version: 1,
            updatedAt: new Date().toISOString(),
          };
          setState((prev) => ({
            ...prev,
            reports: [...(prev.reports || []).filter((r) => r.reportId !== report.reportId), report],
          }));
          return { ok: true, result: report };
        }
        case 'returnReport': {
          const report = (state.reports || []).find((r) => r.reportId === action.reportId);
          if (!report || report.status !== 'Submitted for Verification' || !action.reason?.trim()) return state;
          setState((prev) => ({
            ...prev,
            reports: prev.reports.map((r) =>
              r.reportId === action.reportId ? { ...r, status: 'Returned for Correction', correctionReason: action.reason.trim(), returnedAt: new Date().toISOString() } : r
            ),
          }));
          return { ok: true, result: report };
        }
        case 'submitReport': {
          const report = (state.reports || []).find((r) => r.reportId === action.reportId);
          if (!report || report.status !== 'Draft') return state;
          setState((prev) => ({
            ...prev,
            reports: prev.reports.map((r) =>
              r.reportId === action.reportId ? { ...r, status: 'Submitted for Verification', submittedAt: new Date().toISOString() } : r
            ),
          }));
          return { ok: true, result: report };
        }
        case 'verifyReport': {
          const report = (state.reports || []).find((r) => r.reportId === action.reportId);
          if (!report || report.status !== 'Submitted for Verification') return state;
          setState((prev) => ({
            ...prev,
            reports: prev.reports.map((r) =>
              r.reportId === action.reportId ? { ...r, status: 'Verified', verifiedBy: action.radiologist || 'Authorized Radiologist', verifiedAt: new Date().toISOString() } : r
            ),
          }));
          return { ok: true, result: report };
        }
        case 'releaseReport': {
          const report = (state.reports || []).find((r) => r.reportId === action.reportId);
          if (!report || report.status !== 'Verified') return state;
          const released = { ...report, status: 'Released', releasedBy: action.releaser || 'Authorized Radiology Releaser', releasedAt: new Date().toISOString() };
          setState((prev) => ({
            ...prev,
            reports: prev.reports.map((r) => (r.reportId === action.reportId ? released : r)),
            notifications: [
              { id: `RN-${Date.now()}`, title: 'Report released', message: `${report.reportId} is available to the ordering doctor.`, type: 'Report Released', read: false, createdAt: new Date().toISOString(), studyId: report.studyId, reportId: report.reportId },
              ...prev.notifications,
            ],
          }));
          return { ok: true, result: released };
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
          throw new Error('Unknown radiology action');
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
    completeCanonicalQC: async (studyId) => {
      const result = await dispatch({ type: 'pass', studyId });
      return result;
    },
    submitCanonicalReport: async (report) => {
      const result = await dispatch({ type: 'submitReport', reportId: report.reportId, findings: report.findings, impression: report.impression });
      return result;
    },
    uploadImages: async (studyId, files) => {
      const result = await dispatch({ type: 'upload', studyId, files });
      return result;
    },
  };

  return <RadiologyDemoContext.Provider value={value}>{children}</RadiologyDemoContext.Provider>;
}

export function useRadiologyDemo() {
  const context = useContext(RadiologyDemoContext);
  if (!context) throw new Error('useRadiologyDemo must be used inside RadiologyDemoProvider');
  return context;
}

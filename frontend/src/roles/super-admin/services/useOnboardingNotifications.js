import { useState, useEffect } from 'react';

import { readOnboardingSession, ONBOARDING_SESSION_EVENT } from './onboardingDemoSession.js';
import { readHospitalOnboarding, hospitalOnboardingStorageKey, listenHospitalOnboardingEvent } from './hospitalOnboardingDemoService.js';

export function scopedOnboardingNotifications(state, context) {
  if (!context || context.authenticated !== true) return [];
  const hospital = state.hospitals.find((item) => item.id === context.hospitalId && item.organizationId === context.organizationId);
  if (!hospital) return [];
  if (context.role === 'HOSPITAL_OWNER' && (hospital.ownerReferenceId !== context.ownerId || hospital.ownerAccount?.status !== 'ACTIVE')) return [];
  if (context.role === 'HOSPITAL_ADMIN') {
    const branch = hospital.registeredBranches?.find((item) => item.branchId === context.branchId);
    // Historical or replacement records are not proof of current access.
    // A revoked/outgoing Admin must never retain the branch notification inbox.
    if (!branch || branch.admin?.id !== context.adminId || branch.admin?.status !== 'ACTIVE') return [];
  }
  const recipientId = context.role === 'HOSPITAL_OWNER' ? context.ownerId : context.adminId;
  return (state.notifications || []).filter((item) =>
    item.recipient === context.role && item.recipientId === recipientId &&
    item.organizationId === context.organizationId && item.hospitalId === context.hospitalId &&
    hospital.registeredBranches?.some((branch) => branch.branchId === item.branchId) &&
    (context.role === 'HOSPITAL_OWNER' || item.branchId === context.branchId)
  );
}

export function useOnboardingNotifications(role) {
  const [, setRevision] = useState(0);
  useEffect(() => {
    const refresh = () => setRevision((value) => value + 1);
    const stop = listenHospitalOnboardingEvent(refresh);
    window.addEventListener(ONBOARDING_SESSION_EVENT, refresh);
    return () => { stop?.(); window.removeEventListener(ONBOARDING_SESSION_EVENT, refresh); };
  }, []);
  const context = readOnboardingSession(role);
  let records = [];
  let error = '';
  try { records = scopedOnboardingNotifications(readHospitalOnboarding(), context).filter((item) => !item.cleared); }
  catch (failure) { error = failure.message; }
  const update = (action, id) => {
    if (!context) throw new Error('An authenticated onboarding demo session is required.');
    if (!['read', 'read-all', 'clear', 'clear-all'].includes(action)) throw new Error('Unsupported notification action.');
    const state = readHospitalOnboarding();
    const allowed = new Set(scopedOnboardingNotifications(state, readOnboardingSession(role)).map((item) => item.id));
    if (id && !allowed.has(id)) throw new Error('Notification access denied.');
    const notifications = (state.notifications || []).map((item) => {
      if (!allowed.has(item.id) || (id && item.id !== id)) return item;
      return action.startsWith('clear') ? { ...item, cleared: true } : { ...item, read: true };
    });
    localStorage.setItem(hospitalOnboardingStorageKey(), JSON.stringify({ ...state, notifications }));
    window.dispatchEvent(new Event('hms-super-admin-hospital-onboarding-change'));
  };
  return { records, context, error, update };
}

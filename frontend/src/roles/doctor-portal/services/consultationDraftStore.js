const DRAFT_PREFIX = 'doctor.consultation-draft.';

function draftKey(appointmentId) {
  return `${DRAFT_PREFIX}${appointmentId}`;
}

export function readConsultationDraft(appointmentId) {
  if (!appointmentId) return null;
  const key = draftKey(appointmentId);
  const stored = sessionStorage.getItem(key);
  if (!stored) return null;

  try {
    const draft = JSON.parse(stored);
    if (!Array.isArray(draft.medicines) || typeof draft.careAdvice !== 'string') {
      sessionStorage.removeItem(key);
      return null;
    }
    return { medicines: draft.medicines, careAdvice: draft.careAdvice };
  } catch {
    sessionStorage.removeItem(key);
    return null;
  }
}

export function writeConsultationDraft(appointmentId, draft) {
  if (!appointmentId) return;
  sessionStorage.setItem(draftKey(appointmentId), JSON.stringify({
    medicines: draft.medicines,
    careAdvice: draft.careAdvice,
  }));
}

export function clearConsultationDraft(appointmentId) {
  if (!appointmentId) return;
  sessionStorage.removeItem(draftKey(appointmentId));
}

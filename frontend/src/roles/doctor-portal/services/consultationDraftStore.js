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
    if (!draft || !Array.isArray(draft.medicines) || typeof draft.careAdvice !== 'string'
        || draft.medicines.some((medicine) => !medicine || typeof medicine !== 'object')
        || (draft.followUp != null && typeof draft.followUp !== 'object')
        || (draft.investigations != null && (!Array.isArray(draft.investigations)
          || draft.investigations.some((item) => !item || typeof item !== 'object')))) return null;
    const restoredDraft = {
      medicines: draft.medicines,
      careAdvice: draft.careAdvice,
      followUp: draft.followUp || { required: false, date: '', time: '' },
      chiefComplaint: typeof draft.chiefComplaint === 'string' ? draft.chiefComplaint : null,
      assessment: typeof draft.assessment === 'string' ? draft.assessment : null,
      clinicalExamination: typeof draft.clinicalExamination === 'string'
        ? draft.clinicalExamination
        : '',
    };
    if (Array.isArray(draft.investigations)) {
      restoredDraft.investigations = draft.investigations;
    }
    return restoredDraft;
  } catch {
    return null;
  }
}

export function writeConsultationDraft(appointmentId, draft) {
  if (!appointmentId) return;
  sessionStorage.setItem(draftKey(appointmentId), JSON.stringify({
    medicines: draft.medicines,
    careAdvice: draft.careAdvice,
    followUp: draft.followUp || { required: false, date: '', time: '' },
    chiefComplaint: draft.chiefComplaint || '',
    assessment: draft.assessment || '',
    clinicalExamination: draft.clinicalExamination,
    investigations: Array.isArray(draft.investigations) ? draft.investigations : [],
  }));
}

export function clearConsultationDraft(appointmentId) {
  if (!appointmentId) return;
  sessionStorage.removeItem(draftKey(appointmentId));
}

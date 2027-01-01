import { it, expect, describe, afterEach } from 'vitest';

import { readConsultationDraft, writeConsultationDraft } from './consultationDraftStore';

describe('consultationDraftStore investigations', () => {
  afterEach(() => sessionStorage.clear());

  it('saves and restores clinical fields and in-house, external, and custom investigations', () => {
    const investigations = [
      {
        tempId: 'in-house-1',
        catalogItemId: 'catalog-1',
        name: 'CBC',
        modality: 'LAB',
        source: 'IN_HOUSE',
        notes: '',
        catalogRequested: true,
      },
      {
        tempId: 'external-1',
        catalogItemId: null,
        name: 'Outside MRI',
        modality: 'RADIOLOGY',
        source: 'EXTERNAL',
        notes: 'Bring prior images',
        catalogRequested: true,
      },
      {
        tempId: 'custom-1',
        catalogItemId: null,
        name: 'Custom panel',
        modality: 'LAB',
        source: 'CUSTOM',
        notes: '',
        catalogRequested: true,
      },
    ];
    const draft = {
      medicines: [],
      followUp: { required: true, date: '2026-12-28', time: '09:30' },
      chiefComplaint: 'Knee pain',
      assessment: 'Soft tissue injury',
      careAdvice: 'Review next week',
      clinicalExamination: '<p>Swelling</p>',
      investigations,
    };

    writeConsultationDraft('appointment-1', draft);

    expect(readConsultationDraft('appointment-1')).toMatchObject({
      chiefComplaint: 'Knee pain',
      assessment: 'Soft tissue injury',
      careAdvice: 'Review next week',
      followUp: { required: true, date: '2026-12-28', time: '09:30' },
      clinicalExamination: '<p>Swelling</p>',
      investigations,
    });
  });

  it('leaves invalid stored drafts untouched for explicit discard instead of clearing on read', () => {
    const key = 'doctor.consultation-draft.appointment-1';
    sessionStorage.setItem(key, '{"medicines":"invalid"}');

    expect(readConsultationDraft('appointment-1')).toBeNull();
    expect(sessionStorage.getItem(key)).toBe('{"medicines":"invalid"}');
  });
});

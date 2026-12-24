import { it, expect, describe, afterEach } from 'vitest';

import { readConsultationDraft, writeConsultationDraft } from './consultationDraftStore';

describe('consultationDraftStore investigations', () => {
  afterEach(() => sessionStorage.clear());

  it('saves and restores in-house, external, and custom investigations', () => {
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
    const draft = { medicines: [], careAdvice: '', investigations };

    writeConsultationDraft('appointment-1', draft);

    expect(readConsultationDraft('appointment-1').investigations).toEqual(investigations);
  });
});

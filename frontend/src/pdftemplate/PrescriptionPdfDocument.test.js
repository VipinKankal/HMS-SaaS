import { it, expect, describe } from 'vitest';

import { buildPages, splitPageAt, normalizeLabTests } from './PrescriptionPdfDocument';
import {
  localizePrescriptionMedicine,
  normalizePrescriptionLanguage,
  localizePrescriptionFollowUp,
} from './prescriptionLocalization';

const makeMedications = (count) =>
  Array.from({ length: count }, (_, index) => ({ name: `Medicine ${index + 1}` }));

const makeLabTests = (count) =>
  Array.from({ length: count }, (_, index) => ({ testName: `Lab test ${index + 1}` }));

const allItems = (pages, property) => pages.flatMap((page) => page[property]);

describe('investigation PDF data', () => {
  it('maps saved investigation objects to PDF labels and source badges', () => {
    expect(normalizeLabTests([{
      name: 'Outside MRI',
      source: 'EXTERNAL',
      notes: 'Bring prior images',
    }])).toEqual([{
      name: 'Outside MRI',
      source: 'EXTERNAL',
      notes: 'Bring prior images',
      testName: 'Outside MRI',
      urgency: '(External)',
    }]);
  });
});

describe('follow-up localization', () => {
  it('localizes structured ISO follow-up dates and labels', () => {
    expect(localizePrescriptionFollowUp({
      followUpDate: '2026-12-30',
      followUpTime: '10:30',
    }, 'mr')).toMatchObject({
      label: 'फेरतपासणी',
      text: '30 डिसेंबर 2026 बुधवार',
    });
    expect(localizePrescriptionFollowUp({
      nextVisitDate: '2026-12-30',
      nextVisitTime: '10:30',
    }, 'hi')).toMatchObject({
      label: 'फ़ॉलो-अप विज़िट',
      text: '30 दिसंबर 2026 बुधवार',
    });
  });

  it('localizes legacy English follow-up labels without losing the date', () => {
    expect(localizePrescriptionFollowUp({
      followUpLabel: 'फेरतपासणी : 30-December-2026 बुधवार',
    }, 'mr')).toMatchObject({
      label: 'फेरतपासणी',
      text: '30 डिसेंबर 2026 बुधवार',
    });
  });

  it('falls back to English for unknown languages', () => {
    expect(localizePrescriptionFollowUp({
      followUpDate: '2026-12-30',
    }, 'fr')).toMatchObject({
      label: 'Follow-up visit',
      text: '30 December 2026 Wednesday',
    });
  });
});

describe('prescription table localization', () => {
  it('localizes structured timing and duration while preserving clinical values', () => {
    const medicine = {
      name: 'Cetirizine',
      composition: 'Cetirizine 10 mg',
      dosage: '0-0-1',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: 40,
    };

    expect(localizePrescriptionMedicine(medicine, 'en')).toMatchObject({
      name: 'Cetirizine',
      composition: 'Cetirizine 10 mg',
      dosage: '0-0-1',
      timingLabel: 'Time',
      timingText: '1 - tablet in the evening, ( after meals )',
      freqDuration: 'Daily for 40 days',
      freqSub: '(per day)',
      qty: 40,
    });
    expect(localizePrescriptionMedicine(medicine, 'mr')).toMatchObject({
      timingLabel: 'वेळ',
      timingText: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
    });
    expect(localizePrescriptionMedicine(medicine, 'hi')).toMatchObject({
      timingLabel: 'समय',
      timingText: '1 - गोली शाम को, ( खाने के बाद )',
      freqDuration: 'रोज़ 40 दिन',
      freqSub: '(प्रतिदिन)',
    });
    expect(localizePrescriptionMedicine({
      dose: '1 capsule',
      frequency: '1-0-0',
      foodTiming: 'BEFORE_BREAKFAST',
    }, 'en').timingText).toBe('1 - capsule in the morning, ( before breakfast )');
  });

  it('defaults missing or unknown languages and preserves unknown structured values', () => {
    expect(normalizePrescriptionLanguage()).toBe('en');
    expect(normalizePrescriptionLanguage('fr')).toBe('en');
    expect(localizePrescriptionMedicine({
      timingMr: 'Take as directed by the physician',
      freqDuration: 'Every other day as directed',
    }, 'fr')).toMatchObject({
      timingLabel: 'Time',
      timingText: 'Take as directed by the physician',
      freqDuration: 'Every other day as directed',
    });
  });
});

describe('PDF pagination', () => {
  it('shows the first page clinical summary when only a clinical note is present', () => {
    const [page] = buildPages({
      medications: [],
      labTests: [],
      clinicalNotes: { examination: '<p>Neck stiffness</p>' },
    });

    expect(page.showClinicalSummary).toBe(true);
  });

  it('moves an overflowing medicine and its suffix without losing or duplicating items', () => {
    const medications = makeMedications(7);
    const labTests = makeLabTests(3);
    const initialPages = buildPages({ medications, labTests });

    const firstSplit = splitPageAt(initialPages, 0, 'medication', 2);
    const threePages = splitPageAt(firstSplit, 1, 'medication', 4);

    expect(threePages).toHaveLength(3);
    expect(allItems(threePages, 'medications')).toEqual(medications);
    expect(allItems(threePages, 'labTests')).toEqual(labTests);
    expect(threePages.map((page) => page.rxStartIndex)).toEqual([0, 2, 4]);
    expect(threePages.map((page) => page.labStartIndex)).toEqual([0, 0, 0]);
  });

  it('removes an empty leading page when the first medicine moves', () => {
    const medications = makeMedications(2);
    const initialPages = buildPages({ medications });

    const pages = splitPageAt(initialPages, 0, 'medication', 0);

    expect(pages).toHaveLength(1);
    expect(pages[0].isFirstPage).toBe(true);
    expect(pages[0].rxStartIndex).toBe(0);
    expect(allItems(pages, 'medications')).toEqual(medications);
  });

  it('splits overflowing lab rows at their global index', () => {
    const medications = makeMedications(2);
    const labTests = makeLabTests(5);
    const initialPages = buildPages({ medications, labTests });

    const pages = splitPageAt(initialPages, 0, 'lab', 2);

    expect(pages).toHaveLength(2);
    expect(pages[0].medications).toEqual(medications);
    expect(allItems(pages, 'labTests')).toEqual(labTests);
    expect(pages.map((page) => page.labStartIndex)).toEqual([0, 2]);
  });

  it('moves a complete lab section without changing lab order', () => {
    const medications = makeMedications(2);
    const labTests = makeLabTests(4);
    const initialPages = buildPages({ medications, labTests });

    const pages = splitPageAt(initialPages, 0, 'lab-section', 0);

    expect(pages).toHaveLength(2);
    expect(pages[0].labTests).toEqual([]);
    expect(pages[1].labStartIndex).toBe(0);
    expect(allItems(pages, 'labTests')).toEqual(labTests);
  });

  it('leaves the page layout unchanged for an invalid item index', () => {
    const pages = buildPages({ medications: makeMedications(2) });

    expect(splitPageAt(pages, 0, 'medication', 2)).toBe(pages);
  });
});

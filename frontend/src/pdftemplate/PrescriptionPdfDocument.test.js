import { it, expect, describe } from 'vitest';

import { buildPages, splitPageAt, normalizeLabTests } from './PrescriptionPdfDocument';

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

describe('PDF pagination', () => {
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

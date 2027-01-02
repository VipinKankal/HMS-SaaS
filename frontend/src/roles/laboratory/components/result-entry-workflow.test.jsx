import '@testing-library/jest-dom/vitest';

import { it, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import { ResultEntryWorkflow } from './result-entry-workflow';
import { mapTemplateToResultAnalytes } from '../services/resultService';

describe('Result Entry template handoff', () => {
  afterEach(cleanup);

  it('maps saved template ranges, text references, and calculation/disabled rules', () => {
    expect(mapTemplateToResultAnalytes({
      analytes: [
        { id: 'a1', name: 'Sodium', code: 'NA', unit: 'mmol/L', low: '135', high: '145', criticalLow: '120' },
        { id: 'a2', name: 'Comment', type: 'Interpretation', referenceRange: 'Negative' },
        { id: 'a3', name: 'eGFR', type: 'Calculated', formula: 'Creatinine based', disabled: true },
      ],
    })).toEqual([
      expect.objectContaining({ key: 'NA', label: 'Sodium', low: 135, high: 145, criticalLow: 120, reference: '135–145' }),
      expect.objectContaining({ key: 'a2', label: 'Comment', resultType: 'Interpretation', reference: 'Negative' }),
      expect.objectContaining({ key: 'a3', calculated: 'eGFR', formula: 'Creatinine based', disabled: true }),
    ]);
  });

  it('shows the saved template in a non-patient preview and prevents result submission', () => {
    render(<ResultEntryWorkflow templateHandoff={{
      test: { code: 'LAB036', name: 'Kidney Profile', department: 'Biochemistry', sample: 'Serum' },
      template: {
        analytes: [{
          id: 'creatinine',
          name: 'Creatinine',
          code: 'CREA',
          unit: 'mg/dL',
          low: '0.6',
          high: '1.2',
          referenceRange: '0.6–1.2',
        }],
      },
    }} />);

    expect(screen.getAllByText('TPL-LAB036')).toHaveLength(2);
    expect(screen.getByRole('status')).toHaveTextContent('Template preview — not a patient order.');
    expect(screen.getByText('Creatinine')).toBeInTheDocument();
    expect(screen.getByLabelText('Creatinine result')).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Save Draft' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Submit for Verify' })).toBeDisabled();
  });
});

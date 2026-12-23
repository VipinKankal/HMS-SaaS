import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, fireEvent } from '@testing-library/react';

import ConsultationWorkspace from './consultation-workspace';

const mocks = vi.hoisted(() => ({
  fetchDoctorConsultation: vi.fn(),
  completeDoctorConsultation: vi.fn(),
  saveDoctorConsultationDraft: vi.fn(),
}));

vi.mock('../services/doctorAppointmentApi', () => mocks);

const template = {
  id: 'template-1',
  name: 'Seasonal care',
  category: 'General Medicine',
  instructions: 'Review next week',
  medicines: [{
    medicineName: 'Cetirizine',
    dose: '1 tablet',
    frequency: '1-0-0',
    durationValue: 3,
    durationUnit: 'DAYS',
    foodTiming: 'AFTER_FOOD',
  }],
};

describe('ConsultationWorkspace care templates', () => {
  beforeEach(() => {
    sessionStorage.clear();
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('previews sidebar templates and applies the default selection', () => {
    render(<ConsultationWorkspace embedded careTemplates={[template]} />);

    fireEvent.click(screen.getByRole('button', { name: 'Preview Seasonal care template' }));

    expect(screen.getByRole('dialog', { name: 'Seasonal care' })).toBeInTheDocument();
    expect(screen.getByRole('checkbox', { name: 'Include Cetirizine' })).toBeChecked();
    expect(within(screen.getByRole('dialog')).getByText('Review next week')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));
    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Applied 1 medicine from Seasonal care');
  });

  it('sorts favorite templates before other templates in the sidebar', () => {
    render(<ConsultationWorkspace embedded careTemplates={[
      { ...template, id: 'routine', name: 'Routine care', favorite: false },
      { ...template, id: 'chronic', name: 'Chronic care', favorite: true },
    ]} />);

    const previewButtons = screen.getAllByRole('button', { name: /Preview .* template/ });
    expect(previewButtons.map((button) => button.getAttribute('aria-label'))).toEqual([
      'Preview Chronic care template',
      'Preview Routine care template',
    ]);
  });

  it('previews templates from Browse all templates before applying', () => {
    render(<ConsultationWorkspace embedded careTemplates={[template]} />);

    fireEvent.click(screen.getAllByRole('button', { name: /Browse all templates/ })[0]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Preview Seasonal care template' })[1]);
    expect(screen.queryByRole('dialog', { name: 'Care templates' })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.queryByRole('dialog', { name: 'Seasonal care' })).not.toBeInTheDocument();
  });

  it('appends only checked medicines from the preview', () => {
    render(
      <ConsultationWorkspace
        embedded
        careTemplates={[{
          ...template,
          medicines: [
            ...template.medicines,
            {
              medicineName: 'Ibuprofen',
              dose: '1 tablet',
              frequency: '0-1-0',
              durationValue: 5,
              durationUnit: 'DAYS',
              foodTiming: 'AFTER_FOOD',
            },
          ],
        }]}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Preview Seasonal care template' }));
    fireEvent.click(screen.getByRole('checkbox', { name: 'Include Cetirizine' }));
    expect(screen.getByRole('checkbox', { name: 'Select all medicines' })).not.toBeChecked();
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(screen.queryByText('Cetirizine')).not.toBeInTheDocument();
    expect(screen.getByText('Ibuprofen')).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Applied 1 medicine from Seasonal care');
  });

  it('preserves existing prescriptions and notes while skipping exact duplicates', async () => {
    sessionStorage.setItem('doctor.consultation-draft.appointment-1', JSON.stringify({
      medicines: [{
        id: 'existing-medicine',
        name: 'Cetirizine',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: '3',
        unit: 'Days',
        foodTiming: 'After food',
      }],
      careAdvice: 'Existing advice',
    }));
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1' },
      consultation: { id: 'consultation-1', status: 'DRAFT', plan: 'Server advice' },
    });
    render(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        appointment={{ id: 'appointment-1' }}
        patient={{ name: 'Test Patient' }}
        careTemplates={[{
          ...template,
          instructions: 'Template instructions',
          medicines: [
            ...template.medicines,
            {
              medicineName: 'Ibuprofen',
              dose: '1 tablet',
              frequency: '0-1-0',
              durationValue: 5,
              durationUnit: 'DAYS',
              foodTiming: 'AFTER_FOOD',
            },
          ],
        }]}
      />,
    );

    await screen.findByText('Consultation draft');
    fireEvent.click(screen.getByRole('button', { name: 'Preview Seasonal care template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(await screen.findByText(
      'Applied 1 medicine from Seasonal care; skipped 1 duplicate.',
    )).toBeInTheDocument();
    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.getByText('Ibuprofen')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Advice & follow-up/ }));
    expect(screen.getByLabelText('Care advice')).toHaveValue(
      'Existing advice\n\nTemplate instructions',
    );
  });

  it('applies advice-only templates through the preview modal', () => {
    render(
      <ConsultationWorkspace
        embedded
        patient={{ name: 'Test Patient' }}
        careTemplates={[{
          id: 'advice-only',
          name: 'Advice only',
          category: 'General Medicine',
          instructions: 'Rest and hydrate',
          medicines: [],
        }]}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Preview Advice only template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(screen.getByText(
      'Instructions applied from Advice only; this template has no medicines.',
    )).toBeInTheDocument();
    expect(screen.getByLabelText('Care advice')).toHaveValue('Rest and hydrate');
  });
});

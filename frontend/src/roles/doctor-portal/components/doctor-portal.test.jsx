import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { Route, Routes, useLocation, useNavigate, MemoryRouter } from 'react-router-dom';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import DoctorPortal from './doctor-portal';

const mocks = vi.hoisted(() => ({
  fetchDoctorAppointments: vi.fn(),
  fetchDoctorConsultation: vi.fn(),
  startDoctorConsultation: vi.fn(),
  fetchDoctorCareTemplates: vi.fn(),
  createDoctorCareTemplate: vi.fn(),
  updateDoctorCareTemplate: vi.fn(),
  updateDoctorCareTemplateFavorite: vi.fn(),
  deleteDoctorCareTemplate: vi.fn(),
}));

vi.mock('../../../services/sessionManager', () => ({
  getSessionManager: () => ({ getAuth: () => ({ accessToken: 'doctor-token' }) }),
}));
vi.mock('../services/doctorAppointmentApi', () => mocks);
vi.mock('../services/doctorCareTemplateApi', () => mocks);
vi.mock('./patient-profile', () => ({ default: () => null }));
vi.mock('./consultation-workspace', () => ({
  default: ({ appointmentId }) => <div>Consultation appointment: {appointmentId}</div>,
}));

function CurrentPath() {
  const { pathname, search } = useLocation();
  const navigate = useNavigate();
  return (
    <>
      <output aria-label="Current path">{pathname}{search}</output>
      <button onClick={() => navigate(-1)}>Back</button>
      <button onClick={() => navigate(1)}>Forward</button>
    </>
  );
}

function renderPortal(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/doctor/*" element={<DoctorPortal />} />
      </Routes>
      <CurrentPath />
    </MemoryRouter>,
  );
}

describe('DoctorPortal route state', () => {
  beforeEach(() => {
    sessionStorage.clear();
    mocks.fetchDoctorCareTemplates.mockResolvedValue([]);
    mocks.fetchDoctorAppointments.mockResolvedValue([{
      id: 'appointment-1',
      appointmentId: 'appointment-1',
      patientId: 'patient-1',
      patientMrn: 'MRN-1',
      patientName: 'Test Patient',
      type: 'New consultation',
      status: 'Waiting',
      reason: 'Checkup',
    }]);
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1', status: 'IN_CONSULTATION' },
      consultation: { id: 'consultation-1', status: 'DRAFT', plan: 'Existing plan' },
    });
    mocks.startDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1', status: 'IN_CONSULTATION' },
      consultation: { id: 'consultation-1', status: 'DRAFT' },
    });
  });

  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('restores a consultation section and appointment ID from a direct URL', async () => {
    renderPortal('/doctor/consultations?appointmentId=appointment-1');

    expect(await screen.findByText('Consultation appointment: appointment-1')).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent(
      '/doctor/consultations?appointmentId=appointment-1',
    );
  });

  it('updates the URL when navigating to another doctor workspace section', async () => {
    renderPortal('/doctor/consultations?appointmentId=appointment-1');
    await screen.findByText('Consultation appointment: appointment-1');

    fireEvent.click(screen.getByRole('button', { name: /^Appointments/ }));

    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/appointments');
    });
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent(
        '/doctor/consultations?appointmentId=appointment-1',
      );
    });
    fireEvent.click(screen.getByRole('button', { name: 'Forward' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/appointments');
    });
  });

  it('does not show Browser Recovery in doctor navigation', () => {
    renderPortal('/doctor/dashboard');

    expect(screen.queryByRole('link', { name: 'Browser Recovery' })).toBeNull();
  });

  it('shows only the category in the care-template card badge', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'Seasonal',
      description: 'Review next week',
      favorite: false,
    }]);
    renderPortal('/doctor/templates');

    const card = (await screen.findByRole('heading', { name: 'Seasonal care' })).closest('article');
    expect(within(card).getByText('Seasonal', { exact: true })).toBeInTheDocument();
    expect(within(card).queryByText(/v\d+\.\d+/)).not.toBeInTheDocument();
  });

  it('searches template details and paginates filtered and favorite results', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue(Array.from({ length: 14 }, (_, index) => ({
      id: `template-${index + 1}`,
      name: `Template ${index + 1}`,
      category: 'General Medicine',
      customCategoryLabel: index === 13 ? 'Custom winter' : '',
      description: index === 13 ? 'Review in one week' : 'Routine care',
      favorite: index % 2 === 0,
      medicines: [{ medicineName: `Medicine ${index + 1}` }],
    })));
    renderPortal('/doctor/templates');

    expect(await screen.findByText('Showing 1–9 of 14 templates · Page 1 of 2'))
      .toBeInTheDocument();
    expect(screen.getAllByRole('article')).toHaveLength(9);
    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    expect(screen.getAllByRole('article')).toHaveLength(5);

    const searchInput = screen.getByRole('textbox', { name: 'Search templates' });
    fireEvent.change(searchInput, { target: { value: 'Medicine 14' } });
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    expect(screen.getByText('Showing 1–1 of 1 templates · Page 1 of 1')).toBeInTheDocument();
    fireEvent.change(searchInput, { target: { value: 'no matching template' } });
    await screen.findByRole('button', { name: 'Clear search' });
    fireEvent.change(searchInput, { target: { value: 'Custom winter' } });
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    fireEvent.change(searchInput, { target: { value: 'no matching template' } });
    await screen.findByRole('button', { name: 'Clear search' });
    fireEvent.change(searchInput, { target: { value: 'Review in one week' } });
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    fireEvent.change(searchInput, { target: { value: 'no matching template' } });
    fireEvent.click(await screen.findByRole('button', { name: 'Clear search' }));
    expect(await screen.findByText('Showing 1–9 of 14 templates · Page 1 of 2'))
      .toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));
    fireEvent.mouseDown(screen.getByRole('combobox', { name: 'Templates per page' }));
    fireEvent.click(await screen.findByRole('option', { name: '12' }));
    expect(screen.getByText('Showing 1–12 of 14 templates · Page 1 of 2')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Favorites' }));
    expect(screen.getByText('Showing 1–7 of 7 templates · Page 1 of 1')).toBeInTheDocument();
  });

  it('only shows and validates custom category when Other / Custom is selected', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));

    expect(screen.queryByLabelText('Custom category')).not.toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    expect(screen.getByLabelText('Custom category')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Template name'), { target: { value: 'Seasonal care' } });
    fireEvent.change(screen.getByLabelText('Instructions'), { target: { value: 'Review in one week' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));

    expect(await screen.findByText('Custom category name is required')).toBeInTheDocument();
    expect(mocks.createDoctorCareTemplate).not.toHaveBeenCalled();
  });

  it('trims and submits custom category name, and clears it when category changes', async () => {
    mocks.createDoctorCareTemplate.mockResolvedValue({
      id: 'template-1',
      name: 'Seasonal care',
      category: 'Seasonal',
      description: 'Review in one week',
      favorite: false,
    });
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    fireEvent.change(screen.getByLabelText('Custom category'), { target: { value: '  Seasonal  ' } });
    fireEvent.change(screen.getByLabelText('Template name'), { target: { value: 'Seasonal care' } });
    fireEvent.change(screen.getByLabelText('Instructions'), { target: { value: 'Review in one week' } });
    fireEvent.change(screen.getByLabelText('Medicine name'), { target: { value: ' Cetirizine ' } });
    fireEvent.change(screen.getByLabelText('Dose'), { target: { value: ' 1 tablet ' } });
    fireEvent.change(screen.getByLabelText('Frequency'), { target: { value: ' 1-0-0 ' } });
    fireEvent.click(screen.getByRole('button', { name: /Add medicine to template/ }));
    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.getByText('Medicines (1)')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'GENERAL_MEDICINE' } });
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    expect(screen.getByLabelText('Custom category')).toHaveValue('');
    fireEvent.change(screen.getByLabelText('Custom category'), { target: { value: '  Seasonal  ' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));

    await waitFor(() => {
      expect(mocks.createDoctorCareTemplate).toHaveBeenCalledWith({
        templateName: 'Seasonal care',
        category: 'OTHER',
        customCategoryName: 'Seasonal',
        instructions: 'Review in one week',
        medicines: [{
          id: expect.any(String),
          medicineName: 'Cetirizine',
          dose: '1 tablet',
          frequency: '1-0-0',
          durationValue: '',
          durationUnit: '',
          foodTiming: '',
          sortOrder: 0,
        }],
      });
    });
  });

  it('resets custom category when the modal is closed and reopened', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    fireEvent.change(screen.getByLabelText('Custom category'), { target: { value: 'Seasonal' } });
    fireEvent.click(screen.getByRole('button', { name: 'Close template form' }));
    fireEvent.click(screen.getByRole('button', { name: 'Create template' }));
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });

    expect(screen.getByLabelText('Custom category')).toHaveValue('');
  });

  it('rejects blank medicine rows and non-positive durations', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));

    fireEvent.click(screen.getByRole('button', { name: /Add medicine to template/ }));
    expect(await screen.findByText('Medicine name is required.')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Medicine name'), { target: { value: 'Cetirizine' } });
    fireEvent.change(screen.getByLabelText('Duration'), { target: { value: '0' } });
    fireEvent.click(screen.getByRole('button', { name: /Add medicine to template/ }));
    expect(screen.getByText('Duration must be a positive whole number.')).toBeInTheDocument();
  });

  it('updates and highlights dose, frequency, and duration presets', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));

    fireEvent.click(screen.getByRole('button', { name: '2 tablets' }));
    fireEvent.click(screen.getByRole('button', { name: '1-1-0' }));
    fireEvent.click(screen.getByRole('button', { name: '3M' }));

    expect(screen.getByLabelText('Dose')).toHaveValue('2 tablets');
    expect(screen.getByRole('button', { name: '2 tablets' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText('Frequency')).toHaveValue('1-1-0');
    expect(screen.getByRole('button', { name: '1-1-0' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText('Duration')).toHaveValue(3);
    expect(screen.getByLabelText('Unit')).toHaveValue('MONTHS');
    expect(screen.getByRole('button', { name: '3M' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('keeps template application in the Consultation care-template preview flow', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'General Medicine',
      description: 'Review next week',
      medicines: [{ medicineName: 'Cetirizine' }],
    }]);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');
    expect(screen.queryByRole('button', { name: 'Apply to draft' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'View details' }).querySelector('svg'))
      .toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Edit Seasonal care' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Delete Seasonal care' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'View details' }));
    expect(screen.queryByRole('button', { name: 'Apply to draft' })).not.toBeInTheDocument();
  });

  it('sorts favorites first and optimistically persists a favorite toggle', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([
      { id: 'routine', name: 'Routine care', category: 'General Medicine', favorite: false },
      { id: 'chronic', name: 'Chronic care', category: 'Chronic Care', favorite: true },
    ]);
    let resolveFavoriteUpdate;
    mocks.updateDoctorCareTemplateFavorite.mockImplementation(() =>
      new Promise((resolve) => { resolveFavoriteUpdate = resolve }),
    );
    renderPortal('/doctor/templates');
    await screen.findByText('Routine care');

    const getCardNames = () => screen.getAllByRole('heading', { level: 2 })
      .map((heading) => heading.textContent);
    expect(getCardNames().slice(0, 2)).toEqual(['Chronic care', 'Routine care']);

    fireEvent.click(screen.getByRole('button', { name: 'Add Routine care favorite' }));
    expect(screen.getByRole('button', { name: 'Remove Routine care favorite' }))
      .toHaveAttribute('aria-pressed', 'true');
    expect(getCardNames().slice(0, 2)).toEqual(['Routine care', 'Chronic care']);
    expect(mocks.updateDoctorCareTemplateFavorite).toHaveBeenCalledWith('routine', true);

    resolveFavoriteUpdate();
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Remove Routine care favorite' }))
        .not.toBeDisabled();
    });
  });

  it('reverts a failed favorite update and notifies the doctor', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([
      { id: 'routine', name: 'Routine care', category: 'General Medicine', favorite: false },
    ]);
    mocks.updateDoctorCareTemplateFavorite.mockRejectedValue(new Error('Favorite update failed'));
    renderPortal('/doctor/templates');
    await screen.findByText('Routine care');

    fireEvent.click(screen.getByRole('button', { name: 'Add Routine care favorite' }));
    await screen.findByText('Favorite update failed');

    expect(screen.getByRole('button', { name: 'Add Routine care favorite' }))
      .toHaveAttribute('aria-pressed', 'false');
  });

  it('opens the edit modal directly from a template card', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'General Medicine',
      description: 'Review next week',
      medicines: [],
    }]);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');

    fireEvent.click(screen.getByRole('button', { name: 'Edit Seasonal care' }));

    expect(screen.getByRole('dialog', { name: 'Edit care template' })).toBeInTheDocument();
    expect(screen.getByLabelText('Template name')).toHaveValue('Seasonal care');
  });

  it('confirms template deletion and removes the card after success', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'General Medicine',
      description: 'Review next week',
      medicines: [],
    }]);
    mocks.deleteDoctorCareTemplate.mockResolvedValue(undefined);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');

    fireEvent.click(screen.getByRole('button', { name: 'Delete Seasonal care' }));

    const confirmation = screen.getByRole('alertdialog', { name: 'Delete care template?' });
    expect(within(confirmation).getByText(
      'Delete "Seasonal care"? This cannot be undone.',
    )).toBeInTheDocument();
    fireEvent.click(within(confirmation).getByRole('button', { name: 'Cancel' }));
    expect(mocks.deleteDoctorCareTemplate).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Delete Seasonal care' }));
    fireEvent.click(screen.getByRole('button', { name: 'Delete', exact: true }));

    await waitFor(() => {
      expect(mocks.deleteDoctorCareTemplate).toHaveBeenCalledWith('template-1');
      expect(screen.queryByRole('heading', { name: 'Seasonal care', exact: true }))
        .not.toBeInTheDocument();
    });
    expect(screen.getByText('Care template deleted')).toBeInTheDocument();
  });

  it('shows full template details and opens the edit modal prefilled', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'Seasonal',
      categoryCode: 'OTHER',
      customCategoryName: 'Seasonal',
      description: 'Review next week',
      instructions: 'Review next week',
      medicines: [{
        id: 'medicine-1',
        medicineName: 'Cetirizine',
        dose: '1 tablet',
        frequency: '1-0-0',
        durationValue: 3,
        durationUnit: 'DAYS',
        foodTiming: 'After food',
        sortOrder: 0,
      }],
    }]);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');
    fireEvent.click(screen.getByRole('button', { name: 'View details' }));

    const details = screen.getByRole('dialog', { name: 'Seasonal care' });
    expect(details).toHaveTextContent('DOCTOR-PRIVATE');
    expect(details).toHaveTextContent('Review next week');
    expect(details).toHaveTextContent('3 Days');
    expect(details).toHaveTextContent('After food');
    expect(screen.queryByRole('button', { name: 'Apply to draft' })).not.toBeInTheDocument();
    expect(within(details).getByRole('button', { name: 'Delete template' })).toBeInTheDocument();
    fireEvent.click(within(details).getByRole('button', { name: 'Edit' }));

    expect(screen.getByRole('dialog', { name: 'Edit care template' })).toBeInTheDocument();
    expect(screen.getByLabelText('Template name')).toHaveValue('Seasonal care');
    expect(screen.getByLabelText('Custom category')).toHaveValue('Seasonal');
    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
  });
});

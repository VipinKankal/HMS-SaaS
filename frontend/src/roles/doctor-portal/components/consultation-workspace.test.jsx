import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { act, render, screen, within, cleanup, fireEvent } from '@testing-library/react';

import ConsultationWorkspace from './consultation-workspace';

const mocks = vi.hoisted(() => ({
  fetchDoctorConsultation: vi.fn(),
  completeDoctorConsultation: vi.fn(),
  searchDoctorInvestigations: vi.fn(),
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
const editableWorkspace = {
  appointment: { id: 'appointment-1' },
  consultation: { id: 'consultation-1', status: 'DRAFT' },
};

function renderEditableWorkspace(props = {}) {
  mocks.fetchDoctorConsultation.mockResolvedValue(editableWorkspace);
  return render(
    <ConsultationWorkspace
      embedded
      appointmentId="appointment-1"
      appointment={{ id: 'appointment-1' }}
      {...props}
    />,
  );
}

describe('ConsultationWorkspace care templates', () => {
  beforeEach(() => {
    sessionStorage.clear();
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  it('does not repeat identical hospital and branch names in the footer', async () => {
    renderEditableWorkspace({
      doctorProfile: {
        hospitalName: 'Gajanan Hospital',
        branchName: 'Gajanan Hospital',
      },
    });

    await screen.findByText('Consultation draft');

    const footer = screen.getByRole('contentinfo');
    expect(footer).toHaveTextContent('Gajanan Hospital');
    expect(footer).not.toHaveTextContent('Gajanan Hospital · Gajanan Hospital');
  });

  it('hides the diagnosis field and add clinical note action', async () => {
    renderEditableWorkspace();
    await screen.findByText('Consultation draft');

    expect(screen.getByRole('region', { name: 'Current patient' }))
      .toHaveTextContent('Not checked in');
    expect(screen.getByRole('textbox', { name: 'Chief complaint' })).toHaveValue('');
    expect(screen.getByLabelText('Clinical note')).toBeInTheDocument();
    expect(screen.getByRole('textbox', { name: 'Clinical note' }))
      .toHaveAttribute('contenteditable', 'true');
    expect(screen.getByRole('textbox', { name: 'Clinical note' }))
      .not.toHaveTextContent(/./);
    expect(screen.queryByLabelText('Diagnosis / clinical impression')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Add clinical note' })).not.toBeInTheDocument();
  });

  it('adds a consultation medicine with its prescribed quantity', async () => {
    renderEditableWorkspace();
    await screen.findByText('Consultation draft');
    fireEvent.click(screen.getByRole('button', { name: '2 Medicines' }));
    fireEvent.change(screen.getByLabelText('Medicine name'), { target: { value: 'Cetirizine' } });
    fireEvent.change(screen.getByLabelText('Dose'), { target: { value: '1 tablet' } });
    fireEvent.change(screen.getByLabelText('Frequency'), { target: { value: '1-0-0' } });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Duration' }), { target: { value: '5' } });
    fireEvent.change(screen.getByLabelText('Qty'), { target: { value: '10' } });
    fireEvent.change(screen.getByLabelText('Food timing'), { target: { value: 'After food' } });
    fireEvent.click(screen.getByRole('button', { name: 'Add medicine' }));

    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.getByText(/Qty 10/)).toBeInTheDocument();
  });

  it('hydrates a direct consultation route from its appointment and does not show demo patient or clinical values', async () => {
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: {
        id: 'appointment-1',
        checkedInAt: '2026-10-20T10:00:00Z',
        autoCheckedIn: true,
        patientId: 'patient-1',
        patientMrn: 'MRN-001',
        patientName: 'Patient One',
        patientAge: 42,
        patientGender: 'Female',
        departmentName: 'Cardiology',
        doctorDisplayName: 'Dr. Doctor One',
        consultationType: 'NEW',
      },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        chiefComplaint: 'Chest discomfort',
        assessment: '',
        plan: '',
      },
    });

    render(<ConsultationWorkspace embedded appointmentId="appointment-1" />);

    const banner = await screen.findByRole('region', { name: 'Current patient' });
    expect(banner).toHaveTextContent('Patient One');
    expect(banner).toHaveTextContent('MRN-001');
    expect(banner).toHaveTextContent('42 years');
    expect(banner).toHaveTextContent('Female');
    expect(banner).toHaveTextContent('Cardiology');
    expect(banner).toHaveTextContent('Dr. Doctor One');
    expect(banner).toHaveTextContent('Checked in (auto)');
    expect(screen.getByRole('textbox', { name: 'Chief complaint' }))
      .toHaveValue('Chest discomfort');
    expect(screen.queryByText(/Rajesh Kumar|P000123|Likely mechanical knee pain|apply ice/i))
      .not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Advice & follow-up/ }));
    expect(screen.getByRole('textbox', { name: 'Care advice' })).toHaveValue('');
  });

  it('shows an empty state and disables save and continue without a loaded consultation', async () => {
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: {
        id: 'appointment-1',
        patientId: 'patient-1',
        patientName: 'Patient One',
      },
      consultation: null,
    });

    render(<ConsultationWorkspace embedded appointmentId="appointment-1" />);

    expect(await screen.findByText(/This appointment has not been started/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Save draft' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled();
  });

  it('keeps the consultation read-only when no appointment is selected', () => {
    render(<ConsultationWorkspace embedded />);

    expect(screen.getByText('Select an assigned appointment')).toBeInTheDocument();
    expect(screen.getByRole('textbox', { name: 'Chief complaint' })).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: /Medicines/ }));
    expect(screen.getByLabelText('Medicine name')).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Save draft' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled();
  });

  it('removes duplicated complaint labels from the review summary', async () => {
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1' },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        chiefComplaint: 'Chief complaint: C/o: headache',
      },
    });
    render(<ConsultationWorkspace embedded appointmentId="appointment-1" />);
    await screen.findByText('Consultation draft');
    fireEvent.click(screen.getByRole('button', { name: /Review/ }));
    expect(await screen.findByText('Chief complaint: headache')).toBeInTheDocument();
  });

  it('shows the request error and disables save and continue when the workspace cannot load', async () => {
    mocks.fetchDoctorConsultation.mockRejectedValue(
      Object.assign(new Error('Appointment not found.'), { status: 404 }),
    );

    render(<ConsultationWorkspace embedded appointmentId="missing-appointment" />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Appointment not found.');
    expect(screen.getByRole('button', { name: 'Save draft' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled();
    expect(screen.queryByText(/Rajesh Kumar|Likely mechanical knee pain|apply ice/i))
      .not.toBeInTheDocument();
  });

  it('clears encounter fields when the appointment changes', async () => {
    mocks.fetchDoctorConsultation
      .mockResolvedValueOnce({
        appointment: { id: 'appointment-1', patientId: 'patient-1', patientName: 'Patient One' },
        consultation: {
          id: 'consultation-1',
          status: 'DRAFT',
          chiefComplaint: 'Previous complaint',
          assessment: 'Previous assessment',
          plan: 'Previous advice',
        },
      })
      .mockResolvedValueOnce({
        appointment: { id: 'appointment-2', patientId: 'patient-2', patientName: 'Patient Two' },
        consultation: null,
      });

    const { rerender } = render(
      <ConsultationWorkspace embedded appointmentId="appointment-1" />,
    );
    expect(await screen.findByRole('textbox', { name: 'Chief complaint' }))
      .toHaveValue('Previous complaint');

    rerender(<ConsultationWorkspace embedded appointmentId="appointment-2" />);

    expect(await screen.findByText(/This appointment has not been started/)).toBeInTheDocument();
    expect(screen.getByRole('textbox', { name: 'Chief complaint' })).toHaveValue('');
    expect(screen.queryByText('Previous assessment')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Advice & follow-up/ }));
    expect(screen.getByRole('textbox', { name: 'Care advice' })).toHaveValue('');
  });

  it('does not refetch the consultation when only the appointment object identity changes', async () => {
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: {
        id: 'appointment-1',
        patientId: 'patient-1',
        patientName: 'Patient One',
      },
      consultation: { id: 'consultation-1', status: 'DRAFT', chiefComplaint: 'Chest pain' },
    });

    const { rerender } = render(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        appointment={{ id: 'appointment-1', status: 'WAITING' }}
      />,
    );
    expect(await screen.findByRole('textbox', { name: 'Chief complaint' }))
      .toHaveValue('Chest pain');

    rerender(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        appointment={{ id: 'appointment-1', status: 'IN_CONSULTATION' }}
      />,
    );

    expect(mocks.fetchDoctorConsultation).toHaveBeenCalledTimes(1);
  });

  it('sanitizes clinical note markup before showing the review summary', async () => {
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1' },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        examinationNotes: '<p onclick="run()"><strong>Safe note</strong><img src=x></p>',
      },
    });

    render(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        appointment={{ id: 'appointment-1' }}
        patient={{ name: 'Test Patient' }}
      />,
    );

    await screen.findByText('Consultation draft');
    fireEvent.click(screen.getByRole('button', { name: /Review/ }));

    expect(await screen.findByText('Safe note')).toBeInTheDocument();
    const reviewNote = document.querySelector('.review-clinical-note');
    expect(reviewNote.querySelector('img, script, a')).toBeNull();
    expect(reviewNote.querySelector('p')).not.toHaveAttribute('onclick');
  });

  it('adds a custom outside investigation when the catalog has no match', async () => {
    mocks.searchDoctorInvestigations.mockResolvedValue({
      items: [],
      returnedCount: 0,
      totalCount: 0,
      hasMore: false,
    });
    renderEditableWorkspace();
    await screen.findByText('Consultation draft');
    vi.useFakeTimers();
    fireEvent.click(screen.getByRole('button', { name: /Investigations/ }));
    fireEvent.change(screen.getByRole('textbox', { name: 'Search investigations' }), {
      target: { value: 'Knee MRI' },
    });

    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });
    expect(screen.getByText(/No in-house tests match/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Add custom \/ outside test/ }));

    expect(screen.getByRole('textbox', { name: 'Investigation name' })).toHaveValue('Knee MRI');
    fireEvent.click(screen.getByRole('radio', { name: 'Radiology' }));
    fireEvent.click(screen.getByRole('radio', { name: 'Custom' }));
    fireEvent.click(screen.getByRole('checkbox', {
      name: 'Request admin to add to in-house catalog',
    }));
    fireEvent.click(screen.getByRole('button', { name: 'Add investigation' }));

    const selected = document.querySelector('.selected-investigations');
    expect(within(selected).getByText('Knee MRI')).toBeInTheDocument();
    expect(within(selected).getByText('Radiology')).toBeInTheDocument();
    expect(within(selected).getByText('Custom')).toBeInTheDocument();
    expect(within(selected).getByText('Catalog requested')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Review/ }));
    const reviewInvestigation = document.querySelector('.review-investigation');
    expect(within(reviewInvestigation).getByText('Custom')).toBeInTheDocument();
    expect(within(reviewInvestigation).getByText('Catalog requested')).toBeInTheDocument();
  });

  it('rejects duplicate custom investigations after normalizing name and modality', async () => {
    mocks.searchDoctorInvestigations.mockResolvedValue({
      items: [],
      returnedCount: 0,
      totalCount: 0,
      hasMore: false,
    });
    renderEditableWorkspace();
    await screen.findByText('Consultation draft');
    vi.useFakeTimers();
    fireEvent.click(screen.getByRole('button', { name: /Investigations/ }));
    fireEvent.click(screen.getByRole('button', { name: /Add custom \/ outside test/ }));
    fireEvent.change(screen.getByRole('textbox', { name: 'Investigation name' }), {
      target: { value: '  Knee   MRI ' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Add investigation' }));
    fireEvent.click(screen.getByRole('button', { name: /Add custom \/ outside test/ }));
    fireEvent.change(screen.getByRole('textbox', { name: 'Investigation name' }), {
      target: { value: 'knee MRI' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Add investigation' }));

    expect(screen.getByRole('alert')).toHaveTextContent('already selected');
    expect(document.querySelectorAll('.selected-investigations .investigation-item')).toHaveLength(1);
  });

  it('hides catalog codes and paginates five investigations across searches and filters', async () => {
    const catalogItems = Array.from({ length: 14 }, (_, index) => ({
      id: `catalog-${index + 1}`,
      name: `Investigation ${index + 1}`,
      modality: index % 2 === 0 ? 'LAB' : 'RADIOLOGY',
      source: 'IN_HOUSE',
      code: index === 0 ? 'RAD044' : `LAB${index + 1}`,
      price: 250,
    }));
    const kneeResult = {
      ...catalogItems[0],
      id: 'knee-result',
      name: 'Knee panel',
    };
    mocks.searchDoctorInvestigations.mockImplementation((query, options) => {
      if (query === 'absent') {
        return Promise.resolve({ items: [], returnedCount: 0, totalCount: 0, hasMore: false });
      }
      if (query === 'knee') {
        return Promise.resolve({
          items: [kneeResult],
          returnedCount: 1,
          totalCount: 3,
          hasMore: false,
        });
      }
      const matchingItems = options.modality === 'LAB'
        ? catalogItems.filter((item) => item.modality === 'LAB')
        : catalogItems;
      return Promise.resolve({
        items: matchingItems,
        returnedCount: matchingItems.length,
        totalCount: options.modality === 'LAB' ? 7 : 14,
        hasMore: true,
      });
    });
    render(<ConsultationWorkspace embedded />);
    vi.useFakeTimers();
    fireEvent.click(screen.getByRole('button', { name: /Investigations/ }));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });

    const available = screen.getByRole('region', { name: 'Available in-house' });
    expect(available.querySelectorAll('.recommendation')).toHaveLength(5);
    expect(available).not.toHaveTextContent('RAD044');
    const recommendationRows = available.querySelectorAll('.recommendation');
    expect(recommendationRows[0].querySelector('svg')).toHaveClass('lucide-flask-conical');
    expect(recommendationRows[1].querySelector('svg')).toHaveClass('lucide-scan-line');
    expect(within(available).getByText('Showing 1–5 of 14')).toBeInTheDocument();
    expect(within(available).getByText('Page 1 of 3')).toBeInTheDocument();
    expect(mocks.searchDoctorInvestigations).toHaveBeenCalledWith('', expect.objectContaining({
      modality: 'ALL',
      page: 1,
      size: 5,
    }));
    fireEvent.click(screen.getByRole('button', { name: 'Next investigations page' }));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });
    expect(available.querySelectorAll('.recommendation')).toHaveLength(5);
    expect(within(available).getByText('Showing 6–10 of 14')).toBeInTheDocument();
    expect(within(available).getByText('Page 2 of 3')).toBeInTheDocument();
    expect(mocks.searchDoctorInvestigations).toHaveBeenLastCalledWith('', expect.objectContaining({
      page: 2,
      size: 5,
    }));

    fireEvent.click(screen.getByRole('button', { name: 'Lab' }));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });
    expect(available.querySelectorAll('.recommendation')).toHaveLength(5);
    expect(within(available).getByText('Showing 1–5 of 7')).toBeInTheDocument();
    expect(within(available).getByText('Page 1 of 2')).toBeInTheDocument();
    expect(mocks.searchDoctorInvestigations).toHaveBeenLastCalledWith('', expect.objectContaining({
      modality: 'LAB',
      page: 1,
      size: 5,
    }));
    fireEvent.click(screen.getByRole('button', { name: 'Next investigations page' }));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });
    expect(within(available).getByText('Showing 6–7 of 7')).toBeInTheDocument();
    expect(within(available).getByText('Page 2 of 2')).toBeInTheDocument();

    fireEvent.change(screen.getByRole('textbox', { name: 'Search investigations' }), {
      target: { value: 'knee' },
    });
    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });
    expect(within(available).getByText('Showing 1–1 of 3')).toBeInTheDocument();
    expect(within(available).getByText('Page 1 of 1')).toBeInTheDocument();

    fireEvent.change(screen.getByRole('textbox', { name: 'Search investigations' }), {
      target: { value: 'absent' },
    });
    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });
    expect(within(available).getByText('Showing 0')).toBeInTheDocument();
    expect(within(available).getByText('Page 1 of 1')).toBeInTheDocument();
    expect(screen.getByText(/No in-house tests match "absent"/)).toBeInTheDocument();
  });

  it('shows and adds in-house tests without prices while retaining server pagination counts', async () => {
    mocks.searchDoctorInvestigations.mockResolvedValue({
      items: [
        { id: 'priced-1', name: 'CBC', modality: 'LAB', source: 'IN_HOUSE', price: 100 },
        { id: 'missing', name: 'Panel without catalog rate', modality: 'LAB', source: 'IN_HOUSE' },
        { id: 'priced-2', name: 'CMP', modality: 'LAB', source: 'IN_HOUSE', price: 200 },
        { id: 'zero', name: 'Zero-cost panel', modality: 'LAB', source: 'IN_HOUSE', price: 0 },
      ],
      returnedCount: 4,
      totalCount: 7,
      hasMore: true,
    });
    renderEditableWorkspace();
    await screen.findByText('Consultation draft');
    vi.useFakeTimers();
    fireEvent.click(screen.getByRole('button', { name: /Investigations/ }));

    await act(async () => {
      await vi.advanceTimersByTimeAsync(250);
    });

    const available = screen.getByRole('region', { name: 'Available in-house' });
    expect(available.querySelectorAll('.recommendation')).toHaveLength(4);
    expect(available).toHaveTextContent('CBC');
    expect(available).toHaveTextContent('CMP');
    expect(available).toHaveTextContent('Panel without catalog rate');
    expect(available).toHaveTextContent('Zero-cost panel');
    expect(available).not.toHaveTextContent(/₹|INR|Price pending/i);
    expect(within(available).getByText('Showing 1–4 of 7')).toBeInTheDocument();
    expect(within(available).getByText('Page 1 of 2')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Add in-house CBC' })).toBeEnabled();
    fireEvent.click(screen.getByRole('button', { name: 'Add in-house Panel without catalog rate' }));
    const selected = screen.getByText('Selected investigations').parentElement;
    expect(selected).toHaveTextContent('Panel without catalog rate');
    expect(selected).not.toHaveTextContent(/₹|INR|Price pending/i);
  });

  it('saves and completes a recovered in-house test without requiring price data', async () => {
    sessionStorage.setItem('doctor.consultation-draft.appointment-1', JSON.stringify({
      chiefComplaint: '',
      assessment: '',
      careAdvice: '',
      clinicalExamination: '',
      medicines: [],
      followUp: { required: false, date: '', time: '' },
      investigations: [{
        tempId: 'unpriced',
        catalogItemId: 'catalog-1',
        name: 'Unpriced CBC',
        modality: 'LAB',
        source: 'IN_HOUSE',
        notes: '',
        priceRequired: true,
        price: null,
      }],
    }));
    const completedWorkspace = {
      appointment: { id: 'appointment-1', status: 'COMPLETED' },
      consultation: { id: 'consultation-1', status: 'COMPLETED' },
      prescriptionSnapshot: {
        investigations: [{
          name: 'Unpriced CBC',
          modality: 'LAB',
          source: 'IN_HOUSE',
          catalogItemId: 'catalog-1',
        }],
        medicines: [],
        visitDate: '2027-01-03T08:30:00Z',
      },
    };
    mocks.saveDoctorConsultationDraft.mockResolvedValue(editableWorkspace);
    mocks.completeDoctorConsultation.mockResolvedValue(completedWorkspace);
    renderEditableWorkspace();
    await screen.findByText('Consultation draft');

    fireEvent.click(screen.getByRole('button', { name: 'Save draft' }));
    await screen.findByText('Clinical draft saved.');
    expect(mocks.saveDoctorConsultationDraft).toHaveBeenCalledWith(
      'appointment-1',
      expect.objectContaining({
        investigations: [{
          name: 'Unpriced CBC',
          modality: 'LAB',
          source: 'IN_HOUSE',
          catalogItemId: 'catalog-1',
          notes: '',
          catalogRequested: false,
        }],
      }),
    );

    fireEvent.click(screen.getByRole('button', { name: /Review/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Complete visit' }));
    await screen.findByText('Consultation completed and saved.');
    expect(mocks.completeDoctorConsultation).toHaveBeenCalledWith(
      'appointment-1',
      expect.objectContaining({
        investigations: [{
          name: 'Unpriced CBC',
          modality: 'LAB',
          source: 'IN_HOUSE',
          catalogItemId: 'catalog-1',
          notes: '',
          catalogRequested: false,
        }],
      }),
    );
    const preview = await screen.findByRole('dialog', { name: 'Prescription' });
    expect(preview).not.toHaveTextContent(/₹|INR|Price pending/i);
  });

  it('recovers unsaved session edits over the server snapshot without clearing them on load', async () => {
    sessionStorage.setItem('doctor.consultation-draft.appointment-1', JSON.stringify({
      chiefComplaint: 'Local complaint',
      assessment: 'Local assessment',
      careAdvice: 'Local advice',
      clinicalExamination: '<p>Local exam</p>',
      medicines: [{
        id: 'local-med-1',
        name: 'Cetirizine',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: '5',
        unit: 'Days',
        foodTiming: 'After food',
        quantity: '5',
      }],
      followUp: { required: false, date: '', time: '' },
      investigations: [],
    }));
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1' },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        chiefComplaint: 'Server complaint',
        assessment: 'Server assessment',
        plan: 'Server advice',
      },
    });
    render(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        appointment={{ id: 'appointment-1' }}
      />,
    );

    await screen.findByText('Consultation draft');
    expect(screen.getByRole('textbox', { name: 'Chief complaint' }))
      .toHaveValue('Local complaint');
    expect(screen.getByRole('textbox', { name: 'Clinical note' })).toHaveTextContent('Local exam');
    fireEvent.click(screen.getByRole('button', { name: /Advice & follow-up/ }));
    expect(screen.getByRole('textbox', { name: 'Care advice' })).toHaveValue('Local advice');
    fireEvent.click(screen.getByRole('button', { name: /Review/ }));
    expect(screen.getByText(/Impression: Local assessment/)).toBeInTheDocument();
    expect(document.querySelector('.review-medicine-row')).toHaveTextContent('Cetirizine');
    expect(sessionStorage.getItem('doctor.consultation-draft.appointment-1')).not.toBeNull();
  });

  it('does not skip template medicines that differ by regimen details', async () => {
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1' },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        medicines: [{
          name: 'Cetirizine',
          dose: '1 tablet',
          frequency: '1-0-0',
          duration: 3,
          durationUnit: 'Days',
          foodTiming: 'After food',
          quantity: 10,
        }],
      },
    });
    render(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        appointment={{ id: 'appointment-1' }}
        careTemplates={[{
          ...template,
          medicines: [
            { ...template.medicines[0], durationValue: 5, quantity: 10 },
            { ...template.medicines[0], foodTiming: 'BEFORE_FOOD', quantity: 10 },
            { ...template.medicines[0], durationValue: 3, quantity: 20 },
          ],
        }]}
      />,
    );

    await screen.findByText('Consultation draft');
    fireEvent.click(screen.getByRole('button', { name: 'Preview Seasonal care template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(await screen.findByText(/Applied 3 medicines/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Review/ }));
    expect(document.querySelectorAll('.review-medicine-row')).toHaveLength(4);
  });

  it('hydrates from the API and completes with one request containing the clinical snapshot', async () => {
    const investigation = {
      id: 'api-investigation-1',
      catalogItemId: 'catalog-1',
      name: 'API CBC',
      modality: 'LAB',
      source: 'IN_HOUSE',
      notes: 'API investigation note',
      catalogRequested: false,
    };
    const workspace = {
      appointment: { id: 'appointment-1' },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        chiefComplaint: 'Server complaint',
        assessment: 'Server assessment',
        plan: 'Server advice',
        advice: 'Server advice',
        examinationNotes: 'Server examination',
        medicines: [{
          name: 'Server medicine',
          dose: '1 tablet',
          frequency: '1-0-0',
          duration: 4,
          durationUnit: 'Days',
          foodTiming: 'After food',
          notes: 'Server medicine note',
          quantity: 6,
        }],
        followUp: { required: true, date: '2027-01-04', time: '09:15:00' },
        investigations: [investigation],
      },
    };
    const completedWorkspace = {
      ...workspace,
      appointment: { id: 'appointment-1', status: 'COMPLETED' },
      consultation: {
        ...workspace.consultation,
        status: 'COMPLETED',
        completedAt: '2027-01-03T08:30:00Z',
      },
      prescriptionSnapshot: {
        appointmentId: 'appointment-1',
        visitId: 'visit-1',
        patientId: 'patient-1',
        branchId: 'branch-1',
        medicines: [{
          name: 'Server medicine',
          dose: '1 tablet',
          frequency: '1-0-0',
          duration: 4,
          durationUnit: 'Days',
          foodTiming: 'After food',
          qty: 6,
        }],
        investigations: [investigation],
        advice: 'Server advice',
        followUp: { required: true, date: '2027-01-04', time: '09:15:00' },
        visitDate: '2027-01-03T08:30:00Z',
      },
    };
    mocks.fetchDoctorConsultation.mockResolvedValue(workspace);
    mocks.saveDoctorConsultationDraft.mockResolvedValue(workspace);
    mocks.completeDoctorConsultation.mockResolvedValue(completedWorkspace);
    render(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        appointment={{ id: 'appointment-1' }}
        patient={{ name: 'Test Patient' }}
      />,
    );

    await screen.findByText('Consultation draft');
    fireEvent.click(screen.getByRole('button', { name: 'Save draft' }));
    await screen.findByText('Clinical draft saved.');
    const expectedPayload = expect.objectContaining({
      chiefComplaint: 'Server complaint',
      assessment: 'Server assessment',
      advice: 'Server advice',
      medicines: [{
        name: 'Server medicine',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: 4,
        durationUnit: 'Days',
        foodTiming: 'After food',
        notes: 'Server medicine note',
        quantity: 6,
      }],
      followUp: { required: true, date: '2027-01-04', time: '09:15' },
      investigations: [{
        name: 'API CBC',
        modality: 'LAB',
        source: 'IN_HOUSE',
        catalogItemId: 'catalog-1',
        notes: 'API investigation note',
        catalogRequested: false,
      }],
    });
    expect(mocks.saveDoctorConsultationDraft).toHaveBeenCalledWith(
      'appointment-1',
      expectedPayload,
    );
    expect(sessionStorage.getItem('doctor.consultation-draft.appointment-1')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: /Review/ }));
    mocks.saveDoctorConsultationDraft.mockClear();
    fireEvent.click(screen.getByRole('button', { name: 'Complete visit' }));
    await screen.findByText('Consultation completed and saved.');
    expect(mocks.saveDoctorConsultationDraft).not.toHaveBeenCalled();
    expect(mocks.completeDoctorConsultation).toHaveBeenCalledWith(
      'appointment-1',
      expectedPayload,
    );
    expect(mocks.completeDoctorConsultation).toHaveBeenCalledTimes(1);
    const preview = await screen.findByRole('dialog', { name: 'Prescription' });
    expect(await within(preview).findByText('Server medicine')).toBeInTheDocument();
    expect(preview).not.toHaveTextContent(/₹|INR|Price pending/i);
    expect(preview.querySelector('.pdf-rx-entry-qty')).toHaveTextContent('6');
    expect(preview).toHaveTextContent('03 Jan 2027');
    expect(screen.getByRole('button', { name: 'Download PDF' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Close / Back to Appointments' })).toBeInTheDocument();
  });

  it('previews sidebar templates and applies the default selection', async () => {
    renderEditableWorkspace({ careTemplates: [template] });
    await screen.findByText('Consultation draft');

    fireEvent.click(screen.getByRole('button', { name: 'Preview Seasonal care template' }));

    expect(screen.getByRole('dialog', { name: 'Seasonal care' })).toBeInTheDocument();
    expect(screen.getByRole('checkbox', { name: 'Include Cetirizine' })).toBeChecked();
    expect(within(screen.getByRole('dialog')).getByText('Review next week')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));
    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.getByText(/Applied 1 medicine from Seasonal care/)).toBeInTheDocument();
  });

  it('warns about blank template quantities on review without blocking completion', async () => {
    renderEditableWorkspace({ careTemplates: [template] });
    await screen.findByText('Consultation draft');

    fireEvent.click(screen.getByRole('button', { name: 'Preview Seasonal care template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));
    fireEvent.click(screen.getByRole('button', { name: /Review/ }));

    const quantityWarning = await screen.findByText(/One or more medicines have a blank Qty\./);
    expect(quantityWarning.closest('[role="status"]')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Complete visit' })).toBeEnabled();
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

  it('returns to appointments from Cancel without clearing the saved draft', () => {
    const onNavigate = vi.fn();
    const savedDraft = '{"draft":"preserve"}';
    sessionStorage.setItem('doctor.consultation-draft.appointment-1', savedDraft);
    render(<ConsultationWorkspace embedded onNavigate={onNavigate} />);

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(onNavigate).toHaveBeenCalledWith('Appointments');
    expect(sessionStorage.getItem('doctor.consultation-draft.appointment-1')).toBe(savedDraft);
  });

  it('prompts before discarding dirty consultation edits and clears only after confirmation', async () => {
    const onNavigate = vi.fn();
    renderEditableWorkspace({ onNavigate });
    await screen.findByText('Consultation draft');
    fireEvent.change(screen.getByRole('textbox', { name: 'Chief complaint' }), {
      target: { value: 'New complaint' },
    });
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(confirm).toHaveBeenCalledWith('Discard unsaved consultation changes?');
    expect(onNavigate).not.toHaveBeenCalled();
    expect(sessionStorage.getItem('doctor.consultation-draft.appointment-1')).not.toBeNull();

    confirm.mockReturnValue(true);
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(onNavigate).toHaveBeenCalledWith('Appointments');
    expect(sessionStorage.getItem('doctor.consultation-draft.appointment-1')).toBeNull();
    confirm.mockRestore();
  });

  it('opens the prescription PDF in a modal without changing the consultation form', async () => {
    const onNavigate = vi.fn();
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: {
        id: 'appointment-1',
        appointmentNumber: 'APT-API-001',
        patientId: 'patient-1',
        patientMrn: 'MRN-API-001',
        patientName: 'Patient API',
        patientAge: 42,
        patientGender: 'Female',
        doctorDisplayName: 'Appointment Doctor',
        departmentName: 'Cardiology',
        scheduledStartAt: '2026-12-30T06:30:00Z',
      },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        chiefComplaint: 'Recurring headache',
        assessment: 'Tension headache',
        examinationNotes: '<p><strong>Neck stiffness</strong></p>',
        advice: 'Continue hydration',
        followUp: {
          required: true,
          date: '2026-12-31',
          time: '10:30',
        },
        medicines: [{
          id: 'medicine-1',
          name: 'Cetirizine',
          composition: 'Cetirizine 10 mg',
          dose: '1 tablet',
          frequency: '0-0-1',
          duration: 40,
          durationUnit: 'Days',
          foodTiming: 'After food',
          quantity: 40,
        }],
        investigations: [{
          id: 'lab-1',
          name: 'Complete Blood Count',
          source: 'EXTERNAL',
          notes: 'Bring prior report',
        }],
      },
    });
    render(
      <ConsultationWorkspace
        embedded
        appointmentId="appointment-1"
        doctorProfile={{
          fullName: 'Dr. API Doctor',
          department: 'Cardiology',
          qualification: 'MBBS, MD',
        }}
        hospital={{ name: 'Clinic API', phone: '1234567890' }}
        onNavigate={onNavigate}
      />,
    );
    const complaint = await screen.findByRole('textbox', { name: 'Chief complaint' });

    fireEvent.click(screen.getByRole('button', { name: 'Preview' }));

    expect(screen.getByRole('heading', { name: 'Assessment' })).toBeInTheDocument();
    expect(complaint).toHaveValue('Recurring headache');
    expect(document.body.style.overflow).toBe('hidden');
    const dialog = await screen.findByRole('dialog', { name: 'Prescription' });
    const doctorDetails = (await within(dialog)
      .findAllByRole('region', { name: 'Doctor information' }))[0];
    const patientDetails = (await within(dialog)
      .findAllByRole('region', { name: 'Patient information' }))[0];
    expect(doctorDetails).toHaveTextContent('Dr. API Doctor');
    expect(doctorDetails).toHaveTextContent('MBBS, MD');
    expect(patientDetails).toHaveTextContent('Patient API');
    expect(patientDetails).toHaveTextContent('MRN-API-001');
    expect(patientDetails).toHaveTextContent('42 Yrs / Female');
    expect(patientDetails).toHaveTextContent('30 Dec 2026');
    expect(dialog).toHaveTextContent('Clinic API');
    expect(dialog).toHaveTextContent('C/o :');
    expect(dialog).toHaveTextContent('Recurring headache');
    expect(dialog).toHaveTextContent('Clinical note :');
    expect(dialog).toHaveTextContent('Neck stiffness');
    expect(dialog).toHaveTextContent('Care advice :');
    expect(dialog).toHaveTextContent('Continue hydration');
    expect(dialog).toHaveTextContent('Follow-up visit :');
    expect(dialog).toHaveTextContent('31 December 2026');
    expect(dialog).toHaveTextContent('Cetirizine');
    expect(dialog).toHaveTextContent('Cetirizine 10 mg');
    expect(dialog).toHaveTextContent('0-0-1');
    expect(dialog).toHaveTextContent('Daily for 40 days');
    expect(dialog).toHaveTextContent('(per day)');
    expect(dialog.querySelector('.pdf-rx-entry-qty')).toHaveTextContent('40');
    expect(dialog).toHaveTextContent('Complete Blood Count');
    expect(dialog).toHaveTextContent('Bring prior report');
    expect(dialog).toHaveTextContent('Continue hydration');
    expect(dialog).toHaveTextContent('Time :');
    expect(dialog).toHaveTextContent('1 - tablet in the evening, ( after meals )');
    expect(dialog).not.toHaveTextContent('Anita Patil (Demo)');
    expect(dialog).not.toHaveTextContent('Dr. Aarav Kulkarni');
    expect(onNavigate).not.toHaveBeenCalled();

    const printSpy = vi.spyOn(window, 'print').mockImplementation(() => {});
    fireEvent.change(within(dialog).getByRole('combobox', { name: 'Prescription language' }), {
      target: { value: 'mr' },
    });
    expect(within(dialog).getByRole('combobox', { name: 'Prescription language' }))
      .toHaveValue('mr');
    expect(dialog).toHaveTextContent('वेळ :');
    expect(dialog).toHaveTextContent('1 - गोळी संध्याकाळी, ( जेवणानंतर )');
    expect(dialog).toHaveTextContent('दररोज 40 दिवस');
    expect(dialog).toHaveTextContent('(रोजी)');
    expect(dialog).toHaveTextContent('Cetirizine');
    expect(dialog).toHaveTextContent('40');

    fireEvent.change(within(dialog).getByRole('combobox', { name: 'Prescription language' }), {
      target: { value: 'hi' },
    });
    expect(dialog).toHaveTextContent('समय :');
    expect(dialog).toHaveTextContent('1 - गोली शाम को, ( खाने के बाद )');
    expect(dialog).toHaveTextContent('रोज़ 40 दिन');
    expect(dialog).toHaveTextContent('(प्रतिदिन)');
    expect(dialog).toHaveTextContent('0-0-1');
    expect(dialog).toHaveTextContent('40');

    fireEvent.change(within(dialog).getByRole('combobox', { name: 'Prescription language' }), {
      target: { value: 'en' },
    });
    expect(dialog).toHaveTextContent('Time :');
    expect(dialog).toHaveTextContent('Daily for 40 days');
    expect(dialog).toHaveTextContent('Cetirizine 10 mg');
    expect(dialog).toHaveTextContent('40');

    expect(doctorDetails).toHaveTextContent('Doctor Details');

    fireEvent.click(within(dialog).getByRole('button', { name: 'Print' }));
    expect(printSpy).toHaveBeenCalledOnce();
    printSpy.mockRestore();

    fireEvent.click(screen.getByRole('button', { name: 'Close prescription preview' }));
    expect(screen.queryByRole('dialog', { name: 'Prescription' })).not.toBeInTheDocument();
    expect(document.body.style.overflow).toBe('');
    expect(screen.getByRole('heading', { name: 'Assessment' })).toBeInTheDocument();
  });

  it('shows the existing Gajanan hospital letterhead when preview branding is unavailable', async () => {
    render(<ConsultationWorkspace embedded />);

    fireEvent.click(screen.getByRole('button', { name: 'Preview' }));

    const dialog = await screen.findByRole('dialog', { name: 'Prescription' });
    expect(dialog).toHaveTextContent('Gajanan Hospital');
    expect(dialog).toHaveTextContent('गजानन हॉस्पिटल');
    expect(dialog).toHaveTextContent('MH-HOS-REG-000123');
    expect(dialog).toHaveTextContent('info@gajananhospital.com');
  });

  it('paginates five favorite-first templates and shows the total', () => {
    const careTemplates = Array.from({ length: 7 }, (_, index) => ({
      ...template,
      id: `routine-${index}`,
      name: `Routine care ${index + 1}`,
      favorite: index === 6,
    }));
    render(<ConsultationWorkspace embedded careTemplates={careTemplates} />);

    expect(screen.getAllByRole('button', { name: /Preview .* template/ })).toHaveLength(5);
    expect(screen.getByText('Showing 5 of 7')).toBeInTheDocument();
    expect(screen.getByText('Page 1 of 2')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Manage' })).not.toBeInTheDocument();
    const saveDraft = screen.getByRole('button', { name: 'Save draft' });
    expect(saveDraft.closest('.step-actions')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Cancel' }).closest('.consult-topline'))
      .toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Consultation workspace' })).not.toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: /Preview .* template/ })[0])
      .toHaveAccessibleName('Preview Routine care 7 template');

    fireEvent.click(screen.getByRole('button', { name: 'Next template page' }));

    expect(screen.getAllByRole('button', { name: /Preview .* template/ })).toHaveLength(2);
    expect(screen.getByText('Showing 2 of 7')).toBeInTheDocument();
    expect(screen.getByText('Page 2 of 2')).toBeInTheDocument();
  });

  it('caps filtered matches and lets the user show all search results', () => {
    const careTemplates = Array.from({ length: 7 }, (_, index) => ({
      ...template,
      id: `routine-${index}`,
      name: `Routine care ${index + 1}`,
    }));
    render(<ConsultationWorkspace embedded careTemplates={careTemplates} />);

    fireEvent.change(screen.getByRole('combobox', { name: 'Search care templates' }), {
      target: { value: 'routine' },
    });

    expect(screen.getAllByRole('button', { name: /Preview .* template/ })).toHaveLength(5);
    expect(screen.getByText('Showing 5 of 7 matching')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Show all matches' }));

    expect(screen.getAllByRole('button', { name: /Preview .* template/ })).toHaveLength(7);
    expect(screen.getByText('Showing 7 of 7 matching')).toBeInTheDocument();
    expect(screen.queryByText('Page 1 of 2')).not.toBeInTheDocument();
  });

  it('previews templates from Browse all templates before applying', async () => {
    renderEditableWorkspace({ careTemplates: [template] });
    await screen.findByText('Consultation draft');

    fireEvent.click(screen.getAllByRole('button', { name: /Browse all templates/ })[0]);
    fireEvent.click(screen.getAllByRole('button', { name: 'Preview Seasonal care template' })[1]);
    expect(screen.queryByRole('dialog', { name: 'Care templates' })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.queryByRole('dialog', { name: 'Seasonal care' })).not.toBeInTheDocument();
  });

  it('appends only checked medicines from the preview', async () => {
    renderEditableWorkspace({
      careTemplates: [{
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
              quantity: 10,
            },
          ],
        }],
    });
    await screen.findByText('Consultation draft');

    fireEvent.click(screen.getByRole('button', { name: 'Preview Seasonal care template' }));
    fireEvent.click(screen.getByRole('checkbox', { name: 'Include Cetirizine' }));
    expect(screen.getByRole('checkbox', { name: 'Select all medicines' })).not.toBeChecked();
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(screen.queryByText('Cetirizine')).not.toBeInTheDocument();
    expect(screen.getByText('Ibuprofen')).toBeInTheDocument();
    expect(screen.getByText(/Qty 10/)).toBeInTheDocument();
    expect(screen.getByText(/Applied 1 medicine from Seasonal care/)).toBeInTheDocument();
  });

  it('preserves existing prescriptions and notes while skipping exact duplicates', async () => {
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1' },
      consultation: {
        id: 'consultation-1',
        status: 'DRAFT',
        plan: 'Existing advice',
        examinationNotes: '<p><strong>Existing clinical note</strong></p>',
        medicines: [{
          name: 'Cetirizine',
          dose: '1 tablet',
          frequency: '1-0-0',
          duration: 3,
          durationUnit: 'Days',
          foodTiming: 'After food',
        }],
      },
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
    expect(screen.getByRole('textbox', { name: 'Clinical note' }))
      .toHaveAttribute('contenteditable', 'true');
    expect(screen.getByRole('textbox', { name: 'Clinical note' }))
      .toHaveTextContent('Existing clinical note')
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

  it('applies advice-only templates through the preview modal', async () => {
    renderEditableWorkspace({
      patient: { name: 'Test Patient' },
      careTemplates: [{
          id: 'advice-only',
          name: 'Advice only',
          category: 'General Medicine',
          instructions: 'Rest and hydrate',
          medicines: [],
        }],
    });
    await screen.findByText('Consultation draft');

    fireEvent.click(screen.getByRole('button', { name: 'Preview Advice only template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(screen.getByText(
      'Instructions applied from Advice only; this template has no medicines.',
    )).toBeInTheDocument();
    expect(screen.getByLabelText('Care advice')).toHaveValue('Rest and hydrate');
  });

  it('merges advice by clauses rather than suppressing contained text', async () => {
    renderEditableWorkspace({
      careTemplates: [{
        id: 'advice-merge',
        name: 'Advice merge',
        category: 'General Medicine',
        instructions: 'Take medicine; Stay hydrated.',
        medicines: [],
      }],
    });
    await screen.findByText('Consultation draft');
    fireEvent.click(screen.getByRole('button', { name: /Advice & follow-up/ }));
    fireEvent.change(screen.getByRole('textbox', { name: 'Care advice' }), {
      target: { value: 'Take medicine with food.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Preview Advice merge template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Apply to consultation' }));

    expect(screen.getByRole('textbox', { name: 'Care advice' })).toHaveValue(
      'Take medicine with food.\n\nTake medicine\nStay hydrated.',
    );
  });
});

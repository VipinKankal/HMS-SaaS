import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { useLocation, useNavigate, MemoryRouter } from 'react-router-dom';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { IPDManagement } from './IPDManagement';
import { ipdPricingApi } from '../../../../hospital-owner/services/api/services-pricing/ipdPricingApi';
import { listIpdPackages } from '../../../../hospital-admin/features/clinical-config/services/ipdPackageApi';
import {
  listRooms,
  listWards,
} from '../../../../hospital-admin/features/ward-room-bed/services/wardRoomBedApi';
import {
  fetchBed,
  transferBed,
  fetchAllBeds,
  fetchPatient,
  searchPatients,
  createDischarge,
  createAdmission,
  fetchAdmissions,
  finalizeDischarge,
  fetchAvailableBeds,
  fetchAllAdmissions,
  fetchEligibleDoctors,
  fetchDischargeWorkflow,
  fetchBedTransferHistory,
  fetchActiveBedAssignment,
  fetchEffectiveBedPricing,
  fetchAdmissionTypeOptions,
} from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  createAdmission: vi.fn(),
  createDischarge: vi.fn(),
  fetchActiveBedAssignment: vi.fn(),
  fetchAdmissions: vi.fn(),
  fetchAllAdmissions: vi.fn(),
  fetchAllBeds: vi.fn(),
  fetchAdmissionTypeOptions: vi.fn(),
  fetchAvailableBeds: vi.fn(),
  fetchBed: vi.fn(),
  fetchEffectiveBedPricing: vi.fn(),
  fetchEligibleDoctors: vi.fn(),
  fetchPatient: vi.fn(),
  fetchDischargeWorkflow: vi.fn(),
  finalizeDischarge: vi.fn(),
  searchPatients: vi.fn(),
  transferBed: vi.fn(),
  fetchBedTransferHistory: vi.fn(),
}));
vi.mock('../../../../hospital-admin/features/clinical-config/services/ipdPackageApi', () => ({
  listIpdPackages: vi.fn(),
}));
vi.mock('../../../../hospital-owner/services/api/services-pricing/ipdPricingApi', () => ({
  ipdPricingApi: { list: vi.fn(), branches: vi.fn() },
}));
vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: vi.fn(() => ({
    getAuth: vi.fn(() => ({ branches: [{ id: 'branch-1' }], user: { branchId: 'branch-1' } })),
  })),
}));
vi.mock('../../../../hospital-admin/features/ward-room-bed/services/wardRoomBedApi', () => ({
  listRooms: vi.fn(),
  listWards: vi.fn(),
}));

const STORAGE_KEY = 'hms-ipd-demo-v1';

function RouteState() {
  const location = useLocation();
  const navigate = useNavigate();
  return (
    <>
      <output aria-label="Current URL">
        {location.pathname}
        {location.search}
      </output>
      <button onClick={() => navigate(-1)}>Back</button>
      <button onClick={() => navigate(1)}>Forward</button>
    </>
  );
}

function renderIPDManagement(
  path = '/ipd-management?ipdSection=admissions',
  { initialEntries = [path], initialIndex, componentProps = {} } = {}
) {
  return render(
    <MemoryRouter initialEntries={initialEntries} initialIndex={initialIndex}>
      <IPDManagement
        onToast={vi.fn()}
        canAdmit
        canAssignBed
        canTransfer
        canDischarge
        canViewDischarges
        canViewPatientIdentifiers
        sessionRole="RECEPTIONIST"
        {...componentProps}
      />
      <RouteState />
    </MemoryRouter>
  );
}

function expectActiveTab(label) {
  const control = document.querySelector('.ipd-segmented-control');
  expect(within(control).getByRole('button', { name: new RegExp(`^${label}`) })).toHaveClass(
    'active'
  );
}

async function selectIPDOption(label, optionName) {
  fireEvent.mouseDown(await screen.findByRole('combobox', { name: label }));
  fireEvent.click(await screen.findByRole('option', { name: optionName }));
}

function getStoredDemoState() {
  return JSON.parse(sessionStorage.getItem(STORAGE_KEY));
}

function getKpiValues(container) {
  return Array.from(container.querySelectorAll('.ipd-kpi-value'), (element) => element.textContent);
}

function loadAdmissionFixture() {
  const admission = {
    id: 'admission-a',
    patientId: 'patient-a',
    admissionNumber: 'IPD-1001',
    admissionTypeLabel: 'Custom Legacy Type',
    admissionTypeCode: null,
    admissionTypeLegacyCode: 'CUSTOM',
    reason: 'Observation',
    admittedAt: '2026-04-15T10:00:00Z',
    createdAt: '2026-04-15T08:30:00Z',
    createdByName: 'Test Receptionist',
    status: 'ADMITTED',
  };
  const assignment = {
    id: 'assignment-a',
    admissionId: admission.id,
    bedId: 'bed-a',
    assignedAt: '2026-04-15T10:05:00Z',
    status: 'ACTIVE',
  };
  fetchAllBeds.mockResolvedValue({
    content: [
      {
        id: 'bed-a',
        wardId: 'ward-a',
        roomId: 'room-a',
        bedNumber: 'A-01',
        bedType: 'STANDARD',
        status: 'OCCUPIED',
      },
      {
        id: 'bed-b',
        wardId: 'ward-b',
        roomId: 'room-b',
        bedNumber: 'B-01',
        bedType: 'STANDARD',
        status: 'AVAILABLE',
      },
    ],
    totalElements: 2,
    totalPages: 1,
  });
  fetchAllAdmissions.mockResolvedValue({ content: [admission], totalElements: 1, totalPages: 1 });
  fetchPatient.mockResolvedValue({
    id: 'patient-a',
    firstName: 'Nila',
    lastName: 'Shah',
    uhid: 'UHID-1001',
  });
  fetchActiveBedAssignment.mockResolvedValue(assignment);
  fetchBed.mockResolvedValue({
    id: 'bed-a',
    wardName: 'North Ward',
    roomNumber: '101',
    bedNumber: 'A-01',
    status: 'OCCUPIED',
  });
  listWards.mockResolvedValue([{ id: 'ward-a', name: 'North Ward', wardType: 'GENERAL' }]);
  listRooms.mockResolvedValue([
    { id: 'room-a', wardId: 'ward-a', roomNumber: '101', roomType: 'GENERAL' },
  ]);
  return { admission, assignment };
}

describe('IPDManagement URL and demo persistence', () => {
  beforeEach(() => {
    sessionStorage.clear();
    vi.clearAllMocks();
    fetchBedTransferHistory.mockReset();
    fetchEffectiveBedPricing.mockReset();
    fetchActiveBedAssignment.mockReset();
    fetchAvailableBeds.mockReset();
    fetchBed.mockReset();
    fetchAllAdmissions.mockReset();
    fetchAdmissions.mockReset();
    fetchAllBeds.mockResolvedValue({ content: [], totalElements: 0, totalPages: 0 });
    fetchAllAdmissions.mockResolvedValue({ content: [], totalElements: 0, totalPages: 0 });
    fetchPatient.mockResolvedValue({});
    fetchActiveBedAssignment.mockResolvedValue(null);
    fetchAvailableBeds.mockResolvedValue([]);
    fetchAdmissionTypeOptions.mockResolvedValue([
      { code: 'EMERGENCY', label: 'Emergency' },
      { code: 'ELECTIVE', label: 'Elective' },
      { code: 'MEDICAL', label: 'Medical' },
      { code: 'SURGICAL', label: 'Surgical' },
      { code: 'MATERNITY', label: 'Maternity' },
      { code: 'DAY_CARE', label: 'Day Care' },
      { code: 'OBSERVATION', label: 'Observation' },
      { code: 'TRANSFER', label: 'Inter-hospital Transfer' },
    ]);
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR' },
    });
    fetchAdmissions.mockResolvedValue([]);
    fetchDischargeWorkflow.mockRejectedValue(new Error('Discharge not found.'));
    fetchEligibleDoctors.mockResolvedValue([]);
    searchPatients.mockResolvedValue([]);
    fetchBed.mockResolvedValue({});
    createAdmission.mockResolvedValue({ id: 'admission-created' });
    createDischarge.mockResolvedValue({ id: 'discharge-created' });
    finalizeDischarge.mockResolvedValue({ id: 'discharge-finalized' });
    transferBed.mockResolvedValue({ id: 'assignment-next' });
    fetchBedTransferHistory.mockResolvedValue([]);
    listWards.mockResolvedValue([]);
    listRooms.mockResolvedValue([]);
    listIpdPackages.mockResolvedValue([]);
    ipdPricingApi.list.mockResolvedValue([]);
  });
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('shows only priced IPD packages in the Receptionist census sub-tab', async () => {
    listIpdPackages.mockResolvedValue([
      {
        id: 'package-priced',
        code: 'IPD-001',
        name: 'Priced Package',
        category: 'Surgery',
        duration: 3,
        inclusions: ['Bed'],
        status: 'Active',
      },
      {
        id: 'package-unpriced',
        code: 'IPD-002',
        name: 'Unpriced Package',
        category: 'Medical',
        duration: 2,
        inclusions: ['Lab'],
        status: 'Active',
      },
    ]);
    ipdPricingApi.list.mockResolvedValue([
      { id: 'package-priced', price: 25000 },
      { id: 'package-unpriced', price: null },
    ]);

    renderIPDManagement('/ipd-management?ipdSection=census&censusSubTab=packages');

    expect(await screen.findByText('Priced Package')).toBeInTheDocument();
    expect(screen.getByText(/₹25,000(?:\.00)?/)).toBeInTheDocument();
    expect(screen.queryByText('Unpriced Package')).not.toBeInTheDocument();
    expect(screen.queryByText('Unpriced')).not.toBeInTheDocument();
  });

  it('shows backend admissions instead of fictional sample rows', async () => {
    loadAdmissionFixture();
    renderIPDManagement();
    expect(await screen.findByText('Nila Shah')).toBeInTheDocument();
    expect(screen.getByText('IPD-1001 · UHID-1001')).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: 'North Ward · 101 · A-01' })).toBeInTheDocument();
    expect(screen.queryByRole('columnheader', { name: 'DIAGNOSIS' })).not.toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'CREATED BY / DATE' })).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: /Test Receptionist/ })).toHaveTextContent(
      'Test Receptionist'
    );
    expect(screen.queryByText('Custom Legacy Type · CUSTOM')).not.toBeInTheDocument();
    expect(screen.queryByText(/Live hospital records/)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Admissions 1/ })).toBeInTheDocument();
    expect(screen.queryByText('Aarav Sharma')).not.toBeInTheDocument();
  });

  it('formats an admission balance as INR when the API provides it', async () => {
    const { admission } = loadAdmissionFixture();
    fetchAllAdmissions.mockResolvedValue({
      content: [{ ...admission, balance: 16400 }],
      totalElements: 1,
      totalPages: 1,
    });

    renderIPDManagement('/ipd-management?ipdSection=admissions');

    expect(await screen.findByRole('cell', { name: '₹16,400' })).toBeInTheDocument();
  });

  it('shows paid and outstanding admission payment fields', async () => {
    const { admission } = loadAdmissionFixture();
    fetchAllAdmissions.mockResolvedValue({
      content: [
        {
          ...admission,
          paidAmount: '1250.50',
          outstandingAmount: '2400',
          paymentStatus: 'PARTIALLY_PAID',
        },
      ],
      totalElements: 1,
      totalPages: 1,
    });

    renderIPDManagement('/ipd-management?ipdSection=admissions');

    expect(await screen.findByText('₹2,400 due')).toBeInTheDocument();
    expect(screen.getByText(/Paid ₹1,250.5/)).toHaveTextContent('PARTIALLY PAID');
  });

  it('shows a transfer icon only for admissions with transfer history', async () => {
    const { admission } = loadAdmissionFixture();
    const admissionWithoutTransfers = {
      ...admission,
      id: 'admission-b',
      admissionNumber: 'IPD-1002',
      patientId: 'patient-b',
    };
    fetchAllAdmissions.mockResolvedValue({
      content: [admission, admissionWithoutTransfers],
      totalElements: 2,
      totalPages: 1,
    });
    fetchBedTransferHistory.mockImplementation(async (admissionId) =>
      admissionId === admission.id ? [{ transferredAt: '2026-04-16T10:00:00Z' }] : []
    );

    renderIPDManagement('/ipd-management?ipdSection=admissions');

    const transferredRow = await screen.findByRole('row', { name: /IPD-1001/ });
    const unchangedRow = await screen.findByRole('row', { name: /IPD-1002/ });
    expect(
      within(transferredRow).getByRole('img', { name: 'Bed transfer recorded' })
    ).toBeInTheDocument();
    expect(
      within(unchangedRow).queryByRole('img', { name: 'Bed transfer recorded' })
    ).not.toBeInTheDocument();
    expect(fetchBedTransferHistory).toHaveBeenCalledWith(
      admission.id,
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(fetchBedTransferHistory).toHaveBeenCalledWith(
      admissionWithoutTransfers.id,
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
  });

  it('shows transfer icons on census bed and unassigned-admission cards', async () => {
    const { admission, assignment } = loadAdmissionFixture();
    const admissionWithoutTransfers = {
      ...admission,
      id: 'admission-b',
      admissionNumber: 'IPD-1002',
      patientId: 'patient-b',
    };
    fetchAllAdmissions.mockResolvedValue({
      content: [admission, admissionWithoutTransfers],
      totalElements: 2,
      totalPages: 1,
    });
    fetchActiveBedAssignment.mockImplementation(async (admissionId) =>
      admissionId === admission.id ? assignment : null
    );
    fetchBedTransferHistory.mockImplementation(async (admissionId) =>
      admissionId === admission.id ? [{ transferredAt: '2026-04-16T10:00:00Z' }] : []
    );

    renderIPDManagement('/ipd-management?ipdSection=census');

    const admissionNumberValue = (await screen.findByText('IPD-1001')).closest(
      '.ipd-admission-number'
    );
    const unassignedCard = (await screen.findByText('IPD-1002')).closest('.ipd-entity-card');
    expect(
      within(admissionNumberValue).getByRole('img', { name: 'Bed transfer recorded' })
    ).toBeInTheDocument();
    expect(
      within(unassignedCard).queryByRole('img', { name: 'Bed transfer recorded' })
    ).not.toBeInTheDocument();
  });

  it('opens the backend-connected transfer form for an admission', async () => {
    loadAdmissionFixture();
    fetchAvailableBeds.mockResolvedValue([
      {
        id: 'bed-b',
        wardId: 'ward-b',
        wardName: 'South Ward',
        roomId: 'room-b',
        roomNumber: '202',
        bedNumber: 'B-01',
        status: 'AVAILABLE',
      },
    ]);
    renderIPDManagement('/ipd-management?ipdSection=admissions');
    fireEvent.click(await screen.getByRole('button', { name: 'Transfer' }));
    expect(await screen.findByRole('heading', { name: 'Transfer bed' })).toBeInTheDocument();
  });

  it('opens a new admission from the census tab', async () => {
    renderIPDManagement('/ipd-management?ipdSection=census');

    fireEvent.click(screen.getByRole('button', { name: /New admission/ }));

    expect(await screen.findByRole('dialog', { name: 'New IPD admission' })).toBeInTheDocument();
  });

  it.each(['census', 'admissions', 'discharges'])(
    'restores the %s tab from the URL after refresh',
    (section) => {
      renderIPDManagement(`/ipd-management?ipdSection=${section}`);

      expectActiveTab(
        section === 'discharges' ? 'Discharge' : section.charAt(0).toUpperCase() + section.slice(1)
      );
    }
  );

  it('loads live discharged admissions for the Discharge tab', async () => {
    const dischargedAdmission = {
      id: 'admission-discharged',
      patientId: 'patient-discharged',
      admissionNumber: 'IPD-2001',
      dischargeAt: '2026-04-16T10:00:00Z',
      reason: 'Treatment complete',
      status: 'DISCHARGED',
      balance: 0,
    };
    fetchAllAdmissions.mockImplementation((sessionRole, status = 'ADMITTED') =>
      Promise.resolve({
        content: status === 'DISCHARGED' ? [dischargedAdmission] : [],
        totalElements: status === 'DISCHARGED' ? 1 : 0,
        totalPages: status === 'DISCHARGED' ? 1 : 0,
      })
    );
    fetchPatient.mockResolvedValue({
      id: 'patient-discharged',
      firstName: 'Mina',
      lastName: 'Patel',
      uhid: 'UHID-2001',
    });
    fetchBedTransferHistory.mockResolvedValue([{ transferredAt: '2026-04-16T09:00:00Z' }]);

    renderIPDManagement('/ipd-management?ipdSection=discharges');

    expect(await screen.findByText('Mina Patel')).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: /IPD-2001 · UHID-2001/ })).toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Bed transfer recorded' })).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: 'Treatment complete' })).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: '₹0' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Discharge 1/ })).toHaveClass('active');
    expect(fetchAllAdmissions).toHaveBeenCalledWith(
      'RECEPTIONIST',
      'DISCHARGED',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(fetchBedTransferHistory).toHaveBeenCalledWith(
      'admission-discharged',
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
  });

  it.each(['', '?ipdSection=unknown'])(
    'defaults to Census for a missing or invalid tab parameter (%s)',
    (query) => {
      renderIPDManagement(`/ipd-management${query}`);

      expectActiveTab('Census');
    }
  );

  it('updates the URL without dropping other query parameters', () => {
    renderIPDManagement('/ipd-management?tenant=demo&ipdSection=census&filter=open');
    fireEvent.click(screen.getByRole('button', { name: /^Admissions/ }));

    expect(screen.getByLabelText('Current URL')).toHaveTextContent(
      '/ipd-management?tenant=demo&ipdSection=admissions&filter=open'
    );
  });

  it('restores tab selection on Back and Forward navigation', () => {
    renderIPDManagement('/ipd-management?ipdSection=census');
    fireEvent.click(screen.getByRole('button', { name: /^Admissions/ }));
    expectActiveTab('Admissions');

    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    expectActiveTab('Census');
    fireEvent.click(screen.getByRole('button', { name: 'Forward' }));
    expectActiveTab('Admissions');
  });

  it('does not add a history entry when selecting the current tab', () => {
    renderIPDManagement(undefined, {
      initialEntries: [
        '/ipd-management?ipdSection=census&source=previous',
        '/ipd-management?ipdSection=census&source=current',
      ],
      initialIndex: 1,
    });
    fireEvent.click(screen.getByRole('button', { name: 'Census' }));
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));

    expect(screen.getByLabelText('Current URL')).toHaveTextContent('source=previous');
  });

  it('creates an admission with backend IDs and reloads the live list', async () => {
    const newAdmission = {
      id: 'admission-new',
      patientId: 'patient-new',
      admissionNumber: 'IPD-NEW',
      reason: 'Observation',
      admittedAt: '2026-04-15T10:00:00Z',
      status: 'ADMITTED',
    };
    fetchAllBeds.mockResolvedValue({
      content: [
        {
          id: 'bed-new',
          wardId: 'ward-new',
          roomId: 'room-new',
          wardName: 'North Ward',
          roomNumber: '101',
          bedNumber: 'N-01',
          status: 'AVAILABLE',
        },
      ],
      totalElements: 1,
      totalPages: 1,
    });
    fetchAllAdmissions
      .mockResolvedValueOnce({ content: [], totalElements: 0, totalPages: 0 })
      .mockResolvedValueOnce({ content: [newAdmission], totalElements: 1, totalPages: 1 });
    fetchAvailableBeds.mockResolvedValue([
      {
        id: 'bed-new',
        wardId: 'ward-new',
        roomId: 'room-new',
        wardName: 'North Ward',
        roomNumber: '101',
        bedNumber: 'N-01',
        status: 'AVAILABLE',
      },
    ]);
    searchPatients.mockResolvedValue([
      { id: 'patient-new', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-NEW' },
    ]);
    fetchPatient.mockResolvedValue({
      id: 'patient-new',
      firstName: 'Asha',
      lastName: 'Verma',
      uhid: 'UH-NEW',
    });
    fetchActiveBedAssignment.mockResolvedValue({
      id: 'assignment-new',
      admissionId: 'admission-new',
      bedId: 'bed-new',
      status: 'ACTIVE',
    });
    createAdmission.mockResolvedValue(newAdmission);

    renderIPDManagement('/ipd-management?ipdSection=admissions');
    fireEvent.click(screen.getByRole('button', { name: /New admission/ }));
    fireEvent.change(await screen.findByLabelText('Search patient'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-NEW/ }));
    await selectIPDOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectIPDOption('Ward', 'North Ward');
    await selectIPDOption('Room', 'Room 101');
    await selectIPDOption('Available bed', 'Bed N-01');
    await screen.findByText(/2400 INR \/ day/);
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm admission' }));

    await waitFor(() =>
      expect(createAdmission).toHaveBeenCalledWith(
        expect.objectContaining({
          patientId: 'patient-new',
          admissionTypeCode: 'EMERGENCY',
          bedId: 'bed-new',
          reason: 'Observation',
        }),
        'RECEPTIONIST'
      )
    );
    expect(createAdmission.mock.calls[0][0]).not.toHaveProperty('admissionTypeId');
    expect(await screen.findByText('Admission created successfully.')).toBeInTheDocument();
    expect(screen.getByRole('dialog', { name: 'New IPD admission' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Done' }));
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'New IPD admission' })).not.toBeInTheDocument()
    );
    expect(await screen.findByText('Asha Verma')).toBeInTheDocument();
    await waitFor(() => expect(fetchAllAdmissions).toHaveBeenCalledTimes(2));
  });

  it('submits a real transfer and reloads the current assignment', async () => {
    const { admission, assignment } = loadAdmissionFixture();
    fetchAvailableBeds.mockResolvedValue([
      {
        id: 'bed-b',
        wardId: 'ward-b',
        wardName: 'South Ward',
        roomId: 'room-b',
        roomNumber: '202',
        bedNumber: 'B-01',
        status: 'AVAILABLE',
      },
    ]);
    fetchAdmissions.mockResolvedValue([admission]);
    fetchAllAdmissions.mockResolvedValue({
      content: [{ ...admission, balance: 2400 }],
      totalElements: 1,
      totalPages: 1,
    });
    let assignmentCalls = 0;
    fetchActiveBedAssignment.mockImplementation(async () => {
      assignmentCalls += 1;
      return assignmentCalls < 4
        ? assignment
        : { ...assignment, id: 'assignment-next', bedId: 'bed-b' };
    });
    transferBed.mockResolvedValue({ id: 'assignment-next', bedId: 'bed-b', status: 'ACTIVE' });

    renderIPDManagement('/ipd-management?ipdSection=admissions');
    fireEvent.click(await screen.getByRole('button', { name: 'Transfer' }));
    fireEvent.change(screen.getByLabelText('Search patient'), {
      target: { value: 'Nila' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Nila Shah.*UHID-1001/ }));
    await screen.findByLabelText('Active admission (Auto-filled)');
    fireEvent.change(await screen.findByLabelText('Ward'), {
      target: { value: 'ward-b' },
    });
    await screen.findByRole('option', { name: 'Room 202' });
    fireEvent.change(screen.getByLabelText('Room'), {
      target: { value: 'room-b' },
    });
    await screen.findByRole('option', { name: 'Bed B-01' });
    fireEvent.change(screen.getByLabelText('Bed'), {
      target: { value: 'bed-b' },
    });
    await waitFor(() =>
      expect(fetchEffectiveBedPricing).toHaveBeenCalledWith('bed-b', 'RECEPTIONIST')
    );
    fireEvent.click(screen.getByRole('radio', { name: 'Pay Later' }));
    fireEvent.change(screen.getByLabelText('Transfer reason'), {
      target: { value: 'Clinical requirement' },
    });
    await waitFor(() =>
      expect(screen.getByRole('region', { name: 'Transfer bed' })).toHaveTextContent('2400')
    );
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    await waitFor(() =>
      expect(transferBed).toHaveBeenCalledWith(
        'admission-a',
        {
          bedId: 'bed-b',
          reason: 'Clinical requirement',
          paymentChoice: 'PAY_LATER',
        },
        'RECEPTIONIST'
      )
    );
    await waitFor(() => expect(fetchAllAdmissions).toHaveBeenCalledTimes(2));
    expect(await screen.findByText(/B-01/)).toBeInTheDocument();
  });

  it('opens an empty discharge form from the header action', async () => {
    const { admission } = loadAdmissionFixture();
    fetchAdmissions.mockResolvedValue([admission]);
    fetchDischargeWorkflow
      .mockRejectedValueOnce(new Error('Discharge not found.'))
      .mockResolvedValueOnce({
        discharge: { id: 'discharge-draft' },
        medicalClearance: { status: 'PENDING' },
        billingClearance: { status: 'BILLING_PENDING' },
        finalizationEligible: false,
      });
    const onToast = vi.fn();

    renderIPDManagement('/ipd-management?ipdSection=admissions', {
      componentProps: { onToast },
    });

    fireEvent.click(await screen.getByRole('button', { name: 'Discharge' }));
    expect(await screen.findByLabelText('Search patient')).toHaveValue('');
    expect(screen.getByLabelText('Active admission (Auto-filled)')).toHaveValue('');
  });

  it.each(['not valid JSON', '{"version":1,"beds":[],"admissions":[],"discharges":[]}'])(
    'does not expose demo records in census when session storage is invalid: %s',
    async (corruptedData) => {
      const warning = vi.spyOn(console, 'warn').mockImplementation(() => {});
      sessionStorage.setItem(STORAGE_KEY, corruptedData);

      renderIPDManagement('/ipd-management?ipdSection=census');

      expect(warning).toHaveBeenCalled();
      expect(
        await screen.findByText('No IPD census records were returned by the hospital.')
      ).toBeInTheDocument();
      expect(screen.queryByText('Aarav Sharma')).not.toBeInTheDocument();
      expect(getStoredDemoState().beds).toHaveLength(12);
      expect(getStoredDemoState().admissions).toHaveLength(6);
    }
  );

  it('renders patient assignment, raw status, and backend totals', async () => {
    fetchAllBeds.mockResolvedValue({
      content: [
        {
          id: 'bed-a',
          wardId: 'ward-a',
          roomId: 'room-a',
          bedNumber: 'A-01',
          bedType: 'STANDARD',
          status: 'OCCUPIED',
        },
        {
          id: 'bed-b',
          wardId: 'ward-b',
          roomId: 'room-b',
          bedNumber: 'B-01',
          bedType: 'PRIVATE',
          status: 'CLEANING',
        },
      ],
      totalElements: 2,
      totalPages: 1,
    });
    fetchAllAdmissions.mockResolvedValue({
      content: [
        {
          id: 'admission-a',
          patientId: 'patient-a',
          admissionNumber: 'IPD-1001',
          admittedAt: '2026-04-15T10:00:00Z',
          status: 'ADMITTED',
        },
      ],
      totalElements: 37,
      totalPages: 1,
    });
    fetchPatient.mockResolvedValue({
      id: 'patient-a',
      firstName: 'Nila',
      lastName: 'Shah',
      uhid: 'UHID-1001',
    });
    fetchActiveBedAssignment.mockResolvedValue({
      id: 'assignment-a',
      admissionId: 'admission-a',
      bedId: 'bed-a',
      assignedAt: '2026-04-15T10:05:00Z',
      status: 'ACTIVE',
    });
    listWards.mockResolvedValue([
      { id: 'ward-a', name: 'North Ward', wardType: 'GENERAL' },
      { id: 'ward-b', name: 'South Ward', wardType: 'SURGICAL' },
    ]);
    listRooms.mockResolvedValue([
      { id: 'room-a', wardId: 'ward-a', roomNumber: '101', roomType: 'GENERAL' },
      { id: 'room-b', wardId: 'ward-b', roomNumber: '101', roomType: 'PRIVATE' },
    ]);

    const view = renderIPDManagement('/ipd-management?ipdSection=census');

    expect(await screen.findByText('Nila Shah')).toBeInTheDocument();
    expect(screen.getByText('UHID-1001')).toBeInTheDocument();
    expect(screen.getByText('IPD-1001')).toBeInTheDocument();
    expect(screen.queryByText('Admission ID')).not.toBeInTheDocument();
    expect(screen.queryByText('admission-a')).not.toBeInTheDocument();
    expect(screen.queryByText('Assignment ID')).not.toBeInTheDocument();
    expect(screen.queryByText('assignment-a')).not.toBeInTheDocument();
    expect(screen.queryByText('Current bed assignment')).not.toBeInTheDocument();
    expect(screen.queryByText('Assigned at')).not.toBeInTheDocument();
    expect(screen.getAllByText(/2026/).length).toBeGreaterThan(0);
    expect(screen.queryByText(/North Ward → GENERAL → Room 101/)).not.toBeInTheDocument();
    expect(screen.getAllByText('North Ward').length).toBeGreaterThan(0);
    expect(screen.getByText('STANDARD')).toBeInTheDocument();
    expect(screen.getAllByText('CLEANING').length).toBeGreaterThan(0);
    expect(getKpiValues(view.container)).toEqual(['1', '0', '37', '2']);
    expect(fetchAllBeds).toHaveBeenCalledTimes(1);
    expect(fetchAllAdmissions).toHaveBeenCalledWith(
      'RECEPTIONIST',
      'ADMITTED',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );

    fireEvent.click(screen.getByRole('button', { name: 'Rooms' }));
    await waitFor(() => {
      expect(screen.getAllByRole('heading', { name: 'Room 101' })).toHaveLength(2);
    });
    expect(screen.getAllByText('GENERAL').length).toBeGreaterThan(0);
    expect(screen.getAllByText('PRIVATE').length).toBeGreaterThan(0);
  });

  it('shows an empty census when the API returns no records', async () => {
    renderIPDManagement('/ipd-management?ipdSection=census');

    expect(
      await screen.findByText('No IPD census records were returned by the hospital.')
    ).toBeInTheDocument();
    expect(screen.queryByText('Aarav Sharma')).not.toBeInTheDocument();
    expect(getKpiValues(document.body)).toEqual(['0', '0', '0', '0']);
  });

  it('allows the IPD header actions to wrap within the available width', async () => {
    renderIPDManagement('/ipd-management?ipdSection=census');

    await screen.findByText('No IPD census records were returned by the hospital.');

    const actions = document.querySelector('.ipd-header-actions');
    expect(actions).toHaveClass('ipd-header-actions--wrap');
    expect(actions).toContainElement(screen.getByRole('button', { name: 'Discharge' }));
    expect(actions).toContainElement(screen.getByRole('button', { name: 'Transfer' }));
  });

  it('shows API errors and retries without falling back to demo records', async () => {
    fetchAllBeds
      .mockRejectedValueOnce(new Error('Census API unavailable'))
      .mockResolvedValueOnce({ content: [], totalElements: 0, totalPages: 0 });
    renderIPDManagement('/ipd-management?ipdSection=census');

    expect(await screen.findByRole('alert')).toHaveTextContent('Census API unavailable');
    expect(screen.queryByText('Aarav Sharma')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Retry census' }));

    expect(
      await screen.findByText('No IPD census records were returned by the hospital.')
    ).toBeInTheDocument();
    expect(fetchAllBeds).toHaveBeenCalledTimes(2);
  });

  it('opens the discharge and transfer forms from the header', async () => {
    renderIPDManagement('/ipd-management?tenant=demo&ipdSection=census');
    await screen.findByText('No IPD census records were returned by the hospital.');

    expect(screen.queryByRole('button', { name: 'Refresh census' })).not.toBeInTheDocument();
    for (const action of ['New admission', 'Discharge', 'Transfer']) {
      expect(screen.getByRole('button', { name: action })).toHaveClass('ipd-header-action-pill');
    }
    fireEvent.click(screen.getByRole('button', { name: 'Discharge' }));
    const dischargeDialog = await screen.findByRole('dialog', { name: 'Discharge patient' });
    expect(dischargeDialog).toHaveClass('ipd-admission-drawer');
    expect(within(dischargeDialog).getByRole('button', { name: 'Cancel' })).toBeInTheDocument();
    expect(screen.getByLabelText('Search patient')).toBeInTheDocument();
    expect(screen.getByLabelText('Current URL')).toHaveTextContent(
      '/ipd-management?tenant=demo&ipdSection=census'
    );
    fireEvent.click(screen.getByRole('button', { name: 'Close' }));

    const { admission } = loadAdmissionFixture();
    fetchAdmissions.mockResolvedValue([admission]);
    searchPatients.mockResolvedValue([
      {
        id: admission.patientId,
        firstName: 'Nila',
        lastName: 'Shah',
        uhid: 'UHID-1001',
      },
    ]);
    fireEvent.click(screen.getByRole('button', { name: 'Transfer' }));
    const transferDialog = await screen.findByRole('dialog', { name: 'Transfer bed' });
    expect(transferDialog).toHaveClass('ipd-admission-drawer');
    expect(await screen.findByLabelText('Search patient')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Nila' } });
    fireEvent.click(await screen.findByRole('option', { name: /Nila Shah.*UHID-1001/ }));
    expect(await screen.findByLabelText('Active admission (Auto-filled)')).toHaveValue('IPD-1001');
    expect(screen.getByLabelText('Current URL')).toHaveTextContent(
      '/ipd-management?tenant=demo&ipdSection=census'
    );
  });

  it('keeps Discharge and Transfer visible without their permissions', async () => {
    renderIPDManagement('/ipd-management?ipdSection=census', {
      componentProps: { canDischarge: false, canTransfer: false, canViewDischarges: false },
    });

    await screen.findByText('No IPD census records were returned by the hospital.');
    expect(screen.getByRole('button', { name: 'Discharge' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Transfer' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Discharge' })).toHaveAttribute(
      'title',
      'IPD discharge permission is required.'
    );
    expect(screen.getByRole('button', { name: 'Transfer' })).toHaveAttribute(
      'title',
      'IPD bed transfer permission is required.'
    );
  });

  it('shows both IPD header actions for a Receptionist without action grants', async () => {
    loadAdmissionFixture();
    renderIPDManagement('/ipd-management?ipdSection=admissions', {
      componentProps: {
        sessionRole: 'RECEPTIONIST',
        canTransfer: false,
        canDischarge: false,
        canViewDischarges: false,
      },
    });

    expect(screen.getByRole('button', { name: 'Transfer' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Discharge' })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Discharge' }));
    expect(await screen.findByLabelText('Search patient')).toBeInTheDocument();
  });

  it.each([
    ['RECEPTIONIST', true, true, true],
    ['RECEPTIONIST', true, false, false],
    ['HOSPITAL_ADMIN', false, false, false],
    ['HOSPITAL_OWNER', true, true, false],
    ['DOCTOR', true, true, false],
    ['SUPER_ADMIN', true, true, false],
  ])(
    'gates New Admission for %s by role and both permissions',
    (sessionRole, canAdmit, canAssignBed, visible) => {
      renderIPDManagement('/ipd-management?ipdSection=admissions', {
        componentProps: {
          sessionRole,
          canAdmit,
          canAssignBed,
          canTransfer: false,
          canDischarge: false,
          canViewDischarges: false,
        },
      });

      expect(Boolean(screen.queryByRole('button', { name: /New admission/ }))).toBe(visible);
    }
  );

  it('keeps the admissions view unavailable to a Hospital Owner', () => {
    renderIPDManagement('/ipd-management?ipdSection=admissions', {
      componentProps: {
        sessionRole: 'HOSPITAL_OWNER',
        canAdmit: true,
        canTransfer: true,
        canDischarge: false,
        canViewDischarges: false,
      },
    });

    expectActiveTab('Census');
  });

  it('does not request or display patient identifiers without permission', async () => {
    fetchAllBeds.mockResolvedValue({
      content: [
        {
          id: 'bed-a',
          wardId: 'ward-a',
          roomId: 'room-a',
          bedNumber: 'A-01',
          bedType: 'STANDARD',
          status: 'OCCUPIED',
        },
      ],
      totalElements: 1,
      totalPages: 1,
    });
    fetchAllAdmissions.mockResolvedValue({
      content: [
        {
          id: 'admission-a',
          patientId: 'patient-a',
          admissionNumber: 'IPD-1001',
          status: 'ADMITTED',
        },
      ],
      totalElements: 1,
      totalPages: 1,
    });
    fetchActiveBedAssignment.mockResolvedValue({
      id: 'assignment-a',
      bedId: 'bed-a',
    });
    listWards.mockResolvedValue([{ id: 'ward-a', name: 'North Ward' }]);
    listRooms.mockResolvedValue([
      { id: 'room-a', wardId: 'ward-a', roomNumber: '101', roomType: 'GENERAL' },
    ]);
    renderIPDManagement('/ipd-management?ipdSection=census', {
      componentProps: { canViewPatientIdentifiers: false },
    });

    expect(await screen.findAllByText('Restricted')).toHaveLength(2);
    expect(fetchPatient).not.toHaveBeenCalled();
  });

  it('does not let saved demo records override live backend admissions', async () => {
    const firstRender = renderIPDManagement('/ipd-management?ipdSection=admissions');
    const savedState = getStoredDemoState();
    savedState.admissions[0].patientName = 'Restored Demo Patient';
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(savedState));
    firstRender.unmount();

    loadAdmissionFixture();
    renderIPDManagement('/ipd-management?ipdSection=admissions');

    expect(await screen.findByText('Nila Shah')).toBeInTheDocument();
    expect(screen.queryByText('Restored Demo Patient')).not.toBeInTheDocument();
  });

  it('shows admissions API failure and retry without fictional admissions', async () => {
    fetchAllAdmissions
      .mockRejectedValueOnce(new Error('Admissions API unavailable'))
      .mockResolvedValueOnce({ content: [], totalElements: 0, totalPages: 0 });
    renderIPDManagement('/ipd-management?ipdSection=admissions');

    expect(await screen.findByRole('alert')).toHaveTextContent('Admissions API unavailable');
    expect(screen.queryByText('Aarav Sharma')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Retry admissions' }));

    expect(
      await screen.findByText('No active IPD admissions were returned by the hospital.')
    ).toBeInTheDocument();
  });
});

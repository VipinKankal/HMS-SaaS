import { Suspense } from 'react';
import userEvent from '@testing-library/user-event';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor } from '@testing-library/react';
import { Outlet, useLocation, RouterProvider, createMemoryRouter } from 'react-router-dom';

import { hospitalOwnerRoutes } from './index';
import { HOSPITAL_OWNER_BASE_PATH, HOSPITAL_OWNER_ROUTE_PATHS } from './paths';

const routeMocks = vi.hoisted(() => ({
  doctorFeeApi: {
    branches: vi.fn(),
    list: vi.fn(),
    drafts: vi.fn(),
    draft: vi.fn(),
    saveDraft: vi.fn(),
    updateDraft: vi.fn(),
    deactivate: vi.fn(),
    preview: vi.fn(),
    publish: vi.fn(),
    history: vi.fn(),
  },
  ipdPricingApi: { list: vi.fn(), preview: vi.fn(), publish: vi.fn(), history: vi.fn() },
  laboratoryPricingApi: { list: vi.fn(), preview: vi.fn(), publish: vi.fn(), history: vi.fn() },
  radiologyPricingApi: { list: vi.fn(), preview: vi.fn(), publish: vi.fn(), history: vi.fn() },
  wardRoomBedApi: {
    branches: vi.fn(),
    list: vi.fn(),
    preview: vi.fn(),
    publish: vi.fn(),
    history: vi.fn(),
  },
  ownerManagementApi: { branches: vi.fn(), doctors: vi.fn(), staff: vi.fn() },
  ownerOnboardingApi: { list: vi.fn(), decide: vi.fn() },
  ownerProfileApi: { get: vi.fn(), update: vi.fn(), changePassword: vi.fn() },
  doctorManagementApi: { getOverview: vi.fn() },
}));

vi.mock('../services/api/services-pricing/doctorFeeApi', () => ({
  doctorFeeApi: routeMocks.doctorFeeApi,
}));
vi.mock('../services/api/services-pricing/ipdPricingApi', () => ({
  ipdPricingApi: routeMocks.ipdPricingApi,
}));
vi.mock('../services/api/services-pricing/laboratoryPricingApi', () => ({
  laboratoryPricingApi: routeMocks.laboratoryPricingApi,
}));
vi.mock('../services/api/services-pricing/radiologyPricingApi', () => ({
  radiologyPricingApi: routeMocks.radiologyPricingApi,
}));
vi.mock('../services/api/services-pricing/wardRoomBedApi', () => ({
  wardRoomBedApi: routeMocks.wardRoomBedApi,
}));
vi.mock('../services/api/ownerManagementApi', () => ({
  ownerManagementApi: routeMocks.ownerManagementApi,
}));
vi.mock('../services/api/ownerOnboardingApi', () => ({
  ownerOnboardingApi: routeMocks.ownerOnboardingApi,
}));
vi.mock('../services/api/hospitalOwnerProfileApi', () => ({
  getHospitalOwnerProfile: routeMocks.ownerProfileApi.get,
  updateHospitalOwnerProfile: routeMocks.ownerProfileApi.update,
  changeHospitalOwnerPassword: routeMocks.ownerProfileApi.changePassword,
}));
vi.mock('../services/api/doctor-management/doctorManagementApi', () => ({
  doctorManagementApi: routeMocks.doctorManagementApi,
}));

const branches = [
  { id: 'branch-main', name: 'Main Branch' },
  { id: 'branch-west', name: 'Westside Branch' },
  { id: 'branch-city', name: 'City Center Branch' },
];

const liveStaff = [
  {
    id: 'staff-ananya',
    employeeCode: 'STF-201',
    firstName: 'Ananya',
    lastName: 'Rao',
    roleCodes: ['RECEPTIONIST'],
    branchIds: ['branch-main'],
    employmentStatus: 'ACTIVE',
    email: 'ananya.rao@example.test',
    departmentNames: 'Patient services',
    joiningDate: '12 Jun 2023',
  },
  {
    id: 'staff-meera',
    employeeCode: 'STF-202',
    firstName: 'Meera',
    lastName: 'Iyer',
    roleCodes: ['NURSE'],
    branchIds: ['branch-main'],
    employmentStatus: 'ACTIVE',
    departmentNames: 'General ward',
  },
  {
    id: 'staff-kabir',
    employeeCode: 'STF-203',
    firstName: 'Kabir',
    lastName: 'Shah',
    roleCodes: ['LABORATORY_STAFF'],
    branchIds: ['branch-main'],
    employmentStatus: 'ACTIVE',
    departmentNames: 'Clinical chemistry',
  },
  {
    id: 'staff-neha',
    employeeCode: 'STF-204',
    firstName: 'Neha',
    lastName: 'Kulkarni',
    roleCodes: ['RADIOLOGY_STAFF'],
    branchIds: ['branch-main'],
    employmentStatus: 'ON_LEAVE',
    departmentNames: 'Diagnostic imaging',
  },
  {
    id: 'staff-rohan',
    employeeCode: 'STF-205',
    firstName: 'Rohan',
    lastName: 'Desai',
    roleCodes: ['PHARMACIST'],
    branchIds: ['branch-west'],
    employmentStatus: 'ACTIVE',
    departmentNames: 'Pharmacy',
  },
  {
    id: 'staff-aditi',
    employeeCode: 'STF-206',
    firstName: 'Aditi',
    lastName: 'Nair',
    roleCodes: ['RECEPTIONIST'],
    branchIds: ['branch-city'],
    employmentStatus: 'INACTIVE',
    departmentNames: 'Outpatient services',
  },
];

let doctorFeeRecords;

function resetRouteApiMocks() {
  vi.clearAllMocks();
  doctorFeeRecords = [
    {
      id: 'doctor-mira',
      doctorId: 'doctor-mira',
      branchId: 'branch-main',
      name: 'Dr. Mira Shah',
      code: 'DOC-1121',
      category: 'Pediatrics',
      unit: 'Consultation',
      price: null,
      followUpFee: 500,
      status: 'Unpriced',
      baseVersionId: null,
      details: 'No current fee configured',
    },
    {
      id: 'doctor-aanya',
      doctorId: 'doctor-aanya',
      branchId: 'branch-main',
      name: 'Dr. Aanya Mehta',
      code: 'DOC-1042',
      category: 'Cardiology',
      unit: 'Consultation',
      price: 1200,
      followUpFee: 600,
      status: 'Priced',
      version: 'V3',
      baseVersionId: 'doctor-aanya-version-3',
    },
  ];

  routeMocks.doctorFeeApi.branches.mockResolvedValue(branches);
  routeMocks.doctorFeeApi.list.mockImplementation(async () => doctorFeeRecords);
  routeMocks.doctorFeeApi.drafts.mockResolvedValue([]);
  routeMocks.doctorFeeApi.preview.mockResolvedValue({
    valid: true,
    operationId: 'doctor-fee-preview-1',
  });
  routeMocks.doctorFeeApi.publish.mockImplementation(async () => {
    doctorFeeRecords = doctorFeeRecords.map((record) =>
      record.doctorId === 'doctor-mira' ? { ...record, price: 1600, status: 'Priced' } : record
    );
    return { published: true };
  });
  routeMocks.doctorFeeApi.history.mockResolvedValue([]);

  routeMocks.ipdPricingApi.list.mockResolvedValue([
    {
      id: 'ipd-general',
      serviceId: 'ipd-general',
      kind: 'IPD_PACKAGE',
      name: 'General Ward Admission',
      code: 'IPD-001',
      category: 'General',
      unit: 'Per admission',
      price: 9000,
      status: 'Priced',
      baseVersionId: 'ipd-general-version-3',
    },
  ]);
  routeMocks.ipdPricingApi.history.mockResolvedValue([]);
  routeMocks.ipdPricingApi.preview.mockResolvedValue({ valid: true, operationId: 'ipd-preview-1' });
  routeMocks.ipdPricingApi.publish.mockResolvedValue({ published: true });

  routeMocks.laboratoryPricingApi.list.mockResolvedValue([
    {
      id: 'lab-cbc',
      testId: 'lab-cbc',
      name: 'Complete Blood Count',
      code: 'LAB-001',
      category: 'Hematology',
      unit: 'Per test',
      price: 350,
      status: 'Priced',
      baseVersionId: 'lab-cbc-version-2',
    },
  ]);
  routeMocks.laboratoryPricingApi.history.mockResolvedValue([]);
  routeMocks.laboratoryPricingApi.preview.mockResolvedValue({
    valid: true,
    operationId: 'laboratory-preview-1',
  });
  routeMocks.laboratoryPricingApi.publish.mockResolvedValue({ published: true });

  routeMocks.radiologyPricingApi.list.mockResolvedValue([
    {
      id: 'radiology-chest-xray',
      procedureId: 'radiology-chest-xray',
      name: 'Chest X-ray, 2 views',
      code: 'RAD-021',
      category: 'X-ray',
      unit: 'Per procedure',
      price: 850,
      status: 'Priced',
      baseVersionId: 'radiology-xray-version-2',
    },
  ]);
  routeMocks.radiologyPricingApi.history.mockResolvedValue([]);
  routeMocks.radiologyPricingApi.preview.mockResolvedValue({
    valid: true,
    operationId: 'radiology-preview-1',
  });
  routeMocks.radiologyPricingApi.publish.mockResolvedValue({ published: true });

  routeMocks.wardRoomBedApi.branches.mockResolvedValue(branches);
  routeMocks.wardRoomBedApi.list.mockResolvedValue([
    {
      id: 'ward-general',
      serviceId: 'ward-general',
      kind: 'IPD_WARD',
      branchId: 'branch-main',
      wardId: 'ward-general',
      name: 'General Ward',
      code: 'WARD-GEN',
      category: 'GENERAL',
      unit: 'Location / category',
      price: null,
      status: 'Unpriced',
      setupStatus: 'SETUP_COMPLETED',
      operationalStatus: 'ACTIVE',
      roomCount: 1,
      bedCount: 1,
    },
    {
      id: 'room-102',
      serviceId: 'room-102',
      kind: 'IPD_ROOM',
      branchId: 'branch-main',
      wardId: 'ward-general',
      roomId: 'room-102',
      name: 'Room 102',
      code: 'ROOM-102',
      category: 'GENERAL',
      unit: 'Room per day',
      price: 2500,
      status: 'Priced',
      setupStatus: 'SETUP_COMPLETED',
      operationalStatus: 'ACTIVE',
      bedCount: 1,
    },
    {
      id: 'bed-102-a',
      serviceId: 'bed-102-a',
      kind: 'IPD_BED',
      branchId: 'branch-main',
      wardId: 'ward-general',
      roomId: 'room-102',
      name: 'Bed 102-A',
      code: 'BED-102-A',
      category: 'STANDARD',
      unit: 'Room per day',
      price: 2500,
      status: 'Priced',
      pricingReadiness: 'PRICE_READY',
      setupStatus: 'SETUP_COMPLETED',
      operationalStatus: 'AVAILABLE',
    },
  ]);
  routeMocks.wardRoomBedApi.history.mockResolvedValue([]);
  routeMocks.wardRoomBedApi.preview.mockResolvedValue({
    valid: true,
    operationId: 'ward-room-bed-preview-1',
  });
  routeMocks.wardRoomBedApi.publish.mockResolvedValue({ published: true });

  routeMocks.ownerManagementApi.branches.mockResolvedValue(branches);
  routeMocks.ownerManagementApi.staff.mockResolvedValue({ content: liveStaff });
  routeMocks.ownerManagementApi.doctors.mockResolvedValue([]);
  routeMocks.ownerOnboardingApi.list.mockResolvedValue([]);
  routeMocks.ownerProfileApi.get.mockResolvedValue({
    fullName: 'Arjun Khanna',
    email: 'arjun@example.test',
    mobile: '9876543210',
    accountId: 'owner-account-1',
    accountStatus: 'ACTIVE',
    role: 'Hospital Owner',
    hospitalId: 'hospital-1',
  });
  routeMocks.ownerProfileApi.update.mockImplementation(async (profile) => profile);
  routeMocks.doctorManagementApi.getOverview.mockResolvedValue({ doctors: [] });
}

function OwnerRouteShell() {
  const { pathname } = useLocation();

  return (
    <>
      <Suspense fallback={<div>Loading owner workspace</div>}>
        <Outlet />
      </Suspense>
      <output data-testid="current-path">{pathname}</output>
    </>
  );
}

function renderOwnerRoute(initialEntry) {
  const router = createMemoryRouter(
    [
      {
        path: HOSPITAL_OWNER_BASE_PATH,
        element: <OwnerRouteShell />,
        children: hospitalOwnerRoutes,
      },
      { path: '*', element: <div>Not found</div> },
    ],
    { initialEntries: [initialEntry] }
  );

  render(<RouterProvider router={router} />);
  return router;
}

describe('hospital owner routes', () => {
  beforeEach(resetRouteApiMocks);
  afterEach(cleanup);

  it('renders the owner workspace at the login redirect URL', async () => {
    renderOwnerRoute(HOSPITAL_OWNER_BASE_PATH);

    expect(
      await screen.findByRole('heading', { name: 'Doctor Management' }, { timeout: 5000 })
    ).toBeTruthy();
  }, 10000);

  it('opens the owner profile from the sidebar tab', async () => {
    const user = userEvent.setup();
    renderOwnerRoute(HOSPITAL_OWNER_BASE_PATH);

    await user.click(await screen.findByRole('button', { name: 'My Profile' }));

    expect(await screen.findByRole('heading', { name: 'My Profile' })).toBeTruthy();
    expect(screen.getByRole('heading', { name: 'Personal Information' })).toBeTruthy();
  });

  it('supports direct links and keeps navigation, URL, and workspace state in sync', async () => {
    const user = userEvent.setup();
    const router = renderOwnerRoute(
      `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.doctorFees}`
    );

    expect(await screen.findByRole('heading', { name: 'Doctor Consultation Fees' })).toBeTruthy();

    await user.click(await screen.findByRole('button', { name: 'Actions for Dr. Mira Shah' }));
    await user.click(screen.getByRole('menuitem', { name: 'Set price' }));
    await user.type(screen.getByPlaceholderText('Enter amount'), '1600');
    await user.type(
      screen.getByPlaceholderText('Add a reason for this change...'),
      'Owner approved fee update'
    );
    await user.click(screen.getByRole('button', { name: 'Review price' }));
    await user.click(
      screen.getByRole('checkbox', {
        name: 'I have reviewed and confirm these pricing details.',
      })
    );
    const listCallCountBeforePublish = routeMocks.doctorFeeApi.list.mock.calls.length;
    await user.click(screen.getByRole('button', { name: 'Confirm & save' }));

    expect(await screen.findByText(/pricing published successfully/)).toBeTruthy();
    expect(routeMocks.doctorFeeApi.preview).toHaveBeenCalledWith(
      expect.objectContaining({
        mode: 'INITIAL',
        rows: expect.arrayContaining([
          expect.objectContaining({
            doctorId: 'doctor-mira',
            branchId: 'branch-main',
            newFee: 1600,
            followUpFee: 500,
            baseVersionId: null,
            reason: 'Owner approved fee update',
          }),
        ]),
      })
    );
    expect(routeMocks.doctorFeeApi.publish).toHaveBeenCalledWith('doctor-fee-preview-1');
    await waitFor(() =>
      expect(routeMocks.doctorFeeApi.list).toHaveBeenCalledTimes(listCallCountBeforePublish + 1)
    );
    expect(routeMocks.doctorFeeApi.list).toHaveBeenLastCalledWith('branch-main');

    const sidebar = within(screen.getAllByRole('complementary')[0]);
    await user.click(sidebar.getByRole('button', { name: 'Laboratory pricing' }));
    expect(await screen.findByRole('heading', { name: 'Laboratory Service Pricing' })).toBeTruthy();
    await waitFor(() =>
      expect(router.state.location.pathname).toBe(
        `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.laboratoryPricing}`
      )
    );

    await user.click(sidebar.getByRole('button', { name: 'Doctor fees' }));
    expect(await screen.findByRole('heading', { name: 'Doctor Consultation Fees' })).toBeTruthy();
    expect(within(screen.getByRole('table')).getByText('₹1,600')).toBeTruthy();
  });

  it('shows a read-only staff directory with a working View profile action', async () => {
    const user = userEvent.setup();
    renderOwnerRoute(`${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.staffManagement}`);

    expect(await screen.findByRole('heading', { name: 'Staff Management' })).toBeTruthy();
    const table = screen.getByRole('table');
    expect(await within(table).findByText('Ananya Rao')).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Filter staff by role' }));
    await user.click(screen.getByRole('menuitem', { name: 'Lab technician' }));
    expect(within(table).getByText('Kabir Shah')).toBeTruthy();
    expect(within(table).queryByText('Ananya Rao')).toBeNull();
    await user.click(screen.getByRole('button', { name: 'Filter staff by role' }));
    await user.click(screen.getByRole('menuitem', { name: 'All roles' }));

    await user.click(screen.getByRole('button', { name: 'View Ananya Rao staff profile' }));

    const profile = screen.getByRole('dialog', { name: 'Staff profile' });
    expect(within(profile).getByText('Patient services')).toBeTruthy();
    expect(within(profile).getByText('Main Branch')).toBeTruthy();
    expect(within(profile).getByText('ananya.rao@example.test')).toBeTruthy();
    expect(within(profile).queryByRole('button', { name: /edit|remove/i })).toBeNull();
  });

  it('connects pricing modules to their views, details, history, and forms', async () => {
    const user = userEvent.setup();
    renderOwnerRoute(`${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.doctorFees}`);
    expect(
      await screen.findByRole('heading', { name: 'Doctor Consultation Fees' }, { timeout: 5000 })
    ).toBeTruthy();
    const sidebar = within((await screen.findAllByRole('complementary'))[0]);
    const pricingModules = [
      { name: 'Doctor fees', title: 'Doctor Consultation Fees', record: 'Dr. Aanya Mehta' },
      {
        name: 'Laboratory pricing',
        title: 'Laboratory Service Pricing',
        record: 'Complete Blood Count',
      },
      {
        name: 'Radiology pricing',
        title: 'Radiology Service Pricing',
        record: 'Chest X-ray, 2 views',
      },
      { name: 'IPD pricing', title: 'IPD Package Pricing', record: 'General Ward Admission' },
      {
        name: 'Ward / room / bed',
        title: 'Ward / Room / Bed Pricing',
        record: 'General Ward',
      },
    ];

    for (const module of pricingModules) {
      await user.click(sidebar.getByRole('button', { name: module.name }));
      expect(await screen.findByRole('heading', { name: module.title })).toBeTruthy();
      if (module.name === 'IPD pricing' || module.name === 'Ward / room / bed') {
        expect(screen.queryByRole('table')).toBeNull();
        if (module.name === 'Ward / room / bed') {
          await user.click(screen.getByRole('button', { name: /General Ward/ }));
          expect(await screen.findByText('Room 102')).toBeTruthy();
          expect(screen.getByText('Bed 102-A')).toBeTruthy();
          expect(screen.queryByRole('button', { name: 'Details', exact: true })).toBeNull();
          await user.click(screen.getByRole('button', { name: 'Price history' }));
          expect(await screen.findByRole('heading', { name: 'Price history' })).toBeTruthy();
          const closeButtons = screen.getAllByRole('button', { name: 'Close', exact: true });
          await user.click(closeButtons[closeButtons.length - 1]);
        } else {
          expect(await screen.findByText(module.record)).toBeTruthy();
          expect(screen.queryByRole('button', { name: 'Details', exact: true })).toBeNull();
          await user.click(screen.getByRole('button', { name: 'Price history' }));
          expect(await screen.findByRole('heading', { name: 'Price history' })).toBeTruthy();
          const closeButtons = screen.getAllByRole('button', { name: 'Close', exact: true });
          await user.click(closeButtons[closeButtons.length - 1]);
        }
        await user.click(screen.getByRole('button', { name: /^(Edit price|Set price)$/ }));
        expect(screen.getByPlaceholderText('Enter amount')).toBeTruthy();
        await user.click(screen.getByRole('button', { name: 'Cancel' }));
        continue;
      }

      const table = screen.getByRole('table');
      expect(await within(table).findByText(module.record)).toBeTruthy();

      await user.click(within(table).getAllByRole('button', { name: /^Actions for / })[0]);
      await user.click(screen.getByRole('menuitem', { name: 'Details' }));
      expect(await screen.findByText('Current price')).toBeTruthy();
      await user.click(screen.getByRole('button', { name: 'View price history' }));
      expect(await screen.findByRole('heading', { name: 'Price history' })).toBeTruthy();
      await user.click(screen.getByRole('button', { name: 'Close' }));
      await user.click(within(table).getAllByRole('button', { name: /^Actions for / })[0]);
      await user.click(screen.getByRole('menuitem', { name: 'Details' }));
      await user.click(screen.getByRole('button', { name: 'Close details' }));
      await user.click(within(table).getAllByRole('button', { name: /^Actions for / })[0]);
      await user.click(screen.getByRole('menuitem', { name: /^(Manage|Set price)$/ }));
      expect(screen.getByPlaceholderText('Enter amount')).toBeTruthy();
      await user.click(screen.getByRole('button', { name: 'Cancel' }));
    }
  }, 30000);

  it('declares valid nested paths without hash fragments or absolute child paths', () => {
    const childPaths = hospitalOwnerRoutes
      .filter((route) => route.path && route.path !== '*')
      .map((route) => route.path);

    expect(childPaths).toEqual(Object.values(HOSPITAL_OWNER_ROUTE_PATHS));
    expect(childPaths.every((path) => !path.startsWith('/') && !path.includes('#'))).toBe(true);
  });
});

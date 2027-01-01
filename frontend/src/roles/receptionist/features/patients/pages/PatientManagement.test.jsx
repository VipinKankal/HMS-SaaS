import '@testing-library/jest-dom/vitest';

import { useLocation, MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { PatientManagement } from './PatientManagement';
import {
  fetchGenderMasters,
  fetchPatientProfile,
  fetchPatientDirectory,
  fetchPatientRegistrationContext,
} from '../registry/lib/patients/service';

vi.mock('../registry/lib/patients/service', () => ({
  fetchGenderMasters: vi.fn(),
  fetchPatientDirectory: vi.fn(),
  fetchPatientProfile: vi.fn(),
  fetchPatientRegistrationContext: vi.fn(),
}));

function renderWithRouter(children, initialEntry = '/receptionist/patients') {
  return render(children, {
    wrapper: ({ children: routedChildren }) => (
      <MemoryRouter initialEntries={[initialEntry]}>{routedChildren}</MemoryRouter>
    ),
  });
}

function CurrentSearch() {
  const { search } = useLocation();
  return <output data-testid="current-search">{search}</output>;
}

describe('PatientManagement', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchGenderMasters.mockResolvedValue([{ id: 'female', name: 'Female' }]);
    fetchPatientRegistrationContext.mockResolvedValue({ timezone: 'Asia/Kolkata' });
  });

  afterEach(cleanup);

  it('searches the backend, trims the query, and restores the patient directory', async () => {
    fetchPatientDirectory.mockImplementation(({ query = '' } = {}) =>
      Promise.resolve({
        content: query
          ? [
              {
                id: 'patient-2',
                uhid: 'UHID000013',
                firstName: 'Search',
                lastName: 'Result',
                status: 'ACTIVE',
              },
            ]
          : [
              {
                id: 'patient-1',
                uhid: 'UHID000002',
                firstName: 'Aniket',
                lastName: 'Kankal',
                genderId: 'female',
                status: 'ACTIVE',
              },
            ],
        totalElements: 1,
        totalPages: 1,
      })
    );

    renderWithRouter(<PatientManagement />);
    expect(await screen.findByText('Aniket Kankal')).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Age / Gender' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Registration' })).toBeInTheDocument();
    const patientRow = screen.getByRole('row', { name: /Aniket Kankal/ });
    expect(patientRow).toHaveTextContent('— · Female');
    const statusDot = within(patientRow).getByRole('img', { name: 'Active status' });
    const statusCell = statusDot.closest('td');
    expect(statusCell).toHaveTextContent('Standard');
    expect(statusCell).not.toHaveTextContent('Active');

    const search = screen.getByRole('textbox', { name: 'Search patient records' });
    fireEvent.change(search, { target: { value: '  uhid000013  ' } });
    expect(await screen.findByText('Search Result')).toBeInTheDocument();
    await waitFor(() =>
      expect(fetchPatientDirectory).toHaveBeenLastCalledWith({
        query: 'uhid000013',
        registrationMode: '',
        page: 0,
        size: 8,
        sort: ['createdAt,desc', 'id,desc'],
        signal: expect.any(AbortSignal),
      })
    );

    fireEvent.click(screen.getByRole('button', { name: 'Clear search' }));
    expect(await screen.findByText('Aniket Kankal')).toBeInTheDocument();
  });

  it('contains the patient table in a horizontally scrollable wrapper', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [
        {
          id: 'patient-1',
          uhid: 'UHID000001',
          firstName: 'Test',
          lastName: 'Patient',
          status: 'ACTIVE',
        },
      ],
      totalElements: 24,
      totalPages: 3,
    });

    renderWithRouter(<PatientManagement />);

    const table = await screen.findByRole('table');
    await screen.findByText('Test Patient');
    expect(table.parentElement).toHaveClass('patient-records-table-scroll');
    expect(table).toHaveClass('patient-records-table');
    const pagination = screen.getByRole('navigation', { name: 'Patient records pagination' });
    expect(pagination).toHaveClass('patient-records-pagination-controls');
    expect(pagination.parentElement).toHaveClass('patient-records-pagination');
  });

  it('routes standard and emergency registration actions to their handlers', async () => {
    fetchPatientDirectory.mockResolvedValue({ content: [], totalElements: 0 });
    const onNewPatient = vi.fn();
    const onEmergencyRegistration = vi.fn();
    renderWithRouter(
      <PatientManagement
        onNewPatient={onNewPatient}
        onEmergencyRegistration={onEmergencyRegistration}
      />
    );

    fireEvent.click(screen.getByRole('button', { name: 'New patient' }));
    fireEvent.click(screen.getByRole('button', { name: 'Emergency registration' }));

    expect(onNewPatient).toHaveBeenCalledOnce();
    expect(onEmergencyRegistration).toHaveBeenCalledOnce();
  });

  it('opens a backend patient profile and notifies the route owner', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [
        {
          id: 'patient-1',
          uhid: 'UHID000002',
          firstName: 'Aniket',
          lastName: 'Kankal',
          status: 'ACTIVE',
        },
      ],
      totalElements: 1,
    });
    fetchPatientProfile.mockResolvedValue({
      patient: {
        id: 'patient-1',
        uhid: 'UHID000002',
        firstName: 'Aniket',
        lastName: 'Kankal',
        status: 'ACTIVE',
        genderId: 'female',
      },
      genders: [{ id: 'female', name: 'Female' }],
      bloodGroups: [],
      contacts: [],
      identifiers: [],
    });
    const onProfileOpened = vi.fn();

    renderWithRouter(<PatientManagement onProfileOpened={onProfileOpened} />);
    fireEvent.click(await screen.findByRole('button', { name: 'View record for Aniket Kankal' }));

    expect(onProfileOpened).toHaveBeenCalledWith('patient-1');
    expect(await screen.findByRole('dialog')).toBeInTheDocument();
  });

  it('resets to the first backend page after searching', async () => {
    fetchPatientDirectory.mockImplementation(({ page = 0, query = '' } = {}) =>
      Promise.resolve({
        content: [
          {
            id: `patient-${page}`,
            uhid: `UHID00000${page}`,
            firstName: query ? 'Search' : 'Page',
            lastName: `${page}`,
            status: 'ACTIVE',
          },
        ],
        totalElements: query ? 1 : 16,
        totalPages: query ? 1 : 2,
      })
    );

    renderWithRouter(<PatientManagement />);
    expect(await screen.findByText('Page 0')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Page 2' }));
    expect(await screen.findByText('Page 1')).toBeInTheDocument();
    fireEvent.change(screen.getByRole('textbox', { name: 'Search patient records' }), {
      target: { value: 'UHID000013' },
    });
    expect(await screen.findByText('Search 0')).toBeInTheDocument();
    await waitFor(() =>
      expect(fetchPatientDirectory).toHaveBeenLastCalledWith({
        query: 'UHID000013',
        registrationMode: '',
        page: 0,
        size: 8,
        sort: ['createdAt,desc', 'id,desc'],
        signal: expect.any(AbortSignal),
      })
    );
  });

  it('preserves stable UHID values across backend pages', async () => {
    fetchPatientDirectory.mockImplementation(({ page = 0 } = {}) =>
      Promise.resolve({
        content: Array.from({ length: 8 }, (_, index) => ({
          id: `patient-${page}-${index}`,
          uhid: `UHID000${page * 8 + index + 1}`,
          firstName: `Patient${page}-${index}`,
          status: 'ACTIVE',
        })),
        totalElements: 16,
        totalPages: 2,
      })
    );

    renderWithRouter(<PatientManagement />);
    await screen.findByText('Patient0-0');
    expect(screen.getByText('UHID0001')).toBeInTheDocument();
    expect(screen.getByText('UHID0008')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Page 2' }));
    await screen.findByText('Patient1-0');
    expect(screen.getByText('UHID0009')).toBeInTheDocument();
    expect(screen.getByText('UHID00016')).toBeInTheDocument();
  });

  it('returns to page one after registration refresh and places the newest patient at row one', async () => {
    fetchPatientDirectory.mockImplementation(({ page = 0 } = {}) => {
      const newest = fetchPatientDirectory.mock.calls.length > 2;
      const rowName = newest && page === 0 ? 'Newest Patient' : `Page ${page} Patient`;
      return Promise.resolve({
        content: [{ id: `patient-${page}-${newest}`, uhid: 'UHID-NEWEST', firstName: rowName, status: 'ACTIVE' }],
        totalElements: 16,
        totalPages: 2,
      });
    });

    const view = renderWithRouter(<PatientManagement refreshKey={0} />);
    await screen.findByText('Page 0 Patient');
    fireEvent.click(screen.getByRole('button', { name: 'Page 2' }));
    await screen.findByText('Page 1 Patient');

    view.rerender(<PatientManagement refreshKey={1} />);
    const newest = await screen.findByText('Newest Patient');
    const row = newest.closest('tr');
    expect(row).toHaveTextContent('UHID-NEWEST');
    expect(fetchPatientDirectory).toHaveBeenLastCalledWith(expect.objectContaining({
      page: 0,
      sort: ['createdAt,desc', 'id,desc'],
    }));
  });

  it('marks the registered patient as recent after refresh without marking older seeded rows', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [
        { id: 'created-42', uhid: 'UHID000042', firstName: 'Recently Registered', lastName: 'Patient', status: 'ACTIVE' },
        { id: 'seed-12', uhid: 'UHID000012', firstName: 'Older Seeded', lastName: 'Patient', createdAt: '2025-01-01T00:00:00Z', status: 'ACTIVE' },
      ],
      totalElements: 2,
      totalPages: 1,
      totalCount: 2,
      standardCount: 2,
      emergencyCount: 0,
    });

    const view = renderWithRouter(<PatientManagement refreshKey={0} newlyCreatedIds={new Set()} />);
    await screen.findByText('Recently Registered Patient');
    view.rerender(<PatientManagement refreshKey={1} newlyCreatedIds={new Set(['created-42'])} />);

    const recentRow = (await screen.findByText('Recently Registered Patient')).closest('tr');
    const oldRow = screen.getByText('Older Seeded Patient').closest('tr');
    expect(recentRow).toHaveClass('patient-row--recent');
    expect(within(recentRow).getByText('New')).toBeInTheDocument();
    expect(oldRow).not.toHaveClass('patient-row--recent');
    expect(within(oldRow).queryByText('New')).not.toBeInTheDocument();
  });

  it('renders a formatted last visit date with a full timestamp tooltip and a dash when absent', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [
        { id: 'visited-1', uhid: 'UHID-V1', firstName: 'Visited', lastName: 'Patient', lastVisitAt: '2026-12-18T10:30:00Z', status: 'ACTIVE' },
        { id: 'never-visited', uhid: 'UHID-N1', firstName: 'No Visit', lastName: 'Patient', lastVisitAt: null, status: 'ACTIVE' },
      ],
      totalElements: 2,
      totalPages: 1,
      totalCount: 2,
      standardCount: 2,
      emergencyCount: 0,
    });

    renderWithRouter(<PatientManagement />);
    await screen.findByText('Visited Patient');
    const dateCell = screen.getByTitle(/18 Dec 2026/);
    expect(dateCell).toHaveTextContent('18 Dec 2026');
    expect(dateCell).toHaveAttribute('title', expect.stringMatching(/\d{2}:\d{2}:\d{2}/));
    const noVisitRow = screen.getByText('No Visit Patient').closest('tr');
    expect(within(noVisitRow).getAllByRole('cell')[5]).toHaveTextContent('\u2014');
  });

  it('filters by registration mode, resets pagination, and syncs the URL and active badge', async () => {
    fetchPatientDirectory.mockImplementation(({ registrationMode = '', page = 0 } = {}) => {
      const content = registrationMode === 'EMERGENCY'
        ? [{ id: 'emergency-1', uhid: 'UHID000012', firstName: 'Emergency', lastName: 'Patient', registrationMode: 'EMERGENCY', status: 'ACTIVE' }]
        : registrationMode === 'STANDARD'
          ? [{ id: 'standard-1', uhid: 'UHID-S1', firstName: 'Standard', lastName: 'Patient', registrationMode: 'STANDARD', status: 'ACTIVE' }]
            : [{ id: `all-${page}`, uhid: `UHID-A${page}`, firstName: 'All', lastName: `Page ${page}`, status: 'ACTIVE' }];
      return Promise.resolve({
          content,
          totalElements: registrationMode ? content.length : 16,
          filteredTotalElements: registrationMode ? content.length : 16,
          totalPages: registrationMode ? 1 : 2,
          totalCount: 11,
          standardCount: 7,
          emergencyCount: 4,
      });
    });

    renderWithRouter(<><PatientManagement /><CurrentSearch /></>);
    expect(await screen.findByText('All Page 0')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Page 2' }));
    expect(await screen.findByText('All Page 1')).toBeInTheDocument();

    const filterButton = screen.getByRole('button', { name: 'Filter patients' });
    expect(filterButton.closest('.patient-search')).toBeNull();
    fireEvent.click(filterButton);
    const popover = screen.getByRole('dialog', { name: 'Patient filters' });
    expect(within(popover).getByRole('radio', { name: /^All/ })).toBeChecked();
    expect(within(popover).getByText('11')).toBeInTheDocument();
    expect(within(popover).getByText('07')).toBeInTheDocument();
    expect(within(popover).getByText('04')).toBeInTheDocument();
    fireEvent.click(within(popover).getByRole('radio', { name: /^Emergency/ }));
    expect(await screen.findByText('Emergency Patient')).toBeInTheDocument();
    expect(screen.getByText('UHID000012')).toBeInTheDocument();
    expect(screen.queryByText('Standard Patient')).not.toBeInTheDocument();
    expect(filterButton).toHaveAttribute('aria-expanded', 'false');
    expect(filterButton.querySelector('.patient-filter-active-indicator')).toBeInTheDocument();
    expect(fetchPatientDirectory).toHaveBeenLastCalledWith(expect.objectContaining({
      registrationMode: 'EMERGENCY', page: 0,
    }));
    expect(screen.getByTestId('current-search')).toHaveTextContent('registrationMode=EMERGENCY');

    fireEvent.click(filterButton);
    expect(within(screen.getByRole('dialog', { name: 'Patient filters' })).getByText('04 records')).toBeInTheDocument();
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('radio', { name: /^Standard/ }));
    expect(await screen.findByText('Standard Patient')).toBeInTheDocument();
    expect(fetchPatientDirectory).toHaveBeenLastCalledWith(expect.objectContaining({
      registrationMode: 'STANDARD', page: 0,
    }));
    expect(screen.getByTestId('current-search')).toHaveTextContent('registrationMode=STANDARD');

    fireEvent.click(filterButton);
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Clear filters' }));
    expect(await screen.findByText('All Page 0')).toBeInTheDocument();
    await waitFor(() => expect(fetchPatientDirectory).toHaveBeenLastCalledWith(expect.objectContaining({
      registrationMode: '', page: 0,
    })));
    expect(filterButton.querySelector('.patient-filter-active-indicator')).not.toBeInTheDocument();
    expect(screen.getByTestId('current-search')).not.toHaveTextContent('registrationMode');
  });

  it('closes the filter popover on Escape and outside click, restoring focus on Escape', async () => {
    fetchPatientDirectory.mockResolvedValue({ content: [], totalElements: 0 });
    renderWithRouter(<PatientManagement />);
    await screen.findByText('No patient records yet');

    const filterButton = screen.getByRole('button', { name: 'Filter patients' });
    fireEvent.click(filterButton);
    expect(screen.getByRole('dialog', { name: 'Patient filters' })).toBeInTheDocument();
    fireEvent.keyDown(document, { key: 'Escape' });
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Patient filters' })).not.toBeInTheDocument());
    expect(document.activeElement).toBe(filterButton);

    fireEvent.click(filterButton);
    fireEvent.pointerDown(screen.getByRole('heading', { name: 'Patient records' }));
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Patient filters' })).not.toBeInTheDocument());
  });
});

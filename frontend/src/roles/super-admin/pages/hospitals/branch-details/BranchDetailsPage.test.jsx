import { screen, render } from '@testing-library/react';
import { it, vi, expect, describe, beforeEach } from 'vitest';
import { Route, Routes, MemoryRouter } from 'react-router-dom';

import { BranchDetailsPage } from './BranchDetailsPage';
import { apiFetch } from '../../../../../services/apiClient';

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../../../layouts/dashboard', () => ({ DashboardContent: ({ children }) => <main>{children}</main> }));

const response = (data) => ({ ok: true, json: async () => ({ data }) });

describe('BranchDetailsPage', () => {
  beforeEach(() => {
    apiFetch.mockReset();
  });

  it('loads the branch from its own endpoint and renders only BranchResponse fields', async () => {
    apiFetch
      .mockResolvedValueOnce(response({ id: 'hospital-1', name: 'Central Hospital' }))
      .mockResolvedValueOnce(response({
        id: 'branch-1',
        organizationId: 'hospital-1',
        name: 'Central Branch',
        code: 'CB-01',
        status: 'INACTIVE',
        phone: '9999999999',
        email: 'branch@example.com',
        addressLine1: '1 Main Road',
        timezone: 'Asia/Kolkata',
      }));

    render(
      <MemoryRouter initialEntries={['/super-admin/hospitals/hospital-1/branches/branch-1']}>
        <Routes>
          <Route path="/super-admin/hospitals/:hospitalId/branches/:branchId" element={<BranchDetailsPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('Central Branch')).toBeTruthy();
    expect(screen.getByText('Asia/Kolkata')).toBeTruthy();
    expect(apiFetch).toHaveBeenNthCalledWith(1, '/api/v1/organizations/hospital-1');
    expect(apiFetch).toHaveBeenNthCalledWith(2, '/api/v1/branches/branch-1');
  });
});

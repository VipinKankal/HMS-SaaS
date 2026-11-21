import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { BranchSetupPage } from './BranchSetupPage';
import { apiFetch } from '../../../../services/apiClient';

const navigate = vi.fn();
vi.mock('../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('react-router-dom', () => ({ useNavigate: () => navigate }));
vi.mock('../../../../layouts/dashboard', () => ({ DashboardContent: ({ children }) => <div>{children}</div> }));

beforeEach(() => { vi.clearAllMocks(); });
afterEach(cleanup);

describe('pending hospital branch setup list', () => {
  it('shows server hospital type and uses the hospital ID for Continue Setup', async () => {
    apiFetch.mockResolvedValue({ ok: true, json: async () => ({ data: {
      content: [{ id: 'hospital-1', name: 'Care Hospital', city: 'Pune', hospitalType: 'MULTISPECIALTY' }],
      totalElements: 1,
    } }) });
    render(<BranchSetupPage />);
    expect(await screen.findByText('MULTISPECIALTY')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledWith(expect.stringContaining('page=0&size=5'));
    fireEvent.click(screen.getByRole('button', { name: 'Continue Setup' }));
    expect(navigate).toHaveBeenCalledWith('/super-admin/branch-setup/register?hospitalId=hospital-1');
  });

  it('sends search to backend and shows only its returned page', async () => {
    apiFetch.mockResolvedValue({ ok: true, json: async () => ({ data: { content: [], totalElements: 0 } }) });
    render(<BranchSetupPage />);
    fireEvent.change(screen.getByPlaceholderText('Search hospital name, code or city...'), { target: { value: 'Pune' } });
    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith(expect.stringContaining('search=Pune')));
    expect(screen.getByText('No pending hospitals found')).toBeTruthy();
  });
});

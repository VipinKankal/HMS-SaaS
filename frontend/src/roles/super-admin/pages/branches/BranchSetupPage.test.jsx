import { apiFetch } from 'src/services/apiClient';
import { render, screen, cleanup } from '@testing-library/react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import { BranchSetupPage } from './BranchSetupPage';

vi.mock('src/services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('react-router-dom', () => ({ useNavigate: () => vi.fn() }));
vi.mock('src/layouts/dashboard', () => ({ DashboardContent: ({ children }) => <div>{children}</div> }));
vi.mock('src/components/common/table', () => ({
  HmsDataTable: ({ data, rowRenderer }) => (
    <table><tbody>{data.map((row) => rowRenderer({ row, rowKey: row.id, selected: false, onSelectRow: vi.fn() }))}</tbody></table>
  ),
}));

beforeEach(() => vi.clearAllMocks());
afterEach(cleanup);

function loadBranch(branch) {
  apiFetch.mockImplementation(async (path) => ({
    ok: true,
    json: async () => ({ data: { content: path.includes('organizations')
      ? [{ id: 'hospital', name: 'Hospital' }]
      : [{ id: 'branch', organizationId: 'hospital', name: 'Branch', ...branch }] } }),
  }));
  render(<BranchSetupPage />);
}

describe('persisted branch setup status', () => {
  it('keeps ACTIVE branches pending until setup is completed', async () => {
    loadBranch({ status: 'ACTIVE', setupStatus: 'SETUP_PENDING' });
    expect(await screen.findByText('Pending Setup')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Continue Setup' })).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledTimes(2);
  });

  it('shows completed setup for INACTIVE branches', async () => {
    loadBranch({ status: 'INACTIVE', setupStatus: 'SETUP_COMPLETED' });
    expect(await screen.findByText('Setup Complete')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Continue Setup' })).toBeNull();
  });

  it.each([undefined, null, '', 'PENDING_SETUP', 'COMPLETED'])('reports invalid setup status %s as a data error', async (setupStatus) => {
    loadBranch({ status: 'ACTIVE', setupStatus });
    expect(await screen.findByText(/Branch setup status data error/)).toBeTruthy();
    expect(screen.queryByText('Setup Complete')).toBeNull();
    expect(screen.getByRole('button', { name: 'Retry' })).toBeTruthy();
  });
});

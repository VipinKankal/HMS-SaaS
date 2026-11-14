import { apiFetch } from 'src/services/apiClient';
import { it, vi, expect, afterEach } from 'vitest';
import { Route, Routes, MemoryRouter } from 'react-router-dom';
import { render, screen, cleanup } from '@testing-library/react';

import { BranchOnboardingPage } from './BranchOnboardingPage';

vi.mock('src/services/apiClient',()=>({apiFetch:vi.fn()}));
vi.mock('src/layouts/dashboard',()=>({DashboardContent:({children})=><div>{children}</div>}));
afterEach(cleanup);
it('existing branch route loads setup and never mounts initial registration',async()=>{
  apiFetch.mockResolvedValue({ok:false,json:async()=>({message:'Assignment required'})});
  render(<MemoryRouter initialEntries={['/super-admin/branch-setup/existing']}><Routes>
    <Route path="/super-admin/branch-setup/:branchId" element={<BranchOnboardingPage/>}/>
  </Routes></MemoryRouter>);
  await screen.findByText('Assignment required');
  expect(apiFetch.mock.calls.map(c=>c[0])).toEqual(['/api/v1/branches/existing/setup']);
});

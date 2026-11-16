import { it, vi, expect, describe } from 'vitest';
import { render, screen } from '@testing-library/react';
import { Route, Routes, useLocation, MemoryRouter } from 'react-router-dom';

import { SiteInspectionPage } from './SiteInspectionPage';

function RequestDetails() {
  return <div>{useLocation().pathname}</div>;
}

describe('legacy site inspection', () => {
  it('redirects the onboarding ID to request details without an API call', () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch');
    const id = 'bf1f8d09-2ef1-4da4-bbab-87be405cecb5';
    try {
      render(
        <MemoryRouter initialEntries={[`/super-admin/site-visits/${id}/inspection`]}>
          <Routes>
            <Route path="/super-admin/site-visits/:visitId/inspection" element={<SiteInspectionPage />} />
            <Route path="/super-admin/branch-requests/:requestId" element={<RequestDetails />} />
          </Routes>
        </MemoryRouter>
      );
      expect(screen.getByText(`/super-admin/branch-requests/${id}`)).toBeTruthy();
      expect(fetchSpy).not.toHaveBeenCalled();
    } finally {
      fetchSpy.mockRestore();
    }
  });
});

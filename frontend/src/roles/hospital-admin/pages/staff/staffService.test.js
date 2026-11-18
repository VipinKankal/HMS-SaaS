import { describe, expect, it } from 'vitest';
import { getStaffProfile } from './staffService';

describe('staff profile API', () => {
  it('returns the requested staff profile', async () => {
    const id = 'staff-1';
    const api = { get: async () => ({ data: { success: true, data: { id, firstName: 'Aniket' } } }) };

    await expect(getStaffProfile(api, id)).resolves.toMatchObject({ id, firstName: 'Aniket' });
  });

  it('reports an empty or mismatched profile instead of passing undefined to the page', async () => {
    const api = { get: async () => ({ data: { success: true, data: null } }) };

    await expect(getStaffProfile(api, 'staff-1')).rejects.toThrow('did not return this staff member');
  });
});

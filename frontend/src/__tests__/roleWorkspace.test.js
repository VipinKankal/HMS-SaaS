import { describe, expect, it } from 'vitest';
import { roleConfig } from '../layouts/RoleWorkspaceLayout';

describe('role workspace configuration', () => {
  const roles = ['owner', 'admin', 'receptionist', 'doctor', 'laboratory', 'radiology', 'accountant'];

  it('defines a protected home workspace for each supported hospital role', () => {
    for (const key of roles) {
      const config = roleConfig(key);
      expect(config.role).toBeTruthy();
      expect(config.home).toBe(`/workspace/${key}`);
      expect(config.items[0][1]).toBe(config.home);
    }
  });

  it('does not expose a configuration for an unknown role', () => {
    expect(roleConfig('SUPER_ADMIN')).toBeUndefined();
  });
});

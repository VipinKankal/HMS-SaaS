import { it, expect, describe } from 'vitest';

import { routesSection } from './sections';
import { receptionistRoutes } from '../roles/receptionist/routes';
import { hospitalAdminRoutes } from '../roles/hospital-admin/routes';
import { hospitalOwnerRoutes } from '../roles/hospital-owner/routes';

function route(routes, path) {
  return routes.find((entry) => entry.path === path);
}

describe('Hospital session recovery routes', () => {
  it('does not expose session recovery under any Hospital V2 role', () => {
    expect(route(hospitalOwnerRoutes, 'session-recovery')).toBeUndefined();
    expect(route(hospitalAdminRoutes, 'session-recovery')).toBeUndefined();
    expect(route(receptionistRoutes, 'session-recovery')).toBeUndefined();
    expect(route(routesSection, 'doctor/session-recovery')).toBeUndefined();
    expect(route(route(routesSection, 'laboratory').children, 'session-recovery')).toBeUndefined();
    expect(route(route(routesSection, 'radiology').children, 'session-recovery')).toBeUndefined();
  });
});

import { it, expect, describe } from 'vitest';

import { routesSection } from './sections';
import { receptionistRoutes } from '../roles/receptionist/routes';
import { hospitalAdminRoutes } from '../roles/hospital-admin/routes';
import { hospitalOwnerRoutes } from '../roles/hospital-owner/routes';

function route(routes, path) {
  return routes.find((entry) => entry.path === path);
}

describe('Hospital session recovery routes', () => {
  it('registers the Lab Staff recovery route', () => {
    const recoveryRoute = route(routesSection, 'laboratory/session-recovery');
    expect(recoveryRoute).toBeDefined();
    expect(recoveryRoute.element.props.role).toBe('LABORATORY');
    expect(recoveryRoute.element.props.children.props.children.props.role).toBe('LABORATORY_STAFF');
    expect(route(routesSection, 'laboratory').children).toBeUndefined();
  });

  it('does not expose session recovery under other Hospital V2 roles', () => {
    expect(route(hospitalOwnerRoutes, 'session-recovery')).toBeUndefined();
    expect(route(hospitalAdminRoutes, 'session-recovery')).toBeUndefined();
    expect(route(receptionistRoutes, 'session-recovery')).toBeUndefined();
    expect(route(routesSection, 'doctor/session-recovery')).toBeUndefined();
    expect(route(route(routesSection, 'radiology').children, 'session-recovery')).toBeUndefined();
  });
});

import { it, expect, describe } from 'vitest';

import { buildBranchRegistrationRequest } from './BranchOnboardingPage';

const mainBranch = {
  name: 'Central Hospital',
  contact: '9999999999',
  email: 'central@example.com',
  address: '1 Main Road',
  city: 'Pune',
  state: 'Maharashtra',
  pin: '411001',
  waiverReason: 'Remote verification approved',
};

describe('buildBranchRegistrationRequest', () => {
  it('marks only the first branch as main and preserves each visit decision', () => {
    const request = buildBranchRegistrationRequest(
      'organization-id',
      'plan-id',
      mainBranch,
      [{ ...mainBranch, name: 'Satellite Clinic', visitRequired: true, waiverReason: '' }],
      false
    );

    expect(request).toEqual({
      organizationId: 'organization-id',
      planId: 'plan-id',
      branches: [
        {
          name: 'Central Hospital',
          phone: '9999999999',
          email: 'central@example.com',
          address: '1 Main Road',
          city: 'Pune',
          state: 'Maharashtra',
          pin: '411001',
          country: 'India',
          mainBranch: true,
          visitRequired: false,
          waiverReason: 'Remote verification approved',
        },
        {
          name: 'Satellite Clinic',
          phone: '9999999999',
          email: 'central@example.com',
          address: '1 Main Road',
          city: 'Pune',
          state: 'Maharashtra',
          pin: '411001',
          country: 'India',
          mainBranch: false,
          visitRequired: true,
          waiverReason: null,
        },
      ],
    });
  });
});

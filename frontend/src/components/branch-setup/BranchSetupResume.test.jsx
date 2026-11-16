import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { BranchSetupResume } from './BranchSetupResume';

afterEach(cleanup);
const data={branchId:'existing',setupStatus:'SETUP_PENDING',expectedRevision:'revision',deliveryState:'NOT_VERIFIED',
  steps:[{number:4,label:'Owner Invitation',state:'PENDING',requirement:'EXACT_INVITATION_PROVIDER_EVIDENCE_UNAVAILABLE'}]};
const response=(body,ok=true)=>({ok,json:async()=>body});
describe('existing branch setup',()=>{
  it('loads selected branch and posts only completion, retaining pending evidence',async()=>{
    const request=vi.fn().mockResolvedValueOnce(response({data})).mockResolvedValueOnce(response({data,message:'Setup remains pending'},false));
    render(<BranchSetupResume branchId="existing" request={request}/>);
    await screen.findByText(/Owner Invitation/);
    fireEvent.click(screen.getByRole('button',{name:'Validate completion'}));
    await screen.findByText('Setup remains pending');
    expect(request.mock.calls.map(c=>c[0])).toEqual(['/api/v1/branches/existing/setup','/api/v1/branches/existing/setup/complete']);
    expect(JSON.parse(request.mock.calls[1][1].body)).toEqual({expectedRevision:'revision'});
    expect(screen.getByText(/queued email is not proof/)).toBeTruthy();
  });
  it('failed read never falls back to branch creation',async()=>{
    const request=vi.fn().mockResolvedValue(response({message:'Not assigned'},false));
    render(<BranchSetupResume branchId="existing" request={request}/>);
    await screen.findByText('Not assigned');
    expect(request).toHaveBeenCalledTimes(1);
    expect(screen.queryByRole('button',{name:'Validate completion'})).toBeNull();
  });
  it('invalid persisted status is shown as data error',async()=>{
    const request=vi.fn().mockResolvedValue(response({data:{...data,setupStatus:'ACTIVE'}}));
    render(<BranchSetupResume branchId="existing" request={request}/>);
    await screen.findByText('Invalid setup status data.');
  });
});

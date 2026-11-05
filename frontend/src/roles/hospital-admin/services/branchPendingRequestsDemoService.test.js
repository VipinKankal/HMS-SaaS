import test from 'node:test';
import assert from 'node:assert/strict';

import { listBranchPendingRequests, syncBranchPendingRequests, createBranchPendingRequest } from './branchPendingRequestsDemoService.js';

const session = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'h1', organizationId: 'o1', branchId: 'b1', adminId: 'a1' };
function db() {
  const state = {version:1,hospitals:[{id:'h1',organizationId:'o1',registeredBranches:[{branchId:'b1',name:'Main',admin:{id:'a1',status:'ACTIVE'}},{branchId:'b2',name:'Other',admin:{id:'a2',status:'ACTIVE'}}]}]};
  const values = new Map([['hms-super-admin-hospital-onboarding:v1',JSON.stringify(state)]]);
  return {getItem:k=>values.get(k)||null,setItem:(k,v)=>values.set(k,v)};
}
test('access and shift requests are persisted only for the current branch', () => {
  const storage=db();
  createBranchPendingRequest(session,{category:'ACCESS_REQUEST',title:'Temporary account access'},storage);
  createBranchPendingRequest(session,{category:'SHIFT_CHANGE',title:'Swap Monday morning shift'},storage);
  assert.deepEqual(listBranchPendingRequests(session,storage).map(r=>r.category),['ACCESS_REQUEST','SHIFT_CHANGE']);
  assert.deepEqual(listBranchPendingRequests({...session,branchId:'b2',adminId:'a2'},storage),[]);
});
test('sync registers pending requests idempotently for recovery', () => {
  const storage=db();
  createBranchPendingRequest(session,{category:'ACCESS_REQUEST',title:'Temporary account access'},storage);
  assert.deepEqual(syncBranchPendingRequests(session,storage),{checked:1,created:1,existing:0});
  assert.deepEqual(syncBranchPendingRequests(session,storage),{checked:1,created:0,existing:1});
});
test('invalid category and revoked admin are denied', () => {
  const storage=db();
  assert.throws(()=>createBranchPendingRequest(session,{category:'OTHER',title:'Some request'},storage),/Unsupported/);
  const state=JSON.parse(storage.getItem('hms-super-admin-hospital-onboarding:v1'));
  state.hospitals[0].registeredBranches[0].admin.status='REVOKED';
  storage.setItem('hms-super-admin-hospital-onboarding:v1',JSON.stringify(state));
  assert.throws(()=>createBranchPendingRequest(session,{category:'SHIFT_CHANGE',title:'Swap morning shift'},storage),/denied/);
});

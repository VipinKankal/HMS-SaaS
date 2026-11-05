import React from 'react';
import test from 'node:test';
import { JSDOM } from 'jsdom';
import assert from 'node:assert/strict';
import { act, render, cleanup } from '@testing-library/react';

const dom = new JSDOM('<!doctype html><html><body></body></html>', { url: 'http://localhost' });
Object.defineProperties(globalThis, { window: { value: dom.window, configurable: true }, document: { value: dom.window.document, configurable: true }, navigator: { value: dom.window.navigator, configurable: true }, HTMLElement: { value: dom.window.HTMLElement, configurable: true }, Event: { value: dom.window.Event, configurable: true }, StorageEvent: { value: dom.window.StorageEvent, configurable: true }, localStorage: { value: dom.window.localStorage, configurable: true }, sessionStorage: { value: dom.window.sessionStorage, configurable: true } });
globalThis.addEventListener = dom.window.addEventListener.bind(dom.window); globalThis.removeEventListener = dom.window.removeEventListener.bind(dom.window); globalThis.dispatchEvent = dom.window.dispatchEvent.bind(dom.window);

const { RadiologyDemoProvider, useRadiologyDemo } = await import('./RadiologyDemoContext.jsx');
const { endClinicalDemoSession, startClinicalDemoSession } = await import('../../../services/clinicalDemoSession.js');

function Probe({ onValue }) { const value = useRadiologyDemo(); onValue(value); return null; }
function mount(onValue) { return render(React.createElement(RadiologyDemoProvider, null, React.createElement(Probe, { onValue }))); }
function reset() { endClinicalDemoSession(sessionStorage); localStorage.clear(); cleanup(); }

test('Radiology mounted provider derives process-only capabilities and refreshes session changes', () => { reset(); let value; const view = mount((next) => { value = next; }); assert.equal(value.canProcess, false); act(() => { startClinicalDemoSession('STAFF-0004', sessionStorage); }); assert.equal(value.canProcess, true); assert.equal(value.canPerformQC, false); assert.equal(value.canVerify, false); assert.equal(value.canRelease, false); act(() => { startClinicalDemoSession('STAFF-0003', sessionStorage); }); assert.equal(value.canProcess, false); view.unmount(); });
test('Radiology mounted provider rejects ended sessions at mutation time', () => { reset(); startClinicalDemoSession('STAFF-0004', sessionStorage); let value; const view = mount((next) => { value = next; }); act(() => endClinicalDemoSession(sessionStorage)); assert.equal(value.canProcess, false); assert.throws(() => value.completeCanonicalQC('RAD-0001'), /session/); view.unmount(); });
test('Radiology mounted provider rejects expired, tampered, and stale cross-role sessions without local mutation', () => { reset(); startClinicalDemoSession('STAFF-0004', sessionStorage); let value; const view = mount((next) => { value = next; }); const staleMutation = value.completeCanonicalQC; const session = JSON.parse(sessionStorage.getItem('hms-clinical-demo-session-v1')); session.expiresAt = new Date(0).toISOString(); sessionStorage.setItem('hms-clinical-demo-session-v1', JSON.stringify(session)); act(() => globalThis.dispatchEvent(new Event('hms-clinical-demo-session-change'))); assert.equal(value.canProcess, false); const before = value.state.reports.length; assert.throws(() => staleMutation('RAD-0001'), /session/); assert.equal(value.state.reports.length, before); session.expiresAt = new Date(Date.now() + 3600000).toISOString(); session.permissions = ['RADIOLOGY_RELEASE']; sessionStorage.setItem('hms-clinical-demo-session-v1', JSON.stringify(session)); act(() => globalThis.dispatchEvent(new Event('hms-clinical-demo-session-change'))); assert.equal(value.canProcess, false); assert.equal(value.canRelease, false); view.unmount(); });

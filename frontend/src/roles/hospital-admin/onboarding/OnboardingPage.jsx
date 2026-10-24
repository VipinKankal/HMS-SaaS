import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getStaffRoleOptions, listDepartments, listShiftDefinitions, onboardStaff, uploadStaffDocument, resendStaffInvitation } from '../../../api/staff.api';
import { useSession } from '../../../shared/hooks/useSession';
import { Field, PageHead, Panel, inputClass } from '../../../shared/components/ui';
import { EMPTY_STAFF, STAFF_ROLES, staffPayload, validateStaff } from './staffForm';
import { ProfessionalDetailsForm, StaffInput, StaffReview } from './StaffFields';

const STEPS = ['Personal Details', 'Professional Details', 'Work Assignment', 'Login & Account Setup'];
const buttonClass = 'rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold disabled:opacity-50';
const primaryClass = `${buttonClass} bg-blue-600 text-white`;
function newRequestKey() {
  if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID();
  const bytes = new Uint8Array(16);
  if (globalThis.crypto?.getRandomValues) globalThis.crypto.getRandomValues(bytes);
  else for (let index = 0; index < bytes.length; index += 1) bytes[index] = Math.floor(Math.random() * 256);
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = Array.from(bytes, (value) => value.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}
function readFile(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result).split(',')[1]);
    reader.onerror = () => reject(new Error('Unable to read document.'));
    reader.readAsDataURL(file);
  });
}

export default function OnboardingPage() {
  const { branches = [], selectedBranch, organization } = useSession();
  const branchId = selectedBranch?.id || selectedBranch || branches[0]?.id;
  const branch = branches.find((item) => item.id === branchId);
  const client = useQueryClient();
  const [form, setForm] = useState(EMPTY_STAFF);
  const [step, setStep] = useState(0);
  const [errors, setErrors] = useState({});
  const [review, setReview] = useState(false);
  const [created, setCreated] = useState(null);
  const [files, setFiles] = useState([]);
  const [fileError, setFileError] = useState('');
  const [sendInvitation, setSendInvitation] = useState(true);
  const requestKey = useRef(newRequestKey());
  const heading = useRef(null);
  const dirty = !created && (Boolean(form.firstName || form.email || form.roleCode) || files.length > 0);
  const previousBranch = useRef(branchId);
  useEffect(() => {
    const warn = (event) => { if (dirty) { event.preventDefault(); event.returnValue = ''; } };
    const confirmNavigation = (event) => {
      if (dirty && event.target.closest('a[href]') && !window.confirm('Discard unsaved staff account changes?')) {
        event.preventDefault(); event.stopPropagation();
      }
    };
    window.addEventListener('beforeunload', warn);
    document.addEventListener('click', confirmNavigation, true);
    return () => { window.removeEventListener('beforeunload', warn); document.removeEventListener('click', confirmNavigation, true); };
  }, [dirty]);
  useEffect(() => { heading.current?.focus(); }, [step, review]);
  useEffect(() => {
    if (previousBranch.current !== branchId) {
      previousBranch.current = branchId;
      setForm((old) => ({ ...old, departmentId: '', shiftDefinitionId: '' }));
      setReview(false); requestKey.current = newRequestKey();
    }
  }, [branchId]);
  const roles = useQuery({ queryKey: ['hospital-admin', 'role-options'], queryFn: getStaffRoleOptions });
  const departments = useQuery({ queryKey: ['hospital-admin', 'departments', branchId],
    queryFn: () => listDepartments({ branchId, status: 'ACTIVE', page: 0, size: 100 }), enabled: Boolean(branchId) });
  const shifts = useQuery({ queryKey: ['hospital-admin', 'shift-definitions', branchId],
    queryFn: () => listShiftDefinitions(branchId), enabled: Boolean(branchId) });
  const set = (key, value) => { setForm((old) => ({ ...old, [key]: value })); setErrors({}); requestKey.current = newRequestKey(); };
  const setDetails = (key, value) => {
    setForm((old) => ({ ...old, professionalDetails: { ...old.professionalDetails, [key]: value } }));
    setErrors({}); requestKey.current = newRequestKey();
  };
  const mutation = useMutation({
    mutationFn: async () => {
      const result = await onboardStaff(staffPayload(form, branchId, requestKey.current, files.length ? false : sendInvitation));
      const warnings = [];
      for (const document of files) {
        try {
          await uploadStaffDocument({ staffId: result.staffId, category: document.category,
            title: document.title, fileName: document.file.name, mimeType: document.file.type,
            contentBase64: await readFile(document.file) });
        } catch (error) { warnings.push(`${document.file.name}: ${error.message || 'Upload failed'}`); }
      }
      if (files.length && sendInvitation && warnings.length === 0) {
        try { result.invitationStatus = (await resendStaffInvitation(result.invitationId)).status; }
        catch (error) { warnings.push(`Invitation was not sent: ${error.message || 'Request failed'}`); }
      }
      return { ...result, warnings };
    },
    onSuccess: (result) => { setCreated(result); client.invalidateQueries({ queryKey: ['hospital-admin'] }); client.invalidateQueries({ queryKey: ['owner', 'staff'] }); },
  });
  const chooseFile = (event, category, title) => {
    const file = event.target.files?.[0];
    if (!file) return;
    if (!['application/pdf', 'image/jpeg', 'image/png'].includes(file.type) || file.size > 5 * 1024 * 1024 || !file.size) {
      setFileError('Select a nonempty PDF, JPEG or PNG file up to 5 MB.'); event.target.value = ''; return;
    }
    setFileError(''); setFiles((old) => [...old.filter((item) => item.title !== title), { file, category, title }]);
  };
  const advance = (event) => {
    event.preventDefault(); const nextErrors = validateStaff(form, step); setErrors(nextErrors);
    if (!Object.keys(nextErrors).length) { if (step < 3) setStep(step + 1); else setReview(true); }
  };
  const uploadField = (title, category) => <Field label={title}><input type="file" accept="application/pdf,image/jpeg,image/png" onChange={(event) => chooseFile(event, category, title)} /></Field>;
  const readonly = (label, value) => <Field key={label} label={label}><input readOnly value={value || ''} className={inputClass} /></Field>;

  if (created) return <div className="space-y-5">
    <PageHead title="Staff account created" subtitle={`${created.email}  /  ${STAFF_ROLES[created.roleCode]}`} />
    <Panel><div className="space-y-4 p-6" role="status">
      <p>Account status: {created.accountStatus}. Invitation status: {created.invitationStatus}.</p>
      {created.invitationStatus === 'PENDING' && <p>The invitation is saved for later. Send it from Invitations.</p>}
      {created.warnings.length > 0 && <div role="alert" className="rounded bg-amber-50 p-3"><p>Account saved. Complete these actions before sending the invitation:</p>
        <ul>{created.warnings.map((warning) => <li key={warning}>{warning}</li>)}</ul><Link to="/hospital-admin/documents">Manage staff documents</Link></div>}
      <div className="flex flex-wrap gap-3"><Link className={buttonClass} to="/hospital-admin/directory">Staff Directory</Link>
        <Link className={buttonClass} to="/hospital-admin/invitations">Invitations</Link>
        <button className={primaryClass} onClick={() => { setCreated(null); setForm(EMPTY_STAFF); setStep(0); setReview(false); setFiles([]); requestKey.current = newRequestKey(); }}>Add another staff member</button></div>
    </div></Panel></div>;

  return <div className="space-y-5">
    <nav aria-label="Breadcrumb" className="text-sm text-slate-500"><Link to="/hospital-admin">Dashboard</Link> / <Link to="/hospital-admin/directory">Staff Management</Link> / Add Staff</nav>
    <PageHead title="Create Staff Account" subtitle={`${organization?.name || 'Hospital'}  /  ${branch?.name || 'Select an authorized branch in your workspace'}`}
      actions={<Link className={buttonClass} to="/hospital-admin/directory">Cancel</Link>} />
    <ol className="grid gap-2 sm:grid-cols-4" aria-label="Account creation steps">{STEPS.map((label, index) =>
      <li key={label} aria-current={step === index ? 'step' : undefined} className={`rounded-lg border p-3 text-sm ${step === index ? 'border-blue-500 bg-blue-50 text-blue-800' : 'bg-white text-slate-600'}`}>{index + 1}. {label}</li>)}</ol>
    <Panel><form onSubmit={advance} className="space-y-6 p-5" noValidate>
      <h2 ref={heading} tabIndex={-1} className="text-lg font-semibold">{review ? 'Review Staff Account' : STEPS[step]}</h2>
      {mutation.isError && <p role="alert" className="rounded bg-red-50 p-3 text-red-800">{mutation.error?.message || 'Unable to create staff account.'}</p>}
      {[roles, departments, shifts].some((query) => query.isError) && <p role="alert">Unable to load staff configuration. <button type="button" onClick={() => { roles.refetch(); departments.refetch(); shifts.refetch(); }}>Retry</button></p>}
      <fieldset disabled={mutation.isPending} className="space-y-5">
      {review ? <StaffReview payload={staffPayload(form, branchId, requestKey.current, sendInvitation)} branchName={branch?.name}
        departmentName={departments.data?.content?.find((item) => item.id === form.departmentId)?.name}
        shiftName={shifts.data?.find((item) => item.id === form.shiftDefinitionId)?.name} files={files} /> : <>
      {step === 0 && <>
        <Field label="Staff role" required error={errors.roleCode}><select value={form.roleCode} className={inputClass} required onChange={(event) => {
          set('roleCode', event.target.value); setForm((old) => ({ ...old, roleCode: event.target.value, professionalDetails: { employmentType: 'FULL_TIME' } })); setFiles([]);
        }}><option value="">{roles.isPending ? 'Loading roles...' : 'Select staff role'}</option>
          {(roles.data || []).filter((role) => STAFF_ROLES[role.code]).map((role) => <option key={role.code} value={role.code}>{STAFF_ROLES[role.code]}</option>)}
        </select></Field>
        <div className="grid gap-4 md:grid-cols-2">
          {[['firstName', 'First Name', 'text'], ['lastName', 'Last Name', 'text'], ['email', 'Email Address', 'email'], ['phone', 'Mobile Number', 'tel']].map(([key, label, type]) =>
            <StaffInput key={key} item={{ key, label, type, required: true }} value={form[key]} onChange={(value) => set(key, value)} error={errors[key]} />)}
          <StaffInput item={{ key: 'gender', label: 'Gender', options: ['FEMALE', 'MALE', 'OTHER', 'UNDISCLOSED'] }} value={form.professionalDetails.gender} onChange={(value) => setDetails('gender', value)} />
          <StaffInput item={{ key: 'dateOfBirth', label: 'Date of Birth', type: 'date' }} value={form.professionalDetails.dateOfBirth} onChange={(value) => setDetails('dateOfBirth', value)} error={errors.dateOfBirth} />
          <StaffInput item={{ key: 'residentialAddress', label: 'Residential Address', type: 'textarea' }} value={form.professionalDetails.residentialAddress} onChange={(value) => setDetails('residentialAddress', value)} />
          <Field label="Profile Photo"><input type="file" accept="image/jpeg,image/png" onChange={(event) => chooseFile(event, 'OTHER', 'Profile photo')} /></Field>
        </div></>}
      {step === 1 && <><ProfessionalDetailsForm roleCode={form.roleCode} details={form.professionalDetails} setDetails={setDetails} errors={errors} />
        <div className="grid gap-4 sm:grid-cols-2">{['DOCTOR', 'RADIOLOGIST', 'LAB_TECHNICIAN'].includes(form.roleCode) && uploadField('Registration certificate', 'PROFESSIONAL_LICENSE')}
          {uploadField('Qualification / supporting certificates', 'QUALIFICATION')}</div>
        <p className="text-sm text-slate-500">Credentials require verification. Consultation fees are maintained in Hospital Owner Pricing Management.</p></>}
      {step === 2 && <div className="grid gap-4 md:grid-cols-2">
        {readonly('Hospital', organization?.name || 'Current hospital')}{readonly('Assigned Branch', branch?.name)}
        <Field label={form.roleCode === 'ACCOUNTANT' ? 'Finance Department' : 'Department'}><select className={inputClass} value={form.departmentId} onChange={(event) => set('departmentId', event.target.value)}>
          <option value="">Unassigned</option>{(departments.data?.content || []).map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
        </select></Field>
        <Field label="Employment Type" required error={errors.employmentType}><select className={inputClass} value={form.professionalDetails.employmentType} onChange={(event) => setDetails('employmentType', event.target.value)}>
          {['FULL_TIME', 'PART_TIME', 'CONTRACT', 'VISITING'].map((value) => <option key={value} value={value}>{value.replaceAll('_', ' ')}</option>)}
        </select></Field>
        <StaffInput item={{ key: 'joiningDate', label: 'Joining Date', type: 'date' }} value={form.professionalDetails.joiningDate} onChange={(value) => setDetails('joiningDate', value)} />
        <Field label="Duty Shift"><select className={inputClass} value={form.shiftDefinitionId} onChange={(event) => set('shiftDefinitionId', event.target.value)}>
          <option value="">Unassigned</option>{(shifts.data || []).filter((item) => item.status !== 'INACTIVE').map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
        </select></Field>{readonly('Employee Code', 'Generated on creation')}</div>}
      {step === 3 && <div className="grid gap-4 md:grid-cols-2">
        {[['Login Email', form.email.trim().toLowerCase()], ['System Role', STAFF_ROLES[form.roleCode]], ['Assigned Branch', branch?.name], ['Account Status', 'PENDING_ACTIVATION'], ['Invitation Status', 'Not yet issued'], ['MFA Policy', 'Hospital security policy applies']].map(([label, value]) => readonly(label, value))}
        <Field label="Account Activation Method"><select className={inputClass} value={String(sendInvitation)} onChange={(event) => setSendInvitation(event.target.value === 'true')}>
          <option value="true">Save and Send Invitation</option><option value="false">Save and Invite Later</option></select></Field></div>}
      </>}
      {fileError && <p role="alert" className="text-red-700">{fileError}</p>}
      {files.length > 0 && !review && <ul className="space-y-1 text-sm">{files.map((item) => <li key={item.title}>{item.title}: {item.file.name} <button type="button" onClick={() => setFiles((old) => old.filter((entry) => entry !== item))}>Remove</button></li>)}</ul>}
      <div className="flex justify-between border-t pt-5"><button type="button" className={buttonClass} disabled={step === 0 && !review} onClick={() => { if (review) setReview(false); else setStep(step - 1); }}>Previous</button>
        {review ? <button type="button" className={primaryClass} disabled={!branchId || mutation.isPending} onClick={() => mutation.mutate()}>{mutation.isPending ? 'Saving...' : sendInvitation ? 'Save and Send Invitation' : 'Save and Invite Later'}</button> :
          <button type="submit" className={primaryClass} disabled={!branchId || roles.isPending || roles.isError}>{step === 3 ? 'Review Account' : 'Next'}</button>}</div>
      </fieldset></form></Panel></div>;
}


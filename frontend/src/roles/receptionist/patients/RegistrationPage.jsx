import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { patientService } from '../../../api/patient.api';
import { masterService } from '../../../api/master.api';
import { DataTable, PageIntro, Panel } from '../components/ReceptionistUi';
import { registrationSchema } from '../../../shared/validation/registration';

const relationshipOptions = ['FATHER','MOTHER','SON','DAUGHTER','HUSBAND','WIFE','BROTHER','SISTER','GRANDFATHER','GRANDMOTHER','GRANDSON','GRANDDAUGHTER','GUARDIAN','OTHER'];
const blankForm = { firstName:'',lastName:'',dateOfBirth:'',estimatedAgeYears:'',genderId:'',mobileNumber:'',alternateMobile:'',emailAddress:'',addressLine:'',city:'',state:'',pinCode:'',identityDocumentType:'',identityDocumentReference:'',abhaNumber:'',emergencyContactName:'',emergencyContactNumber:'',emergencyContactRelationship:'',guardianName:'',registrationPath:'NON_ABHA',relatedPatientId:'',relationshipType:'' };
const input = 'mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100';
const errorText = 'mt-1 block text-sm text-red-600';

export default function RegistrationPage() {
  const { register, handleSubmit, formState: { errors, isSubmitting }, reset, setValue, watch } = useForm({
    resolver: zodResolver(registrationSchema),
    defaultValues: blankForm,
  });
  const [open,setOpen]=useState({basic:true,contact:false,identity:false,emergency:false});
  const [decision,setDecision]=useState('UNRELATED');
  const [file,setFile]=useState(null);
  const [result,setResult]=useState(null);
  const form = watch();
  const genders=useQuery({queryKey:['gender-masters'],queryFn:()=>masterService.genders({size:100})});
  const mobile=String(form.mobileNumber||'').replace(/\D/g,'');
  const matches=useQuery({queryKey:['registration-mobile-match',mobile],queryFn:()=>patientService.list({q:mobile,size:5}),enabled:mobile.length>=7});
  const rows=matches.data?.content||[];
  const registerMutation=useMutation({
    mutationFn:async()=>{
      const data = {
        ...form,
        dateOfBirth: form.dateOfBirth || null,
        estimatedAgeYears: form.estimatedAgeYears ? Number(form.estimatedAgeYears) : null,
        relatedPatientId: decision==='FAMILY' ? (form.relatedPatientId || null) : null,
        relationshipType: decision==='FAMILY' ? form.relationshipType || null : null,
      };
      const saved=await patientService.registerReceptionPatient(data);
      let documentStatus='NOT_UPLOADED';
      if(file){try{await patientService.uploadRegistrationDocument(saved.patientId,file);documentStatus='UPLOADED';}catch{documentStatus='UPLOAD_FAILED';}}
      return {...saved,documentStatus};
    },
    onSuccess:setResult,
  });
  const submit=handleSubmit(async(data)=>{
    setResult(null);
    registerMutation.mutate();
  });
  const genderRows=genders.data?.content||genders.data||[];
  if(result)return <Success result={result} onAnother={()=>{reset(blankForm);setResult(null);setFile(null);setDecision('UNRELATED');setValue('relatedPatientId','');setValue('relationshipType','');}}/>;

  const mobileError = errors.mobileNumber?.message;
  const dobAgeError = errors.dateOfBirth?.message || errors.estimatedAgeYears?.message;
  const abhaError = errors.abhaNumber?.message;
  const familyError = errors.relatedPatientId?.message || errors.relationshipType?.message;

  return (
    <div className="space-y-6">
      <PageIntro title="New patient registration" description="Four-step administrative registration. Aadhaar and ABHA are never prerequisites for emergency care."/>
      <Panel>
        <form onSubmit={submit} className="space-y-3 p-5">
          <Section title="Basic patient details" open={open.basic} onToggle={()=>setOpen(v=>({...v,basic:!v.basic}))}>
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="First name" required error={errors.firstName?.message}>
                <input {...register('firstName')} className={inputClass(errors.firstName)} />
              </Field>
              <Field label="Last name" error={errors.lastName?.message}>
                <input {...register('lastName')} className={inputClass(errors.lastName)} />
              </Field>
              <Field label="Date of birth" error={errors.dateOfBirth?.message}>
                <input type="date" {...register('dateOfBirth')} className={inputClass(errors.dateOfBirth)} />
              </Field>
              <Field label="Estimated age (years)" hint="Use only when DOB is not known." error={errors.estimatedAgeYears?.message}>
                <input type="number" min="0" max="130" {...register('estimatedAgeYears')} disabled={Boolean(form.dateOfBirth)} className={inputClass(errors.estimatedAgeYears)} />
              </Field>
              <Field label="Gender" required error={errors.genderId?.message}>
                <select {...register('genderId')} className={inputClass(errors.genderId)}>
                  <option value="">Select gender</option>
                  {genderRows.map(g=> <option key={g.id} value={g.id}>{g.name||g.code}</option>)}
                </select>
              </Field>
              <Field label="Mobile number" error={mobileError}>
                <input type="tel" inputMode="tel" {...register('mobileNumber')} className={inputClass(mobileError)} />
              </Field>
            </div>
            {dobAgeError && <p className={errorText}>{dobAgeError}</p>}
            {mobile.length>=7 && <MobileMatch rows={rows} loading={matches.isLoading} decision={decision} setDecision={setDecision} related={form.relatedPatientId||''} setRelated={v=>setValue('relatedPatientId',v)} relationship={form.relationshipType||''} setRelationship={v=>setValue('relationshipType',v)} />}
          </Section>
          <Section title="Contact & address" open={open.contact} onToggle={()=>setOpen(v=>({...v,contact:!v.contact}))}>
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="Alternate mobile" error={errors.alternateMobile?.message}>
                <input type="tel" inputMode="tel" {...register('alternateMobile')} className={inputClass(errors.alternateMobile)} />
              </Field>
              <Field label="Email address" error={errors.emailAddress?.message}>
                <input type="email" {...register('emailAddress')} className={inputClass(errors.emailAddress)} />
              </Field>
              <Field label="Address line" error={errors.addressLine?.message}>
                <input {...register('addressLine')} className={inputClass(errors.addressLine)} />
              </Field>
              <Field label="City / village" error={errors.city?.message}>
                <input {...register('city')} className={inputClass(errors.city)} />
              </Field>
              <Field label="State" error={errors.state?.message}>
                <input {...register('state')} className={inputClass(errors.state)} />
              </Field>
              <Field label="PIN code" error={errors.pinCode?.message}>
                <input {...register('pinCode')} className={inputClass(errors.pinCode)} />
              </Field>
            </div>
          </Section>
          <Section title="Identity & health ID" open={open.identity} onToggle={()=>setOpen(v=>({...v,identity:!v.identity}))}>
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="Identity document type" error={errors.identityDocumentType?.message}>
                <input {...register('identityDocumentType')} className={inputClass(errors.identityDocumentType)} />
              </Field>
              <Field label="Identity document reference" error={errors.identityDocumentReference?.message}>
                <input {...register('identityDocumentReference')} className={inputClass(errors.identityDocumentReference)} />
              </Field>
              <Field label="ABHA number" hint="Required only for ABHA registration path." error={abhaError}>
                <input {...register('abhaNumber')} className={inputClass(abhaError)} />
              </Field>
              <Field label="Document upload">
                <input type="file" onChange={e=>setFile(e.target.files?.[0])} className={input} />
              </Field>
            </div>
            {abhaError && <p className={errorText}>{abhaError}</p>}
          </Section>
          <Section title="Emergency & guardian" open={open.emergency} onToggle={()=>setOpen(v=>({...v,emergency:!v.emergency}))}>
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="Emergency contact name" error={errors.emergencyContactName?.message}>
                <input {...register('emergencyContactName')} className={inputClass(errors.emergencyContactName)} />
              </Field>
              <Field label="Emergency contact number" error={errors.emergencyContactNumber?.message}>
                <input type="tel" inputMode="tel" {...register('emergencyContactNumber')} className={inputClass(errors.emergencyContactNumber)} />
              </Field>
              <Field label="Relationship" error={errors.emergencyContactRelationship?.message}>
                <input {...register('emergencyContactRelationship')} className={inputClass(errors.emergencyContactRelationship)} />
              </Field>
              <Field label="Parent / guardian name" error={errors.guardianName?.message}>
                <input {...register('guardianName')} className={inputClass(errors.guardianName)} />
              </Field>
            </div>
          </Section>
          {familyError && <p className={errorText}>{familyError}</p>}
          <button type="submit" disabled={isSubmitting} className="rounded-lg bg-blue-600 px-6 py-2 font-semibold text-white disabled:opacity-50">{isSubmitting?'Registering…':'Register Patient'}</button>
        </form>
      </Panel>
    </div>
  );
}

function inputClass(error) {
  return input + (error ? ' border-red-500 focus:border-red-500 focus:ring-red-100' : '');
}

function Section({title,open,onToggle,children}){return <section className="rounded-xl border border-slate-200"><button type="button" onClick={onToggle} className="flex w-full justify-between px-4 py-3 text-left font-semibold text-slate-800">{title}<span>{open?'−':'+'}</span></button>{open&&<div className="border-t border-slate-100 p-4">{children}</div>}</section>}
function Field({label,required,hint,error,children}){return <label className="text-sm font-medium text-slate-700 block">{label}{required&&' *'}{children}{error&&<span className={errorText}>{error}</span>}{hint&&<span className="mt-1 block text-xs font-normal text-slate-500">{hint}</span>}</label>}
function MobileMatch({rows,loading,decision,setDecision,related,setRelated,relationship,setRelationship}){return <div className="mt-4 rounded-lg border border-amber-200 bg-amber-50 p-4"><p className="font-semibold text-amber-900">This mobile number is already associated with another patient. Is the new patient a family member?</p>{loading?<p className="mt-2 text-sm">Checking authorized records…</p>:<><DataTable rows={rows} empty="No associated patient found." columns={[{label:'MRN',key:'uhid'},{label:'Patient',render:r=>`${r.firstName||''} ${r.lastName||''}`},{label:'Action',render:r=><Link className="font-semibold text-blue-700" to="/receptionist/patients/profile" state={{ patientId: r.id }}>Open profile</Link>}]}/>{rows.length>0&&<><div className="mt-3 flex flex-wrap gap-4 text-sm">{[['FAMILY','Yes — Family member'],['UNRELATED','No — Unrelated'],['VERIFY_LATER','Verify later']].map(([value,label])=><label key={value}><input type="radio" name="mobileDecision" checked={decision===value} onChange={()=>setDecision(value)}/> {label}</label>)}</div>{decision==='FAMILY'&&<div className="mt-3 grid gap-3 md:grid-cols-2"><select required className={input} value={related} onChange={e=>setRelated(e.target.value)}><option value="">Select existing patient</option>{rows.map(r=><option key={r.id} value={r.id}>{r.uhid} — {r.firstName} {r.lastName}</option>)}</select><select required className={input} value={relationship} onChange={e=>setRelationship(e.target.value)}><option value="">New patient is the selected relationship of the existing patient</option>{relationshipOptions.map(v=><option key={v} value={v}>{v.charAt(0)+v.slice(1).toLowerCase()}</option>)}</select></div>}</>}</>}</div>}
function Success({result,onAnother}){return <div className="space-y-6"><PageIntro title="Patient registered" description="The registration has been saved by the backend."/><Panel><div className="space-y-3 p-6 text-sm"><p><strong>Patient name:</strong> {result.patientName}</p><p><strong>Hospital Patient ID / MRN:</strong> {result.uhid}</p><p><strong>Registration date:</strong> {new Date(result.registeredAt).toLocaleString()}</p><p><strong>Branch:</strong> {result.branchId||'Assigned branch'}</p><p><strong>Family link:</strong> {result.familyLinkStatus}</p><p><strong>Document:</strong> {result.documentStatus==='UPLOAD_FAILED'?'Patient saved; document upload failed.':result.documentStatus}</p>{result.duplicateCandidates && result.duplicateCandidates.length > 0 && <div className="mt-4 rounded-lg border border-amber-200 bg-amber-50 p-4"><p className="font-semibold text-amber-900">Duplicate candidates detected:</p><ul className="mt-2 text-sm list-disc list-inside">{result.duplicateCandidates.map((c)=><li key={c.patientId}>{c.name} (MRN: {c.uhid}) — matched on {c.matchField}</li>)}</ul></div>}<div className="flex flex-wrap gap-3 pt-2"><Link className="rounded-lg bg-blue-600 px-4 py-2 font-semibold text-white" to="/receptionist/patients/profile" state={{ patientId: result.patientId }}>View patient profile</Link><Link className="rounded-lg border border-slate-300 px-4 py-2 font-semibold" to="/receptionist/appointments">Book appointment</Link><button onClick={onAnother} className="rounded-lg border border-slate-300 px-4 py-2 font-semibold">Register another patient</button></div></div></Panel></div>}

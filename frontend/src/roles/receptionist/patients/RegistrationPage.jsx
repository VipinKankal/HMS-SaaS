import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router-dom';
import { patientService } from '../../../api/patient.api';
import { masterService } from '../../../api/master.api';
import { DataTable, PageIntro, Panel } from '../components/ReceptionistUi';
import { registrationSchema } from '../../../shared/validation/registration';

const relationshipOptions = ['FATHER','MOTHER','SON','DAUGHTER','HUSBAND','WIFE','BROTHER','SISTER','GRANDFATHER','GRANDMOTHER','GRANDSON','GRANDDAUGHTER','GUARDIAN','OTHER'];
const blankForm = { firstName:'',lastName:'',dateOfBirth:'',estimatedAgeYears:'',genderId:'',mobileNumber:'',alternateMobile:'',emailAddress:'',addressLine:'',city:'',state:'',pinCode:'',identityDocumentType:'',identityDocumentReference:'',abhaNumber:'',emergencyContactName:'',emergencyContactNumber:'',emergencyContactRelationship:'',guardianName:'',registrationPath:'NON_ABHA',relatedPatientId:'',relationshipType:'' };
const input = 'mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100';
const errorText = 'mt-1 block text-sm text-red-600';
const steps = ['Patient details', 'Contact & documents', 'Preview'];
const patientFields = ['firstName','lastName','dateOfBirth','estimatedAgeYears','genderId','mobileNumber','relatedPatientId','relationshipType'];
const contactFields = ['alternateMobile','emailAddress','addressLine','city','state','pinCode','identityDocumentType','identityDocumentReference','abhaNumber','emergencyContactName','emergencyContactNumber','emergencyContactRelationship','guardianName'];

export default function RegistrationPage() {
  const navigate = useNavigate();
  const { register, handleSubmit, trigger, formState: { errors, isSubmitting }, setValue, watch } = useForm({
    resolver: zodResolver(registrationSchema),
    defaultValues: blankForm,
  });
  const [step, setStep] = useState(0);
  const [open,setOpen]=useState({basic:true,contact:true,identity:true,emergency:true});
  const [decision,setDecision]=useState('UNRELATED');
  const [file,setFile]=useState(null);
  const form = watch();
  const genders=useQuery({queryKey:['gender-masters'],queryFn:()=>masterService.genders({size:100})});
  const mobile=String(form.mobileNumber||'').replace(/\D/g,'');
  const matches=useQuery({queryKey:['registration-mobile-match',mobile],queryFn:()=>patientService.list({q:mobile,size:5}),enabled:mobile.length>=7});
  const rows=matches.data?.content||[];
  const genderRows=genders.data?.content||genders.data||[];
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
    onSuccess:(registration)=>navigate('/receptionist/registration/registration-success',{state:{registration}}),
  });
  const submit=handleSubmit(()=>{
    registerMutation.mutate();
  });
  const continueStep = async () => {
    const valid = await trigger(step === 0 ? patientFields : contactFields);
    if (valid) setStep((current) => Math.min(current + 1, steps.length - 1));
  };
  const previousStep = () => setStep((current) => Math.max(current - 1, 0));
  const mobileError = errors.mobileNumber?.message;
  const dobAgeError = errors.dateOfBirth?.message || errors.estimatedAgeYears?.message;
  const abhaError = errors.abhaNumber?.message;
  const familyError = errors.relatedPatientId?.message || errors.relationshipType?.message;
  const genderName = genderRows.find((gender) => String(gender.id) === String(form.genderId))?.name || genderRows.find((gender) => String(gender.id) === String(form.genderId))?.code || 'Not selected';
  const familyPatient = rows.find((patient) => patient.id === form.relatedPatientId);

  return (
    <div className="space-y-6">
      <PageIntro title="New patient registration" description="Three-step administrative registration. Review the details before creating the patient record."/>
      <Panel>
        <form onSubmit={submit} className="space-y-5 p-5">
          <ol className="grid gap-2 sm:grid-cols-3" aria-label="Registration steps">
            {steps.map((title, index) => <li key={title} className={`rounded-lg border px-3 py-3 text-sm ${index === step ? 'border-blue-600 bg-blue-50 font-semibold text-blue-800' : index < step ? 'border-emerald-200 bg-emerald-50 text-emerald-800' : 'border-slate-200 text-slate-500'}`} aria-current={index === step ? 'step' : undefined}><span className="mr-2 inline-flex h-6 w-6 items-center justify-center rounded-full bg-white">{index + 1}</span>{title}</li>)}
          </ol>

          {step === 0 && <>
            <Section title="Basic patient details" open={open.basic} onToggle={()=>setOpen(v=>({...v,basic:!v.basic}))}>
              <div className="grid gap-4 md:grid-cols-2">
                <Field label="First name" required error={errors.firstName?.message}><input {...register('firstName')} className={inputClass(errors.firstName)} /></Field>
                <Field label="Last name" error={errors.lastName?.message}><input {...register('lastName')} className={inputClass(errors.lastName)} /></Field>
                <Field label="Date of birth" error={errors.dateOfBirth?.message}><input type="date" {...register('dateOfBirth')} className={inputClass(errors.dateOfBirth)} /></Field>
                <Field label="Estimated age (years)" hint="Use only when DOB is not known." error={errors.estimatedAgeYears?.message}><input type="number" min="0" max="130" {...register('estimatedAgeYears')} disabled={Boolean(form.dateOfBirth)} className={inputClass(errors.estimatedAgeYears)} /></Field>
                <Field label="Gender" required error={errors.genderId?.message}><select {...register('genderId')} className={inputClass(errors.genderId)}><option value="">Select gender</option>{genderRows.map(g=><option key={g.id} value={g.id}>{g.name||g.code}</option>)}</select></Field>
                <Field label="Mobile number" error={mobileError}><input type="tel" inputMode="tel" {...register('mobileNumber')} className={inputClass(mobileError)} /></Field>
              </div>
              {dobAgeError && <p className={errorText}>{dobAgeError}</p>}
              {mobile.length>=7 && <MobileMatch rows={rows} loading={matches.isLoading} decision={decision} setDecision={setDecision} related={form.relatedPatientId||''} setRelated={v=>setValue('relatedPatientId',v,{shouldValidate:true})} relationship={form.relationshipType||''} setRelationship={v=>setValue('relationshipType',v,{shouldValidate:true})} />}
              {familyError && <p className={errorText}>{familyError}</p>}
            </Section>
          </>}

          {step === 1 && <div className="space-y-3">
            <Section title="Contact & address" open={open.contact} onToggle={()=>setOpen(v=>({...v,contact:!v.contact}))}>
              <div className="grid gap-4 md:grid-cols-2">
                <Field label="Alternate mobile" error={errors.alternateMobile?.message}><input type="tel" inputMode="tel" {...register('alternateMobile')} className={inputClass(errors.alternateMobile)} /></Field>
                <Field label="Email address" error={errors.emailAddress?.message}><input type="email" {...register('emailAddress')} className={inputClass(errors.emailAddress)} /></Field>
                <Field label="Address line" error={errors.addressLine?.message}><input {...register('addressLine')} className={inputClass(errors.addressLine)} /></Field>
                <Field label="City / village" error={errors.city?.message}><input {...register('city')} className={inputClass(errors.city)} /></Field>
                <Field label="State" error={errors.state?.message}><input {...register('state')} className={inputClass(errors.state)} /></Field>
                <Field label="PIN code" error={errors.pinCode?.message}><input {...register('pinCode')} className={inputClass(errors.pinCode)} /></Field>
              </div>
            </Section>
            <Section title="Identity & health ID (optional)" open={open.identity} onToggle={()=>setOpen(v=>({...v,identity:!v.identity}))}>
              <div className="grid gap-4 md:grid-cols-2">
                <Field label="Identity document type" error={errors.identityDocumentType?.message}><input {...register('identityDocumentType')} className={inputClass(errors.identityDocumentType)} /></Field>
                <Field label="Identity document reference" error={errors.identityDocumentReference?.message}><input {...register('identityDocumentReference')} className={inputClass(errors.identityDocumentReference)} /></Field>
                <Field label="ABHA number" hint="Optional; required only if the registration path is changed to ABHA." error={abhaError}><input {...register('abhaNumber')} className={inputClass(abhaError)} /></Field>
                <Field label="Document upload"><input type="file" onChange={e=>setFile(e.target.files?.[0]||null)} className={input} /></Field>
              </div>
              {abhaError && <p className={errorText}>{abhaError}</p>}
            </Section>
            <Section title="Emergency & guardian (optional)" open={open.emergency} onToggle={()=>setOpen(v=>({...v,emergency:!v.emergency}))}>
              <div className="grid gap-4 md:grid-cols-2">
                <Field label="Emergency contact name" error={errors.emergencyContactName?.message}><input {...register('emergencyContactName')} className={inputClass(errors.emergencyContactName)} /></Field>
                <Field label="Emergency contact number" error={errors.emergencyContactNumber?.message}><input type="tel" inputMode="tel" {...register('emergencyContactNumber')} className={inputClass(errors.emergencyContactNumber)} /></Field>
                <Field label="Relationship" error={errors.emergencyContactRelationship?.message}><input {...register('emergencyContactRelationship')} className={inputClass(errors.emergencyContactRelationship)} /></Field>
                <Field label="Parent / guardian name" error={errors.guardianName?.message}><input {...register('guardianName')} className={inputClass(errors.guardianName)} /></Field>
              </div>
            </Section>
          </div>}

          {step === 2 && <section className="rounded-xl border border-blue-200 bg-blue-50/60 p-5">
            <h2 className="text-lg font-semibold text-slate-900">Preview patient registration</h2>
            <p className="mt-1 text-sm text-slate-600">Review the information below. The patient record is created only after you select Register Patient.</p>
            <div className="mt-5 grid gap-x-8 gap-y-4 sm:grid-cols-2">
              <Preview label="First name" value={form.firstName}/><Preview label="Last name" value={form.lastName}/>
              <Preview label="Date of birth" value={form.dateOfBirth}/><Preview label="Estimated age" value={form.estimatedAgeYears ? `${form.estimatedAgeYears} years` : ''}/>
              <Preview label="Gender" value={genderName}/><Preview label="Mobile number" value={form.mobileNumber}/>
              <Preview label="Alternate mobile" value={form.alternateMobile}/><Preview label="Email address" value={form.emailAddress}/>
              <Preview label="Address" value={[form.addressLine,form.city,form.state,form.pinCode].filter(Boolean).join(', ')}/>
              <Preview label="Identity document" value={[form.identityDocumentType,form.identityDocumentReference].filter(Boolean).join(' · ')}/>
              <Preview label="ABHA number" value={form.abhaNumber}/><Preview label="Document upload" value={file?.name}/>
              <Preview label="Emergency contact" value={[form.emergencyContactName,form.emergencyContactNumber,form.emergencyContactRelationship].filter(Boolean).join(' · ')}/>
              <Preview label="Parent / guardian" value={form.guardianName}/>
              {decision==='FAMILY' && <Preview label="Family relationship" value={`${familyPatient?.uhid ? `${familyPatient.uhid} · ` : ''}${familyPatient ? `${familyPatient.firstName||''} ${familyPatient.lastName||''}`.trim() : ''} · ${form.relationshipType||''}`}/>}
            </div>
            {Object.keys(errors).length > 0 && <p className="mt-4 text-sm text-red-700">Please go back and correct the highlighted validation errors.</p>}
          </section>}

          <div className="flex flex-wrap justify-between gap-3 border-t border-slate-100 pt-4">
            <button type="button" onClick={previousStep} disabled={step===0} className="rounded-lg border border-slate-300 px-5 py-2 font-semibold text-slate-700 disabled:cursor-not-allowed disabled:opacity-40">Previous</button>
            {step < 2 ? <button type="button" onClick={continueStep} className="rounded-lg bg-blue-600 px-6 py-2 font-semibold text-white">{step===1?'Preview registration':'Continue'}</button> : <button type="submit" disabled={isSubmitting||registerMutation.isPending} className="rounded-lg bg-blue-600 px-6 py-2 font-semibold text-white disabled:opacity-50">{isSubmitting||registerMutation.isPending?'Registering…':'Register Patient'}</button>}
          </div>
          {registerMutation.isError && <p role="alert" className="text-sm text-red-700">Registration failed: {registerMutation.error?.message || 'Please try again.'}</p>}
        </form>
      </Panel>
    </div>
  );
}

function inputClass(error) { return input + (error ? ' border-red-500 focus:border-red-500 focus:ring-red-100' : ''); }
function Section({title,open,onToggle,children}){return <section className="rounded-xl border border-slate-200"><button type="button" onClick={onToggle} className="flex w-full justify-between px-4 py-3 text-left font-semibold text-slate-800">{title}<span>{open?'−':'+'}</span></button>{open&&<div className="border-t border-slate-100 p-4">{children}</div>}</section>}
function Field({label,required,hint,error,children}){return <label className="block text-sm font-medium text-slate-700">{label}{required&&' *'}{children}{error&&<span className={errorText}>{error}</span>}{hint&&<span className="mt-1 block text-xs font-normal text-slate-500">{hint}</span>}</label>}
function Preview({label,value}){return <div className="min-w-0 border-b border-blue-100 pb-2"><p className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</p><p className="mt-1 break-words text-sm font-medium text-slate-900">{value||'—'}</p></div>}
function MobileMatch({rows,loading,decision,setDecision,related,setRelated,relationship,setRelationship}){return <div className="mt-4 rounded-lg border border-amber-200 bg-amber-50 p-4"><p className="font-semibold text-amber-900">This mobile number is already associated with another patient. Is the new patient a family member?</p>{loading?<p className="mt-2 text-sm">Checking authorized records…</p>:<><DataTable rows={rows} empty="No associated patient found." columns={[{label:'MRN',key:'uhid'},{label:'Patient',render:r=>`${r.firstName||''} ${r.lastName||''}`},{label:'Action',render:r=><Link className="font-semibold text-blue-700" to="/receptionist/patients/profile" state={{ patientId: r.id }}>Open profile</Link>}]}/>{rows.length>0&&<><div className="mt-3 flex flex-wrap gap-4 text-sm">{[['FAMILY','Yes — Family member'],['UNRELATED','No — Unrelated'],['VERIFY_LATER','Verify later']].map(([value,label])=><label key={value}><input type="radio" name="mobileDecision" checked={decision===value} onChange={()=>setDecision(value)}/> {label}</label>)}</div>{decision==='FAMILY'&&<div className="mt-3 grid gap-3 md:grid-cols-2"><select required className={input} value={related} onChange={e=>setRelated(e.target.value)}><option value="">Select existing patient</option>{rows.map(r=><option key={r.id} value={r.id}>{r.uhid} — {r.firstName} {r.lastName}</option>)}</select><select required className={input} value={relationship} onChange={e=>setRelationship(e.target.value)}><option value="">New patient is the selected relationship of the existing patient</option>{relationshipOptions.map(v=><option key={v} value={v}>{v.charAt(0)+v.slice(1).toLowerCase()}</option>)}</select></div>}</>}</>}</div>}

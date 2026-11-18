import './AddRadiologyServicePage.css';

import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, Button, Card, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { toast } from 'react-hot-toast';

import { useAdmin } from '../../../components/AdminContext';
import { AdminPage } from '../../../components/AdminPage';
import { useAdminQuery } from '../../../hooks/useAdminQuery';
import { catalogOptions } from '../../../services/catalogService';
import { write } from '../../../services/adminService';

const bodyPartOptions = ['Head', 'Brain', 'Neck', 'Chest', 'Abdomen', 'Pelvis', 'Spine', 'Upper Limb', 'Lower Limb', 'Whole Body', 'Other'];
const contrastOptions = ['Oral Contrast', 'IV Contrast', 'Both', 'Other'];
const reportingOptions = ['Radiologist Reporting', 'Preliminary Reporting', 'Other'];

const Field = ({ label, required = false, error, helperText, ...props }) => (
  <TextField fullWidth label={required ? `${label} *` : label} error={Boolean(error)} helperText={helperText} {...props} />
);

export default function AddRadiologyServicePage() {
  const { api, session, branch } = useAdmin();
  const navigate = useNavigate();
  const client = useQueryClient();
  const optionsQuery = useAdminQuery(['radiology-form-options'], (ctx) => catalogOptions(ctx.api, ctx.session, ctx.branch, 'radiology'));
  const modalityOptions = optionsQuery.data?.modality || [];
  const [form, setForm] = useState({ name: '', modalityId: '', modalityOther: '', description: '', bodyParts: [], bodyPartOther: '', contrastRequired: '', contrastType: '', contrastOther: '', preparationRequired: '', preparationInstructions: '', reportTat: '', tatUnit: 'HOURS', reportingMethod: '', reportingOther: '', specialInstructions: '', status: 'ACTIVE' });
  const [errors, setErrors] = useState({});
  const [saving, setSaving] = useState(false);
  const update = (name, value) => setForm((current) => ({ ...current, [name]: value }));
  const validate = () => {
    const next = {};
    if (!form.name.trim()) next.name = 'Service name is required.';
    if (!form.modalityId) next.modalityId = 'Imaging modality is required.';
    if (form.modalityId === 'OTHER' && !form.modalityOther.trim()) next.modalityOther = 'Other modality is required.';
    if (!form.bodyParts.length) next.bodyParts = 'Select at least one body part.';
    if (form.bodyParts.includes('Other') && !form.bodyPartOther.trim()) next.bodyPartOther = 'Other body part is required.';
    if (!form.contrastRequired) next.contrastRequired = 'Select Yes or No.';
    if (form.contrastRequired === 'YES' && !form.contrastType) next.contrastType = 'Contrast type is required.';
    if (form.contrastType === 'Other' && !form.contrastOther.trim()) next.contrastOther = 'Other contrast type is required.';
    if (!form.preparationRequired) next.preparationRequired = 'Select Yes or No.';
    if (form.preparationRequired === 'YES' && !form.preparationInstructions.trim()) next.preparationInstructions = 'Preparation instructions are required.';
    if (!form.reportTat || Number(form.reportTat) <= 0) next.reportTat = 'Report TAT must be positive.';
    if (form.reportingMethod === 'Other' && !form.reportingOther.trim()) next.reportingOther = 'Other reporting method is required.';
    setErrors(next); return Object.keys(next).length === 0;
  };
  const submit = async (event) => {
    event.preventDefault(); if (!validate() || saving) return; setSaving(true);
    try {
      const modality = modalityOptions.find((item) => item.id === form.modalityId);
      const bodyPart = [...form.bodyParts.filter((item) => item !== 'Other'), ...(form.bodyParts.includes('Other') ? [form.bodyPartOther.trim()] : [])].join(', ');
      const tat = Number(form.reportTat) * (form.tatUnit === 'DAYS' ? 1440 : 60);
      await write(api, 'post', '/api/v1/radiology/procedures', {
        name: form.name.trim(), modalityId: form.modalityId === 'OTHER' ? null : form.modalityId,
        bodyPart, description: form.description.trim() || null,
        patientPreparation: form.preparationRequired === 'YES' ? form.preparationInstructions.trim() : null,
        durationMinutes: tat,
        contrastRequirement: form.contrastRequired === 'YES' ? (form.contrastType === 'Other' ? form.contrastOther.trim() : form.contrastType) : 'NOT_REQUIRED',
        reportingTurnaround: `${form.reportTat} ${form.tatUnit.toLowerCase()}`,
        reportingDepartment: form.reportingMethod === 'Other' ? form.reportingOther.trim() : (form.reportingMethod || null),
        internalNotes: form.specialInstructions.trim() || null,
        status: form.status,
        modalityName: form.modalityId === 'OTHER' ? form.modalityOther.trim() : modality?.name,
      });
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
      toast.success('Radiology service created successfully.'); navigate('/hospital-admin/radiology-services');
    } catch (error) { setErrors({ form: error?.response?.data?.message || error.message || 'Unable to save radiology service.' }); } finally { setSaving(false); }
  };
  return <AdminPage title="Add Radiology Service" description="Configure imaging service details. Pricing remains with Hospital Owner.">
    <Card className="admin-section radiology-form-card"><form onSubmit={submit}>
      {errors.form && <Alert severity="error">{errors.form}</Alert>}
      <Typography variant="h6">01. Main Details</Typography>
      <div className="radiology-form-grid">
        <Field required label="Service Name" value={form.name} onChange={(e) => update('name', e.target.value)} error={errors.name} helperText={errors.name} />
        <Field required select label="Imaging Modality" value={form.modalityId} onChange={(e) => update('modalityId', e.target.value)} error={errors.modalityId} helperText={errors.modalityId}>{modalityOptions.map((item) => <MenuItem key={item.id} value={item.id}>{item.name}</MenuItem>)}<MenuItem value="OTHER">Other</MenuItem></Field>
        {form.modalityId === 'OTHER' && <Field required label="Other Modality" value={form.modalityOther} onChange={(e) => update('modalityOther', e.target.value)} error={errors.modalityOther} helperText={errors.modalityOther} />}
        <Field label="Service Code" value="Generated by backend on save" disabled />
        <Field required select label="Status" value={form.status} onChange={(e) => update('status', e.target.value)}><MenuItem value="ACTIVE">Active</MenuItem><MenuItem value="INACTIVE">Inactive</MenuItem></Field>
        <Field label="Description" multiline minRows={3} value={form.description} onChange={(e) => update('description', e.target.value)} />
      </div>
      <Typography variant="h6">02. Imaging Configuration</Typography>
      <div className="radiology-form-grid">
        <Field required select SelectProps={{ multiple: true }} label="Body Part" value={form.bodyParts} onChange={(e) => update('bodyParts', typeof e.target.value === 'string' ? e.target.value.split(',') : e.target.value)} error={errors.bodyParts} helperText={errors.bodyParts}>{bodyPartOptions.map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}</Field>
        {form.bodyParts.includes('Other') && <Field required label="Other Body Part" value={form.bodyPartOther} onChange={(e) => update('bodyPartOther', e.target.value)} error={errors.bodyPartOther} helperText={errors.bodyPartOther} />}
        <Field required select label="Contrast Required" value={form.contrastRequired} onChange={(e) => { update('contrastRequired', e.target.value); if (e.target.value === 'NO') { update('contrastType', ''); update('contrastOther', ''); } }} error={errors.contrastRequired} helperText={errors.contrastRequired}><MenuItem value="YES">Yes</MenuItem><MenuItem value="NO">No</MenuItem></Field>
        {form.contrastRequired === 'YES' && <Field required select label="Contrast Type" value={form.contrastType} onChange={(e) => update('contrastType', e.target.value)} error={errors.contrastType} helperText={errors.contrastType}>{contrastOptions.map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}</Field>}
        {form.contrastType === 'Other' && <Field required label="Other Contrast Type" value={form.contrastOther} onChange={(e) => update('contrastOther', e.target.value)} error={errors.contrastOther} helperText={errors.contrastOther} />}
        <Field required select label="Preparation Required" value={form.preparationRequired} onChange={(e) => { update('preparationRequired', e.target.value); if (e.target.value === 'NO') update('preparationInstructions', ''); }} error={errors.preparationRequired} helperText={errors.preparationRequired}><MenuItem value="YES">Yes</MenuItem><MenuItem value="NO">No</MenuItem></Field>
        {form.preparationRequired === 'YES' && <Field required label="Preparation Instructions" multiline minRows={3} value={form.preparationInstructions} onChange={(e) => update('preparationInstructions', e.target.value)} error={errors.preparationInstructions} helperText={errors.preparationInstructions} />}
      </div>
      <Typography variant="h6">03. Reporting Information</Typography>
      <div className="radiology-form-grid">
        <Field required type="number" label="Report TAT" value={form.reportTat} onChange={(e) => update('reportTat', e.target.value)} error={errors.reportTat} helperText={errors.reportTat} />
        <Field required select label="TAT Unit" value={form.tatUnit} onChange={(e) => update('tatUnit', e.target.value)}><MenuItem value="HOURS">Hours</MenuItem><MenuItem value="DAYS">Days</MenuItem></Field>
        <Field select label="Reporting Method" value={form.reportingMethod} onChange={(e) => update('reportingMethod', e.target.value)}>{reportingOptions.map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}</Field>
        {form.reportingMethod === 'Other' && <Field required label="Other Reporting Method" value={form.reportingOther} onChange={(e) => update('reportingOther', e.target.value)} error={errors.reportingOther} helperText={errors.reportingOther} />}
        <Field label="Special Instructions" multiline minRows={3} value={form.specialInstructions} onChange={(e) => update('specialInstructions', e.target.value)} />
      </div>
      <Stack direction="row" spacing={2} justifyContent="flex-end" sx={{ mt: 3 }}><Button onClick={() => navigate(-1)} disabled={saving}>Cancel</Button><Button type="submit" variant="contained" disabled={saving}>{saving ? 'Saving...' : 'Save Radiology Service'}</Button></Stack>
    </form></Card>
  </AdminPage>;
}

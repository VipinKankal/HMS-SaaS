import './AddLaboratoryTestPage.css';

import { toast } from 'react-hot-toast';
import { useMemo, useState } from 'react';
import AddIcon from '@mui/icons-material/Add';
import { useNavigate } from 'react-router-dom';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import { Box, Card, Alert, Stack, Button, Select, Divider, Checkbox, MenuItem, TextField, InputLabel, Typography, FormControl, ListItemText, OutlinedInput, FormHelperText, CircularProgress } from '@mui/material';

import { read } from '../../../services/adminService';
import { AdminPage } from '../../../components/AdminPage';
import { useAdmin } from '../../../components/AdminContext';
import { useAdminQuery } from '../../../hooks/useAdminQuery';

const CATEGORIES = ['Hematology', 'Biochemistry', 'Microbiology', 'Immunology', 'Serology', 'Clinical Pathology', 'Other'];
const SAMPLE_TYPES = ['Blood', 'Serum', 'Plasma', 'Urine', 'Stool', 'Sputum', 'Saliva', 'Swab', 'CSF', 'Body Fluid', 'Tissue', 'Other'];
const CONTAINERS = ['EDTA Tube (Purple)', 'Plain Tube (Red)', 'SST Tube (Yellow)', 'Sodium Citrate Tube (Blue)', 'Heparin Tube (Green)', 'Fluoride Tube (Grey)', 'Urine Container', 'Sterile Container', 'Stool Container', 'Swab Transport Medium', 'Blood Culture Bottle', 'Other'];
const REPORT_UNITS = ['Numerical', 'Descriptive', 'Positive / Negative', 'Percentage', 'Other'];
const METHODOLOGIES = ['Automated', 'Manual', 'Semi-Automated', 'Other'];
const RANGE_UNITS = ['mg/dL', 'g/dL', 'mmol/L', '10^9/L', 'U/L', 'Other'];

const initialForm = {
  testName: '', category: '', categoryCustom: '', description: '', sampleTypes: [], sampleTypeCustom: '', containers: [], containerCustom: '', minimumVolume: '', volumeUnit: 'mL', fastingRequired: 'NO', fastingDuration: '', reportTat: '', tatUnit: 'HOURS', reportUnit: '', reportUnitCustom: '', methodology: '', methodologyCustom: '', criticalValue: '', specialInstructions: '', status: 'ACTIVE',
};
const blankRange = () => ({ gender: 'BOTH', ageGroup: 'ADULT', minimum: '', maximum: '', unit: '', unitCustom: '' });

function Field({ error, children, className = '' }) {
  return <Box className={`lab-field ${className}`}>{children}{error && <FormHelperText error>{error}</FormHelperText>}</Box>;
}

function SelectField({ label, value, options, onChange, error, required = true }) {
  return <Field error={error}><TextField select fullWidth label={`${label}${required ? ' *' : ''}`} value={value} onChange={(event) => onChange(event.target.value)} error={!!error}>{options.map((option) => <MenuItem key={option} value={option}>{option}</MenuItem>)}</TextField></Field>;
}

function MultiSelect({ label, value, options, onChange, error }) {
  return <Field error={error}><FormControl fullWidth error={!!error}><InputLabel>{label} *</InputLabel><Select multiple value={value} onChange={(event) => onChange(event.target.value)} input={<OutlinedInput label={`${label} *`} />} renderValue={(selected) => selected.join(', ')}>{options.map((option) => <MenuItem key={option} value={option}><Checkbox checked={value.includes(option)} /><ListItemText primary={option} /></MenuItem>)}</Select></FormControl></Field>;
}

export default function AddLaboratoryTestPage() {
  const { api } = useAdmin();
  const navigate = useNavigate();
  const [form, setForm] = useState(initialForm);
  const [ranges, setRanges] = useState([blankRange()]);
  const [errors, setErrors] = useState({});
  const [saveError, setSaveError] = useState('');
  const [saving, setSaving] = useState(false);
  const optionsQuery = useAdminQuery(['laboratory-custom-options'], async ({ api: queryApi }) => read(queryApi, '/api/v1/branch/custom-options'));
  const customOptions = useMemo(() => {
    const result = {};
    (optionsQuery.data || []).forEach((option) => {
      const key = String(option.fieldKey || '').toLowerCase();
      result[key] ??= [];
      if (option.status === 'ACTIVE') result[key].push(option.optionValue);
    });
    return result;
  }, [optionsQuery.data]);
  const merged = (base, key) => [...new Set([...base, ...(customOptions[key] || [])])];
  const setValue = (name, value) => setForm((current) => ({ ...current, [name]: value }));
  const setOther = (name, customName, value) => setForm((current) => ({ ...current, [name]: value, ...(value !== 'Other' ? { [customName]: '' } : {}) }));
  const updateRange = (index, name, value) => setRanges((current) => current.map((range, row) => row === index ? { ...range, [name]: value, ...(name === 'unit' && value !== 'Other' ? { unitCustom: '' } : {}) } : range));
  const saveApi = async (method, path, payload) => {
    const response = await api[method](path, payload);
    if (response?.data?.success !== true) throw new Error(response?.data?.message || 'The request was not confirmed.');
    return response.data.data;
  };

  const validate = () => {
    const next = {};
    const required = (name, message) => { if (!String(form[name] ?? '').trim()) next[name] = message; };
    required('testName', 'Test name is required.'); required('category', 'Test category is required.');
    if (form.category === 'Other') required('categoryCustom', 'Enter the custom category.');
    if (!form.sampleTypes.length) next.sampleTypes = 'Select at least one sample type.';
    if (form.sampleTypes.includes('Other')) required('sampleTypeCustom', 'Enter the custom sample type.');
    if (!form.containers.length) next.containers = 'Select at least one container type.';
    if (form.containers.includes('Other')) required('containerCustom', 'Enter the custom container type.');
    if (form.minimumVolume === '' || Number(form.minimumVolume) <= 0) next.minimumVolume = 'Enter a positive sample volume.';
    required('volumeUnit', 'Volume unit is required.');
    if (form.fastingRequired === 'YES' && (form.fastingDuration === '' || Number(form.fastingDuration) <= 0)) next.fastingDuration = 'Enter fasting duration in hours.';
    if (form.reportTat === '' || Number(form.reportTat) <= 0) next.reportTat = 'Enter a positive report TAT.';
    required('tatUnit', 'TAT unit is required.'); required('reportUnit', 'Report unit is required.');
    if (form.reportUnit === 'Other') required('reportUnitCustom', 'Enter the custom report unit.');
    required('methodology', 'Methodology is required.');
    if (form.methodology === 'Other') required('methodologyCustom', 'Enter the custom methodology.');
    ranges.forEach((range, index) => {
      if (!range.unit) next[`range-${index}-unit`] = 'Unit is required.';
      if (range.unit === 'Other' && !range.unitCustom.trim()) next[`range-${index}-unitCustom`] = 'Enter the custom unit.';
      if (range.minimum === '' || range.maximum === '') next[`range-${index}-values`] = 'Enter minimum and maximum values.';
      if (range.minimum !== '' && range.maximum !== '' && Number(range.minimum) > Number(range.maximum)) next[`range-${index}-values`] = 'Minimum cannot exceed maximum.';
    });
    setErrors(next); return Object.keys(next).length === 0;
  };

  const save = async (event) => {
    event.preventDefault(); if (!validate()) return;
    setSaving(true); setSaveError('');
    try {
      const catalog = await read(api, '/api/v1/laboratory/catalog/options');
      const catalogCategories = Array.isArray(catalog?.categories) ? catalog.categories : [];
      const catalogSampleTypes = Array.isArray(catalog?.sampleTypes) ? catalog.sampleTypes : [];
      const selectedCategory = form.category === 'Other' ? form.categoryCustom.trim() : form.category;
      const selectedSampleType = form.sampleTypes.find((value) => value !== 'Other') || (form.sampleTypes.includes('Other') ? form.sampleTypeCustom.trim() : '');
      let categoryOption = catalogCategories.find((option) => String(option.name).toLowerCase() === selectedCategory.toLowerCase());
      if (!categoryOption && selectedCategory) {
        await saveApi('post', '/api/v1/lab-test-categories', { name: selectedCategory });
      }
      let sampleTypeOption = catalogSampleTypes.find((option) => String(option.name).toLowerCase() === selectedSampleType.toLowerCase());
      if (!sampleTypeOption && selectedSampleType) {
        await saveApi('post', '/api/v1/sample-types', { name: selectedSampleType, code: selectedSampleType.toUpperCase().replace(/[^A-Z0-9]+/g, '_').replace(/^_|_$/g, '').slice(0, 50), containerType: form.containers[0] || null, status: 'ACTIVE' });
      }
      const refreshedCatalog = await read(api, '/api/v1/laboratory/catalog/options');
      categoryOption = (refreshedCatalog?.categories || []).find((option) => String(option.name).toLowerCase() === selectedCategory.toLowerCase());
      sampleTypeOption = (refreshedCatalog?.sampleTypes || []).find((option) => String(option.name).toLowerCase() === selectedSampleType.toLowerCase());
      const customValues = [['test_category', form.category === 'Other' ? form.categoryCustom : ''], ['sample_type', form.sampleTypes.includes('Other') ? form.sampleTypeCustom : ''], ['container_type', form.containers.includes('Other') ? form.containerCustom : ''], ['report_unit', form.reportUnit === 'Other' ? form.reportUnitCustom : ''], ['methodology', form.methodology === 'Other' ? form.methodologyCustom : ''], ...ranges.filter((range) => range.unit === 'Other').map((range) => ['reference_unit', range.unitCustom])];
      const existing = new Set((optionsQuery.data || []).map((option) => `${String(option.fieldKey).toLowerCase()}::${String(option.optionValue).trim().toLowerCase()}`));
      for (const [fieldKey, optionValue] of customValues) if (optionValue.trim() && !existing.has(`${fieldKey}::${optionValue.trim().toLowerCase()}`)) await saveApi('post', '/api/v1/branch/custom-options', { fieldKey, optionValue: optionValue.trim() });
      const tatMinutes = Number(form.reportTat) * (form.tatUnit === 'DAYS' ? 1440 : 60);
      await saveApi('post', '/api/v1/lab-test-masters', {
        name: form.testName.trim(), code: null, description: form.description.trim() || null, sampleTypeId: sampleTypeOption?.id || null, price: null, turnaroundMinutes: tatMinutes, status: form.status, categoryId: categoryOption?.id || null, billingUnitId: null,
        turnaroundHours: Number(form.reportTat) * (form.tatUnit === 'DAYS' ? 24 : 1), preparationInstructions: form.specialInstructions.trim() || null,
        sampleContainer: form.containers.map((value) => value === 'Other' ? form.containerCustom.trim() : value).join(', '), collectionMethod: form.sampleTypes.map((value) => value === 'Other' ? form.sampleTypeCustom.trim() : value).join(', '), patientPreparation: null,
        fastingInstructions: form.fastingRequired === 'YES' ? `Fasting required for ${form.fastingDuration} hours.` : null, methodology: form.methodology === 'Other' ? form.methodologyCustom.trim() : form.methodology,
        testParameters: JSON.stringify({ reportUnit: form.reportUnit === 'Other' ? form.reportUnitCustom.trim() : form.reportUnit, tatUnit: form.tatUnit }), measurementUnits: ranges.map((range) => range.unit === 'Other' ? range.unitCustom.trim() : range.unit).join(', '), referenceRangeConfig: JSON.stringify(ranges), criticalValuePolicy: form.criticalValue.trim() || null, reportingDepartment: null, internalNotes: null,
      });
      toast.success('Laboratory test created successfully.'); navigate('/hospital-admin/laboratory-tests');
    } catch (error) { setSaveError(error?.response?.data?.message || error?.message || 'Unable to save laboratory test.'); } finally { setSaving(false); }
  };

  return <AdminPage title="Add Laboratory Test" description="Configure laboratory test details for your authorized branch.">
    <Box component="form" className="add-lab-form" noValidate onSubmit={save}>
      {saveError && <Alert severity="error" sx={{ mb: 2 }}>{saveError}</Alert>}
      {optionsQuery.isError && <Alert severity="warning" sx={{ mb: 2 }}>Custom branch options could not be loaded. You can still use predefined values.</Alert>}
      <Card className="lab-form-section"><Typography variant="h6">01. Basic Information</Typography><Typography className="lab-section-caption">Define the test identity and category.</Typography><Divider /><Box className="lab-form-grid">
        <Field error={errors.testName}><TextField fullWidth label="Test Name *" value={form.testName} onChange={(e) => setValue('testName', e.target.value)} error={!!errors.testName} /></Field>
        <SelectField label="Test Category" value={form.category} options={merged(CATEGORIES, 'test_category')} onChange={(value) => setOther('category', 'categoryCustom', value)} error={errors.category} />
        {form.category === 'Other' && <Field error={errors.categoryCustom}><TextField fullWidth label="Other Category *" value={form.categoryCustom} onChange={(e) => setValue('categoryCustom', e.target.value)} error={!!errors.categoryCustom} /></Field>}
        <Field className="lab-span-2"><TextField fullWidth multiline minRows={3} label="Description" value={form.description} onChange={(e) => setValue('description', e.target.value)} /></Field>
        <TextField fullWidth label="Test Code" value="Generated by backend on save" disabled helperText="Read-only" />
        <SelectField label="Status" value={form.status} options={['ACTIVE', 'INACTIVE']} onChange={(value) => setValue('status', value)} />
      </Box></Card>
      <Card className="lab-form-section"><Typography variant="h6">02. Sample Information</Typography><Typography className="lab-section-caption">Specify acceptable specimens and collection requirements.</Typography><Divider /><Box className="lab-form-grid">
        <MultiSelect label="Sample Type" value={form.sampleTypes} options={merged(SAMPLE_TYPES, 'sample_type')} onChange={(value) => setValue('sampleTypes', value)} error={errors.sampleTypes} />
        <MultiSelect label="Container Type" value={form.containers} options={merged(CONTAINERS, 'container_type')} onChange={(value) => setValue('containers', value)} error={errors.containers} />
        {form.sampleTypes.includes('Other') && <Field error={errors.sampleTypeCustom}><TextField fullWidth label="Other Sample Type *" value={form.sampleTypeCustom} onChange={(e) => setValue('sampleTypeCustom', e.target.value)} error={!!errors.sampleTypeCustom} /></Field>}
        {form.containers.includes('Other') && <Field error={errors.containerCustom}><TextField fullWidth label="Other Container Type *" value={form.containerCustom} onChange={(e) => setValue('containerCustom', e.target.value)} error={!!errors.containerCustom} /></Field>}
        <Field error={errors.minimumVolume}><TextField fullWidth type="number" label="Minimum Sample Volume *" value={form.minimumVolume} onChange={(e) => setValue('minimumVolume', e.target.value)} error={!!errors.minimumVolume} inputProps={{ min: 0, step: 'any' }} /></Field>
        <SelectField label="Volume Unit" value={form.volumeUnit} options={['mL', 'µL']} onChange={(value) => setValue('volumeUnit', value)} error={errors.volumeUnit} />
        <SelectField label="Fasting Required" value={form.fastingRequired} options={['YES', 'NO']} onChange={(value) => setForm((current) => ({ ...current, fastingRequired: value, fastingDuration: value === 'NO' ? '' : current.fastingDuration }))} />
        {form.fastingRequired === 'YES' && <Field error={errors.fastingDuration}><TextField fullWidth type="number" label="Fasting Duration (hours) *" value={form.fastingDuration} onChange={(e) => setValue('fastingDuration', e.target.value)} error={!!errors.fastingDuration} inputProps={{ min: 1 }} /></Field>}
      </Box></Card>
      <Card className="lab-form-section"><Typography variant="h6">03. Report Information</Typography><Typography className="lab-section-caption">Set turnaround and reporting behaviour.</Typography><Divider /><Box className="lab-form-grid">
        <Field error={errors.reportTat}><TextField fullWidth type="number" label="Report TAT *" value={form.reportTat} onChange={(e) => setValue('reportTat', e.target.value)} error={!!errors.reportTat} inputProps={{ min: 1 }} /></Field>
        <SelectField label="TAT Unit" value={form.tatUnit} options={['HOURS', 'DAYS']} onChange={(value) => setValue('tatUnit', value)} />
        <SelectField label="Report Unit" value={form.reportUnit} options={merged(REPORT_UNITS, 'report_unit')} onChange={(value) => setOther('reportUnit', 'reportUnitCustom', value)} error={errors.reportUnit} />
        {form.reportUnit === 'Other' && <Field error={errors.reportUnitCustom}><TextField fullWidth label="Other Report Unit *" value={form.reportUnitCustom} onChange={(e) => setValue('reportUnitCustom', e.target.value)} error={!!errors.reportUnitCustom} /></Field>}
        <SelectField label="Methodology" value={form.methodology} options={merged(METHODOLOGIES, 'methodology')} onChange={(value) => setOther('methodology', 'methodologyCustom', value)} error={errors.methodology} />
        {form.methodology === 'Other' && <Field error={errors.methodologyCustom}><TextField fullWidth label="Other Methodology *" value={form.methodologyCustom} onChange={(e) => setValue('methodologyCustom', e.target.value)} error={!!errors.methodologyCustom} /></Field>}
        <Field><TextField fullWidth label="Critical Value" value={form.criticalValue} onChange={(e) => setValue('criticalValue', e.target.value)} /></Field>
        <Field className="lab-span-2"><TextField fullWidth multiline minRows={3} label="Special Instructions" value={form.specialInstructions} onChange={(e) => setValue('specialInstructions', e.target.value)} /></Field>
      </Box></Card>
      <Card className="lab-form-section"><Box className="lab-section-heading-row"><Box><Typography variant="h6">04. Reference Range</Typography><Typography className="lab-section-caption">Add age and gender-specific expected values.</Typography></Box><Button startIcon={<AddIcon />} onClick={() => setRanges((current) => [...current, blankRange()])}>Add Reference Range</Button></Box><Divider /><Stack spacing={2}>
        {ranges.map((range, index) => <Box className="lab-range-row" key={index}><Typography className="lab-range-label">Range {index + 1}</Typography><SelectField label="Gender" value={range.gender} options={['MALE', 'FEMALE', 'BOTH']} onChange={(value) => updateRange(index, 'gender', value)} /><SelectField label="Age Group" value={range.ageGroup} options={['NEWBORN', 'INFANT', 'CHILD', 'ADULT', 'SENIOR']} onChange={(value) => updateRange(index, 'ageGroup', value)} /><TextField type="number" label="Minimum Value *" value={range.minimum} onChange={(e) => updateRange(index, 'minimum', e.target.value)} error={!!errors[`range-${index}-values`]} inputProps={{ step: 'any' }} /><TextField type="number" label="Maximum Value *" value={range.maximum} onChange={(e) => updateRange(index, 'maximum', e.target.value)} error={!!errors[`range-${index}-values`]} inputProps={{ step: 'any' }} /><SelectField label="Unit" value={range.unit} options={merged(RANGE_UNITS, 'reference_unit')} onChange={(value) => updateRange(index, 'unit', value)} error={errors[`range-${index}-unit`]} />{range.unit === 'Other' && <TextField label="Other Unit *" value={range.unitCustom} onChange={(e) => updateRange(index, 'unitCustom', e.target.value)} error={!!errors[`range-${index}-unitCustom`]} />}{ranges.length > 1 && <Button color="error" startIcon={<DeleteOutlineIcon />} onClick={() => setRanges((current) => current.filter((_, row) => row !== index))}>Remove</Button>}{errors[`range-${index}-values`] && <FormHelperText error>{errors[`range-${index}-values`]}</FormHelperText>}</Box>)}
      </Stack></Card>
      <Stack className="lab-form-actions" direction="row" justifyContent="flex-end" spacing={2}><Button onClick={() => navigate(-1)} disabled={saving}>Cancel</Button><Button type="submit" variant="contained" disabled={saving}>{saving ? <CircularProgress size={20} /> : 'Save Laboratory Test'}</Button></Stack>
    </Box>
  </AdminPage>;
}

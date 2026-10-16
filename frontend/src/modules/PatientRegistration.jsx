import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router-dom';
import { patientService } from '../services/patient';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useToast } from '../hooks/useToast';
import { useBranchContext } from '../hooks/useBranchContext';

export default function PatientRegistration() {
  const { selectedBranch } = useBranchContext();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const [isDuplicateChecking, setIsDuplicateChecking] = useState(false);
  const [duplicateWarning, setDuplicateWarning] = useState(null);

  const {
    register,
    handleSubmit,
    setValue,
    watch,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(patientRegistrationSchema),
    defaultValues: {
      consentGiven: false,
    },
  });

  const onSubmit = async (data) => {
    setIsDuplicateChecking(true);
    try {
      // Check for duplicates first
      const duplicateResult = await patientService.searchDuplicate({
        mobile: data.mobile,
        governmentId: data.governmentId,
      });

      if (duplicateResult && duplicateResult.matches && duplicateResult.matches.length > 0) {
        setDuplicateWarning(duplicateResult.matches[0]);
        return;
      }

      // Create patient
      const patientData = {
        ...data,
        branchId: selectedBranch?.id,
      };

      await patientService.create(patientData);
      navigate('/internal/patients');
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    } finally {
      setIsDuplicateChecking(false);
    }
  };

  const continueWithDuplicate = async (existingPatient) => {
    try {
      // User chose to continue with duplicate creation
      const patientData = {
        ...watch(),
        branchId: selectedBranch?.id,
      };
      await patientService.create(patientData);
      navigate('/internal/patients');
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  return (
    <div className="p-6 max-w-2xl">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Register Patient</h1>
        <Button onClick={() => navigate('/internal/patients')} variant="secondary">
          Cancel
        </Button>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-6 bg-white p-6 rounded-xl shadow-sm border border-slate-200">
        <h2 className="text-lg font-semibold text-slate-900 border-b border-slate-200 pb-2 mb-4">
          Personal Information
        </h2>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">First Name</label>
            <Input
              {...register('firstName')}
              placeholder="First name"
              error={errors.firstName?.message}
            />
            {errors.firstName && (
              <p className="text-xs text-red-600">{errors.firstName.message}</p>
            )}
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Middle Name</label>
            <Input {...register('middleName')} placeholder="Middle name" />
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Last Name</label>
            <Input
              {...register('lastName')}
              placeholder="Last name"
              error={errors.lastName?.message}
            />
            {errors.lastName && (
              <p className="text-xs text-red-600">{errors.lastName.message}</p>
            )}
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Date of Birth</label>
            <Input type="date" {...register('dateOfBirth')} />
            {errors.dateOfBirth && (
              <p className="text-xs text-red-600">{errors.dateOfBirth.message}</p>
            )}
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Gender</label>
            <Select
              {...register('gender')}
              options={[
                { value: 'MALE', label: 'Male' },
                { value: 'FEMALE', label: 'Female' },
                { value: 'OTHER', label: 'Other' },
              ]}
              error={errors.gender?.message}
            />
            {errors.gender && <p className="text-xs text-red-600">{errors.gender.message}</p>}
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Blood Group</label>
            <Input {...register('bloodGroup')} placeholder="e.g. A+" />
          </div>
        </div>

        <h2 className="text-lg font-semibold text-slate-900 border-b border-slate-200 pb-2 mb-4 mt-6">
          Contact Information
        </h2>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Mobile</label>
            <Input
              {...register('mobile')}
              placeholder="+1 234 567 8900"
              error={errors.mobile?.message}
            />
            {errors.mobile && <p className="text-xs text-red-600">{errors.mobile.message}</p>}
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Email</label>
            <Input {...register('email')} placeholder="email@example.com" />
            {errors.email && <p className="text-xs text-red-600">{errors.email.message}</p>}
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Address</label>
            <Input {...register('address')} placeholder="Street address" />
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">City</label>
            <Input {...register('city')} placeholder="City" />
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">State</label>
            <Input {...register('state')} placeholder="State" />
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Postal Code</label>
            <Input {...register('postalCode')} placeholder="Postal code" />
          </div>
        </div>

        <h2 className="text-lg font-semibold text-slate-900 border-b border-slate-200 pb-2 mb-4 mt-6">
          Identifiers
        </h2>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Government ID</label>
            <Input {...register('governmentId')} placeholder="SSN, Passport, etc." />
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium text-slate-700">Other Identifier</label>
            <Input {...register('otherIdentifier')} placeholder="Other ID" />
          </div>
        </div>

        <h2 className="text-lg font-semibold text-slate-900 border-b border-slate-200 pb-2 mb-4 mt-6">
          Consent
        </h2>

        <div className="flex items-start gap-3">
          <input
            {...register('consentGiven')}
            type="checkbox"
            className="mt-px rounded border border-slate-300 text-brand-600 focus:ring-brand-500"
          />
          <div className="space-y-1">
            <p className="text-sm text-slate-700">
              I consent to the collection and processing of my personal and health information
              as described in our privacy policy.
            </p>
            {errors.consentGiven && (
              <p className="text-xs text-red-600">{errors.consentGiven.message}</p>
            )}
          </div>
        </div>

        {duplicateWarning && (
          <div className="bg-amber-50 border border-amber-200 rounded-lg p-4 mb-6">
            <h3 className="text-sm font-bold text-amber-900 mb-2">Possible Duplicate Found</h3>
            <p className="text-sm text-amber-800 mb-3">
              A patient with similar details already exists:
              <br />
              <strong>{duplicateWarning.name || duplicateWarning.firstName} {duplicateWarning.lastName}</strong>
              ({duplicateWarning.mobile || duplicateWarning.mobileNumber})
            </p>
            <div className="flex gap-2">
              <Button
                variant="outline"
                onClick={() => {
                  setDuplicateWarning(null);
                  navigate(`/internal/patients/${duplicateWarning.uhid || duplicateWarning.id}`);
                }}
              >
                Open Existing Record
              </Button>
              <Button
                variant="danger"
                onClick={() => continueWithDuplicate(duplicateWarning)}
                disabled={isSubmitting}
              >
                Continue Creating New Record
              </Button>
            </div>
          </div>
        )}

        <Button
          type="submit"
          disabled={isSubmitting || isDuplicateChecking}
          variant="primary"
          className="w-full"
        >
          {isSubmitting ? 'Registering...' : 'Register Patient'}
        </Button>
      </form>
    </div>
  );
}
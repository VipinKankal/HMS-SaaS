import { Select, MenuItem } from '@mui/material';
import React, { useRef, useState, useEffect } from 'react';
import { X, Plus, Search, XCircle, BedDouble, CheckCircle2 } from 'lucide-react';

import { fetchPaymentMethods } from '../../billing/services/billingApi';
import { IndianPhoneInput } from '../../../../../components/IndianPhoneInput';
import {
  fetchPatient,
  fetchAllBeds,
  searchPatients,
  createAdmission,
  fetchAvailableBeds,
  fetchEligibleDoctors,
  fetchEffectiveBedPricing,
  fetchAdmissionTypeOptions,
  fetchEffectiveAdmissionPricing,
} from '../services/ipdApi';

function displayName(patient) {
  return [patient?.firstName, patient?.middleName, patient?.lastName]
    .filter((part) => typeof part === 'string' && part.trim())
    .join(' ');
}

function isPriceReady(pricing, expectedStatus) {
  return pricing?.status === expectedStatus && pricing.price;
}

function bedLabel(bed) {
  return `${bed.wardName || bed.wardId || 'Ward'} / Room ${bed.roomNumber || '—'} / Bed ${bed.bedNumber || bed.id}`;
}

export function IPDAdmissionForm({
  sessionRole,
  showAvailableBedAlias = false,
  onCancel = () => {},
  onSubmit = () => {},
}) {
  const drawerRef = useRef(null);
  const now = new Date();
  const localDate = [
    now.getFullYear(),
    String(now.getMonth() + 1).padStart(2, '0'),
    String(now.getDate()).padStart(2, '0'),
  ].join('-');
  const localTime = [
    String(now.getHours()).padStart(2, '0'),
    String(now.getMinutes()).padStart(2, '0'),
  ].join(':');
  const [loading, setLoading] = useState(true);
  const [loadingError, setLoadingError] = useState('');
  const [beds, setBeds] = useState([]);
  const [inventoryBeds, setInventoryBeds] = useState([]);
  const [inventoryError, setInventoryError] = useState('');
  const [inventoryLoading, setInventoryLoading] = useState(true);
  const [admissionTypeOptions, setAdmissionTypeOptions] = useState([]);
  const [admissionTypeOptionsLoaded, setAdmissionTypeOptionsLoaded] = useState(false);
  const [admissionTypeOptionsLoading, setAdmissionTypeOptionsLoading] = useState(true);
  const [admissionTypeError, setAdmissionTypeError] = useState('');
  const [admissionTypeAttempt, setAdmissionTypeAttempt] = useState(0);
  const [doctors, setDoctors] = useState([]);
  const [doctorError, setDoctorError] = useState('');
  const [patientQuery, setPatientQuery] = useState('');
  const [patientResults, setPatientResults] = useState([]);
  const [selectedPatient, setSelectedPatient] = useState(null);
  const [admissionTypeCode, setAdmissionTypeCode] = useState('');
  const [admissionDate, setAdmissionDate] = useState(localDate);
  const [admissionTime, setAdmissionTime] = useState(localTime);
  const [admissionSource, setAdmissionSource] = useState('OPD');
  const [admissionPriority, setAdmissionPriority] = useState('ROUTINE');
  const [wardId, setWardId] = useState('');
  const [roomId, setRoomId] = useState('');
  const [admittingDoctorId, setAdmittingDoctorId] = useState('');
  const [attendingDoctorId, setAttendingDoctorId] = useState('');
  const [referringDoctorName, setReferringDoctorName] = useState('');
  const [referringHospital, setReferringHospital] = useState('');
  const [departmentSpecialty, setDepartmentSpecialty] = useState('');
  const [referralNotes, setReferralNotes] = useState('');
  const [paymentCategory, setPaymentCategory] = useState('SELF_PAY');
  const [insuranceCompany, setInsuranceCompany] = useState('');
  const [policyNumber, setPolicyNumber] = useState('');
  const [tpaName, setTpaName] = useState('');
  const [corporateCompanyName, setCorporateCompanyName] = useState('');
  const [preAuthorizationNumber, setPreAuthorizationNumber] = useState('');
  const [estimatedDepositAmount, setEstimatedDepositAmount] = useState('');
  const [amountReceived, setAmountReceived] = useState('');
  const [paymentChoice, setPaymentChoice] = useState('PAY_LATER');
  const [paymentMethods, setPaymentMethods] = useState([]);
  const [paymentMethodsLoading, setPaymentMethodsLoading] = useState(true);
  const [paymentMethodId, setPaymentMethodId] = useState('');
  const [admissionPricing, setAdmissionPricing] = useState(null);
  const [admissionPricingLoading, setAdmissionPricingLoading] = useState(false);
  const [admissionPricingError, setAdmissionPricingError] = useState('');
  const [attendantName, setAttendantName] = useState('');
  const [attendantRelationship, setAttendantRelationship] = useState('');
  const [attendantMobile, setAttendantMobile] = useState('');
  const [reason, setReason] = useState('');
  const [bedId, setBedId] = useState('');
  const [bedPricing, setBedPricing] = useState(null);
  const [bedPricingError, setBedPricingError] = useState('');
  const [bedPricingAttempt, setBedPricingAttempt] = useState(0);
  const [bedPricingLoading, setBedPricingLoading] = useState(false);
  const [showDoctorInfo, setShowDoctorInfo] = useState(false);
  const [showAttendantInfo, setShowAttendantInfo] = useState(false);
  const [showInsuranceInfo, setShowInsuranceInfo] = useState(false);
  const [searching, setSearching] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [step, setStep] = useState('details');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [completedAdmission, setCompletedAdmission] = useState(null);

  const financialRows = completedAdmission
    ? completedAdmission.financialReviewRequired
      ? [
          ['Billing status', 'Pending financial review'],
          [
            'Review note',
            'The admission tariff requires financial review; no bill or receipt was issued.',
          ],
        ]
      : [
          ['Billing status', completedAdmission.billingStatus],
          ['Bill number', completedAdmission.billNumber],
          ['Total charges', completedAdmission.totalCharges],
          ['Paid amount', completedAdmission.paidAmount],
          ['Outstanding amount', completedAdmission.outstandingAmount],
          ['Payment status', completedAdmission.paymentStatus],
          ['Receipt number', completedAdmission.receiptNumber],
        ].filter(([, value]) => value !== null && value !== undefined && value !== '')
    : [];

  useEffect(() => {
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.body.style.overflow = previousOverflow;
    };
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    setLoading(true);
    setLoadingError('');
    Promise.allSettled([
      fetchAvailableBeds(sessionRole, { signal: controller.signal }),
      fetchAllBeds(sessionRole, { signal: controller.signal }),
      fetchEligibleDoctors(sessionRole, { signal: controller.signal }),
    ])
      .then(([bedsResult, inventoryResult, doctorsResult]) => {
        if (!active) return;
        const failures = [];
        if (bedsResult.status === 'fulfilled') {
          setBeds(
            bedsResult.value.filter((bed) => String(bed.status).toUpperCase() === 'AVAILABLE')
          );
        } else {
          failures.push(bedsResult.reason?.message || 'Available beds could not be loaded.');
        }
        if (inventoryResult.status === 'fulfilled') {
          setInventoryBeds(inventoryResult.value.content);
          setInventoryError('');
        } else {
          setInventoryError(
            inventoryResult.reason?.message || 'Bed availability counts could not be loaded.'
          );
        }
        if (doctorsResult.status === 'fulfilled') {
          setDoctors(doctorsResult.value);
          setDoctorError('');
        } else {
          setDoctorError(doctorsResult.reason?.message || 'Eligible doctors could not be loaded.');
        }
        setLoadingError(failures.join(' '));
      })
      .finally(() => {
        if (active) {
          setInventoryLoading(false);
          setLoading(false);
        }
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [sessionRole]);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    setAdmissionTypeOptionsLoading(true);
    setAdmissionTypeError('');
    fetchAdmissionTypeOptions(sessionRole, { signal: controller.signal })
      .then((options) => {
        if (!active) return;
        setAdmissionTypeOptions(options);
        setAdmissionTypeOptionsLoaded(true);
      })
      .catch((requestError) => {
        if (!active) return;
        setAdmissionTypeError(requestError.message || 'Admission types could not be loaded.');
        setAdmissionTypeOptionsLoaded(true);
      })
      .finally(() => {
        if (active) setAdmissionTypeOptionsLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [sessionRole, admissionTypeAttempt]);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    setPaymentMethodsLoading(true);
    fetchPaymentMethods({ signal: controller.signal })
      .then((methods) => {
        if (active) setPaymentMethods(methods);
      })
      .catch(() => {
        if (active) setPaymentMethods([]);
      })
      .finally(() => {
        if (active) setPaymentMethodsLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, []);

  useEffect(() => {
    let active = true;
    setBedPricing(null);
    setBedPricingError('');
    setBedPricingLoading(Boolean(bedId));
    if (!bedId)
      return () => {
        active = false;
      };

    fetchEffectiveBedPricing(bedId, sessionRole)
      .then((pricing) => {
        if (active) setBedPricing(pricing);
      })
      .catch((requestError) => {
        if (active) setBedPricingError(requestError.message || 'Bed pricing could not be loaded.');
      })
      .finally(() => {
        if (active) setBedPricingLoading(false);
      });
    return () => {
      active = false;
    };
  }, [bedId, sessionRole, bedPricingAttempt]);

  useEffect(() => {
    if (paymentChoice !== 'PAY_NOW') return undefined;
    let active = true;
    setAdmissionPricing(null);
    setAdmissionPricingError('');
    setAdmissionPricingLoading(true);
    fetchEffectiveAdmissionPricing(sessionRole)
      .then((pricing) => {
        if (
          !pricing ||
          !['CONFIGURED', 'PRICING_REQUIRED'].includes(pricing.status) ||
          (pricing.status === 'CONFIGURED' &&
            (pricing.price?.amount === null ||
              pricing.price?.amount === undefined ||
              !Number.isFinite(Number(pricing.price.amount))))
        ) {
          throw new Error('Admission bill pricing response is invalid.');
        }
        if (active) setAdmissionPricing(pricing);
      })
      .catch((requestError) => {
        if (active) {
          setAdmissionPricingError(
            requestError.message || 'Admission bill amount could not be loaded.'
          );
        }
      })
      .finally(() => {
        if (active) setAdmissionPricingLoading(false);
      });
    return () => {
      active = false;
    };
  }, [paymentChoice, sessionRole]);

  const wardOptions = [
    ...new Map(
      inventoryBeds
        .filter((bed) => bed.wardId)
        .map((bed) => [bed.wardId, { id: bed.wardId, label: bed.wardName || bed.wardId }])
    ).values(),
  ];
  const roomOptions = [
    ...new Map(
      inventoryBeds
        .filter((bed) => bed.wardId === wardId && bed.roomId)
        .map((bed) => [bed.roomId, { id: bed.roomId, label: bed.roomNumber || bed.roomId }])
    ).values(),
  ];
  const bedOptions = beds
    .filter((bed) => {
      if (!wardId && !roomId) return true;
      const bedWard = bed.wardId || bed.wardName;
      const bedRoom = bed.roomId || bed.roomNumber;
      return (!wardId || bedWard === wardId) && (!roomId || bedRoom === roomId);
    })
    .sort((left, right) =>
      String(left.bedNumber || left.id).localeCompare(
        String(right.bedNumber || right.id),
        undefined,
        { numeric: true, sensitivity: 'base' }
      )
    );
  const selectedBed = bedOptions.find((bed) => bed.id === bedId);
  const selectableBedIds = new Set(beds.map((bed) => bed.id));
  const bedsInSelection = inventoryBeds.filter(
    (bed) => (!wardId || bed.wardId === wardId) && (!roomId || bed.roomId === roomId)
  );
  const availableCount = bedsInSelection.filter((bed) => selectableBedIds.has(bed.id)).length;
  const notAvailableCount = bedsInSelection.length - availableCount;
  const admissionBillTotal =
    isPriceReady(bedPricing, 'PRICE_READY') &&
    bedPricing.price.amount !== null &&
    bedPricing.price.amount !== undefined
      ? Number(bedPricing.price.amount)
      : null;
  const admissionBillTotalAvailable =
    admissionBillTotal !== null && Number.isFinite(admissionBillTotal);
  const receivedAmountValue = amountReceived === '' ? 0 : Number(amountReceived);
  const remainingAmount =
    admissionBillTotalAvailable && Number.isFinite(receivedAmountValue)
      ? Math.max(0, Number((admissionBillTotal - receivedAmountValue).toFixed(2)))
      : null;
  const amountReceivedExceedsAdmissionTotal =
    admissionBillTotalAvailable &&
    amountReceived !== '' &&
    Number(amountReceived) > admissionBillTotal;
  const attendantMobileInvalid =
    attendantMobile.trim() !== '' && !/^\+?[0-9]{10,15}$/.test(attendantMobile.trim());
  const estimatedDepositInvalid =
    estimatedDepositAmount !== '' &&
    (!Number.isFinite(Number(estimatedDepositAmount)) || Number(estimatedDepositAmount) < 0);
  const amountReceivedInvalid =
    amountReceived !== '' &&
    (!Number.isFinite(Number(amountReceived)) ||
      Number(amountReceived) < 0 ||
      amountReceivedExceedsAdmissionTotal);
  const valid = Boolean(
    selectedPatient?.id &&
      admissionTypeCode &&
      admissionDate &&
      admissionTime &&
      admissionSource &&
      admissionPriority &&
      bedId &&
      !attendantMobileInvalid &&
      !estimatedDepositInvalid &&
      !amountReceivedInvalid &&
      (paymentChoice !== 'PAY_NOW' ||
        (paymentMethodId && Number(amountReceived) > 0 && admissionBillTotalAvailable)) &&
      isPriceReady(bedPricing, 'PRICE_READY')
  );

  useEffect(() => {
    const query = patientQuery.trim();
    if (selectedPatient || query.length < 2) {
      setPatientResults([]);
      setSearching(false);
      return undefined;
    }

    setSearching(true);
    setError('');
    const timer = window.setTimeout(async () => {
      try {
        const results = await searchPatients(query, sessionRole);
        setPatientResults(results);
        if (results.length === 0) setError('No matching patients were found.');
      } catch (requestError) {
        setPatientResults([]);
        setError(requestError.message || 'Patient search failed.');
      } finally {
        setSearching(false);
      }
    }, 250);

    return () => window.clearTimeout(timer);
  }, [patientQuery, selectedPatient, sessionRole]);

  async function handlePatientSelect(patient) {
    if (!patient?.id) {
      setError('The selected patient record does not include a patient ID.');
      return;
    }
    setError('');
    try {
      const result = await fetchPatient(patient.id, sessionRole);
      if (result?.id !== patient.id) {
        throw new Error('The patient profile could not be verified.');
      }
      setSelectedPatient(result);
      setPatientQuery(displayName(result) || result.uhid || '');
      setPatientResults([]);
    } catch (requestError) {
      setError(requestError.message || 'The selected patient could not be loaded.');
    }
  }

  async function handleConfirm() {
    if (submitting || success || !valid || !selectedBed) return;
    setError('');
    setSuccess('');
    setSubmitting(true);
    try {
      const [currentBeds, currentBedPricing] = await Promise.all([
        fetchAvailableBeds(sessionRole),
        fetchEffectiveBedPricing(bedId, sessionRole),
      ]);
      if (
        !currentBeds.some(
          (bed) => bed.id === bedId && String(bed.status).toUpperCase() === 'AVAILABLE'
        )
      ) {
        setBeds(currentBeds.filter((bed) => String(bed.status).toUpperCase() === 'AVAILABLE'));
        setStep('details');
        setBedId('');
        setError('The selected bed is no longer available. Choose another available bed.');
        return;
      }
      if (!isPriceReady(currentBedPricing, 'PRICE_READY')) {
        setStep('details');
        setError('Published bed pricing must be available before admission.');
        return;
      }
      const created = await createAdmission(
        {
          patientId: selectedPatient.id,
          admissionTypeCode,
          admissionDate,
          admissionTime,
          admissionSource,
          admissionPriority,
          admittingDoctorId: admittingDoctorId || null,
          attendingDoctorId: attendingDoctorId || null,
          referringDoctorName: referringDoctorName.trim() || null,
          referringHospital: referringHospital.trim() || null,
          departmentSpecialty: departmentSpecialty.trim() || null,
          referralNotes: referralNotes.trim() || null,
          paymentCategory,
          insuranceCompany: insuranceCompany.trim() || null,
          policyNumber: policyNumber.trim() || null,
          tpaName: tpaName.trim() || null,
          corporateCompanyName: corporateCompanyName.trim() || null,
          preAuthorizationNumber: preAuthorizationNumber.trim() || null,
          estimatedDepositAmount:
            estimatedDepositAmount === '' ? null : Number(estimatedDepositAmount),
          attendantName: attendantName.trim() || null,
          attendantRelationship: attendantRelationship.trim() || null,
          attendantMobile: attendantMobile.trim() || null,
          paymentChoice,
          paymentMethodId: paymentChoice === 'PAY_NOW' ? paymentMethodId : null,
          amountReceived:
            paymentChoice === 'PAY_NOW' && amountReceived !== '' ? Number(amountReceived) : null,
          bedId,
          reason: reason.trim() || null,
        },
        sessionRole
      );
      setSuccess('Admission created successfully.');
      setCompletedAdmission(created);
    } catch (requestError) {
      setError(requestError.message || 'Admission could not be created.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-admission-drawer-backdrop">
      <div
        ref={drawerRef}
        className="ipd-admission-drawer"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ipd-admission-title"
        tabIndex="-1"
        onKeyDown={(event) => {
          if (event.key === 'Tab') {
            const focusable = drawerRef.current?.querySelectorAll(
              'button:not(:disabled), input:not(:disabled), select:not(:disabled), textarea:not(:disabled), [href], [tabindex]:not([tabindex="-1"])'
            );
            if (!focusable?.length) return;
            const first = focusable[0];
            const last = focusable[focusable.length - 1];
            if (event.shiftKey && document.activeElement === first) {
              event.preventDefault();
              last.focus();
            } else if (!event.shiftKey && document.activeElement === last) {
              event.preventDefault();
              first.focus();
            }
          }
        }}
      >
        <div className="ipd-modal-header">
          <div className="ipd-modal-title-group">
            <span className="ipd-modal-icon">
              <BedDouble size={18} />
            </span>
            <div>
              <h3 id="ipd-admission-title" className="ipd-modal-title">
                New IPD admission
              </h3>
            </div>
          </div>
          <button
            type="button"
            className="ipd-modal-close"
            aria-label="Close"
            autoFocus
            onClick={onCancel}
          >
            <X size={16} />
          </button>
        </div>

        <form
          className="ipd-modal-body"
          onSubmit={(event) => {
            event.preventDefault();
            if (step === 'details' && valid) setStep('review');
            else if (step === 'review') handleConfirm();
          }}
        >
          {error && (
            <div className="ipd-form-alert ipd-form-alert-error" role="alert">
              {error}
            </div>
          )}
          {success && (
            <div className="ipd-form-alert" role="status">
              {success}
            </div>
          )}
          {financialRows.length > 0 && (
            <div className="ipd-admission-financial-result" aria-live="polite">
              {financialRows.map(([label, value]) => (
                <div className="ipd-review-row" key={label}>
                  <span>{label}</span>
                  <strong>{String(value)}</strong>
                </div>
              ))}
            </div>
          )}

          {loading && (
            <div className="ipd-form-status" role="status">
              Loading admission options…
            </div>
          )}
          {!loading && loadingError && (
            <div className="ipd-form-alert ipd-form-alert-error" role="alert">
              <div>{loadingError}</div>
            </div>
          )}

          {!loading && step === 'details' && (
            <>
              <div className="ipd-variant-group">
                <div className="ipd-variant-eyebrow">
                  <span>ADMISSION DETAILS</span>
                </div>
                <h4 className="ipd-variant-heading">Admission Details</h4>

                <div className="ipd-form-group">
                  <label htmlFor="ipd-patient-search">Search patient</label>
                  <div className="ipd-patient-search">
                    <Search size={15} className="ipd-patient-search-icon" />
                    <input
                      id="ipd-patient-search"
                      placeholder="Patient name, UHID, or mobile"
                      value={patientQuery}
                      onChange={(event) => {
                        setPatientQuery(event.target.value);
                        setSelectedPatient(null);
                        setPatientResults([]);
                      }}
                      autoComplete="off"
                    />
                    {searching && <span className="ipd-patient-searching">Searching…</span>}
                    {patientResults.length > 0 && (
                      <div className="ipd-patient-dropdown" role="listbox">
                        {patientResults.map((patient) => (
                          <button
                            type="button"
                            role="option"
                            key={patient.id}
                            onClick={() => handlePatientSelect(patient)}
                          >
                            <span>
                              <strong>{displayName(patient) || 'Patient'}</strong>
                              <small>{patient.uhid || patient.id}</small>
                            </span>
                            <CheckCircle2 size={16} />
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                </div>

                <div className="ipd-form-grid-2">
                  <div className="ipd-form-group ipd-patient-verified">
                    <label htmlFor="ipd-patient-name">Patient Name (Auto-filled)</label>
                    <div className="ipd-patient-name">
                      <input
                        id="ipd-patient-name"
                        value={
                          selectedPatient
                            ? displayName(selectedPatient) || selectedPatient.uhid
                            : ''
                        }
                        placeholder="Select a patient above"
                        readOnly
                      />
                      {selectedPatient && <CheckCircle2 size={18} aria-label="Verified patient" />}
                    </div>
                  </div>

                  <div className="ipd-form-group">
                    <label id="ipd-admission-type-label" htmlFor="ipd-admission-type">
                      Admission type
                    </label>
                    <div className="ipd-select-wrap full">
                      <Select
                        id="ipd-admission-type"
                        labelId="ipd-admission-type-label"
                        value={admissionTypeCode}
                        required
                        disabled={admissionTypeOptionsLoading || admissionTypeOptions.length === 0}
                        displayEmpty
                        fullWidth
                        size="small"
                        onChange={(event) => setAdmissionTypeCode(event.target.value)}
                      >
                        <MenuItem value="">Select an admission type</MenuItem>
                        {admissionTypeOptions.map((option) => (
                          <MenuItem key={option.code} value={option.code}>
                            {option.label}
                          </MenuItem>
                        ))}
                      </Select>
                    </div>
                    {admissionTypeOptionsLoading && (
                      <span className="ipd-form-hint" role="status">
                        Loading admission types…
                      </span>
                    )}
                    {admissionTypeError && (
                      <>
                        <span className="ipd-form-alert ipd-form-alert-error" role="alert">
                          {admissionTypeError}
                        </span>
                        <button
                          type="button"
                          className="ipd-btn-secondary"
                          disabled={admissionTypeOptionsLoading}
                          onClick={() => setAdmissionTypeAttempt((attempt) => attempt + 1)}
                        >
                          {admissionTypeOptionsLoading ? 'Retrying…' : 'Retry admission types'}
                        </button>
                      </>
                    )}
                    {admissionTypeOptionsLoaded &&
                      admissionTypeOptions.length === 0 &&
                      !admissionTypeError && (
                        <span className="ipd-form-hint" role="status">
                          No admission type options are available.
                        </span>
                      )}
                  </div>
                </div>

                <div className="ipd-admission-meta-grid">
                  <div className="ipd-form-group">
                    <label htmlFor="ipd-admission-date">Admission date</label>
                    <input
                      id="ipd-admission-date"
                      type="date"
                      value={admissionDate}
                      required
                      onChange={(event) => setAdmissionDate(event.target.value)}
                    />
                  </div>
                  <div className="ipd-form-group">
                    <label htmlFor="ipd-admission-time">Admission time</label>
                    <input
                      id="ipd-admission-time"
                      type="time"
                      value={admissionTime}
                      required
                      onChange={(event) => setAdmissionTime(event.target.value)}
                    />
                  </div>
                  <div className="ipd-form-group">
                    <label id="ipd-admission-source-label" htmlFor="ipd-admission-source">
                      Admission source
                    </label>
                    <div className="ipd-select-wrap full">
                      <Select
                        id="ipd-admission-source"
                        labelId="ipd-admission-source-label"
                        value={admissionSource}
                        required
                        fullWidth
                        size="small"
                        onChange={(event) => setAdmissionSource(event.target.value)}
                      >
                        <MenuItem value="OPD">OPD</MenuItem>
                        <MenuItem value="EMERGENCY">Emergency</MenuItem>
                        <MenuItem value="DOCTOR_REFERRAL">Doctor Referral</MenuItem>
                        <MenuItem value="DIRECT">Direct</MenuItem>
                        <MenuItem value="HOSPITAL_TRANSFER">Hospital Transfer</MenuItem>
                      </Select>
                    </div>
                  </div>
                  <div className="ipd-form-group">
                    <label id="ipd-admission-priority-label" htmlFor="ipd-admission-priority">
                      Admission priority
                    </label>
                    <div className="ipd-select-wrap full">
                      <Select
                        id="ipd-admission-priority"
                        labelId="ipd-admission-priority-label"
                        value={admissionPriority}
                        required
                        fullWidth
                        size="small"
                        onChange={(event) => setAdmissionPriority(event.target.value)}
                      >
                        <MenuItem value="ROUTINE">Routine</MenuItem>
                        <MenuItem value="URGENT">Urgent</MenuItem>
                        <MenuItem value="EMERGENCY">Emergency</MenuItem>
                      </Select>
                    </div>
                  </div>
                </div>
              </div>

              <div className="ipd-variant-group">
                <div className="ipd-variant-eyebrow">
                  <span>BED ALLOCATION</span>
                </div>
                <h4 className="ipd-variant-heading">Ward / Room / Bed Allocation</h4>

                <div className="ipd-variant-card">
                  <div className="ipd-bed-availability" aria-label="Bed availability counts">
                    <span className="ipd-bed-availability-count is-available">
                      <CheckCircle2 size={16} aria-hidden="true" />
                      <span>Available</span>
                      <strong>{inventoryLoading || inventoryError ? '—' : availableCount}</strong>
                    </span>
                    <span className="ipd-bed-availability-count is-unavailable">
                      <XCircle size={16} aria-hidden="true" />
                      <span>Not available</span>
                      <strong>
                        {inventoryLoading || inventoryError ? '—' : notAvailableCount}
                      </strong>
                    </span>
                  </div>
                  {inventoryError && (
                    <div className="ipd-form-alert ipd-form-alert-error" role="alert">
                      {inventoryError}
                    </div>
                  )}
                  <div className="ipd-bed-allocation-grid">
                    <div className="ipd-form-group">
                      <label id="ipd-admission-ward-label" htmlFor="ipd-admission-ward">
                        Ward
                      </label>
                      <div className="ipd-select-wrap full">
                        <Select
                          id="ipd-admission-ward"
                          labelId="ipd-admission-ward-label"
                          value={wardId}
                          displayEmpty
                          fullWidth
                          size="small"
                          onChange={(event) => {
                            setWardId(event.target.value);
                            setRoomId('');
                            setBedId('');
                          }}
                        >
                          <MenuItem value="">Select ward</MenuItem>
                          {wardOptions.map((ward) => (
                            <MenuItem key={ward.id} value={ward.id}>
                              {ward.label}
                            </MenuItem>
                          ))}
                        </Select>
                      </div>
                    </div>
                    <div className="ipd-form-group">
                      <label id="ipd-admission-room-label" htmlFor="ipd-admission-room">
                        Room
                      </label>
                      <div className="ipd-select-wrap full">
                        <Select
                          id="ipd-admission-room"
                          labelId="ipd-admission-room-label"
                          value={roomId}
                          displayEmpty
                          disabled={!wardId}
                          fullWidth
                          size="small"
                          onChange={(event) => {
                            setRoomId(event.target.value);
                            setBedId('');
                          }}
                        >
                          <MenuItem value="">Select room</MenuItem>
                          {roomOptions.map((room) => (
                            <MenuItem key={room.id} value={room.id}>
                              Room {room.label}
                            </MenuItem>
                          ))}
                        </Select>
                      </div>
                    </div>
                    <div className="ipd-form-group">
                      <label id="ipd-admission-bed-label" htmlFor="ipd-admission-bed">
                        {showAvailableBedAlias ? 'Available bed' : 'Bed'}
                      </label>
                      <div className="ipd-select-wrap full">
                        <Select
                          id="ipd-admission-bed"
                          labelId="ipd-admission-bed-label"
                          value={bedId}
                          displayEmpty
                          disabled={!roomId}
                          fullWidth
                          size="small"
                          onChange={(event) => setBedId(event.target.value)}
                        >
                          <MenuItem value="">Select bed</MenuItem>
                          {roomId &&
                            bedOptions.map((bed) => (
                              <MenuItem key={bed.id} value={bed.id}>
                                {`Bed ${bed.bedNumber || bed.id}`}
                              </MenuItem>
                            ))}
                        </Select>
                      </div>
                    </div>
                  </div>
                  {roomId && bedOptions.length === 0 && (
                    <div className="ipd-empty-state">
                      No admission-ready beds are available in this room.
                    </div>
                  )}
                  {selectedBed && (
                    <div className="ipd-placement-box">
                      <span className="ipd-placement-label">Selected placement</span>
                      <span className="ipd-placement-value">{bedLabel(selectedBed)}</span>
                    </div>
                  )}
                  <div className="ipd-form-group">
                    {bedPricing && isPriceReady(bedPricing, 'PRICE_READY') && (
                      <div className="ipd-admission-price-summary">
                        <span>Ward / Room / Bed Allocation amount</span>
                        <strong>
                          {bedPricing.price.amount}{' '}
                          {bedPricing.price.currency || bedPricing.price.currencyCode} / day
                        </strong>
                      </div>
                    )}
                    {bedPricingError && (
                      <span className="ipd-form-alert ipd-form-alert-error" role="alert">
                        {bedPricingError}
                      </span>
                    )}
                    {bedPricingError && (
                      <button
                        type="button"
                        className="ipd-btn-secondary"
                        disabled={bedPricingLoading}
                        onClick={() => setBedPricingAttempt((attempt) => attempt + 1)}
                      >
                        {bedPricingLoading ? 'Retrying…' : 'Retry bed pricing'}
                      </button>
                    )}
                  </div>
                </div>
              </div>

              <div className="ipd-variant-group">
                <div className="ipd-variant-eyebrow">
                  <span>CLINICAL CARE</span>
                </div>
                <h4 className="ipd-variant-heading">
                  <label className="ipd-section-checkbox">
                    <input
                      type="checkbox"
                      aria-label="Doctor Information"
                      checked={showDoctorInfo}
                      onChange={(event) => setShowDoctorInfo(event.target.checked)}
                    />
                    <span className="ipd-switch-track" aria-hidden="true">
                      <span className="ipd-switch-thumb" />
                    </span>
                    <span>Doctor Information</span>
                  </label>
                </h4>

                {showDoctorInfo && (
                  <div className="ipd-variant-card">
                    {doctorError && (
                      <div className="ipd-form-alert ipd-form-alert-error" role="alert">
                        {doctorError}
                      </div>
                    )}
                    {doctorError && (
                      <button
                        type="button"
                        className="ipd-btn-secondary"
                        onClick={() => {
                          setDoctorError('');
                          fetchEligibleDoctors(sessionRole)
                            .then((options) => {
                              setDoctors(options);
                            })
                            .catch((requestError) => {
                              setDoctorError(
                                requestError.message || 'Eligible doctors could not be loaded.'
                              );
                            });
                        }}
                      >
                        Retry doctors
                      </button>
                    )}
                    <div className="ipd-form-grid-2">
                      <div className="ipd-form-group">
                        <label id="ipd-admitting-doctor-label" htmlFor="ipd-admitting-doctor">
                          Admitting doctor (optional)
                        </label>
                        <div className="ipd-select-wrap full">
                          <Select
                            id="ipd-admitting-doctor"
                            labelId="ipd-admitting-doctor-label"
                            value={admittingDoctorId}
                            displayEmpty
                            fullWidth
                            size="small"
                            onChange={(event) => setAdmittingDoctorId(event.target.value)}
                          >
                            <MenuItem value="">Not selected</MenuItem>
                            {doctors.map((doctor) => (
                              <MenuItem key={doctor.doctorId} value={doctor.doctorId}>
                                {[doctor.firstName, doctor.middleName, doctor.lastName]
                                  .filter(Boolean)
                                  .join(' ')}
                              </MenuItem>
                            ))}
                          </Select>
                        </div>
                      </div>
                      <div className="ipd-form-group">
                        <label id="ipd-attending-doctor-label" htmlFor="ipd-attending-doctor">
                          Attending doctor (optional)
                        </label>
                        <div className="ipd-select-wrap full">
                          <Select
                            id="ipd-attending-doctor"
                            labelId="ipd-attending-doctor-label"
                            value={attendingDoctorId}
                            displayEmpty
                            fullWidth
                            size="small"
                            onChange={(event) => setAttendingDoctorId(event.target.value)}
                          >
                            <MenuItem value="">Not selected</MenuItem>
                            {doctors.map((doctor) => (
                              <MenuItem key={doctor.doctorId} value={doctor.doctorId}>
                                {[doctor.firstName, doctor.middleName, doctor.lastName]
                                  .filter(Boolean)
                                  .join(' ')}
                              </MenuItem>
                            ))}
                          </Select>
                        </div>
                      </div>
                    </div>

                    <div className="ipd-form-grid-2">
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-referring-doctor">
                          Referring doctor name (optional)
                        </label>
                        <input
                          id="ipd-referring-doctor"
                          value={referringDoctorName}
                          onChange={(event) => setReferringDoctorName(event.target.value)}
                        />
                      </div>
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-referring-hospital">
                          Referring hospital / clinic (optional)
                        </label>
                        <input
                          id="ipd-referring-hospital"
                          value={referringHospital}
                          onChange={(event) => setReferringHospital(event.target.value)}
                        />
                      </div>
                    </div>

                    <div className="ipd-form-group">
                      <label htmlFor="ipd-department-specialty">Department / Specialty</label>
                      <input
                        id="ipd-department-specialty"
                        value={departmentSpecialty}
                        onChange={(event) => setDepartmentSpecialty(event.target.value)}
                      />
                    </div>

                    <div className="ipd-form-group">
                      <label htmlFor="ipd-referral-notes">Referral notes</label>
                      <textarea
                        id="ipd-referral-notes"
                        rows={3}
                        value={referralNotes}
                        onChange={(event) => setReferralNotes(event.target.value)}
                      />
                    </div>
                  </div>
                )}
              </div>

              <div className="ipd-variant-group">
                <div className="ipd-variant-eyebrow">
                  <span>EMERGENCY CONTACT</span>
                </div>
                <h4 className="ipd-variant-heading">
                  <label className="ipd-section-checkbox">
                    <input
                      type="checkbox"
                      aria-label="Attendant / Emergency Contact"
                      checked={showAttendantInfo}
                      onChange={(event) => setShowAttendantInfo(event.target.checked)}
                    />
                    <span className="ipd-switch-track" aria-hidden="true">
                      <span className="ipd-switch-thumb" />
                    </span>
                    <span>Attendant / Emergency Contact</span>
                  </label>
                </h4>

                {showAttendantInfo && (
                  <div className="ipd-variant-card">
                    <div className="ipd-form-grid-2">
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-attendant-name">Contact name</label>
                        <input
                          id="ipd-attendant-name"
                          value={attendantName}
                          onChange={(event) => setAttendantName(event.target.value)}
                        />
                      </div>
                      <div className="ipd-form-group">
                        <label
                          id="ipd-attendant-relationship-label"
                          htmlFor="ipd-attendant-relationship"
                        >
                          Relationship
                        </label>
                        <Select
                          id="ipd-attendant-relationship"
                          labelId="ipd-attendant-relationship-label"
                          value={attendantRelationship}
                          size="small"
                          displayEmpty
                          fullWidth
                          onChange={(event) => setAttendantRelationship(event.target.value)}
                        >
                          <MenuItem value="" disabled>
                            Select relationship
                          </MenuItem>
                          {['Spouse', 'Parent', 'Child', 'Sibling', 'Friend', 'Other'].map(
                            (relationship) => (
                              <MenuItem key={relationship} value={relationship}>
                                {relationship}
                              </MenuItem>
                            )
                          )}
                        </Select>
                      </div>
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-attendant-mobile">Mobile number</label>
                        <IndianPhoneInput
                          id="ipd-attendant-mobile"
                          type="tel"
                          inputMode="numeric"
                          maxLength={16}
                          value={attendantMobile}
                          onChange={(event) => setAttendantMobile(event.target.value)}
                        />
                        {attendantMobileInvalid && (
                          <span className="ipd-form-hint ipd-form-alert-error" role="alert">
                            Enter a valid mobile number with 10 to 15 digits.
                          </span>
                        )}
                      </div>
                    </div>
                  </div>
                )}
              </div>

              <div className="ipd-variant-group">
                <div className="ipd-variant-eyebrow">
                  <span>BILLING & COVERAGE</span>
                </div>
                <h4 className="ipd-variant-heading">
                  <label className="ipd-section-checkbox">
                    <input
                      type="checkbox"
                      aria-label="Insurance & Coverage"
                      checked={showInsuranceInfo}
                      onChange={(event) => {
                        setShowInsuranceInfo(event.target.checked);
                        setPaymentCategory(event.target.checked ? 'INSURANCE' : 'SELF_PAY');
                      }}
                    />
                    <span className="ipd-switch-track" aria-hidden="true">
                      <span className="ipd-switch-thumb" />
                    </span>
                    <span>Insurance & Coverage</span>
                  </label>
                </h4>

                {showInsuranceInfo && (
                  <div className="ipd-variant-card">
                    <div className="ipd-form-grid-2">
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-insurance-company">Insurance company</label>
                        <input
                          id="ipd-insurance-company"
                          value={insuranceCompany}
                          onChange={(event) => setInsuranceCompany(event.target.value)}
                        />
                      </div>
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-policy-number">Policy number</label>
                        <input
                          id="ipd-policy-number"
                          value={policyNumber}
                          onChange={(event) => setPolicyNumber(event.target.value)}
                        />
                      </div>
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-tpa-name">TPA name</label>
                        <input
                          id="ipd-tpa-name"
                          value={tpaName}
                          onChange={(event) => setTpaName(event.target.value)}
                        />
                      </div>
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-pre-authorization">Pre-authorization number</label>
                        <input
                          id="ipd-pre-authorization"
                          value={preAuthorizationNumber}
                          onChange={(event) => setPreAuthorizationNumber(event.target.value)}
                        />
                      </div>
                    </div>
                  </div>
                )}

                <h4 className="ipd-variant-heading ipd-payment-heading">Admission Payment</h4>
                <div className="ipd-variant-card">
                  <div className="ipd-form-group">
                    <label>Admission payment</label>
                    <div
                      className="ipd-form-inline-options"
                      role="radiogroup"
                      aria-label="Admission payment"
                    >
                      <label>
                        <input
                          type="radio"
                          name="ipd-payment-choice"
                          value="PAY_LATER"
                          checked={paymentChoice === 'PAY_LATER'}
                          onChange={() => {
                            setPaymentChoice('PAY_LATER');
                            setEstimatedDepositAmount('');
                            setPaymentMethodId('');
                          }}
                        />
                        Pay Later
                      </label>
                      <label>
                        <input
                          type="radio"
                          name="ipd-payment-choice"
                          value="PAY_NOW"
                          checked={paymentChoice === 'PAY_NOW'}
                          onChange={() => setPaymentChoice('PAY_NOW')}
                        />
                        Pay Now
                      </label>
                    </div>
                  </div>
                  {paymentChoice === 'PAY_NOW' && (
                    <>
                      <div className="ipd-form-grid-2">
                        <div className="ipd-form-group">
                          <label id="ipd-payment-method-label" htmlFor="ipd-payment-method">
                            Payment method
                          </label>
                          <Select
                            id="ipd-payment-method"
                            labelId="ipd-payment-method-label"
                            value={paymentMethodId}
                            displayEmpty
                            fullWidth
                            size="small"
                            disabled={paymentMethodsLoading}
                            onChange={(event) => setPaymentMethodId(event.target.value)}
                          >
                            <MenuItem value="">Select payment method</MenuItem>
                            {paymentMethods.map((method) => (
                              <MenuItem key={method.id} value={method.id}>
                                {method.name || method.code}
                              </MenuItem>
                            ))}
                          </Select>
                        </div>
                        <div className="ipd-form-group">
                          <label htmlFor="ipd-amount-received">Amount received now</label>
                          <input
                            id="ipd-amount-received"
                            type="number"
                            min="0"
                            max={admissionBillTotalAvailable ? admissionBillTotal : undefined}
                            step="0.01"
                            value={amountReceived}
                            onChange={(event) => setAmountReceived(event.target.value)}
                          />
                          {amountReceivedInvalid && (
                            <span className="ipd-form-hint ipd-form-alert-error" role="alert">
                              {amountReceivedExceedsAdmissionTotal
                                ? 'Amount received cannot exceed the admission bill total.'
                                : 'Amount received must be zero or a positive amount.'}
                            </span>
                          )}
                        </div>
                      </div>
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-estimated-deposit">Estimated deposit (optional)</label>
                        <input
                          id="ipd-estimated-deposit"
                          type="number"
                          min="0"
                          step="0.01"
                          value={estimatedDepositAmount}
                          onChange={(event) => setEstimatedDepositAmount(event.target.value)}
                        />
                        {estimatedDepositInvalid && (
                          <span className="ipd-form-hint ipd-form-alert-error" role="alert">
                            Estimated deposit must be zero or a positive amount.
                          </span>
                        )}
                      </div>
                      {admissionPricingLoading && (
                        <span className="ipd-form-hint">
                          Loading estimated admission bill total…
                        </span>
                      )}
                      {admissionPricingError && (
                        <span className="ipd-form-hint ipd-form-alert-error" role="alert">
                          {admissionPricingError}
                        </span>
                      )}
                      {admissionBillTotalAvailable && remainingAmount !== null && (
                        <div className="ipd-admission-balance-summary" aria-live="polite">
                          <div>
                            <span>Estimated admission bill total</span>
                            <strong>
                              {admissionBillTotal}{' '}
                              {bedPricing?.price?.currency ||
                                bedPricing?.price?.currencyCode ||
                                'INR'}
                            </strong>
                          </div>
                          <div>
                            <span>Estimated remaining after amount received</span>
                            <strong>
                              {remainingAmount}{' '}
                              {bedPricing?.price?.currency ||
                                bedPricing?.price?.currencyCode ||
                                'INR'}
                            </strong>
                          </div>
                          <div>
                            <span>
                              Estimate only — final outstanding comes from the admission response.
                            </span>
                          </div>
                        </div>
                      )}
                    </>
                  )}
                </div>
              </div>

              <div className="ipd-variant-group">
                <div className="ipd-variant-eyebrow">
                  <span>REASON FOR ADMISSION (OPTIONAL)</span>
                </div>
                <div className="ipd-form-group">
                  <label htmlFor="ipd-admission-reason">Admission reason</label>
                  <textarea
                    id="ipd-admission-reason"
                    rows={3}
                    value={reason}
                    onChange={(event) => setReason(event.target.value)}
                  />
                </div>
              </div>
            </>
          )}

          {!loading && !loadingError && step === 'review' && (
            <section className="ipd-review-card" aria-label="Admission review">
              <h4>Review before confirmation</h4>
              <div className="ipd-review-row">
                <span>Patient</span>
                <strong>
                  {displayName(selectedPatient)} · {selectedPatient?.uhid}
                </strong>
              </div>
              <div className="ipd-review-row">
                <span>Admission type</span>
                <strong>
                  {admissionTypeOptions.find((option) => option.code === admissionTypeCode)?.label}
                </strong>
              </div>
              <div className="ipd-review-row">
                <span>Date & time</span>
                <strong>
                  {admissionDate} · {admissionTime}
                </strong>
              </div>
              <div className="ipd-review-row">
                <span>Source & priority</span>
                <strong>
                  {admissionSource.replaceAll('_', ' ')} · {admissionPriority}
                </strong>
              </div>
              <div className="ipd-review-row">
                <span>Allocated bed</span>
                <strong>{bedLabel(selectedBed)}</strong>
              </div>
              <div className="ipd-review-row">
                <span>Reason</span>
                <strong>{reason.trim() || 'Not provided'}</strong>
              </div>
              {showDoctorInfo && (
                <>
                  <div className="ipd-review-row">
                    <span>Admitting doctor</span>
                    <strong>
                      {doctors.find((doctor) => doctor.doctorId === admittingDoctorId)
                        ? [
                            doctors.find((doctor) => doctor.doctorId === admittingDoctorId)
                              .firstName,
                            doctors.find((doctor) => doctor.doctorId === admittingDoctorId)
                              .middleName,
                            doctors.find((doctor) => doctor.doctorId === admittingDoctorId)
                              .lastName,
                          ]
                            .filter(Boolean)
                            .join(' ')
                        : 'Not provided'}
                    </strong>
                  </div>
                  <div className="ipd-review-row">
                    <span>Attending doctor</span>
                    <strong>
                      {doctors.find((doctor) => doctor.doctorId === attendingDoctorId)
                        ? [
                            doctors.find((doctor) => doctor.doctorId === attendingDoctorId)
                              .firstName,
                            doctors.find((doctor) => doctor.doctorId === attendingDoctorId)
                              .middleName,
                            doctors.find((doctor) => doctor.doctorId === attendingDoctorId)
                              .lastName,
                          ]
                            .filter(Boolean)
                            .join(' ')
                        : 'Not provided'}
                    </strong>
                  </div>
                  {[
                    ['Referring doctor', referringDoctorName],
                    ['Referring hospital / clinic', referringHospital],
                    ['Department / specialty', departmentSpecialty],
                    ['Referral notes', referralNotes],
                  ]
                    .filter(([, value]) => value.trim())
                    .map(([label, value]) => (
                      <div className="ipd-review-row" key={label}>
                        <span>{label}</span>
                        <strong>{value}</strong>
                      </div>
                    ))}
                </>
              )}
              {showAttendantInfo && (attendantName || attendantRelationship || attendantMobile) && (
                <>
                  {[
                    ['Contact name', attendantName],
                    ['Relationship', attendantRelationship],
                    ['Mobile number', attendantMobile],
                  ]
                    .filter(([, value]) => value.trim())
                    .map(([label, value]) => (
                      <div className="ipd-review-row" key={label}>
                        <span>{label}</span>
                        <strong>{value}</strong>
                      </div>
                    ))}
                </>
              )}
              {showInsuranceInfo &&
                [
                  ['Insurance company', insuranceCompany],
                  ['Policy number', policyNumber],
                  ['TPA name', tpaName],
                  ['Pre-authorization number', preAuthorizationNumber],
                ]
                  .filter(([, value]) => value.trim())
                  .map(([label, value]) => (
                    <div className="ipd-review-row" key={label}>
                      <span>{label}</span>
                      <strong>{value}</strong>
                    </div>
                  ))}
              {estimatedDepositAmount !== '' && (
                <div className="ipd-review-row">
                  <span>Estimated deposit</span>
                  <strong>{estimatedDepositAmount}</strong>
                </div>
              )}
              {paymentChoice === 'PAY_NOW' && amountReceived !== '' && (
                <div className="ipd-review-row">
                  <span>Amount received now</span>
                  <strong>{amountReceived}</strong>
                </div>
              )}
              <div className="ipd-review-row">
                <span>Admission payment</span>
                <strong>{paymentChoice === 'PAY_NOW' ? 'Pay Now' : 'Pay Later'}</strong>
              </div>
              {paymentChoice === 'PAY_NOW' && paymentMethodId && (
                <div className="ipd-review-row">
                  <span>Payment method</span>
                  <strong>
                    {paymentMethods.find((method) => method.id === paymentMethodId)?.name ||
                      paymentMethods.find((method) => method.id === paymentMethodId)?.code}
                  </strong>
                </div>
              )}
            </section>
          )}

          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={onCancel}>
              Cancel
            </button>
            {step === 'review' && !completedAdmission && (
              <button
                type="button"
                className="ipd-btn-secondary"
                onClick={() => {
                  setSuccess('');
                  setStep('details');
                }}
                disabled={submitting}
              >
                Edit admission
              </button>
            )}
            {completedAdmission ? (
              <button
                type="button"
                className="ipd-btn-primary"
                onClick={() => onSubmit?.(completedAdmission)}
              >
                Done
              </button>
            ) : step === 'details' ? (
              <button
                type="submit"
                className="ipd-btn-primary"
                disabled={loading || Boolean(loadingError) || !valid}
              >
                Review admission
              </button>
            ) : (
              <button
                type="submit"
                className="ipd-btn-primary"
                disabled={submitting || Boolean(success)}
              >
                <Plus size={15} />
                {submitting ? 'Creating…' : 'Confirm admission'}
              </button>
            )}
          </div>
        </form>
      </div>
    </div>
  );
}

export default IPDAdmissionForm;

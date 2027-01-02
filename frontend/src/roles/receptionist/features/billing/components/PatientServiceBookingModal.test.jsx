import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import PatientServiceBookingModal from './PatientServiceBookingModal';
import {
  fetchPatientBill,
  fetchPatientBills,
  fetchPaymentMethods,
  recordPatientPayment,
  fetchPatientReceiptByPayment,
} from '../services/billingApi';
import {
  fetchAllAdmissions,
  fetchBookingDoctors,
  createRadiologyOrder,
  createLaboratoryOrder,
  fetchBookableServices,
  fetchPatientOpdVisits,
  searchBookingPatients,
  getReceptionistContext,
} from '../services/serviceBookingApi';

vi.mock('../../../../../services/sessionManager', () => ({
  hasSessionPermission: vi.fn(() => true),
}));

vi.mock('../services/serviceBookingApi', () => ({
  createLaboratoryOrder: vi.fn(),
  createRadiologyOrder: vi.fn(),
  fetchAllAdmissions: vi.fn(),
  fetchBookableServices: vi.fn(),
  fetchBookingDoctors: vi.fn(),
  fetchPatientOpdVisits: vi.fn(),
  getReceptionistContext: vi.fn(),
  searchBookingPatients: vi.fn(),
}));

vi.mock('../services/billingApi', () => ({
  fetchPatientBill: vi.fn(),
  fetchPatientBills: vi.fn(),
  fetchPaymentMethods: vi.fn(),
  recordPatientPayment: vi.fn(),
  fetchPatientReceiptByPayment: vi.fn(),
}));

describe('PatientServiceBookingModal', () => {
  const patient = {
    id: 'patient-1',
    firstName: 'Asha',
    lastName: 'Shah',
    uhid: 'UHID-1',
    phone: '9876543210',
    dateOfBirth: '1990-01-01',
    genderId: 'gender-f',
    status: 'ACTIVE',
  };

  beforeEach(() => {
    vi.clearAllMocks();
    window.sessionStorage.clear();
    getReceptionistContext.mockReturnValue({ branchId: 'branch-1', branchName: 'Main branch' });
    fetchAllAdmissions.mockResolvedValue({ content: [] });
    fetchBookingDoctors.mockResolvedValue([]);
    fetchPatientOpdVisits.mockResolvedValue([]);
    fetchPaymentMethods.mockResolvedValue([{ id: 'cash-id', name: 'Cash', code: 'CASH' }]);
    fetchPatientBill.mockImplementation(async (id) => ({
      id,
      patientId: 'patient-1',
      branchId: 'branch-1',
      billNumber: `BL-${id}`,
      status: 'ISSUED',
      grandTotal: 800,
      paidAmount: 0,
      outstandingAmount: 800,
    }));
    fetchPatientBills.mockResolvedValue([]);
    recordPatientPayment.mockImplementation(async (id, payload) => ({
      id: 'payment-1',
      patientBillId: id,
      amount: payload.amount,
      status: 'SUCCESS',
    }));
    fetchPatientReceiptByPayment.mockResolvedValue({ receiptNumber: 'RCPT-1' });
    searchBookingPatients.mockResolvedValue({ content: [patient] });
    fetchBookableServices.mockImplementation(async (type) =>
      type === 'LAB'
        ? [
            {
              id: 'test-1',
              name: 'CBC',
              code: 'CBC-1',
              category: 'Hematology',
              sampleType: 'Blood',
              price: 250,
            },
          ]
        : [
            {
              id: 'procedure-1',
              name: 'Chest X-ray',
              code: 'XR-1',
              modality: 'X-ray',
              bodyPart: 'Chest',
              price: 800,
            },
          ]
    );
    createLaboratoryOrder.mockResolvedValue({
      id: 'lab-order-1',
      orderNumber: 'LAB-001',
      tokenNumber: 'T-001',
      patientBillId: 'bill-1',
    });
    createRadiologyOrder.mockResolvedValue({
      id: 'rad-order-1',
      accessionNumber: 'RAD-001',
      patientBillId: 'bill-2',
    });
  });

  it('aborts the active-admission request when the booking modal closes', async () => {
    const { unmount } = render(
      <PatientServiceBookingModal open type="LAB" onClose={vi.fn()} />
    );
    await waitFor(() => expect(fetchAllAdmissions).toHaveBeenCalledOnce());

    const { signal } = fetchAllAdmissions.mock.calls[0][2];
    expect(signal).toBeInstanceOf(AbortSignal);
    unmount();
    expect(signal.aborted).toBe(true);
  });

  afterEach(() => {
    cleanup();
  });

  async function selectPatientAndService(serviceLabel) {
    const search = screen.getByRole('textbox', { name: 'Search patient by name, UHID or mobile' });
    fireEvent.change(search, { target: { value: 'UHID-1' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha Shah/ }));
    expect(screen.getByLabelText('Patient Name (Auto-filled)')).toHaveValue('Asha Shah');
    expect(screen.getByLabelText('Patient Name (Auto-filled)')).toHaveAttribute('readonly');
    expect(screen.getByText('Auto-filled')).toBeInTheDocument();
    expect(screen.getByLabelText('Current date')).toHaveAttribute('readonly');
    expect(screen.getByLabelText('Current time')).toHaveAttribute('readonly');
    expect(screen.getByText(/These fields do not schedule a service/)).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: 'Selected patient details' })).not.toBeInTheDocument();
    await waitFor(() =>
      expect(fetchPatientOpdVisits).toHaveBeenCalledWith(
        'patient-1',
        expect.objectContaining({ signal: expect.any(AbortSignal) })
      )
    );
    fireEvent.click(screen.getByRole('checkbox', { name: `Select ${serviceLabel}` }));
  }

  it('searches and auto-fills a patient, then books a priced lab test with Pay Later', async () => {
    const onBooked = vi.fn();
    render(<PatientServiceBookingModal open type="LAB" onClose={vi.fn()} onBooked={onBooked} />);

    await screen.findByText('CBC');
    expect(screen.getByText('Search patient')).toBeInTheDocument();
    expect(
      screen.getByRole('textbox', { name: 'Search patient by name, UHID or mobile' })
    ).toHaveAttribute('placeholder', 'Patient name, UHID, or mobile');
    await selectPatientAndService('CBC');
    expect(screen.getByText('1 services selected')).toBeInTheDocument();
    expect(screen.getByLabelText('Booking total')).toHaveTextContent('₹250');
    expect(screen.getByText(/displayed date and time are saved with the order/i))
      .toBeInTheDocument();
    const [day, month, year] = screen
      .getByLabelText('Current date')
      .value.split('-');
    const time = screen.getByLabelText('Current time').value;
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));

    await waitFor(() => expect(createLaboratoryOrder).toHaveBeenCalledOnce());
    expect(createLaboratoryOrder).toHaveBeenCalledWith(
      {
        patientId: 'patient-1',
        opdVisitId: null,
        admissionId: null,
        orderedBy: null,
        displayedBookingAt: `${year}-${month}-${day}T${time}:00`,
        items: [{ labTestMasterId: 'test-1' }],
      },
      expect.any(String)
    );
    expect(onBooked).toHaveBeenCalledOnce();
    expect(onBooked).toHaveBeenCalledWith(
      expect.objectContaining({ type: 'LAB', patient })
    );
    expect(recordPatientPayment).not.toHaveBeenCalled();
    expect(await screen.findByText(/invoice remains due for later payment/i)).toBeInTheDocument();
    const receipt = screen.getByRole('region', { name: 'Booking receipt' });
    expect(receipt).toHaveTextContent('Token number: T-001');
    expect(receipt).toHaveTextContent('Invoice reference: BL-bill-1');
    expect(receipt).toHaveTextContent('Payment status: DUE');
  });

  it('defaults to the latest active visit doctor and submits the profile ID', async () => {
    fetchBookingDoctors.mockResolvedValue([
      { doctorId: 'doctor-profile-1', userId: 'doctor-user-1', firstName: 'First', lastName: 'Doctor' },
      { doctorId: 'doctor-profile-2', userId: 'doctor-user-2', firstName: 'Latest', lastName: 'Doctor' },
    ]);
    fetchPatientOpdVisits.mockResolvedValue([
      {
        id: 'visit-latest',
        patientId: 'patient-1',
        doctorId: 'doctor-user-2',
        status: 'IN_CONSULTATION',
      },
    ]);
    render(<PatientServiceBookingModal open type="LAB" onClose={vi.fn()} />);

    await screen.findByText('CBC');
    await selectPatientAndService('CBC');
    await waitFor(() => expect(
      screen.getByRole('combobox', { name: 'Referring / Ordering Doctor' })
    ).toHaveTextContent('Dr. Latest Doctor'));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));

    await waitFor(() => expect(createLaboratoryOrder).toHaveBeenCalledOnce());
    expect(createLaboratoryOrder.mock.calls[0][0]).toEqual(expect.objectContaining({
      patientId: 'patient-1',
      opdVisitId: 'visit-latest',
      orderedBy: 'doctor-profile-2',
    }));
  });

  it('submits the selected referring doctor for radiology and disambiguates duplicate names', async () => {
    fetchBookingDoctors.mockResolvedValue([
      {
        doctorId: 'doctor-profile-123456',
        userId: 'doctor-user-1',
        firstName: 'Alex',
        lastName: 'Doctor',
        qualification: 'MBBS',
      },
      {
        doctorId: 'doctor-profile-654321',
        userId: 'doctor-user-2',
        firstName: 'Alex',
        lastName: 'Doctor',
        qualification: 'MD',
      },
    ]);
    fetchPatientOpdVisits.mockResolvedValue([
      {
        id: 'visit-latest',
        patientId: 'patient-1',
        doctorId: 'doctor-user-2',
        status: 'IN_CONSULTATION',
      },
    ]);
    render(<PatientServiceBookingModal open type="RADIOLOGY" onClose={vi.fn()} />);

    await screen.findByText('Chest X-ray');
    await selectPatientAndService('Chest X-ray');
    const doctorSelect = screen.getByRole('combobox', { name: 'Referring / Ordering Doctor' });
    await waitFor(() => expect(doctorSelect).toHaveTextContent('Dr. Alex Doctor'));
    fireEvent.mouseDown(doctorSelect);
    expect(await screen.findByRole('option', {
      name: 'Dr. Alex Doctor · MBBS · ID doctor-profile-123456',
    })).toBeInTheDocument();
    expect(screen.getByRole('option', {
      name: 'Dr. Alex Doctor · MD · ID doctor-profile-654321',
    })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('option', {
      name: 'Dr. Alex Doctor · MD · ID doctor-profile-654321',
    }));

    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));

    await waitFor(() => expect(createRadiologyOrder).toHaveBeenCalledOnce());
    expect(createRadiologyOrder.mock.calls[0][0]).toEqual(expect.objectContaining({
      patientId: 'patient-1',
      opdVisitId: 'visit-latest',
      orderedBy: 'doctor-profile-654321',
      procedureId: 'procedure-1',
    }));
  });

  it('reuses an in-progress legacy radiology order retry without creating a duplicate', async () => {
    render(<PatientServiceBookingModal open type="RADIOLOGY" onClose={vi.fn()} />);
    await screen.findByText('Chest X-ray');
    await selectPatientAndService('Chest X-ray');
    const [day, month, year] = screen
      .getByLabelText('Current date')
      .value.split('-');
    const time = screen.getByLabelText('Current time').value;
    const legacyFingerprint = JSON.stringify([
      'RADIOLOGY',
      {
        patientId: 'patient-1',
        opdVisitId: null,
        admissionId: null,
        displayedBookingAt: `${year}-${month}-${day}T${time}:00`,
        procedureId: 'procedure-1',
      },
    ]);
    window.sessionStorage.setItem(
      `hms.service-booking.v1:order:${legacyFingerprint}`,
      JSON.stringify({
        key: 'legacy-radiology-key',
        order: { id: 'legacy-order', patientBillId: 'bill-2' },
      })
    );

    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));

    expect(await screen.findByText(/invoice remains due for later payment/i)).toBeInTheDocument();
    expect(createRadiologyOrder).not.toHaveBeenCalled();
    expect(window.sessionStorage.getItem(`hms.service-booking.v1:order:${legacyFingerprint}`))
      .toBeNull();
  });

  it('reuses the displayed booking time and idempotency key when retrying', async () => {
    const bookingFingerprint = JSON.stringify([
      'LAB',
      'patient-1',
      'branch-1',
      null,
      null,
      ['test-1'],
    ]);
    window.sessionStorage.setItem(
      `hms.service-booking.v1:displayed-at:${bookingFingerprint}`,
      JSON.stringify('2026-12-21T09:30:00')
    );
    createLaboratoryOrder.mockRejectedValueOnce(new Error('Temporary booking failure.'));
    render(<PatientServiceBookingModal open type="LAB" onClose={vi.fn()} />);

    await screen.findByText('CBC');
    await selectPatientAndService('CBC');
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));
    await screen.findByText('Temporary booking failure.');

    const firstCall = createLaboratoryOrder.mock.calls[0];
    expect(firstCall[0].displayedBookingAt).toBe('2026-12-21T09:30:00');
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));
    await waitFor(() => expect(createLaboratoryOrder).toHaveBeenCalledTimes(2));
    expect(createLaboratoryOrder.mock.calls[1]).toEqual(firstCall);
  });

  it('selects multiple laboratory tests and calculates their combined total', async () => {
    fetchBookableServices.mockResolvedValue([
      {
        id: 'test-1',
        name: 'CBC',
        code: 'CBC-1',
        category: 'Hematology',
        sampleType: 'Blood',
        price: 250,
      },
      {
        id: 'test-2',
        name: 'Glucose',
        code: 'GLU-1',
        category: 'Chemistry',
        sampleType: 'Serum',
        price: 125,
      },
    ]);
    render(<PatientServiceBookingModal open type="LAB" onClose={vi.fn()} />);
    await screen.findByText('CBC');
    await selectPatientAndService('CBC');
    fireEvent.click(screen.getByRole('checkbox', { name: 'Select Glucose' }));

    expect(screen.getByLabelText('Booking total')).toHaveTextContent('2 services selected');
    expect(screen.getByLabelText('Booking total')).toHaveTextContent('₹375');
    const [day, month, year] = screen
      .getByLabelText('Current date')
      .value.split('-');
    const time = screen.getByLabelText('Current time').value;
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));

    await waitFor(() =>
      expect(createLaboratoryOrder).toHaveBeenCalledWith(
        {
          patientId: 'patient-1',
          opdVisitId: null,
          admissionId: null,
          orderedBy: null,
          displayedBookingAt: `${year}-${month}-${day}T${time}:00`,
          items: [{ labTestMasterId: 'test-1' }, { labTestMasterId: 'test-2' }],
        },
        expect.any(String)
      )
    );
  });

  it('uses compact Pay Now radio controls and the existing billing payment API', async () => {
    const onBooked = vi.fn();
    fetchPatientBill
      .mockResolvedValueOnce({
        id: 'bill-2',
        patientId: 'patient-1',
        branchId: 'branch-1',
        status: 'ISSUED',
        grandTotal: 800,
        paidAmount: 0,
        outstandingAmount: 800,
      })
      .mockResolvedValueOnce({
        id: 'bill-2',
        patientId: 'patient-1',
        branchId: 'branch-1',
        status: 'ISSUED',
        grandTotal: 800,
        paidAmount: 300,
        outstandingAmount: 500,
      });
    render(
      <PatientServiceBookingModal open type="RADIOLOGY" onClose={vi.fn()} onBooked={onBooked} />
    );
    await screen.findByText('Chest X-ray');
    await selectPatientAndService('Chest X-ray');
    const payNowRadio = screen.getByRole('radio', { name: 'Pay Now' });
    expect(payNowRadio.closest('.MuiRadio-root')).toHaveClass('MuiRadio-sizeSmall');
    expect(screen.getByRole('radio', { name: 'Pay Later' })).toBeInTheDocument();
    fireEvent.click(payNowRadio);
    await waitFor(() => expect(payNowRadio).toBeChecked());
    await waitFor(() => expect(fetchPaymentMethods).toHaveBeenCalledOnce());
    fireEvent.mouseDown(await screen.findByText('Select method'));
    fireEvent.click(await screen.findByRole('option', { name: 'Cash' }));
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Amount received now' }), {
      target: { value: '300' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking & Pay Now' }));

    await waitFor(() =>
      expect(recordPatientPayment).toHaveBeenCalledWith(
        'bill-2',
        {
          paymentMethodId: 'cash-id',
          amount: 300,
          currencyCode: 'INR',
          referenceNumber: null,
        },
        expect.any(String)
      )
    );
    const [day, month, year] = screen
      .getByLabelText('Current date')
      .value.split('-');
    const time = screen.getByLabelText('Current time').value;
    expect(createRadiologyOrder).toHaveBeenCalledWith(
      {
        patientId: 'patient-1',
        opdVisitId: null,
        admissionId: null,
        orderedBy: null,
        displayedBookingAt: `${year}-${month}-${day}T${time}:00`,
        procedureId: 'procedure-1',
      },
      expect.any(String)
    );
    expect(onBooked).toHaveBeenCalledWith(
      expect.objectContaining({
        type: 'RADIOLOGY',
        patient,
        orders: [expect.objectContaining({ patientBillId: 'bill-2' })],
      })
    );
    expect(fetchPatientReceiptByPayment).toHaveBeenCalledWith('payment-1');
    expect(await screen.findByText(/partial payment recorded; ₹500\.00 remains outstanding/i))
      .toBeInTheDocument();
    const receipt = screen.getByRole('region', { name: 'Booking receipt' });
    expect(receipt).toHaveTextContent('Payment status: PARTIAL');
    expect(receipt).toHaveTextContent('Payment receipt reference: RCPT-1');
    expect(screen.getByLabelText('Issued invoice summary')).toHaveTextContent('Invoice total: ₹800');
    expect(screen.getByLabelText('Issued invoice summary')).toHaveTextContent(
      'Remaining outstanding: ₹500'
    );
  });

  it('keeps Pay Now retryable without duplicating an order after a payment failure', async () => {
    recordPatientPayment.mockRejectedValueOnce(new Error('Payment was declined.'));
    const bill = (outstandingAmount) => ({
      id: 'bill-2',
      patientId: 'patient-1',
      branchId: 'branch-1',
      status: 'ISSUED',
      grandTotal: 800,
      paidAmount: 800 - outstandingAmount,
      outstandingAmount,
    });
    fetchPatientBill
      .mockResolvedValueOnce(bill(800))
      .mockResolvedValueOnce(bill(800))
      .mockResolvedValueOnce(bill(800))
      .mockResolvedValueOnce(bill(0));
    render(<PatientServiceBookingModal open type="RADIOLOGY" onClose={vi.fn()} />);
    await screen.findByText('Chest X-ray');
    await selectPatientAndService('Chest X-ray');
    fireEvent.click(screen.getByRole('radio', { name: 'Pay Now' }));
    fireEvent.mouseDown(await screen.findByText('Select method'));
    fireEvent.click(await screen.findByRole('option', { name: 'Cash' }));
    const submit = screen.getByRole('button', { name: 'Confirm booking & Pay Now' });
    fireEvent.click(submit);

    expect(await screen.findByText('Payment was declined.')).toBeInTheDocument();
    expect(fetchPatientReceiptByPayment).not.toHaveBeenCalled();
    const firstOrderKey = createRadiologyOrder.mock.calls[0][1];
    const paymentKey = recordPatientPayment.mock.calls[0][2];

    fireEvent.click(submit);
    await waitFor(() => expect(screen.getByText(/booking and payment completed/i)).toBeInTheDocument());
    expect(createRadiologyOrder).toHaveBeenCalledTimes(1);
    expect(createRadiologyOrder.mock.calls[0][1]).toBe(firstOrderKey);
    expect(recordPatientPayment).toHaveBeenCalledTimes(2);
    expect(recordPatientPayment.mock.calls[1][2]).toBe(paymentKey);
  });

  it('uses the rounded invoice delta for Pay Now without collecting old IPD outstanding', async () => {
    fetchBookableServices.mockResolvedValue([
      { id: 'test-1', name: 'CBC', code: 'CBC-1', price: 100.5 },
    ]);
    fetchPatientBills.mockResolvedValue([
      {
        id: 'bill-1',
        patientId: 'patient-1',
        branchId: 'branch-1',
        status: 'ISSUED',
        grandTotal: 500,
        paidAmount: 200,
        outstandingAmount: 300,
      },
    ]);
    fetchPatientBill
      .mockResolvedValueOnce({
        id: 'bill-1',
        patientId: 'patient-1',
        branchId: 'branch-1',
        status: 'ISSUED',
        grandTotal: 601,
        paidAmount: 200,
        outstandingAmount: 401,
      })
      .mockResolvedValueOnce({
        id: 'bill-1',
        patientId: 'patient-1',
        branchId: 'branch-1',
        status: 'ISSUED',
        grandTotal: 601,
        paidAmount: 301,
        outstandingAmount: 300,
      });

    render(<PatientServiceBookingModal open type="LAB" onClose={vi.fn()} />);
    await screen.findByText('CBC');
    await selectPatientAndService('CBC');
    fireEvent.click(screen.getByRole('radio', { name: 'Pay Now' }));
    fireEvent.mouseDown(await screen.findByText('Select method'));
    fireEvent.click(await screen.findByRole('option', { name: 'Cash' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking & Pay Now' }));

    await waitFor(() =>
      expect(recordPatientPayment).toHaveBeenCalledWith(
        'bill-1',
        {
          paymentMethodId: 'cash-id',
          amount: 101,
          currencyCode: 'INR',
          referenceNumber: null,
        },
        expect.any(String)
      )
    );
    expect(await screen.findByText(/partial payment recorded; ₹300\.00 remains outstanding/i))
      .toBeInTheDocument();
    expect(screen.getByLabelText('Issued invoice summary')).toHaveTextContent(
      'Invoice total: ₹601'
    );
    expect(screen.getByLabelText('Issued invoice summary')).toHaveTextContent(
      'Remaining outstanding: ₹300'
    );
  });

  it('resets services and payment state when switching patients', async () => {
    const secondPatient = {
      ...patient,
      id: 'patient-2',
      firstName: 'Ravi',
      lastName: 'Patel',
      uhid: 'UHID-2',
    };
    render(<PatientServiceBookingModal open type="LAB" onClose={vi.fn()} />);
    await screen.findByText('CBC');
    await selectPatientAndService('CBC');
    fireEvent.click(screen.getByRole('radio', { name: 'Pay Now' }));
    fireEvent.mouseDown(await screen.findByText('Select method'));
    fireEvent.click(await screen.findByRole('option', { name: 'Cash' }));
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Amount received now' }), {
      target: { value: '100' },
    });

    searchBookingPatients.mockResolvedValue({ content: [secondPatient] });
    fireEvent.click(screen.getByRole('button', { name: 'Clear patient' }));
    fireEvent.change(screen.getByRole('textbox', { name: 'Search patient by name, UHID or mobile' }), {
      target: { value: 'Ravi' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Ravi Patel/ }));

    expect(screen.getByRole('checkbox', { name: 'Select CBC' })).not.toBeChecked();
    expect(screen.getByRole('radio', { name: 'Pay Later' })).toBeChecked();
    expect(screen.queryByRole('spinbutton', { name: 'Amount received now' })).not.toBeInTheDocument();
    expect(screen.getByLabelText('Patient Name (Auto-filled)')).toHaveValue('Ravi Patel');
  });

  it('reuses the order idempotency key after closing and reopening the modal', async () => {
    createLaboratoryOrder.mockRejectedValueOnce(new TypeError('Network request failed'));
    const onClose = vi.fn();
    const { rerender } = render(
      <PatientServiceBookingModal open type="LAB" onClose={onClose} />
    );
    await screen.findByText('CBC');
    await selectPatientAndService('CBC');
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));
    await waitFor(() => expect(createLaboratoryOrder).toHaveBeenCalledOnce());
    const firstKey = createLaboratoryOrder.mock.calls[0][1];

    rerender(<PatientServiceBookingModal open={false} type="LAB" onClose={onClose} />);
    rerender(<PatientServiceBookingModal open type="LAB" onClose={onClose} />);
    await screen.findByText('CBC');
    await selectPatientAndService('CBC');
    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));

    await waitFor(() => expect(createLaboratoryOrder).toHaveBeenCalledTimes(2));
    expect(createLaboratoryOrder.mock.calls[1][1]).toBe(firstKey);
  });

  it('retries only the failed radiology procedure after a partial booking', async () => {
    fetchBookableServices.mockResolvedValue([
      { id: 'procedure-1', name: 'Chest X-ray', code: 'XR-1', price: 800 },
      { id: 'procedure-2', name: 'CT Head', code: 'CT-1', price: 1200 },
    ]);
    createRadiologyOrder
      .mockResolvedValueOnce({
        id: 'rad-order-1',
        accessionNumber: 'RAD-001',
        patientBillId: 'bill-2',
      })
      .mockRejectedValueOnce(new Error('Procedure service unavailable'))
      .mockResolvedValueOnce({
        id: 'rad-order-2',
        accessionNumber: 'RAD-002',
        patientBillId: 'bill-2',
      });
    render(<PatientServiceBookingModal open type="RADIOLOGY" onClose={vi.fn()} />);
    await screen.findByText('Chest X-ray');
    await selectPatientAndService('Chest X-ray');
    fireEvent.click(screen.getByRole('checkbox', { name: 'Select CT Head' }));
    const submit = screen.getByRole('button', { name: 'Confirm booking' });
    fireEvent.click(submit);
    expect(await screen.findByText(/1 procedure\(s\) were booked/)).toBeInTheDocument();

    fireEvent.click(submit);
    await waitFor(() => expect(screen.getByText(/invoice remains due for later payment/i)).toBeInTheDocument());
    expect(createRadiologyOrder).toHaveBeenCalledTimes(3);
    expect(createRadiologyOrder.mock.calls[0][0].procedureId).toBe('procedure-1');
    expect(createRadiologyOrder.mock.calls[1][0].procedureId).toBe('procedure-2');
    expect(createRadiologyOrder.mock.calls[2][0].procedureId).toBe('procedure-2');
    expect(createRadiologyOrder.mock.calls[1][1]).toBe(createRadiologyOrder.mock.calls[2][1]);
  });
});

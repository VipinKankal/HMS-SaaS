import React from 'react';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

vi.mock('qrcode', () => ({
  default: {
    toDataURL: vi.fn(async (url) => `data:image/png;base64,${btoa(url)}`),
  },
}));

import LabReportDocument, {
  buildLabPages,
  splitLabPageAt,
} from './LabReportDocument';

describe('LabReportDocument', () => {
  afterEach(() => {
    cleanup();
  });

  it('renders patient details and the QR-enabled footer', async () => {
    render(
      React.createElement(LabReportDocument, {
        patient: {
          name: 'Test Patient',
          uhid: 'UHID-TEST',
          ageGender: '30 YRS / M',
        },
        reportData: {
          sampleInfo: {
            regNo: 'REG-TEST',
          },
          panels: [
            {
              department: 'BIOCHEMISTRY',
              panelName: 'TEST PANEL',
              parameters: [
                {
                  name: 'GLUCOSE',
                  value: '95',
                  unit: 'mg/dl',
                  refRange: '70 - 110',
                },
              ],
            },
          ],
        },
        pdfUrl: '/lab-report-pdf?uhid=UHID-TEST&regNo=REG-TEST',
      }),
    );

    expect(screen.getAllByText('Test Patient').length).toBeGreaterThan(0);
    expect(screen.getAllByText('REG-TEST').length).toBeGreaterThan(0);
    expect(screen.getAllByText('GLUCOSE').length).toBeGreaterThan(0);
    expect(screen.getAllByText('NOT VALID FOR MEDICO LEGAL PURPOSE').length).toBeGreaterThan(0);

    await waitFor(() => {
      expect(screen.getAllByAltText('QR code to open this patient PDF').length).toBeGreaterThan(0);
    });
  });

  it('uses a supplied QR code URL when present', () => {
    render(
      React.createElement(LabReportDocument, {
        patient: { name: 'QR Patient', uhid: 'UHID-QR' },
        reportData: {
          sampleInfo: {
            regNo: 'REG-QR',
            qrCodeUrl: 'data:image/png;base64,c3VwcGxpZWQtcXI=',
          },
          panels: [],
        },
      }),
    );

    const qrImage = screen.getByAltText('QR code to open this patient PDF');
    expect(qrImage.getAttribute('src')).toBe('data:image/png;base64,c3VwcGxpZWQtcXI=');
  });

  it('renders custom header metadata and abnormal result flags', () => {
    render(
      React.createElement(LabReportDocument, {
        hospital: {
          name: 'Test Lab',
          phone: '+91 99999',
          registrationNumber: 'REG-HOSPITAL',
        },
        doctor: { name: 'Dr. Test' },
        patient: {
          name: 'Header Patient',
          uhid: 'UHID-HEADER',
          ageGender: '45 YRS / F',
        },
        reportData: {
          sampleInfo: {
            regNo: 'REG-LAB',
            collectedAt: '08/12/2026',
          },
          panels: [
            {
              department: 'HAEMATOLOGY',
              panelName: 'CBC',
              parameters: [
                {
                  name: 'HAEMOGLOBIN',
                  value: '8.2',
                  unit: 'g/dl',
                  refRange: '12 - 16',
                  flag: 'L',
                },
              ],
            },
          ],
        },
      }),
    );

    expect(screen.getAllByText('Test Lab').length).toBeGreaterThan(0);
    expect(document.querySelector('.a4sd-top-reg').textContent).toContain('REG-HOSPITAL');
    expect(screen.getAllByText('Header Patient').length).toBeGreaterThan(0);
    expect(screen.getAllByText('45 YRS / F').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Dr. Test').length).toBeGreaterThan(0);
    expect(screen.getAllByText('REG-LAB').length).toBeGreaterThan(0);
    expect(document.querySelector('.a4sd-val-flag')).toBeTruthy();
  });

  it('splits report rows without losing data', () => {
    const rows = [
      { rowId: 'panel', kind: 'panel-header', panelName: 'PANEL' },
      { rowId: 'a', kind: 'parameter', parameter: { name: 'A' } },
      { rowId: 'b', kind: 'parameter', parameter: { name: 'B' } },
    ];
    const pages = buildLabPages(rows);

    expect(pages).toHaveLength(1);
    expect(pages[0].rows).toHaveLength(3);

    const splitPages = splitLabPageAt(pages, 0, 2);
    expect(splitPages).toHaveLength(2);
    expect(splitPages[0].rows.map((row) => row.rowId)).toEqual(['panel', 'a']);
    expect(splitPages[1].rows.map((row) => row.rowId)).toEqual(['b']);

    expect(splitLabPageAt(pages, 0, 0)).toBe(pages);
    expect(splitLabPageAt(pages, 0, rows.length)).toBe(pages);
  });

  it('renders custom signatories and a supplied footer QR', () => {
    render(
      React.createElement(LabReportDocument, {
        labInCharge: 'Lab Test In-Charge',
        signatory: 'Dr. Test Pathologist',
        patient: { name: 'Footer Patient', uhid: 'UHID-FOOTER' },
        reportData: {
          sampleInfo: {
            regNo: 'REG-FOOTER',
            labTechnicianDegree: 'Test Degree',
            pathologistDegree: 'MD Test',
            qrCodeUrl: 'data:image/png;base64,Zm9vdGVy',
          },
          panels: [],
        },
      }),
    );

    expect(screen.getAllByText('Lab Test In-Charge').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Dr. Test Pathologist').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Test Degree').length).toBeGreaterThan(0);
    expect(screen.getAllByText('MD Test').length).toBeGreaterThan(0);
    expect(screen.getAllByAltText('QR code to open this patient PDF')[0].getAttribute('src'))
      .toBe('data:image/png;base64,Zm9vdGVy');
  });


  it('renders default hospital, patient, and footer values without report data', () => {
    render(React.createElement(LabReportDocument));

    expect(screen.getAllByText('Labsmart Software').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Mrs. Sha Bosco').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Mr. Sachin Sharma').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Dr. A. K. Asthana').length).toBeGreaterThan(0);
  });

  it('shows an unavailable-QR error for an unsupported PDF URL', async () => {
    render(
      React.createElement(LabReportDocument, {
        pdfUrl: 'ftp://lab.example/report',
        patient: { name: 'FTP Patient', uhid: 'UHID-FTP' },
        reportData: { sampleInfo: { regNo: 'REG-FTP' }, panels: [] },
      }),
    );

    await waitFor(() => {
      expect(screen.getAllByRole('alert').length).toBeGreaterThan(0);
      expect(screen.getAllByText('PDF QR unavailable').length).toBeGreaterThan(0);
    });
  });

  it('keeps the A4 sheet and print-oriented footer present', () => {
    const { container } = render(
      React.createElement(LabReportDocument, {
        reportData: { sampleInfo: {}, panels: [] },
      }),
    );

    expect(container.querySelector('.pdf-viewer-stage')).toBeTruthy();
    expect(container.querySelector('.pdf-pages-wrapper')).toBeTruthy();
    expect(container.querySelector('.pdf-document.a4sd-sheet')).toBeTruthy();
    expect(container.querySelector('.a4sd-footer')).toBeTruthy();
  });
});

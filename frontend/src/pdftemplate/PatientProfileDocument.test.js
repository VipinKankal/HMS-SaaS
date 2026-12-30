import React from 'react';
import QRCode from 'qrcode';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import PatientProfileDocument from './PatientProfileDocument';

vi.mock('qrcode', () => ({
  default: {
    toDataURL: vi.fn().mockResolvedValue('data:image/png;base64,test'),
  },
}));

describe('PatientProfileDocument', () => {
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('renders the hospital header and footer around a blank body', async () => {
    const { container } = render(
      React.createElement(PatientProfileDocument),
    );

    const page = container.querySelector('.pdf-document.a4sd-sheet');
    expect(page).toBeTruthy();
    expect(container.querySelector('.pdf-header')).toBeTruthy();
    expect(page.querySelector('.pdf-footer')).toBeTruthy();
    expect(page.querySelector('.pdf-footer-qr-code-slot')).toBeTruthy();
    await screen.findByAltText('QR code to open this patient PDF');
    expect(screen.getByText('Scan for Patient UHID')).toBeTruthy();
    expect(QRCode.toDataURL).toHaveBeenCalledWith(
      new URL('/patient-profile', window.location.origin).href,
      expect.any(Object),
    );
    expect(screen.getByText('Gajanan Hospital')).toBeTruthy();
    expect(page.querySelector('.pdf-hospital-logo-fallback').textContent).toBe('GH');
    expect(screen.getByText('Generated via Hospital Management System')).toBeTruthy();
    const main = page.querySelector('main.pdf-content');
    expect(main).toBeTruthy();
    expect(main.textContent).toBe('');
    expect(page.querySelector('.pdf-page-number').textContent).toBe('Page 1 of 1');
  });

  it('uses the hospital initials if its configured logo fails to load', () => {
    const { container } = render(
      React.createElement(PatientProfileDocument, {
        hospital: { name: 'Gajanan Hospital', logo: '/missing-hospital-logo.svg' },
      }),
    );

    fireEvent.error(container.querySelector('.pdf-hospital-logo'));

    expect(container.querySelector('.pdf-hospital-logo')).toBeNull();
    expect(container.querySelector('.pdf-hospital-logo-fallback').textContent).toBe('GH');
  });
});
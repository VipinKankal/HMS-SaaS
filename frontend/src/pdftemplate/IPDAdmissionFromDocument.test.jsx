import React from 'react';
import QRCode from 'qrcode';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import IPDAdmissionFromDocument from './IPDAdmissionFromDocument';

vi.mock('qrcode', () => ({
  default: {
    toDataURL: vi.fn().mockResolvedValue('data:image/png;base64,test'),
  },
}));

describe('IPDAdmissionFromDocument', () => {
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('renders the hospital header and footer with a blank body', async () => {
    const { container } = render(React.createElement(IPDAdmissionFromDocument));
    const page = container.querySelector('.pdf-document.a4sd-sheet');

    expect(page).toBeTruthy();
    expect(container.querySelector('.pdf-header')).toBeTruthy();
    expect(page.querySelector('.pdf-footer')).toBeTruthy();
    expect(page.querySelector('.pdf-footer-qr-code-slot')).toBeTruthy();
    await screen.findByAltText('QR code to open this patient PDF');
    expect(screen.getByText('Scan for Patient UHID')).toBeTruthy();
    expect(QRCode.toDataURL).toHaveBeenCalledWith(
      new URL('/ipd-admission', window.location.origin).href,
      expect.any(Object),
    );
    expect(screen.getByText('Gajanan Hospital')).toBeTruthy();
    expect(page.querySelector('.pdf-hospital-logo-fallback').textContent).toBe('GH');
    expect(container.querySelector('.pdf-reg-badge').textContent).toContain('MH-HOS-REG-000123');
    expect(screen.getByText('Generated via Hospital Management System')).toBeTruthy();
    const main = page.querySelector('main.pdf-content');
    expect(main).toBeTruthy();
    expect(main.textContent).toBe('');
    expect(page.querySelector('.pdf-page-number').textContent).toBe('Page 1 of 1');
  });
});
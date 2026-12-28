import '@testing-library/jest-dom/vitest';

import { useState } from 'react';
import { it, expect, describe } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';

import { DocumentPreviewDialog } from './fields';

describe('DocumentPreviewDialog', () => {
  it('focuses the dialog, traps tab navigation, and restores focus on close', async () => {
    const opener = document.createElement('button');
    document.body.appendChild(opener);
    opener.focus();
    function PreviewHarness() {
      const [file, setFile] = useState({
        file: { name: 'proof.pdf', size: 12, type: 'application/pdf' },
        previewUrl: null,
      });
      return <DocumentPreviewDialog file={file} onClose={() => setFile(null)} />;
    }

    render(<PreviewHarness />);
    const closeButton = screen.getByRole('button', { name: 'Close preview' });
    expect(closeButton).toHaveFocus();

    fireEvent.keyDown(document, { key: 'Tab' });
    expect(closeButton).toHaveFocus();
    fireEvent.click(closeButton);

    await waitFor(() => expect(opener).toHaveFocus());
    opener.remove();
  });
});

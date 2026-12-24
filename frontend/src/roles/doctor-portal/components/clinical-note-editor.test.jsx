import '@testing-library/jest-dom/vitest';

import { useState } from 'react';
import userEvent from '@testing-library/user-event';
import { render, screen, cleanup } from '@testing-library/react';
import { it, vi, expect, describe, afterEach, beforeAll } from 'vitest';

import ClinicalNoteEditor, { sanitizeClinicalNoteHtml } from './clinical-note-editor';

describe('ClinicalNoteEditor', () => {
  beforeAll(() => {
    const rect = {
      bottom: 0,
      height: 0,
      left: 0,
      right: 0,
      top: 0,
      width: 0,
      x: 0,
      y: 0,
      toJSON: () => ({}),
    };
    document.elementFromPoint = () => document.querySelector('[contenteditable="true"]');
    Element.prototype.getBoundingClientRect = () => rect;
    Element.prototype.getClientRects = () => [rect];
    Range.prototype.getBoundingClientRect = () => rect;
    Range.prototype.getClientRects = () => [rect];
  });

  afterEach(() => cleanup());

  it('clears stale inline grey colors and preserves only black text', () => {
    expect(
      sanitizeClinicalNoteHtml(
        '<p><span style="color: #475569">Old grey</span><span style="color: #0F172A">Black</span><span style="color: #DC2626">Red</span></p>'
      ).replaceAll('#0F172A', '#0f172a')
    ).toBe(
      '<p><span>Old grey</span><span style="color: #0f172a">Black</span><span style="color: #dc2626">Red</span></p>'
    );
  });

  it('removes disallowed markup and attributes', () => {
    expect(
      sanitizeClinicalNoteHtml(
        '<p class="note" onclick="run()"><strong>Safe</strong><a href="javascript:run()"> link</a><img src=x></p>'
      )
    ).toBe('<p><strong>Safe</strong> link</p>');
  });

  it('keeps typing editable, updates parent value, and retains focus', async () => {
    function ControlledNote() {
      const [value, setValue] = useState('');
      return (
        <>
          <output aria-label="Parent note">{value}</output>
          <ClinicalNoteEditor value={value} onChange={setValue} />
        </>
      );
    }

    const user = userEvent.setup();
    render(<ControlledNote />);
    const editor = screen.getByRole('textbox', { name: 'Clinical note' });

    expect(editor).toHaveAttribute('contenteditable', 'true');
    editor.focus();
    await user.type(editor, 'Clinical note', { skipClick: true });

    expect(screen.getByLabelText('Parent note')).toHaveTextContent('<p>Clinical note</p>');
    expect(editor).toHaveTextContent('Clinical note');
    expect(editor).toHaveFocus();
  });

  it('exposes formatting and list controls', async () => {
    const user = userEvent.setup();
    const onChange = vi.fn();
    render(<ClinicalNoteEditor value="" onChange={onChange} />);

    await user.click(screen.getByRole('button', { name: 'Bold' }));
    expect(screen.getByRole('button', { name: 'Bold' })).toHaveAttribute('aria-pressed', 'true');
    await user.click(screen.getByRole('button', { name: 'Bullet list' }));
    expect(screen.getByRole('button', { name: 'Bullet list' })).toHaveAttribute(
      'aria-pressed',
      'true'
    );
    await user.click(screen.getByRole('button', { name: 'Ordered list' }));
    expect(screen.getByRole('button', { name: 'Ordered list' })).toHaveAttribute(
      'aria-pressed',
      'true'
    );
    await user.click(screen.getByRole('button', { name: 'Italic' }));
    expect(screen.getByRole('button', { name: 'Italic' })).toHaveAttribute('aria-pressed', 'true');
    await user.click(screen.getByRole('button', { name: 'Default text color' }));
    expect(screen.getByRole('button', { name: 'Default text color' })).toHaveAttribute(
      'aria-pressed',
      'true'
    );
    await user.click(screen.getByRole('button', { name: 'Red text color' }));
    expect(screen.getByRole('button', { name: 'Red text color' })).toHaveAttribute(
      'aria-pressed',
      'true'
    );
    expect(screen.getByRole('button', { name: 'Undo' })).toBeEnabled();
    expect(onChange).toHaveBeenCalled();
    expect(onChange.mock.calls.every(([html]) => html === sanitizeClinicalNoteHtml(html))).toBe(
      true
    );
  });

  it('applies external updates without emitting an editor update or losing focus', async () => {
    const user = userEvent.setup();
    const onChange = vi.fn();
    const { rerender } = render(
      <ClinicalNoteEditor value="<p>Initial note</p>" onChange={onChange} />
    );
    const editor = screen.getByRole('textbox', { name: 'Clinical note' });
    editor.focus();
    onChange.mockClear();

    rerender(<ClinicalNoteEditor value="<p>Updated note</p>" onChange={onChange} />);

    expect(editor).toHaveTextContent('Updated note');
    expect(editor).toHaveFocus();
    expect(onChange).not.toHaveBeenCalled();
  });

  it('undoes the last editor change', async () => {
    const user = userEvent.setup();
    render(<ClinicalNoteEditor value="<p>Keep</p>" onChange={vi.fn()} />);
    const editor = screen.getByRole('textbox', { name: 'Clinical note' });

    await user.click(screen.getByRole('button', { name: 'Bullet list' }));
    expect(editor.querySelector('ul li')).toHaveTextContent('Keep');
    await user.click(screen.getByRole('button', { name: 'Undo' }));

    expect(editor.querySelector('ul')).toBeNull();
    expect(editor).toHaveTextContent('Keep');
  });
});

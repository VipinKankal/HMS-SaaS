import DOMPurify from 'dompurify';
import StarterKit from '@tiptap/starter-kit';
import { Color } from '@tiptap/extension-color';
import { TextStyle } from '@tiptap/extension-text-style';
import { useRef, useEffect, useLayoutEffect } from 'react';
import { Bold, List, Undo2, Italic, ListOrdered } from 'lucide-react';
import { useEditor, EditorContent, useEditorState } from '@tiptap/react';

const allowedTags = ['p', 'br', 'strong', 'em', 'ul', 'ol', 'li', 'span'];

export function sanitizeClinicalNoteHtml(value) {
  const clean = DOMPurify.sanitize(value || '', {
    ALLOWED_TAGS: allowedTags,
    ALLOWED_ATTR: ['style'],
  });
  const template = document.createElement('template');
  template.innerHTML = clean;
  const blackProbe = document.createElement('span');
  const redProbe = document.createElement('span');
  blackProbe.style.color = '#0F172A';
  redProbe.style.color = '#DC2626';

  template.content.querySelectorAll('span').forEach((span) => {
    const color = span.style.getPropertyValue('color').trim().toLowerCase();
    if (color && color === blackProbe.style.color.toLowerCase()) {
      span.setAttribute('style', 'color: #0f172a');
    } else if (color && color === redProbe.style.color.toLowerCase()) {
      span.setAttribute('style', 'color: #dc2626');
    } else {
      span.removeAttribute('style');
    }
  });

  return template.innerHTML;
}

export function clinicalNotePlainText(value) {
  const template = document.createElement('template');
  template.innerHTML = sanitizeClinicalNoteHtml(value);
  return template.content.textContent.trim();
}

function getEditorHtml(editor) {
  if (!editor || editor.isDestroyed || !editor.view) return null;
  try {
    return editor.getHTML();
  } catch (error) {
    if (
      editor.isDestroyed ||
      !editor.view ||
      (error instanceof TypeError && error.message.includes("'cached'"))
    ) {
      return null;
    }
    throw error;
  }
}

export default function ClinicalNoteEditor({ value, onChange, disabled = false }) {
  const prevValueRef = useRef(sanitizeClinicalNoteHtml(value));
  const editor = useEditor({
    extensions: [StarterKit, TextStyle, Color],
    content: sanitizeClinicalNoteHtml(value),
    editable: !disabled,
    immediatelyRender: false,
    editorProps: {
      attributes: {
        id: 'clinical-note-editor',
        'aria-label': 'Clinical note',
        class: 'clinical-note-content clinical-tiptap',
      },
    },
    onUpdate: ({ editor: updatedEditor }) => {
      const html = getEditorHtml(updatedEditor);
      if (html === null) return;
      onChange(sanitizeClinicalNoteHtml(html));
    },
  });
  const activeMarks = useEditorState({
    editor,
    selector: ({ editor: currentEditor }) => ({
      bold: currentEditor?.isActive('bold') ?? false,
      italic: currentEditor?.isActive('italic') ?? false,
      bulletList: currentEditor?.isActive('bulletList') ?? false,
      orderedList: currentEditor?.isActive('orderedList') ?? false,
      textColor: currentEditor?.getAttributes('textStyle')?.color ?? null,
    }),
  });

  useLayoutEffect(() => {
    if (!editor || editor.isDestroyed || !editor.view) return;
    const nextValue = sanitizeClinicalNoteHtml(value);
    if (nextValue === prevValueRef.current) return;
    const currentHtml = getEditorHtml(editor);
    if (currentHtml === null) return;
    if (sanitizeClinicalNoteHtml(currentHtml) === nextValue) {
      prevValueRef.current = nextValue;
      return;
    }

    const selection = editor.state.selection;
    const wasFocused = editor.isFocused;
    editor.commands.setContent(nextValue, { emitUpdate: false });
    prevValueRef.current = nextValue;
    if (wasFocused && !editor.isDestroyed && editor.view) {
      const maxPosition = Math.max(1, editor.state.doc.content.size - 1);
      const from = Math.max(1, Math.min(selection.from, maxPosition));
      const to = Math.max(1, Math.min(selection.to, maxPosition));
      editor.commands.setTextSelection({ from, to });
      editor.view.focus();
    }
  }, [editor, value]);

  useEffect(() => {
    if (!editor || editor.isDestroyed || !editor.view) return;
    editor.setEditable(!disabled);
  }, [disabled, editor]);

  const actions = [
    {
      label: 'Bold',
      active: activeMarks?.bold,
      Icon: Bold,
      run: () => editor.chain().focus().toggleBold().run(),
    },
    {
      label: 'Italic',
      active: activeMarks?.italic,
      Icon: Italic,
      run: () => editor.chain().focus().toggleItalic().run(),
    },
    {
      label: 'Bullet list',
      active: activeMarks?.bulletList,
      Icon: List,
      run: () => editor.chain().focus().toggleBulletList().run(),
    },
    {
      label: 'Ordered list',
      active: activeMarks?.orderedList,
      Icon: ListOrdered,
      run: () => editor.chain().focus().toggleOrderedList().run(),
    },
    {
      label: 'Undo',
      Icon: Undo2,
      run: () => editor.chain().focus().undo().run(),
    },
  ];

  return (
    <div className="field clinical-note-field">
      <label htmlFor="clinical-note-editor">Clinical note</label>
      <div className="clinical-note-editor">
        <div className="clinical-note-toolbar" role="toolbar" aria-label="Clinical note formatting">
          {actions.map(({ label, active, Icon, run }) => (
            <button
              type="button"
              key={label}
              className={`clinical-note-tool${active ? ' active' : ''}`}
              aria-label={label}
              aria-pressed={active}
              title={label}
              disabled={!editor || disabled}
              onMouseDown={(event) => event.preventDefault()}
              onClick={run}
            >
              <Icon size={15} aria-hidden="true" />
            </button>
          ))}
          <button
            type="button"
            className={`clinical-note-color-swatch${activeMarks?.textColor?.toLowerCase() === '#0f172a' ? ' active' : ''}`}
            aria-label="Default text color"
            aria-pressed={activeMarks?.textColor?.toLowerCase() === '#0f172a'}
            title="Default text color: Black"
            disabled={!editor || disabled}
            onMouseDown={(event) => event.preventDefault()}
            onClick={() => editor.chain().focus().setColor('#0F172A').run()}
          />
          <button
            type="button"
            className={`clinical-note-color-swatch red${activeMarks?.textColor?.toLowerCase() === '#dc2626' ? ' active' : ''}`}
            aria-label="Red text color"
            aria-pressed={activeMarks?.textColor?.toLowerCase() === '#dc2626'}
            title="Red text color"
            disabled={!editor || disabled}
            onMouseDown={(event) => event.preventDefault()}
            onClick={() => editor.chain().focus().setColor('#DC2626').run()}
          />
        </div>
        <EditorContent editor={editor} />
      </div>
    </div>
  );
}

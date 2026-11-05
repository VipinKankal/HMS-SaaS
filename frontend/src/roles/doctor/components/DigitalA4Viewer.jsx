import './DigitalA4Viewer.css';

import { useRef, useMemo, useState, useEffect } from 'react';
import { X, Pin, Plus, Minus, Printer, Maximize2, ChevronLeft, ChevronRight } from 'lucide-react';

const A4_WIDTH = 794;
const A4_HEIGHT = 1123;
const ZOOM_PRESETS = [75, 90, 100, 125, 150, 200];

function pageId(page, index) {
  return page.id || `page-${index + 1}`;
}

function PageFrame({ page, index, scale, className = '' }) {
  return (
    <div
      className={`digital-a4-page-frame ${className}`}
      style={{ width: `${A4_WIDTH * scale}px`, height: `${A4_HEIGHT * scale}px` }}
    >
      <article
        className="digital-a4-page-sheet"
        style={{
          transform: `scale(${scale})`,
          width: `${A4_WIDTH}px`,
          minHeight: `${A4_HEIGHT}px`,
        }}
        aria-label={`A4 page ${index + 1}`}
      >
        {page.content}
      </article>
    </div>
  );
}

export default function DigitalA4Viewer({
  open,
  onClose,
  document: report,
  pages = [],
  initialMode = 'single',
  allowCompare = true,
  onPrint,
}) {
  const viewportRef = useRef(null);
  const [viewport, setViewport] = useState({ width: 1000, height: 700 });
  const [mode, setMode] = useState(initialMode);
  const [currentPage, setCurrentPage] = useState(0);
  const [zoom, setZoom] = useState(null);
  const [comparePages, setComparePages] = useState([]);
  const [pinnedPage, setPinnedPage] = useState(null);

  const fitScale = useMemo(() => {
    const width = Math.max(320, viewport.width - 36);
    const height = Math.max(320, viewport.height - 36);
    return Math.max(0.5, Math.min(width / A4_WIDTH, height / A4_HEIGHT));
  }, [viewport]);

  const fitWidthScale = useMemo(() => Math.max(0.5, (viewport.width - 36) / A4_WIDTH), [viewport]);
  const activeScale = zoom
    ? Math.max(0.5, Math.min(2, zoom / 100))
    : mode === 'all'
      ? fitWidthScale
      : fitScale;
  const pageCount = pages.length;
  const activePage = pages[currentPage] || pages[0];
  const initialComparePageIds = pages.slice(0, Math.min(2, pages.length)).map(pageId).join('|');

  useEffect(() => {
    if (!open) return undefined;
    const node = viewportRef.current;
    const resize = () => {
      if (!node) return;
      setViewport({ width: node.clientWidth, height: node.clientHeight });
    };
    resize();
    const observer = new ResizeObserver(resize);
    observer.observe(node);
    return () => observer.disconnect();
  }, [open]);

  useEffect(() => {
    if (!open) return undefined;
    const body = globalThis.document.body;
    const previousOverflow = body.style.overflow;
    body.style.overflow = 'hidden';
    return () => {
      body.style.overflow = previousOverflow;
    };
  }, [open]);

  useEffect(() => {
    if (!open) return;
    setMode(initialMode);
    setCurrentPage(0);
    setZoom(null);
    setPinnedPage(null);
    setComparePages(initialComparePageIds ? initialComparePageIds.split('|') : []);
  }, [open, initialMode, initialComparePageIds, report?.id]);

  if (!open || !report || !pageCount) return null;

  const setPreset = (value) => {
    setZoom(value);
    setMode('single');
  };
  const setFitPage = () => {
    setZoom(null);
    setMode('single');
  };
  const setFitWidth = () => {
    setZoom(null);
    setMode('all');
  };
  const previous = () => setCurrentPage((value) => Math.max(0, value - 1));
  const next = () => setCurrentPage((value) => Math.min(pageCount - 1, value + 1));
  const toggleComparePage = (id) =>
    setComparePages((items) =>
      items.includes(id)
        ? items.filter((item) => item !== id)
        : items.length < 4
          ? [...items, id]
          : items
    );
  const selectedComparePages = comparePages
    .map((id) => pages.find((page, index) => pageId(page, index) === id))
    .filter(Boolean);
  const compareScale = Math.max(
    0.5,
    Math.min(
      fitScale,
      (viewport.width - 56) /
        (A4_WIDTH * (selectedComparePages.length > 2 ? 2 : selectedComparePages.length || 1))
    )
  );
  const print = () => {
    onPrint?.({ mode, currentPage, comparePages });
    globalThis.window.print();
  };

  return (
    <div
      className="digital-a4-viewer"
      role="dialog"
      aria-modal="true"
      aria-label={`${report.title || 'Digital A4'} viewer`}
    >
      <div className="digital-a4-toolbar">
        <div className="digital-a4-toolbar-group">
          <button
            type="button"
            onClick={() => setPreset(Math.max(50, Math.round((zoom || fitScale * 100) - 15)))}
            aria-label="Zoom out"
          >
            <Minus size={14} />
          </button>
          <select
            value={zoom || Math.round(fitScale * 100)}
            onChange={(event) =>
              event.target.value === 'fit' ? setFitPage() : setPreset(Number(event.target.value))
            }
            aria-label="Zoom level"
          >
            {!zoom && (
              <option value={Math.round(fitScale * 100)}>{Math.round(fitScale * 100)}%</option>
            )}
            {ZOOM_PRESETS.map((preset) => (
              <option key={preset} value={preset}>
                {preset}%
              </option>
            ))}
          </select>
          <button
            type="button"
            onClick={() => setPreset(Math.min(200, Math.round((zoom || fitScale * 100) + 15)))}
            aria-label="Zoom in"
          >
            <Plus size={14} />
          </button>
          <button
            type="button"
            className={!zoom && mode === 'single' ? 'active' : ''}
            onClick={setFitPage}
          >
            <Maximize2 size={13} /> Fit Page
          </button>
          <button
            type="button"
            className={!zoom && mode === 'all' ? 'active' : ''}
            onClick={setFitWidth}
          >
            Fit Width
          </button>
        </div>
        <div className="digital-a4-toolbar-group digital-a4-mode-group">
          <button
            type="button"
            className={mode === 'single' ? 'active' : ''}
            onClick={() => {
              setMode('single');
              setZoom(null);
            }}
          >
            Single Page
          </button>
          <button type="button" className={mode === 'all' ? 'active' : ''} onClick={setFitWidth}>
            All Pages
          </button>
          {allowCompare && (
            <button
              type="button"
              className={mode === 'compare' ? 'active' : ''}
              onClick={() => {
                setMode('compare');
                setZoom(null);
              }}
            >
              Compare
            </button>
          )}
        </div>
        <div className="digital-a4-toolbar-group digital-a4-navigation-group">
          {mode === 'single' && (
            <>
              <button
                type="button"
                onClick={previous}
                disabled={currentPage === 0}
                aria-label="Previous page"
              >
                <ChevronLeft size={14} /> Previous
              </button>
              <span>
                Page {currentPage + 1} of {pageCount}
              </span>
              <button
                type="button"
                onClick={next}
                disabled={currentPage === pageCount - 1}
                aria-label="Next page"
              >
                Next <ChevronRight size={14} />
              </button>
            </>
          )}
          <button type="button" onClick={print}>
            <Printer size={14} /> Print
          </button>
          <button type="button" onClick={onClose}>
            <X size={14} /> Close
          </button>
        </div>
      </div>
      {mode === 'compare' && (
        <div className="digital-a4-compare-picker">
          <span>Select 2–4 pages</span>
          {pages.map((page, index) => {
            const id = pageId(page, index);
            return (
              <button
                type="button"
                key={id}
                className={comparePages.includes(id) ? 'selected' : ''}
                onClick={() => toggleComparePage(id)}
              >
                Page {index + 1}
              </button>
            );
          })}
        </div>
      )}
      <div className={`digital-a4-viewer-body mode-${mode}`} ref={viewportRef}>
        {mode === 'single' && activePage && (
          <div className="digital-a4-page-center digital-a4-print-page">
            <PageFrame page={activePage} index={currentPage} scale={activeScale} />
          </div>
        )}
        {mode === 'all' && (
          <div className="digital-a4-all-pages">
            {pages.map((page, index) => (
              <div className="digital-a4-print-page" key={pageId(page, index)}>
                <PageFrame page={page} index={index} scale={activeScale} />
              </div>
            ))}
          </div>
        )}
        {mode === 'compare' && (
          <div className={`digital-a4-compare-grid count-${selectedComparePages.length}`}>
            {(selectedComparePages.length ? selectedComparePages : pages.slice(0, 2)).map(
              (page) => {
                const index = pages.findIndex(
                  (item, itemIndex) => pageId(item, itemIndex) === pageId(page, pages.indexOf(page))
                );
                const pinned = pinnedPage === pageId(page, index);
                return (
                  <div
                    className={`digital-a4-compare-panel digital-a4-print-page ${pinned ? 'pinned' : ''}`}
                    key={pageId(page, index)}
                  >
                    <div className="digital-a4-compare-panel-head">
                      <span>Page {index + 1}</span>
                      <button
                        type="button"
                        onClick={() => setPinnedPage(pinned ? null : pageId(page, index))}
                      >
                        <Pin size={12} /> {pinned ? 'Pinned' : 'Pin page'}
                      </button>
                    </div>
                    <PageFrame page={page} index={index} scale={compareScale} />
                  </div>
                );
              }
            )}
          </div>
        )}
      </div>
    </div>
  );
}


'use client';

import '../styles/lab-report-document.css';

import React, { useRef, useMemo, useState, useLayoutEffect } from 'react';

import LabHeader from './LabHeader';
import LabFooter from './LabFooter';

const defaultHospital = {
  name: 'Labsmart Software',
  tagline: 'Sample Letterhead',
  phone: '+91 12345 67890',
  email: 'yourlabname@gmail.com',
  website: 'https://www.yourlabname.in/',
  registrationNumber: 'XXXX54826XX',
  workTimings: 'Monday to Sunday, 8 am to 8 pm',
  logo: '',
};

const demoDoctor = {
  name: 'Self',
};

const demoPatient = {
  name: 'Mrs. Sha Bosco',
  uhid: '1003',
  ageGender: '98 YRS / F',
  visitDate: '16/10/2024',
};

const demoLabReportData = {
  sampleInfo: {
    regNo: '1003',
    registeredAt: '16/10/2024 05:28 PM',
    collectedAt: '16/10/2024',
    receivedAt: '16/10/2024',
    reportedAt: '16/10/2024 05:31 PM',
    labTechnician: 'Mr. Sachin Sharma',
    labTechnicianDegree: 'DMLT, Lab Incharge',
    pathologist: 'Dr. A. K. Asthana',
    pathologistDegree: 'MBBS, MD Pathologist',
  },
  panels: [
    {
      department: 'BIOCHEMISTRY',
      panelName: 'KIDNEY FUNCTION TEST (KFT)',
      parameters: [
        {
          name: 'BUN',
          value: '10.27',
          unit: 'mg/dl',
          refRange: '7.9 - 20',
          flag: '',
        },
        {
          name: 'SERUM UREA',
          value: '22',
          unit: 'mg/dl',
          refRange: '21 - 43',
          flag: '',
        },
        {
          name: 'SERUM CREATININE',
          value: '1.01',
          unit: 'mg/dl',
          refRange: '0.55 - 1.02',
          flag: '',
        },
        {
          name: 'EGFR',
          method: 'Method: Calculated',
          value: '50.32',
          unit: 'ml/min/1.73m^2',
          refRange: '> 90',
          flag: 'L',
        },
        {
          name: 'EGFR CATEGORY',
          method: 'Method: Calculated',
          value: 'G3a',
          unit: '',
          refRange: '',
          flag: '',
        },
        {
          name: 'SERUM CALCIUM',
          value: '9.2',
          unit: 'mg/dl',
          refRange: '8.8 - 10.6',
          flag: '',
        },
        {
          name: 'SERUM POTASSIUM',
          value: '3.6',
          unit: 'mmol/L',
          refRange: '3.5 - 5.1',
          flag: '',
        },
        {
          name: 'SERUM SODIUM',
          value: '138',
          unit: 'mmol/L',
          refRange: '136 - 146',
          flag: '',
        },
        {
          name: 'SERUM URIC ACID',
          value: '4',
          unit: 'mg/dl',
          refRange: '2.6 - 6',
          flag: '',
        },
        {
          name: 'UREA / CREATININE RATIO',
          value: '21.78',
          unit: '',
          refRange: '',
          flag: '',
        },
        {
          name: 'BUN / CREATININE RATIO',
          value: '10.17',
          unit: '',
          refRange: '',
          flag: '',
        },
      ],
    },
  ],
  interpretations: [
    {
      description:
        'Creatinine is a nitrogenous waste product formed in muscle from creatine phosphate. Endogenous production of creatinine is proportional to muscle mass and body weight.',
      comparisonLeftTitle: 'Causes of Increased Serum Creatinine Level',
      comparisonLeftItems: [
        '1. Pre-renal, renal, and post-renal azotemia',
        '2. Large amount of dietary meat',
        '3. Active acromegaly and gigantism',
      ],
      comparisonRightTitle: 'Causes of Decreased Serum Creatinine Level',
      comparisonRightItems: [
        '1. Pregnancy',
        '2. Increasing age (reduction in muscle mass)',
      ],
    },
    {
      description:
        'GFR is measured to (i) detect suspected incipient kidney disease (i.e. early detection), (ii)monitor the course of established kidney disease, (iii) plan renal replacement therapy in advanced renal disease, and (iv) adjust the dosage of certain drugs which are nephrotoxic.',
    },
    {
      description:
        'BUN/creatinine ratio is to discriminate pre-renal and post-renal azotemia from renal azotemia.',
    },
  ],
};

const MAX_AUTO_SPLITS = 25;

const flattenReportRows = (panels = []) => {
  const rows = [];
  panels.forEach((panel, panelIdx) => {
    rows.push({
      rowId: `panel-head-${panelIdx}`,
      kind: 'panel-header',
      panelIndex: panelIdx,
      panelName: panel.panelName,
      department: panel.department,
    });

    (panel.parameters || []).forEach((param, paramIdx) => {
      rows.push({
        rowId: `param-${panelIdx}-${paramIdx}`,
        kind: 'parameter',
        panelIndex: panelIdx,
         parameter: param,
      });
    });
  });
  return rows;
};

const buildLabPages = (rows = []) => [
  {
    pageId: 'lab-page-1',
    isFirstPage: true,
    rows,
    startIndex: 0,
  },
];

const splitLabPageAt = (pages, pageIndex, splitAtOffset) => {
  const current = pages[pageIndex];
  if (!current || splitAtOffset <= 0 || splitAtOffset >= current.rows.length) {
    return pages;
  }

  const movedRows = current.rows.slice(splitAtOffset);
  const updatedCurrent = {
    ...current,
    rows: current.rows.slice(0, splitAtOffset),
  };

  const existingNext = pages[pageIndex + 1];
  const nextStartIndex = existingNext
    ? Math.max(0, existingNext.startIndex - movedRows.length)
    : current.startIndex + splitAtOffset;

  const updatedFollowing = {
    pageId: existingNext?.pageId || `lab-page-${pageIndex + 2}`,
    isFirstPage: false,
    rows: [...movedRows, ...(existingNext?.rows || [])],
    startIndex: nextStartIndex,
  };

  const nextPages = [...pages];
  nextPages[pageIndex] = updatedCurrent;
  nextPages[pageIndex + 1] = updatedFollowing;
  return nextPages;
};

const LabReportDocument = ({
  hospital = defaultHospital,
  doctor = demoDoctor,
  patient = demoPatient,
  signatory,
  labInCharge,
  reportData = demoLabReportData,
  pdfUrl,
  children,
} = {}) => {
  const {
    sampleInfo = {},
    panels = [],
    interpretations = [],
    notes = [],
    remarks = [],
    advice = [],
  } = reportData || {};
  const reportNotes = Array.isArray(notes) ? notes : [notes].filter(Boolean);
  const reportRemarks = Array.isArray(remarks) ? remarks : [remarks].filter(Boolean);
  const reportAdvice = Array.isArray(advice) ? advice : [advice].filter(Boolean);

  const allRows = useMemo(() => flattenReportRows(panels), [panels]);
  const initialPages = useMemo(() => buildLabPages(allRows), [allRows]);

  const [layoutState, setLayoutState] = useState(() => ({
    source: initialPages,
    pages: initialPages,
    splits: 0,
    seenSignatures: new Set(),
  }));

  const activeLayout = layoutState.source === initialPages ? layoutState : null;
  const pageLayout = activeLayout ? activeLayout.pages : initialPages;
  const pagesWrapperRef = useRef(null);

  useLayoutEffect(() => {
    if (window.innerWidth <= 820) return;
    if (children) return;

    if (!activeLayout) {
      setLayoutState({
        source: initialPages,
        pages: initialPages,
        splits: 0,
        seenSignatures: new Set(),
      });
      return;
    }

    if (activeLayout.splits >= MAX_AUTO_SPLITS) return;

    const pageElements = pagesWrapperRef.current?.querySelectorAll('[data-lab-page]');
    if (!pageElements || pageElements.length !== pageLayout.length) return;

    for (let pageIndex = 0; pageIndex < pageElements.length; pageIndex += 1) {
      const pageEl = pageElements[pageIndex];
      const content = pageEl.querySelector('.pdf-content');
      const footer = pageEl.querySelector('.a4sd-footer');
      if (!content) continue;

      const pageRect = pageEl.getBoundingClientRect();
      const contentRect = content.getBoundingClientRect();
      const footerHeight = footer ? footer.getBoundingClientRect().height : 0;

      const a4BottomLimit = pageRect.top + pageEl.clientHeight - footerHeight - 8;
      const effectiveBottom = Math.min(
        contentRect.bottom > 0 ? contentRect.bottom : a4BottomLimit,
        a4BottomLimit
      );

      const flowElements = Array.from(content.querySelectorAll('[data-lab-flow-offset]'));

      const overflowingEl = flowElements.find(
        (el) => el.getBoundingClientRect().bottom > effectiveBottom
      );

      if (!overflowingEl) continue;

      const localOffset = Number(overflowingEl.dataset.labFlowOffset);
      if (pageIndex > 0 && pageLayout[pageIndex].rows.length <= 1) {
        continue;
      }

      const nextPages = splitLabPageAt(pageLayout, pageIndex, localOffset);
      const nextSignature = nextPages.map((p) => `${p.startIndex}:${p.rows.length}`).join('||');

      if (activeLayout.seenSignatures.has(nextSignature)) {
        continue;
      }

      const nextSeen = new Set(activeLayout.seenSignatures);
      nextSeen.add(nextSignature);

      setLayoutState({
        source: initialPages,
        pages: nextPages,
        splits: activeLayout.splits + 1,
        seenSignatures: nextSeen,
      });
      return;
    }
  }, [activeLayout, children, initialPages, pageLayout]);

  const resolvedPdfUrl = useMemo(() => {
    if (pdfUrl) return pdfUrl;
    const params = new URLSearchParams();
    if (patient?.uhid) params.set('uhid', patient.uhid);
    if (sampleInfo?.regNo) params.set('regNo', sampleInfo.regNo);
    const query = params.toString();
    return query ? `/lab-report-pdf?${query}` : '/lab-report-pdf';
  }, [patient?.uhid, pdfUrl, sampleInfo?.regNo]);

  return (
    <div className="lab-report-viewer pdf-viewer-stage">
      <div className="pdf-pages-wrapper" ref={pagesWrapperRef}>
        {pageLayout.map((page, pageIndex) => {
          const isLastPage = pageIndex === pageLayout.length - 1;
          return (
            <div
              className="pdf-document pdf-back-to-back a4sd-sheet lab-report-document"
              data-lab-page={pageIndex + 1}
              key={page.pageId || pageIndex}
            >
              <LabHeader
                hospital={hospital}
                doctor={doctor}
                patient={patient}
                sampleInfo={sampleInfo}
                pdfUrl={resolvedPdfUrl}
              />

              <main className="pdf-content a4sd-main">
                {children ? (
                  children
                ) : (
                  <>
                    {page.rows[0]?.kind === 'panel-header' && (
                      <div className="a4sd-report-heading" data-lab-flow-offset="1">
                        {page.rows[0].department && (
                          <div className="a4sd-dept-title">
                            {page.rows[0].department}
                          </div>
                        )}
                        <div className="a4sd-panel-title">
                          {page.rows[0].panelName}
                        </div>
                      </div>
                    )}
                    {page.rows.some((row, rowIndex) => rowIndex > 0 || row.kind !== 'panel-header') && (
                      <section className="pdf-content-section a4sd-table-section">
                        <table className="a4sd-table">
                          <thead>
                            <tr>
                              <th className="a4sd-th-test">TEST</th>
                              <th className="a4sd-th-val">VALUE</th>
                              <th className="a4sd-th-unit">UNIT</th>
                              <th className="a4sd-th-ref">REFERENCE</th>
                            </tr>
                          </thead>
                          <tbody>
                            {page.rows.map((row, localIdx) => {
                              if (localIdx === 0 && row.kind === 'panel-header') {
                                return null;
                              }

                              if (row.kind === 'panel-header') {
                                return (
                                  <tr
                                    className="a4sd-panel-row"
                                    data-lab-flow-offset={localIdx}
                                    key={row.rowId}
                                  >
                                    <td colSpan={4}>
                                      {row.department && (
                                        <div className="a4sd-dept-title">
                                          {row.department}
                                        </div>
                                      )}
                                      <div className="a4sd-panel-title">
                                        {row.panelName}
                                        {pageIndex > 0 && ' (CONTINUED)'}
                                      </div>
                                    </td>
                                  </tr>
                                );
                              }

                              const { parameter } = row;
                              const rawFlag = (parameter.flag || '').trim().toUpperCase();
                              const isAbnormal =
                                rawFlag === 'L' ||
                                rawFlag === 'H' ||
                                rawFlag === 'LOW' ||
                                rawFlag === 'HIGH';
                              const flagChar =
                                rawFlag === 'LOW'
                                  ? 'L'
                                  : rawFlag === 'HIGH'
                                  ? 'H'
                                  : rawFlag;

                              return (
                                <tr
                                  className="a4sd-data-row"
                                  data-lab-flow-offset={localIdx}
                                  key={row.rowId}
                                >
                                  <td className="a4sd-td-test">
                                    <div className="a4sd-param-title">
                                      {parameter.name}
                                    </div>
                                    {parameter.method && (
                                      <div className="a4sd-param-sub">
                                        {parameter.method}
                                      </div>
                                    )}
                                  </td>
                                  <td
                                    className={`a4sd-td-val ${
                                      isAbnormal ? 'a4sd-val-flag' : ''
                                    }`}
                                  >
                                    {flagChar && (
                                      <span className="a4sd-flag-letter">
                                        {flagChar}
                                      </span>
                                    )}
                                    <span>{parameter.value}</span>
                                  </td>
                                  <td className="a4sd-td-unit">
                                    {parameter.unit || ''}
                                  </td>
                                  <td className="a4sd-td-ref">
                                    {parameter.refRange || ''}
                                  </td>
                                </tr>
                              );
                            })}
                          </tbody>
                        </table>
                      </section>
                    )}

                    {isLastPage &&
                      (reportNotes.length > 0 ||
                        reportRemarks.length > 0 ||
                        reportAdvice.length > 0) && (
                        <section className="a4sd-report-notes" aria-label="Report notes and advice">
                          {reportNotes.map((note, idx) => (
                            <p key={`note-${idx}`}><strong>Note:</strong> {note}</p>
                          ))}
                          {reportRemarks.map((remark, idx) => (
                            <p key={`remark-${idx}`}><strong>Remark:</strong> {remark}</p>
                          ))}
                          {reportAdvice.map((item, idx) => (
                            <p key={`advice-${idx}`}><strong>Advice:</strong> {item}</p>
                          ))}
                        </section>
                      )}

                    {isLastPage && interpretations.length > 0 && (
                      <section className="pdf-content-section a4sd-interp-wrap">
                        {interpretations.map((block, idx) => (
                          <div className="a4sd-interp-item" key={idx}>
                            {block.description && (
                              <p className="a4sd-interp-text">
                                {block.description}
                              </p>
                            )}

                            {(block.comparisonLeftItems?.length > 0 ||
                              block.comparisonRightItems?.length > 0) && (
                              <table className="a4sd-causes-table">
                                <thead>
                                  <tr>
                                    <th>{block.comparisonLeftTitle || ''}</th>
                                    <th>{block.comparisonRightTitle || ''}</th>
                                  </tr>
                                </thead>
                                <tbody>
                                  <tr>
                                    <td>
                                      {(block.comparisonLeftItems || []).map(
                                        (line, lIdx) => (
                                          <div key={lIdx}>{line}</div>
                                        )
                                      )}
                                    </td>
                                    <td>
                                      {(block.comparisonRightItems || []).map(
                                        (line, rIdx) => (
                                          <div key={rIdx}>{line}</div>
                                        )
                                      )}
                                    </td>
                                  </tr>
                                </tbody>
                              </table>
                            )}
                          </div>
                        ))}
                      </section>
                    )}
                  </>
                )}
              </main>

              <LabFooter
                hospital={hospital}
                sampleInfo={sampleInfo}
                patient={patient}
                pageNumber={pageIndex + 1}
                totalPages={pageLayout.length}
                signatory={signatory}
                labInCharge={labInCharge}
                pdfUrl={pdfUrl}
              />
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default LabReportDocument;
export { buildLabPages, splitLabPageAt };

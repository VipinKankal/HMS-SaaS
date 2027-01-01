import '@fontsource/tiro-devanagari-hindi/400.css';
import '@fontsource/tiro-devanagari-marathi/400.css';
import './prescription-pdf-template.css';

import React, { useRef, useMemo, useState, useEffect, useLayoutEffect } from 'react';

import PdfHeader from './PrescriptionPdfHeader';
import PdfFooter from './PrescriptionPdfFooter';
import {
  localizePrescriptionMedicine,
  normalizePrescriptionLanguage,
} from './prescriptionLocalization';

const defaultHospital = {
  name: 'Gajanan Hospital',
  nameMr: 'गजानन हॉस्पिटल',
  tagline: 'Multi-Speciality Healthcare & Critical Care Center',
  address: 'Building 12, MG Road, Chhatrapati Sambhajinagar, Maharashtra, 431001',
  phone: '+91 0240 000000',
  email: 'info@gajananhospital.com',
  website: 'https://www.gajananhospital.com',
  emergencyNumber: '+91 98220 00000',
  registrationNumber: 'MH-HOS-REG-000123',
  openingTime: '09:00 AM',
  closingTime: '09:00 PM',
  weeklyOff: 'Sunday (Emergency Open)',
  emergencyAvailability: '24 x 7 Available',
};

const demoDoctor = {
  name: 'Dr. Aarav Kulkarni',
  department: 'General Medicine',
  qualification: 'MBBS, MD (Medicine)',
  appointmentId: 'APT-DEMO-001',
};

const demoPatient = {
  name: 'Anita Patil (Demo)',
  uhid: 'DEMO-UHID-001',
  ageGender: '34 Yrs / Female',
  visitDate: '07 Dec 2026',
};

const demoClinicalData = {
  vitals: {
    bp: '120/80 mmHg',
    pulse: '78 bpm',
    temp: '99.2 °F',
    spo2: '99%',
    weight: '62 kg',
  },
  clinicalNotes: {
    chiefComplaints: 'BETTER',
    examination: 'Joint stiffness mild, no acute synovitis, chest clear.',
    diagnosis: 'UNDIFFERENTIATED ARTHRITIS ANTICCP , RA FAC NEG',
  },
  medications: [
    {
      name: 'JAKSEAS TAB',
      composition: 'TOFACITINIB 5 MG',
      dosage: '0–0–1',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
    },
    {
      name: 'JAKSEAS TAB',
      composition: 'TOFACITINIB 5 MG',
      dosage: '0–0–1',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
    },
    {
      name: 'JAKSEAS TAB',
      composition: 'TOFACITINIB 5 MG',
      dosage: '0–0–1',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
    },
    {
      name: 'PAN-D CAP',
      composition: 'PANTOPRAZOLE 40 MG + DOMPERIDONE 30 MG',
      dosage: '1–0–0',
      freqDuration: 'दररोज 30 दिवस',
      freqSub: '(रोजी)',
      qty: '30',
      timingMr: '1 - गोळी सकाळी, ( नाश्त्यापूर्वी )',
    },
    {
      name: 'FOLVITE 5 MG TAB',
      composition: 'FOLIC ACID 5 MG',
      dosage: '1–0–0',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी सकाळी, ( जेवणानंतर )',
    },
    {
      name: 'SHELCAL-HD TAB',
      composition: 'CALCIUM + VITAMIN D3',
      dosage: '0–0–1',
      freqDuration: 'दररोज 30 दिवस',
      freqSub: '(रोजी)',
      qty: '30',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
    },
    {
      name: 'PAN-D CAP',
      composition: 'PANTOPRAZOLE 40 MG + DOMPERIDONE 30 MG',
      dosage: '1–0–0',
      freqDuration: 'दररोज 30 दिवस',
      freqSub: '(रोजी)',
      qty: '30',
      timingMr: '1 - गोळी सकाळी, ( नाश्त्यापूर्वी )',
    },
    {
      name: 'JAKSEAS TAB',
      composition: 'TOFACITINIB 5 MG',
      dosage: '0–0–1',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
    },
    {
      name: 'ETORILINK-60 TAB',
      composition: 'ETORICOXIB',
      dosage: '0–1–0',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी दुपारी, ( जेवणानंतर )',
    },
    {
      name: 'RUJUKAL-XT TAB',
      composition: 'CALCIUM CARBONATE VITAMIN D3 METHYLCOBALAMIN L-MET',
      dosage: '0–0–1',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
    },
    {
      name: 'PAN-D CAP',
      composition: 'PANTOPRAZOLE 40 MG + DOMPERIDONE 30 MG',
      dosage: '1–0–0',
      freqDuration: 'दररोज 30 दिवस',
      freqSub: '(रोजी)',
      qty: '30',
      timingMr: '1 - गोळी सकाळी, ( नाश्त्यापूर्वी )',
    },
    {
      name: 'FOLVITE 5 MG TAB',
      composition: 'FOLIC ACID 5 MG',
      dosage: '1–0–0',
      freqDuration: 'दररोज 40 दिवस',
      freqSub: '(रोजी)',
      qty: '40',
      timingMr: '1 - गोळी सकाळी, ( जेवणानंतर )',
    },
    {
      name: 'SHELCAL-HD TAB',
      composition: 'CALCIUM + VITAMIN D3',
      dosage: '0–0–1',
      freqDuration: 'दररोज 30 दिवस',
      freqSub: '(रोजी)',
      qty: '30',
      timingMr: '1 - गोळी संध्याकाळी, ( जेवणानंतर )',
    },
    {
      name: 'NEUROBION FORTE TAB',
      composition: 'VITAMIN B-COMPLEX + B12',
      dosage: '0–1–0',
      freqDuration: 'दररोज 30 दिवस',
      freqSub: '(रोजी)',
      qty: '30',
      timingMr: '1 - गोळी दुपारी, ( जेवणानंतर )',
    },
    {
      name: 'DOLO-650 TAB',
      composition: 'PARACETAMOL 650 MG',
      dosage: '1–0–1 (SOS)',
      freqDuration: 'आवश्यकतेनुसार',
      freqSub: '(गरज पडल्यास)',
      qty: '10',
      timingMr: '1 - गोळी गरज पडल्यास, ( जेवणानंतर )',
    },
  ],
  labTests: [
    {
      testName: 'Complete Blood Count (CBC)',
      urgency: 'Routine',
      notes: 'Hb, WBC, Platelets & ESR',
    },
    {
      testName: 'CRP (Quantitative)',
      urgency: 'Routine',
      notes: 'Inflammatory activity check',
    },
    {
      testName: 'Liver Function Test (LFT)',
      urgency: 'Priority',
      notes: 'Baseline hepatic monitoring',
    },
    {
      testName: 'Kidney Function Test (KFT / Serum Creatinine)',
      urgency: 'Priority',
      notes: 'Renal function check',
    },
    {
      testName: 'Urine Routine & Microscopic',
      urgency: 'Routine',
      notes: 'Routine screening',
    },
    {
      testName: 'Lipid Profile',
      urgency: 'Routine',
      notes: 'Periodic metabolic check',
    },
  ],
  followUpLabel: 'फेरतपासणी : 30-December-2026 बुधवार',
  advice: [
    'Drink plenty of water and follow scheduled medication timings.',
    'Report early if rash, severe gastric upset, or swelling occurs.',
  ],
};

const buildPages = ({ medications = [], labTests = [], clinicalNotes }) => [
  {
    pageId: 'page-1',
    isFirstPage: true,
    showClinicalSummary: Boolean(
      clinicalNotes && (
        clinicalNotes.diagnosis
        || clinicalNotes.chiefComplaints
        || clinicalNotes.examination
      )
    ),
    medications,
    rxStartIndex: 0,
    labTests,
    labStartIndex: 0,
  },
];

const normalizeLabTests = (items = []) =>
  items.map((item) => {
    if (typeof item === 'string') return { testName: item };
    const sourceLabel = {
      IN_HOUSE: '(In-house)',
      EXTERNAL: '(External)',
      CUSTOM: '(Custom)',
    }[item.source];
    return {
      testName: item.testName || item.name,
      urgency: sourceLabel || item.urgency,
      notes: item.notes,
    };
  });

const getLayoutSignature = (pages) =>
  pages
    .map(
      (page) =>
        `${page.rxStartIndex}:${page.medications.length}|${page.labStartIndex}:${page.labTests.length}`
    )
    .join('||');

const hasPageContent = (page) =>
  page.showClinicalSummary || page.medications.length > 0 || page.labTests.length > 0;

const splitPageAt = (pages, pageIndex, type, itemIndex) => {
  const current = pages[pageIndex];
  if (!current) return pages;

  const following = pages[pageIndex + 1] || {
    pageId: `page-${pageIndex + 2}`,
    isFirstPage: false,
    showClinicalSummary: false,
    medications: [],
    rxStartIndex: current.rxStartIndex + current.medications.length,
    labTests: [],
    labStartIndex: current.labStartIndex + current.labTests.length,
  };

  const updatedCurrent = { ...current };
  const updatedFollowing = { ...following };

  if (type === 'medication') {
    const splitIndex = itemIndex - current.rxStartIndex;
    if (splitIndex < 0 || splitIndex >= current.medications.length) {
      return pages;
    }

    const movedMedications = current.medications.slice(splitIndex);
    updatedCurrent.medications = current.medications.slice(0, splitIndex);
    updatedFollowing.medications = [...movedMedications, ...following.medications];
    updatedFollowing.rxStartIndex = itemIndex;

    if (current.labTests.length > 0) {
      updatedFollowing.labTests = [...current.labTests, ...following.labTests];
      updatedFollowing.labStartIndex = current.labStartIndex;
      updatedCurrent.labTests = [];
    }
  } else if (type === 'lab') {
    const splitIndex = itemIndex - current.labStartIndex;
    if (splitIndex < 0 || splitIndex >= current.labTests.length) {
      return pages;
    }

    const movedLabs = current.labTests.slice(splitIndex);
    updatedCurrent.labTests = current.labTests.slice(0, splitIndex);
    updatedFollowing.labTests = [...movedLabs, ...following.labTests];
    updatedFollowing.labStartIndex = itemIndex;
  } else if (type === 'lab-section') {
    if (!current.labTests.length) return pages;
    updatedFollowing.labTests = [...current.labTests, ...following.labTests];
    updatedFollowing.labStartIndex = current.labStartIndex;
    updatedCurrent.labTests = [];
  } else {
    return pages;
  }

  updatedFollowing.isFirstPage = false;
  updatedFollowing.showClinicalSummary = false;

  const updatedPages = [...pages];
  updatedPages[pageIndex] = updatedCurrent;
  if (pageIndex + 1 < pages.length) {
    updatedPages[pageIndex + 1] = updatedFollowing;
  } else {
    updatedPages.push(updatedFollowing);
  }

  if (!hasPageContent(updatedCurrent)) {
    updatedPages.splice(pageIndex, 1);
  }

  if (updatedPages.length > 0 && !updatedPages[0].isFirstPage) {
    updatedPages[0] = { ...updatedPages[0], isFirstPage: true };
  }

  return updatedPages;
};

const RxLogoBadge = () => (
  <span className="pdf-rx-logo-badge" aria-label="Rx Prescription">
    <span className="pdf-rx-logo-glyph">℞</span>
  </span>
);

const PdfDocument = ({
  hospital = defaultHospital,
  documentTitle = 'OPD Consultation, Prescription & Lab Advise',
  subBranch = 'Main Branch — MG Road',
  doctor = demoDoctor,
  patient = demoPatient,
  signatory = 'Dr. Aarav Kulkarni (MD Medicine)',
  clinicalData,
  labTests: providedLabTests,
  language,
  demoPreview = false,
  pdfUrl,
  children,
} = {}) => {
  const pdfClinicalData = clinicalData ?? (demoPreview ? demoClinicalData : {});
  const {
    clinicalNotes,
    medications: sourceMedications = [],
    advice = [],
    followUpLabel,
    followUpDate,
    nextVisitDate,
    followUpTime,
    nextVisitTime,
  } = pdfClinicalData;
  const normalizedLanguage = normalizePrescriptionLanguage(language);
  const medications = useMemo(
    () =>
      sourceMedications.map((medicine) =>
        localizePrescriptionMedicine(medicine, normalizedLanguage)
      ),
    [normalizedLanguage, sourceMedications]
  );
  const labTests = useMemo(
    () => normalizeLabTests(providedLabTests ?? pdfClinicalData.labTests ?? []),
    [pdfClinicalData.labTests, providedLabTests]
  );

  const initialPages = useMemo(
    () =>
      buildPages({
        medications,
        labTests,
        clinicalNotes,
      }),
    [medications, labTests, clinicalNotes]
  );

  const [layoutState, setLayoutState] = useState(() => ({
    source: initialPages,
    pages: initialPages,
    seenSignatures: new Set([getLayoutSignature(initialPages)]),
  }));

  const activeLayout = layoutState.source === initialPages ? layoutState : null;
  const pageLayout = activeLayout ? activeLayout.pages : initialPages;
  const pagesWrapperRef = useRef(null);
  const [measurementVersion, setMeasurementVersion] = useState(0);

  useEffect(() => {
    if (children) return undefined;

    const wrapper = pagesWrapperRef.current;
    if (!wrapper || typeof ResizeObserver === 'undefined') return undefined;

    const observer = new ResizeObserver(() => {
      setMeasurementVersion((version) => version + 1);
    });
    wrapper
      .querySelectorAll('.pdf-content, .pdf-footer')
      .forEach((element) => observer.observe(element));

    return () => observer.disconnect();
  }, [children, pageLayout]);

  useLayoutEffect(() => {
    if (children) return undefined;

    if (!activeLayout) {
      setLayoutState({
        source: initialPages,
        pages: initialPages,
        seenSignatures: new Set([getLayoutSignature(initialPages)]),
      });
      return undefined;
    }

    const pageElements = pagesWrapperRef.current?.querySelectorAll('[data-pdf-page]');
    if (!pageElements || pageElements.length !== pageLayout.length) return undefined;

    for (let pageIndex = 0; pageIndex < pageElements.length; pageIndex += 1) {
      const pageEl = pageElements[pageIndex];
      const content = pageEl.querySelector('.pdf-content');
      const footer = pageEl.querySelector('.pdf-footer');
      if (!content) continue;

      const contentRect = content.getBoundingClientRect();
      const footerTop = footer ? footer.getBoundingClientRect().top : contentRect.bottom;
      const pageZoom = Number.parseFloat(window.getComputedStyle(pageEl).zoom);
      const safetyGap = 40 * (Number.isFinite(pageZoom) && pageZoom > 0 ? pageZoom : 1);
      const effectiveBottom = footerTop - safetyGap;

      const items = Array.from(content.querySelectorAll('[data-pdf-flow-type]'));

      const overflowingItem = items.find((element) => {
        const rect = element.getBoundingClientRect();
        return rect.bottom > effectiveBottom + 0.5;
      });

      if (!overflowingItem) continue;

      let type = overflowingItem.dataset.pdfFlowType;
      const itemIndex = Number(overflowingItem.dataset.pdfFlowIndex);

      if (type === 'lab') {
        const labSection = overflowingItem.closest('.pdf-lab-card');
        if (
          labSection &&
          labSection.getBoundingClientRect().height <= effectiveBottom - contentRect.top + 0.5
        ) {
          type = 'lab-section';
        }
      }

      const nextPages = splitPageAt(pageLayout, pageIndex, type, itemIndex);
      const nextSignature = getLayoutSignature(nextPages);

      if (
        nextSignature === getLayoutSignature(pageLayout) ||
        activeLayout.seenSignatures.has(nextSignature)
      ) {
        continue;
      }

      const nextSeen = new Set(activeLayout.seenSignatures);
      nextSeen.add(nextSignature);

      setLayoutState({
        source: initialPages,
        pages: nextPages,
        seenSignatures: nextSeen,
      });
      return undefined;
    }
    return undefined;
  }, [activeLayout, children, initialPages, measurementVersion, pageLayout]);

  const resolvedPdfUrl = useMemo(() => {
    if (pdfUrl) return pdfUrl;
    const params = new URLSearchParams();
    if (patient?.uhid) params.set('uhid', patient.uhid);
    if (doctor?.appointmentId) params.set('appt', doctor.appointmentId);
    const query = params.toString();
    return query ? `/pdf-template?${query}` : '/pdf-template';
  }, [doctor?.appointmentId, patient?.uhid, pdfUrl]);

  return (
    <div className="prescription-document pdf-viewer-stage" lang={normalizedLanguage}>
      <div className="pdf-pages-wrapper" ref={pagesWrapperRef}>
        {pageLayout.map((page, pageIndex) => {
          const isLastPage = pageIndex === pageLayout.length - 1;
          return (
            <div
              className="pdf-document pdf-back-to-back"
              data-pdf-page={pageIndex + 1}
              key={page.pageId || pageIndex}
            >
              <div className="pdf-top-accent" />

              <PdfHeader
                hospital={hospital}
                documentTitle={page.isFirstPage ? documentTitle : `${documentTitle} (Continued)`}
                subBranch={subBranch}
                doctor={doctor}
                patient={patient}
              />

              <main className="pdf-content">
                {children ? (
                  children
                ) : (
                  <>
                    {page.showClinicalSummary && clinicalNotes && (
                      <section className="pdf-content-section pdf-rx-diagnosis-block">
                        {clinicalNotes.diagnosis && (
                          <p className="pdf-rx-diagnosis-row">
                            <span className="pdf-rx-diag-label">Diagnosis :</span>
                            <strong className="pdf-rx-diag-value">{clinicalNotes.diagnosis}</strong>
                          </p>
                        )}
                        {clinicalNotes.chiefComplaints && (
                          <p className="pdf-rx-co-row">
                            <span className="pdf-rx-co-label">C/o :</span>
                            <strong className="pdf-rx-co-value">
                              {clinicalNotes.chiefComplaints}
                            </strong>
                          </p>
                        )}
                        {clinicalNotes.examination && (
                          <p className="pdf-rx-clinical-row">
                            <span className="pdf-rx-clinical-label">Clinical note :</span>
                            <span
                              className="pdf-rx-clinical-value"
                              dangerouslySetInnerHTML={{ __html: clinicalNotes.examination }}
                            />
                          </p>
                        )}
                      </section>
                    )}

                    <section className="pdf-content-section pdf-rx-sheet-section">
                      <div className="pdf-rx-columns-head">
                        <div className="pdf-rx-col-med">
                          <RxLogoBadge />
                          <span className="pdf-rx-col-title">
                            Medicine
                            {page.rxStartIndex > 0 ? ' (Continued)' : ''}
                          </span>
                        </div>
                        <div className="pdf-rx-col-dosage">Dosage</div>
                        <div className="pdf-rx-col-freq">Freq - Duration</div>
                        <div className="pdf-rx-col-qty">Qty</div>
                      </div>

                      {page.medications.length > 0 && (
                        <div className="pdf-rx-sheet-list">
                          {page.medications.map((med, idx) => {
                            const itemNo = page.rxStartIndex + idx + 1;
                            return (
                              <div
                                className="pdf-rx-entry"
                                data-pdf-flow-type="medication"
                                data-pdf-flow-index={itemNo - 1}
                                key={`${itemNo}-${med.name}`}
                              >
                                <div className="pdf-rx-entry-main">
                                  <div className="pdf-rx-entry-left">
                                    <span className="pdf-rx-index">{itemNo} )</span>
                                    <div className="pdf-rx-med-details">
                                      <div className="pdf-rx-med-title">{med.name}</div>
                                      {med.composition && (
                                        <div className="pdf-rx-comp-line">
                                          <span className="pdf-rx-comp-label">Composition :</span>{' '}
                                          <span className="pdf-rx-comp-text">
                                            {med.composition}
                                          </span>
                                        </div>
                                      )}
                                      {med.timingText && (
                                        <div className="pdf-rx-timing-line">
                                          <span className="pdf-rx-timing-label">
                                            {med.timingLabel} :
                                          </span>
                                          <span className="pdf-rx-timing-text">
                                            {med.timingText}
                                          </span>
                                        </div>
                                      )}
                                    </div>
                                  </div>

                                  <div className="pdf-rx-entry-dosage">{med.dosage}</div>

                                  <div className="pdf-rx-entry-freq">
                                    <div>{med.freqDuration || med.duration}</div>
                                    {med.freqSub && (
                                      <div className="pdf-rx-freq-sub">{med.freqSub}</div>
                                    )}
                                  </div>

                                  <div className="pdf-rx-entry-qty">{med.qty ?? '—'}</div>
                                </div>
                              </div>
                            );
                          })}
                        </div>
                      )}
                    </section>

                    {page.labTests.length > 0 && (
                      <section className="pdf-content-section pdf-lab-card">
                        <div className="pdf-lab-header-row">
                          <h4 className="pdf-block-heading">
                            Recommended Lab Investigations
                            {page.labStartIndex > 0 && ' (Continued)'}
                          </h4>
                          <span className="pdf-page-range-tag">
                            Tests {page.labStartIndex + 1}–
                            {page.labStartIndex + page.labTests.length} of {labTests.length}
                          </span>
                        </div>

                        <div className="pdf-lab-grid">
                          {page.labTests.map((lab, idx) => (
                            <div
                              className="pdf-lab-item"
                              data-pdf-flow-type="lab"
                              data-pdf-flow-index={page.labStartIndex + idx}
                              key={`${page.labStartIndex + idx}-${lab.testName}`}
                            >
                              <div className="pdf-lab-title-row">
                                <strong>
                                  {page.labStartIndex + idx + 1}. {lab.testName}
                                </strong>
                                {lab.urgency && (
                                  <span className="pdf-lab-badge">{lab.urgency}</span>
                                )}
                              </div>
                              {lab.notes && <p className="pdf-lab-note">{lab.notes}</p>}
                            </div>
                          ))}
                        </div>
                      </section>
                    )}
                  </>
                )}
              </main>

              <PdfFooter
                hospital={hospital}
                pageNumber={pageIndex + 1}
                totalPages={pageLayout.length}
                signatory={signatory}
                followUpDate={isLastPage ? (followUpDate || nextVisitDate) : ''}
                nextVisitDate={isLastPage ? nextVisitDate : ''}
                followUpTime={isLastPage ? (followUpTime || nextVisitTime) : ''}
                nextVisitTime={isLastPage ? nextVisitTime : ''}
                followUpLabel={isLastPage ? followUpLabel : ''}
                advice={isLastPage ? advice : []}
                pdfUrl={resolvedPdfUrl}
                language={normalizedLanguage}
              />
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default PdfDocument;
export { buildPages, splitPageAt, normalizeLabTests };

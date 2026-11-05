import { timelineEvent, addNotification, updateDemoState } from './branchDemoStore.js';
import { ownerDemoContext } from '../../../hospital-owner/services/ownerPortalClient.js';
import { addDemoOwnerNotification } from '../../../hospital-owner/services/ownerWorkspaceService.js';

const planDetails = {
  basic: { name: 'Basic Plan', price: '₹4,999 / Month', billingCycle: 'Monthly', visitLimit: '2,000 monthly visits' },
  standard: { name: 'Professional Plan', price: '₹9,999 / Month', billingCycle: 'Monthly', visitLimit: '10,000 monthly visits' },
  professional: { name: 'Professional Plan', price: '₹9,999 / Month', billingCycle: 'Monthly', visitLimit: '10,000 monthly visits' },
  premium: { name: 'Enterprise Plan', price: 'Custom pricing', billingCycle: 'Annual agreement', visitLimit: 'Custom visit allowance' },
  enterprise: { name: 'Enterprise Plan', price: 'Custom pricing', billingCycle: 'Annual agreement', visitLimit: 'Custom visit allowance' },
};

const appendTimeline = (item, type, description, actor = 'SUPER_ADMIN', referenceId = null, metadata = {}) => ({
  ...item,
  timeline: [...item.timeline, timelineEvent(item.id, type, description, actor, referenceId, metadata)],
});

function registerOwnerBranchRequest(record, context) {
  const values = record.values;
  updateDemoState((state) => {
    if (state.requests.some((item) => item.id === record.id)) return state;
    const request = {
      id: record.id, source: 'HOSPITAL_OWNER', organizationId: context.organizationId,
      hospitalId: `HOSP-${context.organizationId}`, hospital: context.organizationName,
      owner: context.organizationName, branch: values.branchName, branchCode: record.id,
      city: values.city, state: values.state, beds: Number(values.expectedDailyPatients || 0),
      email: values.branchEmail, phone: values.contactNumber, address: values.fullAddress, pin: values.pinCode,
      submittedAt: record.updatedAt || new Date().toISOString(), status: 'PENDING_REVIEW', siteVisitRequired: true, siteVisitStatus: 'PENDING',
      preferredPlan: values.preferredPlan, ownerPlanId: values.preferredPlan,
      capacity: Object.fromEntries(Object.entries(values).filter(([key]) => key.startsWith('expected'))),
      facilities: Object.fromEntries(['opd', 'ipd', 'emergency', 'laboratory', 'radiology', 'operationTheatre'].map((key) => [key, values[key]])),
      timeline: [timelineEvent(record.id, 'BRANCH_REQUEST_CREATED', 'Hospital Owner submitted branch request', 'HOSPITAL_OWNER', record.id)],
    };
    return addNotification({ ...state, requests: [...state.requests, request] }, 'New branch request received', `${request.hospital} requested ${request.branch} setup.`, request.id);
  });
}

function registerOnboardingBranchRequests(hospital, branches) {
  updateDemoState((state) => {
    const requests = [...state.requests];
    branches.forEach((branch) => {
      if (requests.some((item) => item.onboardingBranchId === branch.id)) return;
      const id = `BRQ-ONB-${branch.id}`;
      const required = branch.visitRequired === true;
      requests.push({
        id, onboardingBranchId: branch.id, source: 'SUPER_ADMIN_ONBOARDING', organizationId: hospital.organizationId,
        hospitalId: hospital.id, hospital: hospital.hospitalName, owner: hospital.ownerName, branch: branch.name,
        branchCode: branch.code, city: branch.city, state: branch.state, email: branch.email, phone: branch.contact,
        address: branch.address, pin: branch.pin, preferredPlan: branch.plan, ownerPlanId: branch.plan,
        submittedAt: new Date().toISOString(), status: required ? 'VISIT_REQUIRED' : 'WAIVER_PENDING_AUTHORIZATION',
        siteVisitRequired: required, siteVisitStatus: required ? 'PENDING' : 'NOT_REQUIRED',
        siteVisitDecision: required ? null : {
          reason: branch.waiverReason,
          authorizedBy: branch.waiverAuthorized ? 'SUPER_ADMIN' : null,
          authorizedAt: branch.waiverAuthorized ? new Date().toISOString() : null,
        },
        authorization: { status: 'PENDING', planId: branch.plan, authorizedBy: null, authorizedAt: null, reason: '' },
        timeline: [timelineEvent(id, 'BRANCH_REGISTRATION_SUBMITTED', 'SUPER_ADMIN submitted branch registration', 'SUPER_ADMIN', branch.id), timelineEvent(id, required ? 'SITE_VISIT_REQUIRED_SELECTED' : 'SITE_VISIT_WAIVER_RECORDED', required ? 'Site visit required selected' : 'Site visit waiver decision recorded', 'SUPER_ADMIN', branch.id)],
      });
    });
    return { ...state, requests };
  });
}

function authorizeOnboardingPlan(requestId, reason) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    const visit = state.visits.find((item) => item.requestId === requestId);
    if (!request || request.source !== 'SUPER_ADMIN_ONBOARDING' || request.authorization?.status === 'AUTHORIZED' || (request.siteVisitRequired && (!visit || visit.status !== 'COMPLETED' || !visit.inspectionReport || request.inspectionReport?.status !== 'SUBMITTED')) || (!request.siteVisitRequired && !request.siteVisitDecision?.reason?.trim())) return state;
    const at = new Date().toISOString();
    return { ...state, requests: state.requests.map((item) => item.id === requestId ? { ...appendTimeline(appendTimeline(item, 'SUBSCRIPTION_PLAN_AUTHORIZED', 'SUPER_ADMIN authorized provisional branch plan', 'SUPER_ADMIN', item.preferredPlan, { reason }), 'BRANCH_READY_FOR_OWNER_INVITATION', 'Branch ready for Owner invitation', 'SYSTEM', item.id), status: 'READY_FOR_OWNER_INVITATION', siteVisitDecision: !item.siteVisitRequired ? { ...item.siteVisitDecision, authorizedBy: 'SUPER_ADMIN (Demo)', authorizedAt: at } : item.siteVisitDecision, authorization: { status: 'AUTHORIZED', planId: item.preferredPlan, authorizedBy: 'SUPER_ADMIN (Demo)', authorizedAt: at, reason: reason.trim() } } : item) };
  });
}

function updateRequest(requestId, patch, event) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    if (!request) return state;
    let next = {
      ...state,
      requests: state.requests.map((item) =>
        item.id === requestId
          ? {
              ...item,
              ...patch,
              timeline: [...item.timeline, { at: new Date().toISOString(), label: event }],
            }
          : item
      ),
    };
    return addNotification(next, 'Branch workflow updated', event, requestId);
  });
}

function saveReview(requestId, review) {
  updateRequest(
    requestId,
    {
      status: review.siteVisitRequired ? 'VISIT_REQUIRED' : 'REVIEWED',
      siteVisitRequired: review.siteVisitRequired,
      siteVisitStatus: review.siteVisitRequired ? 'PENDING' : 'NOT_REQUIRED',
    },
    'SUPER_ADMIN completed the eligibility review'
  );
}

function scheduleVisit(requestId, details) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    if (!request) return state;
    const exists = state.visits.some(
      (item) => item.requestId === requestId && item.status === 'SCHEDULED'
    );
    if (exists) return state;
    let next = {
      ...state,
      requests: state.requests.map((item) =>
        item.id === requestId
          ? {
              ...item,
              status: 'VISIT_SCHEDULED',
              siteVisitStatus: 'SCHEDULED',
              timeline: [
                ...item.timeline,
                { at: new Date().toISOString(), label: 'Site visit scheduled' },
              ],
            }
          : item
      ),
      visits: [
        ...state.visits,
        {
          id: `SV-${Date.now()}`,
          requestId,
          hospital: request.hospital,
          branch: request.branch,
          inspector: details.inspector,
          scheduledAt: `${details.date}T${details.time}:00.000Z`,
          status: 'SCHEDULED',
          result: 'PENDING',
        },
      ],
    };
    return addNotification(
      next,
      'Site visit scheduled',
      `${request.branch} visit has been scheduled.`,
      requestId
    );
  });
}

function markVisitNotRequired(requestId, details) {
  updateRequest(
    requestId,
    {
      status: 'REVIEWED',
      siteVisitRequired: false,
      siteVisitStatus: 'NOT_REQUIRED',
      siteVisitDecision: details,
    },
    `Site visit marked not required: ${details.reason}`
  );
}

function submitInspection(visitId, result) {
  updateDemoState((state) => {
    const visit = state.visits.find((item) => item.id === visitId);
    if (!visit || visit.status === 'COMPLETED') return state;
    let next = {
      ...state,
      visits: state.visits.map((item) =>
        item.id === visitId ? { ...item, status: 'COMPLETED', result } : item
      ),
      requests: state.requests.map((item) =>
        item.id === visit.requestId
          ? {
              ...item,
              status: result === 'ELIGIBLE' ? 'ELIGIBLE_FOR_PLAN' : 'INSPECTION_BLOCKED',
              siteVisitStatus: 'COMPLETED',
              timeline: [
                ...item.timeline,
                { at: new Date().toISOString(), label: `Inspection submitted: ${result}` },
              ],
            }
          : item
      ),
    };
    return addNotification(
      next,
      'Inspection completed',
      `${visit.branch} inspection result: ${result}.`,
      visit.requestId
    );
  });
}

function submitInspectionWithFindings(visitId, result, findings) {
  updateDemoState((state) => {
    const visit = state.visits.find((item) => item.id === visitId);
    if (!visit || visit.status === 'COMPLETED') return state;
    const inspectedAt = new Date().toISOString();
    const inspectionReport = { ...findings, result, inspector: visit.inspector, inspectedAt };
    const next = {
      ...state,
      visits: state.visits.map((item) => item.id === visitId ? { ...item, status: 'COMPLETED', result, inspectionReport } : item),
      requests: state.requests.map((item) => item.id === visit.requestId ? { ...appendTimeline(item, 'INSPECTOR_SUBMITTED_INSPECTION', `Inspection submitted: ${result}`, 'INSPECTOR', visitId), status: result === 'ELIGIBLE' ? 'ELIGIBLE_FOR_PLAN' : 'INSPECTION_BLOCKED', siteVisitStatus: 'COMPLETED' } : item),
    };
    return addNotification(next, 'Inspection completed', `${visit.branch} inspection result: ${result}.`, visit.requestId);
  });
}

function submitInspectionReport(requestId, details) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    const visit = state.visits.find((item) => item.requestId === requestId && item.status === 'COMPLETED');
    if (!request || !visit || visit.status !== 'COMPLETED' || !visit.inspectionReport || request.inspectionReport?.status || request.status === 'NOT_INTERESTED' || !details?.recommendationReason?.trim() || !(details.recommendedPlanId || details.ownerPlanId)) return state;
    const version = (request.inspectionReport?.recommendations?.length || 0) + 1;
    const inspectionReport = {
      status: 'SUBMITTED',
      submittedAt: new Date().toISOString(),
      ownerPlanId: details.ownerPlanId,
      recommendedPlanId: details.recommendedPlanId || null,
      recommendationReason: details.recommendationReason || '',
      checklist: details.checklist || visit.inspectionReport?.checklist || [],
      note: details.note || '',
      visitId: visit.id,
      recommendations: [{ version, planId: details.recommendedPlanId || details.ownerPlanId, reason: details.recommendationReason || '', submittedAt: new Date().toISOString(), previousVersion: version - 1 || null }],
    };
    const next = {
      ...state,
      requests: state.requests.map((item) =>
        item.id === requestId
          ? {
              ...appendTimeline(item, 'INSPECTION_REPORT_SUBMITTED', 'Inspection report submitted for SUPER_ADMIN review', 'INSPECTOR', `recommendation-${requestId}-${version}`),
              status: 'INSPECTION_REVIEW_READY',
              siteVisitStatus: 'REPORT_PENDING_REVIEW',
              inspectionReport,
            }
          : item
      ),
    };
    return addNotification(next, 'Inspection Report Awaiting Review', `${request.hospital} — ${request.branch}: inspection report requires SUPER_ADMIN review before the owner recommendation is published.`, requestId);
  });
}


// Explicit SUPER_ADMIN review gate: inspector submission never publishes a final recommendation.
function publishReviewedInspectionRecommendation(requestId, reviewReason) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    const report = request?.inspectionReport;
    if (!request || request.status !== 'INSPECTION_REVIEW_READY' || report?.status !== 'SUBMITTED' || !reviewReason?.trim()) return state;
    const visit = state.visits.find((item) => item.id === report.visitId && item.requestId === requestId);
    if (!visit || visit.status !== 'COMPLETED' || !visit.inspectionReport) return state;
    const version = report.recommendations?.at(-1)?.version || 1;
    const at = new Date().toISOString();
    const next = {
      ...state,
      requests: state.requests.map((item) => item.id === requestId ? {
        ...appendTimeline(item, 'SUPER_ADMIN_REVIEW_APPROVED', 'SUPER_ADMIN reviewed inspection and approved publishing the recommendation', 'SUPER_ADMIN', `recommendation-${requestId}-${version}`, { reason: reviewReason.trim() }),
        status: 'AWAITING_OWNER_CONFIRMATION',
        siteVisitStatus: 'INSPECTION_APPROVED',
        inspectionReport: { ...report, review: { status: 'APPROVED', reason: reviewReason.trim(), reviewedAt: at, reviewedBy: 'SUPER_ADMIN (Demo)' } },
      } : item),
    };
    const plan = planDetails[report.recommendedPlanId || report.ownerPlanId] || planDetails.professional;
    addDemoOwnerNotification(
      { ...ownerDemoContext, organizationId: request.organizationId || ownerDemoContext.organizationId },
      { title: 'Inspection Report Reviewed — Owner Confirmation Required', body: `The inspection report for ${request.branch} was reviewed by SUPER_ADMIN. Recommended plan: ${plan.name}. Please confirm or decline.`, metadata: { type: 'PLAN_RECOMMENDATION', requestId, recommendationId: `recommendation-${requestId}-${version}`, recommendationVersion: version, hospital: request.hospital, branch: request.branch, requestSource: request.source || 'HOSPITAL_OWNER', recommendedPlan: plan.name, planPrice: plan.price, billingCycle: plan.billingCycle, visitLimit: plan.visitLimit, recommendedBy: 'SUPER_ADMIN', organizationId: request.organizationId || request.hospitalId } }
    );
    return next;
  });
}

function markInspectionReportNotInterested(requestId, reason) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    if (!request || request.inspectionReport?.status || !reason?.trim()) return state;
    const at = new Date().toISOString();
    return {
      ...state,
      requests: state.requests.map((item) =>
        item.id === requestId
          ? {
              ...item,
              status: 'NOT_INTERESTED',
              inspectionReport: { status: 'NOT_INTERESTED', reason, submittedAt: at },
              timeline: [...item.timeline, { at, label: 'Inspection report marked not interested' }],
            }
          : item
      ),
    };
  });
}

function requestPlanChange(requestId, change) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    if (!request || request.status !== 'AWAITING_OWNER_CONFIRMATION') return state;
    const at = new Date().toISOString();
    const planChange = { ...change, requestedAt: at, status: 'CHANGE_REQUESTED' };
    const next = {
      ...state,
      requests: state.requests.map((item) =>
        item.id === requestId
          ? {
              ...item,
              status: 'CHANGE_REQUESTED',
              inspectionReport: { ...item.inspectionReport, planChange },
              ...appendTimeline(item, 'OWNER_REQUESTED_PLAN_CHANGE', 'Owner requested a subscription plan change', 'HOSPITAL_OWNER', change.recommendationId || null),
            }
          : item
      ),
    };
    return addNotification(
      next,
      'Subscription Plan Change Requested',
      `${request.hospital} — ${request.branch}: the Hospital Owner requested changes to the recommended subscription plan.`,
      requestId
    );
  });
}

function submitRevisedRecommendation(requestId, details) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    if (!request || request.status !== 'CHANGE_REQUESTED') return state;
    const report = request.inspectionReport;
    const version = (report.recommendations?.length || 0) + 1;
    const recommendation = { version, planId: details.planId, reason: details.reason.trim(), submittedAt: new Date().toISOString(), previousVersion: version - 1 };
    const nextReport = { ...report, recommendedPlanId: details.planId, recommendationReason: recommendation.reason, recommendations: [...(report.recommendations || []), recommendation], planChange: { ...report.planChange, status: 'REVIEWED' } };
    const plan = planDetails[details.planId] || planDetails.professional;
    const ownerCreated = request.source === 'HOSPITAL_OWNER';
    const next = {
      ...state,
      requests: state.requests.map((item) => item.id === requestId ? { ...appendTimeline(item, 'SUPER_ADMIN_SUBMITTED_REVISED_RECOMMENDATION', 'SUPER_ADMIN submitted revised recommendation', 'SUPER_ADMIN', `recommendation-${requestId}-${version}`), status: 'AWAITING_OWNER_CONFIRMATION', inspectionReport: nextReport } : item),
    };
    addDemoOwnerNotification(
      { ...ownerDemoContext, organizationId: request.organizationId || ownerDemoContext.organizationId },
      { title: 'Revised Subscription Recommendation', body: ownerCreated ? `Your branch request for ${request.branch} has been reviewed. We have recommended the ${plan.name}. Please review and confirm your decision.` : `We have prepared a branch registration proposal for ${request.branch} and recommended the ${plan.name}. Please review the details and confirm your decision.`, metadata: { type: 'PLAN_RECOMMENDATION', requestId, recommendationId: `recommendation-${requestId}-${version}`, recommendationVersion: version, hospital: request.hospital, branch: request.branch, requestSource: request.source || 'HOSPITAL_OWNER', recommendedPlan: plan.name, planPrice: plan.price, billingCycle: plan.billingCycle, visitLimit: plan.visitLimit, recommendedBy: 'SUPER_ADMIN', organizationId: request.organizationId || request.hospitalId } }
    );
    return next;
  });
}

function respondOwnerRecommendation(requestId, response) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    if (!request || request.status !== 'AWAITING_OWNER_CONFIRMATION' || request.inspectionReport?.review?.status !== 'APPROVED' || !['ACCEPTED', 'DECLINED'].includes(response)) return state;
    const at = new Date().toISOString();
    const accepted = response === 'ACCEPTED';
    const next = {
      ...state,
      requests: state.requests.map((item) =>
        item.id === requestId
          ? {
              ...item,
              status: accepted ? 'OWNER_ACCEPTED' : 'DECLINED',
              inspectionReport: { ...item.inspectionReport, ownerConfirmation: { response, at } },
              timeline: [...item.timeline, { at, label: `Owner ${accepted ? 'accepted' : 'declined'} recommendation` }],
            }
          : item
      ),
    };
    return addNotification(
      next,
      `Owner ${accepted ? 'accepted' : 'declined'} recommendation`,
      `${request.hospital} — ${request.branch}: owner response received. Subscription activation remains blocked pending Super Admin authorization.`,
      requestId
    );
  });
}

function sendRecommendation(requestId, plan, duration) {
  updateDemoState((state) => {
    const request = state.requests.find((item) => item.id === requestId);
    const existing = state.recommendations.find((item) => item.requestId === requestId);
    if (!request || existing?.status === 'SENT') return state;
    const next = {
      ...state,
      recommendations: existing
        ? state.recommendations.map((item) =>
            item.id === existing.id ? { ...item, plan, duration, status: 'SENT' } : item
          )
        : [
            ...state.recommendations,
            {
              id: `REC-${Date.now()}`,
              requestId,
              hospital: request.hospital,
              branch: request.branch,
              plan,
              duration,
              status: 'SENT',
            },
          ],
    };
    return addNotification(
      next,
      'Plan recommendation sent',
      `${plan} plan was sent to the owner.`,
      requestId
    );
  });
}

function respondRecommendation(recommendationId, response) {
  updateDemoState((state) => {
    const recommendation = state.recommendations.find((item) => item.id === recommendationId);
    if (!recommendation || recommendation.status !== 'SENT') return state;
    const accepted = response === 'ACCEPTED';
    let next = {
      ...state,
      recommendations: state.recommendations.map((item) =>
        item.id === recommendationId ? { ...item, status: response } : item
      ),
      requests: state.requests.map((item) =>
        item.id === recommendation.requestId
          ? { ...item, status: accepted ? 'OWNER_ACCEPTED' : 'OWNER_DECLINED' }
          : item
      ),
      approved: accepted
        ? [
            ...state.approved,
            {
              id: `APR-${Date.now()}`,
              requestId: recommendation.requestId,
              hospital: recommendation.hospital,
              branch: recommendation.branch,
              plan: recommendation.plan,
              inspection: 'ELIGIBLE',
              ownerAcceptance: 'ACCEPTED',
              authorization: 'PENDING',
              payment: 'PENDING',
              invitation: 'PENDING',
              subscription: 'PENDING_CONFIRMATION',
            },
          ]
        : state.approved,
    };
    return addNotification(
      next,
      `Owner ${accepted ? 'accepted' : 'declined'} recommendation`,
      `${recommendation.branch} owner response received.`,
      recommendation.requestId
    );
  });
}

function advanceApproved(approvedId, action) {
  updateDemoState((state) => {
    const record = state.approved.find((item) => item.id === approvedId);
    if (!record) return state;
    const patch =
      action === 'AUTHORIZE' &&
      record.ownerAcceptance === 'ACCEPTED' &&
      record.inspection !== 'BLOCKED'
        ? { authorization: 'AUTHORIZED' }
        : action === 'PAYMENT' && record.authorization === 'AUTHORIZED'
          ? { payment: 'VERIFIED', invitation: 'READY', subscription: 'ACTIVE_PENDING_START' }
          : action === 'INVITE' && record.payment === 'VERIFIED'
            ? { invitation: 'SENT' }
            : action === 'LOGIN' && record.invitation === 'SENT'
              ? { subscription: 'ACTIVE' }
              : null;
    if (!patch) return state;
    let next = {
      ...state,
      approved: state.approved.map((item) =>
        item.id === approvedId ? { ...item, ...patch } : item
      ),
    };
    return addNotification(
      next,
      'Branch setup progressed',
      `${record.branch}: ${action} completed in demo mode.`,
      record.requestId
    );
  });
}

export {
  saveReview,
  scheduleVisit,
  advanceApproved,
  submitInspection,
  requestPlanChange,
  sendRecommendation,
  markVisitNotRequired,
  respondRecommendation,
  submitInspectionReport,
  authorizeOnboardingPlan,
  respondOwnerRecommendation,
  registerOwnerBranchRequest,
  submitRevisedRecommendation,
  submitInspectionWithFindings,
  registerOnboardingBranchRequests,
  markInspectionReportNotInterested,
  publishReviewedInspectionRecommendation,
};

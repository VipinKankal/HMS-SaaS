import './CreateNewBranchPage.css';

import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Toaster } from 'react-hot-toast';
import { FormProvider } from 'react-hook-form';
import { Save, ArrowLeft, ArrowRight, CheckCircle2 } from 'lucide-react';

import {
  Box,
  Card,
  Chip,
  Step,
  Alert,
  Stack,
  Button,
  Dialog,
  Stepper,
  StepButton,
  Typography,
  Breadcrumbs,
  DialogTitle,
  DialogActions,
  DialogContent,
  LinearProgress,
} from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { useBranchDemoState } from 'src/roles/super-admin/demo/branch-workflow/branchDemoStore';

import { useBranchRequest } from '../../hooks/useBranchRequest';
import {
  BranchRequestStatus,
  BranchRequestConfirmation,
} from '../../components/branch-request/BranchRequestDialogs';
import {
  SubscriptionPlanSection,
  CapacityFacilitySections,
  BranchInformationSections,
} from '../../components/branch-request/BranchRequestSections';

const steps = [
  'Branch Information & Address',
  'Capacity & Clinical Facilities',
  'Subscription Plan',
];
export function CreateNewBranchPage() {
  const request = useBranchRequest();
  const {
    form,
    record,
    step,
    setStep,
    completed,
    error,
    busy,
    blocker,
    save,
    next,
    review,
    submit,
    reset,
    context,
  } = request;
  const [confirm, setConfirm] = useState(false);
  const [status, setStatus] = useState(false);
  const [resetOpen, setResetOpen] = useState(false);
  const workflow = useBranchDemoState().requests.find((item) => item.id === record?.id);
  if (!record)
    return (
      <DashboardContent>
        <Typography variant="h4" sx={{ mb: 2 }}>
          Create New Branch
        </Typography>
        <Alert severity="error">{error}</Alert>
        <Typography sx={{ mt: 2 }}>
          Saved records have not been changed. Restore a valid backup or use another browser profile
          for a fresh demo.
        </Typography>
      </DashboardContent>
    );
  const submitted = record.status === 'Submitted';
  const handleSubmit = async (event) => {
    event.preventDefault();
    if (await review()) setConfirm(true);
  };
  return (
    <DashboardContent>
      <Toaster position="top-right" toastOptions={{ style: { fontFamily: 'inherit' } }} />
      <Breadcrumbs aria-label="breadcrumb" sx={{ mb: 2 }}>
        <Typography component={Link} to="/hospital-owner" color="text.secondary" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">Create New Branch</Typography>
      </Breadcrumbs>
      <Box className="branch-request-header">
        <Box>
          <Stack direction="row" alignItems="center" gap={2} flexWrap="wrap">
            <Typography variant="h4">Create New Branch</Typography>
            <Chip size="small" label={record.status} color={submitted ? 'info' : 'default'} />
          </Stack>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Submit a new branch request for review and approval
          </Typography>
        </Box>
        {!submitted && (
          <Button variant="outlined" startIcon={<Save size={18} />} onClick={save}>
            Save Draft
          </Button>
        )}
      </Box>
      <Alert severity="info" sx={{ mb: 3 }}>
        Demo Mode - Hospital Owner workspace for {context.organizationName}. Drafts and requests are
        stored only on this device. Production authentication is not connected.
      </Alert>
      {error && (
        <Alert severity="error" sx={{ mb: 3 }}>
          {error}
        </Alert>
      )}
      <Card className="branch-request-progress">
        <Stack direction="row" justifyContent="space-between" alignItems="center" gap={2}>
          <Typography variant="subtitle2">
            {submitted ? 'Request submitted locally' : `Step ${step + 1} of 3`}
          </Typography>
          <Typography variant="caption" color="text.secondary">
            {record.updatedAt
              ? `Last saved ${new Date(record.updatedAt).toLocaleString('en-IN')}`
              : 'Draft not saved yet'}
          </Typography>
        </Stack>
        <LinearProgress
          aria-label="Wizard progress"
          variant="determinate"
          value={submitted ? 100 : ((step + 1) / 3) * 100}
          sx={{ my: 2 }}
        />
        <Stepper activeStep={submitted ? 3 : step} alternativeLabel>
          {steps.map((label, index) => (
            <Step key={label} completed={submitted || index < completed}>
              <StepButton disabled={submitted || index > completed} onClick={() => setStep(index)}>
                <Typography variant="body2">{label}</Typography>
              </StepButton>
            </Step>
          ))}
        </Stepper>
      </Card>
      {submitted ? (
        <Card className="branch-request-success">
          <CheckCircle2 size={48} />
          <Typography variant="h5">Demo request submitted successfully</Typography>
          <Typography color="text.secondary">
            Your request is saved locally. No request was sent to SUPER_ADMIN and no subscription
            has been activated.
          </Typography>
          <Typography variant="subtitle2" sx={{ overflowWrap: 'anywhere' }}>
            {record.id}
          </Typography>
          <Stack direction="row" gap={2} flexWrap="wrap">
            <Button variant="contained" onClick={() => setStatus(true)}>
              View Request Status
            </Button>
            <Button onClick={() => setResetOpen(true)}>Create Another Request</Button>
          </Stack>
        </Card>
      ) : (
        <FormProvider {...form}>
          <Box component="form" noValidate onSubmit={handleSubmit} className="branch-request-form">
            {step === 0 && <BranchInformationSections />}
            {step === 1 && <CapacityFacilitySections />}
            {step === 2 && <SubscriptionPlanSection />}
            {step === 2 && (
              <Alert severity="warning">
                Plan choice is a preference for review. Payment verification alone never starts a
                subscription; activation follows eligible Hospital Admin first successful login.
              </Alert>
            )}
            <Box className="branch-request-footer">
              <Box>
                <Button color="inherit" onClick={() => setResetOpen(true)}>
                  Reset Draft
                </Button>
              </Box>
              <Stack direction="row" gap={1} flexWrap="wrap">
                {step > 0 && (
                  <Button startIcon={<ArrowLeft size={16} />} onClick={() => setStep(step - 1)}>
                    Previous
                  </Button>
                )}
                <Button variant="outlined" startIcon={<Save size={16} />} onClick={save}>
                  Save Draft
                </Button>
                {step < 2 ? (
                  <Button
                    key="next"
                    type="button"
                    variant="contained"
                    endIcon={<ArrowRight size={16} />}
                    onClick={next}
                  >
                    Next
                  </Button>
                ) : (
                  <Button key="submit" variant="contained" type="submit" disabled={busy}>
                    Submit Request
                  </Button>
                )}
              </Stack>
            </Box>
          </Box>
        </FormProvider>
      )}
      <BranchRequestConfirmation
        open={confirm}
        values={form.getValues()}
        busy={busy}
        onClose={() => setConfirm(false)}
        onConfirm={async () => {
          if (await submit()) setConfirm(false);
        }}
      />
      <BranchRequestStatus open={status} record={record} workflow={workflow} onClose={() => setStatus(false)} />
      <Dialog
        open={resetOpen}
        onClose={() => setResetOpen(false)}
        aria-labelledby="branch-reset-title"
      >
        <DialogTitle id="branch-reset-title">
          {submitted ? 'Start another branch request?' : 'Reset this draft?'}
        </DialogTitle>
        <DialogContent>
          {submitted
            ? 'A new empty draft will be created. Previously submitted demo requests will be preserved.'
            : 'The current draft values will be cleared. This action cannot be undone.'}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setResetOpen(false)}>Cancel</Button>
          <Button
            color="error"
            onClick={() => {
              reset();
              setResetOpen(false);
            }}
          >
            {submitted ? 'Start New Draft' : 'Reset Draft'}
          </Button>
        </DialogActions>
      </Dialog>
      <Dialog
        open={blocker.state === 'blocked'}
        onClose={() => blocker.reset?.()}
        aria-labelledby="branch-leave-title"
      >
        <DialogTitle id="branch-leave-title">Unsaved branch request</DialogTitle>
        <DialogContent>
          Save your draft before leaving, or choose to discard unsaved changes.
        </DialogContent>
        <DialogActions>
          <Button onClick={() => blocker.reset?.()}>Keep Editing</Button>
          <Button color="error" onClick={() => blocker.proceed?.()}>
            Leave Without Saving
          </Button>
          <Button
            variant="contained"
            onClick={() => {
              if (save()) blocker.proceed?.();
            }}
          >
            Save & Leave
          </Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}

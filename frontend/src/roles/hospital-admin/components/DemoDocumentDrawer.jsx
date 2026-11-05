import { useState, useEffect } from 'react';

import { Box, Alert, Drawer, Button, Typography, CircularProgress } from '@mui/material';

import { useAdmin } from './AdminContext';
import { read } from '../services/adminService';
import { requestError } from '../services/demoResponse';

export function documentBlob(grant) {
  if (!grant?.contentBase64) throw new Error('This demo document has no local file content.');
  const binary = atob(grant.contentBase64);
  return new Blob([Uint8Array.from(binary, (char) => char.charCodeAt(0))], {
    type: grant.mimeType || 'application/octet-stream',
  });
}
export function DemoDocumentDrawer({ document, onClose }) {
  const { api } = useAdmin();
  const [state, setState] = useState({});
  useEffect(() => {
    let active = true;
    let url;
    if (!document?.documentId) {
      setState({});
      return undefined;
    }
    setState({ loading: true });
    read(api, `/api/v1/documents/${document.documentId}/download`)
      .then((grant) => {
        if (active) {
          url = URL.createObjectURL(documentBlob(grant));
          setState({ url, type: grant.mimeType });
        }
      })
      .catch((error) => {
        if (active) setState({ error: requestError(error) });
      });
    return () => {
      active = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [document?.documentId, api]);
  return (
    <Drawer
      anchor="right"
      open={!!document}
      onClose={onClose}
      slotProps={{ paper: { sx: { width: { xs: '100%', sm: 760 }, p: 3 } } }}
    >
      <Box display="flex" alignItems="center" justifyContent="space-between">
        <Typography variant="h6">Demo Document Preview</Typography>
        <Button onClick={onClose}>Close</Button>
      </Box>
      <Typography sx={{ my: 2 }}>{document?.title}</Typography>
      <Alert severity="info" sx={{ mb: 2 }}>
        Local demo file only. This is not a verified professional credential.
      </Alert>
      {state.loading ? (
        <CircularProgress />
      ) : state.error ? (
        <Alert severity="error">{state.error}</Alert>
      ) : state.url ? (
        state.type?.startsWith('image/') ? (
          <Box
            component="img"
            src={state.url}
            alt={document?.title}
            sx={{ maxWidth: '100%', objectFit: 'contain' }}
          />
        ) : (
          <Box
            component="iframe"
            title="Demo document content"
            src={state.url}
            sx={{ width: '100%', height: '70vh', border: 0 }}
          />
        )
      ) : null}
    </Drawer>
  );
}

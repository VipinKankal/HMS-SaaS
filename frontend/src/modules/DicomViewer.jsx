import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { radiologyService } from '../services/radiology';
import { Button } from '../components/Button';
import { useToast } from '../hooks/useToast';

export default function DicomViewer() {
  const { orderId } = useParams();
  const [viewerUrl, setViewerUrl] = useState(null);
  const [loading, setLoading] = useState(false);
  const { showToast } = useToast();

  const launchViewer = async () => {
    setLoading(true);
    try {
      const result = await radiologyService.launchDicomViewer(orderId);
      // Viewer URL comes from backend authorization
      setViewerUrl(result?.viewerUrl || null);
      if (!result?.viewerUrl) {
        showToast({ title: 'Viewer Unavailable', description: 'DICOM viewer integration not configured', type: 'destructive' });
      }
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">DICOM Viewer</h1>
        <Button variant="secondary" onClick={() => window.history.back()}>
          Back
        </Button>
      </div>

      <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200 min-h-[600px]">
        {loading ? (
          <div className="flex items-center justify-center h-full">
            <p className="text-slate-500">Launching DICOM viewer...</p>
          </div>
        ) : viewerUrl ? (
          <iframe
            className="w-full h-full"
            src={viewerUrl}
            title="DICOM Viewer"
          />
        ) : (
          <div className="flex flex-col items-center justify-center h-full text-slate-500">
            <div className="w-16 h-16 rounded-full bg-slate-100 flex items-center justify-center mb-4">
              <svg className="w-8 h-8 text-slate-400" fill="currentColor" viewBox="0 0 24 24">
                <path d="M3 5a2 2 0 012-2h3a2 2 0 012 2v3a2 2 0 01-2 2H5a2 2 0 01-2-2V5zM3 10a2 2 0 012-2h3a2 2 0 012 2v3a2 2 0 01-2 2H5a2 2 0 01-2-2v-3zM3 15a2 2 0 012-2h3a2 2 0 012 2v3a2 2 0 01-2 2H5a2 2 0 01-2-2v-3zM7 2h14a2 2 0 012 2v14a2 2 0 01-2 2H7a2 2 0 01-2-2V4a2 2 0 012-2zm0 2h14v14H7V4z" />
              </svg>
            </div>
            <p>DICOM Viewer</p>
            <p className="text-xs text-slate-400 mt-2">Authorized viewer access will open here</p>
          </div>
        )}
        {!loading && !viewerUrl && (
          <div className="flex flex-col items-center justify-center h-full text-slate-500">
            <Button onClick={launchViewer} variant="primary" disabled={loading}>
              {loading ? 'Launching...' : 'Open DICOM Viewer'}
            </Button>
            <p className="text-xs text-slate-400 mt-4">
              Viewer access requires PACS authorization from the backend.
            </p>
          </div>
        )}
      </div>
    </div>
  );
}
import { useState, useEffect } from 'react';
import { useSession } from './useSession';

export function useFeatureFlags() {
  const { features, organization } = useSession();

  const [featureFlags, setFeatureFlags] = useState(() => ({
    opd: false,
    ipd: false,
    laboratory: false,
    radiology: false,
    dicom: false,
    patientPortal: false,
    reports: false,
    saasBilling: false,
  }));

  useEffect(() => {
    if (features && features.length > 0) {
      const flags = {
        opd: features.includes('OPD'),
        ipd: features.includes('IPD'),
        laboratory: features.includes('LABORATORY'),
        radiology: features.includes('RADIOLOGY'),
        dicom: features.includes('DICOM'),
        patientPortal: features.includes('PATIENT_PORTAL'),
        reports: features.includes('REPORTS'),
        saasBilling: features.includes('SAAS_BILLING'),
      };
      setFeatureFlags(flags);
    }
  }, [features]);

  return featureFlags;
}
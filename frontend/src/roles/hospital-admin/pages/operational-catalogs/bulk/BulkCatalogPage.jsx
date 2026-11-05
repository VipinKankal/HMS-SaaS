import './BulkCatalogPage.css';

import { useLocation } from 'react-router-dom';

import { BulkImport } from '../../../components/BulkImport';

export default function BulkCatalogPage() {
  const path = useLocation().pathname;
  const parts = path.split('/');
  const kind = parts[parts.length - 2];
  return <BulkImport kind={kind} />;
}

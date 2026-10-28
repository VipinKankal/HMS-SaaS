import { Outlet } from 'react-router-dom';
import { PricingProvider } from './features/radiology/context';
import './styles/app.css';

export default function RadiologyPricingPage() {
  return <PricingProvider><Outlet /></PricingProvider>;
}

import { Outlet } from 'react-router-dom';
import { PricingProvider } from './context/PricingContext';
import './styles/main.css';

export default function IpdPricingPage() {
  return <PricingProvider><div className="ipd-pricing"><Outlet /></div></PricingProvider>;
}

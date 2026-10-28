import { Outlet } from 'react-router-dom';
import { PricingProvider } from './context/PricingContext';
import './styles/app.css';
export default function LaboratoryPricingPage() { return <PricingProvider><Outlet /></PricingProvider>; }

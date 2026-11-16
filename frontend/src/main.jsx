import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { Outlet, RouterProvider, createBrowserRouter } from 'react-router-dom';

import App from './app';
import { routesSection } from './routes/sections';
import { ErrorBoundary } from './routes/components';
import { HostnameAwareApp } from './routes/HostnameAwareApp';

const router = createBrowserRouter([
  {
    Component: () => <HostnameAwareApp><App><Outlet /></App></HostnameAwareApp>,
    errorElement: <ErrorBoundary />,
    children: routesSection,
  },
]);
const root = createRoot(document.getElementById('root'));
root.render(
  <StrictMode>
    <RouterProvider router={router} />
  </StrictMode>
);

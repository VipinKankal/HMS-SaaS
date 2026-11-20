import { Suspense, StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { Outlet, RouterProvider, createBrowserRouter } from 'react-router-dom';

import App from './app';
import { ErrorBoundary } from './routes/components';
import { HostnameAwareApp } from './routes/HostnameAwareApp';
import { routesSection, renderFallback } from './routes/sections';

const router = createBrowserRouter([
  {
    Component: () => (
      <HostnameAwareApp>
        <App>
          <Suspense fallback={renderFallback()}>
            <Outlet />
          </Suspense>
        </App>
      </HostnameAwareApp>
    ),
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

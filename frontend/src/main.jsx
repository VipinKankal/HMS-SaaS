import React from 'react';
import ReactDOM from 'react-dom/client';
import { QueryClientProvider } from '@tanstack/react-query';
import { Toaster } from 'react-hot-toast';
import RouterComponent from './app/router';
import { queryClient } from './shared/utils/queryClient';
import './styles/index.css';

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <QueryClientProvider client={queryClient}>
      <RouterComponent />
      <Toaster position="top-right" />
    </QueryClientProvider>
  </React.StrictMode>,
);

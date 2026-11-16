import { useState } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

export function OwnerModuleQueryProvider({ children }) {
  const [client] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: { retry: false, staleTime: 30000, refetchOnWindowFocus: false },
          mutations: { retry: false },
        },
      })
  );
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

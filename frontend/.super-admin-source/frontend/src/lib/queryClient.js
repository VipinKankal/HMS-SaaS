import { QueryClient } from '@tanstack/react-query';
import { ApiError } from './apiError';

function shouldRetry(failureCount, error) {
  if (error instanceof ApiError && [400, 401, 403, 404, 409, 422].includes(error.status)) {
    return false;
  }
  return failureCount < 1;
}

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      gcTime: 5 * 60_000,
      retry: shouldRetry,
      refetchOnWindowFocus: false,
    },
    mutations: {
      retry: false,
    },
  },
});

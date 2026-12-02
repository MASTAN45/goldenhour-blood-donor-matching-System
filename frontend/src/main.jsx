import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import './index.css';
import App from './App.jsx';

/**
 * Single shared QueryClient for the entire app.
 *
 * Defaults:
 *   - retry: 1 (one retry, not three)
 *   - no retry on 401, 403, 404 (server-authoritative errors)
 *   - staleTime: 30s (avoid re-fetching on every mount)
 *   - refetchOnWindowFocus: false (medical data shouldn't silently shift)
 */
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (failureCount, error) => {
        // Never retry auth/permission/not-found errors
        if ([401, 403, 404].includes(error?.status)) return false;
        return failureCount < 1;
      },
      staleTime: 30_000,
      refetchOnWindowFocus: false,
    },
    mutations: {
      retry: false,
    },
  },
});

// Expose for logout cache-clear (A3)
export { queryClient };

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>
  </StrictMode>
);

/**
 * Shared test helper — mounts components with the exact same providers as main.jsx.
 * Any provider added to main.jsx or App.jsx must be reflected here.
 */
import { render } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { ToastProvider } from '../components/Toast';

export function createTestQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: false, staleTime: 0 },
      mutations: { retry: false },
    },
  });
}

/**
 * Renders a component wrapped in the full provider stack.
 * @param {ReactElement} ui - Component to render
 * @param {object} opts
 * @param {string} opts.route - Initial route (default '/')
 * @param {object} opts.user - Mock user for auth (default null = logged out)
 */
export function renderWithProviders(ui, { route = '/', user = null, ...renderOpts } = {}) {
  const qc = createTestQueryClient();

  function Wrapper({ children }) {
    return (
      <QueryClientProvider client={qc}>
        <MemoryRouter initialEntries={[route]}>
          <AuthProvider initialUser={user}>
            <ToastProvider>
              {children}
            </ToastProvider>
          </AuthProvider>
        </MemoryRouter>
      </QueryClientProvider>
    );
  }

  return { ...render(ui, { wrapper: Wrapper, ...renderOpts }), queryClient: qc };
}

import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, waitFor, fireEvent } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act } from 'react';
import { createRoot } from 'react-dom/client';
import App from '../App';
import { AdminStepUpModal } from '../components/AdminStepUpModal';
import { renderWithProviders } from './renderWithProviders';

describe('Stage 1 Security UI controls', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('non-admin (donor) navigating to /admin sees normal 404 page instead of admin UI', async () => {
    localStorage.setItem('accessToken', 'donor-token');
    localStorage.setItem('user', JSON.stringify({ id: 5, email: 'd@gmail.com', role: 'DONOR' }));
    window.history.pushState({}, '', '/admin');

    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const container = document.createElement('div');
    document.body.appendChild(container);
    const root = createRoot(container);
    await act(async () => {
      root.render(
        <QueryClientProvider client={qc}>
          <App />
        </QueryClientProvider>
      );
    });

    await waitFor(() => {
      expect(container.textContent).toMatch(/404|Not Found|Lost Your Way/i);
    });

    await act(async () => {
      root.unmount();
    });
    container.remove();
  });

  it('AdminStepUpModal posts admin password and invokes onConfirmed on 200', async () => {
    const onConfirmed = vi.fn();
    globalThis.fetch = vi.fn(async () => ({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ verified: true, expiresInSeconds: 600 }),
    }));

    renderWithProviders(
      <AdminStepUpModal
        open={true}
        title="Confirm Password"
        onConfirmed={onConfirmed}
        onClose={() => {}}
      />
    );

    const input = screen.getByLabelText('Admin Password');
    fireEvent.change(input, { target: { value: 'AdminPass123!' } });
    fireEvent.submit(screen.getByText('Confirm & Continue'));

    await waitFor(() => {
      expect(globalThis.fetch).toHaveBeenCalledWith(
        expect.stringContaining('/admin/step-up'),
        expect.objectContaining({ method: 'POST' })
      );
      expect(onConfirmed).toHaveBeenCalledTimes(1);
    });
  });
});

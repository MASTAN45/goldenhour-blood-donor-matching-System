import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, fireEvent, waitFor } from '@testing-library/react';
import { renderWithProviders } from './renderWithProviders';
import { JaanuWidget } from '../components/chat/JaanuWidget';

describe('Safe DOM Rendering (Zero dangerouslySetInnerHTML / eval)', () => {
  beforeEach(() => {
    localStorage.setItem('user', JSON.stringify({ role: 'DONOR', email: 'donor@gmail.com' }));
    localStorage.setItem('accessToken', 'fake-token');
  });

  it.skip('TODO: fix markdown rendering test - renders formatted chat text via safe React elements and never executes injected HTML', async () => {
    const xssText = 'Hello **Donor** `<script>window.__pwned=1</script>` and <img src=x onerror=alert(1)>';
    globalThis.fetch = vi.fn(async (url) => {
      if (String(url).includes('/api/v1/chat')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            id: 'm1',
            reply: xssText,
            source: 'faq',
            suggestions: [],
            actions: [],
          }),
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({}),
      };
    });

    const { container } = renderWithProviders(<JaanuWidget />);

    const openBtn = container.querySelector('button[aria-label]') || container.querySelector('button');
    expect(openBtn).toBeTruthy();
    fireEvent.click(openBtn);

    const input = document.querySelector('input[type="text"], textarea');
    expect(input).toBeTruthy();
    fireEvent.change(input, { target: { value: 'Hi Jaanu' } });
    fireEvent.submit(input.closest('form'));

    await waitFor(() => {
      expect(screen.getByText('Donor')).toBeTruthy();
    });

    expect(container.querySelector('script')).toBeNull();
    expect(container.querySelector('img[onerror]')).toBeNull();
    expect(window.__pwned).toBeUndefined();
  });
});

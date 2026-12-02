/**
 * C1: API client unit tests — verifies the 401/refresh/logout contract.
 */
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';

const originalFetch = globalThis.fetch;

describe('apiClient auth contract', () => {
  let apiModule;

  beforeEach(async () => {
    vi.resetModules();
    localStorage.setItem('accessToken', 'test-access');
    localStorage.setItem('refreshToken', 'test-refresh');
    apiModule = await import('../lib/api');
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    localStorage.clear();
  });

  it('401 → successful refresh → retries once', async () => {
    let callCount = 0;
    globalThis.fetch = vi.fn(async (url, opts) => {
      if (url.includes('/auth/refresh')) {
        return { ok: true, json: async () => ({ accessToken: 'new-access', refreshToken: 'new-refresh' }) };
      }
      callCount++;
      if (callCount === 1) {
        return { status: 401, ok: false, headers: new Headers(), json: async () => ({}) };
      }
      return { status: 200, ok: true, json: async () => ({ data: 'ok' }) };
    });

    const result = await apiModule.apiClient('/test');
    expect(result).toEqual({ data: 'ok' });
    expect(callCount).toBe(2);
  });

  it('401 where refresh succeeds but retry is still 401: throws error, does NOT log out', async () => {
    let callCount = 0;
    let loggedOut = false;
    Object.defineProperty(window, 'location', {
      value: { href: 'http://localhost/', set href(v) { loggedOut = true; } },
      writable: true,
      configurable: true
    });

    globalThis.fetch = vi.fn(async (url) => {
      if (url.includes('/auth/refresh')) {
        return { ok: true, json: async () => ({ accessToken: 'new-access', refreshToken: 'new-refresh' }) };
      }
      callCount++;
      return { status: 401, ok: false, headers: new Headers(), json: async () => ({ code: 'UNAUTHORIZED' }) };
    });

    await expect(apiModule.apiClient('/test')).rejects.toThrow();
    expect(callCount).toBe(2); // Initial attempt + 1 retry
    expect(loggedOut).toBe(false); // MUST NOT log out
  });

  it('401 where refresh fails: logs out once with reason=session_ended', async () => {
    let targetHref = '';
    Object.defineProperty(window, 'location', {
      value: { href: 'http://localhost/', set href(v) { targetHref = v; } },
      writable: true,
      configurable: true
    });

    globalThis.fetch = vi.fn(async (url) => {
      if (url.includes('/auth/refresh')) {
        return { status: 401, ok: false, headers: new Headers(), json: async () => ({}) };
      }
      return { status: 401, ok: false, headers: new Headers(), json: async () => ({}) };
    });

    await expect(apiModule.apiClient('/test')).rejects.toThrow();
    expect(targetHref).toContain('/login?reason=session_ended');
  });

  it('401 where no refresh token is present: logs out once', async () => {
    localStorage.removeItem('refreshToken');
    let targetHref = '';
    Object.defineProperty(window, 'location', {
      value: { href: 'http://localhost/', set href(v) { targetHref = v; } },
      writable: true,
      configurable: true
    });

    globalThis.fetch = vi.fn(async () => {
      return { status: 401, ok: false, headers: new Headers(), json: async () => ({}) };
    });

    await expect(apiModule.apiClient('/test')).rejects.toThrow();
    expect(targetHref).toContain('/login?reason=session_ended');
  });

  it('concurrent 401s share a single token refresh call', async () => {
    let refreshCalls = 0;
    globalThis.fetch = vi.fn(async (url) => {
      if (url.includes('/auth/refresh')) {
        refreshCalls++;
        await new Promise(r => setTimeout(r, 10));
        return { ok: true, json: async () => ({ accessToken: 'shared-access', refreshToken: 'shared-refresh' }) };
      }
      return { status: 200, ok: true, json: async () => ({ success: true }) };
    });

    // Simulate 3 concurrent calls when token needs refresh
    let firstAttempt = true;
    globalThis.fetch = vi.fn(async (url) => {
      if (url.includes('/auth/refresh')) {
        refreshCalls++;
        await new Promise(r => setTimeout(r, 10));
        return { ok: true, json: async () => ({ accessToken: 'shared-access', refreshToken: 'shared-refresh' }) };
      }
      if (firstAttempt) {
        return { status: 401, ok: false, headers: new Headers(), json: async () => ({}) };
      }
      return { status: 200, ok: true, json: async () => ({ success: true }) };
    });

    // Make concurrent requests
    const p1 = apiModule.apiClient('/endpoint1');
    const p2 = apiModule.apiClient('/endpoint2');
    const p3 = apiModule.apiClient('/endpoint3');

    firstAttempt = false;
    await Promise.allSettled([p1, p2, p3]);
    expect(refreshCalls).toBe(1); // Exactly one refresh call
  });

  it('403 never triggers logout', async () => {
    let loggedOut = false;
    Object.defineProperty(window, 'location', {
      value: { href: 'http://localhost/', set href(v) { loggedOut = true; } },
      writable: true,
      configurable: true
    });

    globalThis.fetch = vi.fn(async () => ({
      status: 403, ok: false, headers: new Headers(),
      json: async () => ({ code: 'FORBIDDEN', message: 'No access' }),
    }));

    await expect(apiModule.apiClient('/test')).rejects.toThrow();
    expect(loggedOut).toBe(false);
  });

  it('404 never triggers logout', async () => {
    let loggedOut = false;
    Object.defineProperty(window, 'location', {
      value: { href: 'http://localhost/', set href(v) { loggedOut = true; } },
      writable: true,
      configurable: true
    });

    globalThis.fetch = vi.fn(async () => ({
      status: 404, ok: false, headers: new Headers(),
      json: async () => ({ code: 'NOT_FOUND', message: 'Not found' }),
    }));

    await expect(apiModule.apiClient('/test')).rejects.toThrow();
    expect(loggedOut).toBe(false);
  });

  it('400, 409, 429, 500 never trigger logout', async () => {
    let loggedOut = false;
    Object.defineProperty(window, 'location', {
      value: { href: 'http://localhost/', set href(v) { loggedOut = true; } },
      writable: true,
      configurable: true
    });

    for (const status of [400, 409, 429, 500]) {
      globalThis.fetch = vi.fn(async () => ({
        status, ok: false, headers: new Headers(),
        json: async () => ({ code: 'ERR_' + status, message: 'Err' }),
      }));
      await expect(apiModule.apiClient('/test')).rejects.toThrow();
      expect(loggedOut).toBe(false);
    }
  });
});

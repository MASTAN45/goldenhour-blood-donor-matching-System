import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, waitFor, fireEvent } from '@testing-library/react';
import { renderWithProviders } from './renderWithProviders';
import { ResetPassword } from '../pages/ResetPassword';
import { ForgotPassword } from '../pages/ForgotPassword';
import { AdminCsvImport } from '../pages/admin/AdminCsvImport';
import { AdminEmail } from '../pages/admin/AdminEmail';

describe('Prompt 5B & 5C: CSV, Email, and Password Reset UI Tests', () => {

  beforeEach(() => {
    vi.clearAllMocks();
    globalThis.fetch = vi.fn(async (url, opts) => {
      const urlStr = String(url);
      const method = opts?.method || 'GET';

      if (urlStr.includes('/auth/password/validate-token')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({ valid: true })
        };
      }
      if (urlStr.includes('/auth/password/forgot')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({})
        };
      }
      if (urlStr.includes('/auth/password/reset')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({})
        };
      }
      if (urlStr.includes('/admin/email/password-reset-audits')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => [
            {
              id: 1,
              email: 'donor@gmail.com',
              ipAddress: '127.0.0.1',
              reasonCode: 'QUEUED',
              details: 'Password reset email queued successfully',
              createdAt: '2026-11-15T00:00:00'
            },
            {
              id: 2,
              email: 'test@lifelink.test',
              ipAddress: '127.0.0.1',
              reasonCode: 'TEST_DOMAIN',
              details: 'Reserved test domain - delivery skipped',
              createdAt: '2026-11-15T00:01:00'
            }
          ]
        };
      }
      if (urlStr.includes('/admin/email/test')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({ status: 'SENT', messageId: 'mock-msg-123', recipient: 'admin@gmail.com' })
        };
      }
      if (urlStr.includes('/admin/email/budget')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            date: '2026-11-14',
            sent: 42,
            limit: 250,
            remaining: 208,
            reserved: 0,
            provider: 'brevo',
            providerStatus: 'BREVO',
            senderDomain: 'goldenhour.org',
            percentUsed: 17
          })
        };
      }
      if (urlStr.includes('/admin/email/health')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            provider: 'brevo',
            liveMode: true,
            workerLastRunTime: '2026-11-15T02:59:00',
            pendingCount: 2,
            failed24h: 0,
            stalePending: false,
            buildTime: '2026-11-15T03:00:00Z',
            gitCommit: 'feature/realism-prompt5h'
          })
        };
      }
      if (urlStr.includes('/admin/email/outbox')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            provider: 'brevo',
            liveMode: true,
            todayUsed: 42,
            dailyBudget: 250,
            pending: 2,
            sent: 40,
            failed: 0,
            skipped: 5,
            recentFailures: [],
            missingVariables: [],
            rows: [
              {
                id: 101,
                emailType: 'DONOR_WELCOME',
                recipientEmail: 'shaikmastanvali2308@gmail.com',
                status: 'SENT',
                attempts: 1,
                lastError: null,
                providerMessageId: '<20261115.123@smtp-relay.mailin.fr>',
                createdAt: '2026-11-15T02:00:00',
                sentAt: '2026-11-15T02:00:15'
              }
            ]
          })
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({})
      };
    });
  });

  describe('Password Reset Flow (Prompt 5C)', () => {
    it('ForgotPassword renders form and submits email successfully', async () => {
      renderWithProviders(<ForgotPassword />, { route: '/forgot-password' });

      expect(screen.getByText('Reset Password')).toBeTruthy();
      const input = screen.getByPlaceholderText('name@example.com');
      fireEvent.change(input, { target: { value: 'donor@gmail.com' } });

      const submitBtn = screen.getByText('Send Reset Link');
      fireEvent.click(submitBtn);

      await waitFor(() => {
        expect(screen.getByText('Check Your Email')).toBeTruthy();
        expect(screen.getByText(/If an account exists for donor@gmail.com/)).toBeTruthy();
      });
    });

    it('ResetPassword shows invalid link warning when no token is present', async () => {
      renderWithProviders(<ResetPassword />, { route: '/reset-password' });

      await waitFor(() => {
        expect(screen.getByText('Invalid or Expired Link')).toBeTruthy();
      });
    });

    it('ResetPassword mounts form when valid fragment token is provided and checks password rules', async () => {
      renderWithProviders(<ResetPassword />, { route: '/reset-password#token=valid-secret-token' });

      await waitFor(() => {
        expect(screen.getByText('Set New Password')).toBeTruthy();
      });

      const passInput = screen.getByPlaceholderText('Enter new password');
      fireEvent.change(passInput, { target: { value: 'Golden123!' } });

      await waitFor(() => {
        expect(screen.getByText('At least 8 characters')).toBeTruthy();
        expect(screen.getByText('One uppercase letter')).toBeTruthy();
        expect(screen.getByText('One special character')).toBeTruthy();
      });
    });
  });

  describe('Admin Email Budget & Health (Prompt 5B & 5H)', () => {
    it('AdminEmail displays daily budget metrics from API', async () => {
      renderWithProviders(<AdminEmail />, {
        route: '/admin/email',
        user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
      });

      await waitFor(() => {
        expect(screen.getByText('Daily Email Budget')).toBeTruthy();
        expect(screen.getByText('Sent Today')).toBeTruthy();
        expect(screen.getByText('Remaining')).toBeTruthy();
        expect(screen.getByText('Daily Limit')).toBeTruthy();
        expect(screen.getByText('Password Reset Audit Trail')).toBeTruthy();
        expect(screen.getByText('donor@gmail.com')).toBeTruthy();
        expect(screen.getByText('QUEUED')).toBeTruthy();
        expect(screen.getByText('TEST_DOMAIN')).toBeTruthy();
      });
    });

    it('AdminEmail renders Worker Health & Telemetry card and Outbox table', async () => {
      renderWithProviders(<AdminEmail />, {
        route: '/admin/email',
        user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
      });

      await waitFor(() => {
        expect(screen.getByText('Worker Health & Telemetry')).toBeTruthy();
        expect(screen.getByText('Email Outbox Log')).toBeTruthy();
        expect(screen.getByText('DONOR_WELCOME')).toBeTruthy();
        expect(screen.getByText('shaikmastanvali2308@gmail.com')).toBeTruthy();
        expect(screen.getByText('Build: 2026-11-15T03:00:00Z')).toBeTruthy();
      });
    });

    it('AdminEmail handles test email submission with recipient address', async () => {
      renderWithProviders(<AdminEmail />, {
        route: '/admin/email',
        user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
      });

      await waitFor(() => {
        expect(screen.getByText('Send Transactional Test Email')).toBeTruthy();
      });

      const recipientInput = screen.getByPlaceholderText(/Enter real recipient address/i);
      fireEvent.change(recipientInput, { target: { value: 'shaikmastanvali2308@gmail.com' } });

      const sendBtn = screen.getByText('Send Test Email');
      fireEvent.click(sendBtn);

      await waitFor(() => {
        expect(globalThis.fetch).toHaveBeenCalledWith(
          expect.stringContaining('/admin/email/test'),
          expect.objectContaining({
            method: 'POST',
            body: JSON.stringify({ to: 'shaikmastanvali2308@gmail.com' })
          })
        );
      });
    });
  });

  describe('Admin CSV Import (Prompt 5B)', () => {
    it('AdminCsvImport renders target selection step', async () => {
      renderWithProviders(<AdminCsvImport />, {
        route: '/admin/import',
        user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
      });

      await waitFor(() => {
        expect(screen.getByText('Select Import Target')).toBeTruthy();
        expect(screen.getByText('hospitals')).toBeTruthy();
        expect(screen.getByText('donors')).toBeTruthy();
      });
    });
  });
});

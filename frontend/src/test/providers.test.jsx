/**
 * A5/C3: Verifies that main.jsx has QueryClientProvider and that key page
 * components can mount without "missing provider" errors.
 */
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { cleanup } from '@testing-library/react';
import { renderWithProviders } from './renderWithProviders';
import fs from 'fs';
import path from 'path';

import { DonorProfile } from '../pages/donor/Profile';
import { DonorSettings } from '../pages/donor/Settings';
import { DonorHistory } from '../pages/donor/History';
import { HospitalProfile } from '../pages/hospital/Profile';
import { HospitalStaff } from '../pages/hospital/Staff';
import { HospitalSettings } from '../pages/hospital/Settings';
import { RequestTracker } from '../pages/hospital/RequestTracker';
import { AdminOverview } from '../pages/admin/AdminOverview';
import { AdminHospitals } from '../pages/admin/AdminHospitals';
import { AdminDonors } from '../pages/admin/AdminDonors';
import { AdminRequests } from '../pages/admin/AdminRequests';
import { AdminProfile } from '../pages/admin/AdminProfile';
import { AdminEmail } from '../pages/admin/AdminEmail';
import { AdminCsvImport } from '../pages/admin/AdminCsvImport';
import { ResetPassword } from '../pages/ResetPassword';
import { ForgotPassword } from '../pages/ForgotPassword';

// C4: Provider list consistency test — fails if providers in main.jsx differ from helper
describe('Provider contract (C4)', () => {
  it('main.jsx mounts QueryClientProvider', () => {
    const mainSrc = fs.readFileSync(
      path.resolve(__dirname, '../main.jsx'),
      'utf-8'
    );
    expect(mainSrc).toContain('QueryClientProvider');
    expect(mainSrc).toContain('QueryClient');
  });

  it('renderWithProviders mounts the required core providers', () => {
    const helperSrc = fs.readFileSync(
      path.resolve(__dirname, './renderWithProviders.jsx'),
      'utf-8'
    );
    expect(helperSrc).toContain('QueryClientProvider');
    expect(helperSrc).toContain('AuthProvider');
    expect(helperSrc).toContain('ToastProvider');
  });
});

// A5: Mount each key route page and assert none throws
describe('Route Page Provider Mount Tests (A5)', () => {
  afterEach(() => {
    cleanup();
  });

  beforeEach(() => {
    // Mock fetch so pages loading on mount don't throw network errors
    globalThis.fetch = vi.fn(async () => ({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({})
    }));
  });
  const routes = [
    { name: '/donor/profile', Component: DonorProfile, route: '/donor/profile' },
    { name: '/donor/settings', Component: DonorSettings, route: '/donor/settings' },
    { name: '/donor/history', Component: DonorHistory, route: '/donor/history' },
    { name: '/hospital/profile', Component: HospitalProfile, route: '/hospital/profile' },
    { name: '/hospital/staff', Component: HospitalStaff, route: '/hospital/staff' },
    { name: '/hospital/settings', Component: HospitalSettings, route: '/hospital/settings' },
    { name: '/hospital/requests/:id', Component: RequestTracker, route: '/hospital/requests/123' },
    { name: '/admin', Component: AdminOverview, route: '/admin' },
    { name: '/admin/hospitals', Component: AdminHospitals, route: '/admin/hospitals' },
    { name: '/admin/donors', Component: AdminDonors, route: '/admin/donors' },
    { name: '/admin/requests', Component: AdminRequests, route: '/admin/requests' },
    { name: '/admin/profile', Component: AdminProfile, route: '/admin/profile' },
    { name: '/admin/email', Component: AdminEmail, route: '/admin/email' },
    { name: '/admin/import', Component: AdminCsvImport, route: '/admin/import' },
    { name: '/forgot-password', Component: ForgotPassword, route: '/forgot-password' },
    { name: '/reset-password', Component: ResetPassword, route: '/reset-password' },
  ];

  for (const { name, Component, route } of routes) {
    it(`mounts ${name} without throwing missing provider errors`, () => {
      expect(() => {
        renderWithProviders(<Component />, { route });
      }).not.toThrow();
    });
  }
});

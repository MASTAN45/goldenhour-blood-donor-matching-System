import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { screen, waitFor, cleanup } from '@testing-library/react';
import { renderWithProviders } from './renderWithProviders';
import { AdminLayout } from '../components/AdminLayout';
import { AccountBlock } from '../components/AccountBlock';
import { AdminOverview } from '../pages/admin/AdminOverview';
import { AdminHospitals } from '../pages/admin/AdminHospitals';
import { AdminDonors } from '../pages/admin/AdminDonors';
import { AdminRequests } from '../pages/admin/AdminRequests';
import { AdminProfile } from '../pages/admin/AdminProfile';

describe('Admin Console Layout and Navigation (Prompt 5)', () => {
  afterEach(() => {
    cleanup();
  });

  beforeEach(() => {
    globalThis.fetch = vi.fn(async (url) => {
      const urlStr = String(url);
      if (urlStr.includes('/admin/stats')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            donors: 120,
            hospitals: 8,
            pendingHospitals: 2,
            openRequests: 3,
            filledRequests: 10,
            totalRequests: 13,
            activeDonors: 95,
            fulfillmentRatePercent: 76.9,
            donations30Days: 14
          })
        };
      }
      if (urlStr.includes('/admin/hospitals')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            content: [
              {
                id: 1,
                name: 'Government General Hospital',
                city: 'Ongole',
                status: 'VERIFIED',
                registrationNo: 'REG-001',
                phone: '0859221001',
                email: 'hospital1@lifelink.test'
              }
            ],
            page: 0,
            size: 15,
            totalElements: 1,
            totalPages: 1,
            last: true
          })
        };
      }
      if (urlStr.includes('/admin/donors')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            content: [
              {
                id: 1,
                fullNameMasked: 'R*** K***',
                bloodGroup: 'O_POSITIVE',
                gender: 'MALE',
                city: 'Ongole',
                status: 'AVAILABLE',
                reliabilityScore: 98,
                totalDonations: 4,
                maskedPhone: '******1234'
              }
            ],
            page: 0,
            size: 15,
            totalElements: 1,
            totalPages: 1,
            last: true
          })
        };
      }
      if (urlStr.includes('/admin/requests')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            content: [
              {
                id: 1,
                hospitalName: 'Government General Hospital',
                hospitalCity: 'Ongole',
                patientNameMasked: 'S***',
                bloodGroupNeeded: 'O_NEGATIVE',
                component: 'WHOLE_BLOOD',
                unitsNeeded: 3,
                unitsAccepted: 1,
                urgency: 'CRITICAL',
                status: 'OPEN'
              }
            ],
            page: 0,
            size: 15,
            totalElements: 1,
            totalPages: 1,
            last: true
          })
        };
      }
      if (urlStr.includes('/admin/audit')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ([
            {
              id: 1,
              action: 'HOSPITAL_VERIFIED',
              entity: 'Hospital',
              entityId: 1,
              actorEmail: 'admin@lifelink.test',
              createdAt: new Date().toISOString()
            }
          ])
        };
      }
      if (urlStr.includes('/admin/profile')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({
            id: 100,
            email: 'admin@lifelink.test',
            phone: '9876543210',
            role: 'ADMIN',
            lastLoginAt: new Date().toISOString(),
            createdAt: new Date().toISOString()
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
  it('AdminLayout mounts sidebar with real routes and pending badge', async () => {
    renderWithProviders(<AdminLayout />, {
      route: '/admin',
      user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
    });

    await waitFor(() => {
      expect(screen.getAllByText('GoldenHour Admin').length).toBeGreaterThan(0);
      expect(screen.getAllByText('Overview').length).toBeGreaterThan(0);
      expect(screen.getAllByText('Hospitals').length).toBeGreaterThan(0);
      expect(screen.getAllByText('Donors').length).toBeGreaterThan(0);
      expect(screen.getAllByText('Requests').length).toBeGreaterThan(0);
      expect(screen.getByText('Email')).toBeTruthy();
      expect(screen.getByText('Audit Logs')).toBeTruthy();
    });
  });

  it('AccountBlock renders Administrator identity and menu items for ADMIN role', async () => {
    renderWithProviders(<AccountBlock />, {
      user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
    });

    await waitFor(() => {
      expect(screen.getByText('Administrator')).toBeTruthy();
      expect(screen.getByText('admin@lifelink.test')).toBeTruthy();
    });
  });

  it('AdminOverview renders key metrics and operational modules', async () => {
    renderWithProviders(<AdminOverview />, {
      route: '/admin',
      user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
    });

    await waitFor(() => {
      expect(screen.getByText('Admin Overview')).toBeTruthy();
      expect(screen.getByText('Total Registered Donors')).toBeTruthy();
      expect(screen.getByText('Partner Hospitals')).toBeTruthy();
      expect(screen.getByText('Open Blood Requests')).toBeTruthy();
      expect(screen.getByText('Fulfillment Rate')).toBeTruthy();
      expect(screen.getByText('30-Day Completed Donations')).toBeTruthy();
    });
  });

  it('AdminHospitals renders filters and table columns', async () => {
    renderWithProviders(<AdminHospitals />, {
      route: '/admin/hospitals',
      user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
    });

    await waitFor(() => {
      expect(screen.getByText('Hospital Directory')).toBeTruthy();
      expect(screen.getByText('All Hospitals')).toBeTruthy();
      expect(screen.getByText('Pending Review')).toBeTruthy();
      expect(screen.getByText('Verified')).toBeTruthy();
      expect(screen.getByText('Government General Hospital')).toBeTruthy();
    });
  });

  it('AdminDonors masks donor PII by default', async () => {
    renderWithProviders(<AdminDonors />, {
      route: '/admin/donors',
      user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
    });

    await waitFor(() => {
      expect(screen.getByText('Donor Roster')).toBeTruthy();
      expect(screen.getByText('R*** K***')).toBeTruthy();
      expect(screen.getByText('******1234')).toBeTruthy();
    });
  });

  it('AdminRequests renders request items and urgency levels', async () => {
    renderWithProviders(<AdminRequests />, {
      route: '/admin/requests',
      user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
    });

    await waitFor(() => {
      expect(screen.getByText('Blood Requests Dispatch')).toBeTruthy();
      expect(screen.getByText(/Government General Hospital/)).toBeTruthy();
      expect(screen.getByText('CRITICAL')).toBeTruthy();
    });
  });

  it('AdminProfile renders system administrator info and password form', async () => {
    renderWithProviders(<AdminProfile />, {
      route: '/admin/profile',
      user: { id: 100, email: 'admin@lifelink.test', role: 'ADMIN' }
    });

    await waitFor(() => {
      expect(screen.getByText('Administrator Profile')).toBeTruthy();
      expect(screen.getByText('ROLE_ADMIN')).toBeTruthy();
      expect(screen.getByText('Change Administrator Password')).toBeTruthy();
      expect(screen.getByText('Update Password')).toBeTruthy();
    });
  });
});

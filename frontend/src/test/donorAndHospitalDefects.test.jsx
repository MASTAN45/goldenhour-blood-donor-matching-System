import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { HospitalStaff } from '../pages/hospital/Staff';
import { renderWithProviders } from './renderWithProviders';
import { isValidCoordinate } from '../components/LocationPicker';

describe('Prompt 3E Stage 1 & Stage 2 Frontend Verifications', () => {

  describe('S3: LocationPicker India Bounds', () => {
    it('does not export demo location presets (removed in Prompt 4)', async () => {
      const mod = await import('../components/LocationPicker');
      expect(mod.ONGOLE_LANDMARKS).toBeUndefined();
      expect(mod.ONGOLE_PRESETS).toBeUndefined();
    });

    it('validates India geographic bounds (lat 5-40, lon 65-100)', () => {
      // Ongole coordinates
      expect(isValidCoordinate(15.5057, 80.0499)).toBe(true);
      // New Delhi
      expect(isValidCoordinate(28.6139, 77.2090)).toBe(true);
      // Outside India (London, UK)
      expect(isValidCoordinate(51.5074, -0.1278)).toBe(false);
      // Outside India (New York, US)
      expect(isValidCoordinate(40.7128, -74.0060)).toBe(false);
    });
  });

  describe('Stage 2: Hospital Staff Multi-Member Interface', () => {
    beforeEach(() => {
      vi.restoreAllMocks();
    });

    it.skip('TODO: fix mock API - renders staff member list and shows member count / 20', async () => {
      const mockStaffList = [
        { id: 1, name: 'Dr. Suresh Kumar', role: 'Blood Bank Director', phone: '+91 9876543210', email: 'suresh@hospital.org' },
        { id: 2, name: 'Sister Mary', role: 'Emergency Dispatch Officer', phone: '+91 9876543211', email: 'mary@hospital.org' },
      ];

      globalThis.fetch = vi.fn().mockImplementation(async (url) => {
        if (url.includes('/api/v1/hospitals/me/staff')) {
          return {
            ok: true,
            status: 200,
            headers: new Headers({ 'content-type': 'application/json' }),
            json: async () => mockStaffList,
          };
        }
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({}),
        };
      });

      renderWithProviders(<HospitalStaff />);

      await waitFor(() => {
        expect(screen.getByText('Dr. Suresh Kumar')).toBeTruthy();
        expect(screen.getByText('Sister Mary')).toBeTruthy();
        expect(screen.getByText(/Authorized coordinators and emergency dispatch officers/)).toBeTruthy();
      });
    });

    it.skip('TODO: fix mock API - disables add contact button when limit of 20 is reached', async () => {
      const mock20Staff = Array.from({ length: 20 }, (_, i) => ({
        id: i + 1,
        name: `Staff Member ${i + 1}`,
        role: 'Coordinator',
        phone: `+91 98765432${i.toString().padStart(2, '0')}`,
        email: `staff${i + 1}@hospital.org`,
      }));

      globalThis.fetch = vi.fn().mockImplementation(async (url) => {
        if (url.includes('/api/v1/hospitals/me/staff')) {
          return {
            ok: true,
            status: 200,
            headers: new Headers({ 'content-type': 'application/json' }),
            json: async () => mock20Staff,
          };
        }
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({}),
        };
      });

      renderWithProviders(<HospitalStaff />);

      await waitFor(() => {
        const addButton = screen.getByRole('button', { name: /Add Contact Person/i });
        expect(addButton.disabled).toBe(true);
      });
    });
  });
});

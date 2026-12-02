import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AdminTwoFactorCard } from '../components/AdminTwoFactorCard';
import { Login } from '../pages/Login';
import { ApiError } from '../lib/errors';

const mockNavigate = vi.fn();
const mockShowToast = vi.fn();
const mockLoginFn = vi.fn();

const { mockAdminApi } = vi.hoisted(() => ({
  mockAdminApi: {
    get2faStatus: vi.fn(),
    begin2faSetup: vi.fn(),
    confirm2faSetup: vi.fn(),
    regenerateRecoveryCodes: vi.fn(),
    disable2fa: vi.fn(),
    stepUp: vi.fn(),
  },
}));

vi.mock('react-router-dom', async () => {
  const actual = await vi.importActual('react-router-dom');
  return {
    ...actual,
    useNavigate: () => mockNavigate,
  };
});

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    login: mockLoginFn,
    user: { email: 'admin@goldenhour.org', role: 'ADMIN' },
  }),
}));

vi.mock('../components/Toast', () => ({
  useToast: () => mockShowToast,
}));

vi.mock('../lib/api', () => ({
  admin: mockAdminApi,
}));

vi.mock('../components/AuroraBackground', () => ({
  AuroraBackground: () => null,
}));

vi.mock('../components/Footer', () => ({
  Footer: () => null,
}));

describe('Stage 3 Admin TOTP 2FA UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('Login prompts for 6-digit TOTP or recovery code when backend returns TOTP_REQUIRED and submits second factor', async () => {
    mockLoginFn
      .mockRejectedValueOnce(new ApiError(403, 'TOTP_REQUIRED', 'TOTP_REQUIRED: Enter 6-digit code'))
      .mockResolvedValueOnce({ email: 'admin@goldenhour.org', role: 'ADMIN', userId: 1, totpEnabled: true });

    render(
      <MemoryRouter>
        <Login />
      </MemoryRouter>
    );

    fireEvent.change(screen.getByLabelText(/Email/i), { target: { value: 'admin@goldenhour.org' } });
    fireEvent.change(document.getElementById('password'), { target: { value: 'AdminPass123!' } });
    fireEvent.submit(document.querySelector('form'));

    await waitFor(() => {
      expect(screen.getByText(/Two-Factor Verification Required/i)).toBeTruthy();
    });

    fireEvent.change(screen.getByLabelText(/6-Digit Authenticator Code/i), { target: { value: '654321' } });
    fireEvent.submit(document.querySelector('form'));

    await waitFor(() => {
      expect(mockLoginFn).toHaveBeenNthCalledWith(2, 'admin@goldenhour.org', 'AdminPass123!', { totpCode: '654321' });
      expect(mockNavigate).toHaveBeenCalledWith('/admin');
    });
  });

  it('AdminTwoFactorCard enrols with step-up, displays Base32 key, and reveals 10 recovery codes once', async () => {
    mockAdminApi.get2faStatus.mockResolvedValue({ enabled: false, verifiedAt: null, remainingRecoveryCodes: 0 });
    mockAdminApi.begin2faSetup
      .mockRejectedValueOnce(new ApiError(403, 'STEP_UP_REQUIRED', 'STEP_UP_REQUIRED: Enter password'))
      .mockResolvedValueOnce({
        secret: 'JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP',
        otpauthUri: 'otpauth://totp/GoldenHour:admin%40goldenhour.org?secret=JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP',
        issuer: 'GoldenHour',
        account: 'admin@goldenhour.org',
      });
    mockAdminApi.stepUp.mockResolvedValue({ verified: true });
    mockAdminApi.confirm2faSetup.mockResolvedValue({
      enabled: true,
      recoveryCodes: ['ABCD-EFGH', 'JKMN-PQRS', 'TUVW-XYZ2', '3456-789A', 'BCDE-FGHJ', 'KMNP-QRST', 'UVWX-YZ23', '4567-89AB', 'CDEF-GHJK', 'MNPQ-RSTU'],
    });

    render(<AdminTwoFactorCard />);

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Enable Two-Factor Auth/i })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole('button', { name: /Enable Two-Factor Auth/i }));

    await waitFor(() => {
      expect(screen.getByLabelText(/Admin Password/i)).toBeTruthy();
    });

    fireEvent.change(screen.getByLabelText(/Admin Password/i), { target: { value: 'AdminPass123!' } });
    fireEvent.submit(document.getElementById('admin-step-up-password').closest('form'));

    await waitFor(() => {
      expect(screen.getByText(/JBSW Y3DP/i)).toBeTruthy();
    });

    fireEvent.change(screen.getByLabelText(/Enter the 6-digit code/i), { target: { value: '123456' } });
    fireEvent.submit(document.getElementById('totp-confirm-code').closest('form'));

    await waitFor(() => {
      expect(screen.getByText(/Save Your 10 Single-Use Recovery Codes/i)).toBeTruthy();
      expect(screen.getByText('ABCD-EFGH')).toBeTruthy();
      expect(screen.getByText('MNPQ-RSTU')).toBeTruthy();
    });
  });
});

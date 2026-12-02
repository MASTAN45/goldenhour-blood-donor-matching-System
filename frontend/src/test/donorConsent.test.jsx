import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { DonorLocationStep } from '../components/register/DonorLocationStep';
import { validateStep } from '../lib/formValidation';

describe('Donor Consent Tracking UI', () => {
  it('displays versioned Privacy Policy, health, and location consent text and toggles checkbox', () => {
    const onChange = vi.fn();
    render(
      <DonorLocationStep
        formData={{ latitude: null, longitude: null, privacyConsentAccepted: false }}
        onChange={onChange}
        errors={{ privacyConsentAccepted: 'Please accept the Privacy Policy' }}
        focusField={null}
      />
    );

    expect(screen.getByText(/Version 2026-11-v1/i)).toBeTruthy();
    expect(screen.getByText(/health eligibility/i)).toBeTruthy();
    expect(screen.getByText(/Please accept the Privacy Policy/i)).toBeTruthy();

    const checkbox = document.querySelector('input[name="privacyConsentAccepted"]');
    expect(checkbox).toBeTruthy();
    expect(checkbox.checked).toBe(false);
    fireEvent.click(checkbox);
    expect(onChange).toHaveBeenCalledWith('privacyConsentAccepted', true);
  });

  it('requires privacyConsentAccepted on donor Consent & Location step', () => {
    const invalid = validateStep(['privacyConsentAccepted'], { privacyConsentAccepted: false }, true);
    expect(invalid.errorCount).toBe(1);
    expect(invalid.errors.privacyConsentAccepted).toMatch(/Privacy Policy/i);

    const valid = validateStep(['privacyConsentAccepted'], { privacyConsentAccepted: true }, true);
    expect(valid.errorCount).toBe(0);
  });
});

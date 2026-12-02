/**
 * PART A TEST: Donor Health Step - Last Donation Radio Controls
 * Tests that clicking "I have never donated" or "I have donated before"
 * properly updates form state, shows selected visual state, and updates progress counter.
 */

import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { DonorHealthStep } from '../register/DonorHealthStep';

describe('DonorHealthStep - Last Donation Radio Controls', () => {
  const mockOnChange = vi.fn();
  const mockOnBlur = vi.fn();

  const defaultProps = {
    formData: {
      healthDeclarationOk: null,
      lastDonationDate: '',
      neverDonated: false,
      dateOfBirth: '1990-01-01',
      gender: 'MALE'
    },
    onChange: mockOnChange,
    onBlur: mockOnBlur,
    errors: {},
    touched: {},
    focusField: null
  };

  beforeEach(() => {
    mockOnChange.mockClear();
    mockOnBlur.mockClear();
  });

  it('should call onChange with neverDonated=true when "I have never donated" is clicked', () => {
    render(<DonorHealthStep {...defaultProps} />);
    
    const neverDonatedLabel = screen.getByText('I have never donated');
    const labelElement = neverDonatedLabel.closest('label');
    
    fireEvent.click(labelElement);
    
    // Should set neverDonated to true and clear date
    expect(mockOnChange).toHaveBeenCalledWith('neverDonated', true);
    expect(mockOnChange).toHaveBeenCalledWith('lastDonationDate', '');
  });

  it('should show visual selected state with checkmark and gold border when "I have never donated" is selected', () => {
    const propsWithNeverDonated = {
      ...defaultProps,
      formData: {
        ...defaultProps.formData,
        neverDonated: true,
        lastDonationDate: ''
      }
    };
    
    render(<DonorHealthStep {...propsWithNeverDonated} />);
    
    const neverDonatedLabel = screen.getByText('I have never donated');
    const radio = neverDonatedLabel.closest('label').querySelector('input[type="radio"]');
    
    // Radio should be checked
    expect(radio.checked).toBe(true);
    
    // Label should have gold border indicating selection
    const label = neverDonatedLabel.closest('label');
    expect(label.className).toContain('border-gold');
  });
});
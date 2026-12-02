import { describe, it, expect } from 'vitest';
import { checkEligibility } from './eligibilityChecker';

describe('Eligibility Checker', () => {
  const baseData = {
    age: '25',
    gender: 'MALE',
    weight: '70',
    lastDonationDate: '',
    neverDonated: true,
    feelingWell: true,
    feverOrInfection: false,
    takingAntibiotics: false,
    tattooOrPiercing: false,
    dentalProcedure: false,
    surgeryOrTransfusion: false,
    pregnantOrBreastfeeding: false,
    recentVaccination: false,
    chronicCondition: false
  };

  it('should return eligible for valid donor who never donated', () => {
    const result = checkEligibility(baseData);
    expect(result.status).toBe('eligible');
    expect(result.reasons).toHaveLength(0);
  });

  it('should enforce male cooldown of 90 days', () => {
    const lastDate = new Date();
    lastDate.setDate(lastDate.getDate() - 60);
    
    const result = checkEligibility({
      ...baseData,
      neverDonated: false,
      lastDonationDate: lastDate.toISOString().split('T')[0],
      gender: 'MALE'
    });
    
    expect(result.status).toBe('wait');
    expect(result.reasons.some(r => r.includes('90 days'))).toBe(true);
    expect(result.nextEligibleDate).toBeTruthy();
  });

  it('should enforce female cooldown of 120 days', () => {
    const lastDate = new Date();
    lastDate.setDate(lastDate.getDate() - 60);
    
    const result = checkEligibility({
      ...baseData,
      neverDonated: false,
      lastDonationDate: lastDate.toISOString().split('T')[0],
      gender: 'FEMALE'
    });
    
    expect(result.status).toBe('wait');
    expect(result.reasons.some(r => r.includes('120 days'))).toBe(true);
  });

  it('should allow male donor after 90 days', () => {
    const lastDate = new Date();
    lastDate.setDate(lastDate.getDate() - 91);
    
    const result = checkEligibility({
      ...baseData,
      neverDonated: false,
      lastDonationDate: lastDate.toISOString().split('T')[0],
      gender: 'MALE'
    });
    
    expect(result.status).toBe('eligible');
  });

  it('should flag age outside 18-65', () => {
    const youngResult = checkEligibility({ ...baseData, age: '17' });
    expect(youngResult.status).toBe('ask');
    expect(youngResult.reasons.some(r => r.includes('Age'))).toBe(true);

    const oldResult = checkEligibility({ ...baseData, age: '66' });
    expect(oldResult.status).toBe('ask');
    expect(oldResult.reasons.some(r => r.includes('Age'))).toBe(true);
  });

  it('should flag weight under 50 kg', () => {
    const result = checkEligibility({ ...baseData, weight: '48' });
    expect(result.status).toBe('ask');
    expect(result.reasons.some(r => r.includes('Weight'))).toBe(true);
  });

  it('should flag chronic conditions', () => {
    const result = checkEligibility({ ...baseData, chronicCondition: true });
    expect(result.status).toBe('ask');
    expect(result.reasons.some(r => r.includes('chronic'))).toBe(true);
  });

  it('should handle fever or infection with wait period', () => {
    const result = checkEligibility({ ...baseData, feverOrInfection: true });
    expect(result.status).toBe('wait');
    expect(result.nextEligibleDate).toBeTruthy();
    const nextDate = new Date(result.nextEligibleDate);
    const expectedDate = new Date();
    expectedDate.setDate(expectedDate.getDate() + 14);
    expect(nextDate.toDateString()).toBe(expectedDate.toDateString());
  });

  it('should handle tattoo or piercing with 6 month wait', () => {
    const result = checkEligibility({ ...baseData, tattooOrPiercing: true });
    expect(result.status).toBe('wait');
    expect(result.reasons.some(r => r.includes('tattoo'))).toBe(true);
  });

  it('should handle dental procedure with 7 day wait', () => {
    const result = checkEligibility({ ...baseData, dentalProcedure: true });
    expect(result.status).toBe('wait');
    expect(result.reasons.some(r => r.includes('dental'))).toBe(true);
  });

  it('should accumulate multiple reasons', () => {
    const result = checkEligibility({
      ...baseData,
      age: '70',
      weight: '45',
      feverOrInfection: true,
      chronicCondition: true
    });
    expect(result.reasons.length).toBeGreaterThan(2);
  });

  it('should prioritize most restrictive status', () => {
    const result = checkEligibility({
      ...baseData,
      feverOrInfection: true,
      chronicCondition: true
    });
    expect(result.status).toBe('ask');
  });
});
import { describe, it, expect } from 'vitest';
import { isValidPhone, isValidSaId, validateRegistration } from './validation';

describe('validation', () => {
  it('accepts a valid South African phone number', () => {
    expect(isValidPhone('082 123 4567')).toBe(true);
  });

  it('rejects an invalid phone number', () => {
    expect(isValidPhone('123')).toBe(false);
  });

  it('accepts a valid 13-digit ID number', () => {
    // Luhn-valid sample ID
    expect(isValidSaId('8001015009087')).toBe(true);
  });

  it('rejects a short ID number', () => {
    expect(isValidSaId('123')).toBe(false);
  });

  it('returns an error when registration data is incomplete', () => {
    expect(validateRegistration({
      fullName: '',
      identityDocumentType: 'ID',
      idNumber: '',
      phoneNumber: '',
      guardianPhone: '',
      password: 'short',
    })).not.toBe('');
  });
});
import { describe, it, expect } from 'vitest';
import { getAuthErrorMessage } from './authError.js';

describe('getAuthErrorMessage', () => {
  it('reports invalid sign-in credentials specifically', () => {
    expect(
      getAuthErrorMessage({ response: { status: 401, data: { error: 'Email or password is incorrect' } } })
    ).toBe('Email or password is incorrect.');
  });

  it('reports backend connectivity and timeout errors clearly', () => {
    expect(getAuthErrorMessage({ code: 'ERR_NETWORK' })).toMatch(/Cannot connect to the FuturePath API/);
    expect(getAuthErrorMessage({ code: 'ECONNABORTED' })).toMatch(/request timed out/i);
  });

  it('uses field-level validation errors and avoids exposing server error details', () => {
    expect(
      getAuthErrorMessage({ response: { status: 400, data: { errors: { email: 'Enter a valid email address' } } } })
    ).toBe('Email: Enter a valid email address');
    expect(
      getAuthErrorMessage({ response: { status: 500, data: { message: 'database connection string' } } })
    ).toMatch(/server returned an error \(HTTP 500\)/i);
  });
});

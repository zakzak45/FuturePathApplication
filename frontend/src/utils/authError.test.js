import assert from 'node:assert/strict';
import test from 'node:test';
import { getAuthErrorMessage } from './authError.js';

test('reports invalid sign-in credentials specifically', () => {
  assert.equal(
    getAuthErrorMessage({ response: { status: 401, data: { error: 'Email or password is incorrect' } } }),
    'Email or password is incorrect.',
  );
});

test('reports backend connectivity and timeout errors clearly', () => {
  assert.match(getAuthErrorMessage({ code: 'ERR_NETWORK' }), /Cannot connect to the FuturePath API/);
  assert.match(getAuthErrorMessage({ code: 'ECONNABORTED' }), /request timed out/i);
});

test('uses field-level validation errors and avoids exposing server error details', () => {
  assert.equal(
    getAuthErrorMessage({ response: { status: 400, data: { errors: { email: 'Enter a valid email address' } } } }),
    'Email: Enter a valid email address',
  );
  assert.match(
    getAuthErrorMessage({ response: { status: 500, data: { message: 'database connection string' } } }),
    /server returned an error \(HTTP 500\)/i,
  );
});

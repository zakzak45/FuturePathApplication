import { describe, it, expect, vi, beforeEach } from 'vitest';
import { StrictMode } from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import VerifyEmail from './VerifyEmail';

vi.mock('../services/api', () => ({
  authAPI: {
    verifyEmail: vi.fn(),
    resendVerification: vi.fn(),
  },
}));

import { authAPI } from '../services/api';

const renderPage = (url = '/verify-email') => render(
  <StrictMode>
    <MemoryRouter initialEntries={[url]}>
      <VerifyEmail />
    </MemoryRouter>
  </StrictMode>,
);

describe('VerifyEmail', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('verifies the token in the link and confirms success', async () => {
    authAPI.verifyEmail.mockResolvedValue({ data: { message: 'Your email address is verified. You can now sign in.' } });

    renderPage('/verify-email?token=abc123');

    await waitFor(() => expect(authAPI.verifyEmail).toHaveBeenCalledWith('abc123'));
    expect(authAPI.verifyEmail).toHaveBeenCalledTimes(1);
    expect(await screen.findByText(/your email address is verified/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /^sign in$/i })).toBeInTheDocument();
  });

  it('shows an actionable message and resend option for an expired link', async () => {
    authAPI.verifyEmail.mockRejectedValue({
      response: {
        status: 400,
        data: { code: 'VERIFICATION_TOKEN_EXPIRED', message: 'This verification link has expired. Request a new verification email.' },
      },
    });
    authAPI.resendVerification.mockResolvedValue({
      data: { message: 'If an unverified account exists for that email, we sent a new verification link.' },
    });

    renderPage('/verify-email?token=expired');

    expect(await screen.findByText(/verification link has expired/i)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/email address/i), { target: { value: 'student@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: /send a new verification email/i }));

    await waitFor(() => expect(authAPI.resendVerification).toHaveBeenCalledWith('student@example.com'));
    expect(await screen.findByText(/if an unverified account exists/i)).toBeInTheDocument();
  });

  it('explains when the page has no token', async () => {
    renderPage('/verify-email');
    expect(await screen.findByText(/needs a verification link/i)).toBeInTheDocument();
    expect(authAPI.verifyEmail).not.toHaveBeenCalled();
  });
});

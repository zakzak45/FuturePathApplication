import { describe, it, expect, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import CookieConsent from './CookieConsent';
import { CONSENT_STORAGE_KEY, OPEN_PREFERENCES_EVENT, getStoredConsent } from '../utils/cookieConsent';

const renderConsent = () => render(
  <MemoryRouter>
    <CookieConsent />
  </MemoryRouter>,
);

describe('CookieConsent', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('shows the banner and stores no optional consent when optional storage is rejected', () => {
    renderConsent();
    expect(screen.getByRole('region', { name: /cookie consent/i })).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /reject optional/i }));

    const stored = JSON.parse(localStorage.getItem(CONSENT_STORAGE_KEY));
    expect(stored.preferences).toEqual({ functional: false, analytics: false, marketing: false });
    expect(stored.version).toBeTruthy();
    expect(stored.timestamp).toBeTruthy();
    expect(screen.queryByRole('region', { name: /cookie consent/i })).not.toBeInTheDocument();
  });

  it('lets the user customise optional categories in the preferences dialog', () => {
    renderConsent();
    fireEvent.click(screen.getByRole('button', { name: /customise/i }));

    expect(screen.getByRole('dialog', { name: /cookie preferences/i })).toBeInTheDocument();
    const necessary = screen.getByRole('checkbox', { name: /strictly necessary/i });
    expect(necessary).toBeChecked();
    expect(necessary).toBeDisabled();

    fireEvent.click(screen.getByRole('checkbox', { name: /analytics/i }));
    fireEvent.click(screen.getByRole('button', { name: /save preferences/i }));

    const stored = getStoredConsent();
    expect(stored.preferences.analytics).toBe(true);
    expect(stored.preferences.marketing).toBe(false);
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('reopens preferences from the footer event', () => {
    localStorage.setItem(CONSENT_STORAGE_KEY, JSON.stringify({
      version: '1.0',
      timestamp: new Date().toISOString(),
      preferences: { functional: false, analytics: false, marketing: false },
    }));
    renderConsent();
    expect(screen.queryByRole('region', { name: /cookie consent/i })).not.toBeInTheDocument();

    fireEvent(window, new Event(OPEN_PREFERENCES_EVENT));
    expect(screen.getByRole('dialog', { name: /cookie preferences/i })).toBeInTheDocument();
  });
});

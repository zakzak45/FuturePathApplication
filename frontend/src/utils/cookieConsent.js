export const CONSENT_STORAGE_KEY = 'futurepath_cookie_consent';
export const CONSENT_VERSION = '1.0';
export const OPEN_PREFERENCES_EVENT = 'futurepath:open-cookie-preferences';

// FuturePath sets no cookies and uses no optional tracking storage today.
// Only strictly necessary sign-in storage is used, so no consent banner is shown.
// Set this to true only when a non-essential storage category is actually added.
export const OPTIONAL_STORAGE_IN_USE = false;

export const DEFAULT_PREFERENCES = {
  functional: false,
  analytics: false,
  marketing: false,
};

export const PURPOSE_LABELS = {
  necessary: {
    title: 'Strictly necessary',
    description: 'Required for sign-in and security. These cannot be switched off.',
    locked: true,
  },
  functional: {
    title: 'Functional',
    description: 'Remembers choices such as form preferences. Not used today.',
    locked: false,
  },
  analytics: {
    title: 'Analytics',
    description: 'Helps measure page usage. Not used today.',
    locked: false,
  },
  marketing: {
    title: 'Marketing',
    description: 'Used for advertising or social media tracking. Not used today.',
    locked: false,
  },
};

export const getStoredConsent = () => {
  try {
    const raw = localStorage.getItem(CONSENT_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object' || !parsed.preferences) return null;
    return {
      version: parsed.version || CONSENT_VERSION,
      timestamp: parsed.timestamp || null,
      preferences: {
        ...DEFAULT_PREFERENCES,
        ...parsed.preferences,
      },
    };
  } catch {
    return null;
  }
};

export const saveConsent = (preferences) => {
  const record = {
    version: CONSENT_VERSION,
    timestamp: new Date().toISOString(),
    preferences: {
      functional: Boolean(preferences?.functional),
      analytics: Boolean(preferences?.analytics),
      marketing: Boolean(preferences?.marketing),
    },
  };
  try {
    localStorage.setItem(CONSENT_STORAGE_KEY, JSON.stringify(record));
  } catch {
    // Storage can be blocked by the browser; the choice still applies for this visit.
  }
  return record;
};

export const hasAnalyticsConsent = () => Boolean(getStoredConsent()?.preferences?.analytics);

export const openCookiePreferences = () => {
  window.dispatchEvent(new Event(OPEN_PREFERENCES_EVENT));
};

import { useEffect, useState } from 'react';
import { Cookie, Settings, X } from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  DEFAULT_PREFERENCES,
  OPEN_PREFERENCES_EVENT,
  OPTIONAL_STORAGE_IN_USE,
  PURPOSE_LABELS,
  getStoredConsent,
  saveConsent,
} from '../utils/cookieConsent';

const CookieConsent = () => {
  const [consent, setConsent] = useState(() => getStoredConsent());
  // Only show the consent banner when optional storage is actually used.
  const [showBanner, setShowBanner] = useState(() => OPTIONAL_STORAGE_IN_USE && !getStoredConsent());
  const [showModal, setShowModal] = useState(false);
  const [draft, setDraft] = useState(() => getStoredConsent()?.preferences || DEFAULT_PREFERENCES);

  useEffect(() => {
    const handleOpen = () => {
      setDraft(getStoredConsent()?.preferences || DEFAULT_PREFERENCES);
      setShowModal(true);
    };
    window.addEventListener(OPEN_PREFERENCES_EVENT, handleOpen);
    return () => window.removeEventListener(OPEN_PREFERENCES_EVENT, handleOpen);
  }, []);

  useEffect(() => {
    if (!showModal) return undefined;
    const handleKey = (event) => {
      if (event.key === 'Escape') setShowModal(false);
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [showModal]);

  const applyChoice = (preferences) => {
    const saved = saveConsent(preferences);
    setConsent(saved);
    setShowBanner(false);
    setShowModal(false);
  };

  const toggleDraft = (key) => {
    const meta = PURPOSE_LABELS[key];
    if (meta?.locked) return;
    setDraft((current) => ({ ...current, [key]: !current[key] }));
  };

  return (
    <>
      {showBanner && (
        <section
          aria-label="Cookie consent"
          className="fixed inset-x-0 bottom-0 z-[60] border-t border-gray-700 bg-dark-card/95 px-4 py-4 shadow-2xl backdrop-blur-xl sm:px-6"
        >
          <div className="mx-auto flex max-w-6xl flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <div className="flex items-start gap-3">
              <span className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-primary-blue/15 text-blue-300">
                <Cookie size={19} aria-hidden="true" />
              </span>
              <div>
                <p className="text-sm font-semibold text-white">Your privacy choices</p>
                <p className="mt-1 max-w-2xl text-xs leading-5 text-gray-400">
                  We use a sign-in session token and store your consent choice. Optional analytics and marketing
                  storage stay off unless you allow them. Read our{' '}
                  <Link to="/cookies" className="font-medium text-blue-300 underline hover:text-blue-200">
                    Cookie Policy
                  </Link>{' '}
                  and{' '}
                  <Link to="/privacy" className="font-medium text-blue-300 underline hover:text-blue-200">
                    Privacy Policy
                  </Link>
                  .
                </p>
              </div>
            </div>
            <div className="flex shrink-0 flex-col gap-2 sm:flex-row">
              <button
                type="button"
                onClick={() => applyChoice(DEFAULT_PREFERENCES)}
                className="rounded-lg border border-gray-600 px-4 py-2.5 text-sm font-medium text-gray-200 transition hover:bg-white/5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-400"
              >
                Reject optional
              </button>
              <button
                type="button"
                onClick={() => {
                  setDraft(consent?.preferences || DEFAULT_PREFERENCES);
                  setShowModal(true);
                }}
                className="inline-flex items-center justify-center gap-2 rounded-lg border border-gray-600 px-4 py-2.5 text-sm font-medium text-gray-200 transition hover:bg-white/5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-400"
              >
                <Settings size={15} aria-hidden="true" /> Customise
              </button>
              <button
                type="button"
                onClick={() => applyChoice({ functional: true, analytics: true, marketing: true })}
                className="btn-primary text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-300"
              >
                Accept all
              </button>
            </div>
          </div>
        </section>
      )}

      {showModal && (
        <div
          className="fixed inset-0 z-[70] flex items-center justify-center bg-black/70 p-4"
          role="presentation"
          onClick={(event) => {
            if (event.target === event.currentTarget) setShowModal(false);
          }}
        >
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="cookie-preferences-title"
            className="w-full max-w-lg rounded-2xl border border-gray-700 bg-dark-card p-6 shadow-2xl"
          >
            <div className="flex items-start justify-between gap-4">
              <div>
                <h2 id="cookie-preferences-title" className="text-xl font-bold text-white">
                  Cookie preferences
                </h2>
                <p className="mt-1 text-sm text-gray-400">
                  Choose which optional categories you allow. You can change this later from the footer.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowModal(false)}
                aria-label="Close cookie preferences"
                className="rounded-lg p-2 text-gray-400 hover:bg-white/10 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-400"
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>

            <fieldset className="mt-5 space-y-3">
              <legend className="sr-only">Cookie categories</legend>
              {Object.entries(PURPOSE_LABELS).map(([key, meta]) => {
                const checked = meta.locked ? true : Boolean(draft[key]);
                return (
                  <label
                    key={key}
                    htmlFor={`cookie-${key}`}
                    aria-label={meta.title}
                    className="flex cursor-pointer items-start gap-3 rounded-xl border border-gray-700 p-4 hover:bg-white/5"
                  >
                    <input
                      id={`cookie-${key}`}
                      type="checkbox"
                      checked={checked}
                      disabled={meta.locked}
                      onChange={() => toggleDraft(key)}
                      className="mt-1 h-4 w-4 accent-blue-500"
                    />
                    <span>
                      <span className="block text-sm font-semibold text-white">
                        {meta.title} {meta.locked && <span className="text-xs font-normal text-gray-500">(always on)</span>}
                      </span>
                      <span className="mt-0.5 block text-xs leading-5 text-gray-400">{meta.description}</span>
                    </span>
                  </label>
                );
              })}
            </fieldset>

            <p className="mt-4 text-xs text-gray-500">
              Last saved choice: {consent?.timestamp ? new Date(consent.timestamp).toLocaleString() : 'None yet'}.
              Policy version: {consent?.version || '1.0'}.
            </p>

            <div className="mt-5 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
              <button
                type="button"
                onClick={() => applyChoice(DEFAULT_PREFERENCES)}
                className="rounded-lg border border-gray-600 px-4 py-2.5 text-sm font-medium text-gray-200 hover:bg-white/5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-400"
              >
                Reject optional
              </button>
              <button
                type="button"
                onClick={() => applyChoice(draft)}
                className="btn-primary text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-300"
              >
                Save preferences
              </button>
            </div>
          </section>
        </div>
      )}
    </>
  );
};

export default CookieConsent;

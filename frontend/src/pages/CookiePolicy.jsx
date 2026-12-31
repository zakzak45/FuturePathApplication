import { Link } from 'react-router-dom';
import { ArrowLeft, Cookie } from 'lucide-react';
import usePageMeta from '../utils/usePageMeta';
import { openCookiePreferences } from '../utils/cookieConsent';

const CookiePolicy = () => {
  usePageMeta('Cookie Policy | FuturePath Applications', 'Which cookies and browser storage FuturePath uses, and how to manage consent.');

  return (
    <main id="main-content" className="min-h-screen bg-dark-bg px-4 py-10 sm:px-6">
      <div className="mx-auto max-w-3xl">
        <Link to="/" className="inline-flex items-center gap-2 text-sm text-gray-400 hover:text-white">
          <ArrowLeft size={16} aria-hidden="true" /> Back to FuturePath
        </Link>
        <div className="card mt-6">
          <Cookie className="mb-3 h-9 w-9 text-primary-blue" aria-hidden="true" />
          <h1 className="text-3xl font-bold text-white">Cookie Policy</h1>
          <p className="mt-2 text-xs text-gray-500">Last updated: 29 December 2026 · Policy version 1.0</p>

          <p className="mt-5 text-sm leading-6 text-gray-300">
            FuturePath sets no cookies and does not use advertising or analytics storage today. Our site uses
            browser storage that is needed for sign-in and to remember your privacy choice. Because only essential
            storage is used, no cookie consent banner is shown. Optional categories stay off and would only be used
            after you allow them.
          </p>

          <section className="mt-8">
            <h2 className="text-lg font-semibold text-white">Storage we use</h2>
            <div className="mt-3 overflow-x-auto">
              <table className="w-full min-w-[560px] border-collapse text-left text-sm">
                <thead>
                  <tr className="border-b border-gray-700 text-xs uppercase tracking-wide text-gray-400">
                    <th className="py-2 pr-4">Name</th>
                    <th className="py-2 pr-4">Type</th>
                    <th className="py-2 pr-4">Category</th>
                    <th className="py-2">Purpose</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-800 text-gray-300">
                  <tr>
                    <td className="py-3 pr-4 font-medium text-white">authToken</td>
                    <td className="py-3 pr-4">sessionStorage</td>
                    <td className="py-3 pr-4">Strictly necessary</td>
                    <td className="py-3">Keeps you signed in until you sign out or close the browser tab.</td>
                  </tr>
                  <tr>
                    <td className="py-3 pr-4 font-medium text-white">user</td>
                    <td className="py-3 pr-4">sessionStorage</td>
                    <td className="py-3 pr-4">Strictly necessary</td>
                    <td className="py-3">Shows your name and role while the tab is open.</td>
                  </tr>
                  <tr>
                    <td className="py-3 pr-4 font-medium text-white">futurepath_cookie_consent</td>
                    <td className="py-3 pr-4">localStorage</td>
                    <td className="py-3 pr-4">Strictly necessary</td>
                    <td className="py-3">Stores your cookie choices, the policy version and the time you chose.</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>

          <section className="mt-8">
            <h2 className="text-lg font-semibold text-white">Optional categories</h2>
            <p className="mt-2 text-sm leading-6 text-gray-300">
              Functional, analytics and marketing storage are not used today. If we add them later, they will only
              run after you allow that category. You can change or withdraw your choice at any time.
            </p>
          </section>

          <section className="mt-8">
            <h2 className="text-lg font-semibold text-white">Manage your choices</h2>
            <p className="mt-2 text-sm leading-6 text-gray-300">
              Open the preferences dialog to accept all, reject optional storage or choose categories.
            </p>
            <button type="button" onClick={openCookiePreferences} className="btn-primary mt-4 text-sm">
              Open cookie preferences
            </button>
          </section>

          <p className="mt-8 text-sm text-gray-400">
            See also our <Link to="/privacy" className="text-blue-300 underline hover:text-blue-200">Privacy Policy</Link>.
          </p>
        </div>
      </div>
    </main>
  );
};

export default CookiePolicy;

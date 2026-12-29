import { Link } from 'react-router-dom';
import { ArrowLeft, SearchX } from 'lucide-react';
import usePageMeta from '../utils/usePageMeta';

const NotFound = () => {
  usePageMeta('Page not found | FuturePath Applications', 'The page you requested could not be found.');

  return (
    <main id="main-content" className="flex min-h-screen flex-col items-center justify-center bg-dark-bg px-4 py-16 text-center">
      <SearchX className="h-12 w-12 text-primary-blue" aria-hidden="true" />
      <p className="mt-4 text-sm font-semibold uppercase tracking-[0.2em] text-blue-300">404</p>
      <h1 className="mt-2 text-3xl font-bold text-white">We could not find that page</h1>
      <p className="mt-3 max-w-md text-sm leading-6 text-gray-400">
        The link may be old or the address may have a typing mistake. Go back to the FuturePath home page.
      </p>
      <Link to="/" className="btn-primary mt-6 inline-flex items-center gap-2">
        <ArrowLeft size={16} aria-hidden="true" /> Back to home
      </Link>
    </main>
  );
};

export default NotFound;

import { Link } from 'react-router-dom';
import { ArrowRight, GraduationCap, Menu, X } from 'lucide-react';
import { useState } from 'react';

const Navbar = () => {
  const [menuOpen, setMenuOpen] = useState(false);

  return (
    <header className="relative z-50 border-b border-white/10 bg-dark-bg/90 backdrop-blur-xl">
      <nav className="mx-auto flex max-w-7xl items-center justify-between px-4 py-4 sm:px-6 lg:px-8" aria-label="Main navigation">
        <Link to="/" className="flex items-center gap-3" onClick={() => setMenuOpen(false)}>
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-primary-blue text-white shadow-lg shadow-blue-950/40">
            <GraduationCap size={23} aria-hidden="true" />
          </span>
          <span>
            <span className="block text-base font-bold tracking-tight text-white">FuturePath</span>
            <span className="block text-[11px] font-medium tracking-wide text-gray-400">APPLICATION SUPPORT</span>
          </span>
        </Link>

        <div className="hidden items-center gap-8 md:flex">
          <a className="text-sm text-gray-300 transition hover:text-white" href="#services">Our services</a>
          <a className="text-sm text-gray-300 transition hover:text-white" href="#how-it-works">How it works</a>
          <a className="text-sm text-gray-300 transition hover:text-white" href="#schools">For schools</a>
          <Link to="/login" className="text-sm font-medium text-gray-200 transition hover:text-white">Sign in</Link>
          <Link to="/register" className="inline-flex items-center gap-2 rounded-lg bg-primary-blue px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-blue-600">
            Get started <ArrowRight size={16} aria-hidden="true" />
          </Link>
        </div>

        <button
          type="button"
          className="rounded-lg p-2 text-gray-300 transition hover:bg-white/10 md:hidden"
          onClick={() => setMenuOpen((open) => !open)}
          aria-label={menuOpen ? 'Close navigation menu' : 'Open navigation menu'}
          aria-expanded={menuOpen}
        >
          {menuOpen ? <X size={21} /> : <Menu size={21} />}
        </button>

        {menuOpen && (
          <div className="absolute inset-x-0 top-full flex flex-col gap-1 border-b border-white/10 bg-dark-card p-4 shadow-xl md:hidden">
            <a className="rounded-lg px-3 py-2.5 text-sm text-gray-200 hover:bg-white/5" href="#services" onClick={() => setMenuOpen(false)}>Our services</a>
            <a className="rounded-lg px-3 py-2.5 text-sm text-gray-200 hover:bg-white/5" href="#how-it-works" onClick={() => setMenuOpen(false)}>How it works</a>
            <a className="rounded-lg px-3 py-2.5 text-sm text-gray-200 hover:bg-white/5" href="#schools" onClick={() => setMenuOpen(false)}>For schools</a>
            <Link className="mt-2 rounded-lg px-3 py-2.5 text-sm text-gray-200 hover:bg-white/5" to="/login" onClick={() => setMenuOpen(false)}>Sign in</Link>
            <Link className="mt-1 rounded-lg bg-primary-blue px-3 py-2.5 text-center text-sm font-semibold text-white" to="/register" onClick={() => setMenuOpen(false)}>Create an account</Link>
          </div>
        )}
      </nav>
    </header>
  );
};

export default Navbar;

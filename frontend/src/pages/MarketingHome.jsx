import {
  ArrowDown,
  ArrowRight,
  BookOpenCheck,
  Check,
  ClipboardList,
  GraduationCap,
  MessageCircle,
  School,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import usePageMeta from '../utils/usePageMeta';

const services = [
  {
    name: 'University applications',
    description: 'Get personal help preparing applications and choosing study options.',
    fee: 'R50 per university',
    icon: GraduationCap,
  },
  {
    name: 'TVET colleges',
    description: 'Get support with your college application and the steps to complete it.',
    fee: 'R40 per application',
    icon: BookOpenCheck,
  },
  {
    name: 'NSFAS guidance',
    description: 'Understand the application process and get help preparing your information.',
    fee: 'R40 per application',
    icon: ShieldCheck,
  },
  {
    name: 'CAO applications',
    description: 'Get help with a CAO application and your study choices.',
    fee: 'R60 per application',
    icon: ClipboardList,
  },
];

const steps = [
  {
    number: '01',
    title: 'Create your profile',
    description: 'Share your details once, then use them whenever you request support.',
  },
  {
    number: '02',
    title: 'Tell us what you need',
    description: 'Choose a service and send your study choices or questions to our team.',
  },
  {
    number: '03',
    title: 'Follow your progress',
    description: 'See request updates and messages from FuturePath in your student portal.',
  },
];

const benefits = [
  'One profile for your requests',
  'Clear, affordable assistance fees',
  'A real team to guide you',
  'Updates in your student portal',
];

const MarketingHome = () => {
  usePageMeta(
    'FuturePath Applications | Student application support',
    'FuturePath gives Grade 12 learners and prospective students affordable, personal support with university, TVET, NSFAS and CAO applications.',
  );

  return (
  <main id="main-content">
    <section className="relative isolate overflow-hidden">
      <div className="pointer-events-none absolute -right-36 -top-32 -z-10 h-[34rem] w-[34rem] rounded-full bg-blue-500/10 blur-3xl" />
      <div className="pointer-events-none absolute -left-40 bottom-0 -z-10 h-96 w-96 rounded-full bg-cyan-400/5 blur-3xl" />
      <div className="mx-auto grid max-w-7xl items-center gap-14 px-4 py-16 sm:px-6 sm:py-20 lg:grid-cols-[1.05fr_0.95fr] lg:px-8 lg:py-28">
        <div>
          <p className="inline-flex items-center gap-2 rounded-full border border-blue-300/20 bg-blue-300/10 px-3.5 py-2 text-xs font-semibold uppercase tracking-[0.16em] text-blue-200">
            <Sparkles size={14} aria-hidden="true" />
            Your next step starts here
          </p>
          <h1 className="mt-6 max-w-2xl text-4xl font-bold leading-[1.08] tracking-tight text-white sm:text-5xl lg:text-6xl">
            Make your next study application feel <span className="text-blue-400">easier.</span>
          </h1>
          <p className="mt-6 max-w-xl text-base leading-7 text-gray-300 sm:text-lg sm:leading-8">
            Tertiary applications can be hard to complete accurately and on time without clear guidance. FuturePath gives Grade 12 learners and prospective students affordable, personal support with university, TVET, NSFAS and CAO applications.
          </p>
          <div className="mt-8 flex flex-col gap-3 sm:flex-row">
            <Link to="/register" className="inline-flex items-center justify-center gap-2 rounded-lg bg-primary-blue px-5 py-3.5 text-sm font-semibold text-white shadow-lg shadow-blue-950/40 transition hover:bg-blue-600">
              Create your free profile <ArrowRight size={17} aria-hidden="true" />
            </Link>
            <a href="#how-it-works" className="inline-flex items-center justify-center gap-2 rounded-lg border border-white/15 px-5 py-3.5 text-sm font-semibold text-gray-100 transition hover:border-white/30 hover:bg-white/5">
              See how it works <ArrowDown size={16} aria-hidden="true" />
            </a>
          </div>
          <div className="mt-8 flex flex-wrap items-center gap-x-6 gap-y-3 text-sm text-gray-400">
            <a className="inline-flex items-center gap-2 transition hover:text-white" href="https://wa.me/27697570760">
              <MessageCircle size={16} aria-hidden="true" /> WhatsApp 069 757 0760
            </a>
            <a className="transition hover:text-white" href="tel:07297934313">Call 07297934313</a>
          </div>
        </div>

        <div className="relative mx-auto w-full max-w-lg">
          <div className="absolute -inset-4 rounded-[2rem] bg-gradient-to-br from-blue-500/20 via-transparent to-cyan-400/10 blur-xl" />
          <div className="relative rounded-3xl border border-white/10 bg-dark-card/90 p-5 shadow-2xl shadow-black/30 sm:p-7">
            <div className="flex items-start justify-between gap-4">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.16em] text-blue-300">A clearer process</p>
                <h2 className="mt-2 text-xl font-semibold text-white">Support that stays with you</h2>
              </div>
              <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-primary-blue/15 text-blue-300">
                <GraduationCap size={23} aria-hidden="true" />
              </span>
            </div>
            <div className="mt-7 space-y-3">
              {[
                ['Your profile', 'Your details in one place'],
                ['Your request', 'Tell us what kind of help you need'],
                ['Your progress', 'Follow updates from the FuturePath team'],
              ].map(([title, detail], index) => (
                <div key={title} className="flex items-center gap-4 rounded-xl border border-white/[0.07] bg-white/[0.03] p-4">
                  <span className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-sm font-semibold ${index === 2 ? 'bg-emerald-400/10 text-emerald-300' : 'bg-blue-400/10 text-blue-300'}`}>
                    {index === 2 ? <Check size={17} aria-hidden="true" /> : `0${index + 1}`}
                  </span>
                  <div>
                    <p className="text-sm font-semibold text-white">{title}</p>
                    <p className="mt-0.5 text-xs leading-5 text-gray-400">{detail}</p>
                  </div>
                </div>
              ))}
            </div>
            <div className="mt-5 flex items-center gap-3 rounded-xl bg-blue-400/[0.07] px-4 py-3.5">
              <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-400/10 text-blue-300">
                <MessageCircle size={18} aria-hidden="true" />
              </span>
              <p className="text-xs leading-5 text-gray-300">Friendly guidance, clear next steps, and your updates together.</p>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section id="services" className="scroll-mt-20 border-y border-white/[0.07] bg-white/[0.02]">
      <div className="mx-auto max-w-7xl px-4 py-16 sm:px-6 sm:py-20 lg:px-8">
        <div className="flex flex-col justify-between gap-5 sm:flex-row sm:items-end">
          <div className="max-w-2xl">
            <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-300">How we can help</p>
            <h2 className="mt-3 text-3xl font-bold tracking-tight text-white sm:text-4xl">The right support for your next step.</h2>
            <p className="mt-3 leading-7 text-gray-400">Choose the application assistance that fits your plans. We help you prepare and keep track of the process.</p>
          </div>
          <p className="text-xs leading-5 text-gray-500">FuturePath assistance fees are separate from institution application fees.</p>
        </div>

        <div className="mt-9 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {services.map(({ name, description, fee, icon: Icon }) => (
            <article key={name} className="group rounded-2xl border border-white/[0.08] bg-dark-card p-5 transition duration-200 hover:-translate-y-1 hover:border-blue-400/30 hover:shadow-xl hover:shadow-black/20">
              <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-blue-400/10 text-blue-300 transition group-hover:bg-blue-400/15">
                <Icon size={22} aria-hidden="true" />
              </span>
              <h3 className="mt-5 font-semibold text-white">{name}</h3>
              <p className="mt-2 min-h-[4.5rem] text-sm leading-6 text-gray-400">{description}</p>
              <p className="mt-5 border-t border-white/[0.07] pt-4 text-sm font-semibold text-blue-300">{fee}</p>
            </article>
          ))}
        </div>
      </div>
    </section>

    <section id="how-it-works" className="scroll-mt-20">
      <div className="mx-auto grid max-w-7xl gap-12 px-4 py-16 sm:px-6 sm:py-20 lg:grid-cols-[0.85fr_1.15fr] lg:px-8">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-300">Simple from the start</p>
          <h2 className="mt-3 text-3xl font-bold tracking-tight text-white sm:text-4xl">Less confusion. More confidence.</h2>
          <p className="mt-4 leading-7 text-gray-400">Getting help should be simple. Your student portal keeps your request and the team&apos;s response together, so you know what happens next.</p>
          <ul className="mt-6 space-y-3">
            {benefits.map((benefit) => (
              <li key={benefit} className="flex items-center gap-3 text-sm text-gray-300">
                <span className="flex h-5 w-5 items-center justify-center rounded-full bg-emerald-400/10 text-emerald-300"><Check size={13} aria-hidden="true" /></span>
                {benefit}
              </li>
            ))}
          </ul>
          <Link to="/register" className="mt-8 inline-flex items-center gap-2 text-sm font-semibold text-blue-300 transition hover:text-blue-200">
            Start with your profile <ArrowRight size={16} aria-hidden="true" />
          </Link>
        </div>

        <div className="grid gap-3 sm:grid-cols-3">
          {steps.map((step) => (
            <article key={step.number} className="rounded-2xl border border-white/[0.08] bg-dark-card p-5 sm:p-6">
              <p className="text-sm font-bold tracking-widest text-blue-300">{step.number}</p>
              <h3 className="mt-8 font-semibold text-white">{step.title}</h3>
              <p className="mt-2 text-sm leading-6 text-gray-400">{step.description}</p>
            </article>
          ))}
        </div>
      </div>
    </section>

    <section id="schools" className="scroll-mt-20 border-t border-white/[0.07] bg-gradient-to-r from-blue-950/50 via-dark-card to-dark-card">
      <div className="mx-auto flex max-w-7xl flex-col gap-7 px-4 py-12 sm:px-6 sm:py-16 md:flex-row md:items-center md:justify-between lg:px-8">
        <div className="flex max-w-2xl gap-4">
          <span className="hidden h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-blue-400/10 text-blue-300 sm:flex">
            <School size={24} aria-hidden="true" />
          </span>
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-300">For schools</p>
            <h2 className="mt-2 text-2xl font-bold text-white">Bring application support to your learners.</h2>
            <p className="mt-2 text-sm leading-6 text-gray-400">FuturePath offers full-day application-assistance sessions for schools at a fixed institutional rate. Contact us to discuss arrangements.</p>
          </div>
        </div>
        <a href="tel:0697570760" className="inline-flex shrink-0 items-center justify-center gap-2 rounded-lg border border-white/15 px-5 py-3 text-sm font-semibold text-white transition hover:border-blue-300/40 hover:bg-white/5">
          Talk to our team <ArrowRight size={16} aria-hidden="true" />
        </a>
      </div>
    </section>
  </main>
  );
};

export default MarketingHome;

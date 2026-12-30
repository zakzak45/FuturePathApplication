import { Link } from 'react-router-dom';
import { ArrowLeft, ShieldCheck } from 'lucide-react';
import usePageMeta from '../utils/usePageMeta';

const Section = ({ title, children }) => (
  <section className="mt-8">
    <h2 className="text-lg font-semibold text-white">{title}</h2>
    <div className="mt-2 space-y-3 text-sm leading-6 text-gray-300">{children}</div>
  </section>
);

const PrivacyPolicy = () => {
  usePageMeta('Privacy Policy | FuturePath Applications', 'How FuturePath collects, uses and protects your personal information.');

  return (
    <main id="main-content" className="min-h-screen bg-dark-bg px-4 py-10 sm:px-6">
      <div className="mx-auto max-w-3xl">
        <Link to="/" className="inline-flex items-center gap-2 text-sm text-gray-400 hover:text-white">
          <ArrowLeft size={16} aria-hidden="true" /> Back to FuturePath
        </Link>
        <div className="card mt-6">
          <ShieldCheck className="mb-3 h-9 w-9 text-primary-blue" aria-hidden="true" />
          <h1 className="text-3xl font-bold text-white">Privacy Policy</h1>
          <p className="mt-2 text-xs text-gray-500">Last updated: 29 December 2026</p>

          <Section title="Who we are">
            <p>
              FuturePath Applications helps prospective students prepare and track university, TVET, NSFAS and CAO
              applications. FuturePath is the responsible party for personal information under the Protection of
              Personal Information Act (POPIA).
            </p>
          </Section>

          <Section title="Information we collect">
            <ul className="list-disc space-y-1.5 pl-5">
              <li>Identity details: full name, email address, cellphone number, ID or passport number.</li>
              <li>Study details: school, grade level, province, residential address and parent or guardian contact.</li>
              <li>Application content: service type, institution and course choices, subject marks and notes.</li>
              <li>Documents you upload, such as academic records and supporting documents.</li>
              <li>Account and security data: hashed password, sign-in timestamps and active sessions.</li>
            </ul>
          </Section>

          <Section title="Why we use it">
            <p>
              We use your information to create and manage your account, prepare and track your requests, review
              uploaded documents, process payments and send you updates about your requests. We do not sell your
              personal information.
            </p>
          </Section>

          <Section title="How we protect it">
            <p>
              Passwords are stored as BCrypt hashes. Sign-in sessions use random tokens stored only as hashes on the
              server. Access to student records and documents is checked on the server for each request. Uploaded
              documents are limited to PDF, PNG and JPEG files with verified file signatures.
            </p>
          </Section>

          <Section title="Sharing">
            <p>
              Your information is used by the FuturePath team to provide the service you requested. Payment processing
              is handled by Stripe. Account verification, password reset and update emails are sent by our configured email provider. We share data
              only where needed to deliver the service or where the law requires it.
            </p>
          </Section>

          <Section title="Retention and your rights">
            <p>
              We keep personal information only as long as needed for the service and legal obligations. You may ask
              to access, correct or delete your personal information, or object to processing, by contacting the
              FuturePath team. You may also lodge a complaint with the Information Regulator of South Africa.
            </p>
          </Section>

          <Section title="Cookies and local storage">
            <p>
              See our <Link to="/cookies" className="text-blue-300 underline hover:text-blue-200">Cookie Policy</Link>{' '}
              for the storage we use and how to change your consent choices.
            </p>
          </Section>

          <Section title="Contact">
            <p>
              WhatsApp: <a className="text-blue-300 underline" href="https://wa.me/27697570760">069 757 0760</a>.
              Call: <a className="text-blue-300 underline" href="tel:07297934313">072 979 3431</a>. Email:
              no-reply@futurepath.co.za.
            </p>
          </Section>
        </div>
      </div>
    </main>
  );
};

export default PrivacyPolicy;

import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import StudentDashboard from './StudentDashboard';
import {
  applicationRequestAPI,
  institutionAPI,
  studentAPI,
  studentDocumentAPI,
} from '../services/api';

vi.mock('../services/api', () => ({
  applicationRequestAPI: {
    getByStudentId: vi.fn(),
    create: vi.fn(),
  },
  authAPI: {
    logout: vi.fn(),
  },
  institutionAPI: {
    getAll: vi.fn(),
    getNsfas: vi.fn(),
  },
  studentAPI: {
    getById: vi.fn(),
    update: vi.fn(),
  },
  studentDocumentAPI: {
    getByStudentId: vi.fn(),
    upload: vi.fn(),
    download: vi.fn(),
  },
}));

vi.mock('../utils/auth', () => ({
  clearSession: vi.fn(),
  getStoredUser: () => ({
    studentId: 7,
    name: 'Casey Student',
    email: 'casey@example.test',
    role: 'STUDENT',
  }),
  hasValidSession: () => true,
}));

vi.mock('../utils/usePageMeta', () => ({ default: vi.fn() }));

const profile = {
  firstName: 'Casey',
  lastName: 'Student',
  idNumber: 'ID-700',
  email: 'casey@example.test',
  phoneNumber: '0712345678',
  gradeLevel: 'Grade 12',
};

const institutions = [
  { id: 10, name: 'Public University', type: 'UNIVERSITY' },
  { id: 11, name: 'Technology University', type: 'UNIVERSITY_OF_TECHNOLOGY' },
  { id: 12, name: 'Public TVET College', type: 'PUBLIC_TVET_COLLEGE' },
  { id: 13, name: 'Private Institution', type: 'PRIVATE_HIGHER_EDUCATION_INSTITUTION' },
  { id: 14, name: 'Unclassified TVET College', type: 'TVET_COLLEGE' },
  { id: 15, name: 'Private College', type: 'PRIVATE_COLLEGE' },
];

const renderDashboard = () => render(
  <MemoryRouter>
    <StudentDashboard />
  </MemoryRouter>,
);

describe('StudentDashboard application requests', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    studentAPI.getById.mockResolvedValue({ data: profile });
    applicationRequestAPI.getByStudentId.mockResolvedValue({ data: [] });
    institutionAPI.getAll.mockResolvedValue({ data: institutions });
    institutionAPI.getNsfas.mockResolvedValue({ data: { cycles: [] } });
    studentDocumentAPI.getByStudentId.mockResolvedValue({ data: [] });
    applicationRequestAPI.create.mockResolvedValue({
      data: { id: 1, referenceNumber: 'FP12345678', serviceType: 'NSFAS_GUIDANCE' },
    });
  });

  it('shows official and historical NSFAS dates plus unannounced intake dates', async () => {
    institutionAPI.getNsfas.mockResolvedValueOnce({
      data: {
        officialWebsiteUrl: 'https://www.nsfas.org.za/',
        applicationPortalUrl: 'https://my.nsfas.org.za/',
        informationMessage: 'Check the current eligibility requirements.',
        unannouncedIntakeYear: 2028,
        cycles: [
          {
            id: 1,
            cycleName: '2027 funding applications',
            applicationYear: 2026,
            intakeYear: 2027,
            displayOpeningDate: '2026-09-18',
            displayClosingDate: '2026-10-31',
            expected: false,
            status: 'CLOSED',
            lastVerifiedAt: '2027-01-02',
          },
          {
            id: 2,
            cycleName: '2026 funding applications',
            applicationYear: 2025,
            intakeYear: 2026,
            displayOpeningDate: '2025-09-16',
            displayClosingDate: '2025-11-15',
            expected: false,
            status: 'CLOSED',
            lastVerifiedAt: '2025-08-20',
          },
        ],
      },
    });

    renderDashboard();

    expect(await screen.findByText('2027 funding applications')).toBeInTheDocument();
    expect(screen.getByText('18 September 2026')).toBeInTheDocument();
    expect(screen.getByText('31 October 2026')).toBeInTheDocument();
    expect(screen.getByText('Academic year 2028')).toBeInTheDocument();
    expect(screen.getAllByText('Not yet announced')).toHaveLength(2);
    expect(screen.getAllByText('Historical application window.')).toHaveLength(2);
    expect(screen.getByRole('link', { name: /nsfas official website/i })).toHaveAttribute('target', '_blank');
    const applicationLink = screen.getByRole('link', { name: /nsfas application portal/i });
    expect(applicationLink).toHaveAttribute('href', 'https://my.nsfas.org.za/');
    expect(applicationLink).toHaveAttribute('target', '_blank');
    expect(applicationLink).toHaveAttribute('rel', 'noopener noreferrer');
    expect(screen.queryByText(/expected dates, based on 2026/i)).not.toBeInTheDocument();
  });

  it('submits NSFAS guidance through the existing request flow and shows backend errors in the form', async () => {
    renderDashboard();

    fireEvent.click(await screen.findByRole('button', { name: /request nsfas guidance/i }));
    const dialog = await screen.findByRole('dialog', { name: /request assistance/i });
    fireEvent.click(within(dialog).getByRole('button', { name: /review request/i }));
    expect(await within(dialog).findByText(/does not submit an application to nsfas/i)).toBeInTheDocument();

    applicationRequestAPI.create.mockRejectedValueOnce({
      response: { data: { message: 'NSFAS request could not be saved.' } },
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /submit request/i }));
    expect(await within(dialog).findByRole('alert')).toHaveTextContent('NSFAS request could not be saved.');

    applicationRequestAPI.create.mockResolvedValueOnce({
      data: { id: 2, referenceNumber: 'FP87654321', serviceType: 'NSFAS_GUIDANCE' },
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /submit request/i }));
    await waitFor(() => expect(applicationRequestAPI.create).toHaveBeenCalledTimes(2));
    expect(applicationRequestAPI.create).toHaveBeenLastCalledWith(expect.objectContaining({
      studentId: 7,
      serviceType: 'NSFAS_GUIDANCE',
      institutionId: null,
      institutionPreferenceIds: [],
      courseChoice1: '',
      courseChoice2: '',
      courseChoice3: '',
    }));
    expect(await screen.findByRole('status')).toHaveTextContent(/request has been sent to futurepath/i);
  });

  it('filters private institutions and lets students type three distinct course preferences in order', async () => {
    renderDashboard();

    fireEvent.click(await screen.findByRole('button', { name: /new request/i }));
    const dialog = await screen.findByRole('dialog', { name: /request assistance/i });
    const institutionSelect = within(dialog).getByLabelText(/public university/i);
    expect(within(institutionSelect).queryByRole('option', { name: 'Private Institution' })).not.toBeInTheDocument();
    fireEvent.change(institutionSelect, { target: { value: '10' } });

    const mostPreferred = within(dialog).getByLabelText('1. Most preferred');
    const secondPreference = within(dialog).getByLabelText('2. Second preference');
    const thirdPreference = within(dialog).getByLabelText('3. Third preference');
    fireEvent.change(mostPreferred, { target: { value: ' Accounting ' } });
    fireEvent.change(secondPreference, { target: { value: 'Biology' } });
    fireEvent.change(thirdPreference, { target: { value: 'Computer Science' } });
    fireEvent.click(within(dialog).getByRole('button', { name: /review request/i }));

    expect(await within(dialog).findByText('Accounting')).toBeInTheDocument();
    expect(within(dialog).getByText('Biology')).toBeInTheDocument();
    expect(within(dialog).getByText('Computer Science')).toBeInTheDocument();

    fireEvent.click(within(dialog).getByRole('button', { name: /back to details/i }));
    fireEvent.change(within(dialog).getByLabelText('2. Second preference'), {
      target: { value: 'Economics' },
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /review request/i }));
    fireEvent.click(within(dialog).getByRole('button', { name: /submit request/i }));

    await waitFor(() => expect(applicationRequestAPI.create).toHaveBeenCalledWith(expect.objectContaining({
      studentId: 7,
      institutionId: 10,
      institutionPreferenceIds: [10],
      courseChoice1: 'Accounting',
      courseChoice2: 'Economics',
      courseChoice3: 'Computer Science',
    })));
    expect(applicationRequestAPI.create.mock.calls.at(-1)[0]).not.toHaveProperty('coursePreferenceIds');
    expect(await screen.findByRole('status')).toHaveTextContent(/request has been sent to futurepath/i);
  });

  it('blocks review when course preference names are duplicated regardless of case', async () => {
    renderDashboard();

    fireEvent.click(await screen.findByRole('button', { name: /new request/i }));
    const dialog = await screen.findByRole('dialog', { name: /request assistance/i });
    fireEvent.change(within(dialog).getByLabelText(/public university/i), {
      target: { value: '10' },
    });
    fireEvent.change(within(dialog).getByLabelText('1. Most preferred'), {
      target: { value: 'Computer Science' },
    });
    fireEvent.change(within(dialog).getByLabelText('2. Second preference'), {
      target: { value: ' computer science ' },
    });
    fireEvent.change(within(dialog).getByLabelText('3. Third preference'), {
      target: { value: 'Accounting' },
    });

    expect(within(dialog).getByRole('alert')).toHaveTextContent(/three different course names/i);
    expect(within(dialog).getByRole('button', { name: /review request/i })).toBeDisabled();
  });

  it('offers only explicitly classified public TVET colleges in the TVET request workflow', async () => {
    renderDashboard();

    fireEvent.click(await screen.findByRole('button', { name: /new request/i }));
    const dialog = await screen.findByRole('dialog', { name: /request assistance/i });
    fireEvent.change(within(dialog).getByLabelText(/what do you need help with/i), {
      target: { value: 'TVET_APPLICATION' },
    });

    const collegeSelect = within(dialog).getByLabelText(/public tvet college/i);
    expect(within(collegeSelect).getByRole('option', { name: 'Public TVET College' })).toBeInTheDocument();
    expect(within(collegeSelect).queryByRole('option', { name: 'Unclassified TVET College' })).not.toBeInTheDocument();
    expect(within(collegeSelect).queryByRole('option', { name: 'Private College' })).not.toBeInTheDocument();
  });

  it('prevents repeat submission while the request is in progress', async () => {
    let resolveCreate;
    applicationRequestAPI.create.mockReturnValueOnce(new Promise((resolve) => {
      resolveCreate = resolve;
    }));
    renderDashboard();

    fireEvent.click(await screen.findByRole('button', { name: /request nsfas guidance/i }));
    const dialog = await screen.findByRole('dialog', { name: /request assistance/i });
    fireEvent.click(within(dialog).getByRole('button', { name: /review request/i }));
    const submitButton = within(dialog).getByRole('button', { name: /submit request/i });
    fireEvent.click(submitButton);

    await waitFor(() => expect(applicationRequestAPI.create).toHaveBeenCalledTimes(1));
    expect(submitButton).toBeDisabled();
    fireEvent.click(submitButton);
    expect(applicationRequestAPI.create).toHaveBeenCalledTimes(1);

    resolveCreate({
      data: { id: 3, referenceNumber: 'FP11223344', serviceType: 'NSFAS_GUIDANCE' },
    });
    expect(await screen.findByRole('status')).toHaveTextContent(/request has been sent to futurepath/i);
  });
});

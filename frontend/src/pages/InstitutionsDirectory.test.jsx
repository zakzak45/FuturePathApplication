import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import InstitutionsDirectory from './InstitutionsDirectory';
import { institutionAPI } from '../services/api';

vi.mock('../services/api', () => ({
  authAPI: { logout: vi.fn() },
  institutionAPI: {
    getDirectory: vi.fn(),
  },
}));

vi.mock('../utils/auth', () => ({
  clearSession: vi.fn(),
  getStoredUser: () => ({ name: 'Student', role: 'STUDENT' }),
}));

vi.mock('../utils/usePageMeta', () => ({ default: vi.fn() }));

const directoryResponse = {
  content: [
    {
      id: 1,
      name: 'University of Johannesburg',
      type: 'UNIVERSITY',
      province: 'Gauteng',
      city: 'Johannesburg',
      websiteUrl: 'https://www.uj.ac.za/',
      applicationUrl: 'https://www.uj.ac.za/admission-aid/apply/',
      officialAdmissionsUrl: 'https://www.uj.ac.za/admission-aid/undergraduate/',
      cycles: [{
        id: 2,
        applicationYear: 2026,
        displayApplicationYear: 2026,
        intakeYear: 2027,
        cycleName: 'Undergraduate applications',
        openingDate: '2026-04-01',
        closingDate: '2026-10-31',
        displayOpeningDate: '2026-04-01',
        displayClosingDate: '2026-10-31',
        expected: false,
        status: 'CLOSED',
        lastVerifiedAt: '2026-04-01',
        officialSourceUrl: 'https://www.uj.ac.za/admission-aid/undergraduate/',
      }],
      relevantCycle: null,
    },
    {
      id: 2,
      name: 'University of the Witwatersrand',
      type: 'UNIVERSITY',
      province: 'Gauteng',
      city: 'Johannesburg',
      websiteUrl: 'https://www.wits.ac.za/',
      applicationUrl: 'https://www.wits.ac.za/applications/',
      applicationPortalName: 'Wits online application',
      officialAdmissionsUrl: 'https://www.wits.ac.za/undergraduate/apply-to-wits/',
      cycles: [{
        id: 3,
        applicationYear: 2027,
        displayApplicationYear: 2027,
        intakeYear: 2028,
        cycleName: 'Undergraduate applications',
        openingDate: '2027-03-01',
        closingDate: null,
        displayOpeningDate: '2027-03-01',
        displayClosingDate: null,
        expected: false,
        status: 'UPCOMING',
        lastVerifiedAt: '2027-01-02',
        officialSourceUrl: 'https://www.wits.ac.za/undergraduate/apply-to-wits/',
      }],
      relevantCycle: {
        id: 3,
        applicationYear: 2027,
        displayApplicationYear: 2027,
        intakeYear: 2028,
        cycleName: 'Undergraduate applications',
        openingDate: '2027-03-01',
        closingDate: null,
        displayOpeningDate: '2027-03-01',
        displayClosingDate: null,
        expected: false,
        status: 'UPCOMING',
        lastVerifiedAt: '2027-01-02',
        officialSourceUrl: 'https://www.wits.ac.za/undergraduate/apply-to-wits/',
      },
    },
  ],
  page: 0,
  size: 12,
  totalElements: 2,
  totalPages: 1,
  totalInstitutions: 2,
  openCount: 0,
  openingSoonCount: 0,
  closedCount: 0,
  availableIntakeYears: [2027, 2028],
  targetIntakeYear: 2028,
};

const renderPage = () => render(
  <MemoryRouter>
    <InstitutionsDirectory />
  </MemoryRouter>,
);

describe('InstitutionsDirectory', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    institutionAPI.getDirectory.mockResolvedValue({ data: directoryResponse });
  });

  it('shows official dates, historical cycles, direct applications and unannounced deadlines', async () => {
    renderPage();

    expect(await screen.findByRole('heading', { name: 'Institutions & Colleges' })).toBeInTheDocument();
    expect(await screen.findByRole('heading', { name: 'University of Johannesburg' })).toBeInTheDocument();
    expect(await screen.findByRole('heading', { name: 'University of the Witwatersrand' })).toBeInTheDocument();
    expect(screen.getAllByText('Johannesburg, Gauteng')).toHaveLength(2);
    expect(screen.getByText('Intake 2028')).toBeInTheDocument();
    expect(screen.getByText('1 March 2027')).toBeInTheDocument();
    expect(screen.getAllByText('Not yet announced')).toHaveLength(3);
    expect(screen.getByText('Verified 2 January 2027')).toBeInTheDocument();
    expect(institutionAPI.getDirectory).toHaveBeenCalledWith(expect.objectContaining({ page: 0, size: 12 }));

    fireEvent.click(screen.getByText('View 1 other application cycle'));
    expect(screen.getByText(/Application year 2026 · Intake 2027/)).toBeInTheDocument();
    expect(screen.getByText('1 April 2026')).toBeInTheDocument();
    expect(screen.getByText('31 October 2026')).toBeInTheDocument();
    expect(screen.getByText('Historical application window.')).toBeInTheDocument();

    const applicationLink = screen.getByRole('link', { name: /apply via wits online application/i });
    expect(applicationLink).toHaveAttribute('href', 'https://www.wits.ac.za/applications/');
    expect(applicationLink).toHaveAttribute('target', '_blank');
    expect(applicationLink).toHaveAttribute('rel', 'noopener noreferrer');
    const websiteLinks = screen.getAllByRole('link', { name: /visit official website/i });
    expect(websiteLinks).toHaveLength(2);
    expect(websiteLinks[0]).toHaveAttribute('target', '_blank');
    expect(websiteLinks[0]).toHaveAttribute('rel', 'noopener noreferrer');
    const sourceLink = screen.getAllByRole('link', { name: /official date source/i })[1];
    expect(sourceLink).toHaveAttribute(
      'href',
      'https://www.wits.ac.za/undergraduate/apply-to-wits/',
    );
  });

  it('sends search and status filters to the server and offers known and target intake years', async () => {
    renderPage();
    await screen.findByRole('heading', { name: 'University of Johannesburg' });

    fireEvent.change(screen.getByRole('searchbox', { name: /search institutions by name, code, city or province/i }), {
      target: { value: 'Cape' },
    });
    await waitFor(() => expect(institutionAPI.getDirectory).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'Cape', page: 0, size: 12 }),
    ));

    fireEvent.change(screen.getByLabelText('Application status'), { target: { value: 'OPEN' } });
    await waitFor(() => expect(institutionAPI.getDirectory).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'Cape', status: 'OPEN', page: 0, size: 12 }),
    ));

    const intakeYear = screen.getByLabelText('Intake year');
    expect(intakeYear.querySelectorAll('option')).toHaveLength(3);
    expect(intakeYear).toHaveTextContent('2027');
    expect(intakeYear).toHaveTextContent('2028');
    fireEvent.change(intakeYear, { target: { value: '2027' } });
    await waitFor(() => expect(institutionAPI.getDirectory).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'Cape', status: 'OPEN', intakeYear: '2027', page: 0, size: 12 }),
    ));

    fireEvent.change(screen.getByLabelText('Institution type'), { target: { value: 'TVET_COLLEGE' } });
    fireEvent.change(screen.getByLabelText('Province'), { target: { value: 'Gauteng' } });
    await waitFor(() => expect(institutionAPI.getDirectory).toHaveBeenLastCalledWith(
      expect.objectContaining({
        q: 'Cape',
        type: 'TVET_COLLEGE',
        province: 'Gauteng',
        status: 'OPEN',
        intakeYear: '2027',
        page: 0,
        size: 12,
      }),
    ));

    fireEvent.click(screen.getByRole('button', { name: 'Clear filters' }));
    await waitFor(() => expect(institutionAPI.getDirectory).toHaveBeenLastCalledWith({
      page: 0,
      size: 12,
    }));
  });
});

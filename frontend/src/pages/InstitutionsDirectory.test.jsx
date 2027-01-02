import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import InstitutionsDirectory from './InstitutionsDirectory';
import { institutionAPI } from '../services/api';

vi.mock('../services/api', () => ({
  authAPI: { logout: vi.fn() },
  institutionAPI: {
    getDirectory: vi.fn(),
    getNsfas: vi.fn(),
  },
}));

vi.mock('../utils/auth', () => ({
  clearSession: vi.fn(),
  getStoredUser: () => ({ name: 'Student', role: 'STUDENT' }),
}));

vi.mock('../utils/usePageMeta', () => ({ default: vi.fn() }));

const directoryResponse = {
  content: [{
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
      displayApplicationYear: 2027,
      intakeYear: 2027,
      cycleName: 'Undergraduate applications',
      openingDate: '2026-04-01',
      closingDate: '2026-10-31',
      displayOpeningDate: '2027-04-01',
      displayClosingDate: '2027-10-31',
      expected: true,
      status: 'EXPECTED_UPCOMING',
      officialSourceUrl: 'https://www.uj.ac.za/admission-aid/undergraduate/',
    }],
    relevantCycle: {
      id: 2,
      applicationYear: 2026,
      displayApplicationYear: 2027,
      intakeYear: 2027,
      cycleName: 'Undergraduate applications',
      openingDate: '2026-04-01',
      closingDate: '2026-10-31',
      displayOpeningDate: '2027-04-01',
      displayClosingDate: '2027-10-31',
      expected: true,
      status: 'EXPECTED_UPCOMING',
      officialSourceUrl: 'https://www.uj.ac.za/admission-aid/undergraduate/',
    },
  }],
  page: 0,
  size: 12,
  totalElements: 1,
  totalPages: 1,
  totalInstitutions: 1,
  openCount: 0,
  openingSoonCount: 0,
  closedCount: 0,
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
    institutionAPI.getNsfas.mockResolvedValue({
      data: {
        officialWebsiteUrl: 'https://www.nsfas.org.za/',
        applicationPortalUrl: 'https://my.nsfas.org.za/Application/selfservice.jsp',
        informationMessage: 'Check the official eligibility requirements.',
        cycles: [],
      },
    });
  });

  it('loads the directory without depending on a completed student profile and labels projected dates', async () => {
    renderPage();

    expect(await screen.findByRole('heading', { name: 'Institutions & Colleges' })).toBeInTheDocument();
    expect(await screen.findByRole('heading', { name: 'University of Johannesburg' })).toBeInTheDocument();
    expect(screen.getByText('Expected dates, based on 2026. Confirm dates on the official website.')).toBeInTheDocument();
    expect(screen.getByText(/Application year 2027 · Intake 2027/)).toBeInTheDocument();
    expect(institutionAPI.getDirectory).toHaveBeenCalledWith(expect.objectContaining({ page: 0, size: 12 }));

    const applyLink = screen.getByRole('link', { name: /apply on official portal/i });
    expect(applyLink).toHaveAttribute('target', '_blank');
    expect(applyLink).toHaveAttribute('rel', 'noopener noreferrer');
  });

  it('sends search and status filters to the server', async () => {
    renderPage();
    await screen.findByRole('heading', { name: 'University of Johannesburg' });

    fireEvent.change(screen.getByRole('searchbox', { name: /search by institution name/i }), {
      target: { value: 'Cape' },
    });
    await waitFor(() => expect(institutionAPI.getDirectory).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'Cape', page: 0, size: 12 }),
    ));

    fireEvent.change(screen.getByLabelText('Application status'), { target: { value: 'OPEN' } });
    await waitFor(() => expect(institutionAPI.getDirectory).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'Cape', status: 'OPEN', page: 0, size: 12 }),
    ));
  });
});

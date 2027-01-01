import { describe, it, expect } from 'vitest';
import {
  parseAdmissionsCalendarDate,
  publicTvetAdmissions2027,
  universityAdmissions2027,
} from './admissionsCalendar2027.js';

describe('admissions calendars', () => {
  it('lists all public universities and TVET colleges with dates and website links', () => {
    expect(universityAdmissions2027.length).toBe(26);
    expect(publicTvetAdmissions2027.length).toBe(50);

    for (const institutions of [universityAdmissions2027, publicTvetAdmissions2027]) {
      expect(new Set(institutions.map(({ name }) => name)).size).toBe(institutions.length);
      for (const institution of institutions) {
        expect(institution.opens).toBeTruthy();
        expect(institution.closes).toBeTruthy();
        expect(institution.website).toMatch(/^https:\/\//);
        expect(parseAdmissionsCalendarDate(institution.closes)).not.toBeNull();
      }
    }
  });

  it('converts exact dates and leaves month-only opening windows unset', () => {
    expect(parseAdmissionsCalendarDate('11 May 2026')).toBe('2026-05-11');
    expect(parseAdmissionsCalendarDate('30 September 2026 (main national deadline)')).toBe('2026-09-30');
    expect(parseAdmissionsCalendarDate('September 2026 (national application window)')).toBeNull();
  });
});

import { describe, it, expect } from 'vitest';
import {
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
      }
    }
  });
});

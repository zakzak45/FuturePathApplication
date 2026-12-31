import { describe, it, expect } from 'vitest';
import { availabilityLabel, availabilityStyle, formatApplicationDate } from './StudentDashboard';

describe('application availability display helpers', () => {
  it('uses clear restrained status labels and styles', () => {
    expect(availabilityLabel.OPEN).toBe('Applications open');
    expect(availabilityLabel.DUE_TODAY).toBe('Due today');
    expect(availabilityLabel.UPCOMING).toBe('Upcoming');
    expect(availabilityLabel.UNVERIFIED).toBe('Dates not confirmed');
    expect(availabilityStyle.OPEN).toBeTruthy();
    expect(availabilityStyle.DUE_TODAY).toBeTruthy();
  });

  it('formats date-only deadlines without timezone shifts', () => {
    expect(formatApplicationDate('2027-09-30')).toBe('30 Sep 2027');
    expect(formatApplicationDate('2027-03-31', '12:00:00')).toBe('31 Mar 2027, 12:00');
    expect(formatApplicationDate(null)).toBe('Not set');
  });
});

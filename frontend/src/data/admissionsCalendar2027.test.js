import assert from 'node:assert/strict';
import test from 'node:test';
import {
  publicTvetAdmissions2027,
  universityAdmissions2027,
} from './admissionsCalendar2027.js';

test('lists all public universities and TVET colleges with dates and website links', () => {
  assert.equal(universityAdmissions2027.length, 26);
  assert.equal(publicTvetAdmissions2027.length, 50);

  for (const institutions of [universityAdmissions2027, publicTvetAdmissions2027]) {
    assert.equal(new Set(institutions.map(({ name }) => name)).size, institutions.length);
    for (const institution of institutions) {
      assert.ok(institution.opens, `${institution.name} has an opening date`);
      assert.ok(institution.closes, `${institution.name} has a closing date`);
      assert.match(institution.website, /^https:\/\//, `${institution.name} links to its website`);
    }
  }
});

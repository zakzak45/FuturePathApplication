import assert from 'node:assert/strict';
import test from 'node:test';
import {
  calculateGeneralAps,
  calculateInstitutionAps,
  getCourseEligibilityStatus,
  getGeneralApsInputError,
  isCoursePotentialMatch,
} from './aps.js';

const university = {
  apsRulesVerified: true,
  apsSubjectsToCount: 2,
  lifeOrientationCounts: false,
  apsMarkBands: [
    { minimumMark: 0, maximumMark: 49, points: 1 },
    { minimumMark: 50, maximumMark: 100, points: 2 },
  ],
};

const wits = {
  code: 'WITS',
  apsRulesVerified: true,
  apsSubjectsToCount: 7,
  lifeOrientationCounts: true,
  apsMarkBands: [
    { minimumMark: 0, maximumMark: 39, points: 0 },
    { minimumMark: 40, maximumMark: 49, points: 3 },
    { minimumMark: 50, maximumMark: 59, points: 4 },
    { minimumMark: 60, maximumMark: 69, points: 5 },
    { minimumMark: 70, maximumMark: 79, points: 6 },
    { minimumMark: 80, maximumMark: 89, points: 7 },
    { minimumMark: 90, maximumMark: 100, points: 8 },
  ],
};

test('calculates a general APS from the best six marked subjects and excludes Life Orientation', () => {
  const result = calculateGeneralAps([
    { name: 'English', mark: '95', isLifeOrientation: false },
    { name: 'Mathematics', mark: '80', isLifeOrientation: false },
    { name: 'Biology', mark: '70', isLifeOrientation: false },
    { name: 'History', mark: '60', isLifeOrientation: false },
    { name: 'Geography', mark: '50', isLifeOrientation: false },
    { name: 'Drama', mark: '40', isLifeOrientation: false },
    { name: 'Life Orientation', mark: '100', isLifeOrientation: true },
    { name: 'Accounting', mark: '30', isLifeOrientation: false },
  ]);

  assert.equal(result.total, 32);
  assert.equal(result.subjects.length, 6);
  assert.equal(result.subjects.some((subject) => subject.isLifeOrientation), false);
});

test('reports incomplete, duplicate, and invalid APS entries instead of silently omitting them', () => {
  const fiveSubjects = [
    { name: 'English', mark: '80' },
    { name: 'Mathematics', mark: '70' },
    { name: 'Biology', mark: '60' },
    { name: 'History', mark: '50' },
    { name: 'Geography', mark: '40' },
  ];
  assert.match(getGeneralApsInputError(fiveSubjects), /at least 6 NSC subjects/);
  assert.match(getGeneralApsInputError([
    ...fiveSubjects,
    { name: 'Drama', mark: '' },
  ]), /both a subject name and mark/);
  assert.match(getGeneralApsInputError([
    ...fiveSubjects,
    { name: 'English', mark: '30' },
  ]), /each subject only once/);
  assert.match(getGeneralApsInputError([
    ...fiveSubjects,
    { name: 'Drama', mark: '101' },
  ]), /whole numbers from 0 to 100/);
});

test('excludes Life Orientation from the institution APS', () => {
  const result = calculateInstitutionAps(university, [
    { name: 'English', mark: '80', isLifeOrientation: false },
    { name: 'Mathematics', mark: '60', isLifeOrientation: false },
    { name: 'Life Orientation', mark: '100', isLifeOrientation: true },
    { name: 'History', mark: '70', isLifeOrientation: false },
  ]);

  assert.equal(result.total, 4);
  assert.deepEqual(result.subjects.map((subject) => subject.name), ['English', 'Mathematics']);
  assert.equal(calculateInstitutionAps({
    ...university,
    lifeOrientationCounts: undefined,
  }, [
    { name: 'English', mark: '80' },
    { name: 'Mathematics', mark: '60' },
  ]).total, 4);
});

test('excludes Life Orientation from institutional APS while applying subject-specific scoring', () => {
  const subjects = [
    { name: 'English Home Language', mark: '60', isLifeOrientation: false },
    { name: 'Mathematics', mark: '60', isLifeOrientation: false },
    { name: 'Science', mark: '90', isLifeOrientation: false },
    { name: 'History', mark: '90', isLifeOrientation: false },
    { name: 'Geography', mark: '90', isLifeOrientation: false },
    { name: 'Biology', mark: '90', isLifeOrientation: false },
    { name: 'Accounting', mark: '90', isLifeOrientation: false },
    { name: 'Economics', mark: '90', isLifeOrientation: false },
    { name: 'Drama', mark: '90', isLifeOrientation: false },
    { name: 'Life Orientation', mark: '100', isLifeOrientation: true },
  ];

  const aps = calculateInstitutionAps(wits, subjects);
  assert.equal(aps.total, 56);
  assert.equal(aps.subjects.some((subject) => subject.isLifeOrientation), false);
  assert.equal(calculateInstitutionAps(wits, subjects, ['English', 'Mathematics']).total, 54);
  assert.equal(calculateInstitutionAps(wits, [
    ...subjects.filter((subject) => !subject.isLifeOrientation).slice(0, 6),
    subjects.find((subject) => subject.isLifeOrientation),
  ]), null);
});

test('does not return an APS when rules or enough valid unique subject marks are missing', () => {
  assert.equal(calculateInstitutionAps({}, []), null);
  assert.equal(calculateInstitutionAps({ ...university, apsRulesVerified: false }, [
    { name: 'English', mark: '80', isLifeOrientation: false },
    { name: 'Mathematics', mark: '60', isLifeOrientation: false },
  ]), null);
  assert.equal(calculateInstitutionAps(university, [
    { name: 'English', mark: '80', isLifeOrientation: false },
  ]), null);
  assert.equal(calculateInstitutionAps(university, [
    { name: 'English', mark: '80', isLifeOrientation: false },
    { name: 'English', mark: '75', isLifeOrientation: false },
  ]), null);
});

test('matches a course only when APS and every required subject mark meet the catalog values', () => {
  const course = {
    minimumAps: 4,
    requirementsVerified: true,
    subjectRequirements: [
      { subjectName: 'Mathematics', minimumMark: 60 },
      { subjectName: 'English', minimumMark: 60 },
    ],
  };
  const aps = { total: 4 };
  const subjects = [
    { name: 'Mathematics', mark: '60' },
    { name: 'English Home Language', mark: '60' },
  ];

  assert.equal(isCoursePotentialMatch(course, aps, subjects), true);
  assert.equal(getCourseEligibilityStatus(course, aps, subjects), 'meets-evaluated-requirements');
  assert.equal(isCoursePotentialMatch(course, { total: 3 }, subjects), false);
  assert.equal(getCourseEligibilityStatus(course, { total: 3 }, subjects), 'below-minimum-aps');
  assert.equal(isCoursePotentialMatch(course, aps, [{ name: 'Mathematics', mark: '59' }]), false);
  assert.equal(getCourseEligibilityStatus(course, aps, [{ name: 'Mathematics', mark: '59' }]), 'aps-met-subjects-not-met');
  assert.equal(isCoursePotentialMatch({ ...course, requirementsVerified: false }, aps, subjects), false);
  assert.equal(isCoursePotentialMatch({ ...course, minimumAps: null }, aps, subjects), false);
  assert.equal(getCourseEligibilityStatus({
    ...course,
    subjectRequirements: [],
  }, aps, subjects), 'aps-met-requirements-incomplete');
});

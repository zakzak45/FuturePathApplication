const GENERAL_APS_SUBJECT_COUNT = 6;

const normalizeSubjectName = (name) => {
  const normalized = name.trim().toLowerCase().replace(/[^a-z0-9]+/g, ' ');
  if (/^english(?: home language| first additional language| second additional language| hl| fal| sal)?$/.test(normalized)) {
    return 'english';
  }
  if (/^(?:mathematics|maths|math)$/.test(normalized)) return 'mathematics';
  if (/^physical sciences?$/.test(normalized)) return 'physical sciences';
  if (normalized === 'life orientation' || normalized === 'lo') return 'life orientation';
  return normalized;
};

const readEnteredSubjects = (subjects = []) => {
  const enteredSubjects = subjects.filter((subject) => (
    subject.name.trim() || String(subject.mark).trim() !== ''
  ));
  if (enteredSubjects.some((subject) => !subject.name.trim() || String(subject.mark).trim() === '')) {
    return { subjects: [], error: 'Enter both a subject name and mark for each subject, or remove the incomplete row.' };
  }

  const parsedSubjects = enteredSubjects.map((subject) => ({
    ...subject,
    name: subject.name.trim(),
    mark: Number(subject.mark),
    isLifeOrientation: subject.isLifeOrientation
      || normalizeSubjectName(subject.name) === 'life orientation',
  }));
  if (parsedSubjects.some((subject) => !Number.isInteger(subject.mark) || subject.mark < 0 || subject.mark > 100)) {
    return { subjects: [], error: 'Marks must be whole numbers from 0 to 100.' };
  }

  const subjectNames = parsedSubjects.map((subject) => normalizeSubjectName(subject.name));
  if (new Set(subjectNames).size !== subjectNames.length) {
    return { subjects: [], error: 'Enter each subject only once.' };
  }

  return { subjects: parsedSubjects, error: null };
};

const generalApsPoints = (mark) => {
  if (mark >= 80) return 7;
  if (mark >= 70) return 6;
  if (mark >= 60) return 5;
  if (mark >= 50) return 4;
  if (mark >= 40) return 3;
  if (mark >= 30) return 2;
  return 1;
};

// Wits awards separate English and Mathematics bonuses.
const witsApsPoints = (subject, points) => {
  if (['english', 'mathematics'].includes(normalizeSubjectName(subject.name)) && subject.mark >= 60) {
    return points + 2;
  }
  return points;
};

export const getGeneralApsInputError = (subjects) => {
  const parsed = readEnteredSubjects(subjects);
  if (parsed.error) return parsed.error;

  const countableSubjects = parsed.subjects.filter((subject) => !subject.isLifeOrientation);
  if (countableSubjects.length < GENERAL_APS_SUBJECT_COUNT) {
    return `Enter marks for at least ${GENERAL_APS_SUBJECT_COUNT} NSC subjects.`;
  }

  return null;
};

export const calculateGeneralAps = (subjects) => {
  if (getGeneralApsInputError(subjects)) return null;

  const parsed = readEnteredSubjects(subjects);
  const countedSubjects = parsed.subjects
    .filter((subject) => !subject.isLifeOrientation)
    .map((subject) => ({ ...subject, points: generalApsPoints(subject.mark) }))
    .sort((left, right) => right.points - left.points)
    .slice(0, GENERAL_APS_SUBJECT_COUNT);

  return {
    total: countedSubjects.reduce((total, subject) => total + subject.points, 0),
    subjects: countedSubjects,
  };
};

export const calculateInstitutionAps = (institution, subjects, requiredSubjectNames = []) => {
  if (institution.apsRulesVerified !== true
      || !institution.apsMarkBands?.length
      || !institution.apsSubjectsToCount) return null;

  const parsed = readEnteredSubjects(subjects);
  if (parsed.error) return null;

  const scoredSubjects = parsed.subjects.map((subject) => {
    const band = institution.apsMarkBands.find(
      (item) => subject.mark >= item.minimumMark && subject.mark <= item.maximumMark,
    );
    return band
      ? {
        ...subject,
        points: institution.code === 'WITS' ? witsApsPoints(subject, band.points) : band.points,
      }
      : null;
  });
  if (scoredSubjects.some((subject) => !subject)) return null;

  const countableSubjects = scoredSubjects
    .filter((subject) => !subject.isLifeOrientation)
    .sort((left, right) => right.points - left.points)
    .filter(Boolean);
  const requiredSubjectKeys = institution.code === 'WITS'
    ? new Set(requiredSubjectNames.map(normalizeSubjectName))
    : new Set();
  const requiredSubjects = countableSubjects.filter(
    (subject) => requiredSubjectKeys.has(normalizeSubjectName(subject.name)),
  );
  if (requiredSubjects.length !== requiredSubjectKeys.size
      || requiredSubjects.length > institution.apsSubjectsToCount) return null;
  const countedSubjects = [
    ...requiredSubjects,
    ...countableSubjects.filter(
      (subject) => !requiredSubjectKeys.has(normalizeSubjectName(subject.name)),
    ),
  ].slice(0, institution.apsSubjectsToCount);
  if (countedSubjects.length < institution.apsSubjectsToCount) return null;

  return {
    total: countedSubjects.reduce((total, subject) => total + subject.points, 0),
    subjects: countedSubjects,
  };
};

export const getCourseEligibilityStatus = (course, aps, subjects) => {
  if (course.requirementsVerified !== true
      || !Number.isInteger(course.minimumAps)
      || !Array.isArray(course.subjectRequirements)) return 'requirements-unverified';
  if (!aps) return 'aps-unavailable';
  if (aps.total < course.minimumAps) return 'below-minimum-aps';
  if (course.subjectRequirements.length === 0) return 'aps-met-requirements-incomplete';

  const hasInvalidRequirement = course.subjectRequirements.some((requirement) => (
    !requirement.subjectName?.trim()
    || !Number.isInteger(requirement.minimumMark)
    || requirement.minimumMark < 0
    || requirement.minimumMark > 100
  ));
  if (hasInvalidRequirement) return 'requirements-unverified';

  const meetsSubjects = course.subjectRequirements.every((requirement) => {
    const subject = subjects.find(
      (item) => normalizeSubjectName(item.name) === normalizeSubjectName(requirement.subjectName),
    );
    const mark = Number(subject?.mark);
    return subject && Number.isInteger(mark) && mark >= requirement.minimumMark && mark <= 100;
  });
  return meetsSubjects ? 'meets-evaluated-requirements' : 'aps-met-subjects-not-met';
};

export const isCoursePotentialMatch = (course, aps, subjects) => (
  getCourseEligibilityStatus(course, aps, subjects) === 'meets-evaluated-requirements'
);

const SA_PHONE_PATTERN = /^(?:\+27|27|0)([1-8]\d{8})$/;
const PASSPORT_PATTERN = /^[A-Z0-9]{6,20}$/;
const SA_ID_PATTERN = /^\d{13}$/;

export const cleanPhone = (value) => (value || '').replace(/[\s\-().]/g, '');

export const isValidPhone = (value) => SA_PHONE_PATTERN.test(cleanPhone(value));

export const isValidSaId = (value) => {
  const id = (value || '').trim();
  if (!SA_ID_PATTERN.test(id)) return false;

  const year = Number(id.slice(0, 2));
  const month = Number(id.slice(2, 4));
  const day = Number(id.slice(4, 6));
  const currentTwoDigitYear = new Date().getFullYear() % 100;
  const fullYear = year <= currentTwoDigitYear ? 2000 + year : 1900 + year;
  const birthDate = new Date(fullYear, month - 1, day);
  if (
    birthDate.getFullYear() !== fullYear
    || birthDate.getMonth() !== month - 1
    || birthDate.getDate() !== day
    || birthDate > new Date()
  ) {
    return false;
  }

  const citizenship = id.charAt(10);
  if (citizenship !== '0' && citizenship !== '1') return false;

  let sum = 0;
  let doubleDigit = false;
  for (let index = id.length - 1; index >= 0; index -= 1) {
    let digit = Number(id.charAt(index));
    if (doubleDigit) {
      digit *= 2;
      if (digit > 9) digit -= 9;
    }
    sum += digit;
    doubleDigit = !doubleDigit;
  }
  return sum % 10 === 0;
};

export const validateRegistration = (form) => {
  if (!form.fullName.trim()) return 'Enter your full legal name.';
  if (form.fullName.trim().split(/\s+/).length < 2) return 'Enter your first name and surname.';
  if (form.identityDocumentType === 'PASSPORT') {
    if (!PASSPORT_PATTERN.test(form.idNumber.trim().toUpperCase())) {
      return 'Enter a valid passport number (6 to 20 letters or numbers).';
    }
  } else if (!isValidSaId(form.idNumber)) {
    return 'Enter a valid 13-digit South African ID number.';
  }
  if (!isValidPhone(form.phoneNumber)) {
    return 'Cellphone number must be a valid South African number, for example 082 123 4567.';
  }
  if (form.guardianPhone.trim() && !isValidPhone(form.guardianPhone)) {
    return 'Parent or guardian phone number must be a valid South African number, for example 082 123 4567.';
  }
  if (form.password.length < 8) return 'Password must be at least 8 characters.';
  return '';
};

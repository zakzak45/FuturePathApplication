UPDATE institutions
SET type = 'UNIVERSITY_OF_TECHNOLOGY'
WHERE type = 'UNIVERSITY'
  AND (
      (code = 'MUT' AND name = 'Mangosuthu University of Technology')
      OR (code = 'TUT' AND name = 'Tshwane University of Technology')
      OR (code = 'CPUT' AND name = 'Cape Peninsula University of Technology')
      OR (code = 'DUT' AND name = 'Durban University of Technology')
      OR (code = 'CUT' AND name = 'Central University of Technology')
      OR (code = 'VUT' AND name = 'Vaal University of Technology')
  );

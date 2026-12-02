export const criteria = [
  { label: 'Age', value: '18 to 65 years', note: 'GoldenHour alerts donors in this range' },
  { label: 'Weight', value: 'At least 50 kg', note: 'Some blood banks accept slightly lower; medical officer decides' },
  { label: 'Haemoglobin', value: 'Around 12.5 g/dL or above', note: 'Checked with a quick finger-prick' },
  { label: 'Gap since last donation', value: '3 months (90 days) for men, 4 months (120 days) for women', note: 'For whole blood' },
  { label: 'General health', value: 'Well on the day', note: 'No fever or active infection' },
  { label: 'ID', value: 'Valid government photo ID', note: 'Such as Aadhaar' },
  { label: 'Screening', value: 'Every donation tested', note: 'HIV, hepatitis B and C, syphilis, malaria' }
];

export const temporaryReasons = [
  'Fever or infection (wait until well, usually 1-2 weeks)',
  'Antibiotics (finish course and recover)',
  'Low haemoglobin (often fixable with iron-rich food; ask doctor before supplements)',
  'Pregnancy and breastfeeding (wait as advised, usually several months after delivery)',
  'Heavy menstrual bleeding or feeling weak',
  'Recent tattoo or piercing (usually several months)',
  'Recent dental work (few days to about a week; longer after extractions)',
  'Recent surgery or transfusion',
  'Recent vaccination (short wait depending on vaccine)',
  'Donated too recently'
];

export const permanentReasons = [
  'Confirmed HIV, hepatitis B or C',
  'Certain chronic heart, kidney, liver or bleeding disorders',
  'Some cancers',
  'Any condition where donating would risk your own health',
  'Note: People who cannot donate can still help by sharing genuine requests and organising drives'
];

export const beforeTips = [
  'Eat a proper meal a few hours earlier',
  'Drink extra water',
  'Sleep normally',
  'Avoid very fatty food and alcohol the day before',
  'Carry photo ID'
];

export const afterTips = [
  'Rest 10-15 minutes and take the refreshment',
  'Keep drinking fluids',
  'Skip gym, heavy lifting and long drives that day',
  'Keep bandage on for a few hours',
  'Eat iron-rich food (leafy greens, beans, dates, red meat) for days'
];

export const frequencyNote = 'Whole blood about every 3 months for men and 4 months for women, so 3 to 4 times a year. Platelet donation, where offered, has a shorter interval; the blood bank gives the exact date.';

export const disclaimer = 'This is general information, not medical advice. The blood bank\'s medical officer decides on the day.';
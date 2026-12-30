const languages = new Set(['en', 'hi', 'mr']);

export const normalizePrescriptionLanguage = (language) =>
  languages.has(language) ? language : 'en';

const timingLabels = {
  en: 'Time',
  hi: 'समय',
  mr: 'वेळ',
};

const timingWords = {
  en: {
    tablet: 'tablet',
    capsule: 'capsule',
    morning: 'in the morning',
    noon: 'at noon',
    evening: 'in the evening',
    asNeeded: 'as needed',
    afterMeals: 'after meals',
    beforeBreakfast: 'before breakfast',
    beforeMeals: 'before meals',
    withMeals: 'with meals',
  },
  hi: {
    tablet: 'गोली',
    capsule: 'कैप्सूल',
    morning: 'सुबह',
    noon: 'दोपहर को',
    evening: 'शाम को',
    asNeeded: 'ज़रूरत पड़ने पर',
    afterMeals: 'खाने के बाद',
    beforeBreakfast: 'नाश्ते से पहले',
    beforeMeals: 'खाने से पहले',
    withMeals: 'खाने के साथ',
  },
  mr: {
    tablet: 'गोळी',
    capsule: 'कॅप्सूल',
    morning: 'सकाळी',
    noon: 'दुपारी',
    evening: 'संध्याकाळी',
    asNeeded: 'गरज पडल्यास',
    afterMeals: 'जेवणानंतर',
    beforeBreakfast: 'नाश्त्यापूर्वी',
    beforeMeals: 'जेवणापूर्वी',
    withMeals: 'जेवणासोबत',
  },
};

const timingPatterns = {
  morning: /(?:\bin the morning\b|\bmorning\b|सकाळी|सुबह)/iu,
  noon: /(?:\bat noon\b|\bnoon\b|दुपारी|दोपहर)/iu,
  evening: /(?:\bin the evening\b|\bevening\b|संध्याकाळी|शाम(?: को)?)/iu,
  asNeeded: /(?:\bas needed\b|गरज पडल्यास|आवश्यकतेनुसार|ज़रूरत पड़ने पर|जरूरत पड़ने पर)/iu,
};

const foodPatterns = {
  afterMeals: /(?:\bafter (?:food|meals?)\b|जेवणानंतर|खाने के बाद)/iu,
  beforeBreakfast: /(?:\bbefore breakfast\b|नाश्त्यापूर्वी|नाश्ते से पहले)/iu,
  beforeMeals: /(?:\bbefore food\b|\bbefore meals?\b|जेवणापूर्वी|खाने से पहले)/iu,
  withMeals: /(?:\bwith food\b|\bwith meals?\b|जेवणासोबत|खाने के साथ)/iu,
};

const cleanStructuredText = (value) => value
  .replace(/[()[\],.-]/g, ' ')
  .replace(/\b(?:in|the|at|ko|ke|se|on|after|before|with)\b/giu, ' ')
  .replace(/\s+/g, ' ')
  .trim();

function localizeTimingText(value, language) {
  const match = value.match(
    /^\s*(\d+(?:[.,]\d+)?)\s*[-–—]\s*(गोळी|गोली|कॅप्सूल|कैप्सूल|capsules?|tablets?|tabs?|caps?)(.*)$/iu,
  );
  if (!match) return value;

  const [, amount, form, tail] = match;
  const words = timingWords[language];
  const formType = /^(?:कॅप्सूल|कैप्सूल|capsules?|caps?)$/iu.test(form)
    ? 'capsule'
    : 'tablet';
  const period = Object.entries(timingPatterns)
    .find(([, pattern]) => pattern.test(tail))?.[0];
  const food = Object.entries(foodPatterns)
    .find(([, pattern]) => pattern.test(tail))?.[0];
  if (!period && !food) return value;

  let remainder = tail;
  for (const pattern of [...Object.values(timingPatterns), ...Object.values(foodPatterns)]) {
    remainder = remainder.replace(pattern, ' ');
  }
  if (cleanStructuredText(remainder)) return value;

  const periodText = words[period];
  const foodText = words[food];
  const timing = periodText
    ? `${amount} - ${words[formType]} ${periodText}`
    : `${amount} - ${words[formType]}`;
  return foodText ? `${timing}, ( ${foodText} )` : timing;
}

function localizeFoodTiming(value, language) {
  const normalized = String(value).trim().replaceAll('_', ' ').toLowerCase();
  const food = Object.entries(foodPatterns)
    .find(([, pattern]) => pattern.test(normalized))?.[0];
  return food ? timingWords[language][food] : value;
}

const frequencyDurationPatterns = [
  /^(?:daily for\s+(\d+)\s+days?|दररोज\s+(\d+)\s+दिवस|रोज़?\s+(\d+)\s+दिन)(?:\s*\((?:per day|रोजी|प्रतिदिन)\))?$/iu,
];

const durationFormats = {
  en: { day: ['day', 'days'], week: ['week', 'weeks'], month: ['month', 'months'] },
  hi: { day: ['दिन', 'दिन'], week: ['सप्ताह', 'सप्ताह'], month: ['महीना', 'महीने'] },
  mr: { day: ['दिवस', 'दिवस'], week: ['आठवडा', 'आठवडे'], month: ['महिना', 'महिने'] },
};

function formatFrequencyDuration(medicine, language) {
  const existing = medicine.freqDuration;
  if (existing) {
    const structured = frequencyDurationPatterns
      .map((pattern) => existing.match(pattern))
      .find(Boolean);
    if (structured) {
      const duration = structured.slice(1).find(Boolean);
      return {
        freqDuration: language === 'mr'
          ? `दररोज ${duration} दिवस`
          : language === 'hi'
            ? `रोज़ ${duration} दिन`
            : `Daily for ${duration} days`,
        freqSub: language === 'mr' ? '(रोजी)' : language === 'hi' ? '(प्रतिदिन)' : '(per day)',
      };
    }
    return { freqDuration: existing, freqSub: medicine.freqSub };
  }

  const duration = medicine.duration ?? medicine.durationValue;
  if (duration == null || duration === '') {
    return { freqDuration: medicine.duration || '', freqSub: medicine.freqSub };
  }
  const unitText = String(medicine.durationUnit || medicine.unit || 'days').toLowerCase();
  const unitType = unitText.startsWith('day') || unitText.startsWith('दिव')
    ? 'day'
    : unitText.startsWith('week') || unitText.startsWith('आठ')
      ? 'week'
      : unitText.startsWith('month') || unitText.startsWith('मह')
        ? 'month'
        : null;
  if (!unitType) {
    return { freqDuration: `${duration} ${unitText}`, freqSub: medicine.freqSub };
  }
  const [singular, plural] = durationFormats[language][unitType];
  const unit = language === 'en' && Number(duration) === 1 ? singular : plural;
  return {
    freqDuration: language === 'mr'
      ? `दररोज ${duration} ${unit}`
      : language === 'hi'
        ? `रोज़ ${duration} ${unit}`
        : `Daily for ${duration} ${unit}`,
    freqSub: language === 'mr' ? '(रोजी)' : language === 'hi' ? '(प्रतिदिन)' : '(per day)',
  };
}

function deriveTiming(medicine, language) {
  const explicitTiming = medicine.timingMr || medicine.timing || medicine.instructions;
  if (explicitTiming) return localizeTimingText(explicitTiming, language);

  const dose = String(medicine.dose || '').match(
    /^\s*(\d+(?:[.,]\d+)?)\s*(tablet|tab|capsule|cap)\s*$/iu,
  );
  const frequency = String(medicine.frequency || medicine.dosage || '')
    .replace(/[–—−]/g, '-')
    .match(/^\s*(\d+)-(\d+)-(\d+)\s*$/);
  if (!dose || !frequency) return '';

  const [, amount, form] = dose;
  const formWord = /^cap/iu.test(form) ? 'capsule' : 'tablet';
  const periods = ['morning', 'noon', 'evening']
    .filter((_, index) => Number(frequency[index + 1]) > 0);
  const words = timingWords[language];
  const food = localizeFoodTiming(medicine.foodTiming || '', language);
  const foodText = food ? `, ( ${food} )` : '';
  return periods.map((period) =>
    `${amount} - ${words[formWord]} ${words[period]}${foodText}`
  ).join('; ');
}

export function localizePrescriptionMedicine(medicine = {}, language) {
  const normalizedLanguage = normalizePrescriptionLanguage(language);
  const { freqDuration, freqSub } = formatFrequencyDuration(medicine, normalizedLanguage);
  return {
    ...medicine,
    name: medicine.name ?? medicine.medicineName,
    dosage: medicine.dosage ?? medicine.frequency,
    timingLabel: timingLabels[normalizedLanguage],
    timingText: deriveTiming(medicine, normalizedLanguage),
    freqDuration,
    freqSub,
    qty: medicine.qty ?? medicine.quantity,
  };
}

export const checkEligibility = (data) => {
  const reasons = [];
  let status = 'eligible';
  let nextEligibleDate = null;

  const age = parseInt(data.age);
  const weight = parseFloat(data.weight);

  if (age < 18 || age > 65) {
    status = 'ask';
    reasons.push('Age outside standard range (18-65 years) - ask the blood bank');
  }

  if (weight < 50) {
    status = 'ask';
    reasons.push('Weight under 50 kg - some blood banks may accept, ask the medical officer');
  }

  if (data.chronicCondition) {
    status = 'ask';
    reasons.push('Known chronic condition - please consult the medical officer or a doctor');
  }

  if (!data.neverDonated && data.lastDonationDate) {
    const todayIST = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(new Date());
    if (data.lastDonationDate > todayIST) {
      return {
        status: 'ask',
        message: 'Please correct the date',
        reasons: ['The date cannot be in the future.'],
        nextEligibleDate: null
      };
    }
    const lastDonation = new Date(data.lastDonationDate + 'T00:00:00');
    const today = new Date();
    const daysSince = Math.floor((today - lastDonation) / (1000 * 60 * 60 * 24));
    const cooldownDays = data.gender === 'FEMALE' ? 120 : 90;
    if (daysSince < cooldownDays) {
      status = 'wait';
      const nextDate = new Date(lastDonation);
      nextDate.setDate(nextDate.getDate() + cooldownDays);
      nextEligibleDate = nextDate.toISOString();
      reasons.push(
        data.gender === 'FEMALE'
          ? 'About 4 months (120 days) are needed between donations for women. The body needs this time to rebuild iron stores — donating earlier can cause weakness or anaemia, and blood banks will turn the donor away.'
          : 'About 3 months (90 days) are needed between donations for men. The body needs this time to rebuild iron stores — donating earlier can cause weakness or anaemia, and blood banks will turn the donor away.'
      );
    }
  }


  if (!data.feelingWell) {
    if (status !== 'wait') status = 'ask';
    reasons.push('Not feeling well - wait until you feel completely healthy');
  }

  if (data.feverOrInfection) {
    if (status === 'eligible') status = 'wait';
    const waitDate = new Date();
    waitDate.setDate(waitDate.getDate() + 14);
    if (!nextEligibleDate || new Date(nextEligibleDate) < waitDate) {
      nextEligibleDate = waitDate.toISOString();
    }
    reasons.push('Recent fever or infection - wait until well for at least 2 weeks');
  }

  if (data.takingAntibiotics) {
    if (status !== 'wait') status = 'wait';
    reasons.push('Currently taking antibiotics - wait until course is finished and recovered');
  }

  if (data.tattooOrPiercing) {
    if (status !== 'wait') status = 'wait';
    const waitDate = new Date();
    waitDate.setDate(waitDate.getDate() + 180);
    if (!nextEligibleDate || new Date(nextEligibleDate) < waitDate) {
      nextEligibleDate = waitDate.toISOString();
    }
    reasons.push('Recent tattoo or piercing - usually 6 months wait');
  }

  if (data.dentalProcedure) {
    if (status !== 'wait') status = 'wait';
    const waitDate = new Date();
    waitDate.setDate(waitDate.getDate() + 7);
    if (!nextEligibleDate || new Date(nextEligibleDate) < waitDate) {
      nextEligibleDate = waitDate.toISOString();
    }
    reasons.push('Recent dental procedure - wait at least a week');
  }

  if (data.surgeryOrTransfusion) {
    if (status !== 'wait') status = 'ask';
    reasons.push('Recent surgery or transfusion - ask the blood bank for the wait period');
  }

  if (data.pregnantOrBreastfeeding) {
    if (status !== 'wait') status = 'ask';
    reasons.push('Pregnant or breastfeeding - wait as advised after delivery');
  }

  if (data.recentVaccination) {
    if (status !== 'wait') status = 'wait';
    reasons.push('Recent vaccination - wait period depends on vaccine, ask the blood bank');
  }

  let message = '';
  if (status === 'eligible') {
    message = 'Likely eligible to donate!';
  } else if (status === 'wait') {
    message = 'Please wait until the temporary reasons clear';
  } else {
    message = 'Please ask a doctor or the blood bank';
  }

  return {
    status,
    message,
    reasons,
    nextEligibleDate
  };
};
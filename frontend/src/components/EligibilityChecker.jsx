import { useState } from 'react';
import { CheckCircle, XCircle, AlertTriangle, Calendar } from 'lucide-react';
import { checkEligibility } from '../lib/eligibilityChecker';
import { GenderSegment } from './form/GenderSegment';

export const EligibilityChecker = () => {
  const [formData, setFormData] = useState({
    age: '',
    gender: 'MALE',
    weight: '',
    lastDonationDate: '',
    neverDonated: true,
    feelingWell: true,
    feverOrInfection: false,
    takingAntibiotics: false,
    tattooOrPiercing: false,
    dentalProcedure: false,
    surgeryOrTransfusion: false,
    pregnantOrBreastfeeding: false,
    recentVaccination: false,
    chronicCondition: false
  });

  const [result, setResult] = useState(null);

  const handleSubmit = (e) => {
    e.preventDefault();
    const checkResult = checkEligibility(formData);
    setResult(checkResult);
  };

  const handleReset = () => {
    setFormData({
      age: '',
      gender: 'MALE',
      weight: '',
      lastDonationDate: '',
      neverDonated: true,
      feelingWell: true,
      feverOrInfection: false,
      takingAntibiotics: false,
      tattooOrPiercing: false,
      dentalProcedure: false,
      surgeryOrTransfusion: false,
      pregnantOrBreastfeeding: false,
      recentVaccination: false,
      chronicCondition: false
    });
    setResult(null);
  };

  return (
    <div className="glass p-8 rounded-3xl">
      <h2 className="text-3xl font-bold mb-6">Eligibility Checker</h2>
      <p className="text-white/60 mb-6">
        Check if you might be eligible to donate. This does not replace the blood bank's screening.
      </p>

      <form onSubmit={handleSubmit} className="space-y-6">
        <div className="grid md:grid-cols-2 gap-6">
          <div>
            <label className="block text-sm font-medium mb-2">Age (years) *</label>
            <input
              type="number"
              value={formData.age}
              onChange={(e) => setFormData({ ...formData, age: e.target.value })}
              className="w-full glass px-4 py-3 rounded-2xl"
              required
              min="10"
              max="100"
            />
          </div>

          <div>
            <label className="block text-sm font-medium mb-2">Gender *</label>
            <GenderSegment
              value={formData.gender}
              onChange={(val) => setFormData({ ...formData, gender: val })}
              id="ec-gender"
            />
          </div>

          <div>
            <label className="block text-sm font-medium mb-2">Weight (kg) *</label>
            <input
              type="number"
              value={formData.weight}
              onChange={(e) => setFormData({ ...formData, weight: e.target.value })}
              className="w-full glass px-4 py-3 rounded-2xl"
              required
              min="30"
              max="200"
            />
          </div>

          <div>
            <label className="block text-sm font-medium mb-2">Last Donation Date</label>
            <input
              type="date"
              value={formData.lastDonationDate}
              onChange={(e) => setFormData({ ...formData, lastDonationDate: e.target.value, neverDonated: false })}
              disabled={formData.neverDonated}
              className="w-full glass px-4 py-3 rounded-2xl"
              max={new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(new Date())}
            />
            <label className="flex items-center gap-2 mt-2">
              <input
                type="checkbox"
                checked={formData.neverDonated}
                onChange={(e) => setFormData({ ...formData, neverDonated: e.target.checked, lastDonationDate: '' })}
                className="w-4 h-4"
              />
              <span className="text-sm">I have never donated</span>
            </label>
          </div>
        </div>

        <div className="space-y-3">
          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.feelingWell}
              onChange={(e) => setFormData({ ...formData, feelingWell: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">I am feeling well today</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.feverOrInfection}
              onChange={(e) => setFormData({ ...formData, feverOrInfection: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Fever or infection in the last 2 weeks</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.takingAntibiotics}
              onChange={(e) => setFormData({ ...formData, takingAntibiotics: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Currently taking antibiotics</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.tattooOrPiercing}
              onChange={(e) => setFormData({ ...formData, tattooOrPiercing: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Tattoo or piercing in the last 6 months</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.dentalProcedure}
              onChange={(e) => setFormData({ ...formData, dentalProcedure: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Dental procedure in the last week</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.surgeryOrTransfusion}
              onChange={(e) => setFormData({ ...formData, surgeryOrTransfusion: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Surgery or transfusion in the last 6 months</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.pregnantOrBreastfeeding}
              onChange={(e) => setFormData({ ...formData, pregnantOrBreastfeeding: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Pregnant or breastfeeding</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.recentVaccination}
              onChange={(e) => setFormData({ ...formData, recentVaccination: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Vaccination in the last 4 weeks</span>
          </label>

          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={formData.chronicCondition}
              onChange={(e) => setFormData({ ...formData, chronicCondition: e.target.checked })}
              className="w-4 h-4"
            />
            <span className="text-sm">Known HIV/hepatitis or chronic heart, kidney, liver, bleeding condition</span>
          </label>
        </div>

        <div className="flex gap-3">
          <button type="submit" className="btn-primary flex-1">
            Check Eligibility
          </button>
          {result && (
            <button type="button" onClick={handleReset} className="btn-secondary">
              Reset
            </button>
          )}
        </div>
      </form>

      {result && (
        <div className={`mt-6 p-6 rounded-2xl ${
          result.status === 'eligible' ? 'bg-teal/10 border border-teal/30' :
          result.status === 'wait' ? 'bg-gold/10 border border-gold/30' :
          'bg-crimson/10 border border-crimson/30'
        }`}>
          <div className="flex items-start gap-3 mb-3">
            {result.status === 'eligible' ? (
              <CheckCircle className="w-6 h-6 text-teal flex-shrink-0" />
            ) : result.status === 'wait' ? (
              <Calendar className="w-6 h-6 text-gold flex-shrink-0" />
            ) : (
              <AlertTriangle className="w-6 h-6 text-crimson flex-shrink-0" />
            )}
            <div className="flex-1">
              <h3 className="text-xl font-bold mb-2">{result.message}</h3>
              {result.reasons.length > 0 && (
                <ul className="space-y-1 text-sm">
                  {result.reasons.map((reason, i) => (
                    <li key={i} className="flex items-start gap-2">
                      <span>•</span>
                      <span>{reason}</span>
                    </li>
                  ))}
                </ul>
              )}
              {result.nextEligibleDate && (
                <p className="mt-3 font-semibold">
                  Next eligible date: {new Date(result.nextEligibleDate).toLocaleDateString()}
                </p>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
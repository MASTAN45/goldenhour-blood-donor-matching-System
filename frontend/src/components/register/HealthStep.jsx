import { motion } from 'framer-motion';

export const HealthStep = ({ formData, setFormData }) => {
  return (
    <motion.div initial={{ opacity: 0, x: 20 }} animate={{ opacity: 1, x: 0 }} className="space-y-4">
      <h2 className="text-2xl font-bold mb-6">Health Declaration</h2>

      <div>
        <label className="block text-sm mb-2">Last Donation Date</label>
        <div className="space-y-3">
          <label className="flex items-center gap-3 glass p-4 rounded-2xl cursor-pointer">
            <input
              type="checkbox"
              checked={formData.neverDonated}
              onChange={(e) => setFormData({ 
                ...formData, 
                neverDonated: e.target.checked, 
                lastDonationDate: null 
              })}
              className="w-5 h-5"
            />
            <span>I have never donated blood before</span>
          </label>

          {!formData.neverDonated && (
            <input
              type="date"
              value={formData.lastDonationDate || ''}
              onChange={(e) => setFormData({ ...formData, lastDonationDate: e.target.value })}
              max={new Date().toISOString().split('T')[0]}
              className="w-full glass px-4 py-3 rounded-2xl"
            />
          )}
        </div>
      </div>

      <div className="glass p-6 rounded-2xl">
        <label className="flex items-start gap-3 cursor-pointer">
          <input
            type="checkbox"
            checked={formData.healthDeclarationOk}
            onChange={(e) => setFormData({ ...formData, healthDeclarationOk: e.target.checked })}
            className="w-5 h-5 mt-1"
          />
          <div className="flex-1">
            <div className="font-semibold mb-2">Health Declaration</div>
            <p className="text-sm text-white/80">
              I confirm that I am in good health and eligible to donate blood. I do not have any 
              infectious diseases, am not taking medications that disqualify me, and have not 
              donated blood in the past 3 months.
            </p>
          </div>
        </label>
      </div>

      {!formData.healthDeclarationOk && (
        <p className="text-xs text-crimson">Health declaration is required to continue</p>
      )}
    </motion.div>
  );
};
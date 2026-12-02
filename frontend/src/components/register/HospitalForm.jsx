import { Eye, EyeOff, Check, AlertCircle } from 'lucide-react';
import { motion } from 'framer-motion';

export const HospitalForm = ({ formData, setFormData, fieldErrors, error, showPassword, 
  setShowPassword, onLocationPicker, onSubmit, loading }) => {
  return (
    <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="space-y-4">
      <h2 className="text-2xl font-bold mb-6">Hospital Registration</h2>

      {error && (
        <div className="p-4 rounded-2xl bg-crimson/10 border border-crimson/30 flex items-start gap-3">
          <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
          <p className="text-sm text-crimson">{error}</p>
        </div>
      )}

      <div className="grid md:grid-cols-2 gap-4">
        <div>
          <label className="block text-sm mb-2">Email</label>
          <input
            type="email"
            value={formData.email}
            onChange={(e) => setFormData({ ...formData, email: e.target.value })}
            className="w-full glass px-4 py-3 rounded-2xl"
          />
          {fieldErrors.email && <p className="text-xs text-crimson mt-1">{fieldErrors.email}</p>}
        </div>

        <div>
          <label className="block text-sm mb-2">Phone</label>
          <input
            type="tel"
            value={formData.phone}
            onChange={(e) => setFormData({ ...formData, phone: e.target.value })}
            placeholder="+91 9876543210"
            className="w-full glass px-4 py-3 rounded-2xl"
          />
          {fieldErrors.phone && <p className="text-xs text-crimson mt-1">{fieldErrors.phone}</p>}
        </div>
      </div>

      <div>
        <label className="block text-sm mb-2">Password</label>
        <div className="relative">
          <input
            type={showPassword ? 'text' : 'password'}
            value={formData.password}
            onChange={(e) => setFormData({ ...formData, password: e.target.value })}
            className="w-full glass px-4 py-3 pr-12 rounded-2xl"
          />
          <button
            type="button"
            onClick={() => setShowPassword(!showPassword)}
            className="absolute right-4 top-1/2 -translate-y-1/2 text-white/60 hover:text-white"
          >
            {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
          </button>
        </div>
        {fieldErrors.password && <p className="text-xs text-crimson mt-1">{fieldErrors.password}</p>}
      </div>

      <div className="grid md:grid-cols-2 gap-4">
        <div>
          <label className="block text-sm mb-2">Hospital Name</label>
          <input
            type="text"
            value={formData.name}
            onChange={(e) => setFormData({ ...formData, name: e.target.value })}
            className="w-full glass px-4 py-3 rounded-2xl"
          />
          {fieldErrors.name && <p className="text-xs text-crimson mt-1">{fieldErrors.name}</p>}
        </div>

        <div>
          <label className="block text-sm mb-2">Registration Number</label>
          <input
            type="text"
            value={formData.registrationNo}
            onChange={(e) => setFormData({ ...formData, registrationNo: e.target.value })}
            className="w-full glass px-4 py-3 rounded-2xl"
          />
          {fieldErrors.registrationNo && <p className="text-xs text-crimson mt-1">{fieldErrors.registrationNo}</p>}
        </div>
      </div>

      <div>
        <label className="block text-sm mb-2">Address</label>
        <input
          type="text"
          value={formData.address}
          onChange={(e) => setFormData({ ...formData, address: e.target.value })}
          className="w-full glass px-4 py-3 rounded-2xl"
        />
        {fieldErrors.address && <p className="text-xs text-crimson mt-1">{fieldErrors.address}</p>}
      </div>

      <div className="grid md:grid-cols-2 gap-4">
        <div>
          <label className="block text-sm mb-2">City</label>
          <input
            type="text"
            value={formData.city}
            onChange={(e) => setFormData({ ...formData, city: e.target.value })}
            className="w-full glass px-4 py-3 rounded-2xl"
          />
          {fieldErrors.city && <p className="text-xs text-crimson mt-1">{fieldErrors.city}</p>}
        </div>

        <div>
          <label className="block text-sm mb-2">State (optional)</label>
          <input
            type="text"
            value={formData.state}
            onChange={(e) => setFormData({ ...formData, state: e.target.value })}
            className="w-full glass px-4 py-3 rounded-2xl"
          />
        </div>
      </div>

      <div>
        <label className="block text-sm mb-2">Emergency Contact (optional)</label>
        <input
          type="tel"
          value={formData.emergencyContact}
          onChange={(e) => setFormData({ ...formData, emergencyContact: e.target.value })}
          className="w-full glass px-4 py-3 rounded-2xl"
        />
      </div>

      <div>
        <label className="block text-sm mb-3">Hospital Location *</label>
        {formData.latitude && formData.longitude ? (
          <div className="glass p-4 rounded-2xl flex items-start gap-3 mb-3">
            <Check className="w-5 h-5 text-teal flex-shrink-0 mt-0.5" />
            <div className="flex-1">
              <div className="font-semibold">Location saved</div>
              <div className="text-sm text-white/60 font-mono">
                {formData.latitude.toFixed(4)}, {formData.longitude.toFixed(4)}
              </div>
            </div>
          </div>
        ) : (
          <p className="text-crimson text-sm mb-3">Location is required</p>
        )}
        <button
          type="button"
          onClick={onLocationPicker}
          className="btn-secondary w-full"
        >
          {formData.latitude ? 'Change Location' : 'Choose Location'}
        </button>
      </div>

      <button
        type="button"
        onClick={onSubmit}
        disabled={loading || !formData.latitude || !formData.longitude}
        className="btn-primary w-full"
      >
        {loading ? 'Registering...' : 'Complete Registration'}
      </button>
    </motion.div>
  );
};
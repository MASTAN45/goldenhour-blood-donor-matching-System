/**
 * Hospital Profile page — /hospital/profile
 * Displays verification status, reason if rejected, contact details, 24x7 availability,
 * map pin, and staff contact person.
 */

import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Building2, MapPin, Phone, Clock, CheckCircle, AlertCircle,
  XCircle, User, Mail, Shield, Edit3, HeartPulse
} from 'lucide-react';
import { hospitals } from '../../lib/api';
const statusConfig = {
  VERIFIED: { label: 'Verified Partner Hospital', icon: CheckCircle, cls: 'text-teal bg-teal/10 border-teal/30' },
  PENDING:  { label: 'Pending Verification', icon: AlertCircle, cls: 'text-gold bg-gold/10 border-gold/30' },
  REJECTED: { label: 'Registration Declined', icon: XCircle, cls: 'text-crimson bg-crimson/10 border-crimson/30' },
};

const Field = ({ label, value, icon: Icon }) => (
  <div className="space-y-1">
    <dt className="text-xs text-white/50 uppercase tracking-wide flex items-center gap-1.5 font-medium">
      {Icon && <Icon className="w-3.5 h-3.5 text-white/40" />}
      {label}
    </dt>
    <dd className="text-sm font-medium text-white/90">
      {value || <span className="text-white/30 italic">Not provided</span>}
    </dd>
  </div>
);

export const HospitalProfile = () => {
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [comingSoon, setComingSoon] = useState(false);

  useEffect(() => {
    hospitals.getMe()
      .then(setProfile)
      .catch(err => {
        if (err?.status === 404) {
          setComingSoon(true);
        } else {
          setError(err?.message || 'Could not load hospital profile');
        }
      })
      .finally(() => setLoading(false));
  }, []);

  if (loading) {
    return (
      <div className="p-4 md:p-6 max-w-4xl mx-auto space-y-4">
        <div className="skeleton h-10 w-64 rounded-2xl" />
        <div className="glass rounded-3xl p-6 space-y-4">
          {[1, 2, 3, 4, 5].map(i => <div key={i} className="skeleton h-10 rounded-xl" />)}
        </div>
      </div>
    );
  }

  if (comingSoon) {
    return (
      <div className="p-4 md:p-6 max-w-2xl mx-auto space-y-6">
        <div className="glass p-8 rounded-3xl border border-white/10 text-center space-y-3">
          <h2 className="text-xl font-bold text-white">This section is coming soon</h2>
          <p className="text-sm text-white/60">Hospital profile management is being finalized for your hospital account.</p>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-4 md:p-6 max-w-2xl mx-auto">
        <div className="glass rounded-3xl p-6 border border-crimson/30 text-crimson text-sm">
          {error}
        </div>
      </div>
    );
  }

  const status = profile?.status || (profile?.verified ? 'VERIFIED' : 'PENDING');
  const s = statusConfig[status] || statusConfig.PENDING;
  const StatusIcon = s.icon;

  return (
    <div className="p-4 md:p-6 max-w-4xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Hospital Profile</h1>
          <p className="text-sm text-white/60 mt-1">
            Registered facility details and operational emergency contacts.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Link
            to="/hospital/staff"
            className="btn-secondary flex items-center gap-2 text-sm px-4 py-2 rounded-xl"
          >
            <User className="w-4 h-4" />
            Edit Staff
          </Link>
          <Link
            to="/hospital/settings"
            className="btn-secondary flex items-center gap-2 text-sm px-4 py-2 rounded-xl"
          >
            <Edit3 className="w-4 h-4" />
            Settings
          </Link>
        </div>
      </div>

      {/* Verification status banner */}
      <div className={`flex items-start gap-3 p-5 rounded-3xl border ${s.cls}`}>
        <StatusIcon className="w-5 h-5 flex-shrink-0 mt-0.5" />
        <div className="flex-1">
          <p className="font-semibold text-sm">{s.label}</p>
          {status === 'PENDING' && (
            <p className="text-xs mt-1 opacity-80 leading-relaxed">
              Your hospital registration is currently under review by our medical administrator team.
              You can still create blood requests; verification activates priority donor matching.
            </p>
          )}
          {status === 'VERIFIED' && (
            <p className="text-xs mt-1 opacity-80 leading-relaxed">
              Your institution is fully verified. Blood donation requests you broadcast receive elevated priority dispatch across the donor network.
            </p>
          )}
          {status === 'REJECTED' && (
            <div className="mt-1 text-xs opacity-90">
              <span className="font-semibold">Reason for decline: </span>
              <span>{profile?.rejectionReason || 'Documentation was incomplete or unverified.'}</span>
            </div>
          )}
        </div>
      </div>

      {/* Main Details Card */}
      <div className="glass rounded-3xl p-6 border border-white/10 space-y-6">
        <div className="flex items-center gap-4 pb-4 border-b border-white/10">
          <div className="w-14 h-14 rounded-2xl bg-crimson/20 border border-crimson/30 flex items-center justify-center text-crimson flex-shrink-0">
            <Building2 className="w-8 h-8" />
          </div>
          <div className="min-w-0">
            <h2 className="text-xl font-bold text-white truncate">{profile?.name}</h2>
            <p className="text-sm text-white/60">
              {profile?.type || 'HOSPITAL'} • Reg No: {profile?.registrationNo || '—'}
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          <Field label="Hospital Type" value={profile?.type} icon={Building2} />
          <Field label="Registration Number" value={profile?.registrationNo} icon={Shield} />
          <Field label="Primary Phone" value={profile?.phone} icon={Phone} />
          <Field label="Emergency Contact" value={profile?.emergencyContact} icon={HeartPulse} />
          <Field label="Blood Bank Direct Line" value={profile?.bloodBankPhone} icon={Phone} />
          <Field
            label="24x7 Facility"
            value={profile?.is24x7 ? 'Yes, open 24 Hours / 7 Days' : 'Standard Operating Hours'}
            icon={Clock}
          />
          {profile?.quietHoursStart && profile?.quietHoursEnd && (
            <Field
              label="Quiet Hours"
              value={`${String(profile.quietHoursStart).substring(0, 5)} to ${String(profile.quietHoursEnd).substring(0, 5)}`}
              icon={Clock}
            />
          )}
        </div>

        {/* Address and Map pin */}
        <div className="pt-4 border-t border-white/10 space-y-3">
          <Field label="Registered Address" value={profile?.address} icon={MapPin} />
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 pt-1">
            <Field label="City" value={profile?.city} />
            <Field label="State" value={profile?.state} />
            <Field label="Postal Code" value={profile?.postalCode} />
          </div>

          {profile?.latitude && profile?.longitude && (
            <div className="flex items-center gap-2 p-3 rounded-2xl bg-white/5 border border-white/10 text-xs text-white/70">
              <MapPin className="w-4 h-4 text-crimson flex-shrink-0" />
              <span>
                Coordinates Pin: {Number(profile.latitude).toFixed(5)}° N, {Number(profile.longitude).toFixed(5)}° E
              </span>
            </div>
          )}
        </div>
      </div>

      {/* Staff Contact Person Card */}
      <div className="glass rounded-3xl p-6 border border-white/10 space-y-4">
        <div className="flex items-center justify-between pb-3 border-b border-white/10">
          <div className="flex items-center gap-2">
            <User className="w-5 h-5 text-gold" />
            <h3 className="text-base font-semibold text-white">Staff / Authorized Contact Person</h3>
          </div>
          <Link
            to="/hospital/staff"
            className="text-xs text-gold hover:underline font-medium"
          >
            Update Contact Person
          </Link>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
          <Field label="Contact Person Name" value={profile?.staffName} icon={User} />
          <Field label="Designation / Role" value={profile?.staffRole} icon={Shield} />
          <Field label="Mobile Phone" value={profile?.staffPhone} icon={Phone} />
          <Field label="Official Email" value={profile?.staffEmail} icon={Mail} />
        </div>
      </div>

      <footer className="pt-4 border-t border-white/10">
      </footer>
    </div>
  );
};

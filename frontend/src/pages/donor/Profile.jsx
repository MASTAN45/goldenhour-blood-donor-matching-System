/**
 * Donor Profile Page - C requirements
 * Personal, Medical, Location, Preferences, History, Account sections
 * Supports URL hash anchors (#personal, #medical, etc.) and ?tab= query param
 */

import { useState, useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { User, Heart, MapPin, Settings, History, Lock } from 'lucide-react';
import { PersonalSection } from '../../components/donor/profile/PersonalSection';
import { MedicalSection } from '../../components/donor/profile/MedicalSection';
import { LocationSection } from '../../components/donor/profile/LocationSection';
import { PreferencesSection } from '../../components/donor/profile/PreferencesSection';
import { HistorySection } from '../../components/donor/profile/HistorySection';
import { AccountSection } from '../../components/donor/profile/AccountSection';
const SECTIONS = [
  { id: 'personal', label: 'Personal', icon: User },
  { id: 'medical', label: 'Medical', icon: Heart },
  { id: 'location', label: 'Location', icon: MapPin },
  { id: 'preferences', label: 'Preferences', icon: Settings },
  { id: 'history', label: 'History', icon: History },
  { id: 'account', label: 'Account', icon: Lock }
];

export const DonorProfile = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const [activeSection, setActiveSection] = useState('personal');

  // Sync tab with URL hash or query param on mount and location changes
  useEffect(() => {
    let target = 'personal';
    if (location.hash) {
      const hash = location.hash.replace('#', '').toLowerCase();
      if (SECTIONS.some(s => s.id === hash)) {
        target = hash;
      }
    } else {
      const params = new URLSearchParams(location.search);
      const tab = params.get('tab')?.toLowerCase();
      if (tab && SECTIONS.some(s => s.id === tab)) {
        target = tab;
      }
    }
    setActiveSection(target);
  }, [location.hash, location.search]);

  const handleSelectSection = (id) => {
    setActiveSection(id);
    navigate(`#${id}`, { replace: true });
  };

  return (
    <div className="p-4 md:p-6 max-w-6xl mx-auto">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Donor Profile</h1>
          <p className="text-sm text-white/60 mt-1">
            Manage your personal data, medical eligibility, alert preferences, and account security.
          </p>
        </div>
      </div>

      {/* Section tabs */}
      <div className="flex gap-2 mb-6 overflow-x-auto pb-2 scrollbar-thin">
        {SECTIONS.map(section => {
          const Icon = section.icon;
          const isActive = activeSection === section.id;
          return (
            <button
              key={section.id}
              onClick={() => handleSelectSection(section.id)}
              className={`flex items-center gap-2 px-4 py-2.5 rounded-2xl whitespace-nowrap text-sm font-medium transition-all ${
                isActive
                  ? 'bg-gold text-midnight shadow-md'
                  : 'glass text-white/70 hover:text-white hover:bg-white/10'
              }`}
            >
              <Icon className="w-4 h-4 flex-shrink-0" />
              <span>{section.label}</span>
            </button>
          );
        })}
      </div>

      {/* Section content */}
      <div className="transition-opacity duration-200">
        {activeSection === 'personal' && <PersonalSection />}
        {activeSection === 'medical' && <MedicalSection />}
        {activeSection === 'location' && <LocationSection />}
        {activeSection === 'preferences' && <PreferencesSection />}
        {activeSection === 'history' && <HistorySection />}
        {activeSection === 'account' && <AccountSection />}
      </div>

      <footer className="mt-8 pt-4 border-t border-white/10">
      </footer>
    </div>
  );
};

import { useState, useEffect, lazy, Suspense } from 'react';
import { Search, Navigation, Map as MapIcon, X, MapPin, Check } from 'lucide-react';
import { geo } from '../lib/api';

const MapView = lazy(() => import('./MapViewGL'));

export const isInIndia = (lat, lng) => lat >= 5 && lat <= 40 && lng >= 65 && lng <= 100;
export const isValidCoordinate = isInIndia;

export const LocationPicker = ({ onSelect, onCancel, initialLat, initialLng }) => {
  const [method, setMethod] = useState('map');
  const [searchQuery, setSearchQuery] = useState('');
  const [searchResults, setSearchResults] = useState([]);
  const [searching, setSearching] = useState(false);
  const [error, setError] = useState(null);
  const [gettingLocation, setGettingLocation] = useState(false);

  const defaultLat = initialLat && initialLng && isInIndia(initialLat, initialLng) ? initialLat : 15.5057;
  const defaultLng = initialLat && initialLng && isInIndia(initialLat, initialLng) ? initialLng : 80.0499;

  const [pendingLocation, setPendingLocation] = useState(
    initialLat && initialLng && isInIndia(initialLat, initialLng)
      ? { lat: initialLat, lng: initialLng, address: `${initialLat.toFixed(6)}, ${initialLng.toFixed(6)}` }
      : null
  );

  useEffect(() => {
    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && typeof onCancel === 'function') {
        onCancel();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onCancel]);

  const selectPending = (lat, lng, address) => {
    setError(null);
    if (!isInIndia(lat, lng)) {
      setError('Location must be within India (latitude 5-40, longitude 65-100)');
      return;
    }
    setPendingLocation({
      lat: Number(lat),
      lng: Number(lng),
      address: address || `${Number(lat).toFixed(6)}, ${Number(lng).toFixed(6)}`
    });
  };

  const handleCurrentLocation = () => {
    setError(null);
    if (!navigator.geolocation) {
      setError('Geolocation is not supported by your browser.');
      return;
    }

    setGettingLocation(true);
    navigator.geolocation.getCurrentPosition(
      (position) => {
        setGettingLocation(false);
        const { latitude, longitude } = position.coords;
        selectPending(latitude, longitude, 'Current device location');
      },
      (err) => {
        setGettingLocation(false);
        if (err.code === 1) {
          setError('Location permission denied. Please enable location access in browser settings.');
        } else if (err.code === 3) {
          setError('Location request timed out. Please try again or use address search.');
        } else {
          setError('Unable to acquire current location. Please choose another method.');
        }
      },
      { timeout: 10000, enableHighAccuracy: true }
    );
  };

  const handleSearch = async () => {
    if (!searchQuery.trim()) return;
    setError(null);
    setSearching(true);
    try {
      const results = await geo.search(searchQuery.trim());
      const filtered = (results || []).slice(0, 5);
      setSearchResults(filtered);
      if (filtered.length === 0) {
        setError('No locations found. Please try a different address or landmark.');
      }
    } catch {
      setError('Search could not be completed. Please check your query or try another method.');
    } finally {
      setSearching(false);
    }
  };

  const handleMapClick = (lat, lng) => {
    selectPending(lat, lng, `${Number(lat).toFixed(6)}, ${Number(lng).toFixed(6)}`);
  };

  const handlePinDrag = (lat, lng) => {
    selectPending(lat, lng, `${Number(lat).toFixed(6)}, ${Number(lng).toFixed(6)}`);
  };

  const handleConfirm = () => {
    if (!pendingLocation) {
      setError('Please select a location first');
      return;
    }
    onSelect(pendingLocation.lat, pendingLocation.lng, pendingLocation.address);
  };

  return (
    <div className="glass p-6 md:p-8 rounded-3xl max-w-2xl w-full relative max-h-[90vh] overflow-y-auto">
      <button
        onClick={onCancel}
        aria-label="Close location picker"
        className="absolute top-4 right-4 text-white/60 hover:text-white p-2 rounded-xl hover:bg-white/10 transition-colors"
      >
        <X className="w-5 h-5" />
      </button>

      <div className="flex items-center gap-3 mb-6">
        <div className="p-2.5 rounded-2xl bg-gold/20 text-gold">
          <MapPin className="w-6 h-6" />
        </div>
        <div>
          <h3 className="text-xl font-bold">Select Location</h3>
          <p className="text-xs text-white/60">Choose your location in India</p>
        </div>
      </div>

      {error && (
        <div className="mb-4 p-3 rounded-2xl bg-crimson/10 border border-crimson/30 text-xs text-crimson">
          {error}
        </div>
      )}

      {/* Tabs */}
      <div className="grid grid-cols-3 gap-2 mb-6">
        {[
          { key: 'map', label: 'Pick on Map', icon: MapIcon },
          { key: 'current', label: 'My Location', icon: Navigation },
          { key: 'search', label: 'Search Address', icon: Search },
        ].map((m) => (
          <button
            key={m.key}
            type="button"
            onClick={() => { setMethod(m.key); setError(null); }}
            className={`min-h-[48px] px-3 py-2.5 rounded-2xl flex items-center justify-center gap-2 text-xs font-medium transition-all ${
              method === m.key ? 'bg-gold text-midnight font-bold' : 'glass hover:bg-white/10 text-white/80'
            }`}
          >
            <m.icon className="w-4 h-4 flex-shrink-0" />
            <span>{m.label}</span>
          </button>
        ))}
      </div>

      {/* Tab 1: Pick on Map (default) */}
      {method === 'map' && (
        <div className="mb-6">
          <p className="text-xs text-white/60 mb-2">Click or drag the pin to set your location:</p>
          <Suspense fallback={<div className="skeleton h-80 rounded-2xl" />}>
            <MapView
              center={[pendingLocation?.lat || defaultLat, pendingLocation?.lng || defaultLng]}
              zoom={13}
              onMapClick={handleMapClick}
              draggablePin={pendingLocation ? { lat: pendingLocation.lat, lng: pendingLocation.lng } : { lat: defaultLat, lng: defaultLng }}
              onPinDrag={handlePinDrag}
              minHeight="320px"
            />
          </Suspense>
        </div>
      )}

      {/* Tab 2: Current Location */}
      {method === 'current' && (
        <div className="text-center py-8 mb-6 glass rounded-2xl p-6">
          <button
            type="button"
            onClick={handleCurrentLocation}
            disabled={gettingLocation}
            className="btn-primary min-h-[48px] flex items-center gap-2 mx-auto px-6"
          >
            <Navigation className="w-4 h-4" />
            {gettingLocation ? 'Acquiring GPS...' : 'Use My Current Location'}
          </button>
          <p className="text-xs text-white/60 mt-3">Browser will request permission to read your device coordinates</p>
        </div>
      )}

      {/* Tab 3: Search Address */}
      {method === 'search' && (
        <div className="mb-6 space-y-4">
          <div className="flex gap-2">
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && handleSearch()}
              placeholder="Search address, landmark, or city..."
              className="flex-1 glass px-4 py-3 rounded-2xl text-sm"
            />
            <button
              type="button"
              onClick={handleSearch}
              disabled={searching || !searchQuery.trim()}
              className="btn-primary min-h-[48px] px-5"
            >
              {searching ? 'Searching...' : 'Search'}
            </button>
          </div>

          {searchResults.length > 0 && (
            <div className="space-y-2">
              {searchResults.map((r, i) => (
                <button
                  key={i}
                  type="button"
                  onClick={() => selectPending(r.latitude, r.longitude, r.display_name || r.name)}
                  className="w-full min-h-[48px] glass p-3 rounded-2xl text-left hover:bg-white/10 transition-all"
                >
                  <p className="font-semibold text-sm">{r.display_name || r.name}</p>
                  <p className="text-xs text-white/60">{Number(r.latitude).toFixed(4)}, {Number(r.longitude).toFixed(4)}</p>
                </button>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Pending confirmation card */}
      <div className="glass p-4 rounded-2xl mb-6 border border-white/10">
        <p className="text-xs text-white/60 mb-1">Selected Location:</p>
        {pendingLocation ? (
          <div>
            <p className="font-semibold text-sm text-gold">{pendingLocation.address}</p>
            <p className="text-xs text-white/80 font-mono mt-0.5">
              Lat: {pendingLocation.lat.toFixed(6)}, Lon: {pendingLocation.lng.toFixed(6)}
            </p>
          </div>
        ) : (
          <p className="text-xs text-white/50">No location chosen yet. Click on the map or use another method above.</p>
        )}
      </div>

      {/* Confirm & Cancel actions */}
      <div className="flex gap-3">
        <button
          type="button"
          onClick={onCancel}
          className="btn-secondary flex-1 min-h-[48px]"
        >
          Cancel
        </button>
        <button
          type="button"
          onClick={handleConfirm}
          disabled={!pendingLocation}
          className="btn-primary flex-1 min-h-[48px] flex items-center justify-center gap-2"
        >
          <Check className="w-4 h-4" />
          Confirm Location
        </button>
      </div>
    </div>
  );
};

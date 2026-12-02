/**
 * MapViewGL - 3D map using MapLibre GL with 3D buildings, keeping existing MapView props
 * Falls back to Leaflet MapView when WebGL unavailable
 */
import { useState, useEffect, useRef, Suspense, lazy } from 'react';

// Lazy load heavy dependencies
const MapLibreGL = lazy(() => import('./MapLibreGLMap'));
const MapViewFallback = lazy(() => import('./MapView'));

// WebGL detection
function hasWebGL() {
  try {
    const canvas = document.createElement('canvas');
    return !!(canvas.getContext('webgl') || canvas.getContext('experimental-webgl'));
  } catch {
    return false;
  }
}

export default function MapViewGL(props) {
  const [useGL, setUseGL] = useState(() => hasWebGL());
  const [glError, setGlError] = useState(false);

  const handleGLError = () => {
    console.warn('MapLibre GL failed, falling back to Leaflet');
    setGlError(true);
    setUseGL(false);
  };

  // If WebGL failed or unavailable, use Leaflet fallback
  if (!useGL || glError) {
    return (
      <Suspense fallback={<div className="w-full h-full bg-midnight" />}>
        <MapViewFallback {...props} />
      </Suspense>
    );
  }

  return (
    <Suspense fallback={<div className="w-full h-full bg-midnight" />}>
      <MapLibreGL {...props} onError={handleGLError} />
    </Suspense>
  );
}
/**
 * MapView � unified shared map component for Nearby, LocationPicker, and profile pages.
 * Uses configurable shared basemap provider (MapTiler | Stadia | Geoapify | Custom)
 * with compliant credits and a dark vector-free static grid fallback when unkeyed or failing.
 */
import { useState, useEffect, useRef, useMemo, useCallback, memo } from 'react';
import { MapContainer, TileLayer, Marker, Popup, Circle, useMap, useMapEvents } from 'react-leaflet';
import MarkerClusterGroup from 'react-leaflet-cluster';
import { divIcon, Icon, latLngBounds } from 'leaflet';
import { Crosshair, Maximize2, Minimize2 } from 'lucide-react';
import 'leaflet/dist/leaflet.css';
import { MAP_TILE_CONFIG, isDarkBasemapUrl } from '../config/mapConfig';
import { useReducedMotionSafe, usePageVisible } from '../motion';

// Fix Leaflet default marker icon issue under Vite
import markerIcon2x from 'leaflet/dist/images/marker-icon-2x.png';
import markerIcon from 'leaflet/dist/images/marker-icon.png';
import markerShadow from 'leaflet/dist/images/marker-shadow.png';
delete Icon.Default.prototype._getIconUrl;
Icon.Default.mergeOptions({
  iconRetinaUrl: markerIcon2x,
  iconUrl: markerIcon,
  shadowUrl: markerShadow,
});

// Urgency color map (static HEX for canvas/SVG)
const URGENCY_HEX = {
  CRITICAL: '#FF2D55',
  URGENT: '#FFB020',
  ROUTINE: '#14B8A6',
};

const LIGHT_TILE_FILTER_CSS = `
  .leaflet-tile-pane {
    filter: invert(1) hue-rotate(180deg) brightness(0.85) contrast(1.1) saturate(0.3);
  }
`;

const buildMapStyleCss = (applyInvertFilter, enableFadeIn) => `
  ${applyInvertFilter ? LIGHT_TILE_FILTER_CSS : ''}
  .leaflet-tile-pane img {
    max-width: none !important;
    ${enableFadeIn ? 'animation: gh-tile-fade 220ms cubic-bezier(0.2, 0, 0, 1) forwards;' : ''}
  }
  @keyframes gh-tile-fade {
    from { opacity: 0; }
    to { opacity: 1; }
  }
  @keyframes gh-marker-drop {
    from { opacity: 0; transform: translateY(-10px) scale(0.86); }
    to { opacity: 1; transform: translateY(0) scale(1); }
  }
  .gh-marker-enter {
    ${enableFadeIn ? 'animation: gh-marker-drop 260ms cubic-bezier(0.2, 0, 0, 1) both;' : ''}
  }
  .leaflet-popup-content-wrapper {
    background: rgba(15, 14, 36, 0.95);
    color: #e2e8f0;
    border: 1px solid rgba(255,255,255,0.1);
    border-radius: 1rem;
    backdrop-filter: blur(12px);
  }
  .leaflet-popup-tip {
    background: rgba(15, 14, 36, 0.95);
  }
  .leaflet-popup-close-button {
    color: rgba(255,255,255,0.6) !important;
  }
  .leaflet-popup-close-button:hover {
    color: white !important;
  }
  .leaflet-control-zoom {
    border: none !important;
    box-shadow: 0 8px 24px rgba(0,0,0,0.4) !important;
    border-radius: 0.75rem !important;
    overflow: hidden;
  }
  .leaflet-control-zoom a {
    background: rgba(11,10,31,0.92) !important;
    color: #e2e8f0 !important;
    border-color: rgba(255,255,255,0.12) !important;
    width: 44px !important;
    height: 44px !important;
    line-height: 44px !important;
    font-size: 20px !important;
    transition: background-color 140ms ease, color 140ms ease;
  }
  .leaflet-control-zoom a:hover {
    background: rgba(255,176,32,0.18) !important;
    color: #FFB020 !important;
  }
@media (prefers-reduced-motion: reduce) {
    .leaflet-tile-pane img,
    .gh-marker-enter {
      animation: none !important;
    }
  }
`;

// Inject dark-mode styles into map container
const DarkMapStyles = ({ applyInvertFilter, enableFadeIn }) => {
  const map = useMap();
  useEffect(() => {
    const style = document.createElement('style');
    style.textContent = buildMapStyleCss(applyInvertFilter, enableFadeIn);
    map.getContainer().appendChild(style);
    return () => {
      style.remove();
    };
  }, [map, applyInvertFilter, enableFadeIn]);
  return null;
};

// Invalidate Leaflet size on mount and resize (also when toggling fullscreen)
const MapResizer = ({ isFullscreen }) => {
  const map = useMap();
  useEffect(() => {
    const timer = setTimeout(() => map.invalidateSize(), 100);
    const ro = new ResizeObserver(() => map.invalidateSize());
    ro.observe(map.getContainer());
    return () => {
      clearTimeout(timer);
      ro.disconnect();
    };
  }, [map, isFullscreen]);
  return null;
};

// Expose imperative flyTo to parent recenter control
const MapControllerBridge = ({ onReady }) => {
  const map = useMap();
  useEffect(() => {
    onReady?.(map);
  }, [map, onReady]);
  return null;
};

// FitBounds ONLY once on first load
const FitBoundsOnce = ({ positions }) => {
  const map = useMap();
  const fitted = useRef(false);
  useEffect(() => {
    if (!fitted.current && positions.length > 0) {
      fitted.current = true;
      const bounds = latLngBounds(positions);
      map.fitBounds(bounds, { padding: [50, 50], maxZoom: 14 });
    }
  }, [positions, map]);
  return null;
};

// Curved arc flyTo when selecting a marker
const FlyToMarker = ({ flyToId, markers, reduced }) => {
  const map = useMap();
  const prevId = useRef(null);
  useEffect(() => {
    if (flyToId && flyToId !== prevId.current) {
      prevId.current = flyToId;
      const m = markers.find((mk) => mk.id === flyToId);
      if (m) {
        map.flyTo([m.lat, m.lng], 15, {
          duration: reduced ? 0 : 0.75,
          easeLinearity: 0.25,
        });
      }
    }
  }, [flyToId, markers, map, reduced]);
  return null;
};

const MapClickHandler = ({ onMapClick }) => {
  useMapEvents({
    click(e) {
      onMapClick?.(e.latlng.lat, e.latlng.lng);
    },
  });
  return null;
};

const TILE_ERROR_THRESHOLD = 6;
const TILE_ERROR_WINDOW_MS = 10_000;

// Sliding-window tile error detector (triggers after 6 errors within 10s)
const TileErrorHandler = ({ activeKey, onTileErrorBurst }) => {
  const map = useMap();
  const errorTimestamps = useRef([]);
  const onBurstRef = useRef(onTileErrorBurst);

  useEffect(() => {
    onBurstRef.current = onTileErrorBurst;
  }, [onTileErrorBurst]);

  useEffect(() => {
    errorTimestamps.current = [];
  }, [activeKey]);

  useEffect(() => {
    let lastWarnTime = 0;
    const handleError = (e) => {
      const now = Date.now();
      if (now - lastWarnTime > 10000) {
        console.warn('map tile failed', e.error?.status || e.tile?.src || '');
        lastWarnTime = now;
      }
      errorTimestamps.current = errorTimestamps.current.filter(
        (t) => now - t <= TILE_ERROR_WINDOW_MS
      );
      errorTimestamps.current.push(now);
      if (errorTimestamps.current.length >= TILE_ERROR_THRESHOLD) {
        errorTimestamps.current = [];
        onBurstRef.current?.();
      }
    };
    map.on('tileerror', handleError);
    return () => {
      map.off('tileerror', handleError);
    };
  }, [map]);
  return null;
};

// Marker icon builders
const createDonorDotIcon = (animatePulse) =>
  divIcon({
    className: '',
    html: `<div style="position:relative;width:28px;height:28px;">
      ${
        animatePulse
          ? '<div style="position:absolute;inset:0;background:rgba(59,130,246,0.32);border-radius:50%;animation:gh-pulse-ring 2.2s ease-out infinite;"></div>'
          : ''
      }
      <div style="position:absolute;top:4px;left:4px;width:20px;height:20px;background:#3B82F6;border-radius:50%;border:3px solid white;box-shadow:0 2px 8px rgba(0,0,0,0.4);"></div>
    </div>
    <style>@keyframes gh-pulse-ring{0%{transform:scale(1);opacity:0.95}100%{transform:scale(2.5);opacity:0}}</style>`,
    iconSize: [28, 28],
    iconAnchor: [14, 14],
  });

export const createHospitalIcon = (bloodGroup, urgency, animatePulse = true) => {
  const color = URGENCY_HEX[urgency] || URGENCY_HEX.ROUTINE;
  const pulse =
    urgency === 'CRITICAL' && animatePulse
      ? 'animation:gh-critical-pulse 1.6s ease-in-out infinite;'
      : '';
  return divIcon({
    className: 'gh-marker-enter',
    html: `<div style="position:relative;">
      <div style="width:40px;height:48px;position:relative;">
        <svg viewBox="0 0 40 48" width="40" height="48" xmlns="http://www.w3.org/2000/svg">
          <path d="M20 47 C20 47 38 30 38 18 C38 8 30 0 20 0 C10 0 2 8 2 18 C2 30 20 47 20 47Z" fill="${color}" stroke="white" stroke-width="2" ${pulse ? `style="${pulse}"` : ''}/>
        </svg>
        <div style="position:absolute;top:6px;left:0;width:40px;text-align:center;color:white;font-weight:bold;font-size:11px;line-height:24px;text-shadow:0 1px 2px rgba(0,0,0,0.5);">${bloodGroup || 'H'}</div>
      </div>
      ${urgency === 'CRITICAL' ? '<style>@keyframes gh-critical-pulse{0%,100%{opacity:1}50%{opacity:0.55}}</style>' : ''}
    </div>`,
    iconSize: [40, 48],
    iconAnchor: [20, 48],
    popupAnchor: [0, -48],
  });
};

const draggablePinIcon = divIcon({
  className: '',
  html: `<div style="width:32px;height:32px;background:#FF2D55;border-radius:50%;border:3px solid white;box-shadow:0 2px 12px rgba(0,0,0,0.4);cursor:grab;"></div>`,
  iconSize: [32, 32],
  iconAnchor: [16, 16],
});

const buildClusterIcon = (cluster) => {
  const count = cluster.getChildCount();
  return divIcon({
    html: `<div style="width:38px;height:38px;border-radius:50%;background:rgba(255,45,85,0.92);border:2px solid #FFB020;color:white;font-weight:700;font-size:13px;display:flex;align-items:center;justify-content:center;box-shadow:0 4px 14px rgba(0,0,0,0.45);">${count}</div>`,
    className: '',
    iconSize: [38, 38],
  });
};

// Legend
const Legend = memo(() => (
  <div className="absolute bottom-4 left-4 z-[1000] glass p-3 rounded-xl text-xs space-y-1.5 pointer-events-auto">
    <div className="font-semibold text-white/80 mb-1">Urgency</div>
    {[
      { label: 'Critical', color: URGENCY_HEX.CRITICAL },
      { label: 'Urgent', color: URGENCY_HEX.URGENT },
      { label: 'Routine', color: URGENCY_HEX.ROUTINE },
    ].map((u) => (
      <div key={u.label} className="flex items-center gap-2">
        <span className="w-3 h-3 rounded-full" style={{ background: u.color }} />
        <span className="text-white/70">{u.label}</span>
      </div>
    ))}
  </div>
));
Legend.displayName = 'Legend';


// Main MapView component
const MapView = memo(
  ({
    center = [15.5, 80.0],
    zoom = 12,
    markers = [],
    donorPosition,
    alertRadiusKm,
    onMapClick,
    draggablePin,
    onPinDrag,
    onMarkerClick,
    flyToId,
    showControls = true,
    showLegend = false,
    emptyMessage,
    tileConfig = MAP_TILE_CONFIG,
    className = '',
    style,
    minHeight = '400px',
  }) => {
    const activeConfig = tileConfig || MAP_TILE_CONFIG;
    const reduced = useReducedMotionSafe();
    const pageVisible = usePageVisible();
    const animatePulses = !reduced && pageVisible;

    const initialTileUrl = activeConfig.url || activeConfig.fallbackUrl || '';
    const [activeTileUrl, setActiveTileUrl] = useState(initialTileUrl);
    const [usingFallback, setUsingFallback] = useState(
      !activeConfig.url && Boolean(activeConfig.fallbackUrl)
    );
    const [tileError, setTileError] = useState(!initialTileUrl);
    const [tileGeneration, setTileGeneration] = useState(0);
    const [isFullscreen, setIsFullscreen] = useState(false);

    const initialCenterRef = useRef(center);
    const initialZoomRef = useRef(zoom);
    const isMobileRef = useRef(typeof window !== 'undefined' && window.innerWidth < 768);
    const containerRef = useRef(null);
    const mapInstanceRef = useRef(null);

    useEffect(() => {
      const nextUrl = activeConfig.url || activeConfig.fallbackUrl || '';
      setActiveTileUrl(nextUrl);
      setUsingFallback(!activeConfig.url && Boolean(activeConfig.fallbackUrl));
      setTileError(!nextUrl);
      setTileGeneration((g) => g + 1);
    }, [activeConfig.url, activeConfig.fallbackUrl]);

    const allPositions = useMemo(() => {
      const pts = [];
      if (donorPosition) pts.push([donorPosition.lat, donorPosition.lng]);
      markers.forEach((m) => pts.push([m.lat, m.lng]));
      return pts;
    }, [donorPosition, markers]);

    const donorIcon = useMemo(() => createDonorDotIcon(animatePulses), [animatePulses]);

    const markerElements = useMemo(
      () =>
        markers.map((m) => (
          <Marker
            key={m.id}
            position={[m.lat, m.lng]}
            icon={m.icon || createHospitalIcon(m.bloodGroup, m.urgency, animatePulses)}
            eventHandlers={{
              click: () => onMarkerClick?.(m.id),
            }}
          >
            {m.popup && (
              <Popup>
                <div className="text-sm space-y-2 min-w-[200px]">{m.popup}</div>
              </Popup>
            )}
          </Marker>
        )),
      [markers, onMarkerClick, animatePulses]
    );

    const handleTileErrorBurst = useCallback(() => {
      if (!usingFallback && activeConfig.fallbackUrl && activeTileUrl !== activeConfig.fallbackUrl) {
        setUsingFallback(true);
        setActiveTileUrl(activeConfig.fallbackUrl);
        setTileError(false);
        setTileGeneration((g) => g + 1);
        return;
      }
      setTileError(true);
    }, [usingFallback, activeConfig.fallbackUrl, activeTileUrl]);

    const handleRetry = useCallback(() => {
      const nextUrl = activeConfig.url || activeConfig.fallbackUrl || '';
      setUsingFallback(!activeConfig.url && Boolean(activeConfig.fallbackUrl));
      setActiveTileUrl(nextUrl);
      setTileError(!nextUrl);
      setTileGeneration((g) => g + 1);
    }, [activeConfig.url, activeConfig.fallbackUrl]);

    const handleRecenter = useCallback(() => {
      const map = mapInstanceRef.current;
      if (!map) return;
      const target = donorPosition
        ? [donorPosition.lat, donorPosition.lng]
        : initialCenterRef.current;
      map.flyTo(target, initialZoomRef.current, {
        duration: reduced ? 0 : 0.65,
        easeLinearity: 0.25,
      });
    }, [donorPosition, reduced]);

    const handleToggleFullscreen = useCallback(() => {
      setIsFullscreen((prev) => {
        const next = !prev;
        const el = containerRef.current;
        if (next && typeof el?.requestFullscreen === 'function') {
          el.requestFullscreen().catch(() => {});
        } else if (!next && document.fullscreenElement && typeof document.exitFullscreen === 'function') {
          document.exitFullscreen().catch(() => {});
        }
        return next;
      });
    }, []);

    const isStaticMode = tileError || !activeTileUrl;
    const applyInvertFilter =
      !isStaticMode && !activeConfig.isDarkTiles && !isDarkBasemapUrl(activeTileUrl);

    return (
      <div
        ref={containerRef}
        className={`relative rounded-2xl overflow-hidden bg-midnight ${
          isFullscreen ? 'fixed inset-3 z-[9990] h-[calc(100vh-1.5rem)]' : ''
        } ${className}`}
        style={isFullscreen ? undefined : { minHeight, ...style }}
      >
        {/* Subtle static coordinate grid shown when key is missing or tile requests fail */}
        {isStaticMode && (
          <div
            data-testid="map-static-grid"
            aria-hidden="true"
            className="absolute inset-0 z-[1] pointer-events-none"
            style={{
              backgroundColor: '#0B0A1F',
              backgroundImage:
                'linear-gradient(to right, rgba(255,255,255,0.035) 1px, transparent 1px), linear-gradient(to bottom, rgba(255,255,255,0.035) 1px, transparent 1px)',
              backgroundSize: '40px 40px',
            }}
          />
        )}

        {/* Soft dark vignette */}
        <div
          className="absolute inset-0 z-[500] pointer-events-none rounded-2xl"
          style={{ boxShadow: 'inset 0 0 72px rgba(0,0,0,0.5)' }}
        />

        <MapContainer
          center={initialCenterRef.current}
          zoom={initialZoomRef.current}
          minZoom={2}
          maxZoom={activeConfig.maxZoom}
          worldCopyJump={true}
          zoomSnap={0.5}
          zoomDelta={0.5}
          maxBoundsViscosity={0.8}
          attributionControl={{ position: 'bottomleft', prefix: false }}
          className="w-full h-full relative z-[2]"
          style={{
            height: '100%',
            width: '100%',
            borderRadius: '1rem',
            background: isStaticMode ? 'transparent' : '#0B0A1F',
          }}
        >
          <DarkMapStyles applyInvertFilter={applyInvertFilter} enableFadeIn={!reduced} />
          <MapResizer isFullscreen={isFullscreen} />
          <MapControllerBridge onReady={(m) => { mapInstanceRef.current = m; }} />
          <TileErrorHandler activeKey={tileGeneration} onTileErrorBurst={handleTileErrorBurst} />

          {!isStaticMode && (
            <TileLayer
              key={`${activeTileUrl}-${tileGeneration}`}
              url={activeTileUrl}
              attribution='&copy; <a href="https://www.maptiler.com/copyright/" target="_blank" rel="noopener">MapTiler</a> &copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap contributors</a>'
              subdomains={activeConfig.subdomains || 'abc'}
              maxZoom={activeConfig.maxZoom}
              keepBuffer={activeConfig.keepBuffer ?? 2}
              updateWhenIdle={isMobileRef.current}
              updateWhenZooming={!isMobileRef.current}
              errorTileUrl="data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7"
            />
          )}

          {allPositions.length > 0 && <FitBoundsOnce positions={allPositions} />}
          {flyToId && <FlyToMarker flyToId={flyToId} markers={markers} reduced={reduced} />}
          {onMapClick && <MapClickHandler onMapClick={onMapClick} />}

          {/* Donor position dot + accuracy circle */}
          {donorPosition && (
            <>
              <Marker position={[donorPosition.lat, donorPosition.lng]} icon={donorIcon}>
                <Popup>
                  <div className="text-sm font-semibold">Your location</div>
                </Popup>
              </Marker>
              {donorPosition.accuracy && (
                <Circle
                  center={[donorPosition.lat, donorPosition.lng]}
                  radius={donorPosition.accuracy}
                  pathOptions={{ color: '#3B82F6', fillColor: '#3B82F6', fillOpacity: 0.1, weight: 1 }}
                />
              )}
            </>
          )}

          {/* Alert radius circles */}
          {donorPosition && alertRadiusKm && (
            <>
              <Circle
                center={[donorPosition.lat, donorPosition.lng]}
                radius={alertRadiusKm * 1000}
                pathOptions={{ color: '#FFB020', dashArray: '8 6', fillOpacity: 0, weight: 2 }}
              />
              {[5, 10, 25]
                .filter((d) => d <= alertRadiusKm)
                .map((d) => (
                  <Circle
                    key={d}
                    center={[donorPosition.lat, donorPosition.lng]}
                    radius={d * 1000}
                    pathOptions={{
                      color: 'rgba(255,255,255,0.16)',
                      dashArray: '4 8',
                      fillOpacity: 0,
                      weight: 1,
                    }}
                  />
                ))}
            </>
          )}

          {/* Clustered Hospital markers */}
          {markers.length > 0 && (
            <MarkerClusterGroup chunkedLoading iconCreateFunction={buildClusterIcon}>
              {markerElements}
            </MarkerClusterGroup>
          )}

          {/* Draggable pin (LocationPicker) */}
          {draggablePin && (
            <Marker
              position={[draggablePin.lat, draggablePin.lng]}
              icon={draggablePinIcon}
              draggable={true}
              eventHandlers={{
                dragend: (e) => {
                  const pos = e.target.getLatLng();
                  onPinDrag?.(pos.lat, pos.lng);
                },
              }}
            />
          )}
        </MapContainer>

        {/* 44px Recenter & Fullscreen controls */}
        {showControls && (
          <div className="absolute top-3 right-3 z-[1000] flex flex-col gap-2 pointer-events-auto">
            <button
              type="button"
              onClick={handleRecenter}
              className="w-11 h-11 min-w-[44px] min-h-[44px] rounded-xl bg-midnight/90 border border-white/15 text-white/80 hover:text-gold hover:bg-midnight flex items-center justify-center transition-colors shadow-lg"
              aria-label="Recenter map"
              title="Recenter map"
            >
              <Crosshair className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={handleToggleFullscreen}
              className="w-11 h-11 min-w-[44px] min-h-[44px] rounded-xl bg-midnight/90 border border-white/15 text-white/80 hover:text-gold hover:bg-midnight flex items-center justify-center transition-colors shadow-lg"
              aria-label={isFullscreen ? 'Exit fullscreen' : 'Fullscreen map'}
              aria-pressed={isFullscreen}
              title={isFullscreen ? 'Exit fullscreen' : 'Fullscreen map'}
            >
              {isFullscreen ? <Minimize2 className="w-4 h-4" /> : <Maximize2 className="w-4 h-4" />}
            </button>
          </div>
        )}



        {/* Legend */}
        {showLegend && <Legend />}

        {/* Non-blocking status message (markers, circles, list, and zoom keep working) */}
        {isStaticMode && (
          <div
            role="status"
            className="absolute top-3 left-1/2 -translate-x-1/2 z-[1001] pointer-events-auto glass px-4 py-2 rounded-full border border-white/15 flex items-center gap-3 text-xs text-white/90 shadow-lg"
          >
            <span>Map details are loading slowly</span>
            <button
              type="button"
              onClick={handleRetry}
              className="text-gold font-semibold hover:underline"
            >
              Retry
            </button>
          </div>
        )}

        {/* Empty state overlay */}
        {emptyMessage && markers.length === 0 && (
          <div className="absolute inset-0 z-[999] flex items-center justify-center pointer-events-none">
            <div className="glass px-6 py-4 rounded-2xl text-sm text-white/60 pointer-events-auto">
              {emptyMessage}
            </div>
          </div>
        )}
      </div>
    );
  }
);
MapView.displayName = 'MapView';

export default MapView;

/**
 * MapLibreGLMap - 3D map using MapLibre GL JS with 3D buildings for Ongole area
 * Same props as MapView for compatibility
 */
import { useEffect, useRef, useState } from 'react';
import * as maplibregl from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url';
import { Crosshair, Box } from 'lucide-react';
import { buildVectorStyleUrl } from '../config/mapConfig';
import { hospitals as hospitalsApi } from '../lib/api';

maplibregl.setWorkerUrl(workerUrl);

const ONGOLE = { lat: 15.5057, lng: 80.0499 };

const getUrgencyColor = (urgency) => {
  if (urgency === 'CRITICAL') return '#DC2626';
  if (urgency === 'URGENT') return '#F97316';
  return '#3B82F6';
};

export default function MapLibreGLMap({
  center = [ONGOLE.lat, ONGOLE.lng],
  zoom = 13,
  markers = [],
  donorPosition,
  alertRadiusKm,
  onMarkerClick,
  flyToId,
  showControls = true,
  showLegend = false,
  className = '',
  style,
  minHeight = '400px',
  onError
}) {
  const mapContainer = useRef(null);
  const map = useRef(null);
  const donorMarker = useRef(null);
  const donorPosRef = useRef(null);
  const radiusRef = useRef(null);
  const hospitalFetchState = useRef({ lastLat: null, lastLng: null, lastRadius: null, lastTime: 0, inFlight: false, errorLogged: false });
  const [loaded, setLoaded] = useState(false);
  const [is3D, setIs3D] = useState(true);
  const isMobile = typeof window !== 'undefined' && window.innerWidth < 768;

  // Update refs when props change
  useEffect(() => {
    donorPosRef.current = donorPosition;
    radiusRef.current = alertRadiusKm;
  }, [donorPosition, alertRadiusKm]);

  useEffect(() => {
    if (map.current) return;

    try {
      const apiKey = import.meta.env.VITE_MAP_API_KEY;
      if (!apiKey || apiKey.trim().length === 0) {
        onError?.();
        return;
      }

      const styleUrl = buildVectorStyleUrl('streets', apiKey);

      map.current = new maplibregl.Map({
        container: mapContainer.current,
        style: styleUrl,
        center: [center[1], center[0]],
        zoom: zoom,
        pitch: isMobile ? 35 : 50,
        bearing: -17.6,
        minZoom: 3,
        maxZoom: 19,
        attributionControl: false
      });

      // Compact attribution behind "i" button
      map.current.addControl(
        new maplibregl.AttributionControl({ compact: true }),
        'bottom-left'
      );

      map.current.addControl(
        new maplibregl.NavigationControl({ showCompass: true, showZoom: true }), 
        'bottom-right'
      );

      map.current.on('load', () => {
        // 3D buildings with error isolation
        try {
          const layers = map.current.getStyle().layers;
          let labelLayerId;
          for (let i = 0; i < layers.length; i++) {
            if (layers[i].type === 'symbol' && layers[i].layout['text-field']) {
              labelLayerId = layers[i].id;
              break;
            }
          }

          // Find vector source dynamically
          const sources = map.current.getStyle().sources;
          let vectorSource = 'maptiler_planet';
          for (const [name, src] of Object.entries(sources)) {
            if (src.type === 'vector') {
              vectorSource = name;
              break;
            }
          }

          map.current.addLayer({
            id: 'building-3d',
            source: vectorSource,
            'source-layer': 'building',
            type: 'fill-extrusion',
            minzoom: 14,
            filter: ['!has', 'hide_3d'],
            paint: {
              'fill-extrusion-color': '#aaa',
              'fill-extrusion-height': ['get', 'height'],
              'fill-extrusion-base': ['get', 'min_height'],
              'fill-extrusion-opacity': 0.6
            }
          }, labelLayerId);
        } catch (err) {
          if (import.meta.env.DEV) console.warn('3D buildings failed:', err);
        }

        // Font lookup with fallback
        try {
          const fontLayers = map.current.getStyle().layers.filter(l => l.type === 'symbol' && l.layout && l.layout['text-font']);
          if (fontLayers.length > 0 && fontLayers[0].layout['text-font']) {
            window.__mapFont = fontLayers[0].layout['text-font'];
          }
        } catch (err) {
          if (import.meta.env.DEV) console.warn('Font lookup failed:', err);
        }

        // Hide style's hospital POI icons
        try {
          const styleLayers = map.current.getStyle().layers;
          styleLayers.forEach(layer => {
            if (layer.id.includes('hospital') || layer.id.includes('medical')) {
              map.current.setLayoutProperty(layer.id, 'visibility', 'none');
            }
          });
        } catch (err) {
          if (import.meta.env.DEV) console.warn('POI hide failed:', err);
        }

        // Add hospitals source
        map.current.addSource('hospitals', {
          type: 'geojson',
          data: { type: 'FeatureCollection', features: [] }
        });

        // Hospital red circle
        map.current.addLayer({
          id: 'hospital-circle',
          type: 'circle',
          source: 'hospitals',
          paint: {
            'circle-radius': 10,
            'circle-color': '#DC2626',
            'circle-stroke-width': 2,
            'circle-stroke-color': '#fff'
          }
        });

        // Hospital white "+" symbol
        map.current.addLayer({
          id: 'hospital-symbol',
          type: 'symbol',
          source: 'hospitals',
          layout: {
            'text-field': '+',
            'text-size': 16,
            'text-font': window.__mapFont || ['Open Sans Bold', 'Arial Unicode MS Bold']
          },
          paint: {
            'text-color': '#fff'
          }
        });

        // Hospital name labels from zoom 13
        map.current.addLayer({
          id: 'hospital-labels',
          type: 'symbol',
          source: 'hospitals',
          minzoom: 13,
          layout: {
            'text-field': ['get', 'name'],
            'text-size': 11,
            'text-offset': [0, 1.5],
            'text-anchor': 'top',
            'text-font': window.__mapFont || ['Open Sans Semibold', 'Arial Unicode MS Regular']
          },
          paint: {
            'text-color': '#1f2937',
            'text-halo-color': '#fff',
            'text-halo-width': 1.5
          }
        });

        // Hospital click popup function
        const showHospitalPopup = (h, coords) => {
          const lat = Number(coords[1]);
          const lng = Number(coords[0]);
          const mapsUrl = `https://www.google.com/maps/search/?api=1&query=${lat.toFixed(6)},${lng.toFixed(6)}`;
          
          const div = document.createElement('div');
          div.style.cssText = 'padding:8px;min-width:200px;';
          
          const title = document.createElement('div');
          title.style.cssText = 'font-weight:600;margin-bottom:4px;';
          title.textContent = h.name;
          div.appendChild(title);
          
          const city = document.createElement('div');
          city.style.cssText = 'font-size:12px;color:#6b7280;margin-bottom:2px;';
          city.textContent = h.city;
          div.appendChild(city);
          
          const addr = document.createElement('div');
          addr.style.cssText = 'font-size:12px;color:#6b7280;margin-bottom:6px;';
          addr.textContent = h.address;
          div.appendChild(addr);
          
          if (h.open24x7 === 'true') {
            const open = document.createElement('div');
            open.style.cssText = 'font-size:11px;color:#059669;margin-bottom:8px;';
            open.textContent = '24/7 Open';
            div.appendChild(open);
          }
          
          const link = document.createElement('a');
          link.href = mapsUrl;
          link.target = '_blank';
          link.rel = 'noopener noreferrer';
          link.style.cssText = 'display:inline-block;padding:6px 12px;background:#3b82f6;color:white;text-decoration:none;border-radius:6px;font-size:12px;';
          link.textContent = 'Open in Google Maps';
          div.appendChild(link);
          
          new maplibregl.Popup().setLngLat(coords).setDOMContent(div).addTo(map.current);
        };

        map.current.on('click', 'hospital-circle', (e) => {
          showHospitalPopup(e.features[0].properties, e.features[0].geometry.coordinates);
        });

        map.current.on('click', 'hospital-symbol', (e) => {
          showHospitalPopup(e.features[0].properties, e.features[0].geometry.coordinates);
        });

        map.current.on('mouseenter', 'hospital-circle', () => {
          map.current.getCanvas().style.cursor = 'pointer';
        });
        map.current.on('mouseleave', 'hospital-circle', () => {
          map.current.getCanvas().style.cursor = '';
        });

        map.current.on('mouseenter', 'hospital-symbol', () => {
          map.current.getCanvas().style.cursor = 'pointer';
        });
        map.current.on('mouseleave', 'hospital-symbol', () => {
          map.current.getCanvas().style.cursor = '';
        });

        // Add requests source with clustering
        map.current.addSource('requests', {
          type: 'geojson',
          data: { type: 'FeatureCollection', features: [] },
          cluster: true,
          clusterRadius: 50,
          clusterMaxZoom: 14
        });

        // Cluster circles
        map.current.addLayer({
          id: 'clusters',
          type: 'circle',
          source: 'requests',
          filter: ['has', 'point_count'],
          paint: {
            'circle-color': '#3B82F6',
            'circle-radius': [
              'step',
              ['get', 'point_count'],
              15,
              5, 20,
              10, 25
            ],
            'circle-stroke-width': 2,
            'circle-stroke-color': '#fff'
          }
        });

        // Cluster count
        map.current.addLayer({
          id: 'cluster-count',
          type: 'symbol',
          source: 'requests',
          filter: ['has', 'point_count'],
          layout: {
            'text-field': '{point_count_abbreviated}',
            'text-font': window.__mapFont || ['Open Sans Bold', 'Arial Unicode MS Bold'],
            'text-size': 12
          },
          paint: {
            'text-color': '#fff'
          }
        });

        // Unclustered request points
        map.current.addLayer({
          id: 'unclustered-point',
          type: 'circle',
          source: 'requests',
          filter: ['!', ['has', 'point_count']],
          paint: {
            'circle-radius': 10,
            'circle-color': ['get', 'color'],
            'circle-stroke-width': 2,
            'circle-stroke-color': '#fff'
          }
        });

        // Blood group badge on unclustered points
        map.current.addLayer({
          id: 'unclustered-label',
          type: 'symbol',
          source: 'requests',
          filter: ['!', ['has', 'point_count']],
          layout: {
            'text-field': ['get', 'label'],
            'text-font': window.__mapFont || ['Open Sans Bold', 'Arial Unicode MS Bold'],
            'text-size': 10
          },
          paint: {
            'text-color': '#fff'
          }
        });

        // Cluster click to zoom
        map.current.on('click', 'clusters', (e) => {
          const features = map.current.queryRenderedFeatures(e.point, { layers: ['clusters'] });
          const clusterId = features[0].properties.cluster_id;
          map.current.getSource('requests').getClusterExpansionZoom(clusterId, (err, zoom) => {
            if (err) return;
            map.current.easeTo({
              center: features[0].geometry.coordinates,
              zoom: zoom
            });
          });
        });

        // Request popup
        const showRequestPopup = (r, coords) => {
          const div = document.createElement('div');
          div.style.cssText = 'padding:8px;min-width:200px;';
          
          const title = document.createElement('div');
          title.style.cssText = 'font-weight:600;margin-bottom:4px;';
          title.textContent = `${r.bloodGroup} - ${r.unitsNeeded} units`;
          div.appendChild(title);
          
          const urgency = document.createElement('div');
          urgency.style.cssText = `font-size:11px;margin-bottom:4px;color:${getUrgencyColor(r.urgency)};font-weight:600;`;
          urgency.textContent = r.urgency;
          div.appendChild(urgency);
          
          const hospital = document.createElement('div');
          hospital.style.cssText = 'font-size:12px;color:#6b7280;margin-bottom:6px;';
          hospital.textContent = r.hospitalName || 'Hospital';
          div.appendChild(hospital);
          
          const btn = document.createElement('button');
          btn.style.cssText = 'display:inline-block;padding:6px 12px;background:#3b82f6;color:white;border:none;border-radius:6px;font-size:12px;cursor:pointer;';
          btn.textContent = 'Open request';
          btn.onclick = () => onMarkerClick?.(r.id);
          div.appendChild(btn);
          
          new maplibregl.Popup().setLngLat(coords).setDOMContent(div).addTo(map.current);
        };

        map.current.on('click', 'unclustered-point', (e) => {
          showRequestPopup(e.features[0].properties, e.features[0].geometry.coordinates);
        });

        map.current.on('mouseenter', 'clusters', () => {
          map.current.getCanvas().style.cursor = 'pointer';
        });
        map.current.on('mouseleave', 'clusters', () => {
          map.current.getCanvas().style.cursor = '';
        });

        map.current.on('mouseenter', 'unclustered-point', () => {
          map.current.getCanvas().style.cursor = 'pointer';
        });
        map.current.on('mouseleave', 'unclustered-point', () => {
          map.current.getCanvas().style.cursor = '';
        });

        // Donor radius circle source
        map.current.addSource('donor-radius', {
          type: 'geojson',
          data: { type: 'FeatureCollection', features: [] }
        });

        map.current.addLayer({
          id: 'donor-radius-circle',
          type: 'line',
          source: 'donor-radius',
          paint: {
            'line-color': '#FFB020',
            'line-width': 2,
            'line-opacity': 0.6,
            'line-dasharray': [4, 4]
          }
        });

        // Verify layers in DEV
        if (import.meta.env.DEV) {
          const layers = ['hospital-circle', 'hospital-symbol', 'hospital-labels'];
          layers.forEach(id => {
            if (!map.current.getLayer(id)) console.warn(`Layer ${id} not added`);
          });
        }

        setLoaded(true);
      });

      map.current.on('error', (e) => {
        const errMsg = e.error?.message || e.error?.status || '';
        const status = e.error?.status;
        if (status === 401 || status === 403 || errMsg.includes('Worker') || errMsg.includes('WebGL') || errMsg.includes('style')) {
          onError?.();
        }
      });

      map.current.on('moveend', () => {
        const currentZoom = map.current.getZoom();
        const currentCenter = map.current.getCenter();
        const distFromOngole = Math.sqrt(
          Math.pow(currentCenter.lat - ONGOLE.lat, 2) + 
          Math.pow(currentCenter.lng - ONGOLE.lng, 2)
        );

        if (currentZoom < 10 || distFromOngole > 0.3) {
          map.current.easeTo({ pitch: 0, duration: 800 });
        }
      });

    } catch (err) {
      console.error('MapLibre init failed:', err);
      onError?.();
    }

    return () => {
      if (map.current) {
        map.current.remove();
        map.current = null;
      }
    };
  }, []);

  // Update donor marker position (never remount)
  useEffect(() => {
    if (!map.current || !loaded || !donorPosition) return;

    if (!donorMarker.current) {
      const el = document.createElement('div');
      el.style.cssText = 'width:16px;height:16px;border-radius:50%;background:#3B82F6;border:2px solid white;box-shadow:0 2px 8px rgba(0,0,0,0.3);';
      donorMarker.current = new maplibregl.Marker({ element: el })
        .setLngLat([donorPosition.lng, donorPosition.lat])
        .addTo(map.current);
    } else {
      donorMarker.current.setLngLat([donorPosition.lng, donorPosition.lat]);
    }

    // Update radius circle
    if (alertRadiusKm) {
      const radiusMeters = alertRadiusKm * 1000;
      const steps = 64;
      const coords = [];
      for (let i = 0; i <= steps; i++) {
        const angle = (i / steps) * 2 * Math.PI;
        const dx = radiusMeters * Math.cos(angle);
        const dy = radiusMeters * Math.sin(angle);
        const dLat = dy / 111000;
        const dLng = dx / (111000 * Math.cos(donorPosition.lat * Math.PI / 180));
        coords.push([donorPosition.lng + dLng, donorPosition.lat + dLat]);
      }

      const source = map.current.getSource('donor-radius');
      if (source) {
        source.setData({
          type: 'Feature',
          geometry: { type: 'LineString', coordinates: coords }
        });
      }
    }
  }, [loaded, donorPosition, alertRadiusKm]);

  // Fetch hospitals - single path, no interval, smart refetch only on movement/time
  useEffect(() => {
    if (!map.current || !loaded) return;

    let checkTimer;
    const checkAndFetch = async () => {
      const pos = donorPosRef.current;
      const radius = radiusRef.current;
      const state = hospitalFetchState.current;

      if (!pos || !radius) return;

      const { lat, lng } = pos;
      
      // Validate params
      if (!Number.isFinite(lat) || !Number.isFinite(lng) || lat < 8 || lat > 37 || lng < 68 || lng > 97.5) {
        return;
      }
      if (!Number.isFinite(radius) || radius < 1 || radius > 100) {
        return;
      }

      const now = Date.now();
      const timeSince = now - state.lastTime;
      const distKm = state.lastLat && state.lastLng 
        ? Math.sqrt(Math.pow((lat - state.lastLat) * 111, 2) + Math.pow((lng - state.lastLng) * 111 * Math.cos(lat * Math.PI / 180), 2))
        : Infinity;

      // Skip if: in-flight, or (fetched before AND <1km move AND <60s elapsed)
      if (state.inFlight) return;
      if (state.lastTime > 0 && distKm < 1 && timeSince < 60000) return;

      state.inFlight = true;
      state.errorLogged = false;

      try {
        const data = await hospitalsApi.nearby(lat, lng, radius);
        
        const features = data.map(h => ({
          type: 'Feature',
          geometry: { type: 'Point', coordinates: [h.longitude, h.latitude] },
          properties: {
            id: h.id,
            name: h.name,
            city: h.city,
            address: h.address,
            open24x7: String(h.open24x7)
          }
        }));

        const source = map.current?.getSource('hospitals');
        if (source) {
          source.setData({ type: 'FeatureCollection', features });
          if (import.meta.env.DEV) {
            console.log(`Hospitals fetched: ${features.length} features`);
          }
        }

        state.lastLat = lat;
        state.lastLng = lng;
        state.lastRadius = radius;
        state.lastTime = now;
      } catch (err) {
        if (import.meta.env.DEV && !state.errorLogged) {
          console.error(`Hospital fetch failed: /api/v1/hospitals/nearby?lat=${lat}&lng=${lng}&radiusKm=${radius}`, err.message || err);
          state.errorLogged = true;
        }
        // Back off 60s on error
        state.lastTime = now;
      } finally {
        state.inFlight = false;
      }
    };

    // Initial fetch
    checkAndFetch();

    // Check every 10s whether we need to refetch
    checkTimer = setInterval(checkAndFetch, 10000);

    return () => {
      if (checkTimer) clearInterval(checkTimer);
    };
  }, [loaded]);

  // Update requests source when markers change
  useEffect(() => {
    if (!map.current || !loaded) return;

    const features = markers.map(m => ({
      type: 'Feature',
      geometry: { type: 'Point', coordinates: [m.lng, m.lat] },
      properties: {
        id: m.id,
        bloodGroup: m.bloodGroup,
        unitsNeeded: m.unitsNeeded,
        urgency: m.urgency,
        hospitalName: m.hospitalName,
        color: getUrgencyColor(m.urgency),
        label: `${m.bloodGroup} ${m.unitsNeeded}U`
      }
    }));

    const source = map.current.getSource('requests');
    if (source) {
      source.setData({ type: 'FeatureCollection', features });
    }
  }, [loaded, markers]);

  // flyTo marker when flyToId changes
  useEffect(() => {
    if (!map.current || !loaded || !flyToId) return;

    const marker = markers.find(m => m.id === flyToId);
    if (marker) {
      map.current.flyTo({
        center: [marker.lng, marker.lat],
        zoom: Math.max(14, map.current.getZoom()),
        duration: 800
      });

      // Open popup after fly completes
      setTimeout(() => {
        const coords = [marker.lng, marker.lat];
        const div = document.createElement('div');
        div.style.cssText = 'padding:8px;min-width:200px;';
        
        const title = document.createElement('div');
        title.style.cssText = 'font-weight:600;margin-bottom:4px;';
        title.textContent = `${marker.bloodGroup} - ${marker.unitsNeeded} units`;
        div.appendChild(title);
        
        const urgency = document.createElement('div');
        urgency.style.cssText = `font-size:11px;margin-bottom:4px;color:${getUrgencyColor(marker.urgency)};font-weight:600;`;
        urgency.textContent = marker.urgency;
        div.appendChild(urgency);
        
        const hospital = document.createElement('div');
        hospital.style.cssText = 'font-size:12px;color:#6b7280;margin-bottom:6px;';
        hospital.textContent = marker.hospitalName || 'Hospital';
        div.appendChild(hospital);
        
        const btn = document.createElement('button');
        btn.style.cssText = 'display:inline-block;padding:6px 12px;background:#3b82f6;color:white;border:none;border-radius:6px;font-size:12px;cursor:pointer;';
        btn.textContent = 'Open request';
        btn.onclick = () => onMarkerClick?.(marker.id);
        div.appendChild(btn);
        
        new maplibregl.Popup().setLngLat(coords).setDOMContent(div).addTo(map.current);
      }, 850);
    }
  }, [loaded, flyToId, markers, onMarkerClick]);

  const handleRecenter = () => {
    if (!map.current) return;
    const target = donorPosition 
      ? [donorPosition.lng, donorPosition.lat]
      : [center[1], center[0]];
    map.current.flyTo({ center: target, zoom: 13, duration: 800 });
  };

  const toggle3D = () => {
    if (!map.current) return;
    const newPitch = is3D ? 0 : (isMobile ? 35 : 50);
    map.current.easeTo({ pitch: newPitch, duration: 500 });
    setIs3D(!is3D);
  };

  return (
    <div className={`relative ${className}`} style={{ minHeight, ...style }}>
      <div ref={mapContainer} className="w-full h-full rounded-2xl" />
      
      {showControls && (
        <div className="absolute top-3 right-3 z-[1000] flex flex-col gap-2">
          <button
            onClick={handleRecenter}
            className="w-11 h-11 rounded-xl bg-midnight/90 border border-white/15 text-white/80 hover:text-gold flex items-center justify-center transition-colors shadow-lg"
            title="Recenter"
          >
            <Crosshair className="w-4 h-4" />
          </button>
          <button
            onClick={toggle3D}
            className="w-11 h-11 rounded-xl bg-midnight/90 border border-white/15 text-white/80 hover:text-gold flex items-center justify-center transition-colors shadow-lg"
            title={is3D ? '2D view' : '3D view'}
          >
            <Box className="w-4 h-4" />
          </button>
        </div>
      )}

      {showLegend && (
        <div className="absolute bottom-14 left-3 z-[1000] bg-midnight/90 border border-white/15 rounded-lg p-3 text-xs text-white/80">
          <div className="flex items-center gap-2 mb-2">
            <div className="w-3 h-3 rounded-full bg-red-600 border-2 border-white"></div>
            <span>Hospital</span>
          </div>
          <div className="flex items-center gap-2 mb-2">
            <div className="w-3 h-3 rounded-full bg-red-600 border-2 border-white"></div>
            <span>Critical</span>
          </div>
          <div className="flex items-center gap-2 mb-2">
            <div className="w-3 h-3 rounded-full bg-orange-500 border-2 border-white"></div>
            <span>Urgent</span>
          </div>
          <div className="flex items-center gap-2">
            <div className="w-3 h-3 rounded-full bg-blue-600 border-2 border-white"></div>
            <span>Normal</span>
          </div>
        </div>
      )}
    </div>
  );
}

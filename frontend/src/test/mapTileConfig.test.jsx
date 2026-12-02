import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor, act } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { HelmetProvider } from 'react-helmet-async';
import React from 'react';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  getMapTileConfig,
  DEFAULT_MAP_PROVIDER,
} from '../config/mapConfig';
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const frontendSrcRoot = path.resolve(__dirname, '..');

const { mapMocks } = vi.hoisted(() => ({
  mapMocks: {
    containerMounts: 0,
    tileLayerProps: [],
    tileErrorCallbacks: [],
    mapListeners: {},
    fitBoundsCalls: [],
    flyToCalls: [],
  },
}));

vi.mock('leaflet', () => ({
  divIcon: vi.fn((opts) => ({ ...opts, _isDivIcon: true })),
  Icon: { Default: { prototype: {}, mergeOptions: vi.fn() } },
  latLngBounds: vi.fn((pts) => ({ pts })),
}));

vi.mock('leaflet/dist/leaflet.css', () => ({}));
vi.mock('leaflet/dist/images/marker-icon-2x.png', () => ({ default: 'marker-2x.png' }));
vi.mock('leaflet/dist/images/marker-icon.png', () => ({ default: 'marker.png' }));
vi.mock('leaflet/dist/images/marker-shadow.png', () => ({ default: 'marker-shadow.png' }));

vi.mock('react-leaflet-cluster', () => ({
  default: ({ children }) => <div data-testid="mock-cluster-group">{children}</div>,
}));

vi.mock('react-leaflet', () => {
  const fakeMap = {
    getContainer: () => document.createElement('div'),
    invalidateSize: vi.fn(),
    fitBounds: (...args) => mapMocks.fitBoundsCalls.push(args),
    flyTo: (...args) => mapMocks.flyToCalls.push(args),
    on: (ev, cb) => {
      if (!mapMocks.mapListeners[ev]) mapMocks.mapListeners[ev] = [];
      mapMocks.mapListeners[ev].push(cb);
      if (ev === 'tileerror') mapMocks.tileErrorCallbacks.push(cb);
    },
    off: (ev, cb) => {
      if (mapMocks.mapListeners[ev]) {
        mapMocks.mapListeners[ev] = mapMocks.mapListeners[ev].filter((fn) => fn !== cb);
      }
      if (ev === 'tileerror') {
        mapMocks.tileErrorCallbacks = mapMocks.tileErrorCallbacks.filter((fn) => fn !== cb);
      }
    },
  };

  function MapContainer({ children, ...props }) {
    React.useEffect(() => {
      mapMocks.containerMounts += 1;
    }, []);
    return (
      <div
        data-testid="mock-map-container"
        data-zoom={props.zoom}
        data-zoom-snap={props.zoomSnap}
        data-zoom-delta={props.zoomDelta}
        data-center={JSON.stringify(props.center)}
      >
        {children}
      </div>
    );
  }

  function TileLayer(props) {
    mapMocks.tileLayerProps.push(props);
    return <div data-testid="mock-tile-layer" data-url={props.url} data-subdomains={props.subdomains} />;
  }

  function Marker({ children }) {
    return <div data-testid="mock-marker">{children}</div>;
  }

  function Popup({ children }) {
    return <div>{children}</div>;
  }

  function Circle() {
    return <div data-testid="mock-circle" />;
  }

  return {
    MapContainer,
    TileLayer,
    Marker,
    Popup,
    Circle,
    useMap: () => fakeMap,
    useMapEvents: () => fakeMap,
  };
});

import MapView from '../components/MapView';

function collectFiles(dir, { excludeDirs = [] } = {}) {
  if (!fs.existsSync(dir)) return [];
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      if (!excludeDirs.includes(entry.name)) {
        results.push(...collectFiles(full, { excludeDirs }));
      }
    } else if (/\.(js|jsx|ts|tsx)$/i.test(entry.name)) {
      results.push(full);
    }
  }
  return results;
}

describe('Map Provider Abstraction, Static Fallback & Attribution Compliance', () => {
  beforeEach(() => {
    mapMocks.containerMounts = 0;
    mapMocks.tileLayerProps = [];
    mapMocks.tileErrorCallbacks = [];
    mapMocks.mapListeners = {};
    mapMocks.fitBoundsCalls = [];
    mapMocks.flyToCalls = [];
    globalThis.ResizeObserver = class {
      observe() {}
      disconnect() {}
    };
  });

  it('never contains public OSM tile server host in frontend source files', () => {
    const forbiddenHost = ['tile', 'openstreetmap', 'org'].join('.');
    const files = collectFiles(frontendSrcRoot);
    const hits = files.filter((filePath) => fs.readFileSync(filePath, 'utf8').includes(forbiddenHost));
    expect(hits).toEqual([]);
  });

  it('never allows developer-only map or key text in donor, hospital, or public UI components', () => {
    const uiDirs = [
      path.join(frontendSrcRoot, 'components'),
      path.join(frontendSrcRoot, 'pages'),
      path.join(frontendSrcRoot, 'content'),
      path.join(frontendSrcRoot, 'config'),
    ];
    const forbiddenPhrases = ['docs/map.md', 'light use', 'api key', 'tile usage'];
    const hits = [];
    for (const dir of uiDirs) {
      const files = collectFiles(dir, { excludeDirs: ['admin', '__tests__'] });
      for (const filePath of files) {
        if (filePath.includes('test')) continue;
        const lower = fs.readFileSync(filePath, 'utf8').toLowerCase();
        for (const phrase of forbiddenPhrases) {
          if (lower.includes(phrase)) {
            hits.push(`${path.relative(frontendSrcRoot, filePath)} -> "${phrase}"`);
          }
        }
      }
    }
    expect(hits).toEqual([]);
  });

  it('builds exact dark tile URLs and required attributions from provider + env', () => {
    const missing = getMapTileConfig({});
    expect(missing.provider).toBe(DEFAULT_MAP_PROVIDER);
    expect(missing.missingKey).toBe(true);
    expect(missing.url).toBe('');

    const maptiler = getMapTileConfig({
      VITE_MAP_PROVIDER: 'maptiler',
      VITE_MAP_API_KEY: 'mt-public-token',
    });
    expect(maptiler.url).toBe('https://api.maptiler.com/maps/dataviz-dark/256/{z}/{x}/{y}.png?key=mt-public-token');
    expect(maptiler.isDarkTiles).toBe(true);
    expect(maptiler.attribution).toBe('© MapTiler © OpenStreetMap contributors');
    expect(maptiler.requiresVisibleAttribution).toBe(true);

    const stadia = getMapTileConfig({
      VITE_MAP_PROVIDER: 'stadia',
      VITE_MAP_API_KEY: 'stadia-public-token',
    });
    expect(stadia.url).toBe('https://tiles.stadiamaps.com/tiles/alidade_smooth_dark/{z}/{x}/{y}.png?api_key=stadia-public-token');
    expect(stadia.isDarkTiles).toBe(true);
    expect(stadia.attribution).toBe('© Stadia Maps © OpenMapTiles © OpenStreetMap contributors');

    const geoapify = getMapTileConfig({
      VITE_MAP_PROVIDER: 'geoapify',
      VITE_MAP_API_KEY: 'geo-public-token',
    });
    expect(geoapify.url).toBe('https://maps.geoapify.com/v1/tile/dark-matter/{z}/{x}/{y}.png?apiKey=geo-public-token');
    expect(geoapify.isDarkTiles).toBe(true);
    expect(geoapify.attribution).toBe('Powered by Geoapify | © OpenMapTiles © OpenStreetMap contributors');

    const custom = getMapTileConfig({
      VITE_MAP_PROVIDER: 'custom',
      VITE_MAP_TILE_URL: 'https://tiles.custom.example/{z}/{x}/{y}.png',
      VITE_MAP_MAX_ZOOM: '18',
      VITE_MAP_ATTRIBUTION: 'Custom Credits',
    });
    expect(custom.missingKey).toBe(false);
    expect(custom.url).toBe('https://tiles.custom.example/{z}/{x}/{y}.png');
    expect(custom.maxZoom).toBe(18);
    expect(custom.attribution).toBe('Custom Credits');
  });

  it('shows dark static coordinate grid state when VITE_MAP_API_KEY is missing, with zero developer text and interactive markers', () => {
    const missingCfg = getMapTileConfig({ VITE_MAP_PROVIDER: 'maptiler', VITE_MAP_API_KEY: '' });
    render(
      <MapView
        center={[15.5, 80.0]}
        zoom={12}
        tileConfig={missingCfg}
        donorPosition={{ lat: 15.5, lng: 80.0 }}
        alertRadiusKm={25}
        markers={[{ id: 101, lat: 15.52, lng: 80.02, bloodGroup: 'O+', urgency: 'URGENT' }]}
      />
    );

    expect(document.querySelector('[data-testid="map-static-grid"]')).toBeTruthy();
    expect(document.querySelector('[data-testid="mock-tile-layer"]')).toBeNull();
    expect(screen.getByText('Map details are loading slowly')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Retry' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Recenter map' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Fullscreen map' })).toBeTruthy();
    expect(document.querySelectorAll('[data-testid="mock-marker"]').length).toBeGreaterThanOrEqual(2);
    expect(document.querySelector('[data-testid="mock-cluster-group"]')).toBeTruthy();
    expect(document.body.textContent.toLowerCase()).not.toContain('docs/map.md');
    expect(document.body.textContent.toLowerCase()).not.toContain('api key');
    expect(document.body.textContent.toLowerCase()).not.toContain('light use');
  });

  it('switches to fallback once after 6 tileerror events in 10s, then enters static grid state if errors continue', async () => {
    const cfg = getMapTileConfig({
      VITE_MAP_PROVIDER: 'geoapify',
      VITE_MAP_API_KEY: 'valid-key',
      VITE_MAP_FALLBACK_TILE_URL: 'https://fallback.example.org/{z}/{x}/{y}.png',
    });

    render(
      <MapView
        center={[15.5, 80.0]}
        zoom={12}
        tileConfig={cfg}
        markers={[{ id: 9, lat: 15.5, lng: 80.0, bloodGroup: 'A+', urgency: 'CRITICAL' }]}
      />
    );

    expect(document.querySelector('[data-testid="mock-tile-layer"]').getAttribute('data-url')).toContain(
      'https://maps.geoapify.com/v1/tile/dark-matter'
    );

    act(() => {
      for (let i = 0; i < 6; i++) {
        const tileErrorEvent = {
          error: { status: 500 },
          tile: { src: 'https://fallback.example.org/tile.png' }
        };
        mapMocks.tileErrorCallbacks.forEach((cb) => cb(tileErrorEvent));
      }
    });

    await waitFor(() => {
      expect(document.querySelector('[data-testid="mock-tile-layer"]').getAttribute('data-url')).toBe(
        'https://fallback.example.org/{z}/{x}/{y}.png'
      );
    });
    expect(screen.queryByText('Map details are loading slowly')).toBeNull();

    act(() => {
      for (let i = 0; i < 6; i++) {
        const tileErrorEvent = {
          error: { status: 404 },
          tile: { src: 'https://example.com/tile.png' }
        };
        mapMocks.tileErrorCallbacks.forEach((cb) => cb(tileErrorEvent));
      }
    });

    await waitFor(() => {
      expect(document.querySelector('[data-testid="map-static-grid"]')).toBeTruthy();
      expect(screen.getByText('Map details are loading slowly')).toBeTruthy();
    });
    expect(document.querySelectorAll('[data-testid="mock-marker"]')).toHaveLength(1);

    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));
    await waitFor(() => {
      expect(document.querySelector('[data-testid="mock-tile-layer"]')).toBeTruthy();
      expect(document.querySelector('[data-testid="mock-tile-layer"]').getAttribute('data-url')).toContain(
        'https://maps.geoapify.com/v1/tile/dark-matter'
      );
    });
  });

  it('does not remount MapContainer or reset center/zoom across simulated polling updates', () => {
    const cfg = getMapTileConfig({ VITE_MAP_PROVIDER: 'maptiler', VITE_MAP_API_KEY: 'mt-key' });
    const initialMarkers = [{ id: 1, lat: 15.5, lng: 80.0, bloodGroup: 'O+', urgency: 'URGENT' }];
    const updatedMarkers = [
      { id: 1, lat: 15.5, lng: 80.0, bloodGroup: 'O+', urgency: 'URGENT' },
      { id: 2, lat: 15.6, lng: 80.1, bloodGroup: 'A+', urgency: 'CRITICAL' },
    ];

    const view = render(<MapView center={[15.5, 80.0]} zoom={12} tileConfig={cfg} markers={initialMarkers} />);
    expect(mapMocks.containerMounts).toBe(1);
    const container = document.querySelector('[data-testid="mock-map-container"]');
    expect(container.getAttribute('data-zoom-snap')).toBe('0.5');
    expect(container.getAttribute('data-zoom-delta')).toBe('0.5');

    view.rerender(<MapView center={[16.2, 81.1]} zoom={6} tileConfig={cfg} markers={updatedMarkers} />);
    expect(mapMocks.containerMounts).toBe(1);
    expect(document.querySelector('[data-testid="mock-map-container"]').getAttribute('data-center')).toBe('[15.5,80]');
  });

  it('attribution lives only inside the map, no /credits route or MapCreditsLine component', () => {
    // Verify no /credits route exists in source
    const files = collectFiles(frontendSrcRoot, { excludeDirs: ['test', '__tests__'] });
    const creditsRouteHits = files.filter((filePath) =>
      fs.readFileSync(filePath, 'utf8').includes('/credits')
    );
    expect(creditsRouteHits).toEqual([]);

    // Verify MapCreditsLine component does not exist
    const mapCreditsLineHits = files.filter((filePath) =>
      fs.readFileSync(filePath, 'utf8').includes('MapCreditsLine')
    );
    expect(mapCreditsLineHits).toEqual([]);

    // Attribution is provided by MapLibre/Leaflet inside the map container
    // (MapLibre compact "i" control or Leaflet bottom-left attribution line)
    const cfg = getMapTileConfig({ VITE_MAP_PROVIDER: 'stadia', VITE_MAP_API_KEY: 'stadia-key' });
    expect(cfg.attribution).toContain('OpenStreetMap contributors');
  });
});

export const DEFAULT_MAP_PROVIDER = 'maptiler';
export const DEFAULT_MAP_MAX_ZOOM = 20;

export const PROVIDER_DEFINITIONS = {
  maptiler: {
    id: 'maptiler',
    label: 'MapTiler',
    defaultStyle: 'dataviz-dark',
    subdomains: '',
    maxZoom: 20,
    attribution: '© MapTiler © OpenStreetMap contributors',
    minimalAttribution: '© MapTiler · © OpenStreetMap',
    links: [
      { label: '© MapTiler', href: 'https://www.maptiler.com/copyright/' },
      { label: '© OpenStreetMap contributors', href: 'https://www.openstreetmap.org/copyright' },
    ],
    requiresVisibleAttribution: true,
    attributionRule:
      'MapTiler free tier requires visible on-map copyright attribution linking to MapTiler and OpenStreetMap contributors.',
    buildUrl: (style, apiKey) =>
      `https://api.maptiler.com/maps/${encodeURIComponent(style || 'dataviz-dark')}/256/{z}/{x}/{y}.png?key=${encodeURIComponent(apiKey)}`,
    isDarkStyle: (style = '') =>
      !/basic-v2-light|pastel|winter|outdoor|bright|topo|voyager|positron/i.test(String(style)),
  },
  stadia: {
    id: 'stadia',
    label: 'Stadia Maps',
    defaultStyle: 'alidade_smooth_dark',
    subdomains: '',
    maxZoom: 20,
    attribution: '© Stadia Maps © OpenMapTiles © OpenStreetMap contributors',
    minimalAttribution: '© Stadia Maps · © OpenStreetMap',
    links: [
      { label: '© Stadia Maps', href: 'https://stadiamaps.com/' },
      { label: '© OpenMapTiles', href: 'https://openmaptiles.org/' },
      { label: '© OpenStreetMap contributors', href: 'https://www.openstreetmap.org/copyright' },
    ],
    requiresVisibleAttribution: true,
    attributionRule:
      'Stadia Maps requires visible on-map attribution for Stadia Maps, OpenMapTiles, and OpenStreetMap contributors; free tier excludes commercial use.',
    buildUrl: (style, apiKey) =>
      `https://tiles.stadiamaps.com/tiles/${encodeURIComponent(style || 'alidade_smooth_dark')}/{z}/{x}/{y}.png?api_key=${encodeURIComponent(apiKey)}`,
    isDarkStyle: (style = '') => /dark/i.test(String(style || 'alidade_smooth_dark')),
  },
  geoapify: {
    id: 'geoapify',
    label: 'Geoapify',
    defaultStyle: 'dark-matter',
    subdomains: '',
    maxZoom: 20,
    attribution: 'Powered by Geoapify | © OpenMapTiles © OpenStreetMap contributors',
    minimalAttribution: 'Powered by Geoapify · © OpenStreetMap',
    links: [
      { label: 'Powered by Geoapify', href: 'https://www.geoapify.com/' },
      { label: '© OpenMapTiles', href: 'https://openmaptiles.org/' },
      { label: '© OpenStreetMap contributors', href: 'https://www.openstreetmap.org/copyright' },
    ],
    requiresVisibleAttribution: true,
    attributionRule:
      'Geoapify permits commercial free-tier use within daily credit quotas when Powered by Geoapify, OpenMapTiles, and OpenStreetMap attributions are visibly displayed.',
    buildUrl: (style, apiKey) =>
      `https://maps.geoapify.com/v1/tile/${encodeURIComponent(style || 'dark-matter')}/{z}/{x}/{y}.png?apiKey=${encodeURIComponent(apiKey)}`,
    isDarkStyle: (style = '') => /dark/i.test(String(style || 'dark-matter')),
  },
  custom: {
    id: 'custom',
    label: 'Custom Basemap',
    defaultStyle: '',
    subdomains: 'abcd',
    maxZoom: 19,
    attribution: '© OpenStreetMap contributors',
    minimalAttribution: '© OpenStreetMap',
    links: [
      { label: '© OpenStreetMap contributors', href: 'https://www.openstreetmap.org/copyright' },
    ],
    requiresVisibleAttribution: false,
    attributionRule:
      'Custom basemap providers must obey the configured endpoint license and display OpenStreetMap contributor attribution when derived from OSM data.',
    buildUrl: (_style, _apiKey, customUrl) => String(customUrl || '').trim(),
    isDarkStyle: (_style, customUrl) => isDarkBasemapUrl(customUrl),
  },
};

export function parseMaxZoom(raw, fallback = DEFAULT_MAP_MAX_ZOOM) {
  const parsed = Number.parseInt(String(raw ?? ''), 10);
  if (Number.isFinite(parsed) && parsed >= 1 && parsed <= 22) {
    return parsed;
  }
  return fallback;
}

export function isDarkBasemapUrl(url = '') {
  return /dark_all|dark-matter|dark_nolabels|streets-v2-dark|dataviz-dark|dataviz-v4-dark|dark-v2|alidade_smooth_dark/i.test(
    String(url)
  );
}

export function normalizeProvider(raw) {
  const clean = String(raw || '').trim().toLowerCase();
  if (clean && PROVIDER_DEFINITIONS[clean]) {
    return clean;
  }
  return DEFAULT_MAP_PROVIDER;
}

export function getMapTileConfig(overrides) {
  const src = overrides ?? {
    VITE_MAP_PROVIDER: import.meta.env.VITE_MAP_PROVIDER,
    VITE_MAP_API_KEY: import.meta.env.VITE_MAP_API_KEY,
    VITE_MAP_STYLE: import.meta.env.VITE_MAP_STYLE,
    VITE_MAP_TILE_URL: import.meta.env.VITE_MAP_TILE_URL,
    VITE_MAP_FALLBACK_TILE_URL: import.meta.env.VITE_MAP_FALLBACK_TILE_URL,
    VITE_MAP_SUBDOMAINS: import.meta.env.VITE_MAP_SUBDOMAINS,
    VITE_MAP_MAX_ZOOM: import.meta.env.VITE_MAP_MAX_ZOOM,
    VITE_MAP_ATTRIBUTION: import.meta.env.VITE_MAP_ATTRIBUTION,
  };

  const providerId = normalizeProvider(src.VITE_MAP_PROVIDER);
  const providerDef = PROVIDER_DEFINITIONS[providerId];
  const apiKey = String(src.VITE_MAP_API_KEY || '').trim();
  const style = String(src.VITE_MAP_STYLE || '').trim() || providerDef.defaultStyle;
  const customTileUrl = String(src.VITE_MAP_TILE_URL || '').trim();
  const fallbackUrl = String(src.VITE_MAP_FALLBACK_TILE_URL || '').trim();

  const missingKey =
    providerId === 'custom'
      ? customTileUrl.length === 0
      : apiKey.length === 0;

  const url =
    providerId === 'custom'
      ? providerDef.buildUrl(style, apiKey, customTileUrl)
      : missingKey
      ? ''
      : providerDef.buildUrl(style, apiKey);

  const subdomains =
    src.VITE_MAP_SUBDOMAINS !== undefined && String(src.VITE_MAP_SUBDOMAINS).trim() !== ''
      ? String(src.VITE_MAP_SUBDOMAINS).trim()
      : providerDef.subdomains;

  const maxZoom = parseMaxZoom(src.VITE_MAP_MAX_ZOOM, providerDef.maxZoom);
  const attribution =
    String(src.VITE_MAP_ATTRIBUTION || '').trim() || providerDef.attribution;

  const isDarkTiles = providerDef.isDarkStyle(style, url || fallbackUrl);

  return {
    provider: providerId,
    providerLabel: providerDef.label,
    style,
    hasKey: !missingKey,
    missingKey,
    url,
    fallbackUrl,
    subdomains,
    maxZoom,
    attribution,
    minimalAttribution: providerDef.minimalAttribution,
    links: providerDef.links,
    requiresVisibleAttribution: providerDef.requiresVisibleAttribution,
    attributionRule: providerDef.attributionRule,
    keepBuffer: 2,
    isDarkTiles,
  };
}

export const MAP_TILE_CONFIG = getMapTileConfig();


// Vector style URLs for MapLibre GL
export const VECTOR_STYLE_MAP = {
  streets: 'streets-v4',
  dark: 'dataviz-dark', 
  satellite: 'hybrid-v4'
};

export function buildVectorStyleUrl(styleKey, apiKey) {
  const styleId = VECTOR_STYLE_MAP[styleKey] || VECTOR_STYLE_MAP.streets;
  return `https://api.maptiler.com/maps/${styleId}/style.json?key=${encodeURIComponent(apiKey)}`;
}

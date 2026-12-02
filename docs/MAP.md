# Map Configuration — GoldenHour (Developer Reference)

> **Internal Engineering Doc Only:** Never display links to `docs/MAP.md`, key names, or developer setup messages inside donor, hospital, or public UI components.

## Background: Why Unauthenticated Public Basemaps Failed

1. **OpenStreetMap (`tile.openstreetmap.org`, Prompt 4B)**: Returned HTTP `403 Forbidden` because volunteer-run public OSM servers block direct application traffic and global `Referrer-Policy: no-referrer` stripped referrer headers.
2. **CARTO (`basemaps.cartocdn.com`, Prompt 4C)**: Now serves `"API KEY REQUIRED carto.com/basemaps/apikey"` placeholder tiles for unauthenticated application requests.

Public no-key tile endpoints are unreliable for production clinical coordination. GoldenHour now routes all shared `<MapView>` instances through a single keyed provider abstraction in `frontend/src/config/mapConfig.js`.

---

## Provider Abstraction (`frontend/src/config/mapConfig.js`)

Configure these public frontend variables inside `frontend/.env` (untracked; templates with empty values live in `.env.example` and `frontend/.env.example`):

| Variable | Values / Default | Purpose |
|---|---|---|
| `VITE_MAP_PROVIDER` | `maptiler` \| `stadia` \| `geoapify` \| `custom` (default `maptiler`) | Active basemap provider |
| `VITE_MAP_API_KEY` | Public provider API key | Auth token appended to provider URL |
| `VITE_MAP_STYLE` | Provider dark style default | `dataviz-dark` (MapTiler), `alidade_smooth_dark` (Stadia), `dark-matter` (Geoapify) |
| `VITE_MAP_TILE_URL` | Used only when `VITE_MAP_PROVIDER=custom` | Full custom `{z}/{x}/{y}` template |
| `VITE_MAP_FALLBACK_TILE_URL` | Optional secondary tile URL | Single automatic switchover target after 6 `tileerror` events in 10s |
| `VITE_MAP_MAX_ZOOM` | Provider default (`20` or `19`) | Upper zoom bound (`1`–`22`) |

### Documented Provider URL Templates & Attribution Rules

1. **MapTiler** (`VITE_MAP_PROVIDER=maptiler`, key at `https://cloud.maptiler.com/account/keys/`):
   - URL (256 px with automatic `@2x` retina via `{r}`):
     `https://api.maptiler.com/maps/{style}/256/{z}/{x}/{y}{r}.png?key={VITE_MAP_API_KEY}`
   - Attribution rule: Free tier requires visible on-map copyright links to **© MapTiler** and **© OpenStreetMap contributors**.
2. **Stadia Maps** (`VITE_MAP_PROVIDER=stadia`, key at `https://client.stadiamaps.com/signup/`):
   - URL (`alidade_smooth_dark` with `{r}` retina):
     `https://tiles.stadiamaps.com/tiles/{style}/{z}/{x}/{y}{r}.png?api_key={VITE_MAP_API_KEY}`
   - Attribution rule: Requires visible **© Stadia Maps © OpenMapTiles © OpenStreetMap contributors** notice. **Note:** Stadia's free plan is restricted to non-commercial / evaluation / development use.
3. **Geoapify** (`VITE_MAP_PROVIDER=geoapify`, key at `https://myprojects.geoapify.com/`):
   - URL (`dark-matter` with `{r}` retina):
     `https://maps.geoapify.com/v1/tile/{style}/{z}/{x}/{y}{r}.png?apiKey={VITE_MAP_API_KEY}`
   - Attribution rule: Free tier allows commercial deployments up to plan credit quotas, requiring visible **Powered by Geoapify | © OpenMapTiles © OpenStreetMap contributors**.

Remember to keep `frontend/vercel.json` `Content-Security-Policy` `img-src` updated (`https://api.maptiler.com`, `https://tiles.stadiamaps.com`, `https://maps.geoapify.com`).

---

## Resilience & Unkeyed Fallback Behavior

- **Missing Key (`!VITE_MAP_API_KEY`)**: `<MapView>` does **not** fetch unkeyed placeholder tiles. Instead it enters the dark vector-free **static grid state** (`#0B0A1F` canvas + subtle coordinate grid, donor dot, radius circles, interactive markers, clustering, pan/zoom/recenter/fullscreen, plus the non-blocking `"Map details are loading slowly"` pill + `Retry`).
- **401 / 403 / `tileerror` Burst (6 errors in 10 seconds)**: Switches once to `VITE_MAP_FALLBACK_TILE_URL` if configured; if fallback is unset or also fails, enters the static grid state without exposing provider names, URLs, or key hints to users.
- **Map Credits UI**: Corner `©` button (`44x44 px` hit target, `16 px` glyph) opens provider-configured attribution links, minimal visible attribution badge renders when provider terms mandate it on-map, and `/credits` displays full OpenStreetMap + basemap attributions (linked from `/faq`, footer, and donor/hospital/admin profile footers).

---

## Security of Frontend Map Keys

Map tile keys (`VITE_MAP_API_KEY`) are **public by design** in client browsers (allowlisted in `frontend/scripts/scan-secrets.js`). Protect billing and quotas in the provider dashboard:

1. **HTTP Referrer Restriction**: Allow **only** `http://localhost:5173/*` (local dev) and your exact production origin (`https://your-domain/*`).
2. **Usage Quotas & Alerts**: Configure daily request caps and budget/threshold email alerts before launch.
3. **Rotation**: Revoke and rotate `VITE_MAP_API_KEY` immediately in the provider console if abuse occurs; redeploy frontend env vars. Never log keys.
4. **Terms Review**: Verify commercial eligibility before public launch (e.g., Geoapify permits commercial free-tier use within credits, whereas Stadia requires a paid commercial plan and MapTiler paid plans unlock branding options).

---

## Long-Term No-Key Option: Self-Hosted Protomaps PMTiles (Ongole & Andhra Pradesh)

For zero third-party rate limits or key management, extract the Andhra Pradesh / Ongole bounding box (`minLon=76.7, minLat=12.6, maxLon=84.8, maxLat=19.2`) into a static `.pmtiles` archive:

```bash
# 1. Install pmtiles CLI (https://github.com/protomaps/go-pmtiles)
pmtiles extract https://build.protomaps.com/<YYYYMMDD>.pmtiles andhra-pradesh.pmtiles \
  --bbox=76.7,12.6,84.8,19.2 --maxzoom=14
```

1. **Upload** `andhra-pradesh.pmtiles` to static object storage supporting **HTTP Range requests** (`Accept-Ranges: bytes`) and **CORS** (`GET`, `HEAD`, `Range` header allowed) — e.g., Cloudflare R2, AWS S3 behind CloudFront, or Nginx (`add_header Access-Control-Allow-Origin "https://your-domain";`).
2. **Render in Leaflet** with `pmtiles` + `protomaps-leaflet` (`protomapsL.leafletLayer({ url: 'https://cdn.your-domain/andhra-pradesh.pmtiles', theme: 'dark' })`) while keeping OpenStreetMap & Protomaps attribution on `/credits` and `©` popover.

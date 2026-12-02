import { describe, it, expect } from 'vitest';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { scanContent, scanProject, ALLOWED_VITE_VARS } from '../../scripts/scan-secrets.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const frontendRoot = path.resolve(__dirname, '../..');

describe('Frontend secret & bundle safety checks', () => {
  it('detects forbidden keys, non-allowlisted env vars, console logs, and source maps', () => {
    const fakeBrevo = 'xkeysib' + '-1234567890abcdef12345678';
    const fakeJwtEnv = 'JWT_' + 'SECRET';
    const fakePem = '-----BEGIN ' + 'PRIVATE KEY-----';
    const badVite = 'VITE_' + 'INTERNAL_TOKEN';

    expect(scanContent(`const k = "${fakeBrevo}";`, 'dist/assets/app.js', { isDist: true })).toHaveLength(1);
    expect(scanContent(`const e = "${fakeJwtEnv}";`, 'src/a.js')).toHaveLength(1);
    expect(scanContent(`const p = "${fakePem}";`, 'src/a.js')).toHaveLength(1);
    expect(scanContent(`const v = import.meta.env.${badVite};`, 'src/a.js').length).toBeGreaterThan(0);
    expect(scanContent('console.log("debug")', 'dist/assets/index.js', { isDist: true })).toHaveLength(1);
    expect(scanContent('//# sourceMappingURL=index.js.map', 'dist/assets/index.js', { isDist: true })).toHaveLength(1);
    expect(scanContent('const api = "http://localhost:8080/api/v1";', 'dist/assets/index.js', { isDist: true })).toHaveLength(1);
    expect(scanContent('<div dangerouslySetInnerHTML={{ __html: x }} />', 'src/a.jsx')).toHaveLength(1);
    expect(scanContent('const r = eval(userInput);', 'src/a.js')).toHaveLength(1);
  });

  it('allows only the allowlisted public VITE_ variables', () => {
    expect([...ALLOWED_VITE_VARS].sort()).toEqual([
      'VITE_API_URL',
      'VITE_MAP_API_KEY',
      'VITE_MAP_ATTRIBUTION',
      'VITE_MAP_FALLBACK_TILE_URL',
      'VITE_MAP_MAX_ZOOM',
      'VITE_MAP_PROVIDER',
      'VITE_MAP_STYLE',
      'VITE_MAP_SUBDOMAINS',
      'VITE_MAP_TILE_URL',
      'VITE_SHOW_DEMO_LOGINS',
      'VITE_TURNSTILE_SITE_KEY',
      'VITE_WS_URL',
    ]);
    const ok = scanContent(
      'const u = import.meta.env.VITE_API_URL; const w = import.meta.env.VITE_WS_URL; const t = import.meta.env.VITE_TURNSTILE_SITE_KEY; const d = import.meta.env.VITE_SHOW_DEMO_LOGINS; const p = import.meta.env.VITE_MAP_PROVIDER; const k = import.meta.env.VITE_MAP_API_KEY; const s = import.meta.env.VITE_MAP_STYLE; const m = import.meta.env.VITE_MAP_TILE_URL;',
      'src/ok.js'
    );
    expect(ok).toEqual([]);
  });

  it('permits typical public map provider keys without tripping backend secret rules', () => {
    const mapTilerSample = '"https://api.maptiler.com/maps/dataviz-dark/256/{z}/{x}/{y}.png?key=AbCdEfGhIjKlMnOpQrSt"';
    const geoapifySample = '"a1b2c3d4e5f60718293a4b5c6d7e8f90"';
    const stadiaSample = '"f47ac10b-58cc-4372-a567-0e02b2c3d479"';
    expect(scanContent(`const a = ${mapTilerSample}; const b = ${geoapifySample}; const c = ${stadiaSample};`, 'dist/assets/MapView.js', { isDist: true })).toEqual([]);
  });

  it('passes across real frontend/src and dist (if present)', () => {
    const result = scanProject(frontendRoot);
    expect(result.issues).toEqual([]);
    // Verify vendorExemptions only contains vendor chunks (maplibre-gl*)
    for (const exemption of result.vendorExemptions) {
      expect(exemption).toMatch(/maplibre-gl/);
    }
  });
});
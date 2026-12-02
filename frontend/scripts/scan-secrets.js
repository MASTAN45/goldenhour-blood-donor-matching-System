import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

export const ALLOWED_VITE_VARS = new Set([
  'VITE_API_URL',
  'VITE_WS_URL',
  'VITE_TURNSTILE_SITE_KEY',
  'VITE_SHOW_DEMO_LOGINS',
  'VITE_MAP_PROVIDER',
  'VITE_MAP_API_KEY',
  'VITE_MAP_STYLE',
  'VITE_MAP_TILE_URL',
  'VITE_MAP_FALLBACK_TILE_URL',
  'VITE_MAP_SUBDOMAINS',
  'VITE_MAP_MAX_ZOOM',
  'VITE_MAP_ATTRIBUTION',
]);

const ALLOWED_META_ENV_BUILTIN = new Set(['MODE', 'BASE_URL', 'PROD', 'DEV', 'SSR']);

const FORBIDDEN_PATTERNS = [
  { name: 'Brevo API key prefix', regex: /xkeysib-[A-Za-z0-9_-]{8,}/g },
  { name: 'Google/Gemini API key prefix', regex: /AIza[0-9A-Za-z_-]{20,}/g },
  { name: 'PEM private key header', regex: /-----BEGIN [A-Z ]*PRIVATE KEY-----/g },
  { name: 'Forbidden secret env identifier', regex: /\b(?:BREVO_API_KEY|JWT_SECRET|DB_PASSWORD|TURNSTILE_SECRET_KEY|GEMINI_API_KEY|APP_SECRET_KEY|ADMIN_TOTP_ENCRYPTION_KEY|RECOVERY_CODE_PEPPER)\b/g },
  { name: 'Embedded JWT token literal', regex: /\beyJ[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\b/g },
  { name: 'High-entropy quoted secret literal', regex: /(["'])(?!https?:\/\/|wss?:\/\/|data:(?:audio|image)\/)[A-Za-z0-9+/=_-]{48,}\1/g },
];

// Vendor chunk prefixes: third-party libraries we cannot control.
// Exempt from hygiene rules (sourceMappingURL, console logging) but NOT from secret scanning.
const VENDOR_PREFIXES = ['maplibre-gl', 'proxy-', 'jsx-runtime-', 'createLucideIcon-'];

export function scanContent(content, filePath, { isDist = false, isTest = false } = {}) {
  const issues = [];
  const normPath = filePath.replace(/\\/g, '/');
  const isSecretScanTest = normPath.endsWith('secretScan.test.js') || normPath.endsWith('scan-secrets.js');
  if (isSecretScanTest) return issues;

  // 1. Check forbidden secret patterns (applies to ALL files including vendor)
  for (const rule of FORBIDDEN_PATTERNS) {
    rule.regex.lastIndex = 0;
    const match = rule.regex.exec(content);
    if (match) {
      issues.push(`${normPath}: matched ${rule.name}`);
    }
  }

  // 2. Check VITE_* identifiers (applies to ALL files including vendor)
  const viteMatches = content.match(/\bVITE_[A-Z0-9_]+\b/g) || [];
  for (const name of viteMatches) {
    if (!ALLOWED_VITE_VARS.has(name)) {
      issues.push(`${normPath}: disallowed VITE env variable "${name}"`);
    }
  }

  // 3. Check import.meta.env.<KEY> access (applies to ALL files including vendor)
  const metaMatches = [...content.matchAll(/import\.meta\.env\.([A-Z0-9_]+)/g)];
  for (const m of metaMatches) {
    const key = m[1];
    if (!ALLOWED_META_ENV_BUILTIN.has(key) && !ALLOWED_VITE_VARS.has(key)) {
      issues.push(`${normPath}: disallowed import.meta.env.${key}`);
    }
  }

  // 4. Unsafe DOM / code execution sinks & non-VITE process.env in app source
  if (!isTest && !isDist) {
    if (/\bdangerouslySetInnerHTML\b/.test(content)) {
      issues.push(`${normPath}: disallowed dangerouslySetInnerHTML in frontend source`);
    }
    if (/\beval\s*\(/.test(content)) {
      issues.push(`${normPath}: disallowed eval() call in frontend source`);
    }
    if (/\bnew\s+Function\s*\(/.test(content)) {
      issues.push(`${normPath}: disallowed new Function() call in frontend source`);
    }
    if (/\bprocess\.env\./.test(content)) {
      issues.push(`${normPath}: disallowed process.env access in frontend source`);
    }
  }

  // 5. Production dist bundle specific checks with vendor exemption
  if (isDist) {
    const fileName = normPath.split('/').pop() || '';
    const isVendor = VENDOR_PREFIXES.some(prefix => fileName.startsWith(prefix));

    // Hygiene rules: exempt vendor files from sourceMappingURL and console logging checks
    if (!isVendor && /sourceMappingURL=/i.test(content)) {
      issues.push(`${normPath}: sourceMappingURL found in production dist`);
    }
    if (!isVendor && /\bconsole\.(?:log|debug|info|warn|error)\s*\(/.test(content)) {
      issues.push(`${normPath}: console logging found in production dist`);
    }

    // Localhost URL check applies to ALL files (including vendor)
    if (/https?:\/\/(?:localhost|127\.0\.0\.1):\d+|wss?:\/\/(?:localhost|127\.0\.0\.1)(?::\d+)?/i.test(content)) {
      issues.push(`${normPath}: localhost URL found in production dist`);
    }
  }

  return issues;
}

function collectFiles(dir) {
  if (!fs.existsSync(dir)) return [];
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...collectFiles(full));
    } else {
      results.push(full);
    }
  }
  return results;
}

export function scanProject(frontendRoot) {
  const issues = [];
  const srcDir = path.join(frontendRoot, 'src');
  const distDir = path.join(frontendRoot, 'dist');
  const vendorExemptions = [];

  for (const file of collectFiles(srcDir)) {
    if (!/\.(?:[jt]sx?|mjs|cjs)$/.test(file)) continue;
    const isTest = /\.(?:test|spec)\.[jt]sx?$/.test(file) || file.replace(/\\/g, '/').includes('/test/');
    const content = fs.readFileSync(file, 'utf8');
    issues.push(...scanContent(content, path.relative(frontendRoot, file), { isDist: false, isTest }));
  }

  if (fs.existsSync(distDir)) {
    const distFiles = collectFiles(distDir);
    const hasAdminChunk = distFiles.some((f) => /Admin[A-Za-z0-9_-]*\.js$/i.test(path.basename(f)));
    if (!hasAdminChunk) {
      issues.push('dist/assets: expected separate lazy-loaded Admin chunk');
    }

    for (const file of distFiles) {
      const rel = path.relative(frontendRoot, file);
      if (file.endsWith('.map')) {
        issues.push(`${rel}: source map file forbidden in production dist`);
        continue;
      }
      if (/\.(?:js|mjs|html|css)$/.test(file)) {
        const content = fs.readFileSync(file, 'utf8');
        const fileName = path.basename(file);
        const isVendor = VENDOR_PREFIXES.some(prefix => fileName.startsWith(prefix));
        
        if (isVendor) {
          const exemptedRules = [];
          if (/sourceMappingURL=/i.test(content)) exemptedRules.push('sourceMappingURL');
          if (/\bconsole\.(?:log|debug|info|warn|error)\s*\(/.test(content)) exemptedRules.push('console logging');
          if (exemptedRules.length > 0) {
            vendorExemptions.push(`${rel}: vendor file, exempted from [${exemptedRules.join(', ')}]`);
          }
        }

        issues.push(...scanContent(content, rel, { isDist: true, isTest: false }));
      }
    }
  }

  return { issues, vendorExemptions };
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isMain) {
  const __dirname = path.dirname(fileURLToPath(import.meta.url));
  const frontendRoot = path.resolve(__dirname, '..');
  const distDir = path.join(frontendRoot, 'dist');

  if (!fs.existsSync(distDir)) {
    console.error('scan-secrets: frontend/dist directory not found. Run vite build first.');
    process.exit(1);
  }

  const { issues, vendorExemptions } = scanProject(frontendRoot);

  if (vendorExemptions.length > 0) {
    console.log('scan-secrets: vendor file exemptions:');
    for (const exemption of vendorExemptions) {
      console.log(`  ~ ${exemption}`);
    }
  }

  if (issues.length > 0) {
    console.error('scan-secrets: FAILED with security violations:');
    for (const issue of issues) {
      console.error(`  - ${issue}`);
    }
    process.exit(1);
  }
  console.log('scan-secrets: PASS (no secrets, forbidden env vars, source maps, localhost URLs, or console logs in src/dist).');
}

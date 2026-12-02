#!/usr/bin/env node
/**
 * set-csp-origin.mjs
 * 
 * Fills RENDER_BACKEND_URL and wss://RENDER_HOST placeholders in vercel.json
 * connect-src with values from RENDER_API_ORIGIN environment variable.
 * 
 * Required on Vercel production builds (VERCEL=1).
 * Skipped in local/dev builds.
 */

import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const vercelJsonPath = path.resolve(__dirname, '../vercel.json');

// Skip in local/dev builds
if (process.env.VERCEL !== '1') {
  console.log('[set-csp-origin] Skipped (not a Vercel build)');
  process.exit(0);
}

// Require RENDER_API_ORIGIN in Vercel production builds
const renderOrigin = process.env.RENDER_API_ORIGIN;
if (!renderOrigin || !renderOrigin.startsWith('https://')) {
  console.error('[set-csp-origin] ERROR: RENDER_API_ORIGIN must be set to your backend HTTPS origin (e.g., https://goldenhour-backend.onrender.com)');
  process.exit(1);
}

// Extract WSS host from HTTPS origin
const renderHost = renderOrigin.replace('https://', '');

// Read vercel.json
let vercelJson;
try {
  vercelJson = JSON.parse(fs.readFileSync(vercelJsonPath, 'utf8'));
} catch (err) {
  console.error('[set-csp-origin] ERROR: Failed to read vercel.json:', err.message);
  process.exit(1);
}

// Replace placeholders in CSP connect-src
let replaced = false;
if (vercelJson.headers) {
  for (const headerGroup of vercelJson.headers) {
    if (headerGroup.headers) {
      for (const header of headerGroup.headers) {
        if (header.key === 'Content-Security-Policy' && header.value) {
          const originalValue = header.value;
          header.value = header.value
            .replace(/RENDER_BACKEND_URL/g, renderOrigin)
            .replace(/wss:\/\/RENDER_HOST/g, `wss://${renderHost}`);
          if (header.value !== originalValue) {
            replaced = true;
            console.log(`[set-csp-origin] CSP connect-src updated:`);
            console.log(`  RENDER_BACKEND_URL -> ${renderOrigin}`);
            console.log(`  wss://RENDER_HOST -> wss://${renderHost}`);
          }
        }
      }
    }
  }
}

if (!replaced) {
  console.warn('[set-csp-origin] WARNING: No CSP placeholders found in vercel.json');
}

// Write back
try {
  fs.writeFileSync(vercelJsonPath, JSON.stringify(vercelJson, null, 2) + '\n', 'utf8');
  console.log('[set-csp-origin] vercel.json updated successfully');
} catch (err) {
  console.error('[set-csp-origin] ERROR: Failed to write vercel.json:', err.message);
  process.exit(1);
}
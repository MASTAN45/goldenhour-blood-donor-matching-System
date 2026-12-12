// validate-env.js - Build-time environment validation
// This script runs before the build to ensure required environment variables are set

const requiredVars = ['VITE_API_URL'];

const missing = requiredVars.filter(v => !process.env[v]);

if (missing.length > 0) {
  console.error('\n❌ Build Error: Missing required environment variables:');
  missing.forEach(v => {
    console.error(`   - ${v}`);
  });
  console.error('\nSet these variables before building:');
  console.error('   export VITE_API_URL=https://your-backend-url.com/api/v1');
  console.error('   npm run build\n');
  process.exit(1);
}

// Check API hostname matches CSP connect-src
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const apiUrl = process.env.VITE_API_URL;
if (apiUrl && !apiUrl.startsWith('/')) {
  try {
    const hostname = new URL(apiUrl).hostname;
    const vercelJson = JSON.parse(fs.readFileSync(path.join(__dirname, '../vercel.json'), 'utf8'));
    const csp = vercelJson.headers?.find(h => h.source === '/(.*)')?.headers?.find(h => h.key === 'Content-Security-Policy')?.value || '';
    if (!csp.includes(hostname)) {
      console.error(`ERROR: VITE_API_URL hostname "${hostname}" not found in vercel.json CSP connect-src`);
      process.exit(1);
    }
  } catch (err) {
    console.error('ERROR: Failed to validate CSP:', err.message);
    process.exit(1);
  }
}
console.log('✓ All required environment variables are set');

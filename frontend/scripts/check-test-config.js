/**
 * Guard script: verifies Vitest configuration integrity and rules.
 * Fails fast with exit code 1 if invalid patterns are detected.
 */
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const frontendRoot = path.resolve(__dirname, '..');

let errors = [];

// 1. Check vite.config.js / vitest.config.js for removed/deprecated poolOptions
const configFiles = ['vite.config.js', 'vitest.config.js'];
for (const file of configFiles) {
  const filePath = path.join(frontendRoot, file);
  if (fs.existsSync(filePath)) {
    const content = fs.readFileSync(filePath, 'utf-8');
    if (content.includes('poolOptions')) {
      errors.push(`${file} contains deprecated/removed option 'poolOptions'. Remove it.`);
    }
  }
}

// 2. Check setup.js does not invoke Vitest suite lifecycle hooks at module top-level
const setupFile = path.join(frontendRoot, 'src/test/setup.js');
if (fs.existsSync(setupFile)) {
  const content = fs.readFileSync(setupFile, 'utf-8');
  if (/^\s*(afterEach|beforeEach|afterAll|beforeAll)\s*\(/m.test(content)) {
    errors.push(`src/test/setup.js calls lifecycle hooks at top level. Setup files run outside suite context.`);
  }
}

// 3. Scan test files in src/ for file-level (top-level) hooks outside of describe blocks
function scanDir(dir) {
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  for (const entry of entries) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory() && entry.name !== 'node_modules') {
      scanDir(fullPath);
    } else if (/\.(test|spec)\.[jt]sx?$/.test(entry.name)) {
      const src = fs.readFileSync(fullPath, 'utf-8');
      const lines = src.split('\n');
      let braceDepth = 0;
      for (let i = 0; i < lines.length; i++) {
        const line = lines[i].trim();
        // Ignore single-line comments
        if (line.startsWith('//') || line.startsWith('/*') || line.startsWith('*')) {
          continue;
        }

        if (braceDepth === 0 && (line.startsWith('beforeEach(') || line.startsWith('afterEach('))) {
          errors.push(`${path.relative(frontendRoot, fullPath)}:${i + 1} calls hook at file level outside describe().`);
        }

        const openBraces = (line.match(/\{/g) || []).length;
        const closeBraces = (line.match(/\}/g) || []).length;
        braceDepth += (openBraces - closeBraces);
        if (braceDepth < 0) braceDepth = 0;
      }
    }
  }
}
scanDir(path.join(frontendRoot, 'src'));

if (errors.length > 0) {
  console.error('\n❌ check-test-config: FAILED with the following violations:');
  errors.forEach(e => console.error(`  - ${e}`));
  process.exit(1);
} else {
  console.log('✅ check-test-config: Vitest configuration and test hook scoping verified cleanly.');
  process.exit(0);
}

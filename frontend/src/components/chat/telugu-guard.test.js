import { describe, it, expect } from 'vitest';
import fs from 'fs';
import path from 'path';

function collectFiles(dir, exts, exclude) {
  const results = [];
  if (!fs.existsSync(dir)) return results;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory() && !entry.name.startsWith('.') && entry.name !== 'node_modules' && entry.name !== 'dist' && entry.name !== 'target') {
      results.push(...collectFiles(full, exts, exclude));
    } else if (entry.isFile() && exts.some((e) => entry.name.endsWith(e))) {
      if (!exclude.some((ex) => full.includes(ex))) {
        results.push(full);
      }
    }
  }
  return results;
}

describe('Telugu guard', () => {
  const repoRoot = path.resolve(__dirname, '../../../..');
  const frontendSrc = path.join(repoRoot, 'frontend/src');
  const backendMain = path.join(repoRoot, 'backend/src/main');
  const thisFile = path.resolve(__dirname, 'telugu-guard.test.js');

  const files = [
    ...collectFiles(frontendSrc, ['.js', '.jsx', '.ts', '.tsx', '.json'], [thisFile, '.test.jsx', '.test.js', '.test.ts']),
    ...collectFiles(backendMain, ['.java', '.json', '.properties'], []),
  ];

  it('scans both frontend and backend source/resources', () => {
    expect(files.length).toBeGreaterThan(20);
  });

  it('no Telugu script characters remain in frontend or backend source/resources', () => {
    const teluguRange = /[\u0C00-\u0C7F]/;
    const violations = [];
    for (const f of files) {
      const content = fs.readFileSync(f, 'utf8');
      if (teluguRange.test(content)) {
        violations.push(path.relative(repoRoot, f));
      }
    }
    expect(violations, 'Files with Telugu script characters: ' + violations.join(', ')).toEqual([]);
  });

  it('no answer_te field remains in frontend or backend source/resources', () => {
    const marker = 'answer' + '_te';
    const violations = [];
    for (const f of files) {
      const content = fs.readFileSync(f, 'utf8');
      if (content.includes(marker)) {
        violations.push(path.relative(repoRoot, f));
      }
    }
    expect(violations, 'Files containing answer_te: ' + violations.join(', ')).toEqual([]);
  });
});

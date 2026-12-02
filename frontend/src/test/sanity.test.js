import { describe, it, expect } from 'vitest';
import React from 'react';
import { render, screen } from './test-utils.jsx';

describe('Sanity test: Test tooling verification', () => {
  it('synchronous arithmetic and assertions work', () => {
    expect(1 + 1).toBe(2);
    expect(true).toBe(true);
  });

  it('renders a React element into JSDOM and verifies content', () => {
    render(React.createElement('span', null, 'Tooling OK'));
    expect(screen.getByText('Tooling OK')).toBeTruthy();
  });

  it('ensures previous render is automatically cleaned up on next render', () => {
    // Before rendering, queryByText should not find the element if cleaned up
    render(React.createElement('span', null, 'Second Render'));
    expect(screen.queryByText('Tooling OK')).toBeNull();
    expect(screen.getByText('Second Render')).toBeTruthy();
  });
});

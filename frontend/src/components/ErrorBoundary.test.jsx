import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { ErrorBoundary } from './ErrorBoundary';

const originalError = console.error;

const ThrowingChild = ({ shouldThrow = true }) => {
  if (shouldThrow) throw new Error('Test render crash');
  return <div>Healthy child</div>;
};

describe('ErrorBoundary', () => {
  beforeEach(() => { console.error = vi.fn(); });
  afterEach(() => { console.error = originalError; });
  it('renders children when no error', () => {
    render(
      <ErrorBoundary>
        <div>All good</div>
      </ErrorBoundary>
    );
    expect(screen.getByText('All good')).toBeTruthy();
  });

  it('renders fallback UI when child throws', () => {
    render(
      <ErrorBoundary>
        <ThrowingChild />
      </ErrorBoundary>
    );
    expect(screen.getByText('Something went wrong')).toBeTruthy();
    expect(screen.getByText(/Test render crash/)).toBeTruthy();
    expect(screen.getByText('Retry')).toBeTruthy();
    expect(screen.getByText('Go Home')).toBeTruthy();
  });

  it('uses homeHref prop for Go Home link', () => {
    render(
      <ErrorBoundary homeHref="/donor">
        <ThrowingChild />
      </ErrorBoundary>
    );
    const link = screen.getByText('Go Home').closest('a');
    expect(link.getAttribute('href')).toBe('/donor');
  });

  it('recovers on Retry click', () => {
    let shouldThrow = true;
    const Child = () => {
      if (shouldThrow) throw new Error('Boom');
      return <div>Recovered</div>;
    };

    const { rerender } = render(
      <ErrorBoundary>
        <Child />
      </ErrorBoundary>
    );

    expect(screen.getByText('Something went wrong')).toBeTruthy();

    // Fix the error, then click Retry
    shouldThrow = false;
    fireEvent.click(screen.getByText('Retry'));

    // After retry, boundary re-renders children
    expect(screen.getByText('Recovered')).toBeTruthy();
  });
});

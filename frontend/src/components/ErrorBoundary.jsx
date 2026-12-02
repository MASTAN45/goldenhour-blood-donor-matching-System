import { Component } from 'react';
import { AlertCircle, RefreshCw, Home } from 'lucide-react';

/**
 * ErrorBoundary — catches render errors in its subtree and shows a friendly
 * recovery UI instead of a blank page.
 *
 * Usage:
 *   <ErrorBoundary routeKey="/donor/profile">
 *     <DonorProfile />
 *   </ErrorBoundary>
 */
export class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false, error: null };
  }

  static getDerivedStateFromError(error) {
    return { hasError: true, error };
  }

  componentDidCatch(error, info) {
    if (import.meta.env.DEV) {
      console.error('[ErrorBoundary]', error, info?.componentStack ?? '');
    }

    // Fire-and-forget lightweight report (no PII — just message, route)
    try {
      const payload = {
        message: error?.message ?? 'unknown render error',
        route: window.location.pathname,
        component: info?.componentStack?.split('\n')[1]?.trim() ?? '',
      };
      fetch('/api/v1/client-errors', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
        // best-effort: ignore response / failures completely
      }).catch(() => {});
    } catch {
      // never throw from componentDidCatch
    }
  }

  handleRetry = () => {
    this.setState({ hasError: false, error: null });
  };

  render() {
    if (!this.state.hasError) return this.props.children;

    const goHome = this.props.homeHref ?? '/';

    return (
      <div className="min-h-[60vh] flex items-center justify-center p-6">
        <div className="glass p-10 rounded-4xl text-center max-w-md w-full border border-crimson/20">
          <div className="w-16 h-16 rounded-full bg-crimson/10 border border-crimson/20 flex items-center justify-center mx-auto mb-5">
            <AlertCircle className="w-8 h-8 text-crimson" />
          </div>
          <h2 className="text-xl font-bold mb-2 text-white">Something went wrong</h2>
          <p className="text-sm text-white/60 mb-6">
            {this.state.error?.message
              ? `Error: ${this.state.error.message}`
              : 'An unexpected error occurred on this page. Your data is safe.'}
          </p>
          <div className="flex gap-3 justify-center">
            <button
              onClick={this.handleRetry}
              className="btn-secondary flex items-center gap-2 text-sm"
            >
              <RefreshCw className="w-4 h-4" />
              Retry
            </button>
            <a href={goHome} className="btn-primary flex items-center gap-2 text-sm">
              <Home className="w-4 h-4" />
              Go Home
            </a>
          </div>
        </div>
      </div>
    );
  }
}

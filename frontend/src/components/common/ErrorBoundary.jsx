import React from 'react';
import { AlertTriangle, RefreshCw, Home, ChevronDown, ChevronUp } from 'lucide-react';

class ErrorBoundary extends React.Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false, error: null, showDetails: false };
  }

  static getDerivedStateFromError(error) {
    return { hasError: true, error };
  }

  componentDidCatch(error, errorInfo) {
    console.error('PathMate UI ErrorBoundary caught:', error, errorInfo);
  }

  handleReset = () => {
    this.setState({ hasError: false, error: null, showDetails: false });
  };

  render() {
    if (!this.state.hasError) {
      return this.props.children;
    }

    return (
      <div className="min-h-[60vh] flex items-center justify-center p-6 bg-surface text-onSurface font-sans">
        <div className="max-w-md w-full bg-surfaceContainerLowest border border-outline/25 rounded-[28px] p-7 shadow-elevation2 text-center space-y-5 animate-fade-in">
          <div className="w-14 h-14 rounded-2xl bg-rose-500/10 text-rose-600 dark:text-rose-400 flex items-center justify-center mx-auto">
            <AlertTriangle size={28} />
          </div>

          <div className="space-y-1.5">
            <h2 className="text-lg font-black text-onSurface tracking-tight">
              Something went wrong
            </h2>
            <p className="text-xs text-onSurfaceVariant leading-relaxed">
              We hit an unexpected display issue while loading this section. Your data is safe—try refreshing or returning home.
            </p>
          </div>

          <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
            <button
              type="button"
              onClick={this.handleReset}
              className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-full bg-primary hover:bg-primaryHover text-white text-xs font-bold shadow-sm transition-all active:scale-[0.98]"
            >
              <RefreshCw size={14} />
              <span>Try Again</span>
            </button>
            <button
              type="button"
              onClick={() => { window.location.href = '/'; }}
              className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-full bg-surfaceContainerHigh hover:bg-surfaceVariant text-onSurface text-xs font-bold transition-all"
            >
              <Home size={14} />
              <span>Go Home</span>
            </button>
          </div>

          {this.state.error?.message && (
            <div className="pt-2 border-t border-outline/15 text-left">
              <button
                type="button"
                onClick={() => this.setState((s) => ({ showDetails: !s.showDetails }))}
                className="flex items-center justify-between w-full text-[11px] font-semibold text-onSurfaceVariant hover:text-onSurface"
              >
                <span>Technical Details</span>
                {this.state.showDetails ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
              </button>
              {this.state.showDetails && (
                <pre className="mt-2 p-2.5 rounded-xl bg-surfaceContainerLow text-[10px] text-rose-600 dark:text-rose-400 overflow-x-auto whitespace-pre-wrap break-words">
                  {this.state.error.message}
                </pre>
              )}
            </div>
          )}
        </div>
      </div>
    );
  }
}

export default ErrorBoundary;

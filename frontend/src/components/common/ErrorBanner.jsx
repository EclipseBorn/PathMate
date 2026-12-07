import React from 'react';
import { AlertCircle, AlertTriangle, Info, RefreshCw, X } from 'lucide-react';

const VARIANTS = {
  error: {
    container: 'bg-rose-50/90 dark:bg-rose-950/40 border-rose-200 dark:border-rose-800/50 text-rose-900 dark:text-rose-100',
    iconBox: 'bg-rose-500/15 text-rose-600 dark:text-rose-400',
    Icon: AlertCircle
  },
  warning: {
    container: 'bg-amber-50/90 dark:bg-amber-950/40 border-amber-200 dark:border-amber-800/50 text-amber-900 dark:text-amber-100',
    iconBox: 'bg-amber-500/15 text-amber-600 dark:text-amber-400',
    Icon: AlertTriangle
  },
  info: {
    container: 'bg-blue-50/90 dark:bg-blue-950/40 border-blue-200 dark:border-blue-800/50 text-blue-900 dark:text-blue-100',
    iconBox: 'bg-blue-500/15 text-blue-600 dark:text-blue-400',
    Icon: Info
  }
};

const ErrorBanner = ({
  variant = 'error',
  title,
  message,
  onRetry,
  retryLabel = 'Retry',
  onDismiss,
  className = ''
}) => {
  if (!message) return null;
  const cfg = VARIANTS[variant] || VARIANTS.error;
  const IconComp = cfg.Icon;

  return (
    <div
      role="alert"
      className={`rounded-2xl border p-4 flex items-start justify-between gap-3 shadow-xs animate-fade-in text-left ${cfg.container} ${className}`}
    >
      <div className="flex items-start gap-3 min-w-0">
        <div className={`w-9 h-9 rounded-xl flex items-center justify-center flex-shrink-0 ${cfg.iconBox}`}>
          <IconComp size={18} />
        </div>
        <div className="min-w-0 space-y-0.5">
          {title && <h4 className="text-xs font-extrabold tracking-tight">{title}</h4>}
          <p className="text-xs leading-relaxed opacity-90 break-words">{message}</p>
        </div>
      </div>

      <div className="flex items-center gap-1.5 flex-shrink-0">
        {onRetry && (
          <button
            type="button"
            onClick={onRetry}
            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-full bg-white/80 dark:bg-black/30 hover:bg-white dark:hover:bg-black/50 text-xs font-bold border border-current/15 transition-all active:scale-95"
          >
            <RefreshCw size={12} />
            <span>{retryLabel}</span>
          </button>
        )}
        {onDismiss && (
          <button
            type="button"
            onClick={onDismiss}
            aria-label="Dismiss message"
            className="p-1.5 rounded-full hover:bg-black/5 dark:hover:bg-white/10 transition-colors"
          >
            <X size={14} />
          </button>
        )}
      </div>
    </div>
  );
};

export default ErrorBanner;

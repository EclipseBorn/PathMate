import { showToast } from './toast';

const STATUS_MESSAGES = {
  400: 'Please check your input and try again.',
  401: 'Your session has expired. Please sign in again.',
  403: 'Access denied. You do not have permission for this action.',
  404: 'The requested resource could not be found.',
  405: 'This action is not supported for this request.',
  409: 'This record already exists or conflicts with existing data.',
  429: 'Too many requests. Please wait a moment before trying again.',
  500: 'The server encountered an issue while processing your request. Please try again shortly.',
  502: 'Service temporarily unavailable. Please try again in a moment.',
  503: 'Service is currently busy or under maintenance. Please try again shortly.',
  504: 'The request timed out. Please check your connection and try again.'
};

/**
 * Sanitizes raw technical error strings into user-friendly messages.
 */
export const getFriendlyErrorMessage = (rawError, status = 0, fallback) => {
  const msg = typeof rawError === 'string' ? rawError : rawError?.message || '';
  const looksTechnical =
    !msg ||
    /PSQLException|BadSqlGrammar|SQL|relation |column |stack|SyntaxError|Unexpected token/i.test(msg);

  if (looksTechnical) {
    if (status && STATUS_MESSAGES[status]) return STATUS_MESSAGES[status];
    return fallback || 'Unable to complete the request right now. Please try again.';
  }
  return msg;
};

/**
 * Safe fetch helper for handling API requests professionally.
 * Prevents raw JSON syntax errors and maps HTTP status codes to meaningful UI messages.
 */
export const safeFetchJson = async (url, options = {}) => {
  const { notifyOnError = false, fallbackMessage, ...fetchOptions } = options;

  try {
    const res = await fetch(url, fetchOptions);
    const contentType = res.headers.get('content-type') || '';

    let data = null;
    if (contentType.includes('application/json')) {
      try {
        data = await res.json();
      } catch {
        data = null;
      }
    }

    if (!res.ok) {
      if (url.includes('/api/admin') && !url.includes('/api/admin/auth/login') && (res.status === 401 || res.status === 403)) {
        localStorage.removeItem('pm_admin_token');
        if (typeof window !== 'undefined' && window.location.pathname.startsWith('/admin') && window.location.pathname !== '/admin/login') {
          window.location.href = '/admin/login';
        }
      }

      const rawServerMsg = data?.error || data?.message;
      const errorText = getFriendlyErrorMessage(rawServerMsg, res.status, fallbackMessage);

      if (notifyOnError) {
        showToast(errorText, 'error');
      }
      return { ok: false, status: res.status, error: errorText, data: null };
    }

    return { ok: true, status: res.status, data: data !== null ? data : {} };
  } catch (err) {
    console.error(`Network or API call failed for ${url}:`, err);
    const netMsg = 'Unable to reach the server. Please check your internet connection and try again.';
    if (notifyOnError) {
      showToast(netMsg, 'error');
    }
    return { ok: false, status: 0, error: netMsg, data: null };
  }
};

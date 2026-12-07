/**
 * Dispatches a global toast notification rendered by GlobalToastHost.
 * @param {string} message - Human-readable message
 * @param {'success'|'error'|'warning'|'info'} type
 * @param {number} duration - Auto-dismiss in ms (default 4000)
 */
export const showToast = (message, type = 'info', duration = 4000) => {
  if (typeof window === 'undefined' || !message) return;
  window.dispatchEvent(
    new CustomEvent('pm-toast', {
      detail: { message, type, duration }
    })
  );
};

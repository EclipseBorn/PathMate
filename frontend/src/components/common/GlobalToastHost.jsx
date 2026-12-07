import React, { useEffect, useState, useCallback } from 'react';
import ToastSnackbar from './ToastSnackbar';

const GlobalToastHost = () => {
  const [toast, setToast] = useState({ isOpen: false, message: '', type: 'info', duration: 4000 });

  useEffect(() => {
    const handleToast = (e) => {
      const detail = e?.detail || {};
      if (!detail.message) return;
      setToast({
        isOpen: true,
        message: detail.message,
        type: detail.type || 'info',
        duration: detail.duration ?? 4000
      });
    };
    window.addEventListener('pm-toast', handleToast);
    return () => window.removeEventListener('pm-toast', handleToast);
  }, []);

  const handleClose = useCallback(() => {
    setToast((prev) => ({ ...prev, isOpen: false }));
  }, []);

  return (
    <ToastSnackbar
      isOpen={toast.isOpen}
      message={toast.message}
      type={toast.type}
      duration={toast.duration}
      onClose={handleClose}
    />
  );
};

export default GlobalToastHost;

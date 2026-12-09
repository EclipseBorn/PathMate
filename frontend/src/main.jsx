import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './styles/index.css'
import App from './App.jsx'

// Intercept relative fetch calls to point to the Spring Boot backend on Render
const originalFetch = window.fetch;
window.fetch = async (...args) => {
  let [resource, config] = args;
  if (typeof resource === 'string' && (resource.startsWith('/api') || resource.startsWith('/auth') || resource.startsWith('/uploads'))) {
    const baseUrl = import.meta.env.VITE_API_URL || (import.meta.env.DEV ? '' : 'https://pathmate-backend-new.onrender.com');
    resource = baseUrl + resource;
  }
  return originalFetch(resource, config);
};

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)


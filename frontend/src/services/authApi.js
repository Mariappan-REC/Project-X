import { fetchApi } from './api';

/**
 * Authentication service communicating with Spring Security endpoints.
 * All requests automatically transmit HttpOnly session cookies via credentials: 'include'.
 */
export const authApi = {
  /**
   * Authenticates the administrator credentials.
   * @param {string} email
   * @param {string} password
   * @returns {Promise<{authenticated: boolean, email: string, role: string}>}
   */
  async login(email, password) {
    return fetchApi('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
  },

  /**
   * Logs out the current administrator session.
   * @returns {Promise<{authenticated: boolean, message: string}>}
   */
  async logout() {
    return fetchApi('/api/auth/logout', {
      method: 'POST',
    });
  },

  /**
   * Checks current server-side session authentication status.
   * @returns {Promise<{authenticated: boolean, email?: string, role?: string}>}
   */
  async getStatus() {
    return fetchApi('/api/auth/status', {
      method: 'GET',
    });
  },

  /**
   * Fetches CSRF token if enabled on the backend.
   * @returns {Promise<{token: string, headerName: string, parameterName: string}>}
   */
  async getCsrf() {
    return fetchApi('/api/auth/csrf', {
      method: 'GET',
    });
  },
};

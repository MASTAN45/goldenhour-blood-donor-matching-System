/**
 * Centralized error mapping for all API calls.
 * PROMPT 3.1 PART 1b requirement.
 */

export class ApiError extends Error {
  constructor(status, code, message, details = null, method = null, url = null, body = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.message = message;
    this.details = details;
    this.method = method;
    this.url = url;
    this.body = body;
  }
}

/**
 * Maps HTTP errors and network failures to user-friendly messages.
 * @param {Response|null} response - Fetch response object or null for network failure
 * @param {Error|null} networkError - Original network error if any
 * @param {string} method - HTTP method
 * @param {string} url - Request URL
 * @param {object|null} errorBody - Parsed error response body
 * @returns {ApiError}
 */
export function mapError(response, networkError, method, url, errorBody = null) {
  const isDev = import.meta.env.DEV;

  // Network failure (no response)
  if (!response) {
    const message = 'We cannot reach GoldenHour right now. The service may be restarting. Please try again in a moment.';
    return new ApiError(0, 'NETWORK_ERROR', message, null, method, url);
  }

  const status = response.status;
  let message = '';
  let code = '';
  let details = null;

  // Extract error details from response body
  if (errorBody) {
    code = errorBody.code || '';
    details = errorBody.details || null;
    
    // Use server message if available
    if (errorBody.message) {
      message = errorBody.message;
    }
  }

  // Map status codes to user-friendly messages
  if (!message) {
    switch (status) {
      case 400:
        message = 'The information you provided is invalid. Please check and try again.';
        break;
      case 401:
        // Special case for login
        if (url.includes('/auth/login')) {
          message = 'Incorrect email or password.';
        } else {
          message = 'Your session has expired. Please sign in again.';
        }
        break;
      case 403:
        message = 'You do not have permission to do that.';
        break;
      case 404:
        message = 'The requested resource was not found.';
        break;
      case 409:
        message = details ? 'Some information conflicts with existing data.' : 'This resource already exists.';
        break;
      case 429:
        // Extract Retry-After header if available
        const retryAfter = response.headers?.get('Retry-After');
        if (retryAfter) {
          message = `Too many attempts. Try again in ${retryAfter} seconds.`;
        } else {
          message = 'Too many attempts. Please slow down and try again in a moment.';
        }
        code = 'RATE_LIMIT';
        break;
      case 500:
      case 502:
      case 503:
      case 504:
        message = 'Something went wrong on our side. Please try again.';
        code = 'SERVER_ERROR';
        break;
      default:
        message = `An unexpected error occurred (${status}).`;
        break;
    }
  }

  return new ApiError(status, code, message, details, method, url, errorBody);
}

/**
 * Checks if the API is healthy by pinging /actuator/health
 * @returns {Promise<boolean>}
 */
export async function checkApiHealth() {
  try {
    const response = await fetch('/api/v1/actuator/health', {
      method: 'GET',
      headers: { 'Accept': 'application/json' }
    });
    return response.ok;
  } catch {
    return false;
  }
}

/**
 * Retries a function with exponential backoff
 * @param {Function} fn - Async function to retry
 * @param {number} maxAttempts - Maximum retry attempts (default 3)
 * @param {number} baseDelay - Base delay in ms (default 1000)
 * @returns {Promise<any>}
 */
export async function retryWithBackoff(fn, maxAttempts = 3, baseDelay = 1000) {
  let lastError;
  
  for (let attempt = 0; attempt < maxAttempts; attempt++) {
    try {
      return await fn();
    } catch (error) {
      lastError = error;
      
      if (attempt < maxAttempts - 1) {
        const delay = baseDelay * Math.pow(2, attempt);
        await new Promise(resolve => setTimeout(resolve, delay));
      }
    }
  }
  
  throw lastError;
}

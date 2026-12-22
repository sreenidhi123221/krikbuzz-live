import axios from 'axios'

export class ApiError extends Error {
  constructor(message, originalError, options = {}) {
    super(message)
    this.name = 'ApiError'
    this.originalError = originalError
    this.status = options.status
    this.code = options.code
  }
}

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  timeout: 10000,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
})

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.code === 'ECONNABORTED') {
      throw new ApiError(
        'The request timed out. Please try again.',
        error,
        { code: error.code },
      )
    }

    if (error.response) {
      const responseData = error.response.data
      const backendMessage =
        responseData?.message ||
        responseData?.error ||
        responseData?.detail

      throw new ApiError(
        backendMessage
          ? `Backend error: ${backendMessage}`
          : `Backend request failed with status ${error.response.status}.`,
        error,
        {
          status: error.response.status,
          code: error.code,
        },
      )
    }

    if (error.request) {
      throw new ApiError(
        'Unable to connect to the backend. Check that it is running and accessible.',
        error,
        { code: error.code },
      )
    }

    throw new ApiError(
      error.message || 'An unexpected request error occurred.',
      error,
      { code: error.code },
    )
  },
)

export default apiClient

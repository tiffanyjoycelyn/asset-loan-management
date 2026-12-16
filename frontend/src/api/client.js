// HTTP client kecil di atas fetch.
// - Token login TIDAK pernah disentuh JavaScript: tersimpan di cookie HttpOnly yang dikelola browser.
// - Untuk request yang mengubah data, token CSRF dibaca dari cookie XSRF-TOKEN lalu dikirim
//   di header X-XSRF-TOKEN (pola double-submit cookie).

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS']);

export class ApiError extends Error {
  constructor(status, body) {
    super(body?.message || defaultMessage(status));
    this.name = 'ApiError';
    this.status = status;
    this.code = body?.code;
    this.fieldErrors = body?.fieldErrors || {};
  }
}

function defaultMessage(status) {
  if (status === 0) return 'Tidak dapat terhubung ke server. Pastikan backend sedang berjalan.';
  if (status >= 500) return 'Terjadi kesalahan pada server. Silakan coba lagi.';
  return 'Permintaan tidak dapat diproses.';
}

let unauthorizedHandler = null;

/** Dipanggil saat sesi berakhir (401) di tengah pemakaian aplikasi. */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

function readCookie(name) {
  const prefix = `${name}=`;
  const match = document.cookie.split('; ').find((part) => part.startsWith(prefix));
  return match ? decodeURIComponent(match.substring(prefix.length)) : null;
}

/**
 * Memastikan cookie XSRF-TOKEN tersedia sebelum request POST/PUT/DELETE.
 * @returns {Promise<boolean>} false jika server tidak dapat dihubungi
 */
export async function ensureCsrfToken(force = false) {
  if (!force && readCookie(CSRF_COOKIE)) return true;
  try {
    const response = await fetch('/api/auth/csrf', {
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
    });
    return response.ok;
  } catch {
    return false;
  }
}

async function parseBody(response) {
  if (response.status === 204) return null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    try {
      return await response.json();
    } catch {
      return null;
    }
  }
  return null;
}

async function request(method, url, body, options = {}) {
  const { skipAuthRedirect = false, retryOnCsrf = true } = options;
  const upperMethod = method.toUpperCase();
  const headers = { Accept: 'application/json' };

  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (!SAFE_METHODS.has(upperMethod)) {
    const serverReachable = await ensureCsrfToken();
    const csrfToken = readCookie(CSRF_COOKIE);
    if (!csrfToken) {
      // Server tidak bisa dihubungi, ATAU server sudah mengirim cookie tetapi browser menolak menyimpannya
      // (umumnya: cookie Secure di http:// pada Safari)
      throw new ApiError(
        0,
        serverReachable
          ? {
              message:
                'Browser tidak menyimpan cookie keamanan. Jika aplikasi dibuka lewat http:// (bukan https) di Safari, ' +
                'set COOKIE_SECURE=false di file .env lalu restart backend.',
            }
          : null,
      );
    }
    headers[CSRF_HEADER] = csrfToken;
  }

  let response;
  try {
    response = await fetch(url, {
      method: upperMethod,
      headers,
      credentials: 'same-origin',
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, null);
  }

  const data = await parseBody(response);
  if (response.ok) return data;

  // Token CSRF hilang/kedaluwarsa: ambil token baru lalu ulangi sekali
  if (response.status === 403 && data?.code === 'CSRF_INVALID' && retryOnCsrf) {
    await ensureCsrfToken(true);
    return request(method, url, body, { ...options, retryOnCsrf: false });
  }

  if (response.status === 401 && !skipAuthRedirect && unauthorizedHandler) {
    unauthorizedHandler();
  }
  throw new ApiError(response.status, data);
}

export const http = {
  get: (url, options) => request('GET', url, undefined, options),
  post: (url, body, options) => request('POST', url, body, options),
  put: (url, body, options) => request('PUT', url, body, options),
  delete: (url, options) => request('DELETE', url, undefined, options),
};

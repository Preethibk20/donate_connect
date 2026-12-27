/**
 * photoHelper.ts
 * Utility functions for resolving donation photo URLs.
 *
 * Donation photos are stored on the backend filesystem and served via:
 *   GET /api/donations/photo/{filename}
 *
 * A donation's photoUrls array contains strings in one of these forms:
 *   1. Full absolute URL: "https://..."  → use as-is (legacy/cloud)
 *   2. Relative API path: "/api/donations/photo/uuid.jpg"  → prefix with backend base URL
 *   3. Data URI: "data:image/..."  → use as-is (legacy inline base64)
 */

const BACKEND_BASE_URL = import.meta.env.VITE_API_BASE_URL
  ? import.meta.env.VITE_API_BASE_URL.replace(/\/api$/, '')
  : '';

/**
 * Resolve a photo URL for display.
 * Handles relative API paths, absolute URLs, and data URIs.
 */
export const getPhotoUrl = (url: string): string => {
  if (!url) return '';

  // Already absolute (https:// or http://) or data URI
  if (url.startsWith('http') || url.startsWith('data:')) {
    return url;
  }

  // Relative path starting with /api/donations/photo/ → prefix with backend base
  if (url.startsWith('/api/')) {
    return `${BACKEND_BASE_URL}${url}`;
  }

  // Fallback: just return as-is
  return url;
};

// Session cache of photo URLs known to be missing/404 (e.g. legacy Render ephemeral uploads)
const failedPhotoUrls = new Set<string>();

/**
 * Mark a resolved photo URL as broken/unavailable for the current session
 * so it doesn't flicker or re-request on re-renders or tab switches.
 */
export const markPhotoFailed = (url: string): void => {
  if (url) {
    failedPhotoUrls.add(url);
  }
};

/**
 * Check whether a photo URL has already failed to load in this session.
 */
export const isPhotoFailed = (url: string): boolean => {
  if (!url) return true;
  return failedPhotoUrls.has(url) || failedPhotoUrls.has(getPhotoUrl(url));
};

/**
 * Filter a list of raw photo URLs down to resolved URLs that have not failed.
 */
export const getValidPhotoUrls = (photoUrls: string[] | null | undefined): string[] => {
  if (!photoUrls || photoUrls.length === 0) return [];
  return photoUrls
    .map((raw) => getPhotoUrl(raw))
    .filter((resolved) => Boolean(resolved) && !failedPhotoUrls.has(resolved));
};

/**
 * Get the first photo from a donation's photoUrls array, with a fallback placeholder.
 */
export const getPrimaryPhotoUrl = (photoUrls: string[] | null | undefined, fallback = '/placeholder-donation.svg'): string => {
  const valid = getValidPhotoUrls(photoUrls);
  return valid[0] || fallback;
};

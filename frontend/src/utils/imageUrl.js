export function resolveImageUrl(value) {
  if (typeof value !== 'string' || !value.trim()) return undefined;
  const imageUrl = value.trim();
  if (!imageUrl.startsWith('/uploads/')) return imageUrl;
  const apiUrl = import.meta.env.VITE_API_URL || '/api';
  const apiOrigin = new URL(apiUrl, window.location.origin).origin;
  return new URL(imageUrl, apiOrigin).toString();
}
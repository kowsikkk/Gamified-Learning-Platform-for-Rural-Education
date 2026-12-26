// Shared API base URL configuration for EduQuest frontend.
// Uses direct CRA build-time `process.env.REACT_APP_API_BASE_URL` access
// (no `typeof process` guard or optional chaining) so webpack DefinePlugin
// statically inlines the configured URL string into production browser bundles.

export const normalizeApiBaseUrl = (raw) =>
  String(raw || '').trim().replace(/\/+$/, '');

export const getApiBaseUrl = () =>
  normalizeApiBaseUrl(process.env.REACT_APP_API_BASE_URL || '');

export const API_BASE_URL = getApiBaseUrl();

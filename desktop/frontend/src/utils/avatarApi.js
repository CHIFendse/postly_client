import { API_BASE } from '../pages/chat/lib/api';

const avatarCache = new Map();
const placeholderCache = new Map();
const AVATAR_CHANGED_EVENT = 'postly-avatar-changed';

export function getAvatarUrl(userId, version = '') {
    if (!userId) return '';
    const revision = version || localStorage.getItem(`avatar_revision_${userId}`) || '';
    const suffix = revision ? `&v=${encodeURIComponent(revision)}` : '';
    return `/avatar?user_id=${encodeURIComponent(userId)}${suffix}`;
}

export function getCachedPlaceholder(userId) {
    if (!userId) return null;
    return placeholderCache.get(String(userId)) || null;
}

export function setCachedPlaceholder(userId, placeholder) {
    if (userId && placeholder) {
        placeholderCache.set(String(userId), placeholder);
    }
}

export async function loadAvatarObjectUrl(url, signal) {
    if (!url) return null;
    const isCurrentAvatar = url.includes('/avatar?user_id=');
    if (!isCurrentAvatar && avatarCache.has(url)) {
        return avatarCache.get(url);
    }

    const token = localStorage.getItem('jwt_token');
    const request = fetch(`${API_BASE}${url}`, {
        cache: isCurrentAvatar ? 'no-store' : 'default',
        signal,
        headers: { Authorization: `Bearer ${token}` }
    }).then(async response => {
        if (!response.ok) return null;
        const blob = await response.blob();
        return URL.createObjectURL(blob);
    });

    request.catch(() => avatarCache.delete(url));
    if (!isCurrentAvatar) avatarCache.set(url, request);
    return request;
}

export function clearAvatarCache(userId, newPlaceholder = '') {
    const version = String(Date.now());
    localStorage.setItem(`avatar_revision_${userId}`, version);
    if (newPlaceholder) {
        placeholderCache.set(String(userId), newPlaceholder);
    }

    const prefix = getAvatarUrl(userId).split('&')[0];
    for (const [url, value] of avatarCache) {
        if (url.split('&')[0] !== prefix) continue;
        avatarCache.delete(url);
        value.then(objectUrl => objectUrl && URL.revokeObjectURL(objectUrl)).catch(() => {});
    }

    window.dispatchEvent(new CustomEvent(AVATAR_CHANGED_EVENT, {
        detail: { userId, version, placeholder: newPlaceholder }
    }));
}

export { AVATAR_CHANGED_EVENT };

async function avatarRequest(path, options = {}) {
    const token = localStorage.getItem('jwt_token');
    const response = await fetch(`${API_BASE}${path}`, {
        ...options,
        headers: {
            Authorization: `Bearer ${token}`,
            ...(options.body ? { 'Content-Type': 'application/json' } : {}),
            ...options.headers
        }
    });
    if (!response.ok) {
        const message = await response.text().catch(() => '');
        throw new Error(`${path}: ${response.status}${message ? ` - ${message}` : ''}`);
    }
    return response.json();
}

export async function uploadAvatar(file, userId = '') {
    const formData = new FormData();
    formData.append('avatar', file);

    const token = localStorage.getItem('jwt_token');
    const currentId = userId || localStorage.getItem('id') || '';

    const res = await fetch(`${API_BASE}/uploadFile`, {
        method: 'POST',
        headers: {
            Authorization: `Bearer ${token}`
        },
        body: formData
    });

    if (!res.ok) {
        const message = await res.text().catch(() => '');
        throw new Error(`avatar upload error: ${res.status}${message ? ` - ${message}` : ''}`);
    }

    const result = await res.json();
    const placeholder = result.avatar_placeholder || result.placeholder || '';
    const targetUserId = currentId || result.user_id;

    if (targetUserId) {
        clearAvatarCache(targetUserId, placeholder);
    }

    return result;
}

export function deleteAvatar(s3Key, userId = '') {
    return avatarRequest('/deleteAvatar', {
        method: 'POST',
        body: JSON.stringify({ s3_key: s3Key })
    }).then(res => {
        if (userId) {
            clearAvatarCache(userId);
        }
        return res;
    });
}

export async function getAvatars(userId = '') {
    const query = userId ? `?user_id=${encodeURIComponent(userId)}` : '';
    const entries = await avatarRequest(`/getAvatars${query}`);
    if (Array.isArray(entries) && entries.length > 0 && userId) {
        const first = entries[0];
        if (first.avatar_placeholder) {
            setCachedPlaceholder(userId, first.avatar_placeholder);
        }
    }
    return entries;
}

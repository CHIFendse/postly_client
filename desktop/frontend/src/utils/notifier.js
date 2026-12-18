import { Show, Clear, DismissChat } from '@bindings/client/components/notifier';
import { getAvatarUrl, loadAvatarObjectUrl } from './avatarApi';

/* ── Настройки (хранятся на устройстве) ── */
const SETTINGS_KEY = 'notif_settings_v1';

export const DEFAULT_NOTIF_SETTINGS = {
    enabled: true,            // общий выключатель
    messages: true,           // новые сообщения
    friends: true,            // заявки в друзья и принятие заявки
    preview: true,            // показывать текст сообщения
    sound: true,              // звуковое уведомление
};

export function getNotifSettings() {
    try {
        const raw = JSON.parse(localStorage.getItem(SETTINGS_KEY) || '{}');
        return { ...DEFAULT_NOTIF_SETTINGS, ...(raw && typeof raw === 'object' ? raw : {}) };
    } catch (_) {
        return { ...DEFAULT_NOTIF_SETTINGS };
    }
}

export function saveNotifSettings(patch) {
    const next = { ...getNotifSettings(), ...patch };
    try { localStorage.setItem(SETTINGS_KEY, JSON.stringify(next)); } catch (_) {}
    return next;
}

/* ── Показ уведомления ── */
const AVATAR_TIMEOUT_MS = 1500;
const preparations = new Set();
let messageOrder = Promise.resolve();
let nativeOrder = Promise.resolve();

function nativeCall(operation) {
    const result = nativeOrder.then(operation);
    nativeOrder = result.catch(() => {});
    return result;
}

async function loadNotificationAvatar(userId, signal) {
    const url = await loadAvatarObjectUrl(getAvatarUrl(userId), signal);
    if (!url) return '';
    try {
        const image = new Image();
        image.src = url;
        await image.decode();
        const canvas = document.createElement('canvas');
        canvas.width = canvas.height = 144;
        const size = Math.min(image.naturalWidth, image.naturalHeight);
        canvas.getContext('2d').drawImage(image,
            (image.naturalWidth - size) / 2, (image.naturalHeight - size) / 2, size, size,
            0, 0, canvas.width, canvas.height);
        return canvas.toDataURL('image/webp', 0.94);
    } finally {
        URL.revokeObjectURL(url);
    }
}

function prepareAvatar(notification, controller) {
    const fallback = notification.avatar_placeholder || '';
    if (!notification.sender_id) return Promise.resolve(fallback);
    let timer;
    const timeout = new Promise(resolve => {
        controller.signal.addEventListener('abort', () => resolve(fallback), { once: true });
        timer = setTimeout(() => controller.abort(), AVATAR_TIMEOUT_MS);
    });
    const photo = loadNotificationAvatar(notification.sender_id, controller.signal)
        .then(src => src || fallback, () => fallback);
    return Promise.race([photo, timeout]).finally(() => clearTimeout(timer));
}

function cancelPreparations(matches) {
    for (const task of preparations) {
        if (matches(task)) {
            task.cancelled = true;
            task.controller.abort();
        }
    }
}

export function showNotification(notification) {
    const task = { chatId: notification.chat_id, controller: new AbortController(), cancelled: false };
    preparations.add(task);
    const avatar = prepareAvatar(notification, task.controller);
    const result = messageOrder.then(async () => {
        const source = await avatar;
        if (task.cancelled) return false;
        return nativeCall(async () => {
            if (task.cancelled) return false;
            await Show({ ...notification, avatar_source: source, sound: getNotifSettings().sound });
            return true;
        });
    }).catch(e => {
        console.warn('notification failed:', e);
        return false;
    }).finally(() => preparations.delete(task));
    messageOrder = result;
    return result;
}

export function clearNotifications() {
    cancelPreparations(() => true);
    return nativeCall(Clear);
}

export function dismissChatNotifications(chatId) {
    cancelPreparations(task => task.chatId === chatId);
    return nativeCall(() => DismissChat(chatId));
}

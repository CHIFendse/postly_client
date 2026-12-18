import { useCallback, useEffect, useRef } from 'react';
import { Events, Window } from '@wailsio/runtime';
import { useInitData } from '../context/InitDataContext';
import {
    getNotifSettings,
    showNotification,
    dismissChatNotifications,
} from '../utils/notifier';
import { getCachedPlaceholder } from '../utils/avatarApi';

/*
 * Единое место, где события сервера превращаются в уведомления:
 *  - счётчики непрочитанных по чатам (бейдж в списке + число в заголовке окна);
 *  - тосты на рабочем столе через Go-сервис Notifier;
 *  - реакция на клик по уведомлению: открыть нужный чат / вкладку «Друзья».
 *
 * Подписка на 'server_message' одна и живёт всё время, пока открыт основной экран.
 */

const PREVIEW_LIMIT = 120;
const BASE_TITLE = 'Postly';

const isFocused = () => document.hasFocus() && !document.hidden;

const clip = text => (text.length > PREVIEW_LIMIT ? `${text.slice(0, PREVIEW_LIMIT)}…` : text);

// Текст сообщения для превью (вложения описываем словами)
function describeMessage(msg) {
    switch (msg.message_type) {
        case 'image': return 'Фотография';
        case 'voice': return 'Голосовое сообщение';
        case 'video': return 'Видео';
        case 'file': return msg.file_name ? `Файл: ${msg.file_name}` : 'Файл';
        default: return msg.text || '';
    }
}

export default function useNotifications({ activeChatId, onOpenChat, onOpenFriends }) {
    const {
        chats,
        groups,
        friends,
        totalUnread,
        reload,
        refreshFriendRequests,
        incrementUnread,
        clearUnread,
    } = useInitData();

    // Всегда актуальные значения для обработчиков, чтобы не пересоздавать подписки
    const chatsRef = useRef(chats);
    const groupsRef = useRef(groups);
    const friendsRef = useRef(friends);
    const activeRef = useRef(activeChatId);
    const openChatRef = useRef(onOpenChat);
    const openFriendsRef = useRef(onOpenFriends);
    chatsRef.current = chats;
    groupsRef.current = groups;
    friendsRef.current = friends;
    activeRef.current = activeChatId;
    openChatRef.current = onOpenChat;
    openFriendsRef.current = onOpenFriends;

    const findChat = useCallback(chatId => {
        const id = String(chatId);
        const chat = chatsRef.current.find(c => String(c.id) === id);
        if (chat) return { chat, isGroup: false };
        const group = groupsRef.current.find(c => String(c.id) === id);
        if (group) return { chat: group, isGroup: true };
        return { chat: null, isGroup: false };
    }, []);

    const openNotification = useCallback(({ kind, chatId }) => {
        if (kind === 'message' && chatId) {
            const { chat, isGroup } = findChat(chatId);
            openChatRef.current?.(String(chatId), chat?.name || '', chat?.user_id || '', isGroup);
        } else if (kind === 'friend_request' || kind === 'friend_accepted') {
            openFriendsRef.current?.();
        }
    }, [findChat]);

    // Открытый чат при возвращении фокуса считается прочитанным
    useEffect(() => {
        if (activeChatId && isFocused()) {
            clearUnread(activeChatId);
            dismissChatNotifications(String(activeChatId)).catch(console.error);
        }
    }, [activeChatId, clearUnread]);

    useEffect(() => {
        const onFocus = () => {
            if (activeRef.current && isFocused()) {
                clearUnread(activeRef.current);
                dismissChatNotifications(String(activeRef.current)).catch(console.error);
            }
        };
        window.addEventListener('focus', onFocus);
        document.addEventListener('visibilitychange', onFocus);
        return () => {
            window.removeEventListener('focus', onFocus);
            document.removeEventListener('visibilitychange', onFocus);
        };
    }, [clearUnread]);

    // Число непрочитанных в заголовке окна
    useEffect(() => {
        const title = totalUnread > 0 ? `${BASE_TITLE} (${totalUnread > 99 ? '99+' : totalUnread})` : BASE_TITLE;
        try { Window.SetTitle(title)?.catch?.(() => {}); } catch (_) {}
    }, [totalUnread]);
    useEffect(() => () => {
        try { Window.SetTitle(BASE_TITLE)?.catch?.(() => {}); } catch (_) {}
    }, []);

    useEffect(() => {
        let mounted = true;
        const notify = notification => {
            if (!mounted) return;
            const settings = getNotifSettings();
            const kindEnabled = notification.kind === 'message' ? settings.messages : settings.friends;
            if (!settings.enabled || !kindEnabled) return;
            showNotification(notification);
        };

        const notifyMessage = (msg, chat, isGroup, settings) => {
            const chatId = String(msg.chat_id);
            const text = clip(describeMessage(msg));
            const sender = msg.username || chat?.name || 'Новое сообщение';
            notify({
                id: `msg-${msg.id || msg.message_id}`,
                title: isGroup && chat?.name ? `${sender} · ${chat.name}` : sender,
                body: settings.preview ? text : 'Новое сообщение',
                kind: 'message',
                chat_id: chatId,
                sender_id: String(msg.sender_id),
                sender_name: sender,
                avatar_placeholder: getCachedPlaceholder(msg.sender_id) || '',
            });
        };

        const unsubMessages = Events.On('server_message', async event => {
            const msg = event.data;
            if (!msg) return;

            switch (msg.type) {
                case 'NEW_MESSAGE': {
                    const myId = String(localStorage.getItem('id') || '');
                    if (String(msg.sender_id) === myId) return; // свои сообщения не считаем

                    const chatId = String(msg.chat_id);
                    const isActiveAndVisible = String(activeRef.current) === chatId && isFocused();

                    // Счётчик непрочитанных не зависит от настроек системных уведомлений
                    if (!isActiveAndVisible) incrementUnread(chatId);

                    const settings = getNotifSettings();
                    if (isActiveAndVisible || !settings.enabled || !settings.messages) return;

                    const { chat, isGroup } = findChat(chatId);
                    notifyMessage(msg, chat, isGroup, settings);
                    break;
                }

                case 'FRIEND_REQUEST': {
                    // Одно событие — одно обновление заявок (ChatsMenu это событие не обрабатывает)
                    const list = await refreshFriendRequests();
                    const req = (list || []).find(r => String(r.id) === String(msg.request_id));
                    notify({
                        id: `friend-req-${msg.request_id || Date.now()}`,
                        title: 'Новая заявка в друзья',
                        body: `${req?.username || 'Пользователь'} хочет добавить вас в друзья`,
                        kind: 'friend_request',
                        sender_id: String(msg.sender_id),
                        sender_name: req?.username || 'Пользователь',
                        avatar_placeholder: req?.avatar_placeholder || getCachedPlaceholder(msg.sender_id) || '',
                    });
                    break;
                }

                case 'FRIEND_ACCEPTED': {
                    // Событие приходит обеим сторонам; принявший заявку сам об этом знает
                    const fresh = await reload();
                    if (String(msg.actor_id) === String(localStorage.getItem('id'))) return;
                    const source = fresh?.friends || friendsRef.current;
                    const friend = source.find(f => String(f.id) === String(msg.friend_id));
                    notify({
                        id: `friend-acc-${msg.friend_id || Date.now()}`,
                        title: 'Заявка принята',
                        body: `${friend?.username || 'Пользователь'} теперь у вас в друзьях`,
                        kind: 'friend_accepted',
                        sender_id: String(msg.friend_id),
                        sender_name: friend?.username || 'Пользователь',
                        avatar_placeholder: friend?.avatar_placeholder || getCachedPlaceholder(msg.friend_id) || '',
                    });
                    break;
                }

                default:
                    break;
            }
        });

        // Клик по системному уведомлению (окно поднимает Go-сервис)
        const unsubClick = Events.On('notification_clicked', event => {
            const d = event.data || {};
            openNotification({ kind: d.kind, chatId: d.chat_id });
        });

        return () => {
            mounted = false;
            unsubMessages();
            unsubClick();
        };
    }, [incrementUnread, refreshFriendRequests, reload, findChat, openNotification]);
}

import './userProfile.css';

import { useState, useEffect, useRef } from 'react';
import { SendFriendRequest, DeleteFriend } from '@bindings/client/components/chatsmenu';
import { useInitData } from '../context/InitDataContext';
import Avatar from './Avatar';
import AvatarGallery from './AvatarGallery';
import ImageViewer from '../pages/chat/components/ImageViewer';
import { 
    AVATAR_CHANGED_EVENT, 
    getAvatarUrl, 
    getAvatars, 
    loadAvatarObjectUrl, 
    getCachedPlaceholder, 
    setCachedPlaceholder 
} from '../utils/avatarApi';

function UserProfile({
    chatName,
    chatId,
    userId,
    onClose,
    getAvatarColor
}) {
    const [isFriend, setIsFriend] = useState(null);
    const [loading, setLoading] = useState(true);
    const [actionLoading, setActionLoading] = useState(false);
    const [avatarSrc, setAvatarSrc] = useState(null);
    const [avatarVersion, setAvatarVersion] = useState('');
    const [avatarPlaceholder, setAvatarPlaceholder] = useState(() => getCachedPlaceholder(userId) || '');
    const [avatarHistory, setAvatarHistory] = useState([]);
    const [showAvatar, setShowAvatar] = useState(false);
    const token = localStorage.getItem("jwt_token");
    const { friends, loaded, reload } = useInitData();
    const friendsRef = useRef(friends);
    friendsRef.current = friends;

    useEffect(() => {
        let active = true;
        setAvatarSrc(null);
        if (!userId) return undefined;

        const cachedPh = getCachedPlaceholder(userId);
        if (cachedPh) setAvatarPlaceholder(cachedPh);

        loadAvatarObjectUrl(getAvatarUrl(userId, avatarVersion)).then(src => {
            if (active) setAvatarSrc(src);
        }).catch(() => {});

        getAvatarsForUser(userId).then(history => {
            if (active) {
                setAvatarHistory(history);
                if (history[0]?.avatar_placeholder) {
                    setAvatarPlaceholder(history[0].avatar_placeholder);
                    setCachedPlaceholder(userId, history[0].avatar_placeholder);
                }
            }
        }).catch(() => {
            if (active) setAvatarHistory([]);
        });

        return () => { active = false; };
    }, [userId, avatarVersion]);

    useEffect(() => {
        const refresh = event => {
            if (event.detail?.userId === userId) {
                setAvatarVersion(event.detail.version);
                if (event.detail.placeholder) {
                    setAvatarPlaceholder(event.detail.placeholder);
                }
            }
        };
        window.addEventListener(AVATAR_CHANGED_EVENT, refresh);
        return () => window.removeEventListener(AVATAR_CHANGED_EVENT, refresh);
    }, [userId]);

    const getAvatarsForUser = async targetUserId => {
        const entries = await getAvatars(targetUserId);
        return Promise.all((Array.isArray(entries) ? entries : []).map(async entry => ({
            ...entry,
            src: await loadAvatarObjectUrl(entry.url),
            downloadUrl: entry.url
        })));
    };

    useEffect(() => {
        if (!chatName) return;
        if (!loaded) {
            setLoading(true);
            return;
        }
        setIsFriend(friendsRef.current.some(friend => friend.username === chatName));
        setLoading(false);
    }, [chatName, loaded]);

    const handleFriendAction = async () => {
        if (actionLoading) return;
        setActionLoading(true);

        try {
            if (isFriend) {
                await DeleteFriend(chatName, token);
                setIsFriend(false);
                reload();
            } else {
                await SendFriendRequest(chatName, token);
                setIsFriend(true); 
                reload();
            }
        } catch (err) {
            console.error("Ошибка при изменении статуса друга:", err);
        } finally {
            setActionLoading(false);
        }
    };

    return (
        <>
        <aside className="user-profile">
            <div className="user-profile-header">
                <h2>Профиль</h2>
                <button
                    className="user-profile-close"
                    type="button"
                    onClick={onClose}
                >
                    ×
                </button>
            </div>

            <div className="user-profile-content">
                <Avatar
                    userId={userId}
                    name={chatName}
                    size={102}
                    className="user-profile-avatar"
                    color={getAvatarColor(chatName)}
                    placeholder={avatarPlaceholder}
                    onClick={avatarSrc ? () => setShowAvatar(true) : undefined}
                />

                <div className="user-profile-name">
                    {chatName}
                </div>

                <div className="user-profile-divider" />

                <button
                    className="user-profile-action"
                    type="button"
                >
                    Позвонить
                </button>

                {loading ? (
                    <button className="user-profile-action" type="button" disabled>
                        Загрузка...
                    </button>
                ) : (
                    <button
                        className={`user-profile-action ${isFriend ? "remove-btn" : "add-btn"}`}
                        type="button"
                        disabled={actionLoading}
                        onClick={handleFriendAction}
                    >
                        {actionLoading ? "Обработка..." : (isFriend ? "Удалить из друзей" : "Добавить в друзья")}
                    </button>
                )}
            </div>
        </aside>
        {showAvatar && avatarHistory.length > 0 && (
            <AvatarGallery avatars={avatarHistory} onClose={() => setShowAvatar(false)} />
        )}
        {showAvatar && avatarHistory.length === 0 && avatarSrc && (
            <ImageViewer src={avatarSrc} downloadUrl={getAvatarUrl(userId)} onClose={() => setShowAvatar(false)} />
        )}
        </>
    );
}

export default UserProfile;
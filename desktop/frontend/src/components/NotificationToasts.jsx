import { useEffect, useState } from 'react';
import { Events } from '@wailsio/runtime';
import { Dismiss, Open, Visible } from '@bindings/client/components/notifier';
import { getAvatarColor } from '../utils/avatarHelper';
import postlyIcon from '../../../build/appicon.png';
import './NotificationToasts.css';

function decodeImage(src) {
    const image = new Image();
    image.src = src;
    return image.decode();
}

function useNotificationAvatar(source, placeholder) {
    const [src, setSrc] = useState(source || placeholder ? null : '');

    useEffect(() => {
        if (!source && !placeholder) return;
        let active = true;
        const ready = async () => {
            for (const candidate of new Set([source, placeholder])) {
                if (!candidate) continue;
                try {
                    await decodeImage(candidate);
                    if (active) setSrc(candidate);
                    return;
                } catch (_) {}
            }
            if (active) setSrc('');
        };
        ready();
        return () => { active = false; };
    }, [source, placeholder]);

    return src;
}

function NotificationToast({ toast }) {
    const avatar = useNotificationAvatar(toast.avatar_source, toast.avatar_placeholder);
    useEffect(() => {
        if (avatar === null) return;
        const timer = setTimeout(() => Dismiss(toast.id).catch(console.error), 6000);
        return () => clearTimeout(timer);
    }, [toast.id, avatar]);

    if (avatar === null) return <div className="notification-toast-slot" aria-hidden="true" />;

    const sender = toast.sender_name || toast.title;

    return (
        <div className="notification-toast">
            <div className="notification-toast-app">
                <img src={postlyIcon} alt="" />
                <span>Postly</span>
            </div>
            <button
                type="button"
                className="notification-toast-content"
                onClick={() => Open(toast.id).catch(console.error)}
            >
                <span className="notification-toast-avatar" style={{ '--notification-avatar-color': getAvatarColor(sender) }} aria-hidden="true">
                    {avatar ? (
                        <img src={avatar} alt="" className={avatar === toast.avatar_placeholder ? 'notification-avatar-placeholder' : ''} />
                    ) : (
                        <span>{sender.trim().charAt(0).toUpperCase() || '?'}</span>
                    )}
                </span>
                <div className="notification-toast-text">
                    <span className="notification-toast-title">{toast.title}</span>
                    <span className="notification-toast-body">{toast.body}</span>
                </div>
            </button>
            <button
                type="button"
                className="notification-toast-close"
                aria-label="Закрыть уведомление"
                onClick={() => Dismiss(toast.id).catch(console.error)}
            />
        </div>
    );
}

export default function NotificationToasts() {
    const [snapshot, setSnapshot] = useState({ revision: -1, toasts: [] });
    useEffect(() => {
        const update = next => {
            setSnapshot(current => next && next.revision > current.revision ? next : current);
        };
        const unsubscribe = Events.On('notification_toasts', event => update(event.data));
        Visible().then(update).catch(console.error);
        return unsubscribe;
    }, []);

    return (
        <div className="notification-toasts" aria-live="polite" aria-relevant="additions">
            {(snapshot.toasts || []).map(toast => (
                <NotificationToast key={toast.id} toast={toast} />
            ))}
        </div>
    );
}

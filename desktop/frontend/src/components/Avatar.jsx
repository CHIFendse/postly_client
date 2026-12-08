import { useEffect, useState } from 'react';
import { 
    AVATAR_CHANGED_EVENT, 
    getAvatarUrl, 
    loadAvatarObjectUrl, 
    getCachedPlaceholder 
} from '../utils/avatarApi';
import './Avatar.css';

export default function Avatar({ 
    userId, 
    name, 
    size = 40, 
    className = '', 
    version = '', 
    color = '#4e5058', 
    placeholder = '', 
    onClick 
}) {
    const [src, setSrc] = useState(null);
    const [failed, setFailed] = useState(false);
    const [loaded, setLoaded] = useState(false);
    
    // Сразу синхронно подхватываем плейсхолдер:
    const initialPlaceholder = placeholder || (userId ? getCachedPlaceholder(userId) : '') || '';
    const [currentPlaceholder, setCurrentPlaceholder] = useState(initialPlaceholder);
    const [cacheVersion, setCacheVersion] = useState('');

    const letter = (name || '?').trim().charAt(0).toUpperCase() || '?';
    const url = getAvatarUrl(userId, version || cacheVersion);

    useEffect(() => {
        if (placeholder) {
            setCurrentPlaceholder(placeholder);
        } else if (userId) {
            const cached = getCachedPlaceholder(userId);
            if (cached) setCurrentPlaceholder(cached);
        }
    }, [placeholder, userId]);

    useEffect(() => {
        const refresh = event => {
            if (event.detail?.userId === userId) {
                setCacheVersion(event.detail.version);
                if (event.detail.placeholder) {
                    setCurrentPlaceholder(event.detail.placeholder);
                }
                setLoaded(false);
            }
        };
        window.addEventListener(AVATAR_CHANGED_EVENT, refresh);
        return () => window.removeEventListener(AVATAR_CHANGED_EVENT, refresh);
    }, [userId]);

    useEffect(() => {
        let active = true;
        setFailed(false);

        if (!url) {
            setSrc(null);
            return undefined;
        }

        loadAvatarObjectUrl(url)
            .then(next => {
                if (!active) return;
                if (next) {
                    setSrc(next);
                    setFailed(false);
                } else {
                    setFailed(true);
                }
            })
            .catch(() => {
                if (active) setFailed(true);
            });

        return () => { 
            active = false; 
        };
    }, [url]);

    const hasPlaceholder = Boolean(currentPlaceholder);
    const showLetter = !hasPlaceholder && (!src || failed);

    // Цветной фон даем ТОЛЬКО если рисуем букву!
    // Если есть плейсхолдер или фото — фон нейтральный, чтобы не было цветных вспышек
    const bgColor = showLetter ? color : 'var(--bg-secondary, #2b2d31)';

    return (
        <div
            className={`avatar-image ${className}`}
            style={{ 
                width: size, 
                height: size, 
                minWidth: size, 
                backgroundColor: bgColor, 
                cursor: onClick ? 'zoom-in' : undefined 
            }}
            onClick={onClick}
        >
            {/* 1. Размытый Data URL плейсхолдер (уходит в прозрачность только после onLoad оригинала) */}
            {hasPlaceholder && (
                <img 
                    src={currentPlaceholder} 
                    alt="" 
                    className="avatar-placeholder-blur"
                    style={{
                        opacity: loaded ? 0 : 1,
                        transition: 'opacity 0.25s ease-out'
                    }}
                    aria-hidden="true"
                />
            )}

            {/* 2. Полноценное изображение с плавным проявлением поверх */}
            {src && !failed && (
                <img 
                    src={src} 
                    alt={name || 'Аватар'} 
                    className={`avatar-full-img ${loaded ? 'avatar-loaded' : 'avatar-loading'}`}
                    onLoad={() => setLoaded(true)}
                    onError={() => setFailed(true)} 
                />
            )}

            {/* 3. Буква — рендерится исключительно при полном отсутствии графики */}
            {showLetter && <span className="avatar-letter">{letter}</span>}
        </div>
    );
}
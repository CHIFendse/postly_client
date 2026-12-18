import './voiceChat.css';
import { useState, useEffect, useRef, useCallback } from 'react';
import Menu from '../components/menu';
import MainHeader from '../components/mainHeader';
import ChatsMenu from '../components/chatsMenu';

import Chat from './chat';
import Settings from './Settings';
import { Events } from '@wailsio/runtime';
import { CallProvider } from '../call/CallProvider';
import { Connect, SetToken as SetChatToken } from '@bindings/client/pages/chatws';
import { getAvatarColor } from '../utils/avatarHelper';
import { clearMessagesCache } from '../components/messagesCache';
import { useInitData } from '../context/InitDataContext';
import useNotifications from '../hooks/useNotifications';
import { clearNotifications } from '../utils/notifier';

const setCookie = (name, value, days = 365) => {
  const expires = new Date(Date.now() + days * 864e5).toUTCString();
  document.cookie = `${name}=${encodeURIComponent(value)}; expires=${expires}; path=/; SameSite=Lax`;
};
const getCookie = (name) => {
  const m = document.cookie.match(new RegExp(`(^| )${name}=([^;]+)`));
  return m ? decodeURIComponent(m[2]) : null;
};
const deleteCookie = (name) => {
  document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 UTC; path=/;`;
};


// ── Строка поиска сообщений (между Header и Chat) ──
function ChatSearchBar({ value, onChange, onClose, matchCount, matchIdx, onNav }) {
  const inputRef = useRef(null);
  useEffect(() => { inputRef.current?.focus(); }, []);
  const getAvatarColor = (name) => {
        const colors = ['#5865f2', '#57f287', '#eb459e', '#ed4245', '#faa81a', '#9b59b6', '#1abc9c', '#e67e22', '#3498db', '#e74c3c'];
        const idx = (name || '').split('').reduce((a, c) => a + c.charCodeAt(0), 0) % colors.length;
        return colors[idx];
    };
  return (
    <div className="chat-search-bar">
      <button className="csb-btn" onClick={onClose} title="Закрыть">
        <svg viewBox="0 0 24 24" fill="none" width="14" height="14">
          <path d="M18 6 6 18M6 6l12 12" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round"/>
        </svg>
      </button>
      <input
        ref={inputRef}
        className="csb-input"
        placeholder="Поиск сообщений..."
        value={value}
        onChange={e => onChange(e.target.value)}
        onKeyDown={e => {
          if (e.key === 'Enter') onNav(e.shiftKey ? -1 : 1);
          if (e.key === 'Escape') onClose();
        }}
      />
      <span className="csb-count">
        {value ? (matchCount > 0 ? `${matchIdx + 1} / ${matchCount}` : '0') : ''}
      </span>
      <button className="csb-btn" onClick={() => onNav(-1)} disabled={!matchCount} title="Предыдущее">
        <svg viewBox="0 0 24 24" fill="none" width="14" height="14">
          <path d="M18 15l-6-6-6 6" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"/>
        </svg>
      </button>
      <button className="csb-btn" onClick={() => onNav(1)} disabled={!matchCount} title="Следующее">
        <svg viewBox="0 0 24 24" fill="none" width="14" height="14">
          <path d="M6 9l6 6 6-6" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"/>
        </svg>
      </button>
    </div>
  );
}

function VoiceChat({ token, handleLogout, currentVersion }) {
  const username = localStorage.getItem("username");
  const myId     = localStorage.getItem("id");

  const [view, setView] = useState(() => localStorage.getItem('lastView') || 'chats');
  const [activeChatId,   setActiveChatId]   = useState(
    getCookie('lastActiveChatId') || localStorage.getItem('lastActiveChatId')
  );
  const [activeChatName, setActiveChatName] = useState(
    getCookie('lastChatName') || localStorage.getItem('lastChatName')
  );
  const [activeChatUserId, setActiveChatUserId] = useState(
    localStorage.getItem('lastChatUserId') || ''
  );
  const [isMobileMenuOpen, setIsMobileMenuOpen] = useState(false);
  // Данные первого экрана приходят одним запросом /init_client (см. InitDataContext)
  const { friendRequests, reload, refreshFriendRequests } = useInitData();
  const friendRequestCount = friendRequests.length;

  // Search state
  const [searchOpen,  setSearchOpen]  = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [searchMatch, setSearchMatch] = useState({ count: 0, idx: 0 });

  const closeSearch = () => {
    setSearchOpen(false);
    setSearchQuery('');
    setSearchMatch({ count: 0, idx: 0 });
  };
  const handleSearchNav = dir => {
    setSearchMatch(m =>
      m.count > 0 ? { ...m, idx: (m.idx + dir + m.count) % m.count } : m
    );
  };

  // Reset search when chat changes
  useEffect(() => { closeSearch(); }, [activeChatId]);

  // Ref для activeChatId — актуален в event-handler'ах без пересоздания подписки
  const activeChatIdRef = useRef(activeChatId);
  useEffect(() => { activeChatIdRef.current = activeChatId; }, [activeChatId]);

  const triggerRefresh = reload;
  const toggleMobileMenu = () => setIsMobileMenuOpen(v => !v);
  const closeMobileMenu  = () => setIsMobileMenuOpen(false);

  // ─────────────────────────────────────────────────────────
  // 1. Инициализация WS — один раз на токен
  //    - SetChatToken → chatws.SetToken
  //    - Connect('')  → chatws.Connect (одно соединение, chat_id не в URL)
  // ─────────────────────────────────────────────────────────
  useEffect(() => {
    if (!token) return;
    let cancelled = false;

    (async () => {
      try {
        await SetChatToken(token);
        await Connect('');
      } catch (err) {
        if (!cancelled) console.error('WS init error:', err);
      }
    })();

    return () => { cancelled = true; };
  }, [token]);

  // ─────────────────────────────────────────────────────────
  // 2. Friend requests: запасной опрос каждые 30 сек (первичная загрузка — /init_client)
  // ─────────────────────────────────────────────────────────
  useEffect(() => {
    if (!token) return;
    const id = setInterval(refreshFriendRequests, 30_000);
    return () => clearInterval(id);
  }, [token, refreshFriendRequests]);

  // ─────────────────────────────────────────────────────────
  // 3. Единый слушатель server_message — обновление списка чатов и
  //    закрытие окна при DELETE_CHAT активного чата
  // ─────────────────────────────────────────────────────────
  useEffect(() => {
    const unsub = Events.On('server_message', (event) => {
      const msg = event.data;
      if (!msg) return;

      switch (msg.type) {
        case 'DELETE_CHAT': {
          if (String(msg.chat_id) === String(activeChatIdRef.current)) {
            setActiveChatId(null);
            setActiveChatName('');
            deleteCookie('lastActiveChatId');
            deleteCookie('lastChatName');
            localStorage.removeItem('lastActiveChatId');
            localStorage.removeItem('lastChatName');
          }
          // список чатов обновит ChatsMenu (общий reload по /init_client)
          break;
        }
        default:
          break;
      }
    });
    return () => unsub();
  }, [token]);

  // Дублирующий Events.On("friend_added") больше не нужен — покрыт polling'ом
  // и (опционально) FRIEND_REQUEST выше.

  // ─────────────────────────────────────────────────────────
  // 4. Выбор чата — текст идёт через одно WS, room_id — только для WebRTC
  // ─────────────────────────────────────────────────────────
  const handleChatSelection = async (chatId, name, userId = '') => {
    setActiveChatId(chatId);
    setCookie('lastActiveChatId', chatId);
    localStorage.setItem('lastActiveChatId', chatId);
    setActiveChatName(name);
    setCookie('lastChatName', name);
    localStorage.setItem('lastChatName', name);
    setActiveChatUserId(userId);
    localStorage.setItem('lastChatUserId', userId);
    setIsMobileMenuOpen(false);

    // Только если voice-комната реально привязана к чату:
    // try { await SetRoomID(chatId); } catch (err) { console.error(err); }
  };

  // Уведомления: счётчики непрочитанных, системные тосты, переход по клику на уведомление
  useNotifications({
    activeChatId: view === 'settings' ? null : activeChatId,
    onOpenChat: (id, name, userId, isGroup) => {
      setView(isGroup ? 'groups' : 'chats');
      handleChatSelection(id, name, userId);
    },
    onOpenFriends: () => setView('friends'),
  });

  const handleChatDeleted = useCallback((id) => {
    if (String(id) === String(activeChatIdRef.current)) {
      setActiveChatId(null);
      setActiveChatName('');
      setActiveChatUserId('');
      deleteCookie('lastActiveChatId');
      deleteCookie('lastChatName');
      localStorage.removeItem('lastActiveChatId');
      localStorage.removeItem('lastChatName');
      localStorage.removeItem('lastChatUserId');
    }
    triggerRefresh();
  }, [triggerRefresh]);

  // ─────────────────────────────────────────────────────────
  // 5. Logout — чистим кеши, обнуляем токен, сбрасываем cookies
  // ─────────────────────────────────────────────────────────
  const handleLogoutWithClear = async () => {
    deleteCookie('lastActiveChatId');
    deleteCookie('lastChatName');
    try { await SetChatToken(''); } catch (_) {}
    try { await clearNotifications(); } catch (_) {}
    clearMessagesCache();
    handleLogout();
  };

  return (
    <CallProvider myId={myId}>
    <div className="container">
      <MainHeader
        handleLogout={handleLogoutWithClear}
        username={username}
        setChat={setActiveChatId}
        setChatName={setActiveChatName}
        setView={setView}
      />

      <div className="app-body">
        <Menu
          setView={setView}
          isOpen={isMobileMenuOpen}
          onClose={closeMobileMenu}
          username={username}
          onLogout={handleLogoutWithClear}
          onSettingsClick={() => setView('settings')}
          currentView={view}
          friendRequestCount={friendRequestCount}
        />

        <div className="app-right">
          <ChatsMenu
            currentUserId={myId}
            onSelectChat={handleChatSelection}
            activeChatId={activeChatId}
            onChatCreated={triggerRefresh}
            view={view}
            isOpen={isMobileMenuOpen}
            onClose={closeMobileMenu}
            onChatDeleted={handleChatDeleted}
            onSetView={setView}
            getAvatarColor = {getAvatarColor}
          />

          {isMobileMenuOpen && (
            <div className="menu-overlay" onClick={closeMobileMenu} />
          )}

          <div className="main-content">

            {activeChatId && searchOpen && (
              <ChatSearchBar
                value={searchQuery}
                onChange={v => {
                  setSearchQuery(v);
                  setSearchMatch(m => ({ ...m, idx: 0 }));
                }}
                onClose={closeSearch}
                matchCount={searchMatch.count}
                matchIdx={searchMatch.idx}
                onNav={handleSearchNav}
              />
            )}

            {activeChatId ? (
              <Chat
                chatId={activeChatId}
                chatName={activeChatName}
                chatUserId={activeChatUserId}
                token={token}
                searchQuery={searchQuery}
                searchNavIdx={searchMatch.idx}
                onMatchesFound={count =>
                  setSearchMatch(m => ({ ...m, count }))
                }
                onMenuToggle={toggleMobileMenu}
                getAvatarColor = {getAvatarColor}
              />
            ) : (
              <div className="chat-placeholder">
                <div className="placeholder-content">
                  <svg className="placeholder-icon" viewBox="0 0 24 24" fill="none">
                    <path
                      d="M21 15C21 15.5304 20.7893 16.0391 20.4142 16.4142C20.0391 16.7893 19.5304 17 19 17H7L3 21V5C3 4.46957 3.21071 3.96086 3.58579 3.58579C3.96086 3.21071 4.46957 3 5 3H19C19.5304 3 20.0391 3.21071 20.4142 3.58579C20.7893 3.96086 21 4.46957 21 5V15Z"
                      stroke="currentColor"
                      strokeWidth="1.8"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    />
                  </svg>
                  <p>Выберите чат, чтобы начать общение</p>
                </div>
              </div>
            )}
          </div>

          {view === 'settings' && (
            <div className="settings-fullscreen">
              <Settings onBack={() => setView('chats')} currentVersion={currentVersion} />
            </div>
          )}
        </div>
      </div>
    </div>
    </CallProvider>
  );
}

export default VoiceChat;

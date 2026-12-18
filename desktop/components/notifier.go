package components

import (
	"slices"
	"sync"
	"time"

	"github.com/wailsapp/wails/v3/pkg/application"
)

const (
	visibleToastLimit = 3
	toastWindowWidth  = 354
	toastHeight       = 112
	toastGap          = 8
	toastPadding      = 10
)

type NotificationToast struct {
	ID                string `json:"id"`
	Title             string `json:"title"`
	Body              string `json:"body"`
	Kind              string `json:"kind"`
	ChatID            string `json:"chat_id"`
	SenderID          string `json:"sender_id"`
	SenderName        string `json:"sender_name"`
	AvatarPlaceholder string `json:"avatar_placeholder"`
	AvatarSource      string `json:"avatar_source"`
	Sound             bool   `json:"sound"`
}

type NotificationSnapshot struct {
	Revision uint64              `json:"revision"`
	Toasts   []NotificationToast `json:"toasts"`
}

type Notifier struct {
	app         *application.App
	mainWindow  *application.WebviewWindow
	window      *application.WebviewWindow
	mu          sync.Mutex
	queue       []NotificationToast
	revision    uint64
	lastSoundAt time.Time
}

func NewNotifier(app *application.App, mainWindow *application.WebviewWindow) *Notifier {
	window := app.Window.NewWithOptions(application.WebviewWindowOptions{
		Name:           "notifications",
		URL:            "/?notifications=1",
		Width:          toastWindowWidth,
		Height:         toastHeight + 2*toastPadding,
		Hidden:         true,
		Frameless:      true,
		AlwaysOnTop:    true,
		DisableResize:  true,
		BackgroundType: application.BackgroundTypeTransparent,
		Windows:        notificationWindowOptions(),
	})
	return &Notifier{app: app, mainWindow: mainWindow, window: window}
}

func (n *Notifier) Show(toast NotificationToast) {
	n.mu.Lock()
	defer n.mu.Unlock()
	if slices.ContainsFunc(n.queue, func(item NotificationToast) bool { return item.ID == toast.ID }) {
		return
	}
	n.queue = append(n.queue, toast)
	n.publishLocked()
	if toast.Sound && time.Since(n.lastSoundAt) >= 500*time.Millisecond {
		n.lastSoundAt = time.Now()
		go playNotificationSound()
	}
}

func (n *Notifier) Visible() NotificationSnapshot {
	n.mu.Lock()
	defer n.mu.Unlock()
	return n.snapshotLocked()
}

func (n *Notifier) Dismiss(id string) {
	n.mu.Lock()
	defer n.mu.Unlock()
	if _, ok := n.removeLocked(id); ok {
		n.publishLocked()
	}
}

func (n *Notifier) DismissChat(chatID string) {
	n.mu.Lock()
	defer n.mu.Unlock()
	if n.removeChatLocked(chatID) {
		n.publishLocked()
	}
}

func (n *Notifier) Open(id string) {
	n.mu.Lock()
	toast, ok := n.removeLocked(id)
	if ok {
		if toast.Kind == "message" {
			n.removeChatLocked(toast.ChatID)
		}
		n.publishLocked()
	}
	n.mu.Unlock()
	if !ok || toast.Kind == "test" {
		return
	}
	n.mainWindow.UnMinimise()
	n.mainWindow.Show()
	n.mainWindow.Focus()
	n.app.Event.Emit("notification_clicked", toast)
}

func (n *Notifier) Clear() {
	n.mu.Lock()
	defer n.mu.Unlock()
	n.queue = nil
	n.publishLocked()
}

func (n *Notifier) removeLocked(id string) (NotificationToast, bool) {
	for i, toast := range n.queue {
		if toast.ID == id {
			n.queue = slices.Delete(n.queue, i, i+1)
			return toast, true
		}
	}
	return NotificationToast{}, false
}

func (n *Notifier) removeChatLocked(chatID string) bool {
	if chatID == "" {
		return false
	}
	previous := len(n.queue)
	n.queue = slices.DeleteFunc(n.queue, func(toast NotificationToast) bool {
		return toast.Kind == "message" && toast.ChatID == chatID
	})
	return previous != len(n.queue)
}

func (n *Notifier) snapshotLocked() NotificationSnapshot {
	count := min(len(n.queue), visibleToastLimit)
	return NotificationSnapshot{Revision: n.revision, Toasts: slices.Clone(n.queue[:count])}
}

func (n *Notifier) publishLocked() {
	n.revision++
	snapshot := n.snapshotLocked()
	count := len(snapshot.Toasts)
	if count == 0 {
		n.window.Hide()
	} else {
		height := count*toastHeight + (count-1)*toastGap + 2*toastPadding
		if screen := n.app.Screen.GetPrimary(); screen != nil {
			area := screen.WorkArea
			n.window.SetBounds(application.Rect{
				X:      area.X + area.Width - toastWindowWidth - 8,
				Y:      area.Y + area.Height - height - 8,
				Width:  toastWindowWidth,
				Height: height,
			})
		}
		if !n.window.IsVisible() {
			n.window.Show()
		}
	}
	n.app.Event.Emit("notification_toasts", snapshot)
}

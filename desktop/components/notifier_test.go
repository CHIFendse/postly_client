package components

import (
	"reflect"
	"testing"
)

func TestNotificationQueuePromotesNextToast(t *testing.T) {
	n := Notifier{queue: []NotificationToast{
		{ID: "1"}, {ID: "2"}, {ID: "3"}, {ID: "4"}, {ID: "5"},
	}}
	visibleIDs := func() []string {
		var ids []string
		for _, toast := range n.snapshotLocked().Toasts {
			ids = append(ids, toast.ID)
		}
		return ids
	}
	if got := visibleIDs(); !reflect.DeepEqual(got, []string{"1", "2", "3"}) {
		t.Fatalf("initial toasts = %v", got)
	}
	n.removeLocked("2")
	if got := visibleIDs(); !reflect.DeepEqual(got, []string{"1", "3", "4"}) {
		t.Fatalf("toasts after dismiss = %v", got)
	}
	n.removeLocked("1")
	if got := visibleIDs(); !reflect.DeepEqual(got, []string{"3", "4", "5"}) {
		t.Fatalf("toasts after second dismiss = %v", got)
	}
}

func TestOpeningChatRemovesVisibleAndQueuedNotifications(t *testing.T) {
	n := Notifier{queue: []NotificationToast{
		{ID: "1", Kind: "message", ChatID: "a"},
		{ID: "2", Kind: "friend_request"},
		{ID: "3", Kind: "message", ChatID: "b"},
		{ID: "4", Kind: "message", ChatID: "a"},
		{ID: "5", Kind: "message", ChatID: "c"},
	}}
	if !n.removeChatLocked("a") {
		t.Fatal("expected notifications to be removed")
	}
	var ids []string
	for _, toast := range n.snapshotLocked().Toasts {
		ids = append(ids, toast.ID)
	}
	if !reflect.DeepEqual(ids, []string{"2", "3", "5"}) {
		t.Fatalf("remaining notifications = %v", ids)
	}
}

package pages

import (
	"encoding/json"
	"testing"
)

func TestMessageDTONotificationFields(t *testing.T) {
	var msg MessageDTO
	if err := json.Unmarshal([]byte(`{"type":"NEW_MESSAGE","id":"m1","chat_id":"c1","sender_id":"u1","username":"Alice","text":"Hello","message_type":"text"}`), &msg); err != nil {
		t.Fatal(err)
	}
	if msg.ID != "m1" || msg.ChatID != "c1" || msg.SenderID != "u1" || msg.SenderName != "Alice" || msg.Text != "Hello" || msg.MessageType != "text" {
		t.Fatalf("unexpected message: %+v", msg)
	}
	if err := json.Unmarshal([]byte(`{"type":"FRIEND_REQUEST","request_id":"r1","sender_id":"u1"}`), &msg); err != nil {
		t.Fatal(err)
	}
	if msg.RequestID != "r1" || msg.SenderID != "u1" {
		t.Fatalf("unexpected friend request: %+v", msg)
	}
	if err := json.Unmarshal([]byte(`{"type":"FRIEND_ACCEPTED","friend_id":"u1","actor_id":"u2"}`), &msg); err != nil {
		t.Fatal(err)
	}
	if msg.FriendID != "u1" || msg.ActorID != "u2" {
		t.Fatalf("unexpected accepted request: %+v", msg)
	}
}

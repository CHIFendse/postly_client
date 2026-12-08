package pages

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"strconv"
	"strings"
	"sync"
)

var apiClient = &http.Client{}

// FlexInt64 принимает и число, и строку ("12345", ""): сервер хранит file_size строкой
type FlexInt64 int64

func (f *FlexInt64) UnmarshalJSON(b []byte) error {
	s := strings.Trim(string(b), `"`)
	if s == "" || s == "null" {
		*f = 0
		return nil
	}
	n, err := strconv.ParseInt(s, 10, 64)
	if err != nil {
		return err
	}
	*f = FlexInt64(n)
	return nil
}

type MessageInfo struct {
	Id        string    `json:"id"`
	Text      string    `json:"text"`
	ChatId    string    `json:"chat_id"`
	SenderId  string    `json:"sender_id"`
	CreatedAt int64     `json:"created_at"` // Unix milliseconds
	Username  string    `json:"username"`
	Type      string    `json:"type"`
	FileName  string    `json:"file_name"`
	FileSize  FlexInt64 `json:"file_size"`
	FileUrl   string    `json:"file_url"`
}

type Chat struct {
	url      string
	stopChan chan struct{}
	mu       sync.Mutex
	running  bool
}

func GetChat() *Chat {
	return &Chat{
		url:      "https://api.postly-mes.ru:8081",
		// url:      "http://localhost:18081",
		stopChan: make(chan struct{}),
	}
}

func (s *Chat) ServiceName() string { return "Chat" }
func (c *Chat) SetContext(_ any)    {}

func (c *Chat) GetMessages(chatId string, token string) ([]MessageInfo, error) {
	jsonData, _ := json.Marshal(map[string]string{"chat_id": chatId})
	req, err := http.NewRequest("POST", c.url+"/getMessages", bytes.NewBuffer(jsonData))
	if err != nil {
		return nil, fmt.Errorf("ошибка создания запроса: %w", err)
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+token)
	fmt.Printf("now you're here, chat_ID: %s\n", chatId)
	resp, err := apiClient.Do(req)
	if err != nil {
		return nil, fmt.Errorf("сервер недоступен: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		bodyBytes, _ := io.ReadAll(resp.Body)
		return nil, fmt.Errorf("сервер вернул ошибку: %d, %s", resp.StatusCode, string(bodyBytes))
	}

	var messages []MessageInfo
	if err := json.NewDecoder(resp.Body).Decode(&messages); err != nil {
		return nil, fmt.Errorf("ошибка парсинга сообщений: %w", err)
	}
	return messages, nil
}

func (c *Chat) GetUserChats(userId string, token string) ([]map[string]interface{}, error) {
	jsonData, _ := json.Marshal(map[string]string{"id": userId})
	req, err := http.NewRequest("POST", c.url+"/getChats", bytes.NewBuffer(jsonData))
	if err != nil {
		return nil, err
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+token)

	resp, err := apiClient.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		bodyBytes, _ := io.ReadAll(resp.Body)
		return nil, fmt.Errorf("сервер вернул ошибку: %d, %s", resp.StatusCode, string(bodyBytes))
	}

	var chats []map[string]interface{}
	if err := json.NewDecoder(resp.Body).Decode(&chats); err != nil {
		return nil, err
	}
	return chats, nil
}

func (c *Chat) DeleteMessage(messageId, token string) (string, error) {
	url := c.url + "/deleteMessage"

	data := map[string]string{"message_id": messageId}
	jsonData, err := json.Marshal(data)
	if err != nil {
		return "", fmt.Errorf("ошибка создания JSON: %w", err)
	}

	req, err := http.NewRequest("POST", url, bytes.NewBuffer(jsonData))
	if err != nil {
		return "", fmt.Errorf("ошибка создания запроса: %w", err)
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+token)

	resp, err := apiClient.Do(req)
	if err != nil {
		return "", fmt.Errorf("сервер недоступен: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK && resp.StatusCode != http.StatusNoContent {
		bodyBytes, _ := io.ReadAll(resp.Body)
		return "", fmt.Errorf("сервер вернул %d: %s", resp.StatusCode, string(bodyBytes))
	}

	if resp.StatusCode == http.StatusNoContent || resp.ContentLength == 0 {
		return messageId, nil
	}

	bodyBytes, err := io.ReadAll(resp.Body)
	if err != nil || len(bytes.TrimSpace(bodyBytes)) == 0 {
		return messageId, nil
	}

	var result map[string]string
	_ = json.Unmarshal(bodyBytes, &result)

	if chatID, ok := result["chat_id"]; ok && chatID != "" {
		return chatID, nil
	}

	return messageId, nil
}

type MoreMessagesReq struct {
	ChatId               string `json:"chat_id"`
	LastMessageId        string `json:"last_message_id"`
	LastMessageCreatedAt int64  `json:"last_message_created_at"`
}

func (c *Chat) GetMoreMessages(ctx context.Context, chatId, token, lastMessageId string, lastMessageCreatedAt int64) ([]MessageInfo, error) {
	jsonData, err := json.Marshal(MoreMessagesReq{
		ChatId:               chatId,
		LastMessageId:        lastMessageId,
		LastMessageCreatedAt: lastMessageCreatedAt,
	})

	if err != nil {
		return nil, fmt.Errorf("ошибка сериализации запроса: %w", err)
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, c.url+"/getMoreMessages", bytes.NewReader(jsonData))
	if err != nil {
		return nil, fmt.Errorf("ошибка создания запроса: %w", err)
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+token)

	resp, err := apiClient.Do(req)
	if err != nil {
		return nil, fmt.Errorf("сервер недоступен: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		errBody, _ := io.ReadAll(io.LimitReader(resp.Body, 2048))
		return nil, fmt.Errorf("сервер вернул статус %d: %s", resp.StatusCode, string(errBody))
	}

	var messages []MessageInfo
	if err := json.NewDecoder(resp.Body).Decode(&messages); err != nil {
		return nil, fmt.Errorf("ошибка парсинга сообщений: %w", err)
	}
	return messages, nil
}

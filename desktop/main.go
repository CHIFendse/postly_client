package main

import (
	"crypto/sha256"
	"embed"
	"fmt"
	"log"
	"os"
	"path/filepath"
	"time"

	"client/components"
	"client/media"
	"client/nativecall"
	"client/pages"

	"github.com/wailsapp/wails/v3/pkg/application"
	"github.com/wailsapp/wails/v3/pkg/events"
)

//go:embed all:frontend/dist
var assets embed.FS

//go:embed build/appicon.png
var trayIcon []byte

func setupFileLog(appName string) *os.File {
	logDir, err := os.UserConfigDir()
	if err != nil {
		logDir = os.TempDir()
	}
	logDir = filepath.Join(logDir, appName)
	_ = os.MkdirAll(logDir, 0755)
	logPath := filepath.Join(logDir, "postly.log")
	f, err := os.OpenFile(logPath, os.O_CREATE|os.O_APPEND|os.O_WRONLY, 0644)
	if err != nil {
		return nil
	}
	log.SetOutput(f)
	log.SetFlags(log.Ldate | log.Ltime | log.Lshortfile)
	log.Printf("=== Postly starting %s ===", time.Now().Format(time.RFC3339))
	fmt.Fprintf(f, "Log file: %s\n", logPath)
	return f
}

func main() {
	appName := "Postly"
	logName := "Postly"
	instanceID := "ru.postly-mes.desktop"
	var webviewDataPath string
	if profile := os.Getenv("POSTLY_TEST_PROFILE"); profile != "" {
		hash := sha256.Sum256([]byte(profile))
		suffix := fmt.Sprintf("%x", hash[:8])
		appName += " " + profile
		logName = filepath.Join("Postly", "test-logs", suffix)
		instanceID += "." + suffix
		configDir, err := os.UserConfigDir()
		if err != nil {
			configDir = os.TempDir()
		}
		webviewDataPath = filepath.Join(configDir, "Postly", "test-profiles", suffix)
	}
	logFile := setupFileLog(logName)
	if logFile != nil {
		defer logFile.Close()
	}

	log.Println("Creating application...")
	var mainWindow *application.WebviewWindow
	app := application.New(application.Options{
		Name: appName,
		Windows: application.WindowsOptions{
			WebviewUserDataPath: webviewDataPath,
		},
		Assets: application.AssetOptions{
			Handler: application.AssetFileServerFS(assets),
		},
		SingleInstance: &application.SingleInstanceOptions{
			UniqueID: instanceID,
			OnSecondInstanceLaunch: func(application.SecondInstanceData) {
				if mainWindow == nil {
					return
				}
				mainWindow.UnMinimise()
				mainWindow.Show()
				mainWindow.Focus()
			},
		},
	})

	log.Println("Registering services...")
	chatWSService := &pages.ChatWS{}
	chatService := pages.GetChat()
	chatsComponent := components.NewChats()
	authService := pages.NewAuthService()
	getVersion := &components.CurrentVersion{}
	fileSaver := components.NewFileSaver(app)
	microphone := media.NewMicrophoneService()
	nativeCall := nativecall.New(chatWSService)

	app.RegisterService(application.NewService(microphone))
	app.RegisterService(application.NewService(nativeCall))
	app.RegisterService(application.NewService(chatWSService))
	app.RegisterService(application.NewService(chatService))
	app.RegisterService(application.NewService(chatsComponent))
	app.RegisterService(application.NewService(authService))
	app.RegisterService(application.NewService(getVersion))
	app.RegisterService(application.NewService(fileSaver))

	log.Println("Creating window...")
	mainWindow = app.Window.NewWithOptions(application.WebviewWindowOptions{
		Title:              appName,
		Width:              1024,
		Height:             768,
		URL:                "/",
		MinWidth:           380,
		MinHeight:          540,
		Zoom:               1.0,
		ZoomControlEnabled: false,
		Windows: application.WindowsWindow{
			Permissions: map[application.CoreWebView2PermissionKind]application.CoreWebView2PermissionState{
				application.CoreWebView2PermissionKindMicrophone: application.CoreWebView2PermissionStateAllow,
			},
		},
	})
	mainWindow.OnWindowEvent(events.Common.WindowRuntimeReady, func(*application.WindowEvent) {
		media.EnableWebviewMedia(mainWindow)
	})

	notifier := components.NewNotifier(app, mainWindow)
	app.RegisterService(application.NewService(notifier))

	restore := func() {
		mainWindow.UnMinimise()
		mainWindow.Show()
		mainWindow.Focus()
	}
	tray := app.SystemTray.New()
	tray.SetIcon(trayIcon)
	tray.SetTooltip(appName)
	menu := app.NewMenu()
	menu.Add("Открыть Postly").OnClick(func(*application.Context) { restore() })
	menu.Add("Выход").OnClick(func(*application.Context) { app.Quit() })
	tray.SetMenu(menu)
	tray.OnClick(restore)
	mainWindow.RegisterHook(events.Common.WindowClosing, func(event *application.WindowEvent) {
		event.Cancel()
		mainWindow.Hide()
	})

	log.Println("Running app...")
	err := app.Run()
	if err != nil {
		log.Printf("ERROR app.Run(): %v", err)
	}
	log.Println("App exited.")
}

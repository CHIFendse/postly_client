//go:build windows

package components

import (
	"log"
	"runtime"
	"unsafe"

	"github.com/wailsapp/wails/v3/pkg/application"
	"github.com/wailsapp/wails/v3/pkg/w32"
	"golang.org/x/sys/windows"
)

func notificationWindowOptions() application.WindowsWindow {
	return application.WindowsWindow{
		HiddenOnTaskbar:                   true,
		DisableFramelessWindowDecorations: true,
		// Keep the transparent overlay clickable without stealing focus.
		ExStyle: w32.WS_EX_LAYERED | w32.WS_EX_NOACTIVATE | w32.WS_EX_TOOLWINDOW | w32.WS_EX_TOPMOST | w32.WS_EX_CONTROLPARENT,
	}
}

var playSound = windows.NewLazySystemDLL("winmm.dll").NewProc("PlaySoundW")

func playNotificationSound() {
	wav := notificationWAV()
	const sndMemory = 0x0004
	const sndNoDefault = 0x0002
	result, _, err := playSound.Call(uintptr(unsafe.Pointer(&wav[0])), 0, sndMemory|sndNoDefault)
	runtime.KeepAlive(wav)
	if result == 0 {
		log.Printf("notification audio playback failed: %v", err)
	}
}

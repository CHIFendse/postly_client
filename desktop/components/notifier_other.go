//go:build !windows

package components

import "github.com/wailsapp/wails/v3/pkg/application"

func notificationWindowOptions() application.WindowsWindow {
	return application.WindowsWindow{}
}

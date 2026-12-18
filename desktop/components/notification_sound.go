//go:build !windows

package components

import (
	"log"
	"sync/atomic"
	"time"

	"github.com/gen2brain/malgo"
)

var notificationSoundPlaying atomic.Bool

func playNotificationSound() {
	if !notificationSoundPlaying.CompareAndSwap(false, true) {
		return
	}
	defer notificationSoundPlaying.Store(false)

	pcm := notificationPCM()

	ctx, err := malgo.InitContext(nil, malgo.ContextConfig{}, nil)
	if err != nil {
		log.Printf("notification audio: %v", err)
		return
	}
	defer ctx.Free()
	defer ctx.Uninit()

	config := malgo.DefaultDeviceConfig(malgo.Playback)
	config.SampleRate = notificationSampleRate
	config.Playback.Format = malgo.FormatS16
	config.Playback.Channels = 1
	config.PeriodSizeInFrames = 480
	offset := 0
	device, err := malgo.InitDevice(ctx.Context, config, malgo.DeviceCallbacks{Data: func(output, _ []byte, _ uint32) {
		clear(output)
		offset += copy(output, pcm[offset:])
	}})
	if err != nil {
		log.Printf("notification audio: %v", err)
		return
	}
	defer device.Uninit()
	if err := device.Start(); err != nil {
		log.Printf("notification audio: %v", err)
		return
	}
	time.Sleep(400 * time.Millisecond)
}

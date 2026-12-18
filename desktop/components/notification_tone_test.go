package components

import (
	"encoding/binary"
	"testing"
)

func TestNotificationWAV(t *testing.T) {
	wav := notificationWAV()
	if string(wav[:4]) != "RIFF" || string(wav[8:12]) != "WAVE" || string(wav[36:40]) != "data" {
		t.Fatal("invalid WAV header")
	}
	if int(binary.LittleEndian.Uint32(wav[40:44])) != len(wav)-44 {
		t.Fatal("invalid WAV data length")
	}
	peak := 0
	for i := 44; i < len(wav); i += 2 {
		sample := int(int16(binary.LittleEndian.Uint16(wav[i:])))
		if sample < 0 {
			sample = -sample
		}
		peak = max(peak, sample)
	}
	if peak < 4000 || peak >= 32767 {
		t.Fatalf("unexpected peak amplitude: %d", peak)
	}
}

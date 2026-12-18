package components

import (
	"encoding/binary"
	"math"
)

const notificationSampleRate = 48000

func notificationPCM() []byte {
	const duration = 0.26
	pcm := make([]byte, int(notificationSampleRate*duration)*2)
	for i := 0; i < len(pcm)/2; i++ {
		t := float64(i) / notificationSampleRate
		var sample float64
		for j, frequency := range []float64{740, 988} {
			elapsed := t - float64(j)*0.07
			if elapsed >= 0 && elapsed < 0.19 {
				envelope := math.Min(elapsed/0.008, 1) * math.Pow(1-elapsed/0.19, 2)
				sample += math.Sin(2*math.Pi*frequency*elapsed) * envelope * 0.24
			}
		}
		binary.LittleEndian.PutUint16(pcm[i*2:], uint16(int16(sample*32767)))
	}
	return pcm
}

func notificationWAV() []byte {
	pcm := notificationPCM()
	wav := make([]byte, 44+len(pcm))
	copy(wav, "RIFF")
	binary.LittleEndian.PutUint32(wav[4:], uint32(len(wav)-8))
	copy(wav[8:], "WAVEfmt ")
	binary.LittleEndian.PutUint32(wav[16:], 16)
	binary.LittleEndian.PutUint16(wav[20:], 1) // PCM
	binary.LittleEndian.PutUint16(wav[22:], 1) // mono
	binary.LittleEndian.PutUint32(wav[24:], notificationSampleRate)
	binary.LittleEndian.PutUint32(wav[28:], notificationSampleRate*2)
	binary.LittleEndian.PutUint16(wav[32:], 2)
	binary.LittleEndian.PutUint16(wav[34:], 16)
	copy(wav[36:], "data")
	binary.LittleEndian.PutUint32(wav[40:], uint32(len(pcm)))
	copy(wav[44:], pcm)
	return wav
}

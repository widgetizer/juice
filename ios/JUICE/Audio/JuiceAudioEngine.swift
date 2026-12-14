import Foundation
import AVFoundation

/// Synthesizes soft, delicate bubble sounds procedurally in memory.
/// Uses AVAudioSession.Category.ambient so hardware mute/silent switch is always respected.
final class JuiceAudioEngine {
    private let engine = AVAudioEngine()
    private let player = AVAudioPlayerNode()
    private let format: AVAudioFormat
    private var isSetUp = false

    init() {
        self.format = AVAudioFormat(standardFormatWithSampleRate: 44100, channels: 1)!
    }

    func playConnectEruption(enabled: Bool) {
        guard enabled else { return }
        ensureStarted()
        // Play a soft ascending cluster of 3 tiny bubbles
        playToneSweep(startFreq: 320, endFreq: 680, duration: 0.14, gain: 0.11, delay: 0.0)
        playToneSweep(startFreq: 420, endFreq: 860, duration: 0.12, gain: 0.09, delay: 0.06)
        playToneSweep(startFreq: 510, endFreq: 1020, duration: 0.11, gain: 0.07, delay: 0.13)
    }

    func playDisconnectBloop(enabled: Bool) {
        guard enabled else { return }
        ensureStarted()
        // Gentle descending bloop
        playToneSweep(startFreq: 520, endFreq: 210, duration: 0.18, gain: 0.11, delay: 0.0)
    }

    func playDelicateBubble(enabled: Bool) {
        guard enabled else { return }
        ensureStarted()
        let base = Double.random(in: 420...680)
        playToneSweep(startFreq: base, endFreq: base * 1.45, duration: 0.065, gain: 0.045, delay: 0.0)
    }

    private func ensureStarted() {
        if !isSetUp {
            do {
                let session = AVAudioSession.sharedInstance()
                try session.setCategory(.ambient, mode: .default, options: [.mixWithOthers])
                try session.setActive(true)
            } catch {
                return
            }
            engine.attach(player)
            engine.connect(player, to: engine.mainMixerNode, format: format)
            isSetUp = true
        }
        if !engine.isRunning {
            try? engine.start()
        }
        if !player.isPlaying {
            player.play()
        }
    }

    private func playToneSweep(startFreq: Double, endFreq: Double, duration: Double, gain: Float, delay: Double) {
        let sampleRate = format.sampleRate
        let frameCount = AVAudioFrameCount(sampleRate * duration)
        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: frameCount) else { return }
        buffer.frameLength = frameCount
        guard let channel = buffer.floatChannelData?[0] else { return }

        var phase = 0.0
        for i in 0..<Int(frameCount) {
            let t = Double(i) / Double(frameCount)
            let freq = startFreq + (endFreq - startFreq) * (t * t)
            phase += 2.0 * Double.pi * freq / sampleRate
            // Smooth Hann-like envelope
            let env = Float(sin(Double.pi * t)) * Float(1.0 - 0.35 * t)
            channel[i] = Float(sin(phase)) * env * gain
        }

        if delay <= 0 {
            player.scheduleBuffer(buffer, completionHandler: nil)
        } else {
            DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak self] in
                self?.player.scheduleBuffer(buffer, completionHandler: nil)
            }
        }
    }
}

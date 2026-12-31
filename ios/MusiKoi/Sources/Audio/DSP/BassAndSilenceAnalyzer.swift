import AVFoundation
import Foundation
import os

/// Zero-allocation real-time analyzer processing `AVAudioPCMBuffer` frames for:
/// 1) Sub-bass / kick envelope (< 135 Hz Butterworth 2nd-order LPF) published to `BassEnergyBus`
/// 2) Full-band RMS in dBFS for Automix trailing silence detection (< -45 dBFS)
final class BassAndSilenceAnalyzer {
    static let silenceThresholdDbfs: Float = -45.0

    private static let bassCutoffHz: Double = 135.0
    private static let butterworthQ: Double = 0.70710677
    private static let minAdaptivePeak: Float = 0.055
    private static let peakAttack: Float = 0.28
    private static let peakDecay: Float = 0.994
    private static let shortAvgAlpha: Float = 0.16
    private static let minPublishIntervalNanos: UInt64 = 8_000_000

    private let bassEnergyBus: BassEnergyBus
    private let stateLock: UnsafeMutablePointer<os_unfair_lock>

    private var _isActiveDeck: Bool = true
    private var _latestRmsDbfs: Float = -96.0

    // Biquad coefficients
    private var lastSampleRate: Double = 0
    private var b0: Float = 0
    private var b1: Float = 0
    private var b2: Float = 0
    private var a1: Float = 0
    private var a2: Float = 0

    // Left / Right filter state
    private var lx1: Float = 0, lx2: Float = 0, ly1: Float = 0, ly2: Float = 0
    private var rx1: Float = 0, rx2: Float = 0, ry1: Float = 0, ry2: Float = 0

    // Adaptive envelope
    private var adaptivePeak: Float = BassAndSilenceAnalyzer.minAdaptivePeak
    private var shortAverage: Float = 0
    private var lastPublishNanos: UInt64 = 0

    init(bassEnergyBus: BassEnergyBus, isActiveDeck: Bool) {
        self.bassEnergyBus = bassEnergyBus
        self._isActiveDeck = isActiveDeck
        self.stateLock = UnsafeMutablePointer<os_unfair_lock>.allocate(capacity: 1)
        self.stateLock.initialize(to: os_unfair_lock())
    }

    deinit {
        stateLock.deinitialize(count: 1)
        stateLock.deallocate()
    }

    var isActiveDeck: Bool {
        get {
            os_unfair_lock_lock(stateLock)
            let value = _isActiveDeck
            os_unfair_lock_unlock(stateLock)
            return value
        }
        set {
            os_unfair_lock_lock(stateLock)
            _isActiveDeck = newValue
            os_unfair_lock_unlock(stateLock)
        }
    }

    var latestRmsDbfs: Float {
        os_unfair_lock_lock(stateLock)
        let value = _latestRmsDbfs
        os_unfair_lock_unlock(stateLock)
        return value
    }

    func reset() {
        os_unfair_lock_lock(stateLock)
        _latestRmsDbfs = -96.0
        os_unfair_lock_unlock(stateLock)
        lx1 = 0; lx2 = 0; ly1 = 0; ly2 = 0
        rx1 = 0; rx2 = 0; ry1 = 0; ry2 = 0
        adaptivePeak = Self.minAdaptivePeak
        shortAverage = 0
        lastPublishNanos = 0
    }

    func process(buffer: AVAudioPCMBuffer) {
        let frameCount = Int(buffer.frameLength)
        guard frameCount > 0 else { return }
        guard let floatData = buffer.floatChannelData else { return }

        let channelCount = Int(buffer.format.channelCount)
        guard channelCount >= 1 else { return }

        let sampleRate = buffer.format.sampleRate
        if sampleRate > 0 && abs(sampleRate - lastSampleRate) > 1.0 {
            lastSampleRate = sampleRate
            computeButterworthLowPass(sampleRate: sampleRate, cutoffHz: Self.bassCutoffHz, q: Self.butterworthQ)
            lx1 = 0; lx2 = 0; ly1 = 0; ly2 = 0
            rx1 = 0; rx2 = 0; ry1 = 0; ry2 = 0
        }

        let leftPtr = floatData[0]
        let rightPtr = channelCount >= 2 ? floatData[1] : floatData[0]
        let stride = buffer.stride

        var sumLeftSq: Double = 0
        var sumRightSq: Double = 0
        var sumFullBandSq: Double = 0

        for i in 0..<frameCount {
            let idx = i * stride
            let left = leftPtr[idx]
            let right = rightPtr[idx]

            sumFullBandSq += Double(left * left + right * right) * 0.5

            let lpL = b0 * left + b1 * lx1 + b2 * lx2 - a1 * ly1 - a2 * ly2
            lx2 = lx1; lx1 = left; ly2 = ly1; ly1 = lpL

            let lpR = b0 * right + b1 * rx1 + b2 * rx2 - a1 * ry1 - a2 * ry2
            rx2 = rx1; rx1 = right; ry2 = ry1; ry1 = lpR

            sumLeftSq += Double(lpL * lpL)
            sumRightSq += Double(lpR * lpR)
        }

        let fullRms = sqrt(sumFullBandSq / Double(frameCount))
        let dbfs: Float = fullRms > 1e-6 ? Float(20.0 * log10(fullRms)) : -96.0

        os_unfair_lock_lock(stateLock)
        _latestRmsDbfs = dbfs
        let active = _isActiveDeck
        os_unfair_lock_unlock(stateLock)

        guard active else { return }

        let rmsLeft = Float(sqrt(sumLeftSq / Double(frameCount)))
        let rmsRight = Float(sqrt(sumRightSq / Double(frameCount)))
        let bassRms = 0.5 * (rmsLeft + rmsRight)

        if bassRms > adaptivePeak {
            adaptivePeak += Self.peakAttack * (bassRms - adaptivePeak)
        } else {
            adaptivePeak = max(Self.minAdaptivePeak, adaptivePeak * Self.peakDecay)
        }

        let normalized = min(1, max(0, bassRms / adaptivePeak))
        let curvedEnergy = powf(normalized, 1.4)

        let delta = normalized - shortAverage
        shortAverage += Self.shortAvgAlpha * delta
        let punch = min(1, max(0, delta * 3.0))

        let lrSum = rmsLeft + rmsRight
        let stereoTilt: Float = lrSum > 1e-5 ? min(1, max(-1, (rmsRight - rmsLeft) / lrSum)) : 0

        let now = BassEnergyBus.monotonicNanos()
        if now &- lastPublishNanos >= Self.minPublishIntervalNanos || punch > 0.35 {
            lastPublishNanos = now
            bassEnergyBus.publish(energy: curvedEnergy, punch: punch, stereoTilt: stereoTilt, nowNanos: now)
        }
    }

    private func computeButterworthLowPass(sampleRate: Double, cutoffHz: Double, q: Double) {
        let omega = 2.0 * Double.pi * (cutoffHz / sampleRate)
        let cosOmega = cos(omega)
        let alpha = sin(omega) / (2.0 * q)
        let a0 = 1.0 + alpha

        b0 = Float(((1.0 - cosOmega) * 0.5) / a0)
        b1 = Float((1.0 - cosOmega) / a0)
        b2 = b0
        a1 = Float((-2.0 * cosOmega) / a0)
        a2 = Float((1.0 - alpha) / a0)
    }
}

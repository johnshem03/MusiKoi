import Darwin
import Foundation
import os

struct BassFrame: Equatable {
    let energy: Float
    let punch: Float
    let stereoTilt: Float

    init(energy: Float = 0, punch: Float = 0, stereoTilt: Float = 0) {
        self.energy = energy
        self.punch = punch
        self.stereoTilt = stereoTilt
    }

    static let zero = BassFrame()
}

/// Thread-safe audio-to-UI bridge with a 32-slot timestamped delay ring compensating
/// for audio output buffering (~115 ms) so visual edge pulses align with audible kicks.
final class BassEnergyBus {
    private struct TimestampedSample {
        var readyAtNanos: UInt64 = 0
        var frame: BassFrame = .zero
    }

    private static let ringSize = 32
    private static let ringMask = ringSize - 1
    private static let syncDelayNanos: UInt64 = 115_000_000
    private static let fadeStartNanos: UInt64 = 160_000_000
    private static let staleTimeoutNanos: UInt64 = 350_000_000

    private let lockPtr: UnsafeMutablePointer<os_unfair_lock>
    private var ring: [TimestampedSample]
    private var writeCursor: Int = 0
    private var latestPublishedNanos: UInt64 = 0

    init() {
        lockPtr = UnsafeMutablePointer<os_unfair_lock>.allocate(capacity: 1)
        lockPtr.initialize(to: os_unfair_lock())
        ring = Array(repeating: TimestampedSample(), count: Self.ringSize)
    }

    deinit {
        lockPtr.deinitialize(count: 1)
        lockPtr.deallocate()
    }

    static func monotonicNanos() -> UInt64 {
        DispatchTime.now().uptimeNanoseconds
    }

    func publish(energy: Float, punch: Float, stereoTilt: Float, nowNanos: UInt64 = BassEnergyBus.monotonicNanos()) {
        let clampedEnergy = min(1, max(0, energy))
        let clampedPunch = min(1, max(0, punch))
        let clampedTilt = min(1, max(-1, stereoTilt))

        os_unfair_lock_lock(lockPtr)
        let idx = writeCursor & Self.ringMask
        writeCursor = idx + 1
        ring[idx] = TimestampedSample(
            readyAtNanos: nowNanos &+ Self.syncDelayNanos,
            frame: BassFrame(energy: clampedEnergy, punch: clampedPunch, stereoTilt: clampedTilt)
        )
        latestPublishedNanos = nowNanos
        os_unfair_lock_unlock(lockPtr)
    }

    func sampleCurrent(nowNanos: UInt64 = BassEnergyBus.monotonicNanos()) -> BassFrame {
        os_unfair_lock_lock(lockPtr)
        let lastWrite = latestPublishedNanos
        if lastWrite == 0 || nowNanos < lastWrite {
            let early = (lastWrite == 0) ? BassFrame.zero : bestSampleLocked(nowNanos: nowNanos)
            os_unfair_lock_unlock(lockPtr)
            return early
        }

        let staleAge = nowNanos - lastWrite
        if staleAge > Self.staleTimeoutNanos {
            os_unfair_lock_unlock(lockPtr)
            return .zero
        }

        let selected = bestSampleLocked(nowNanos: nowNanos)
        os_unfair_lock_unlock(lockPtr)

        if staleAge > Self.fadeStartNanos {
            let fadeProgress = Float(staleAge - Self.fadeStartNanos) / Float(Self.staleTimeoutNanos - Self.fadeStartNanos)
            let scale = min(1, max(0, 1 - fadeProgress))
            return BassFrame(
                energy: selected.energy * scale,
                punch: selected.punch * scale,
                stereoTilt: selected.stereoTilt * scale
            )
        }
        return selected
    }

    func reset() {
        os_unfair_lock_lock(lockPtr)
        latestPublishedNanos = 0
        writeCursor = 0
        for i in 0..<Self.ringSize {
            ring[i] = TimestampedSample()
        }
        os_unfair_lock_unlock(lockPtr)
    }

    private func bestSampleLocked(nowNanos: UInt64) -> BassFrame {
        var bestReady: UInt64 = 0
        var bestFrame: BassFrame?
        var earliestReady: UInt64 = UInt64.max
        var earliestFrame: BassFrame?

        for i in 0..<Self.ringSize {
            let sample = ring[i]
            if sample.readyAtNanos == 0 { continue }

            if sample.readyAtNanos <= nowNanos && sample.readyAtNanos >= bestReady {
                bestReady = sample.readyAtNanos
                bestFrame = sample.frame
            }
            if sample.readyAtNanos < earliestReady {
                earliestReady = sample.readyAtNanos
                earliestFrame = sample.frame
            }
        }
        return bestFrame ?? earliestFrame ?? .zero
    }
}

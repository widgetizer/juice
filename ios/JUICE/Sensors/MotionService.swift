import Foundation
import CoreMotion
import simd

/// Reads real device gravity and user acceleration via CoreMotion.
/// Falls back gracefully to upright gravity (0, -1, 0) on simulators or unavailable hardware.
final class MotionService: ObservableObject {
    private let motionManager = CMMotionManager()
    private(set) var gravity = SIMD3<Float>(0, -1, 0)
    private(set) var userAcceleration = SIMD3<Float>(0, 0, 0)
    private var isRunning = false

    func start() {
        guard !isRunning, motionManager.isDeviceMotionAvailable else { return }
        isRunning = true
        motionManager.deviceMotionUpdateInterval = 1.0 / 60.0
        motionManager.startDeviceMotionUpdates(using: .xArbitraryZVertical, to: .main) { [weak self] motion, _ in
            guard let self, let motion else { return }
            self.gravity = SIMD3<Float>(
                Float(motion.gravity.x),
                Float(motion.gravity.y),
                Float(motion.gravity.z)
            )
            self.userAcceleration = SIMD3<Float>(
                Float(motion.userAcceleration.x),
                Float(motion.userAcceleration.y),
                Float(motion.userAcceleration.z)
            )
        }
    }

    func stop() {
        guard isRunning else { return }
        motionManager.stopDeviceMotionUpdates()
        isRunning = false
    }

    deinit {
        stop()
    }
}

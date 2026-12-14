import Foundation
import MetalKit
import SwiftUI

struct MetalBubbleData {
    var pos: SIMD2<Float>
    var radius: Float
    var opacity: Float
}

struct MetalRippleData {
    var center: SIMD2<Float>
    var radius: Float
    var alpha: Float
}

struct MetalLiquidUniforms {
    var resolution: SIMD2<Float> = .zero
    var downDir: SIMD2<Float> = SIMD2<Float>(0, -1)
    var tiltParallax: SIMD2<Float> = .zero
    var liquidColor: SIMD3<Float> = SIMD3<Float>(0.22, 0.92, 0.42)
    var planeOffset: Float = 0
    var flatness: Float = 0
    var waveAmplitude: Float = 0
    var wavePhase: Float = 0
    var fillFraction: Float = 0.72
    var vesselHalfW: Float = 0.42
    var vesselHalfH: Float = 0.72
    var vesselRadius: Float = 0.11
    var bubbleCount: Int32 = 0
    var rippleCount: Int32 = 0
    // Fixed-size tuples matching Metal buffer layout (48 bubbles, 18 ripples)
    var bubbles: (
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData,
        MetalBubbleData, MetalBubbleData, MetalBubbleData, MetalBubbleData
    ) = (
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0),
        MetalBubbleData(pos: .zero, radius: 0, opacity: 0), MetalBubbleData(pos: .zero, radius: 0, opacity: 0)
    )
    var ripples: (
        MetalRippleData, MetalRippleData, MetalRippleData, MetalRippleData,
        MetalRippleData, MetalRippleData, MetalRippleData, MetalRippleData,
        MetalRippleData, MetalRippleData, MetalRippleData, MetalRippleData,
        MetalRippleData, MetalRippleData, MetalRippleData, MetalRippleData,
        MetalRippleData, MetalRippleData
    ) = (
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0),
        MetalRippleData(center: .zero, radius: 0, alpha: 0), MetalRippleData(center: .zero, radius: 0, alpha: 0)
    )
}

struct LiquidMetalView: UIViewRepresentable {
    @ObservedObject var preferencesStore: JuicePreferencesStore
    @ObservedObject var batteryService: BatteryService
    let motionService: MotionService
    let audioEngine: JuiceAudioEngine
    let reduceMotion: Bool

    func makeCoordinator() -> Coordinator {
        Coordinator(
            preferencesStore: preferencesStore,
            batteryService: batteryService,
            motionService: motionService,
            audioEngine: audioEngine,
            reduceMotion: reduceMotion
        )
    }

    func makeUIView(context: Context) -> MTKView {
        let mtkView = MTKView()
        mtkView.device = MTLCreateSystemDefaultDevice()
        mtkView.preferredFramesPerSecond = 60
        mtkView.enableSetNeedsDisplay = false
        mtkView.isPaused = false
        mtkView.clearColor = MTLClearColor(red: 0.04, green: 0.05, blue: 0.08, alpha: 1.0)
        mtkView.delegate = context.coordinator
        context.coordinator.setupMetal(device: mtkView.device, pixelFormat: mtkView.colorPixelFormat)
        return mtkView
    }

    func updateUIView(_ uiView: MTKView, context: Context) {
        context.coordinator.reduceMotion = reduceMotion
    }

    final class Coordinator: NSObject, MTKViewDelegate {
        private let preferencesStore: JuicePreferencesStore
        private let batteryService: BatteryService
        private let motionService: MotionService
        private let audioEngine: JuiceAudioEngine
        var reduceMotion: Bool

        private let liquidSim = LiquidSimulation()
        private let bubbleEngine = BubbleEngine()
        private var lastTimestamp: CFTimeInterval = CACurrentMediaTime()

        private var commandQueue: MTLCommandQueue?
        private var pipelineState: MTLRenderPipelineState?

        init(
            preferencesStore: JuicePreferencesStore,
            batteryService: BatteryService,
            motionService: MotionService,
            audioEngine: JuiceAudioEngine,
            reduceMotion: Bool
        ) {
            self.preferencesStore = preferencesStore
            self.batteryService = batteryService
            self.motionService = motionService
            self.audioEngine = audioEngine
            self.reduceMotion = reduceMotion
            super.init()
            liquidSim.reset(fillFraction: batteryService.snapshot.level)
        }

        func setupMetal(device: MTLDevice?, pixelFormat: MTLPixelFormat) {
            guard let device,
                  let library = device.makeDefaultLibrary(),
                  let vert = library.makeFunction(name: "liquidVertex"),
                  let frag = library.makeFunction(name: "liquidFragment") else {
                return
            }
            commandQueue = device.makeCommandQueue()
            let desc = MTLRenderPipelineDescriptor()
            desc.vertexFunction = vert
            desc.fragmentFunction = frag
            desc.colorAttachments[0].pixelFormat = pixelFormat
            pipelineState = try? device.makeRenderPipelineState(descriptor: desc)
        }

        func mtkView(_ view: MTKView, drawableSizeWillChange size: CGSize) {}

        func draw(in view: MTKView) {
            let now = CACurrentMediaTime()
            let dt = Float(now - lastTimestamp)
            lastTimestamp = now

            let prefs = preferencesStore.preferences
            let snap = batteryService.snapshot

            let liquidState = liquidSim.step(
                dt: dt,
                gravity: motionService.gravity,
                userAccel: motionService.userAcceleration,
                fillFraction: snap.level,
                viscosity: prefs.viscosity,
                waveIntensity: prefs.waveIntensity,
                reduceMotion: reduceMotion
            )

            if let event = bubbleEngine.step(
                dt: dt,
                chargingState: snap.chargingState,
                liquidState: liquidState,
                volumeSolver: liquidSim.volumeSolver,
                viscosity: prefs.viscosity,
                bubbleDensity: prefs.bubbleDensity,
                bubbleSize: prefs.bubbleSize,
                reduceMotion: reduceMotion
            ) {
                switch event {
                case .chargingConnected:
                    audioEngine.playConnectEruption(enabled: prefs.audioEnabled)
                case .chargingDisconnected:
                    audioEngine.playDisconnectBloop(enabled: prefs.audioEnabled)
                case .subtlePop:
                    audioEngine.playDelicateBubble(enabled: prefs.audioEnabled)
                }
            }

            guard let drawable = view.currentDrawable,
                  let rpd = view.currentRenderPassDescriptor,
                  let queue = commandQueue,
                  let pso = pipelineState,
                  let cmd = queue.makeCommandBuffer(),
                  let enc = cmd.makeRenderCommandEncoder(descriptor: rpd) else {
                return
            }

            var uniforms = MetalLiquidUniforms()
            uniforms.resolution = SIMD2<Float>(Float(view.drawableSize.width), Float(view.drawableSize.height))
            uniforms.downDir = liquidState.downDirection
            uniforms.tiltParallax = liquidState.tiltParallax
            uniforms.liquidColor = SIMD3<Float>(
                Float(prefs.liquidColor.red),
                Float(prefs.liquidColor.green),
                Float(prefs.liquidColor.blue)
            )
            uniforms.planeOffset = liquidState.planeOffset
            uniforms.flatness = liquidState.flatness
            uniforms.waveAmplitude = liquidState.waveAmplitude
            uniforms.wavePhase = liquidState.wavePhase
            uniforms.fillFraction = liquidState.fillFraction
            uniforms.vesselHalfW = liquidSim.volumeSolver.halfWidth
            uniforms.vesselHalfH = liquidSim.volumeSolver.halfHeight
            uniforms.vesselRadius = liquidSim.volumeSolver.cornerRadius

            let bCount = min(48, bubbleEngine.bubbles.count)
            uniforms.bubbleCount = Int32(bCount)
            withUnsafeMutableBytes(of: &uniforms.bubbles) { rawPtr in
                let buf = rawPtr.bindMemory(to: MetalBubbleData.self)
                for i in 0..<bCount {
                    let b = bubbleEngine.bubbles[i]
                    buf[i] = MetalBubbleData(pos: b.position, radius: b.radius, opacity: b.opacity)
                }
            }

            let rCount = min(18, bubbleEngine.ripples.count)
            uniforms.rippleCount = Int32(rCount)
            withUnsafeMutableBytes(of: &uniforms.ripples) { rawPtr in
                let buf = rawPtr.bindMemory(to: MetalRippleData.self)
                for i in 0..<rCount {
                    let r = bubbleEngine.ripples[i]
                    buf[i] = MetalRippleData(center: r.center, radius: r.radius, alpha: r.alpha)
                }
            }

            enc.setRenderPipelineState(pso)
            enc.setFragmentBytes(&uniforms, length: MemoryLayout<MetalLiquidUniforms>.stride, index: 0)
            enc.drawPrimitives(type: .triangleStrip, vertexStart: 0, vertexCount: 4)
            enc.endEncoding()

            cmd.present(drawable)
            cmd.commit()
        }
    }
}

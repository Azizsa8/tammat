import SwiftUI
import TammatCore

#if os(iOS)
import AVFoundation
import UIKit

/// Owns the camera. Streams small greyscale samples to `FrameQuality` and hands JPEG data to `onPhoto`.
final class CameraController: NSObject, ObservableObject {
    enum Access { case unknown, granted, denied }

    let session = AVCaptureSession()
    @Published var access: Access = .unknown
    @Published var quality: FrameQuality?
    @Published var torchOn = false

    var onPhoto: ((Data) -> Void)?

    private let queue = DispatchQueue(label: "sa.tammat.camera")
    private let photoOutput = AVCapturePhotoOutput()
    private let videoOutput = AVCaptureVideoDataOutput()
    private var device: AVCaptureDevice?
    private var configured = false
    private var frameCounter = 0

    func start() {
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized: access = .granted; configureAndRun()
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { ok in
                DispatchQueue.main.async {
                    self.access = ok ? .granted : .denied
                    if ok { self.configureAndRun() }
                }
            }
        default: access = .denied
        }
    }

    func stop() { queue.async { if self.session.isRunning { self.session.stopRunning() } } }

    func capture() {
        queue.async {
            let settings = AVCapturePhotoSettings()
            settings.flashMode = .off
            self.photoOutput.capturePhoto(with: settings, delegate: self)
        }
    }

    func toggleTorch() {
        guard let d = device, d.hasTorch else { return }
        try? d.lockForConfiguration()
        d.torchMode = d.torchMode == .on ? .off : .on
        d.unlockForConfiguration()
        torchOn = d.torchMode == .on
    }

    private func configureAndRun() {
        queue.async {
            if !self.configured {
                self.session.beginConfiguration()
                self.session.sessionPreset = .photo
                if let d = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back),
                   let input = try? AVCaptureDeviceInput(device: d), self.session.canAddInput(input) {
                    self.session.addInput(input)
                    self.device = d
                }
                if self.session.canAddOutput(self.photoOutput) { self.session.addOutput(self.photoOutput) }
                self.videoOutput.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_420YpCbCr8BiPlanarFullRange]
                self.videoOutput.alwaysDiscardsLateVideoFrames = true
                self.videoOutput.setSampleBufferDelegate(self, queue: self.queue)
                if self.session.canAddOutput(self.videoOutput) { self.session.addOutput(self.videoOutput) }
                self.session.commitConfiguration()
                self.configured = true
            }
            self.session.startRunning()
        }
    }
}

extension CameraController: AVCaptureVideoDataOutputSampleBufferDelegate {
    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        frameCounter += 1
        guard frameCounter % 6 == 0, let buffer = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
        CVPixelBufferLockBaseAddress(buffer, .readOnly)
        defer { CVPixelBufferUnlockBaseAddress(buffer, .readOnly) }
        guard let base = CVPixelBufferGetBaseAddressOfPlane(buffer, 0) else { return }
        let w = CVPixelBufferGetWidthOfPlane(buffer, 0)
        let h = CVPixelBufferGetHeightOfPlane(buffer, 0)
        let stride = CVPixelBufferGetBytesPerRowOfPlane(buffer, 0)
        let ptr = base.assumingMemoryBound(to: UInt8.self)

        // Sample a 64 x 64 grid from the centre 80% of the Y (luma) plane.
        let n = 64
        var luma = [UInt8](repeating: 0, count: n * n)
        let x0 = w / 10, y0 = h / 10, sw = w * 8 / 10, sh = h * 8 / 10
        for j in 0..<n {
            let y = y0 + j * sh / n
            for i in 0..<n {
                luma[j * n + i] = ptr[y * stride + x0 + i * sw / n]
            }
        }
        let q = FrameQuality.assess(luma: luma, width: n, height: n)
        DispatchQueue.main.async { self.quality = q }
    }
}

extension CameraController: AVCapturePhotoCaptureDelegate {
    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        guard error == nil, let data = photo.fileDataRepresentation() else { return }
        DispatchQueue.main.async { self.onPhoto?(data) }
    }
}

/// Full-bleed live preview.
struct CameraPreview: UIViewRepresentable {
    let session: AVCaptureSession
    final class PreviewView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    }
    func makeUIView(context: Context) -> PreviewView {
        let v = PreviewView()
        v.previewLayer.session = session
        v.previewLayer.videoGravity = .resizeAspectFill
        return v
    }
    func updateUIView(_ uiView: PreviewView, context: Context) {}
}
#endif

/// Saves every photo to the phone first, with its SHA-256, before anything is uploaded.
enum EvidenceStore {
    static var folder: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        let url = base.appendingPathComponent("evidence", isDirectory: true)
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }

    static func save(_ data: Data, target: ShotTarget) -> EvidenceItem? {
        let item = EvidenceItem(id: "\(target.rawValue)-\(UUID().uuidString.prefix(8))", kind: .photo, data: data, capturedAt: Date())
        do {
            #if os(iOS)
            let options: Data.WritingOptions = [.atomic, .completeFileProtection]
            #else
            let options: Data.WritingOptions = [.atomic]
            #endif
            try data.write(to: folder.appendingPathComponent("\(item.id).jpg"), options: options)
            return item
        } catch {
            return nil
        }
    }
}

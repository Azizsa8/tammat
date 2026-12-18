import Foundation

/// Live checks on a camera frame, run on a small greyscale sample (e.g. 64 x 64) many times a second.
/// They decide whether the shutter is allowed, so they are deliberately simple and explainable.
public struct FrameQuality: Equatable, Sendable {
    public enum Light: Equatable, Sendable { case tooDark, ok, tooBright }

    public let meanLuma: Double     // 0...255
    public let sharpness: Double    // variance of a Laplacian; higher is sharper
    public let light: Light
    public let isSharp: Bool

    public init(meanLuma: Double, sharpness: Double, light: Light, isSharp: Bool) {
        self.meanLuma = meanLuma; self.sharpness = sharpness; self.light = light; self.isSharp = isSharp
    }

    /// True when the photo is good enough to keep.
    public var isAcceptable: Bool { light == .ok && isSharp }

    public static let darkBelow: Double = 45
    public static let brightAbove: Double = 225
    public static let sharpAbove: Double = 60

    /// - Parameter luma: row-major 8-bit greyscale pixels, `width * height` long.
    public static func assess(luma: [UInt8], width: Int, height: Int) -> FrameQuality {
        precondition(luma.count == width * height && width >= 3 && height >= 3, "luma size mismatch")
        var sum = 0.0
        for v in luma { sum += Double(v) }
        let mean = sum / Double(luma.count)

        // 4-neighbour Laplacian over the interior; its variance drops sharply when the frame is blurred.
        var values: [Double] = []
        values.reserveCapacity((width - 2) * (height - 2))
        for y in 1..<(height - 1) {
            for x in 1..<(width - 1) {
                let c = Double(luma[y * width + x])
                let lap = Double(luma[(y - 1) * width + x]) + Double(luma[(y + 1) * width + x])
                    + Double(luma[y * width + x - 1]) + Double(luma[y * width + x + 1]) - 4 * c
                values.append(lap)
            }
        }
        let lapMean = values.reduce(0, +) / Double(values.count)
        let variance = values.reduce(0) { $0 + ($1 - lapMean) * ($1 - lapMean) } / Double(values.count)

        let light: Light = mean < darkBelow ? .tooDark : (mean > brightAbove ? .tooBright : .ok)
        return FrameQuality(meanLuma: mean, sharpness: variance, light: light, isSharp: variance > sharpAbove)
    }
}

// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "Tammat",
    defaultLocalization: "ar",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        // xtool builds this library product into the iPhone app.
        .library(name: "Tammat", targets: ["Tammat"]),
        .library(name: "TammatCore", targets: ["TammatCore"]),
        .library(name: "TammatUI", targets: ["TammatUI"]),
    ],
    dependencies: [
        .package(url: "https://github.com/apple/swift-crypto.git", from: "3.0.0"),
    ],
    targets: [
        // Domain rules. No UI imports.
        .target(name: "TammatCore", dependencies: [.product(name: "Crypto", package: "swift-crypto")]),
        // Design system + screens. Builds for iOS and macOS so CI can render screenshots.
        .target(name: "TammatUI", dependencies: ["TammatCore"]),
        // App entry point only.
        .target(name: "Tammat", dependencies: ["TammatUI"]),
        .testTarget(name: "TammatCoreTests", dependencies: ["TammatCore"]),
        .testTarget(name: "TammatSnapshotTests", dependencies: ["TammatUI"]),
    ]
)

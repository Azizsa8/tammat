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
    ],
    dependencies: [
        .package(url: "https://github.com/apple/swift-crypto.git", from: "3.0.0"),
    ],
    targets: [
        // Pure domain logic. No UI imports, so it builds and tests on macOS, Linux and iOS.
        .target(
            name: "TammatCore",
            dependencies: [.product(name: "Crypto", package: "swift-crypto")]
        ),
        .target(name: "Tammat", dependencies: ["TammatCore"]),
        .testTarget(name: "TammatCoreTests", dependencies: ["TammatCore"]),
    ]
)

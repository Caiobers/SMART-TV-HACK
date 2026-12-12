// swift-tools-version: 5.9
import PackageDescription

// Plugin local do Holos TV: player com o motor do VLC (MobileVLCKit 3.6) para tocar MKV, AVI e
// qualquer formato que o AVPlayer da Apple não abre. O `cap sync ios` aponta a dependência do
// Capacitor para a cópia local do @capacitor/ios.
let package = Package(
    name: "HolosVlc",
    platforms: [.iOS(.v16)],
    products: [
        .library(
            name: "HolosVlc",
            targets: ["HolosVlcPlugin"])
    ],
    dependencies: [
        .package(name: "capacitor-ios", path: "../../ios/App/CapApp-SPM/symlinks/capacitor-ios"),
        .package(url: "https://github.com/tylerjonesio/vlckit-spm", exact: "3.6.0")
    ],
    targets: [
        .target(
            name: "HolosVlcPlugin",
            dependencies: [
                .product(name: "Capacitor", package: "capacitor-ios"),
                .product(name: "VLCKitSPM", package: "vlckit-spm")
            ],
            path: "ios/Sources/HolosVlcPlugin")
    ]
)

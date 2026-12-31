// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "MusiKoi",
    platforms: [
        .iOS(.v16)
    ],
    products: [
        .library(
            name: "MusiKoi",
            targets: ["MusiKoi"]
        )
    ],
    targets: [
        .target(
            name: "MusiKoi",
            path: "MusiKoi/Sources",
            linkerSettings: [
                .linkedLibrary("sqlite3")
            ]
        ),
        .testTarget(
            name: "MusiKoiTests",
            dependencies: ["MusiKoi"],
            path: "MusiKoiTests"
        )
    ]
)

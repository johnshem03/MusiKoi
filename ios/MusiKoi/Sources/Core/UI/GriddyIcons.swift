import SwiftUI

/// Crisp, geometric grid-aligned minimalist vector icons mirroring Android `GriddyIcons.kt`.
enum GriddyIcons {
    static func play() -> some View {
        Canvas { context, size in
            let sx = size.width / 24.0
            let sy = size.height / 24.0
            var path = Path()
            path.move(to: CGPoint(x: 7 * sx, y: 4.5 * sy))
            path.addLine(to: CGPoint(x: 19.5 * sx, y: 12 * sy))
            path.addLine(to: CGPoint(x: 7 * sx, y: 19.5 * sy))
            path.closeSubpath()
            context.fill(path, with: .foreground)
        }
    }

    static func pause() -> some View {
        Canvas { context, size in
            let sx = size.width / 24.0
            let sy = size.height / 24.0
            var path = Path()
            path.addRect(CGRect(x: 6.5 * sx, y: 5 * sy, width: 3.5 * sx, height: 14 * sy))
            path.addRect(CGRect(x: 14 * sx, y: 5 * sy, width: 3.5 * sx, height: 14 * sy))
            context.fill(path, with: .foreground)
        }
    }

    static func skipPrevious() -> some View {
        Canvas { context, size in
            let sx = size.width / 24.0
            let sy = size.height / 24.0
            var path = Path()
            path.addRect(CGRect(x: 5.5 * sx, y: 5.5 * sy, width: 2.5 * sx, height: 13 * sy))
            path.move(to: CGPoint(x: 18.5 * sx, y: 5.5 * sy))
            path.addLine(to: CGPoint(x: 9.5 * sx, y: 12 * sy))
            path.addLine(to: CGPoint(x: 18.5 * sx, y: 18.5 * sy))
            path.closeSubpath()
            context.fill(path, with: .foreground)
        }
    }

    static func skipNext() -> some View {
        Canvas { context, size in
            let sx = size.width / 24.0
            let sy = size.height / 24.0
            var path = Path()
            path.addRect(CGRect(x: 16 * sx, y: 5.5 * sy, width: 2.5 * sx, height: 13 * sy))
            path.move(to: CGPoint(x: 5.5 * sx, y: 5.5 * sy))
            path.addLine(to: CGPoint(x: 14.5 * sx, y: 12 * sy))
            path.addLine(to: CGPoint(x: 5.5 * sx, y: 18.5 * sy))
            path.closeSubpath()
            context.fill(path, with: .foreground)
        }
    }

    static func shuffle() -> some View {
        stroked(lineWidth: 1.9) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 3.5 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 7.5 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 15.5 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 19.5 * sx, y: 17 * sy))
            p.move(to: CGPoint(x: 3.5 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 7.5 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 10.2 * sx, y: 13.6 * sy))
            p.move(to: CGPoint(x: 12.8 * sx, y: 10.4 * sy))
            p.addLine(to: CGPoint(x: 15.5 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 19.5 * sx, y: 7 * sy))
            p.move(to: CGPoint(x: 17.5 * sx, y: 4.8 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 17.5 * sx, y: 9.2 * sy))
            p.move(to: CGPoint(x: 17.5 * sx, y: 14.8 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 17.5 * sx, y: 19.2 * sy))
            return p
        }
    }

    static func repeatAll() -> some View {
        stroked(lineWidth: 1.9) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 4 * sx, y: 11 * sy))
            p.addLine(to: CGPoint(x: 4 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 19 * sx, y: 7 * sy))
            p.move(to: CGPoint(x: 16.8 * sx, y: 4.6 * sy))
            p.addLine(to: CGPoint(x: 19.5 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 16.8 * sx, y: 9.4 * sy))
            p.move(to: CGPoint(x: 20 * sx, y: 13 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 5 * sx, y: 17 * sy))
            p.move(to: CGPoint(x: 7.2 * sx, y: 14.6 * sy))
            p.addLine(to: CGPoint(x: 4.5 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 7.2 * sx, y: 19.4 * sy))
            return p
        }
    }

    static func repeatOne() -> some View {
        stroked(lineWidth: 1.9) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 4 * sx, y: 11 * sy))
            p.addLine(to: CGPoint(x: 4 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 19 * sx, y: 7 * sy))
            p.move(to: CGPoint(x: 16.8 * sx, y: 4.6 * sy))
            p.addLine(to: CGPoint(x: 19.5 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 16.8 * sx, y: 9.4 * sy))
            p.move(to: CGPoint(x: 20 * sx, y: 13 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 5 * sx, y: 17 * sy))
            p.move(to: CGPoint(x: 7.2 * sx, y: 14.6 * sy))
            p.addLine(to: CGPoint(x: 4.5 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 7.2 * sx, y: 19.4 * sy))
            p.move(to: CGPoint(x: 12 * sx, y: 9.5 * sy))
            p.addLine(to: CGPoint(x: 12 * sx, y: 14.5 * sy))
            p.move(to: CGPoint(x: 10.7 * sx, y: 10.5 * sy))
            p.addLine(to: CGPoint(x: 12 * sx, y: 9.5 * sy))
            return p
        }
    }

    static func crossfade() -> some View {
        stroked(lineWidth: 1.9) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 3.5 * sx, y: 6.5 * sy))
            p.addLine(to: CGPoint(x: 7.5 * sx, y: 6.5 * sy))
            p.addLine(to: CGPoint(x: 16.5 * sx, y: 18.5 * sy))
            p.move(to: CGPoint(x: 7.5 * sx, y: 18.5 * sy))
            p.addLine(to: CGPoint(x: 16.5 * sx, y: 6.5 * sy))
            p.addLine(to: CGPoint(x: 20.5 * sx, y: 6.5 * sy))
            p.move(to: CGPoint(x: 3.5 * sx, y: 18.5 * sy))
            p.addLine(to: CGPoint(x: 20.5 * sx, y: 18.5 * sy))
            p.move(to: CGPoint(x: 12 * sx, y: 16 * sy))
            p.addLine(to: CGPoint(x: 12 * sx, y: 18.5 * sy))
            return p
        }
    }

    static func sidebarHandle() -> some View {
        stroked(lineWidth: 1.9) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 4 * sx, y: 6 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 6 * sy))
            p.move(to: CGPoint(x: 4 * sx, y: 12 * sy))
            p.addLine(to: CGPoint(x: 15 * sx, y: 12 * sy))
            p.move(to: CGPoint(x: 4 * sx, y: 18 * sy))
            p.addLine(to: CGPoint(x: 11 * sx, y: 18 * sy))
            return p
        }
    }

    static func search() -> some View {
        stroked(lineWidth: 1.85) { sx, sy in
            var p = Path()
            p.addRect(CGRect(x: 5 * sx, y: 5 * sy, width: 9.5 * sx, height: 9.5 * sy))
            p.move(to: CGPoint(x: 14.5 * sx, y: 14.5 * sy))
            p.addLine(to: CGPoint(x: 19.5 * sx, y: 19.5 * sy))
            return p
        }
    }

    static func close() -> some View {
        stroked(lineWidth: 1.9) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 6 * sx, y: 6 * sy))
            p.addLine(to: CGPoint(x: 18 * sx, y: 18 * sy))
            p.move(to: CGPoint(x: 18 * sx, y: 6 * sy))
            p.addLine(to: CGPoint(x: 6 * sx, y: 18 * sy))
            return p
        }
    }

    static func queue() -> some View {
        stroked(lineWidth: 1.85) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 4 * sx, y: 6.5 * sy))
            p.addLine(to: CGPoint(x: 15 * sx, y: 6.5 * sy))
            p.move(to: CGPoint(x: 4 * sx, y: 11.5 * sy))
            p.addLine(to: CGPoint(x: 15 * sx, y: 11.5 * sy))
            p.move(to: CGPoint(x: 4 * sx, y: 16.5 * sy))
            p.addLine(to: CGPoint(x: 11 * sx, y: 16.5 * sy))
            p.move(to: CGPoint(x: 18 * sx, y: 13 * sy))
            p.addLine(to: CGPoint(x: 18 * sx, y: 19 * sy))
            p.move(to: CGPoint(x: 15 * sx, y: 16 * sy))
            p.addLine(to: CGPoint(x: 21 * sx, y: 16 * sy))
            return p
        }
    }

    static func musicNote() -> some View {
        stroked(lineWidth: 1.85) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 9.5 * sx, y: 16.5 * sy))
            p.addLine(to: CGPoint(x: 9.5 * sx, y: 5.5 * sy))
            p.addLine(to: CGPoint(x: 18.5 * sx, y: 4 * sy))
            p.addLine(to: CGPoint(x: 18.5 * sx, y: 14.5 * sy))
            p.addRect(CGRect(x: 5.5 * sx, y: 15.5 * sy, width: 4 * sx, height: 4 * sy))
            p.addRect(CGRect(x: 14.5 * sx, y: 13.5 * sy, width: 4 * sx, height: 4 * sy))
            return p
        }
    }

    static func sliders() -> some View {
        stroked(lineWidth: 1.85) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 4 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 7 * sy))
            p.move(to: CGPoint(x: 8 * sx, y: 4.5 * sy))
            p.addLine(to: CGPoint(x: 8 * sx, y: 9.5 * sy))
            p.move(to: CGPoint(x: 4 * sx, y: 12 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 12 * sy))
            p.move(to: CGPoint(x: 15 * sx, y: 9.5 * sy))
            p.addLine(to: CGPoint(x: 15 * sx, y: 14.5 * sy))
            p.move(to: CGPoint(x: 4 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 20 * sx, y: 17 * sy))
            p.move(to: CGPoint(x: 10.5 * sx, y: 14.5 * sy))
            p.addLine(to: CGPoint(x: 10.5 * sx, y: 19.5 * sy))
            return p
        }
    }

    static func folderPlus() -> some View {
        stroked(lineWidth: 1.85) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 3.5 * sx, y: 6 * sy))
            p.addLine(to: CGPoint(x: 9.5 * sx, y: 6 * sy))
            p.addLine(to: CGPoint(x: 11.5 * sx, y: 8.5 * sy))
            p.addLine(to: CGPoint(x: 20.5 * sx, y: 8.5 * sy))
            p.addLine(to: CGPoint(x: 20.5 * sx, y: 18.5 * sy))
            p.addLine(to: CGPoint(x: 3.5 * sx, y: 18.5 * sy))
            p.closeSubpath()
            p.move(to: CGPoint(x: 12 * sx, y: 11.2 * sy))
            p.addLine(to: CGPoint(x: 12 * sx, y: 15.8 * sy))
            p.move(to: CGPoint(x: 9.7 * sx, y: 13.5 * sy))
            p.addLine(to: CGPoint(x: 14.3 * sx, y: 13.5 * sy))
            return p
        }
    }

    static func refresh() -> some View {
        stroked(lineWidth: 1.85) { sx, sy in
            var p = Path()
            p.move(to: CGPoint(x: 19.5 * sx, y: 12 * sy))
            p.addLine(to: CGPoint(x: 19.5 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 6 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 6 * sx, y: 10.5 * sy))
            p.move(to: CGPoint(x: 17 * sx, y: 4.5 * sy))
            p.addLine(to: CGPoint(x: 19.5 * sx, y: 7 * sy))
            p.addLine(to: CGPoint(x: 17 * sx, y: 9.5 * sy))
            p.move(to: CGPoint(x: 4.5 * sx, y: 12 * sy))
            p.addLine(to: CGPoint(x: 4.5 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 18 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 18 * sx, y: 13.5 * sy))
            p.move(to: CGPoint(x: 7 * sx, y: 14.5 * sy))
            p.addLine(to: CGPoint(x: 4.5 * sx, y: 17 * sy))
            p.addLine(to: CGPoint(x: 7 * sx, y: 19.5 * sy))
            return p
        }
    }

    private static func stroked(lineWidth: CGFloat, builder: @escaping (CGFloat, CGFloat) -> Path) -> some View {
        Canvas { context, size in
            let sx = size.width / 24.0
            let sy = size.height / 24.0
            let scale = min(sx, sy)
            let path = builder(sx, sy)
            let style = StrokeStyle(lineWidth: lineWidth * scale, lineCap: .square, lineJoin: .miter)
            context.stroke(path, with: .foreground, style: style)
        }
    }
}

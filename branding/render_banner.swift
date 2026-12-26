import Foundation
import CoreGraphics
import CoreText
import ImageIO
import UniformTypeIdentifiers

// Shared colors from the mod palette.
let BG: UInt32 = 0x05070B
let PANEL: UInt32 = 0x0A101B
let PANEL_2: UInt32 = 0x0E1728
let BORDER: UInt32 = 0x1D2C44
let SLATE: UInt32 = 0xC8D0DC
let MUTED: UInt32 = 0x8A94A3
let DIM: UInt32 = 0x7E8896
let AMBER: UInt32 = 0xFFB020
let RED: UInt32 = 0xFF4D4D
let BLUE: UInt32 = 0x4FC3F7
let GREEN: UInt32 = 0x7CE38B
let WHITE: UInt32 = 0xFFFFFF
let NEAR_BLACK: UInt32 = 0x05070B
let PIXEL_ORANGE: UInt32 = 0xC78312
let BROWN_DARK: UInt32 = 0x6B3F18
let BROWN: UInt32 = 0xB06A2C
let SILVER: UInt32 = 0xC8D0DC
let YELLOW_HI: UInt32 = 0xFFE07A
let BLUE_HI: UInt32 = 0x8FE1FF
let BLUE_LIGHT: UInt32 = 0xBDEBFF
let BLUE_DEEP: UInt32 = 0x2F9AD6

func color(_ hex: UInt32, _ alpha: CGFloat = 1.0) -> CGColor {
    let r = CGFloat((hex >> 16) & 0xFF) / 255.0
    let g = CGFloat((hex >> 8) & 0xFF) / 255.0
    let b = CGFloat(hex & 0xFF) / 255.0
    return CGColor(colorSpace: CGColorSpaceCreateDeviceRGB(), components: [r, g, b, alpha])!
}

func mix(_ c1: UInt32, _ c2: UInt32, _ t: CGFloat) -> UInt32 {
    let r1 = CGFloat((c1 >> 16) & 0xFF), g1 = CGFloat((c1 >> 8) & 0xFF), b1 = CGFloat(c1 & 0xFF)
    let r2 = CGFloat((c2 >> 16) & 0xFF), g2 = CGFloat((c2 >> 8) & 0xFF), b2 = CGFloat(c2 & 0xFF)
    let r = UInt32(max(0, min(255, r1 + (r2 - r1) * t)))
    let g = UInt32(max(0, min(255, g1 + (g2 - g1) * t)))
    let b = UInt32(max(0, min(255, b1 + (b2 - b1) * t)))
    return (r << 16) | (g << 8) | b
}

// Canvas: we author in top-left coordinates and flip y only when handing rects/points to CG.
var CANVAS_H: CGFloat = 0

func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
    CGPoint(x: x, y: CANVAS_H - y)
}

func rc(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat) -> CGRect {
    CGRect(x: x, y: CANVAS_H - y - h, width: w, height: h)
}

func roundedPath(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat) -> CGPath {
    CGPath(roundedRect: rc(x, y, w, h), cornerWidth: r, cornerHeight: r, transform: nil)
}

func fillRounded(_ ctx: CGContext, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat, _ hex: UInt32, _ alpha: CGFloat = 1.0) {
    ctx.addPath(roundedPath(x, y, w, h, r))
    ctx.setFillColor(color(hex, alpha))
    ctx.fillPath()
}

func strokeRounded(_ ctx: CGContext, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat, _ hex: UInt32, _ width: CGFloat, _ alpha: CGFloat = 1.0) {
    ctx.addPath(roundedPath(x, y, w, h, r))
    ctx.setStrokeColor(color(hex, alpha))
    ctx.setLineWidth(width)
    ctx.strokePath()
}

func linearGradient(_ ctx: CGContext, colors: [CGColor], locations: [CGFloat], from: CGPoint, to: CGPoint) {
    let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors as CFArray, locations: locations)!
    ctx.drawLinearGradient(gradient, start: from, end: to, options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
}

func radialGradient(_ ctx: CGContext, colors: [CGColor], locations: [CGFloat], center: CGPoint, radius: CGFloat) {
    let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors as CFArray, locations: locations)!
    ctx.drawRadialGradient(gradient, startCenter: center, startRadius: 0, endCenter: center, endRadius: radius, options: [])
}

func glow(_ ctx: CGContext, cx: CGFloat, cy: CGFloat, radius: CGFloat, hex: UInt32, alpha: CGFloat) {
    radialGradient(
        ctx,
        colors: [color(hex, alpha), color(hex, alpha * 0.35), color(hex, 0.0)],
        locations: [0.0, 0.55, 1.0],
        center: pt(cx, cy),
        radius: radius
    )
}

enum TextAlign { case left, center, right }

@discardableResult
func drawText(_ ctx: CGContext, _ string: String, x: CGFloat, y: CGFloat, font: String, size: CGFloat, hex: UInt32, alpha: CGFloat = 1.0, tracking: CGFloat = 0.0, align: TextAlign = .left) -> CGFloat {
    let ctFont = CTFontCreateWithName(font as CFString, size, nil)
    let attrs: [NSAttributedString.Key: Any] = [
        NSAttributedString.Key(kCTFontAttributeName as String): ctFont,
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): color(hex, alpha),
        NSAttributedString.Key(kCTKernAttributeName as String): tracking,
    ]
    let attr = NSAttributedString(string: string, attributes: attrs)
    let line = CTLineCreateWithAttributedString(attr)
    var ascent: CGFloat = 0
    let width = CGFloat(CTLineGetTypographicBounds(line, &ascent, nil, nil))
    var drawX = x
    switch align {
    case .center: drawX = x - width / 2.0
    case .right: drawX = x - width
    case .left: break
    }
    ctx.textMatrix = .identity
    ctx.textPosition = pt(drawX, y + ascent)
    CTLineDraw(line, ctx)
    return width
}

func textWidth(_ string: String, font: String, size: CGFloat, tracking: CGFloat = 0.0) -> CGFloat {
    let ctFont = CTFontCreateWithName(font as CFString, size, nil)
    let attrs: [NSAttributedString.Key: Any] = [
        NSAttributedString.Key(kCTFontAttributeName as String): ctFont,
        NSAttributedString.Key(kCTKernAttributeName as String): tracking,
    ]
    let line = CTLineCreateWithAttributedString(NSAttributedString(string: string, attributes: attrs))
    return CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil))
}

// 5x7 pixel font for the NOTIFX wordmark.
let pixelGlyphs: [Character: [String]] = [
    "N": ["10001", "11001", "10101", "10101", "10011", "10001", "10001"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "I": ["11111", "00100", "00100", "00100", "00100", "00100", "11111"],
    "F": ["11111", "10000", "10000", "11110", "10000", "10000", "10000"],
    "X": ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
]

@discardableResult
func drawPixelWordmark(_ ctx: CGContext, text: String, x: CGFloat, y: CGFloat, pixel: CGFloat, spacing: CGFloat, colors: [Character: UInt32]) -> CGFloat {
    var cursor = x
    for ch in text {
        guard let glyph = pixelGlyphs[ch] else { continue }
        let fill = colors[ch] ?? WHITE
        for (rowIndex, row) in glyph.enumerated() {
            for (colIndex, bit) in row.enumerated() where bit == "1" {
                ctx.setFillColor(color(fill))
                ctx.fill(rc(cursor + CGFloat(colIndex) * pixel, y + CGFloat(rowIndex) * pixel, pixel, pixel))
            }
        }
        cursor += 5 * pixel + spacing
    }
    return cursor - spacing
}

// Sparkle from the logo, drawn as blocks.
func drawPixelSparkle(_ ctx: CGContext, cx: CGFloat, cy: CGFloat, unit: CGFloat, hex: UInt32, alpha: CGFloat = 1.0) {
    let cells: [(Int, Int)] = [(0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)]
    ctx.setFillColor(color(hex, alpha))
    for (dx, dy) in cells {
        ctx.fill(rc(cx + CGFloat(dx) * unit - unit / 2, cy + CGFloat(dy) * unit - unit / 2, unit, unit))
    }
}

func loadImage(_ path: String) -> CGImage? {
    let url = URL(fileURLWithPath: path)
    guard let src = CGImageSourceCreateWithURL(url as CFURL, nil) else { return nil }
    return CGImageSourceCreateImageAtIndex(src, 0, nil)
}

func savePNG(_ ctx: CGContext, path: String) {
    guard let image = ctx.makeImage() else { fatalError("no image") }
    let url = URL(fileURLWithPath: path)
    try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
    guard let dest = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil) else {
        fatalError("no destination")
    }
    CGImageDestinationAddImage(dest, image, nil)
    if !CGImageDestinationFinalize(dest) { fatalError("write failed") }
    print("Wrote \(path)")
}

func makeContext(width: Int, height: Int) -> CGContext {
    CANVAS_H = CGFloat(height)
    return CGContext(data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0, space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
}

// ---------------------------------------------------------------------------
// Banner (1280 x 480)
// ---------------------------------------------------------------------------
func renderBanner() {
    let W: CGFloat = 1280, H: CGFloat = 480
    let ctx = makeContext(width: Int(W), height: Int(H))
    ctx.setAllowsAntialiasing(true)
    ctx.setShouldAntialias(true)

    // Background
    ctx.addPath(roundedPath(0, 0, W, H, 0))
    ctx.clip()
    linearGradient(ctx, colors: [color(0x0A1322), color(0x070C15), color(BG)], locations: [0.0, 0.52, 1.0], from: pt(0, 0), to: pt(W, H))
    glow(ctx, cx: 240, cy: 240, radius: 360, hex: BLUE, alpha: 0.15)
    glow(ctx, cx: 1030, cy: 250, radius: 340, hex: AMBER, alpha: 0.10)

    // Subtle pixel-grid texture in the corners.
    ctx.setFillColor(color(0xFFFFFF, 0.025))
    var gx: CGFloat = 36
    while gx < W {
        var gy: CGFloat = 30
        while gy < H {
            if Int(gx / 36 + gy / 30) % 3 == 0 {
                ctx.fill(rc(gx, gy, 4, 4))
            }
            gy += 34
        }
        gx += 38
    }
    // Pixel sparkles echoing the logo.
    drawPixelSparkle(ctx, cx: 54, cy: 58, unit: 9, hex: BLUE, alpha: 0.85)
    drawPixelSparkle(ctx, cx: 1232, cy: 62, unit: 9, hex: AMBER, alpha: 0.85)
    drawPixelSparkle(ctx, cx: 1218, cy: 434, unit: 6, hex: RED, alpha: 0.75)
    drawPixelSparkle(ctx, cx: 44, cy: 424, unit: 6, hex: BLUE, alpha: 0.65)

    // Logo
    if let logo = loadImage("branding/notifx-logo.png") {
        ctx.draw(logo, in: rc(84, 70, 340, 340))
    }

    // Divider
    ctx.setFillColor(color(0xFFFFFF, 0.08))
    ctx.fill(rc(456, 94, 1.5, 292))

    // Wordmark
    let wmX: CGFloat = 496
    drawPixelWordmark(
        ctx,
        text: "NOTIFX",
        x: wmX,
        y: 98,
        pixel: 13,
        spacing: 12,
        colors: ["N": WHITE, "O": WHITE, "T": WHITE, "I": WHITE, "F": WHITE, "X": BLUE]
    )

    // Small three-color pixel strip under the wordmark.
    let stripY: CGFloat = 205
    for (i, c) in [AMBER, RED, BLUE].enumerated() {
        ctx.setFillColor(color(c))
        ctx.fill(rc(wmX + CGFloat(i) * 22, stripY, 14, 6))
    }

    drawText(ctx, "Dynamic Island alerts for Minecraft PvP", x: wmX, y: 228, font: "AvenirNext-DemiBold", size: 28, hex: 0xF2F6FB)
    drawText(ctx, "A client-side Fabric mod for Minecraft: Java Edition  ·  never miss a PvP cue", x: wmX, y: 268, font: "AvenirNext-Medium", size: 16, hex: MUTED)

    // Feature chips
    struct Chip { let text: String; let color: UInt32 }
    let chips: [Chip] = [
        Chip(text: "17 NOTIFICATION TYPES", color: AMBER),
        Chip(text: "LAYOUT EDITOR", color: BLUE),
        Chip(text: "CAPSULE + TOP PANEL", color: RED),
        Chip(text: "100% CLIENT-SIDE", color: GREEN),
    ]
    var chipX = wmX
    let chipY: CGFloat = 318
    let chipH: CGFloat = 34
    for chip in chips {
        let tw = textWidth(chip.text, font: "AvenirNext-DemiBold", size: 12.5, tracking: 0.7)
        let cw = tw + 42
        fillRounded(ctx, chipX, chipY, cw, chipH, 8, 0x0D1625)
        strokeRounded(ctx, chipX, chipY, cw, chipH, 8, 0x243650, 1.2)
        ctx.setFillColor(color(chip.color))
        ctx.fill(rc(chipX + 13, chipY + 12, 9, 9))
        drawText(ctx, chip.text, x: chipX + 30, y: chipY + 9, font: "AvenirNext-DemiBold", size: 12.5, hex: 0xDDE5F0, tracking: 0.7)
        chipX += cw + 10
    }

    // Footer line
    ctx.setFillColor(color(0xFFFFFF, 0.07))
    ctx.fill(rc(wmX, 384, 704, 1))
    drawText(ctx, "CLIENT-SIDE  ·  NO PACKETS  ·  NO SERVER MOD", x: wmX, y: 400, font: "Menlo-Regular", size: 12.5, hex: 0x93A0B4, tracking: 0.4)
    drawText(ctx, "OPEN SOURCE  ·  MIT LICENSE", x: 1200, y: 400, font: "Menlo-Bold", size: 12, hex: 0x7E8896, tracking: 1.0, align: .right)

    savePNG(ctx, path: "docs/banner.png")
}


renderBanner()

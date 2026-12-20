#!/usr/bin/env swift
//
//  make-app-icon.swift
//
//  Renders the app icon into Screen And Steps/Assets.xcassets/AppIcon.appiconset.
//  A podium of three bumper plates on the steel-ink ground: green for steps, blue for
//  screen time, the tall yellow one in the middle wearing the crown.
//
//  Usage (from packages/ios):  swift Scripts/make-app-icon.swift
//

import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

// MARK: - Palette (mirrors Theme.swift)

func rgb(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(srgbRed: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255, alpha: a)
}

let groundTop: UInt32 = 0x1C2D3E
let groundBottom: UInt32 = 0x0E1822
let yellow: UInt32 = 0xF4B400
let steps: UInt32 = 0x23924F
let screen: UInt32 = 0x2456C8

enum Variant { case light, dark, tinted }

// MARK: - Drawing

let space = CGColorSpace(name: CGColorSpace.sRGB)!

func linear(_ ctx: CGContext, _ colors: [CGColor], from: CGPoint, to: CGPoint, locations: [CGFloat]? = nil) {
    let g = CGGradient(colorsSpace: space, colors: colors as CFArray, locations: locations)!
    ctx.drawLinearGradient(g, start: from, end: to, options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
}

func rounded(_ rect: CGRect, radius: CGFloat) -> CGPath {
    CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil)
}

/// Fills `path` with a flat color, then shades it like a plate lit from the upper left.
func shaded(_ ctx: CGContext, _ path: CGPath, _ color: CGColor, rect: CGRect, shadow: Bool) {
    if shadow {
        ctx.saveGState()
        ctx.setShadow(offset: CGSize(width: 6, height: -12), blur: 28, color: rgb(0x000000, 0.45))
        ctx.addPath(path)
        ctx.setFillColor(color)
        ctx.fillPath()
        ctx.restoreGState()
    }
    ctx.saveGState()
    ctx.addPath(path)
    ctx.clip()
    ctx.setFillColor(color)
    ctx.fill(rect.union(path.boundingBoxOfPath))
    // Vertical falloff (CG origin is bottom-left).
    linear(ctx, [rgb(0xFFFFFF, 0.18), rgb(0xFFFFFF, 0), rgb(0x000000, 0.20)],
           from: CGPoint(x: 0, y: rect.maxY), to: CGPoint(x: 0, y: rect.minY), locations: [0, 0.4, 1])
    // Edge: a narrow highlight on the left face, a shadow on the right.
    linear(ctx, [rgb(0xFFFFFF, 0.18), rgb(0xFFFFFF, 0), rgb(0x000000, 0), rgb(0x000000, 0.24)],
           from: CGPoint(x: rect.minX, y: 0), to: CGPoint(x: rect.maxX, y: 0), locations: [0, 0.22, 0.72, 1])
    ctx.restoreGState()
}

/// The crown from the app (SF Symbols' crown.fill, redrawn): a band with three points,
/// each tipped with a ball. `rect` is the crown's bounding box.
func crown(in rect: CGRect) -> CGPath {
    let p = CGMutablePath()
    let w = rect.width, h = rect.height, x = rect.minX, y = rect.minY
    let band = h * 0.22
    let ball = w * 0.085
    let tipY = y + h - ball * 1.6
    // Body: bottom band corners up to the three tips and the two valleys between them.
    p.move(to: CGPoint(x: x + w * 0.06, y: y + band))
    p.addLine(to: CGPoint(x: x + w * 0.02, y: tipY - h * 0.04))
    p.addLine(to: CGPoint(x: x + w * 0.30, y: y + h * 0.48))
    p.addLine(to: CGPoint(x: x + w * 0.50, y: tipY + h * 0.02))
    p.addLine(to: CGPoint(x: x + w * 0.70, y: y + h * 0.48))
    p.addLine(to: CGPoint(x: x + w * 0.98, y: tipY - h * 0.04))
    p.addLine(to: CGPoint(x: x + w * 0.94, y: y + band))
    p.closeSubpath()
    // Band.
    p.addPath(rounded(CGRect(x: x + w * 0.06, y: y, width: w * 0.88, height: band * 0.82), radius: band * 0.3))
    // Balls on the tips.
    for (tx, ty) in [(0.02, tipY - h * 0.04), (0.50, tipY + h * 0.02), (0.98, tipY - h * 0.04)] {
        p.addEllipse(in: CGRect(x: x + w * tx - ball, y: ty - ball * 0.4, width: ball * 2, height: ball * 2))
    }
    return p
}

/// Draws the artwork into a 1024-point square.
func drawArtwork(_ ctx: CGContext, variant: Variant) {
    let size: CGFloat = 1024

    if variant == .light {
        linear(ctx, [rgb(groundTop), rgb(groundBottom)],
               from: CGPoint(x: 0, y: size), to: CGPoint(x: 0, y: 0))
        // A faint chalk haze behind the winner.
        let haze = CGGradient(colorsSpace: space, colors: [rgb(0xEEF1EE, 0.11), rgb(0xEEF1EE, 0)] as CFArray, locations: nil)!
        ctx.drawRadialGradient(haze, startCenter: CGPoint(x: 512, y: 560), startRadius: 0,
                               endCenter: CGPoint(x: 512, y: 560), endRadius: 520, options: [])
    } else if variant == .tinted {
        ctx.setFillColor(rgb(0x000000))
        ctx.fill(CGRect(x: 0, y: 0, width: size, height: size))
    }

    func color(_ hex: UInt32, tint: UInt32) -> CGColor {
        // Tinted icons are grayscale: the winner brightest.
        variant == .tinted ? rgb(tint) : rgb(hex)
    }
    let shadow = variant != .tinted

    // Podium, left to right: 2nd (steps green), 1st (yellow), 3rd (screen blue).
    let width: CGFloat = 196, gap: CGFloat = 16, base: CGFloat = 168
    let heights: [CGFloat] = [330, 456, 238]
    let colors = [color(steps, tint: 0xC4C4C4), color(yellow, tint: 0xFFFFFF), color(screen, tint: 0x9A9A9A)]
    let left = (size - (width * 3 + gap * 2)) / 2
    // The winner goes last, so its shadow falls on its neighbours.
    for i in [0, 2, 1] {
        let r = CGRect(x: left + CGFloat(i) * (width + gap), y: base, width: width, height: heights[i])
        shaded(ctx, rounded(r, radius: 28), colors[i], rect: r, shadow: shadow)
    }

    // The crown, floating over the winner.
    let crownRect = CGRect(x: 512 - 136, y: base + heights[1] + 44, width: 272, height: 196)
    shaded(ctx, crown(in: crownRect), color(yellow, tint: 0xFFFFFF), rect: crownRect, shadow: shadow)
}

// MARK: - Output

func makeContext(_ px: Int) -> CGContext {
    CGContext(data: nil, width: px, height: px, bitsPerComponent: 8, bytesPerRow: 0, space: space,
              bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
}

func write(_ image: CGImage, _ url: URL) {
    let dest = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(dest, image, nil)
    precondition(CGImageDestinationFinalize(dest), "could not write \(url.path)")
}

/// iOS: full-bleed square; the system applies the mask.
func iosIcon(_ variant: Variant) -> CGImage {
    let ctx = makeContext(1024)
    ctx.interpolationQuality = .high
    drawArtwork(ctx, variant: variant)
    return ctx.makeImage()!
}

let out = URL(fileURLWithPath: CommandLine.arguments.count > 1
    ? CommandLine.arguments[1]
    : "Screen And Steps/Assets.xcassets/AppIcon.appiconset")

write(iosIcon(.light), out.appendingPathComponent("AppIcon.png"))
write(iosIcon(.dark), out.appendingPathComponent("AppIcon-Dark.png"))
write(iosIcon(.tinted), out.appendingPathComponent("AppIcon-Tinted.png"))
print("Wrote icons to \(out.path)")

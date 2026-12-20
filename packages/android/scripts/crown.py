"""The crown as an SVG path in a 24x24 box: the same shape as the iOS app icon's crown
(packages/ios/Scripts/make-app-icon.swift). Prints the path; used by Crown.kt, ic_crown.xml and the
launcher icon script."""


def crown(x, y, w, h, flip_height=None):
    """Path for a crown whose bounding box is (x, y, w, h), y measured downward."""
    band = h * 0.22
    ball = w * 0.085
    bottom = y + h

    def P(fx, up):  # fx: fraction of width; up: distance above the bottom edge
        return (x + w * fx, bottom - up)

    tip = h - ball * 1.6
    pts = [P(0.06, band), P(0.02, tip - h * 0.04), P(0.30, h * 0.48), P(0.50, tip + h * 0.02),
           P(0.70, h * 0.48), P(0.98, tip - h * 0.04), P(0.94, band)]
    f = lambda v: f"{v:.3f}".rstrip("0").rstrip(".")
    d = "M" + " L".join(f"{f(px)},{f(py)}" for px, py in pts) + " Z"
    # Band: a rounded rectangle along the bottom.
    bx, bw, bh, r = x + w * 0.06, w * 0.88, band * 0.82, band * 0.3
    by = bottom - bh
    d += (f" M{f(bx + r)},{f(by)} H{f(bx + bw - r)} A{f(r)},{f(r)} 0 0 1 {f(bx + bw)},{f(by + r)}"
          f" V{f(by + bh - r)} A{f(r)},{f(r)} 0 0 1 {f(bx + bw - r)},{f(by + bh)} H{f(bx + r)}"
          f" A{f(r)},{f(r)} 0 0 1 {f(bx)},{f(by + bh - r)} V{f(by + r)} A{f(r)},{f(r)} 0 0 1 {f(bx + r)},{f(by)} Z")
    # Balls on the three tips.
    for fx, up in [(0.02, tip - h * 0.04), (0.50, tip + h * 0.02), (0.98, tip - h * 0.04)]:
        cx, cy = x + w * fx, bottom - (up + ball * 0.6)
        d += (f" M{f(cx - ball)},{f(cy)} A{f(ball)},{f(ball)} 0 1 1 {f(cx + ball)},{f(cy)}"
              f" A{f(ball)},{f(ball)} 0 1 1 {f(cx - ball)},{f(cy)} Z")
    return d


if __name__ == "__main__":
    print(crown(2.2, 3.6, 19.6, 15.2))

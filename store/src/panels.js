// The store screenshots: what each frame says and which capture it shows.
// Crop boxes are in capture pixels: the card to lift out of the screen and magnify.
// Each frame stands the phone in front of one bumper plate. plateRise: how far the plate's top
// shows above the phone, in iOS canvas pixels.

const platforms = {
  ios: {
    width: 1320,
    height: 2868,
    capture: { width: 1320, height: 2868 },
    frame: "iphone",
  },
  android: {
    width: 1440,
    height: 2560,
    capture: { width: 1080, height: 2400 },
    frame: "pixel",
  },
};

const panels = [
  {
    name: "01-today",
    shot: "today",
    plate: "yellow",
    plateRise: 73,
    title: "Less screen.\nMore steps.",
    body: "Steps earn points. Screen time costs them.",
    pop: {
      ios: [{ x: 60, y: 1714, w: 1200, h: 421, r: 66 }],
      android: [{ x: 53, y: 1285, w: 974, h: 359, r: 59 }],
    },
  },
  {
    name: "02-leaderboard",
    shot: "board",
    plate: "ink",
    plateRise: 30,
    title: "Race your friends for the crown.",
    body: "Lead every one of them over the last 7 days and it’s yours.",
  },
  {
    name: "03-points",
    shot: "rules",
    plate: "green",
    plateRise: 58,
    title: "1 hour less screen = 2,000 steps.",
    body: "+1 point per 100 steps. ±1 per 3 minutes under or over a 4‑hour par.",
    pop: {
      ios: [
        { x: 60, y: 814, w: 1200, h: 298, r: 72, dx: -0.035 },
        { x: 60, y: 1180, w: 1200, h: 455, r: 72, dx: 0.035 },
      ],
      android: [
        { x: 53, y: 562, w: 974, h: 244, r: 64, dx: -0.035 },
        { x: 53, y: 883, w: 974, h: 369, r: 64, dx: 0.035 },
      ],
    },
  },
  {
    name: "04-widgets",
    shot: "home",
    plate: "blue",
    plateRise: 15,
    title: { ios: "Your rank on your Home Screen.", android: "Your rank on your home screen." },
    body: "Widgets show where you stand without opening the app.",
    pop: {
      ios: [{ x: 94, y: 285, w: 1132, h: 526, r: 80, dy: 0.012 }],
      android: [{ x: 51, y: 967, w: 978, h: 550, r: 80 }],
    },
  },
  {
    name: "05-friend-week",
    shot: "person",
    plate: "ink",
    plateRise: 44,
    title: "See every friend’s week.",
    body: "Steps, screen time and points, day by day.",
    pop: {
      ios: [{ x: 60, y: 1620, w: 1200, h: 648, r: 66 }],
      android: [{ x: 53, y: 1226, w: 974, h: 567, r: 59 }],
    },
  },
  {
    name: "06-invite",
    shot: "friends",
    plate: "yellow",
    plateRise: 30,
    title: "Add friends with one code.",
    // No other platform's name: App Store Review Guideline 2.3.10 rejects it in metadata.
    body: "Send a link or let them scan it. Friends on any phone can join.",
    pop: {
      ios: [{ x: 60, y: 480, w: 1200, h: 666, r: 84 }],
      android: [{ x: 53, y: 341, w: 974, h: 560, r: 74 }],
    },
  },
];

globalThis.STORE = { platforms, panels };

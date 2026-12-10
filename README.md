# PartForge Camera

The phone half of PartForge's photo scanner. The phone sits in a printed holder, pointing
straight down at the printed scan board. You turn the part between photos; the board and the
phone stay put. Each photo goes over the home Wi-Fi to PartForge on the tablet, which checks it,
says if it needs taking again, and builds the part from the photos.

## Using it

1. On the tablet, open PartForge and tap **Scan**. It shows a QR code.
2. Open PartForge Camera on the phone and point it at the code. The phone connects.
3. The phone asks for each photo in turn: **top, bottom, left side and right side** are needed,
   and it won't finish without all four. Front and back are extra, for parts with something
   sticking up.
4. When the tablet says all four are good, tap **Build** on the tablet.

Both devices must be on the same Wi-Fi. Photos only ever go to a private address on that network,
using the one-time key in the tablet's code.

## Building

Every push to `main` runs the tests, lint and a signed release build on GitHub Actions and
publishes `PartForgeCamera-v1.0.N.apk` as a release. The app checks the latest release and offers
to update itself. The signing key in `keystore/` is permanent so updates install over each other.

`Link.kt` must stay the same as `Link.kt` in PartForge's scan module; it is how the two talk.

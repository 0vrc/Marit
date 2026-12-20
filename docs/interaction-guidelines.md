# Interaction guidelines

## Map gestures

| Gesture | Result |
|---|---|
| Drag | Moves the map under the crosshair |
| Pinch | Zooms around the fingers |
| Double tap | Zooms in around the tap |
| Two-finger twist | Rotates. Snaps to north within 7° |
| Tap | Moves the crosshair to that point. A tap on a saved marker selects it |
| Long press | Selects the point and opens the panel |
| Tap on compass | Turns the map to north |

Tilt is off. It makes selection less exact and adds nothing here.

The crosshair is always the selected point. There is never a second, separate selection to explain.

Phones have no hover. With a mouse or stylus, hovering previews the time under the pointer without selecting. This is an extra and nothing depends on it.

## Haptics

Use one light tick when the zone under the crosshair changes, and one when a place is saved. Zone ticks come at most twice a second. Haptics follow the system setting.

## Motion

| Change | Duration | Style |
|---|---|---|
| Press feedback | 100 ms | Fade |
| Panel open or close | None | At once. A slide resized the map on every frame and stuttered (measured 2026-12-20) |
| Tab change | 150 ms | Cross-fade |
| Camera to a search result | 600 to 1,200 ms by distance | Ease in and out. Any touch cancels it |
| Offline chip | 200 ms | Fade |
| Theme change | None | At once |
| GPS marker pulse | 2,000 ms | Only while searching. Stops on a fix |
| Clock digits | None | Digits change at once |

Motion never delays input. No springs, blur or particles.

When the system animation scale is off, replace movement with a short fade, jump the camera, and stop the pulse. MapLibre does not read that setting for us, so the map host must check it.

## Feedback

- Deleting a saved place takes effect at once and offers **Undo** for 5 seconds.
- Deleting a region or all data asks first, because it cannot be undone without a new download.
- Errors say what happened and what to do. They never show a code alone.
- A download in progress never blocks the rest of the app.

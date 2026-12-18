# Spike S5: does the location button work and suit the design?

**Answer.** Yes. On API 37 the system draws the button and grants precise location for the session. On API 26 the library draws its own copy of the button and asks with the normal permission prompt. Both returned a location fix, in debug and in release. The button takes the app's orange, and the round icon-only form fits "locate me" on the map.

Run on 2026-12-19, on the `Pixel_8` (API 37) and `API_26` emulators, with positions set with `adb emu geo fix`. The throwaway code is on the local branch `spike/s5-location`.

## Setup that worked

- `androidx.core.locationbutton:locationbutton-compose:1.0.0-alpha01` from Google's Maven. It pulls in `locationbutton` at the same version.
- The manifest needs three permissions: `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, and **`USE_LOCATION_BUTTON`**. The library does not add the last one. Without it, API 37 refuses to bind `com.android.systemui/.locationbutton.LocationButtonRenderService`. The library then calls `onError` with "Unable to bind location button service", and the button never appears. `USE_LOCATION_BUTTON` is a normal permission, so it needs no prompt.
- `LocationButton(modifier, …, textType, onError, onPermissionResult)`. Below API 37, the library shows its own Compose copy and asks for `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` itself.
- **Give the button a fixed size.** On API 37 it is drawn in a `SurfaceView`. Without a size it filled the whole column, until the system clamped its height to 136 dp. `Modifier.size(56.dp)` gives a round icon button. `Modifier.height(56.dp).width(240.dp)` gives a button with a label.
- After a grant, `LocationManagerCompat.getCurrentLocation` with the GPS provider returned the fix on both API levels.
- Colours come from `MaterialTheme` by default. `backgroundColor` is `primary` and the icon is `onPrimary`, which matches the rule that orange is for actions.

## Results

| Check | API 37 | API 26 |
|---|---|---|
| Button drawn by | System UI, remotely | The library, in Compose |
| First tap | System sheet: "Allow MariTime to access precise location when you choose to share it?" | Standard prompt: "Allow MariTime to access this device's location?" |
| Allow | `onPermissionResult(true)`, fix in 3.9 to 4.2 s | `onPermissionResult(true)`, fix at once |
| Don't allow | `onPermissionResult(false)` | `onPermissionResult(false)` |
| Tap again after refusing | Sheet shows again | Prompt shows again |
| Tap again while the grant lasts | `true` at once, no sheet | `true` at once |
| Grant after the app closes | Gone within 30 s. The flags show `ONE_TIME` | Permanent, as before Android 11 |
| Tap after the grant lapsed | Sheet shows again | Not applicable |
| Back pressed on the sheet | No callback at all | Not tested |
| Release build with R8 | Works, no crash | Works, no crash |
| APK size added | About 0.22 MB (1.19 MB to 1.41 MB, release) | Same APK |
| New lint warnings | None | None |

## What this changes for task 7.1

- Add `USE_LOCATION_BUTTON` to the manifest.
- Never wait for the button's result. Pressing Back on the system sheet sends nothing, so the map must stay usable.
- On API 37 the grant ends when the app closes. Each session's first tap shows the system sheet again. "Locate me" must not assume an earlier grant.
- `getCurrentLocation` can return a recent cached fix. A second tap soon after a move returned the old position in 5 ms. Show the fix's age, which POS-1 and `docs/ui-specification.md` already require.
- Handle `onError` by showing the same button through the fallback path, or a plain "Location unavailable" state. The spike only saw it fail when the permission was missing.

## Not yet verified

- The ordinary precise location request, used by the Position screen under ADR 0007, in an app that targets API 37. Not tested here.
- A real phone. Only emulators were used.
- TalkBack. The fallback's label is exposed as text, and the icon has no description, so the visible text is what TalkBack reads. Icon-only mode was not checked with TalkBack on either API level.
- Large font scales and right-to-left layouts.

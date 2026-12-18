# Product vision

MariTime is a native Android app for exploring time and place on a world map. You point at anywhere on Earth and see its local time, time zone and daylight, with or without a connection.

The name is temporary. Another seafarer app called "Maritime Zone" is already on Google Play. See risk R1 in [risks.md](risks.md).

## Who it serves

| Audience | What they need | What MariTime gives them |
|---|---|---|
| Seafarers and maritime professionals | Ship's time, UTC and home time side by side, far from any network | Offline time engine, operational time, position panel |
| Recreational mariners | Position, daylight and twilight for a passage | GPS panel, nautical twilight, downloadable port areas |
| Travelers and people working overseas | The time here and the time at home | World clock, difference from device time |
| Families and friends abroad | Whether now is a good time to call | Saved places with the local time and day |

When these groups conflict, design for the seafarer with no signal. An app that works for that person works for the others.

## What the app must be

- **Honest.** If the zone is an estimate, the screen says so. The app never invents a time, a position or map coverage.
- **Offline first.** Time, clocks, search, sun times, position and the overview map work from first launch with no network.
- **Calm.** It reads like an instrument. One accent colour, few controls, large numerals.
- **Private.** No account, advertising or analytics. GPS coordinates stay on the device.

## What the app is not

- It is not a navigation aid. It has no charts, depths or hazards, and must not be used for navigation. The app and the store listing both say this.
- It is not an AIS viewer at launch.
- It is not a certified speed or position instrument.

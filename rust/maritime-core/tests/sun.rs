//! Checked against the US Naval Observatory, Astronomical Applications Department, read on 2026-12-20:
//! the yearly tables at https://aa.usno.navy.mil/data/RS_OneYear, and the one-day service for solar noon.

use maritime_core::{Coordinate, HorizonDay, Rules, SunDay};

fn day(latitude: f64, longitude: f64, zone: &str, noon: &str) -> SunDay {
    let at: jiff::Timestamp = noon.parse().unwrap();
    Rules::bundled().sun_day(Coordinate::new(latitude, longitude).unwrap(), zone, at.as_second()).unwrap()
}

fn unix(day: &SunDay, hhmm: &str) -> i64 {
    let (h, m) = hhmm.split_once(':').unwrap();
    day.start_unix_seconds + h.parse::<i64>().unwrap() * 3600 + m.parse::<i64>().unwrap() * 60
}

/// The almanac rounds to whole minutes, so half a minute is the best possible agreement.
fn assert_close(what: &str, day: &SunDay, actual: &[i64], almanac: &str) {
    let [actual] = actual else { panic!("{what}: expected one time, got {actual:?}") };
    let difference = actual - unix(day, almanac);
    assert!(difference.abs() <= 40, "{what}: {difference} s from the almanac's {almanac}");
}

fn assert_crosses(what: &str, day: &SunDay, horizon: &HorizonDay, rise: &str, set: &str) {
    let HorizonDay::Crosses { rises, sets } = horizon else { panic!("{what}: {horizon:?}") };
    assert_close(&format!("{what} rise"), day, rises, rise);
    assert_close(&format!("{what} set"), day, sets, set);
}

#[test]
fn cities_match_the_almanac() {
    #[rustfmt::skip]
    let cities = [
        // place, latitude, longitude, zone, noon, sun, civil, nautical, astronomical, solar noon
        ("Manila", 14.6, 120.98, "Asia/Manila", "2026-06-21T04:00Z", ("05:28", "18:28"), ("05:04", "18:51"), ("04:37", "19:19"), ("04:08", "19:48"), "11:58"),
        ("London", 51.5, -0.12, "Europe/London", "2026-12-21T12:00Z", ("08:04", "15:53"), ("07:23", "16:34"), ("06:40", "17:17"), ("05:59", "17:58"), "11:59"),
        // The table is in standard time, so a fixed zone stands in for America/New_York.
        ("New York", 40.71, -74.01, "Etc/GMT+5", "2026-03-20T17:00Z", ("05:59", "18:08"), ("05:32", "18:36"), ("05:00", "19:08"), ("04:28", "19:40"), "12:03"),
        ("Sydney", -33.87, 151.21, "Australia/Sydney", "2026-12-21T01:00Z", ("05:41", "20:05"), ("05:11", "20:35"), ("04:36", "21:10"), ("03:56", "21:50"), "12:53"),
        ("Quito", -0.18, -78.47, "America/Guayaquil", "2026-09-23T17:00Z", ("06:03", "18:09"), ("05:42", "18:30"), ("05:18", "18:54"), ("04:54", "19:18"), "12:06"),
        ("Reykjavik", 64.15, -21.94, "Atlantic/Reykjavik", "2026-12-21T12:00Z", ("11:22", "15:29"), ("10:03", "16:49"), ("08:54", "17:58"), ("07:54", "18:58"), "13:26"),
        ("Kathmandu", 27.72, 85.32, "Asia/Kathmandu", "2026-01-15T06:15Z", ("06:56", "17:31"), ("06:31", "17:56"), ("06:02", "18:24"), ("05:34", "18:53"), "12:13"),
    ];
    for (place, latitude, longitude, zone, noon, sun, civil, nautical, astronomical, solar_noon) in cities {
        let day = day(latitude, longitude, zone, noon);
        assert_crosses(&format!("{place} sun"), &day, &day.sunrise_sunset, sun.0, sun.1);
        assert_crosses(&format!("{place} civil"), &day, &day.civil, civil.0, civil.1);
        assert_crosses(&format!("{place} nautical"), &day, &day.nautical, nautical.0, nautical.1);
        assert_crosses(&format!("{place} astronomical"), &day, &day.astronomical, astronomical.0, astronomical.1);
        assert_close(&format!("{place} solar noon"), &day, &day.solar_noons, solar_noon);
    }
}

#[test]
fn longyearbyen_has_polar_day_and_polar_night() {
    let june = day(78.22, 15.64, "Arctic/Longyearbyen", "2026-06-21T10:00Z");
    for horizon in [&june.sunrise_sunset, &june.civil, &june.nautical, &june.astronomical] {
        assert_eq!(*horizon, HorizonDay::AlwaysAbove);
    }

    let december = day(78.22, 15.64, "Arctic/Longyearbyen", "2026-12-21T11:00Z");
    assert_eq!(december.sunrise_sunset, HorizonDay::AlwaysBelow);
    assert_eq!(december.civil, HorizonDay::AlwaysBelow);
    assert_crosses("nautical", &december, &december.nautical, "10:58", "12:53");
    assert_crosses("astronomical", &december, &december.astronomical, "07:37", "16:14");
}

#[test]
fn the_poles_have_one_state_for_the_whole_day() {
    assert_eq!(day(90.0, 0.0, "Etc/GMT", "2026-06-21T12:00Z").sunrise_sunset, HorizonDay::AlwaysAbove);
    assert_eq!(day(-90.0, 0.0, "Antarctica/McMurdo", "2026-06-21T00:00Z").astronomical, HorizonDay::AlwaysBelow);
}

#[test]
fn a_day_with_a_clock_change_is_23_hours_long() {
    let london = day(51.5, -0.12, "Europe/London", "2026-03-29T12:00Z");
    assert_eq!(london.end_unix_seconds - london.start_unix_seconds, 23 * 3600);
}

#[test]
fn every_day_of_a_year_is_consistent_at_the_edge_of_polar_day() {
    // Tromsø has days with two sunsets, or a sunset and no sunrise, so the events must still alternate.
    let start: jiff::Timestamp = "2026-01-01T11:00Z".parse().unwrap();
    let rules = Rules::bundled();
    let tromso = Coordinate::new(69.65, 18.96).unwrap();
    let mut unusual = 0;
    let mut above: Option<bool> = None;
    for n in 0..365 {
        let day = rules.sun_day(tromso, "Europe/Oslo", start.as_second() + n * 86_400).unwrap();
        match &day.sunrise_sunset {
            HorizonDay::AlwaysAbove => assert!(above.replace(true).is_none_or(|a| a), "day {n}"),
            HorizonDay::AlwaysBelow => assert!(!above.replace(false).unwrap_or(false), "day {n}"),
            HorizonDay::Crosses { rises, sets } => {
                unusual += usize::from(rises.len() != 1 || sets.len() != 1);
                let mut events: Vec<_> = rises.iter().map(|t| (t, true)).chain(sets.iter().map(|t| (t, false))).collect();
                events.sort();
                for (time, rise) in events {
                    assert!((day.start_unix_seconds..day.end_unix_seconds).contains(time), "day {n}");
                    assert!(above.is_none_or(|a| a != rise), "day {n}: two of the same in a row");
                    above = Some(rise);
                }
            }
        }
    }
    assert!(unusual > 0, "the year should include a day without exactly one sunrise and one sunset");
}

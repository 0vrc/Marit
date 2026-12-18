use std::path::{Path, PathBuf};

use maritime_core::{
    LocalDateTime, LocalTimeResolution, Rules, RulesSource, ZoneError, ZoneSnapshot, data_versions,
};

const JUNE_15_2026_NOON_UTC: i64 = 1_781_524_800;

fn snapshot(zone: &str, at: i64) -> ZoneSnapshot {
    Rules::bundled().snapshot(zone, at).unwrap()
}

fn local(year: i16, month: i8, day: i8, hour: i8, minute: i8) -> LocalDateTime {
    LocalDateTime { year, month, day, hour, minute, second: 0 }
}

#[test]
fn manila_is_utc_plus_8_without_dst() {
    assert_eq!(
        snapshot("Asia/Manila", JUNE_15_2026_NOON_UTC),
        ZoneSnapshot { offset_seconds: 28800, abbreviation: "PST".into(), is_dst: false, valid_until_unix_seconds: None }
    );
}

#[test]
fn nepal_is_utc_plus_5_45() {
    let s = snapshot("Asia/Kathmandu", JUNE_15_2026_NOON_UTC);
    assert_eq!((s.offset_seconds, s.is_dst, s.valid_until_unix_seconds), (20700, false, None));
}

// northamerica, Rule Cuba: Nov Sun>=1 0:00s moves from 2012-2025 to 2027-max, so 2026 has no November change.
// NEWS 2026f: "Cuba will not fall back to -05 on 2026-11-01 and instead plans to maintain -04 through 2027-11-07."
#[test]
fn cuba_stays_on_utc_minus_4_until_7_november_2027() {
    let s = snapshot("America/Havana", 1_797_336_000);
    assert_eq!(
        (s.offset_seconds, s.is_dst, s.valid_until_unix_seconds),
        (-14400, true, Some(1_825_563_600))
    );
}

// australasia, Rule LH: 2008-max Apr Sun>=1 2:00 to 10:30, Oct Sun>=1 2:00 to 11:00 (zone standard offset 10:30).
#[test]
fn lord_howe_shifts_30_minutes_in_april_and_october_2026() {
    let january = snapshot("Australia/Lord_Howe", 1_768_435_200);
    assert_eq!((january.offset_seconds, january.is_dst, january.valid_until_unix_seconds), (39600, true, Some(1_775_314_800)));
    let june = snapshot("Australia/Lord_Howe", JUNE_15_2026_NOON_UTC);
    assert_eq!((june.offset_seconds, june.is_dst, june.valid_until_unix_seconds), (37800, false, Some(1_791_041_400)));
}

// australasia, Rule Chatham: 2007-max Sep lastSun 2:45s to +1:00, 2008-max Apr Sun>=1 2:45s to 0; standard offset 12:45.
#[test]
fn chatham_is_12_45_in_winter_and_13_45_in_summer() {
    let july = snapshot("Pacific/Chatham", 1_784_073_600);
    assert_eq!((july.offset_seconds, july.is_dst, july.valid_until_unix_seconds), (45900, false, Some(1_790_431_200)));
    let december = snapshot("Pacific/Chatham", 1_797_292_800);
    assert_eq!((december.offset_seconds, december.is_dst, december.valid_until_unix_seconds), (49500, true, Some(1_806_760_800)));
}

#[test]
fn local_date_differs_by_one_day_across_the_antimeridian() {
    let east = snapshot("Etc/GMT-12", JUNE_15_2026_NOON_UTC).offset_seconds;
    let west = snapshot("Etc/GMT+12", JUNE_15_2026_NOON_UTC).offset_seconds;
    assert_eq!((east, west), (43200, -43200));
    let day = |offset: i32| (JUNE_15_2026_NOON_UTC + i64::from(offset)).div_euclid(86400);
    assert_eq!((day(east), day(west)), (20620, 20619), "days since 1970-01-01: 16 June and 15 June 2026");
}

// northamerica, Rule US: 2007-max Mar Sun>=8 2:00 and Nov Sun>=1 2:00; 8 March and 1 November 2026 are Sundays.
#[test]
fn new_york_spring_forward_skips_02_30() {
    assert_eq!(
        Rules::bundled().local_to_utc("America/New_York", local(2026, 3, 8, 2, 30)),
        Ok(LocalTimeResolution::Skipped)
    );
}

#[test]
fn new_york_fall_back_repeats_01_30() {
    assert_eq!(
        Rules::bundled().local_to_utc("America/New_York", local(2026, 11, 1, 1, 30)),
        Ok(LocalTimeResolution::Repeated { earlier_unix_seconds: 1_793_511_000, later_unix_seconds: 1_793_514_600 })
    );
}

#[test]
fn new_york_ordinary_local_time_is_unique() {
    assert_eq!(
        Rules::bundled().local_to_utc("America/New_York", local(2026, 6, 15, 12, 0)),
        Ok(LocalTimeResolution::Unique { unix_seconds: 1_781_539_200 })
    );
}

#[test]
fn invalid_calendar_values_and_unknown_zones_are_errors() {
    let rules = Rules::bundled();
    assert_eq!(rules.local_to_utc("America/New_York", local(2026, 13, 1, 0, 0)), Err(ZoneError::InvalidLocalDateTime));
    assert_eq!(rules.local_to_utc("America/New_York", local(2026, 2, 30, 0, 0)), Err(ZoneError::InvalidLocalDateTime));
    assert_eq!(
        rules.snapshot("Mars/Olympus_Mons", 0),
        Err(ZoneError::UnknownZone { name: "Mars/Olympus_Mons".into() })
    );
    assert_eq!(
        rules.local_to_utc("Mars/Olympus_Mons", local(2026, 1, 1, 0, 0)),
        Err(ZoneError::UnknownZone { name: "Mars/Olympus_Mons".into() })
    );
}

#[test]
fn bundled_rules_report_the_bundled_release() {
    let rules = Rules::bundled();
    assert_eq!((rules.version(), rules.source()), ("2026f", &RulesSource::Bundled));
}

/// A one-zone Android `tzdata` file built from jiff's bundled TZif data for Asia/Manila.
fn write_tzdata(dir: &str, name: &str, version: &str) -> PathBuf {
    let dir = Path::new(env!("CARGO_TARGET_TMPDIR")).join(dir);
    std::fs::create_dir_all(&dir).unwrap();
    let (_, tzif) = jiff_tzdb::get("Asia/Manila").unwrap();
    let (index_offset, data_offset) = (24u32, 24u32 + 52);
    let mut file = Vec::new();
    file.extend_from_slice(b"tzdata");
    file.extend_from_slice(version.as_bytes());
    file.push(0);
    for n in [index_offset, data_offset, data_offset + tzif.len() as u32] {
        file.extend_from_slice(&n.to_be_bytes());
    }
    let mut entry = [0u8; 52];
    entry[..11].copy_from_slice(b"Asia/Manila");
    entry[44..48].copy_from_slice(&(tzif.len() as u32).to_be_bytes());
    file.extend_from_slice(&entry);
    file.extend_from_slice(tzif);
    let path = dir.join(name);
    std::fs::write(&path, file).unwrap();
    path
}

#[test]
fn newer_device_rules_win_and_are_reported() {
    let newer = write_tzdata("newest", "newer", "2099a");
    let rules = Rules::newest(&[&newer]);
    assert_eq!((rules.version(), rules.source()), ("2099a", &RulesSource::File(newer)));
    assert_eq!(
        (data_versions(&rules).rules, data_versions(&rules).rules_from_device),
        ("2099a".to_string(), true)
    );
    assert_eq!(rules.snapshot("Asia/Manila", JUNE_15_2026_NOON_UTC).unwrap().offset_seconds, 28800);
    assert!(rules.zone_names_without_rules().contains(&"Asia/Tokyo".to_string()), "one-zone file lacks Tokyo");
}

#[test]
fn older_or_equal_device_rules_lose_to_bundled() {
    let older = write_tzdata("newest", "older", "2000a");
    let equal = write_tzdata("newest", "equal", "2026f");
    let rules = Rules::newest(&[&older, &equal]);
    assert_eq!((rules.version(), rules.source()), ("2026f", &RulesSource::Bundled));
}

#[test]
fn the_newest_of_several_device_files_wins() {
    let a = write_tzdata("newest", "a", "2027b");
    let b = write_tzdata("newest", "b", "2028a");
    let c = write_tzdata("newest", "c", "2027z");
    let rules = Rules::newest(&[&a, &b, &c]);
    assert_eq!((rules.version(), rules.source()), ("2028a", &RulesSource::File(b)));
}

#[test]
fn missing_and_invalid_files_fall_back_to_bundled() {
    let dir = Path::new(env!("CARGO_TARGET_TMPDIR")).join("invalid");
    std::fs::create_dir_all(&dir).unwrap();
    let garbage = dir.join("garbage");
    std::fs::write(&garbage, b"this is not a tzdata file at all").unwrap();
    let missing = dir.join("missing");
    let rules = Rules::newest(&[&missing, &garbage]);
    assert_eq!((rules.version(), rules.source()), ("2026f", &RulesSource::Bundled));
}

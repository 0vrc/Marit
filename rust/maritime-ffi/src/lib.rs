//! UniFFI exports only. Logic lives in `maritime-core`.

use std::path::Path;
use std::sync::LazyLock;

use maritime_core as core;

uniffi::setup_scaffolding!();

#[derive(Debug, uniffi::Error)]
pub enum CoordinateError {
    NotFinite,
    LatitudeOutOfRange { value: f64 },
    LongitudeOutOfRange { value: f64 },
}

impl std::fmt::Display for CoordinateError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::NotFinite => write!(f, "coordinate is not a finite number"),
            Self::LatitudeOutOfRange { value } => write!(f, "latitude {value} is outside -90 to 90"),
            Self::LongitudeOutOfRange { value } => write!(f, "longitude {value} is outside -180 to 180"),
        }
    }
}

impl std::error::Error for CoordinateError {}

impl From<core::CoordinateError> for CoordinateError {
    fn from(e: core::CoordinateError) -> Self {
        match e {
            core::CoordinateError::NotFinite => Self::NotFinite,
            core::CoordinateError::LatitudeOutOfRange { value } => Self::LatitudeOutOfRange { value },
            core::CoordinateError::LongitudeOutOfRange { value } => Self::LongitudeOutOfRange { value },
        }
    }
}

#[derive(Debug, PartialEq, uniffi::Enum)]
pub enum ZoneResolution {
    Land { zone: String },
    Overlapping { zones: Vec<String> },
    Nautical { zone: String, offset_seconds: i32 },
    Unresolved,
}

impl From<core::ZoneResolution> for ZoneResolution {
    fn from(r: core::ZoneResolution) -> Self {
        match r {
            core::ZoneResolution::Land { zone } => Self::Land { zone },
            core::ZoneResolution::Overlapping { zones } => Self::Overlapping { zones },
            core::ZoneResolution::Nautical { zone, offset_seconds } => Self::Nautical { zone, offset_seconds },
            core::ZoneResolution::Unresolved => Self::Unresolved,
        }
    }
}

/// The zone at a point. The first call loads the boundary data, so never call it on the main thread.
#[uniffi::export]
pub fn resolve_zone(latitude: f64, longitude: f64) -> Result<ZoneResolution, CoordinateError> {
    Ok(core::resolve_zone(core::Coordinate::new(latitude, longitude)?).into())
}

/// Android keeps its tzdata in different places by version. `Rules::newest` picks the newest of these and the bundled rules.
const ANDROID_TZDATA: [&str; 3] = [
    "/apex/com.android.tzdata/etc/tz/tzdata",
    "/data/misc/zoneinfo/current/tzdata",
    "/system/usr/share/zoneinfo/tzdata",
];

static RULES: LazyLock<core::Rules> = LazyLock::new(|| core::Rules::newest(&ANDROID_TZDATA.map(Path::new)));

#[derive(Debug, PartialEq, uniffi::Record)]
pub struct ZoneSnapshot {
    pub offset_seconds: i32,
    pub abbreviation: String,
    pub is_dst: bool,
    pub valid_until_unix_seconds: Option<i64>,
}

impl From<core::ZoneSnapshot> for ZoneSnapshot {
    fn from(s: core::ZoneSnapshot) -> Self {
        Self {
            offset_seconds: s.offset_seconds,
            abbreviation: s.abbreviation,
            is_dst: s.is_dst,
            valid_until_unix_seconds: s.valid_until_unix_seconds,
        }
    }
}

#[derive(Debug, PartialEq, uniffi::Record)]
pub struct LocalDateTime {
    pub year: i16,
    pub month: i8,
    pub day: i8,
    pub hour: i8,
    pub minute: i8,
    pub second: i8,
}

impl From<LocalDateTime> for core::LocalDateTime {
    fn from(l: LocalDateTime) -> Self {
        Self { year: l.year, month: l.month, day: l.day, hour: l.hour, minute: l.minute, second: l.second }
    }
}

#[derive(Debug, PartialEq, uniffi::Enum)]
pub enum LocalTimeResolution {
    Unique { unix_seconds: i64 },
    Repeated { earlier_unix_seconds: i64, later_unix_seconds: i64 },
    Skipped,
}

impl From<core::LocalTimeResolution> for LocalTimeResolution {
    fn from(r: core::LocalTimeResolution) -> Self {
        match r {
            core::LocalTimeResolution::Unique { unix_seconds } => Self::Unique { unix_seconds },
            core::LocalTimeResolution::Repeated { earlier_unix_seconds, later_unix_seconds } => {
                Self::Repeated { earlier_unix_seconds, later_unix_seconds }
            }
            core::LocalTimeResolution::Skipped => Self::Skipped,
        }
    }
}

#[derive(Debug, uniffi::Error)]
pub enum ZoneError {
    UnknownZone { name: String },
    InvalidLocalDateTime,
    TimestampOutOfRange,
}

impl std::fmt::Display for ZoneError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::UnknownZone { name } => write!(f, "unknown time zone {name}"),
            Self::InvalidLocalDateTime => write!(f, "not a valid calendar date and time"),
            Self::TimestampOutOfRange => write!(f, "time is outside the supported range"),
        }
    }
}

impl std::error::Error for ZoneError {}

impl From<core::ZoneError> for ZoneError {
    fn from(e: core::ZoneError) -> Self {
        match e {
            core::ZoneError::UnknownZone { name } => Self::UnknownZone { name },
            core::ZoneError::InvalidLocalDateTime => Self::InvalidLocalDateTime,
            core::ZoneError::TimestampOutOfRange => Self::TimestampOutOfRange,
        }
    }
}

#[derive(Debug, PartialEq, uniffi::Record)]
pub struct DataVersions {
    pub boundaries: String,
    pub rules: String,
    pub rules_from_device: bool,
}

/// Offset, abbreviation and next change for a zone at an instant. The first call loads the rules, so never call it on the main thread.
#[uniffi::export]
pub fn zone_snapshot(zone: String, at_unix_seconds: i64) -> Result<ZoneSnapshot, ZoneError> {
    Ok(RULES.snapshot(&zone, at_unix_seconds)?.into())
}

/// The instants a wall-clock time in a zone can mean. The first call loads the rules, so never call it on the main thread.
#[uniffi::export]
pub fn local_to_utc(zone: String, local: LocalDateTime) -> Result<LocalTimeResolution, ZoneError> {
    Ok(RULES.local_to_utc(&zone, local.into())?.into())
}

/// Where the sun is against one horizon during a day. A day can hold no, one or several crossings.
#[derive(Debug, PartialEq, uniffi::Enum)]
pub enum HorizonDay {
    AlwaysAbove,
    AlwaysBelow,
    Crosses { rises_unix_seconds: Vec<i64>, sets_unix_seconds: Vec<i64> },
}

impl From<core::HorizonDay> for HorizonDay {
    fn from(h: core::HorizonDay) -> Self {
        match h {
            core::HorizonDay::AlwaysAbove => Self::AlwaysAbove,
            core::HorizonDay::AlwaysBelow => Self::AlwaysBelow,
            core::HorizonDay::Crosses { rises, sets } => Self::Crosses { rises_unix_seconds: rises, sets_unix_seconds: sets },
        }
    }
}

#[derive(Debug, PartialEq, uniffi::Record)]
pub struct SunDay {
    pub start_unix_seconds: i64,
    pub end_unix_seconds: i64,
    pub solar_noons_unix_seconds: Vec<i64>,
    pub sunrise_sunset: HorizonDay,
    pub civil: HorizonDay,
    pub nautical: HorizonDay,
    pub astronomical: HorizonDay,
}

#[derive(Debug, uniffi::Error)]
pub enum SunError {
    InvalidCoordinate,
    UnknownZone { name: String },
    TimestampOutOfRange,
}

impl std::fmt::Display for SunError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::InvalidCoordinate => write!(f, "not a point on Earth"),
            Self::UnknownZone { name } => write!(f, "unknown time zone {name}"),
            Self::TimestampOutOfRange => write!(f, "time is outside the supported range"),
        }
    }
}

impl std::error::Error for SunError {}

/// Sun events for the calendar day that an instant falls on in a zone. The first call loads the rules, so never call it on the main thread.
#[uniffi::export]
pub fn sun_day(latitude: f64, longitude: f64, zone: String, at_unix_seconds: i64) -> Result<SunDay, SunError> {
    let at = core::Coordinate::new(latitude, longitude).map_err(|_| SunError::InvalidCoordinate)?;
    let day = RULES.sun_day(at, &zone, at_unix_seconds).map_err(|e| match e {
        core::ZoneError::UnknownZone { name } => SunError::UnknownZone { name },
        core::ZoneError::InvalidLocalDateTime | core::ZoneError::TimestampOutOfRange => SunError::TimestampOutOfRange,
    })?;
    Ok(SunDay {
        start_unix_seconds: day.start_unix_seconds,
        end_unix_seconds: day.end_unix_seconds,
        solar_noons_unix_seconds: day.solar_noons,
        sunrise_sunset: day.sunrise_sunset.into(),
        civil: day.civil.into(),
        nautical: day.nautical.into(),
        astronomical: day.astronomical.into(),
    })
}

/// Versions of the boundary data and of the rules in use. The first call loads the rules, so never call it on the main thread.
#[uniffi::export]
pub fn data_versions() -> DataVersions {
    let v = core::data_versions(&RULES);
    DataVersions { boundaries: v.boundaries, rules: v.rules, rules_from_device: v.rules_from_device }
}

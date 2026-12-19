use std::io::Read;
use std::path::{Path, PathBuf};

use jiff::Timestamp;
use jiff::civil::DateTime;
use jiff::tz::{AmbiguousOffset, TimeZoneDatabase};

use crate::{Coordinate, SunDay};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum RulesSource {
    Bundled,
    File(PathBuf),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ZoneSnapshot {
    pub offset_seconds: i32,
    pub abbreviation: String,
    pub is_dst: bool,
    /// The next change of offset after the queried instant. `None` when the zone has no future change.
    pub valid_until_unix_seconds: Option<i64>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct LocalDateTime {
    pub year: i16,
    pub month: i8,
    pub day: i8,
    pub hour: i8,
    pub minute: i8,
    pub second: i8,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LocalTimeResolution {
    Unique { unix_seconds: i64 },
    /// A clock change repeats this wall time.
    Repeated { earlier_unix_seconds: i64, later_unix_seconds: i64 },
    /// A clock change skips this wall time.
    Skipped,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ZoneError {
    UnknownZone { name: String },
    InvalidLocalDateTime,
    TimestampOutOfRange,
}

pub struct Rules {
    db: TimeZoneDatabase,
    version: String,
    source: RulesSource,
}

/// Versions are `YYYYx` strings and compare as text while tzdb keeps one letter per release.
fn is_newer(candidate: &str, than: &str) -> bool {
    candidate > than
}

/// Reads the version from the header of an Android `tzdata` file.
fn tzdata_version(path: &Path) -> Option<String> {
    let mut head = [0u8; 12];
    std::fs::File::open(path).ok()?.read_exact(&mut head).ok()?;
    if !head.starts_with(b"tzdata") || head[11] != 0 {
        return None;
    }
    std::str::from_utf8(&head[6..11]).ok().map(str::to_owned)
}

impl Rules {
    pub fn bundled() -> Rules {
        Rules {
            db: TimeZoneDatabase::bundled(),
            version: jiff_tzdb::VERSION.to_owned(),
            source: RulesSource::Bundled,
        }
    }

    /// The bundled rules, or the candidate with the newest version if it is newer than them.
    /// Earlier candidates win ties.
    pub fn newest(candidates: &[&Path]) -> Rules {
        let mut best = Rules::bundled();
        for path in candidates {
            let Some(version) = tzdata_version(path) else { continue };
            if !is_newer(&version, &best.version) {
                continue;
            }
            if let Ok(db) = TimeZoneDatabase::from_concatenated_path(path) {
                best = Rules { db, version, source: RulesSource::File(path.to_path_buf()) };
            }
        }
        best
    }

    pub fn version(&self) -> &str {
        &self.version
    }

    pub fn source(&self) -> &RulesSource {
        &self.source
    }

    pub fn snapshot(&self, zone: &str, at_unix_seconds: i64) -> Result<ZoneSnapshot, ZoneError> {
        let tz = self.db.get(zone).map_err(|_| ZoneError::UnknownZone { name: zone.to_owned() })?;
        let at = Timestamp::from_second(at_unix_seconds).map_err(|_| ZoneError::TimestampOutOfRange)?;
        let info = tz.to_offset_info(at);
        Ok(ZoneSnapshot {
            offset_seconds: info.offset().seconds(),
            abbreviation: info.abbreviation().to_owned(),
            is_dst: info.dst().is_dst(),
            valid_until_unix_seconds: tz.following(at).next().map(|t| t.timestamp().as_second()),
        })
    }

    pub fn local_to_utc(&self, zone: &str, local: LocalDateTime) -> Result<LocalTimeResolution, ZoneError> {
        let tz = self.db.get(zone).map_err(|_| ZoneError::UnknownZone { name: zone.to_owned() })?;
        let dt = DateTime::new(local.year, local.month, local.day, local.hour, local.minute, local.second, 0)
            .map_err(|_| ZoneError::InvalidLocalDateTime)?;
        let ambiguous = tz.to_ambiguous_timestamp(dt);
        let seconds = |t: Result<Timestamp, jiff::Error>| {
            t.map(|t| t.as_second()).map_err(|_| ZoneError::TimestampOutOfRange)
        };
        match ambiguous.offset() {
            AmbiguousOffset::Unambiguous { .. } => {
                Ok(LocalTimeResolution::Unique { unix_seconds: seconds(ambiguous.unambiguous())? })
            }
            AmbiguousOffset::Gap { .. } => Ok(LocalTimeResolution::Skipped),
            AmbiguousOffset::Fold { .. } => Ok(LocalTimeResolution::Repeated {
                earlier_unix_seconds: seconds(ambiguous.earlier())?,
                later_unix_seconds: seconds(ambiguous.later())?,
            }),
        }
    }

    /// Sun events for the calendar day that `at_unix_seconds` falls on in the zone.
    pub fn sun_day(&self, at: Coordinate, zone: &str, at_unix_seconds: i64) -> Result<SunDay, ZoneError> {
        let tz = self.db.get(zone).map_err(|_| ZoneError::UnknownZone { name: zone.to_owned() })?;
        let instant = Timestamp::from_second(at_unix_seconds).map_err(|_| ZoneError::TimestampOutOfRange)?;
        // The inputs are checked already, so the remaining failures are years the sun model does not cover.
        crate::sun::sun_day(at, &tz, tz.to_datetime(instant).date()).map_err(|_| ZoneError::TimestampOutOfRange)
    }

    /// Boundary zone names that these rules cannot resolve.
    pub fn zone_names_without_rules(&self) -> Vec<String> {
        crate::boundary_zone_names().into_iter().filter(|n| self.db.get(n).is_err()).collect()
    }
}

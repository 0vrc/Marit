//! Pure time and place logic. No Android or UniFFI types.

mod rules;
mod sun;

use std::sync::LazyLock;

pub use rules::{LocalDateTime, LocalTimeResolution, Rules, RulesSource, ZoneError, ZoneSnapshot};
pub use sun::{HorizonDay, SunDay};

static FINDER: LazyLock<tzf_rs::DefaultFinder> = LazyLock::new(tzf_rs::DefaultFinder::new);

/// A point on Earth. Latitude is within ±90 and longitude is within ±180.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Coordinate {
    latitude: f64,
    longitude: f64,
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum CoordinateError {
    NotFinite,
    LatitudeOutOfRange { value: f64 },
    LongitudeOutOfRange { value: f64 },
}

impl Coordinate {
    pub fn new(latitude: f64, longitude: f64) -> Result<Self, CoordinateError> {
        if !latitude.is_finite() || !longitude.is_finite() {
            return Err(CoordinateError::NotFinite);
        }
        if !(-90.0..=90.0).contains(&latitude) {
            return Err(CoordinateError::LatitudeOutOfRange { value: latitude });
        }
        if !(-180.0..=180.0).contains(&longitude) {
            return Err(CoordinateError::LongitudeOutOfRange { value: longitude });
        }
        Ok(Self { latitude, longitude })
    }

    pub fn latitude(&self) -> f64 {
        self.latitude
    }

    pub fn longitude(&self) -> f64 {
        self.longitude
    }
}

#[derive(Debug, Clone, PartialEq)]
pub enum ZoneResolution {
    /// One zone contains the point.
    Land { zone: String },
    /// Several zones claim the point. None is preferred.
    Overlapping { zones: Vec<String> },
    /// Open sea. `offset_seconds` is east of UTC, so `Etc/GMT+10` is -36000.
    Nautical { zone: String, offset_seconds: i32 },
    /// No zone found.
    Unresolved,
}

pub fn resolve_zone(at: Coordinate) -> ZoneResolution {
    classify(FINDER.get_tz_names(at.longitude, at.latitude))
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DataVersions {
    pub boundaries: String,
    pub rules: String,
    pub rules_from_device: bool,
}

pub fn data_versions(rules: &Rules) -> DataVersions {
    DataVersions {
        boundaries: FINDER.data_version().to_string(),
        rules: rules.version().to_string(),
        rules_from_device: matches!(rules.source(), RulesSource::File(_)),
    }
}

pub(crate) fn boundary_zone_names() -> Vec<String> {
    FINDER.timezonenames().into_iter().map(String::from).collect()
}

fn classify(names: Vec<&str>) -> ZoneResolution {
    match names.as_slice() {
        [] => ZoneResolution::Unresolved,
        [one] => match nautical_offset(one) {
            Some(offset_seconds) => ZoneResolution::Nautical { zone: one.to_string(), offset_seconds },
            None => ZoneResolution::Land { zone: one.to_string() },
        },
        many => ZoneResolution::Overlapping { zones: many.iter().map(|n| n.to_string()).collect() },
    }
}

/// `Etc/GMT+N` zones are N hours behind UTC. The POSIX sign is inverted.
fn nautical_offset(zone: &str) -> Option<i32> {
    let hours = zone.strip_prefix("Etc/GMT")?;
    let hours: i32 = if hours.is_empty() { 0 } else { hours.parse().ok()? };
    (-12..=14).contains(&-hours).then_some(-hours * 3600)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn at(latitude: f64, longitude: f64) -> ZoneResolution {
        resolve_zone(Coordinate::new(latitude, longitude).unwrap())
    }

    #[test]
    fn land_points() {
        assert_eq!(at(14.60, 120.98), ZoneResolution::Land { zone: "Asia/Manila".into() });
        assert_eq!(at(27.72, 85.32), ZoneResolution::Land { zone: "Asia/Kathmandu".into() });
        assert_eq!(at(-43.95, -176.56), ZoneResolution::Land { zone: "Pacific/Chatham".into() });
    }

    #[test]
    fn open_sea_is_nautical() {
        assert_eq!(at(0.0, -150.0), ZoneResolution::Nautical { zone: "Etc/GMT+10".into(), offset_seconds: -36000 });
        assert_eq!(at(0.0, -30.0), ZoneResolution::Nautical { zone: "Etc/GMT+2".into(), offset_seconds: -7200 });
        assert_eq!(at(-30.0, 75.0), ZoneResolution::Nautical { zone: "Etc/GMT-5".into(), offset_seconds: 18000 });
    }

    #[test]
    fn classification() {
        assert_eq!(classify(vec![]), ZoneResolution::Unresolved);
        assert_eq!(classify(vec!["Etc/GMT"]), ZoneResolution::Nautical { zone: "Etc/GMT".into(), offset_seconds: 0 });
        assert_eq!(classify(vec!["Etc/UTC"]), ZoneResolution::Land { zone: "Etc/UTC".into() });
        assert_eq!(
            classify(vec!["Asia/Kolkata", "Asia/Karachi"]),
            ZoneResolution::Overlapping { zones: vec!["Asia/Kolkata".into(), "Asia/Karachi".into()] }
        );
    }

    #[test]
    fn coordinate_bounds_are_inclusive() {
        assert_eq!(Coordinate::new(90.0, 180.0).unwrap().longitude(), 180.0);
        assert_eq!(Coordinate::new(-90.0, -180.0).unwrap().latitude(), -90.0);
    }

    #[test]
    fn invalid_coordinates_are_typed_errors() {
        assert_eq!(Coordinate::new(90.1, 0.0), Err(CoordinateError::LatitudeOutOfRange { value: 90.1 }));
        assert_eq!(Coordinate::new(0.0, 181.0), Err(CoordinateError::LongitudeOutOfRange { value: 181.0 }));
        assert_eq!(Coordinate::new(0.0, -180.5), Err(CoordinateError::LongitudeOutOfRange { value: -180.5 }));
        assert_eq!(Coordinate::new(f64::NAN, 0.0), Err(CoordinateError::NotFinite));
        assert_eq!(Coordinate::new(0.0, f64::INFINITY), Err(CoordinateError::NotFinite));
        assert_eq!(Coordinate::new(f64::NEG_INFINITY, 0.0), Err(CoordinateError::NotFinite));
    }

    #[test]
    fn manila_point() {
        assert_eq!(at(10.3157, 123.8854), ZoneResolution::Land { zone: "Asia/Manila".into() });
    }

    #[test]
    fn south_china_sea_is_nautical_utc_plus_8() {
        assert_eq!(
            at(15.0, 117.0),
            ZoneResolution::Nautical { zone: "Etc/GMT-8".into(), offset_seconds: 28800 }
        );
    }

    #[test]
    fn either_side_of_the_antimeridian() {
        assert_eq!(at(0.0, 179.9), ZoneResolution::Nautical { zone: "Etc/GMT-12".into(), offset_seconds: 43200 });
        assert_eq!(at(0.0, -179.9), ZoneResolution::Nautical { zone: "Etc/GMT+12".into(), offset_seconds: -43200 });
    }

    #[test]
    fn poles() {
        assert_eq!(at(90.0, 0.0), ZoneResolution::Nautical { zone: "Etc/GMT".into(), offset_seconds: 0 });
        // zone.tab (tzdata 2026f) lists McMurdo as "New Zealand time - McMurdo, South Pole".
        assert_eq!(at(-90.0, 0.0), ZoneResolution::Land { zone: "Antarctica/McMurdo".into() });
    }

    #[test]
    fn southern_patagonian_ice_field_is_claimed_by_two_zones() {
        let ZoneResolution::Overlapping { mut zones } = at(-49.6, -73.3) else {
            panic!("expected Overlapping");
        };
        zones.sort();
        assert_eq!(zones, ["America/Argentina/Rio_Gallegos", "America/Punta_Arenas"]);
    }

    #[test]
    fn every_boundary_zone_has_bundled_rules() {
        assert_eq!(Rules::bundled().zone_names_without_rules(), Vec::<String>::new());
    }

    #[test]
    fn data_versions_of_bundled_rules() {
        assert_eq!(
            data_versions(&Rules::bundled()),
            DataVersions { boundaries: "2026f".into(), rules: "2026f".into(), rules_from_device: false }
        );
    }
}

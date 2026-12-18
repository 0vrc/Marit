//! Pure time and place logic. No Android or UniFFI types.

use std::sync::LazyLock;

static FINDER: LazyLock<tzf_rs::DefaultFinder> = LazyLock::new(tzf_rs::DefaultFinder::new);

/// A point on Earth. Latitude is within ±90 and longitude is wrapped into [-180, 180).
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Coordinate {
    latitude: f64,
    longitude: f64,
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum CoordinateError {
    NotFinite,
    LatitudeOutOfRange { value: f64 },
}

impl Coordinate {
    pub fn new(latitude: f64, longitude: f64) -> Result<Self, CoordinateError> {
        if !latitude.is_finite() || !longitude.is_finite() {
            return Err(CoordinateError::NotFinite);
        }
        if !(-90.0..=90.0).contains(&latitude) {
            return Err(CoordinateError::LatitudeOutOfRange { value: latitude });
        }
        // The map can report longitudes past ±180 after panning across the antimeridian.
        let longitude = (longitude + 180.0).rem_euclid(360.0) - 180.0;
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

/// Version of the bundled zone boundaries, such as `2026f`.
pub fn boundary_data_version() -> String {
    FINDER.data_version().to_string()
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
    fn coordinates() {
        assert_eq!(Coordinate::new(10.0, 190.0).unwrap().longitude(), -170.0);
        assert_eq!(Coordinate::new(10.0, -540.0).unwrap().longitude(), -180.0);
        assert_eq!(Coordinate::new(91.0, 0.0), Err(CoordinateError::LatitudeOutOfRange { value: 91.0 }));
        assert_eq!(Coordinate::new(f64::NAN, 0.0), Err(CoordinateError::NotFinite));
        assert_eq!(Coordinate::new(0.0, f64::INFINITY), Err(CoordinateError::NotFinite));
    }

    #[test]
    fn data_version() {
        assert_eq!(boundary_data_version(), "2026f");
    }
}

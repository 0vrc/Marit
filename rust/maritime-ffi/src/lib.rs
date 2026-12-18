//! UniFFI exports only. Logic lives in `maritime-core`.

use maritime_core as core;

uniffi::setup_scaffolding!();

#[derive(Debug, uniffi::Error)]
pub enum CoordinateError {
    NotFinite,
    LatitudeOutOfRange { value: f64 },
}

impl std::fmt::Display for CoordinateError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::NotFinite => write!(f, "coordinate is not a finite number"),
            Self::LatitudeOutOfRange { value } => write!(f, "latitude {value} is outside -90 to 90"),
        }
    }
}

impl std::error::Error for CoordinateError {}

impl From<core::CoordinateError> for CoordinateError {
    fn from(e: core::CoordinateError) -> Self {
        match e {
            core::CoordinateError::NotFinite => Self::NotFinite,
            core::CoordinateError::LatitudeOutOfRange { value } => Self::LatitudeOutOfRange { value },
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

#[uniffi::export]
pub fn boundary_data_version() -> String {
    core::boundary_data_version()
}

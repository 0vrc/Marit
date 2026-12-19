//! Sunrise, sunset and twilight. The astronomy is in `solar-positioning`.

use jiff::{ZonedDateTime, civil::Date, tz::TimeZone};
use solar_positioning::{Error, Events, Horizon, HorizonState, Location, SolarEvents, delta_t};

use crate::Coordinate;

/// Where the sun is against one horizon during a calendar day. Times are Unix seconds, in order.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum HorizonDay {
    AlwaysAbove,
    AlwaysBelow,
    /// At least one list has an entry. Near the polar circles a day can have two sunsets, or a sunset and no sunrise.
    Crosses { rises: Vec<i64>, sets: Vec<i64> },
}

/// One calendar day, from local midnight to the next. Clock changes can make it 23 or 25 hours long.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SunDay {
    pub start_unix_seconds: i64,
    pub end_unix_seconds: i64,
    /// Usually one. A day can hold none or two when solar noon is close to midnight by the clock.
    pub solar_noons: Vec<i64>,
    pub sunrise_sunset: HorizonDay,
    pub civil: HorizonDay,
    pub nautical: HorizonDay,
    pub astronomical: HorizonDay,
}

pub(crate) fn sun_day(at: Coordinate, zone: &TimeZone, date: Date) -> Result<SunDay, Error> {
    let location = Location { latitude: at.latitude(), longitude: at.longitude() };
    let horizons = [Horizon::SunriseSunset, Horizon::CivilTwilight, Horizon::NauticalTwilight, Horizon::AstronomicalTwilight];
    let days = SolarEvents::new().for_date_multiple(date, zone, location, delta_t::estimate_from_civil_date(date)?, horizons)?;
    let [sun, civil, nautical, astronomical] = &days[..] else { unreachable!("one result for each horizon") };
    Ok(SunDay {
        start_unix_seconds: sun.1.start.timestamp().as_second(),
        end_unix_seconds: sun.1.end.timestamp().as_second(),
        solar_noons: seconds(&sun.1.transits),
        sunrise_sunset: horizon_day(&sun.1),
        civil: horizon_day(&civil.1),
        nautical: horizon_day(&nautical.1),
        astronomical: horizon_day(&astronomical.1),
    })
}

fn horizon_day(events: &Events<ZonedDateTime>) -> HorizonDay {
    if !events.rises.is_empty() || !events.sets.is_empty() {
        HorizonDay::Crosses { rises: seconds(&events.rises), sets: seconds(&events.sets) }
    } else if events.state_at_start == HorizonState::Below {
        HorizonDay::AlwaysBelow
    } else {
        HorizonDay::AlwaysAbove
    }
}

fn seconds(times: &[ZonedDateTime]) -> Vec<i64> {
    times.iter().map(|t| t.timestamp().as_second()).collect()
}

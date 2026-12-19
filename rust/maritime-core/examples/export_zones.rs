//! Prints the engine's own zone boundaries as GeoJSON, for tools/overview/build_zones.py.

fn main() {
    println!("{}", tzf_rs::DefaultFinder::new().to_geojson().to_string());
}

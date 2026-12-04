-- Destructive: drops only the three NOOK-461 reference tables and their imported data.
-- Run only after stopping use of these tables and explicit rollback approval.
DROP TABLE IF EXISTS geodata_administrative_area_parts;
DROP TABLE IF EXISTS geodata_administrative_areas;
DROP TABLE IF EXISTS geodata_railway_stations;

-- Least-Privilege MySQL Account Setup for GoldenHour Production
-- Execute as a DBA account during initial database provisioning.
-- Replace CHANGE_ME_APP_PASSWORD and CHANGE_ME_MIGRATOR_PASSWORD with high-entropy secrets.

CREATE DATABASE IF NOT EXISTS goldenhour
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- 1. Runtime Application User: ONLY data manipulation (no DDL, no DROP/ALTER/CREATE, no SUPER/FILE/GRANT)
CREATE USER IF NOT EXISTS 'goldenhour_app'@'%'
    IDENTIFIED BY 'CHANGE_ME_APP_PASSWORD'
    REQUIRE SSL;

GRANT SELECT, INSERT, UPDATE, DELETE
    ON goldenhour.*
    TO 'goldenhour_app'@'%';

REVOKE CREATE, ALTER, DROP, INDEX, REFERENCES, CREATE TEMPORARY TABLES, LOCK TABLES, EXECUTE, TRIGGER
    ON goldenhour.*
    FROM 'goldenhour_app'@'%';

-- 2. Deploy-Time Migration User: Used ONLY by Flyway during releases via FLYWAY_DB_USER / FLYWAY_DB_PASSWORD
CREATE USER IF NOT EXISTS 'goldenhour_migrator'@'%'
    IDENTIFIED BY 'CHANGE_ME_MIGRATOR_PASSWORD'
    REQUIRE SSL;

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES, CREATE TEMPORARY TABLES, TRIGGER
    ON goldenhour.*
    TO 'goldenhour_migrator'@'%';

FLUSH PRIVILEGES;

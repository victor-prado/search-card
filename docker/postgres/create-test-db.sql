-- Runs once, when the Postgres volume is created (docker-entrypoint-initdb.d).
-- Database used by ./gradlew test (src/test/resources/config/application.properties).
CREATE DATABASE searchcard_test;

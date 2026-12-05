-- Runs once, the first time the postgres container starts with an empty volume.
-- One database per service.
CREATE DATABASE employee_db;
CREATE DATABASE department_db;
CREATE DATABASE leave_db;

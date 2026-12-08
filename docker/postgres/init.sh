#!/bin/bash
# Runs once, the first time the postgres container starts with an empty volume.
# A shell script (not .sql) so it can read DB_USER / DB_PASSWORD from the environment.
#
# Creates the app user company_portal and one database per service, owned by it.
# The superuser (POSTGRES_USER) is for admin work only; services never log in as it.
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-EOSQL
    CREATE ROLE ${DB_USER} LOGIN PASSWORD '${DB_PASSWORD}';

    CREATE DATABASE employee_db   OWNER ${DB_USER};
    CREATE DATABASE department_db OWNER ${DB_USER};
    CREATE DATABASE leave_db      OWNER ${DB_USER};
    CREATE DATABASE attendance_db OWNER ${DB_USER};
    CREATE DATABASE overtime_db   OWNER ${DB_USER};
    CREATE DATABASE approval_db   OWNER ${DB_USER};
    CREATE DATABASE payroll_db    OWNER ${DB_USER};
    CREATE DATABASE notification_db OWNER ${DB_USER};
EOSQL

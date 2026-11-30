#!/bin/bash
# Database-per-service: each microservice owns its own database.
set -e
for db in authdb marketdb tradingdb; do
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" -c "CREATE DATABASE $db;"
done

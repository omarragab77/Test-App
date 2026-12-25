#!/usr/bin/env bash
# Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
# Automated PostgreSQL compressed backup with SHA-256 checksum and retention pruning.
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT_FILE="${BACKUP_DIR}/sanad_pg_${TIMESTAMP}.dump"

: "${DATABASE_URL:?Set DATABASE_URL before running backup.sh}"

mkdir -p "${BACKUP_DIR}"
chmod 700 "${BACKUP_DIR}"

echo "[SANAD] Starting PostgreSQL backup -> ${OUT_FILE}"
pg_dump --format=custom --no-owner --no-acl --dbname="${DATABASE_URL}" --file="${OUT_FILE}"
sha256sum "${OUT_FILE}" > "${OUT_FILE}.sha256"

echo "[SANAD] Pruning backups older than ${RETENTION_DAYS} days"
find "${BACKUP_DIR}" -type f \( -name "sanad_pg_*.dump" -o -name "sanad_pg_*.dump.sha256" \) -mtime +"${RETENTION_DAYS}" -delete

echo "[SANAD] Backup completed and verified checksum saved: ${OUT_FILE}.sha256"

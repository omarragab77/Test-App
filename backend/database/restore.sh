#!/usr/bin/env bash
# Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
# Verified PostgreSQL restore script (requires explicit CONFIRM_RESTORE=YES).
set -euo pipefail

DUMP_FILE="${1:-}"
if [[ -z "${DUMP_FILE}" || ! -f "${DUMP_FILE}" ]]; then
  echo "Usage: DATABASE_URL=... CONFIRM_RESTORE=YES $0 <path-to-sanad_pg_*.dump>"
  exit 1
fi

: "${DATABASE_URL:?Set DATABASE_URL before running restore.sh}"
if [[ "${CONFIRM_RESTORE:-}" != "YES" ]]; then
  echo "[SANAD] Aborted: set CONFIRM_RESTORE=YES to confirm overwriting target database."
  exit 1
fi

if [[ -f "${DUMP_FILE}.sha256" ]]; then
  echo "[SANAD] Verifying backup checksum..."
  sha256sum -c "${DUMP_FILE}.sha256"
fi

echo "[SANAD] Restoring database from ${DUMP_FILE}"
pg_restore --clean --if-exists --no-owner --no-acl --dbname="${DATABASE_URL}" "${DUMP_FILE}"
echo "[SANAD] Restore finished successfully."

#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ROOT_DIR}/.env"

if [[ -f "${ENV_FILE}" ]]; then
  set -a
  # shellcheck disable=SC1090
  source "${ENV_FILE}"
  set +a
elif [[ -f "${ROOT_DIR}/otel.env.example" ]]; then
  echo "Warning: ${ENV_FILE} not found. Using otel.env.example defaults (update Grafana Cloud values)." >&2
  set -a
  # shellcheck disable=SC1091
  source "${ROOT_DIR}/otel.env.example"
  set +a
fi

export OTEL_SERVICE_NAME="${1:?service name required, e.g. service-a or service-b}"
SERVICE_DIR="${ROOT_DIR}/${OTEL_SERVICE_NAME}"

if [[ ! -d "${SERVICE_DIR}" ]]; then
  echo "Unknown service: ${OTEL_SERVICE_NAME}" >&2
  exit 1
fi

cd "${SERVICE_DIR}"
exec mvn spring-boot:run

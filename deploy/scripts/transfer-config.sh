# Sourced by deploy.sh after loading the private environment.
validate_transfer_credentials() {
  local name derived
  local -A seen=()
  for name in IW_BROKER_ADMIN IW_BROKER_TRANSFER IW_BROKER_CONSENT IW_BROKER_GATEWAY IW_BROKER_AUDIT TRANSFER_CLIENT_SECRET; do
    if [[ ! ${!name:-} =~ ^[a-zA-Z0-9_-]{32,128}$ ]]; then
      echo "Invalid or missing $name (32-128 base64url characters)" >&2
      return 1
    fi
    if [[ -n ${seen[${!name}]:-} ]]; then
      echo "Transfer credentials must be distinct" >&2
      return 1
    fi
    seen[${!name}]=1
  done

  # Ed25519 PKCS#8 and X.509 SubjectPublicKeyInfo, DER encoded as single-line Base64.
  if [[ ! ${TRANSFER_GRANT_PRIVATE_KEY:-} =~ ^MC4CAQAwBQYDK2VwBCIEI[A-Za-z0-9+/]{43}$ ]]; then
    echo "Invalid Ed25519 private key" >&2
    return 1
  fi
  derived="$(printf '%s' "$TRANSFER_GRANT_PRIVATE_KEY" | openssl base64 -d -A |
    openssl pkey -inform DER -pubout -outform DER | openssl base64 -A)" || return 1
  if [[ -z "$derived" || "$derived" != "${TRANSFER_GRANT_PUBLIC_KEY:-}" ]]; then
    echo "Transfer signing keys do not match" >&2
    return 1
  fi
}

validate_transfer_subjects() {
  local name subject
  local -A seen=()
  for name in TRANSFER_PRIMARY_SUBJECT TRANSFER_SECONDARY_SUBJECT TRANSFER_READER_SUBJECT; do
    subject="${!name:-}"
    if [[ -z "$subject" && "$name" != TRANSFER_PRIMARY_SUBJECT ]]; then
      continue
    fi
    if [[ ! "$subject" =~ ^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$ ]]; then
      echo "Expected a canonical Keycloak UUID for $name" >&2
      return 1
    fi
    if [[ -n ${seen[$subject]:-} ]]; then
      echo "Duplicate Keycloak subject for $name" >&2
      return 1
    fi
    seen[$subject]=1
  done
}

configure_transfers() {
  if [[ ! ${CONSENT_REFERENCE_KEY:-} =~ ^[0-9a-fA-F]{64}$ ||
        ! ${QUERY_MOVEMENT_KEY:-} =~ ^[0-9a-fA-F]{64}$ ||
        ! ${TRANSFER_REFERENCE_KEY:-} =~ ^[0-9a-fA-F]{64}$ ||
        ${QUERY_MOVEMENT_KEY,,} == "${CONSENT_REFERENCE_KEY,,}" ||
        ${QUERY_MOVEMENT_KEY,,} == "${TRANSFER_REFERENCE_KEY,,}" ||
        ${CONSENT_REFERENCE_KEY,,} == "${TRANSFER_REFERENCE_KEY,,}" ]]; then
    echo "Missing, invalid or reused reference keys" >&2
    return 1
  fi
  case "${TRANSFER_MODE:-off}" in
    off) return 0 ;;
    prepare) compose_files+=(compose.transfer-otp.yml) ;;
    active)
      if [[ ${TRANSFER_REALM_VERIFIED:-false} != true ]]; then
        echo "Verify the existing realm and account ownership before activation" >&2
        return 1
      fi
      validate_transfer_subjects || return 1
      validate_transfer_credentials || return 1
      compose_files+=(compose.transfer-otp.yml compose.transfer-kafka.yml compose.transfer.yml)
      ;;
    *) echo "Expected TRANSFER_MODE=off, prepare or active" >&2; return 1 ;;
  esac
}

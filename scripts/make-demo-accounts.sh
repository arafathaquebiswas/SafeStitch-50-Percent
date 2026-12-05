#!/usr/bin/env bash
# =============================================================================
#  50% milestone: passwords for the demo accounts of both apps
# =============================================================================
#  Writes demo-accounts.local.properties in the project folder with a new random
#  password for each demo account. That file is ignored by Git and readable only by
#  your Mac account.
#   - SafeStitch: read only when a DEBUG app is built. Release builds never contain
#     these passwords or the code that creates the accounts.
#   - Campus Navigator: read by `python campus.py demo` (see navigator/README.md),
#     which stores only password hashes in the service database.
#
#  Usage:   ./scripts/make-demo-accounts.sh          (keeps an existing file)
#           ./scripts/make-demo-accounts.sh --new    (replaces the passwords)
#
#  Then build the debug app (sh ./gradlew :app:assembleDebug), install it, and tap
#  "Add demo accounts" on the sign-in screen. The passwords are shown only in the
#  file: open it in VS Code. They are never printed here.
# =============================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
FILE="$ROOT/demo-accounts.local.properties"

if [[ -f "$FILE" && "${1:-}" != "--new" ]]; then
  echo "Demo account passwords already exist in: $FILE"
  echo "Open that file to see them. Run with --new to replace them."
  exit 0
fi

# 12 random characters without look-alikes (no l/1, o/0), shown as xxxx-xxxx-xxxx.
new_password() {
  local raw
  raw="$(LC_ALL=C tr -dc 'abcdefghjkmnpqrstuvwxyz23456789' < /dev/urandom 2>/dev/null | head -c 12 || true)"
  [[ ${#raw} -eq 12 ]] || { echo "Could not read random bytes." >&2; exit 1; }
  printf '%s-%s-%s' "${raw:0:4}" "${raw:4:4}" "${raw:8:4}"
}

umask 077
TMP="$(mktemp "$ROOT/.demo-accounts.XXXXXX")"
trap 'rm -f "$TMP"' EXIT
{
  echo "# Demo accounts for the 50% milestone. Ignored by Git. Never commit or share this file."
  echo "# Sign in with the username below and the password after the = sign."
  echo "#"
  echo "# SafeStitch app (DEBUG build, tap 'Add demo accounts' on the sign-in screen):"
  echo "#   demo.admin      Admin"
  echo "#   demo.inspector  Inspector"
  echo "#   demo.security   Security officer"
  echo "#   demo.employee   Garment employee"
  for role in admin inspector security employee; do
    echo "demo.$role.password=$(new_password)"
  done
  echo "#"
  echo "# Campus Navigator (Campus safety > Staff sign in, after 'python campus.py demo'):"
  echo "#   demo.platform     Platform Admin (Head Admin)"
  echo "#   demo.institution  Institution Administrator, Demo University"
  echo "# Normal users need no account."
  for role in platform institution; do
    echo "campus.$role.password=$(new_password)"
  done
} > "$TMP"
chmod 600 "$TMP"
mv "$TMP" "$FILE"
trap - EXIT

echo "Wrote $FILE (readable only by you)."
echo "Open it in VS Code to see the passwords, then rebuild the debug app and run the campus demo command."
if [[ "${1:-}" == "--new" ]]; then
  echo "SafeStitch accounts already added on a phone keep their old passwords. Reset them there under"
  echo "Admin tools > Users (signed in as an admin), or uninstall the debug app to start again."
  echo "For Campus Navigator, create a fresh demo database (a new --db file) to use the new passwords."
fi

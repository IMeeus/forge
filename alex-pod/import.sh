#!/bin/bash
# Save a fixed copy of a Commander deck from an Archidekt link (after build.sh).
#   import.sh https://archidekt.com/decks/123/my-deck my-deck [replace]
set -eo pipefail
. "$(dirname "$0")/env.sh"
forge_java forge.alexpod.TableImport "$@" 2>&1 | grep -v 'was not assigned to any set'

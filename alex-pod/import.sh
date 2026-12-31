#!/bin/bash
# Save a fixed copy of Commander decks from Archidekt links (after build.sh). The /import-deck skill does the rest.
#   import.sh https://archidekt.com/decks/123/my-deck my-deck [link name ...] [replace]
set -eo pipefail
. "$(dirname "$0")/env.sh"
forge_java forge.alexpod.TableImport "$@" 2>&1 | grep -v 'was not assigned to any set'

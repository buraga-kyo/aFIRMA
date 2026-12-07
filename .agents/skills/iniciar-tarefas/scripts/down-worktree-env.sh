#!/usr/bin/env bash
set -euo pipefail
wt="${1:?uso: down-worktree-env.sh <worktree> <slot>}"
slot="${2:?slot obrigatório}"
[[ "$slot" =~ ^[1-9]$ && -f "$wt/compose.dev.yaml" ]] || exit 2
slot_file="${TMPDIR:-/tmp}/afirma-slot-$slot.path"
if [[ -s "$slot_file" && "$(cat "$slot_file")" != "$(cd "$wt" && pwd)" ]]; then echo "Slot $slot pertence a outro worktree" >&2; exit 3; fi
docker compose -p "afirma-teste-$slot" -f "$wt/compose.dev.yaml" down

if [[ -f "$slot_file" ]]; then python3 - "$slot_file" <<'PYCODE'
from pathlib import Path
import sys
Path(sys.argv[1]).unlink()
PYCODE
fi

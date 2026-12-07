#!/usr/bin/env bash
set -euo pipefail
skill="$(cd "$(dirname "$0")/.." && pwd)"
python3 "$skill/scripts/projeto.py" scan
printf '\nPRs abertos:\n'
gh pr list --repo buraga-kyo/aFIRMA --state open --limit 1000 --json number,title,url,headRefName,baseRefName --jq '.[] | "#\(.number)\t\(.title)\t\(.url)"'

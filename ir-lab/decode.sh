#!/usr/bin/env bash
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || ! -f $1 || ! ${2-0000} =~ ^[0-9A-Fa-f]{4}$ ]]; then
  printf 'Usage: bash ir-lab/decode.sh capture.csv [address_hex4]\n' >&2
  exit 2
fi
export MUSICIR_CSV="$(realpath -- "$1")"
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
g++ -O3 -march=native -fopenmp ext.cpp -o "$work/ext"
python3 ext_inputs.py 235 490 5 -1 > "$work/input"
if [[ ! -s $work/input ]]; then
  printf 'No usable groups. Check light, shutter and row timing.\n' >&2
  exit 1
fi
"$work/ext" "${@:2}" < "$work/input" > "$work/scores"
python3 - "$work/scores" "${@:2}" <<'PY'
import sys
import numpy as np
scores=np.fromfile(sys.argv[1],dtype=np.int32)
fixed=len(sys.argv)==3
if len(scores)!=(256 if fixed else 1<<24):
    raise SystemExit('Incomplete scores')
k=int(scores.argmin())
best,second=np.partition(scores,1)[:2]
print('Mismatches (best, runner-up):',best,second)
if best==second:
    raise SystemExit('Ambiguous: repeat capture or specify a previously verified address')
addr,cmd=(int(sys.argv[2],16),k) if fixed else divmod(k,256)
frame=addr.to_bytes(2,'little')+bytes([cmd,255-cmd])
print(f'NECext candidate: address=0x{addr:04X} command=0x{cmd:02X} bytes={frame.hex(" ").upper()}')

print('Xiaomi 15 calibration only. Repeat capture and verify on the appliance.')
PY

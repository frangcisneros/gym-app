#!/usr/bin/env bash
# Gate nativo (bash) — reemplazo de gate.ps1 para Linux/Fedora.
# Uso:
#   tools/release/gate.sh fast
#   tools/release/gate.sh case [-c regex] [--max-cases N]
#   tools/release/gate.sh full
#   tools/release/gate.sh jvm [-c regex]   # suite UI JVM (Robolectric), sin emulador
set -uo pipefail

STAGE="full"
CASE_PATTERNS=()
MAX_CASES=3
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
ADB="${ADB:-adb}"
GRADLE="./gradlew"
GRADLE_FLAGS=(--offline -q)

APK="app/build/outputs/apk/prod/debug/app-prod-debug.apk"
E2E_APP="e2e/build/outputs/apk/debug/e2e-debug.apk"
E2E_TEST="e2e/build/outputs/apk/androidTest/debug/e2e-debug-androidTest.apk"
MAP_PATH="tools/release/cases-map.json"
RUN_LOG="tools/release/gate-runs.log"
RUNNER="com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner"

while [[ $# -gt 0 ]]; do
  case "$1" in
    fast|case|full|jvm) STAGE="$1"; shift ;;
    -c|--cases) IFS=',' read -ra p <<< "$2"; CASE_PATTERNS+=("${p[@]}"); shift 2 ;;
    --max-cases) MAX_CASES="$2"; shift 2 ;;
    -h|--help) sed -n '2,6p' "$0"; exit 0 ;;
    *) echo "[GATE] argumento desconocido: $1" >&2; exit 2 ;;
  esac
done

if [[ "$STAGE" == "jvm" ]]; then
  TEST_DIR="app/src/test/java/com/gymapp/ui/e2e"
else
  TEST_DIR="e2e/src/androidTest/java/com/gymapp/e2e"
fi

cd "$ROOT" || exit 1
TMPDIR_GATE="${TMPDIR:-/tmp}"

fail() { echo "[GATE] ROJO: $*" >&2; exit 1; }

# --- catálogo derivado de los @Test (nunca a mano) ---
declare -A CATALOG=()
catalog_total=0
while IFS= read -r -d '' f; do
  n=$(grep -cE '^[[:space:]]*@Test\b' "$f" || true)
  i=$(grep -cE '^[[:space:]]*@Ignore\b' "$f" || true)
  n=$(( n - i ))
  if [[ $n -gt 0 ]]; then
    base="$(basename "$f" .kt)"
    CATALOG["$base"]=$n
    catalog_total=$(( catalog_total + n ))
  fi
done < <(find "$TEST_DIR" -name '*Test.kt' -print0)
[[ $catalog_total -gt 0 ]] || fail "No se encontró ningún *Test.kt con @Test en $TEST_DIR."

expected_for() {
  local total=0 c
  for c in "$@"; do
    [[ -n "${CATALOG[$c]:-}" ]] || fail "cases-map apunta a $c, que no existe en $TEST_DIR."
    total=$(( total + CATALOG[$c] ))
  done
  echo "$total"
}

# --- diff -> casos ---
changed_files() {
  { git diff --name-only --cached 2>/dev/null; git diff --name-only HEAD~1 2>/dev/null; } \
    | grep -vE '^(warning|error|fatal):' | sed 's/\\/\//g' | sed '/^$/d' | sort -u
}

map_hit() { # $1 key, $2 file
  local k="$1" f="$2"
  if [[ "$k" == */ ]]; then [[ "$f" == "$k"* ]];
  elif [[ "$k" == *\* ]]; then [[ "$f" == "${k%\*}"* ]];
  else [[ "$f" == "$k" ]]; fi
}

resolve_from_map() {
  command -v python3 >/dev/null || fail "python3 es necesario para leer $MAP_PATH"
  local files picked=() file key case
  mapfile -t files < <(changed_files)
  [[ ${#files[@]} -eq 0 ]] && return 0
  for file in "${files[@]}"; do
    while IFS=$'\t' read -r key case; do
      [[ "$key" == _* ]] && continue
      if map_hit "$key" "$file"; then
        [[ -n "${CATALOG[$case]:-}" ]] || { echo "[GATE] aviso: $case no existe en $TEST_DIR" >&2; continue; }
        case " ${picked[*]-} " in *" $case "*) ;; *) picked+=("$case"); echo "[GATE] $file -> $case";; esac
      fi
    done < <(python3 - "$MAP_PATH" <<'PY'
import json,sys
d=json.load(open(sys.argv[1]))
for k,v in d.items():
    if isinstance(k,str) and k.startswith("_"): continue
    for c in (v if isinstance(v,list) else []): print(f"{k}\t{c}")
PY
)
  done
  [[ ${#picked[@]} -eq 0 ]] && return 0
  if [[ ${#picked[@]} -gt $MAX_CASES ]]; then
    echo "[GATE] aviso: ${#picked[@]} casos mapeados, corro los primeros $MAX_CASES (--max-cases N)" >&2
    picked=("${picked[@]:0:$MAX_CASES}")
  fi
  printf '%s\n' "${picked[@]}"
}

resolve_cases() {
  local names=() p pat
  if [[ ${#CASE_PATTERNS[@]} -gt 0 ]]; then
    for pat in "${CASE_PATTERNS[@]}"; do
      for p in "${!CATALOG[@]}"; do
        [[ "$p" =~ $pat ]] && names+=("$p")
      done
    done
    mapfile -t names < <(printf '%s\n' "${names[@]}" 2>/dev/null | sed '/^$/d' | sort -u)
    [[ ${#names[@]} -gt 0 ]] || fail "El filtro -c '${CASE_PATTERNS[*]}' no matchea ningún caso de $TEST_DIR."
    printf '%s\n' "${names[@]}"
    return
  fi
  local mapped
  mapped="$(resolve_from_map)"
  if [[ -z "$mapped" ]]; then
    if [[ "$STAGE" == "jvm" ]]; then
      echo "[GATE] aviso: sin caso mapeado en cases-map.json para el diff actual; corro toda la suite UI JVM." >&2
    else
      echo "[GATE] aviso: sin caso mapeado en cases-map.json para el diff actual; corro solo fast." >&2
    fi
    return 0
  fi
  printf '%s\n' "$mapped"
}

# --- dispositivo ---
device_serials() {
  local out list
  out="$("$ADB" devices 2>/dev/null)" || fail "Sin emulador/dispositivo ADB. Conectá un emulador (docs/EMULADOR.md)."
  list="$(awk '$2=="device"{print $1}' <<< "$out")"
  [[ -n "$list" ]] || fail "Sin emulador/dispositivo ADB listo."
  printf '%s\n' "$list"
}

assert_device_ready() {
  local serial b ok
  for serial in "$@"; do
    ok=0
    for _ in $(seq 1 60); do
      b="$("$ADB" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r\n')"
      [[ "$b" == "1" ]] && { ok=1; break; }
      sleep 2
    done
    [[ $ok -eq 1 ]] || fail "El dispositivo $serial no terminó de bootear (sys.boot_completed=$b)."
    [[ -n "$("$ADB" -s "$serial" shell pm path android 2>/dev/null)" ]] || fail "Package manager de $serial no responde."
  done
}

install_apk() { # serial path
  "$ADB" -s "$1" install -r -t "$2" >/dev/null || fail "Falló adb install de $2 en $1."
}

install_harness() {
  install_apk "$1" "$APK"
  install_apk "$1" "$E2E_APP"
  install_apk "$1" "$E2E_TEST"
}

ok_count() { # log
  grep -oE 'OK \([0-9]+ tests?\)' "$1" 2>/dev/null | grep -oE '[0-9]+' | tail -1
}

assert_artifacts() {
  local p
  for p in "$APK" "$E2E_APP" "$E2E_TEST"; do
    [[ -f "$p" ]] || fail "Falta $p."
  done
}

# --- etapas ---
invoke_fast() {
  local start=$SECONDS
  "$GRADLE" "${GRADLE_FLAGS[@]}" :app:testProdDebugUnitTest :app:assembleProdDebug :e2e:assembleDebug :e2e:assembleDebugAndroidTest \
    || fail "Fallaron los unitarios o el build debug."
  assert_artifacts
  echo "[GATE] fast: unit + APKs OK en $(( SECONDS - start )) s"
}

invoke_case() {
  local classes=("$@") serial log got expected start class_arg="" c
  mapfile -t serials < <(device_serials) || true
  [[ ${#serials[@]} -gt 0 ]] || fail "Sin emulador/dispositivo ADB listo."
  serial="${serials[0]}"
  assert_device_ready "$serial"
  install_harness "$serial"
  for c in "${classes[@]}"; do class_arg+="com.gymapp.e2e.$c,"; done
  class_arg="${class_arg%,}"
  log="$TMPDIR_GATE/gym_gate_case.log"
  echo "[GATE] case: ${classes[*]} en $serial"
  start=$SECONDS
  "$ADB" -s "$serial" shell am instrument -w -e class "$class_arg" "$RUNNER" > "$log" 2>&1 || true
  got="$(ok_count "$log")"
  if [[ -z "$got" ]]; then
    tail -40 "$log" || true
    fail "E2E rojo en ${classes[*]}."
  fi
  expected="$(expected_for "${classes[@]}")"
  [[ "$got" -eq "$expected" ]] || fail "E2E corrió $got de $expected tests en ${classes[*]}."
  echo "[GATE] case: $got tests OK en $(( SECONDS - start )) s"
}

select_jvm_classes() {
  local classes=("$@") args=() start=$SECONDS expected=0 total_got
  if [[ ${#classes[@]} -eq 0 ]]; then
    args+=(--tests 'com.gymapp.ui.e2e.*')
    expected=$catalog_total
  else
    local c
    for c in "${classes[@]}"; do
      args+=(--tests "com.gymapp.ui.e2e.$c")
      expected=$(( expected + $(expected_for "$c") ))
    done
  fi
  rm -f app/build/test-results/testProdDebugUnitTest/TEST-com.gymapp.ui.e2e.*.xml
  "$GRADLE" "${GRADLE_FLAGS[@]}" :app:testProdDebugUnitTest "${args[@]}" > "$TMPDIR_GATE/gym_gate_jvm.log" 2>&1     || { tail -60 "$TMPDIR_GATE/gym_gate_jvm.log"; echo "[GATE] ROJO: Suite UI JVM roja." >&2; return 1; }
  total_got="$(python3 - <<'PY2'
import glob, re
n = 0
for f in glob.glob("app/build/test-results/testProdDebugUnitTest/TEST-com.gymapp.ui.e2e.*.xml"):
    s = open(f).read()
    m = re.search(r'<testsuite[^>]*tests="(\d+)"[^>]*skipped="(\d+)"', s)
    if m:
        n += int(m.group(1)) - int(m.group(2))
print(n)
PY2
)"
  if [[ "$total_got" -ne "$expected" ]]; then
    echo "[GATE] ROJO: UI JVM corrió $total_got de $expected tests." >&2
    return 1
  fi
  echo "[GATE] jvm: $total_got tests OK en $(( SECONDS - start )) s"
}

invoke_full() {
  local serials=() shards total=0 failed=0 k serial log n start=$SECONDS
  mapfile -t serials < <(device_serials) || true
  [[ ${#serials[@]} -gt 0 ]] || fail "Sin emulador/dispositivo ADB listo."
  assert_device_ready "${serials[@]}"
  shards=${#serials[@]}; [[ $shards -gt 3 ]] && shards=3
  local pids=() logs=() sers=()
  for (( k=0; k<shards; k++ )); do
    serial="${serials[$k]}"
    log="$TMPDIR_GATE/gym_gate_kotlin_$k.log"
    install_harness "$serial"
    "$ADB" -s "$serial" shell am instrument -w -e numShards "$shards" -e shardIndex "$k" "$RUNNER" > "$log" 2>&1 &
    pids+=($!); logs+=("$log"); sers+=("$serial")
  done
  for pid in "${pids[@]}"; do wait "$pid" || true; done
  for k in "${!logs[@]}"; do
    n="$(ok_count "${logs[$k]}")"
    if [[ -n "$n" ]]; then
      total=$(( total + n ))
      echo "[GATE] ${sers[$k]} shard $k/$shards: $n tests OK"
    else
      failed=1
      echo "[GATE] ${sers[$k]} shard $k/$shards: ROJO"
      tail -40 "${logs[$k]}" || true
    fi
  done
  [[ $failed -eq 0 ]] || fail "E2E Kotlin rojo."
  [[ $total -eq $catalog_total ]] || fail "E2E corrió $total de $catalog_total casos."
  echo "[GATE] full: $total/$catalog_total tests OK en $(( SECONDS - start )) s"
}

# --- main ---
start_ts=$(date '+%Y-%m-%dT%H:%M:%S')
start=$SECONDS
cases_desc="-"
echo "[GATE] stage=$STAGE tests-en-catalogo=$catalog_total"

classes=()
if [[ "$STAGE" == "case" || "$STAGE" == "jvm" ]]; then
  classes_file="$(mktemp)"
  if ! ( resolve_cases ) > "$classes_file"; then
    rm -f "$classes_file"
    exit 1
  fi
  mapfile -t classes < "$classes_file"
  rm -f "$classes_file"
  if [[ ${#classes[@]} -gt 0 ]]; then
    cases_desc="$(IFS='+'; echo "${classes[*]}")"
  else
    cases_desc="sin-caso-mapa"
  fi
fi
[[ "$STAGE" == "full" ]] && cases_desc="ALL"

if [[ "$STAGE" == "jvm" ]]; then
  if [[ ${#classes[@]} -eq 0 && ${#CASE_PATTERNS[@]} -eq 0 ]]; then cases_desc="ALL"; fi
  if select_jvm_classes "${classes[@]}"; then
    line="$start_ts stage=$STAGE casos=$cases_desc wall=$(( SECONDS - start ))s OK"
    echo "$line" >> "$RUN_LOG"
    echo "[GATE] $line"
    exit 0
  fi
  line="$start_ts stage=$STAGE casos=$cases_desc wall=$(( SECONDS - start ))s ROJO"
  echo "$line" >> "$RUN_LOG"
  echo "[GATE] $line"
  exit 1
fi

if invoke_fast; then
  case "$STAGE" in
    fast) ;;
    case) [[ ${#classes[@]} -gt 0 ]] && invoke_case "${classes[@]}" ;;
    full) invoke_full ;;
  esac
  line="$start_ts stage=$STAGE casos=$cases_desc wall=$(( SECONDS - start ))s OK"
  echo "$line" >> "$RUN_LOG"
  echo "[GATE] $line"
  exit 0
fi

line="$start_ts stage=$STAGE casos=$cases_desc wall=$(( SECONDS - start ))s ROJO"
echo "$line" >> "$RUN_LOG"
echo "[GATE] $line"
exit 1
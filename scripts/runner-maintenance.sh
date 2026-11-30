#!/usr/bin/env bash
# Safe maintenance for Nebula's self-hosted GitHub Actions runner.
# Deliberately preserves runner credentials, registration, diagnostics and tool cache.
set -Eeuo pipefail

MODE="${1:---maintenance}"
RUNNER_HOME="${NEBULA_RUNNER_HOME:-$HOME/.nebula-runners/Nebula-Client}"
WORK_ROOT="$RUNNER_HOME/_work"
GRADLE_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
STALE_MINUTES="${NEBULA_STALE_TMP_MINUTES:-1440}"
PRESSURE_LIMIT="${NEBULA_DISK_PRESSURE_PERCENT:-85}"

log() { printf '[nebula-maintenance] %s\n' "$*"; }

assert_safe_runner_root() {
  case "$RUNNER_HOME" in
    "$HOME"/.nebula-runners/*) ;;
    *)
      log "Refusing unexpected runner root: $RUNNER_HOME"
      exit 2
      ;;
  esac
}

remove_stale_temps() {
  local path
  if [[ -d "$WORK_ROOT/_temp" ]]; then
    while IFS= read -r -d '' path; do
      log "Removing stale runner temp: $path"
      rm -rf -- "$path"
    done < <(find "$WORK_ROOT/_temp" -mindepth 1 -maxdepth 1 -mmin +"$STALE_MINUTES" -print0)
  fi

  while IFS= read -r -d '' path; do
    log "Removing stale Nebula temp: $path"
    rm -rf -- "$path"
  done < <(find /tmp -mindepth 1 -maxdepth 1 -type d -name 'nebula-ci-*' -mmin +"$STALE_MINUTES" -print0 2>/dev/null || true)
}

report_storage() {
  log "Disk space:"
  df -hT "$HOME" /tmp 2>/dev/null || true
  log "Inodes:"
  df -i "$HOME" /tmp 2>/dev/null || true
  for path in "$RUNNER_HOME" "$WORK_ROOT/_temp" "$GRADLE_HOME" /tmp; do
    [[ -e "$path" ]] && du -xsh "$path" 2>/dev/null || true
  done
}

prune_rebuildable_cache_under_pressure() {
  local used inode_used
  used="$(df -P "$HOME" | awk 'NR==2 {gsub(/%/, "", $5); print $5}')"
  inode_used="$(df -Pi "$HOME" | awk 'NR==2 {gsub(/%/, "", $5); print $5}')"
  used="${used:-0}"
  inode_used="${inode_used:-0}"

  if (( used >= PRESSURE_LIMIT || inode_used >= PRESSURE_LIMIT )); then
    log "Pressure detected (disk ${used}%, inodes ${inode_used}%). Pruning only rebuildable/old Gradle cache files."
    if [[ -d "$GRADLE_HOME/daemon" ]]; then
      find "$GRADLE_HOME/daemon" -type f \( -name '*.out.log' -o -name '*.log' \) -mtime +14 -delete
    fi
    if [[ -d "$GRADLE_HOME/caches" ]]; then
      find "$GRADLE_HOME/caches" -mindepth 1 -maxdepth 1 -type d -name 'build-cache-*' -prune -exec rm -rf -- {} +
    fi
    if [[ -d "$GRADLE_HOME/caches/modules-2/files-2.1" ]]; then
      find "$GRADLE_HOME/caches/modules-2/files-2.1" -type f -mtime +90 -delete
      find "$GRADLE_HOME/caches/modules-2/files-2.1" -depth -type d -empty -delete
    fi
  else
    log "Disk healthy (disk ${used}%, inodes ${inode_used}%); preserving Gradle dependencies."
  fi
}

job_cleanup() {
  local workspace="${GITHUB_WORKSPACE:-}"
  if [[ -n "$workspace" && -d "$workspace" ]]; then
    case "$workspace" in
      "$WORK_ROOT/"*)
        for name in build dist .gradle build.log; do
          if [[ -e "$workspace/$name" ]]; then
            log "Removing job output: $workspace/$name"
            rm -rf -- "$workspace/$name"
          fi
        done
        ;;
      *)
        log "Workspace is outside runner work root; skipping workspace cleanup."
        ;;
    esac
  fi

  local tmp="${TMPDIR:-}"
  if [[ -n "$tmp" && -d "$tmp" ]]; then
    case "$tmp" in
      "$WORK_ROOT/_temp/"*|/tmp/nebula-ci-*)
        log "Removing this job's temp directory: $tmp"
        rm -rf -- "$tmp"
        ;;
      *)
        log "TMPDIR is outside Nebula's approved temp roots; leaving it untouched."
        ;;
    esac
  fi
}

maintenance() {
  assert_safe_runner_root
  report_storage
  remove_stale_temps
  prune_rebuildable_cache_under_pressure
  report_storage
}

case "$MODE" in
  --job-cleanup) assert_safe_runner_root; job_cleanup ;;
  --maintenance) maintenance ;;
  *)
    echo "Usage: $0 [--maintenance|--job-cleanup]" >&2
    exit 2
    ;;
esac

#!/usr/bin/env bash
# Safe disk maintenance for the Nebula self-hosted GitHub Actions runner.
# Never touches runner credentials, registration files, diagnostics or tool cache.
set -Eeuo pipefail

MODE="${1:---maintenance}"
RUNNER_HOME="${NEBULA_RUNNER_HOME:-$HOME/.nebula-runners/Nebula-Client}"
WORK_ROOT="$RUNNER_HOME/_work"
GRADLE_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
STALE_MINUTES="${NEBULA_STALE_TMP_MINUTES:-1440}"
PRESSURE_LIMIT="${NEBULA_DISK_PRESSURE_PERCENT:-85}"

log() { printf '[nebula-maintenance] %s\n' "$*"; }

safe_rm_tree() {
  local target="$1"
  case "$target" in
    /tmp/nebula-ci-*)
      [[ -d "$target" ]] && rm -rf -- "$target"
      ;;
    "$WORK_ROOT/_temp/"*)
      [[ -d "$target" || -f "$target" ]] && rm -rf -- "$target"
      ;;
    *)
      log "Refusing unsafe cleanup path: $target"
      return 2
      ;;
  esac
}

report_storage() {
  log "Filesystem capacity:"
  df -hT "$HOME" /tmp 2>/dev/null || true
  log "Inode capacity:"
  df -i "$HOME" /tmp 2>/dev/null || true
  log "Runner and cache usage:"
  for path in "$RUNNER_HOME" "$WORK_ROOT/_temp" "$GRADLE_HOME" /tmp; do
    [[ -e "$path" ]] && du -xsh "$path" 2>/dev/null || true
  done
}

job_cleanup() {
  local workspace="${GITHUB_WORKSPACE:-}"
  if [[ -n "$workspace" && -d "$workspace" ]]; then
    case "$workspace" in
      "$WORK_ROOT/"*)
        for name in build dist .gradle build.log; do
          target="$workspace/$name"
          if [[ -e "$target" ]]; then
            log "Removing job output: $target"
            rm -rf -- "$target"
          fi
        done
        ;;
      *)
        log "Workspace is outside the runner work root; leaving it untouched."
        ;;
    esac
  fi

  local tmp="${TMPDIR:-}"
  if [[ "$tmp" == /tmp/nebula-ci-*` ]]; then
    safe_rm_tree "$tmp"
  fi
}

maintenance() {
  # Guard against accidental use against a different runner installation.
  case "$RUNNER_HOME" in
    "$HOME"/.nebula-runners/*) ;;
    *)
      log "Runner root is outside ~/.nebula-runners; refusing cleanup."
      exit 2
      ;;
  esac

  report_storage

  # Remove only old temporary job directories. Recent/current job data stays.
  if [[ -d "$WORK_ROOT/_temp" ]]; then
    while IFS= read -r -d '' path; do
      log "Removing stale runner temp: $path"
      safe_rm_tree "$path"
    done < <(find "$WORK_ROOT/_temp" -mindepth 1 -maxdepth 1 -mmin +"$STALE_MINUTES" -print0)
  fi

  while IFS= read -r -d '' path; do
    log "Removing stale Nebula temp: $path"
    safe_rm_tree "$path"
  done < <(find /tmp -mindepth 1 -maxdepth 1 -type d -name 'nebula-ci-*' -mmin +"$STALE_MINUTES" -print0 2>/dev/null || true)

  # Keep the warm Gradle dependency cache in normal conditions. Only prune
  # rebuildable/old entries when the home filesystem is under real pressure.
  local used inode_used
  used="$(df -P "$HOME" | awk 'NR==2 {gsub(/%/, "", $5); print $5}')"
  inode_used="$(df -Pi "$HOME" | awk 'NR==2 {gsub(/%/, "", $5); print $5}')"
  used="${used:-0}"
  inode_used="${inode_used:-0}"

  if (( used >= PRESSURE_LIMIT || inode_used >= PRESSURE_LIMIT )); then
    log "Disk/inode pressure detected (disk ${used}%, inodes ${inode_used}%). Pruning rebuildable Gradle cache."
    # Do not delete live lock files or runner tool installations.
    if [[ -d "$GRADLE_HOME/daemon" ]]; then
      find "$GRADLE_HOME/daemon" -type f \( -name '*.out.log' -o -name '*.log' \) -mtime +14 -delete
    fi
    if [[ -d "$GRADLE_HOME/caches" ]]; then
      find "$GRADLE_HOME/caches" -mindepth 1 -maxdepth 1 -type d -name 'build-cache-*' -prune -exec rm -rf -- {} +
    fi
    if [[ -d "$GRADLE_HOME/caches/modules-2/files-2.1" ]]; then
      # Old dependency blobs can be downloaded again by Gradle when required.
      find "$GRADLE_HOME/caches/modules-2/files-2.1" -type f -mtime +90 -delete
      find "$GRADLE_HOME/caches/modules-2/files-2.1" -depth -type d -empty -delete
    fi
  else
    log "Disk healthy (disk ${used}%, inodes ${inode_used}%); preserving Gradle dependency cache."
  fi

  report_storage
}

case "$MODE" in
  --job-cleanup) job_cleanup ;;
  --maintenance) maintenance ;;
  *)
    echo "Usage: $0 [--maintenance|--job-cleanup]" >&2
    exit 2
    ;;
esac

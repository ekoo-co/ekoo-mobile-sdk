#!/usr/bin/env bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SDK_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
REPO_ROOT="$(cd "${SDK_DIR}/../.." && pwd)"

VERSION="${1:-0.1.0}"
DIST_ROOT="${2:-${REPO_ROOT}/.dist/spm}"
WORKTREE_DIR="${DIST_ROOT}/worktree"
BARE_REPO_DIR="${DIST_ROOT}/ekoo-mobile-sdk.git"

rm -rf "${WORKTREE_DIR}" "${BARE_REPO_DIR}"
mkdir -p "${WORKTREE_DIR}"

rsync -a \
	--delete \
	--exclude ".dist" \
	--exclude ".build" \
	--exclude ".swiftpm" \
	--exclude "node_modules" \
	--exclude ".pnpm-store" \
	--exclude ".git" \
	"${REPO_ROOT}/" "${WORKTREE_DIR}/"

git init -q "${WORKTREE_DIR}"
git -C "${WORKTREE_DIR}" add .
git -C "${WORKTREE_DIR}" -c user.name="Ekoo SDK Bot" -c user.email="sdk@ekoo.local" commit -q -m "Release ${VERSION}"
git -C "${WORKTREE_DIR}" tag -f "${VERSION}" >/dev/null
git clone -q --bare "${WORKTREE_DIR}" "${BARE_REPO_DIR}"

printf 'SPM mirror ready\n'
printf 'version=%s\n' "${VERSION}"
printf 'worktree=%s\n' "${WORKTREE_DIR}"
printf 'bare_repo=%s\n' "${BARE_REPO_DIR}"
printf 'file_url=file://%s\n' "${BARE_REPO_DIR}"

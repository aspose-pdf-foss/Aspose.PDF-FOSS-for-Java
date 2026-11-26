#!/usr/bin/env bash
# release_decision.sh -- pure, unit-testable auto-release decision for the
# `push: branches: [main], paths: [pom.xml]` trigger added to
# templates/workflows/maven-central-release.yml.tpl (Phase C, mission-plan
# "pushed-last-updated-to-magical-thunder"). Copied into each product FOSS
# repo by S-110 (foss-java-publish) alongside the workflow template itself,
# same as release-decision.sh was originally designed to be under
# templates/workflows/scripts/ -- relocated here because templates/ is not
# on the write-allowlist (scripts/pipeline/, scripts/ci/ etc. are; see
# scripts/pipeline/commands/governance/path_guard.py ALLOWED_PREFIXES).
#
# This script makes NO network calls and touches no credentials. The
# workflow gathers every input (pom versions at two SHAs, coordinate
# values, tag/marker/Central existence, CI conclusion) and passes them in
# as environment variables; this script is pure decision logic over those
# values, which is what makes it unit-testable without a GitHub Actions
# runner, a real git history, or network access.
#
# Inputs (environment variables):
#   RD_VERSION_BEFORE        pom <version> at github.event.before, or empty
#                             if unknown/unparseable (e.g. before=all-zeros,
#                             pom.xml did not exist at that SHA, multi-commit
#                             push where "before" predates the file).
#   RD_VERSION_AFTER         pom <version> at the current SHA. Required.
#   RD_GROUP_ID               resolved groupId at the current SHA.
#   RD_ARTIFACT_ID            resolved artifactId at the current SHA.
#   RD_EXPECTED_GROUP_ID      expected groupId (the template fills org.aspose).
#   RD_EXPECTED_ARTIFACT_ID   expected artifactId (the template fills {ARTIFACT_ID}).
#   RD_TAG_EXISTS             "true"/"false" -- does v{version} or V{version}
#                             already exist as a tag?
#   RD_MARKER_EXISTS          "true"/"false" -- does the GitHub Release for
#                             that tag already carry maven-central-published.marker?
#   RD_CENTRAL_LIVE           "true"/"false" -- is {version} already live on
#                             repo1.maven.org?
#   RD_CI_STATUS              "success" / "failure" / "pending" / "missing" /
#                             "timeout" -- the Build workflow's conclusion for
#                             the current SHA.
#   RD_AUTO_RELEASE           "true"/"false", default "true" -- repo-level
#                             kill switch (AUTO_RELEASE repository variable).
#
# Output (stdout, two lines):
#   decision=release|skip|fail
#   reason=<code>
#
# Exit code: 0 for release or skip, 1 for fail (a fail must stop the
# workflow loudly -- see maven-central-release.yml.tpl's guard job).
#
# Decision order matters: version-unchanged (a plain dependency/plugin pom
# edit) is checked BEFORE the CI gate, so a red Build run on a non-bump pom
# edit is reported as a harmless skip, not a failure.
set -euo pipefail

auto_release="${RD_AUTO_RELEASE:-true}"
version_before="${RD_VERSION_BEFORE:-}"
version_after="${RD_VERSION_AFTER:?RD_VERSION_AFTER is required}"
group_id="${RD_GROUP_ID:-}"
artifact_id="${RD_ARTIFACT_ID:-}"
expected_group_id="${RD_EXPECTED_GROUP_ID:?RD_EXPECTED_GROUP_ID is required}"
expected_artifact_id="${RD_EXPECTED_ARTIFACT_ID:?RD_EXPECTED_ARTIFACT_ID is required}"
tag_exists="${RD_TAG_EXISTS:-false}"
marker_exists="${RD_MARKER_EXISTS:-false}"
central_live="${RD_CENTRAL_LIVE:-false}"
ci_status="${RD_CI_STATUS:-missing}"

emit() {
  # $1 = decision, $2 = reason
  echo "decision=$1"
  echo "reason=$2"
}

if [ "$auto_release" != "true" ]; then
  emit skip auto_release_disabled
  exit 0
fi

if [ -z "$version_before" ]; then
  emit skip before_sha_unknown
  exit 0
fi

if [ "$version_before" = "$version_after" ]; then
  emit skip version_unchanged
  exit 0
fi

if ! [[ "$version_after" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  emit skip prerelease_or_malformed_version
  exit 0
fi

if [ "$group_id" != "$expected_group_id" ] || [ "$artifact_id" != "$expected_artifact_id" ]; then
  emit skip coordinate_mismatch
  exit 0
fi

if [ "$tag_exists" = "true" ]; then
  emit skip tag_already_exists
  exit 0
fi

if [ "$marker_exists" = "true" ]; then
  emit skip marker_already_exists
  exit 0
fi

if [ "$central_live" = "true" ]; then
  emit skip already_on_central
  exit 0
fi

if [ "$ci_status" != "success" ]; then
  emit fail "ci_not_green:$ci_status"
  exit 1
fi

emit release version_bump_detected
exit 0

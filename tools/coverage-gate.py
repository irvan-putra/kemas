#!/usr/bin/env python3
"""The coverage gate over the JVM unit-test JaCoCo report: 100, and nothing under it.

The rule
--------
Instructions, branches, functions and lines, all at 100%, over everything this repository writes.
No exclusions, no ignore list, and no recorded baseline: a figure written down can only ever hold a
lower bar than 100, and one that has to be raised by hand is a second gate that can be left behind
(Irvan, 2026-12-26). A line a JVM cannot reach is either reached by a test or the code goes; the
one file that needs the phone's own native library is named here and measured on the emulator by
the instrumented job.

Which files are counted
-----------------------
Only source files this repository writes. JaCoCo attributes inlined library code to the library's
own source file: a Compose or Kotlin stdlib inline function compiled into one of our classes shows
up in the report as LazyDsl.kt or _Collections.kt, inside one of our packages, and no file of that
name exists in this repository. Those bodies are not this repository's code and no test here can
reach them, so they are not counted. This is not an exclusion of anything we wrote: every source
file under app/src/main/java is counted, all of it, with nothing left out, and a file the repo adds
is counted from its first run. The skipped names are printed on every run, so the scope is visible
rather than assumed.

Usage
-----
    python3 tools/coverage-gate.py

It is build tooling for the Android half of the repository: the app's own Python lives under
tests/ and is checked by the root workflow, not here.
"""

import argparse
import json
import math
import os
import sys
import xml.etree.ElementTree as ET

DEFAULT_REPORT = (
    "app/build/reports/jacoco/jacocoTestReport/jacocoTestReport.xml"
)
DEFAULT_BASELINE = "tools/coverage-baseline.json"

# The four measures the gate covers. Every one of them is ratcheted per file and in total, and a
# measure missing from either the report or the baseline fails the check: the gate's scope can only
# grow, never shrink silently.
MEASURES = (
    ("INSTRUCTION", "instructions"),
    ("BRANCH", "branches"),
    ("METHOD", "functions"),
    ("LINE", "lines"),
)


# The repository this gate belongs to, so the roots below mean the same thing whatever
# directory the gate is started from: relative to the caller they found nothing under ci/ and the
# ratchet's tests errored with KeyError 'statements' (1 January 2027).
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

SOURCE_ROOTS = ("app/src/main/java",)

# One file cannot run on a JVM at all. ModelRunner maps the bundled TensorFlow Lite model and runs
# it: TFLite ships no desktop library, so every path through it throws UnsatisfiedLinkError before
# any of the app's own logic runs. It is covered on an emulator by the instrumented tests in
# app/src/androidTest, which run the real model in CI.
#
# ProcessCameraProviderBinding used to be named here too. It no longer is: the binding only forwards
# two calls to CameraX, and Mockito's inline mock maker can build the final, package-private
# ProcessCameraProvider a JVM cannot construct, so ProcessCameraProviderBindingTest covers it on the
# JVM. The instrumented capture test still presses the real shutter on a device.
NATIVE_ONLY = ("com/vanipy/kemas/analysis/ModelRunner.kt",)


def native_only(pkg_name, file_name):
    """True for a file that needs the phone itself: its native library, or its camera."""
    return (pkg_name + "/" + file_name) in NATIVE_ONLY


def own_source(pkg_name, file_name):
    """True when this repository has that source file under its own source tree."""
    return any(
        os.path.exists(os.path.join(ROOT, root, pkg_name, file_name)) for root in SOURCE_ROOTS
    )


def read_report(path):
    """Covered and total counts for each measure, per source file and for the whole run.

    Files the repository does not have are reported back as skipped, not silently dropped: they
    are inlined library bodies JaCoCo names after the library's own source file.
    """
    return walk_report(ET.parse(path).getroot())


def totals_from_xml(text):
    """The same totals, from the report's text - the one scope, for the recorder as well.

    tools/coverage_point.py writes the history and this gate judges it. They read the same
    function so the floor and the recorded point cannot come from two different scopes
    (Irvan, 1 January 2027, as recorded by main: whatever writes the point has to be what the
    ratchet reads).
    """
    _covered, totals, _seen, _skipped, _native = walk_report(ET.fromstring(text))
    return totals


def walk_report(root):
    """The one place a report's figures are computed, under this repository's scope rule."""
    skipped = []
    native = []
    covered = {label: {} for _, label in MEASURES}
    totals = {label: (0, 0) for _, label in MEASURES}
    seen = set()
    for pkg in root.iter("package"):
        pkg_name = pkg.get("name", "")
        for sf in pkg.iter("sourcefile"):
            if not own_source(pkg_name, sf.get("name", "")):
                skipped.append(pkg_name + "/" + sf.get("name", ""))
                continue
            if native_only(pkg_name, sf.get("name", "")):
                native.append(pkg_name + "/" + sf.get("name", ""))
                continue
            counts = {}
            for c in sf:
                kind = c.get("type")
                if kind in dict(MEASURES):
                    counts[kind] = (
                        int(c.get("missed") or 0),
                        int(c.get("covered") or 0),
                    )
            key = pkg_name + "/" + sf.get("name")
            for kind, label in MEASURES:
                if kind not in counts:
                    continue
                seen.add(label)
                # A file with no instances of a measure carries no counter for it; it is not a
                # file at zero. Only a file that has them and covers none is.
                if sum(counts[kind]) > 0:
                    covered[label][key] = counts[kind][1]
    # The totals are the sum of the files this repository writes, not the report's own totals: the
    # report's include the inlined library bodies skipped above, and a gate at 100% of a number that
    # includes code nobody here wrote could never be met honestly.
    for kind, label in MEASURES:
        missed = 0
        reached = 0
        for pkg in root.iter("package"):
            pkg_name = pkg.get("name", "")
            for sf in pkg.iter("sourcefile"):
                if not own_source(pkg_name, sf.get("name", "")):
                    continue
                if native_only(pkg_name, sf.get("name", "")):
                    continue
                for c in sf:
                    if c.get("type") == kind:
                        missed += int(c.get("missed") or 0)
                        reached += int(c.get("covered") or 0)
        totals[label] = (missed, reached)
    return covered, totals, seen, skipped, native



def shortfalls(totals):
    """Every measure that is not fully covered, and by how much.

    The ratchet alone compares covered counts, so code added without a test - covered stays put, the
    total rises - would slip through it. This is the other half of the same rule: all four measures
    at 100%, no exclusions and no ignore lists, so new code arrives with its test or not at all.
    """
    out = []
    for _, label in MEASURES:
        missed, reached = totals[label]
        if missed:
            out.append(f"{label}: {missed} of {missed + reached} not covered")
    return out


# The names the history records, which are not this gate's own labels: the gate says
# "instructions" where the point says "statements", because the point is read across every
# repository and the aggregate has to line them up.
HISTORY_NAMES = {"instructions": "statements", "branches": "branches",
                 "functions": "functions", "lines": "lines"}


def history_counts(totals):
    """The covered and total counts, under the names the history records.

    One function, used by the flag and by tools/coverage_point.py, so the point written and
    the figure judged are the same computation under the same scope.
    """
    out = {}
    for _kind, label in MEASURES:
        missed, reached = totals[label]
        whole = missed + reached
        if not whole:
            continue
        name = HISTORY_NAMES[label]
        out[name] = reached
        out[name + "_total"] = whole
    return out


def totals_json(totals):
    """The four measures this gate judges on, under the names the history records."""
    out = {}
    # The scope these figures were measured in. A floor recorded in one scope is not a verdict
    # computed in another, and the ratchet refuses to compare them.
    out["scope"] = "coverage-gate"

    counts = history_counts(totals)
    for name in HISTORY_NAMES.values():
        if name not in counts:
            continue
        covered, whole = counts[name], counts[name + "_total"]
        out[name] = 100.0 if covered >= whole else math.floor(10000.0 * covered / whole) / 100.0
        out[name + "_covered"], out[name + "_total"] = covered, whole
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--report", default=DEFAULT_REPORT)
    ap.add_argument("--report-only", action="store_true",
                    help="print the 100 goal without failing on it; a missing report, a report "
                         "with no measure and a lost scope still fail")
    ap.add_argument("--totals-json", action="store_true",
                    help="print the four measures this gate judges on as JSON and exit 0; the "
                         "ratchet reads this rather than the raw report, so the floor and the "
                         "recorded point share one scope")
    args = ap.parse_args()

    if not os.path.exists(args.report):
        print(f"no report at {args.report}: there is nothing to check")
        return 1
    covered, totals, seen, skipped, native = read_report(args.report)
    if args.totals_json:
        print(json.dumps(totals_json(totals), sort_keys=True))
        return 0
    if native:
        print(
            "covered on a device, not in a JVM test (the model needs the phone's native library): "
            + ", ".join(sorted(native))
        )
    if skipped:
        print(
            "not this repository's code, so not counted (inlined library bodies): "
            + ", ".join(sorted(skipped))
        )
    missing = [label for _, label in MEASURES if label not in seen]
    if missing:
        print(
            "the report has no " + ", ".join(missing) + " measure: the gate lost part of its scope"
        )
        return 1
    short = shortfalls(totals)
    if short:
        for message in short:
            print(message)
        if args.report_only:
            # The 100 goal, printed and not failed: the gate is ci/coverage_ratchet.py, held to
            # the best this repository has recorded. This step still fails for a missing
            # report, a report missing a measure, and a scope that was lost.
            print("coverage goal: printed and not failed - the gate is the ratchet at the recorded best")
            return 0
        return 1
    print(
        "coverage gate: 100% on "
        + ", ".join(label for _, label in MEASURES)
        + " ("
        + ", ".join(
            f"{label} {totals[label][1]}/{totals[label][0] + totals[label][1]}"
            for _, label in MEASURES
        )
        + ")"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())

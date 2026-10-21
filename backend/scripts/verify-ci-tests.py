"""Fail CI when Surefire reports missing, failed, or skipped database tests."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument("reports", type=Path)
args = parser.parse_args()
reports = sorted(args.reports.glob("TEST-*.xml"))
if not reports:
    raise SystemExit("No Surefire reports found")
totals = dict(tests=0, failures=0, errors=0, skipped=0)
database_tests = 0
foundation_tests = 0
for report in reports:
    suite = ET.parse(report).getroot()
    for key in totals:
        totals[key] += int(suite.get(key, "0"))
    if "IntegrationTests" in suite.get("name", ""):
        database_tests += int(suite.get("tests", "0"))
    if suite.get("name", "").endswith("DatabaseFoundationIntegrationTests"):
        foundation_tests += int(suite.get("tests", "0"))
print(f"Surefire: {totals}; database tests: {database_tests}; foundation: {foundation_tests}")
if not totals["tests"] or not database_tests or not foundation_tests:
    raise SystemExit("Required test suites did not execute")
if any(totals[key] for key in ("failures", "errors", "skipped")):
    raise SystemExit("Tests failed, errored, or were skipped")

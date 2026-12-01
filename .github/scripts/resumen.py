#!/usr/bin/env python3
"""Convierte los resultados de las pruebas del motor en anotaciones legibles de GitHub."""
import glob
import os
import xml.etree.ElementTree as ET


def annotate(level, title, lines):
    if lines:
        text = "\n".join(lines).replace("%", "%25").replace("\r", "").replace("\n", "%0A")
        print(f"::{level} title={title}::{text[:6000]}")


passed, failed = [], []
for path in glob.glob("app/build/test-results/testReleaseUnitTest/*.xml"):
    for case in ET.parse(path).iter("testcase"):
        problem = case.find("failure")
        if problem is None:
            passed.append(case.get("name"))
        else:
            failed.append(f"{case.get('name')}: {problem.get('message', '')[:900]}")
annotate("notice", f"Pruebas del motor superadas ({len(passed)})", [", ".join(passed)])
annotate("error", f"Pruebas del motor fallidas ({len(failed)})", failed)
if os.path.exists("app/build/rhino-probe.txt"):
    with open("app/build/rhino-probe.txt", encoding="utf-8") as probe:
        annotate("notice", "JavaScript admitido", probe.read().splitlines())

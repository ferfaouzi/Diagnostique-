"""Builds the initial knowledge pack shipped with the app.
Usage: python3 tools/knowledge/build_packs.py
Output: app/src/main/assets/knowledge/base_pack.json"""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from kb import Pack, T
from base_1_structure import structure
from base_2_tests import refs, tests
from base_3_faults import repairs, faults, live_rules
from dtc_generic import CODES, SAFETY

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))

p = Pack("base-generic", 1, T("Base générique Auto Expert", "Auto Expert generic base", "القاعدة العامة"),
         T("Base initiale générique : symptômes, questions, pannes, tests, valeurs de référence génériques et codes SAE génériques. "
           "Aucune donnée constructeur. Les pourcentages sont des estimations issues de poids d'expert.",
           "Initial generic base: symptoms, questions, faults, tests, generic reference values and generic SAE codes. No manufacturer data."))
structure(p); refs(p); tests(p); repairs(p); faults(p); live_rules(p)
for code, fr, en, system in CODES:
    p.dtc(code, fr, en, system, SAFETY.get(code))

# ---- integrity checks (fail the build on broken references)
d = p.d
ids = lambda k: {x["id"] for x in d[k]}
tests_ids, repair_ids, ref_ids, sec_ids, sym_ids = ids("tests"), ids("repairs"), ids("referenceValues"), ids("sections"), ids("symptoms")
q_answers = {(q["id"], a["id"]) for q in d["questions"] for a in q["answers"]}
rule_ids = ids("liveRules")
errors = []
for k in ["sections", "symptoms", "questions", "faults", "tests", "referenceValues", "repairs", "parts", "liveRules"]:
    all_ids = [x["id"] for x in d[k]]
    dup = {i for i in all_ids if all_ids.count(i) > 1}
    if dup: errors.append(f"duplicate {k}: {dup}")
for f in d["faults"]:
    if f["system"] not in sec_ids: errors.append(f"{f['id']}: unknown section {f['system']}")
    for t in f["tests"]:
        if t not in tests_ids: errors.append(f"{f['id']}: unknown test {t}")
    if f.get("repair") and f["repair"] not in repair_ids: errors.append(f"{f['id']}: unknown repair {f['repair']}")
    for e in f["evidence"]:
        k = e["evidence"]; kind, body = k.split(":", 1)
        if kind == "sym" and body not in sym_ids: errors.append(f"{f['id']}: unknown symptom {body}")
        if kind == "ans":
            qid, aid = body.split("=")
            if (qid, aid) not in q_answers: errors.append(f"{f['id']}: unknown answer {body}")
        if kind == "test" and body.split("=")[0] not in tests_ids: errors.append(f"{f['id']}: unknown test {body}")
        if kind == "obd" and body not in rule_ids: errors.append(f"{f['id']}: unknown live rule {body}")
for t in d["tests"]:
    if t["system"] not in sec_ids: errors.append(f"{t['id']}: unknown section {t['system']}")
    for r in t["referenceValues"]:
        if r not in ref_ids: errors.append(f"{t['id']}: unknown ref {r}")
for x in d["dtcs"]:
    if x["system"] and x["system"] not in sec_ids: errors.append(f"{x['code']}: unknown section {x['system']}")
codes = [x["code"] for x in d["dtcs"]]
if len(codes) != len(set(codes)): errors.append("duplicate DTC codes")
for q in d["questions"]:
    for a in q["answers"]:
        for imp in a.get("implies", []):
            if imp.startswith("sym:") and imp[4:] not in sym_ids: errors.append(f"{q['id']}: implies unknown {imp}")
if errors:
    print("\n".join(errors)); sys.exit(1)

out = os.path.join(ROOT, "app", "src", "main", "assets", "knowledge")
os.makedirs(out, exist_ok=True)
p.write(os.path.join(out, "base_pack.json"))
print({k: len(v) for k, v in d.items() if isinstance(v, list)})

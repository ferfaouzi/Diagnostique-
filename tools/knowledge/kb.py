"""Helpers to author knowledge packs in Python and export them as JSON.

The JSON produced here is the format accepted by the app's pack importer
(see docs/FORMAT_PACKS.md). Authoring rules:
- generic data only, flagged scope=GENERIC; never manufacturer values;
- reference values always carry unit + measuring conditions + source note;
- strengths are expert weights (likelihood ratios), not statistics.
"""
import json

def T(fr, en="", ar=""):
    return {"fr": fr, "en": en, "ar": ar}

def app(fuels=None, asp=None, inj=None):
    a = {}
    if fuels: a["fuels"] = fuels
    if asp: a["aspirations"] = asp
    if inj: a["injections"] = inj
    return a

P = ["PETROL"]; D = ["DIESEL"]; PD = ["PETROL", "DIESEL"]
TURBO = ["TURBO"]

S = dict(EX="EXCLUDES", SA="STRONG_AGAINST", MA="MODERATE_AGAINST", WA="WEAK_AGAINST",
         WF="WEAK_FOR", MF="MODERATE_FOR", SF="STRONG_FOR", C="CONFIRMS")

def ev(**kw):
    raise NotImplementedError

def links(spec):
    """spec: list of (key, strengthShort)"""
    return [{"evidence": k, "strength": S[s]} for k, s in spec]

def testlinks(test_id, fail="SF", pass_="SA"):
    """Typical: failing the test supports the cause, passing argues against it."""
    return [(f"test:{test_id}=FAIL", fail), (f"test:{test_id}=PASS", pass_)]

class Pack:
    def __init__(self, pack_id, version, title, description, author="Auto Expert Diagnostic"):
        self.d = {"packId": pack_id, "version": version, "title": title, "description": description,
                  "author": author, "sections": [], "symptoms": [], "questions": [], "faults": [],
                  "tests": [], "referenceValues": [], "repairs": [], "parts": [], "dtcs": [], "liveRules": []}

    def section(self, id, name, groups, desc=None):
        x = {"id": id, "name": name, "groups": groups}
        if desc: x["description"] = desc
        self.d["sections"].append(x)

    def symptom(self, id, name, category, primary=True, applicability=None, safety=None, note=None):
        x = {"id": id, "name": name, "category": category, "primary": primary}
        if applicability: x["applicability"] = applicability
        if safety: x["safety"] = safety
        if note: x["safetyNote"] = note
        self.d["symptoms"].append(x)

    def question(self, id, text, answers, askIf=None, applicability=None, priority=0):
        x = {"id": id, "text": text, "answers": [
            {"id": a[0], "text": a[1], **({"implies": a[2]} if len(a) > 2 else {})} for a in answers]}
        if askIf: x["askIf"] = askIf
        if applicability: x["applicability"] = applicability
        if priority: x["priority"] = priority
        self.d["questions"].append(x)

    def fault(self, id, system, name, desc, evidence, tests=(), repair=None, fuels=None, asp=None, inj=None,
              freq="OCCASIONAL", safety=None, note=None, kind="MECHANICAL", parts=()):
        ev_spec = list(evidence)
        for t in tests:
            # every listed test feeds back into the probabilities unless declared explicitly
            if not any(k.startswith(f"test:{t}=") for k, _ in ev_spec):
                ev_spec += testlinks(t)
        x = {"id": id, "name": name, "description": desc, "system": system,
             "applicability": app(fuels, asp, inj), "frequency": freq,
             "evidence": links(ev_spec), "tests": list(tests), "kind": kind, "parts": list(parts)}
        if repair: x["repair"] = repair
        if safety: x["safety"] = safety
        if note: x["safetyNote"] = note
        self.d["faults"].append(x)

    def test(self, id, system, name, steps, expected, passc, failc, tools=(), refs=(), cost=2, safety=None, note=None,
             fuels=None):
        x = {"id": id, "name": name, "system": system, "tools": list(tools), "steps": steps, "expected": expected,
             "passConclusion": passc, "failConclusion": failc, "referenceValues": list(refs), "cost": cost}
        if safety: x["safety"] = safety
        if note: x["safetyNote"] = note
        if fuels: x["applicability"] = app(fuels)
        self.d["tests"].append(x)

    def ref(self, id, name, unit, conditions, source, min=None, max=None, fuels=None, scope="GENERIC"):
        x = {"id": id, "name": name, "unit": unit, "conditions": conditions, "source": source, "scope": scope}
        if min is not None: x["min"] = min
        if max is not None: x["max"] = max
        if fuels: x["applicability"] = app(fuels)
        self.d["referenceValues"].append(x)

    def repair(self, id, name, steps, verification=(), safety=(), parts=(), difficulty=2):
        self.d["repairs"].append({"id": id, "name": name, "steps": steps, "verification": list(verification),
                                  "safety": list(safety), "parts": list(parts), "difficulty": difficulty})

    def part(self, id, name, system):
        self.d["parts"].append({"id": id, "name": name, "system": system})

    def dtc(self, code, fr, en, system="", safety=None):
        x = {"code": code, "description": T(fr, en), "system": system, "scope": "GENERIC"}
        if safety: x["safety"] = safety
        self.d["dtcs"].append(x)

    def rule(self, id, finding, conditions, state="ANY", fuels=None):
        x = {"id": id, "finding": finding, "conditions": [
            {"param": c[0], "op": c[1], "value": c[2], **({"value2": c[3]} if len(c) > 3 else {})} for c in conditions],
             "state": state}
        if fuels: x["applicability"] = app(fuels)
        self.d["liveRules"].append(x)

    def write(self, path):
        with open(path, "w", encoding="utf-8") as f:
            json.dump(self.d, f, ensure_ascii=False, indent=1)

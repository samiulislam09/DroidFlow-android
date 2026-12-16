#!/usr/bin/env python3
"""Standard-library integrity/structure checks; deliberately not a JSON Schema engine."""
import argparse
import hashlib
import json
from pathlib import Path


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--companion", type=Path)
    args = parser.parse_args()
    root = Path(__file__).resolve().parent.parent
    manifest = json.loads((root / "protocol/manifest.json").read_text())
    for relative, expected in manifest.items():
        content = (root / relative).read_bytes()
        assert hashlib.sha256(content).hexdigest() == expected, f"Contract changed: {relative} (update both copies and manifest)"
        if args.companion:
            assert content == (args.companion / relative).read_bytes(), f"Companion differs: {relative}"
    if args.companion:
        assert (root / "protocol/manifest.json").read_bytes() == (args.companion / "protocol/manifest.json").read_bytes()
    schema = json.loads((root / "protocol/v1/envelope.schema.json").read_text())
    registry = json.loads((root / "protocol/v1/registry.json").read_text())
    assert len({item["type"] for item in registry}) == len(registry)
    for item in registry:
        assert item["payload"] in schema["$defs"]
        assert item["status"] in ("foundation", "reserved")
    cases = json.loads((root / "protocol/v1/fixtures/cases.json").read_text())
    for case in cases:
        path = Path(case["file"])
        assert len(path.parts) == 1 and path.suffix == ".json"
        value = json.loads((root / "protocol/v1/fixtures" / path).read_text())
        assert isinstance(value, dict) and isinstance(case["valid"], bool)
    print(f"PASS: {len(manifest)} integrity checks, {len(registry)} registry entries, {len(cases)} fixture structures" + (", companion byte equality" if args.companion else ""))


if __name__ == "__main__":
    main()

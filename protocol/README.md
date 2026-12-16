# Versioned protocol contracts

v1 is the draft 1.0 specification. docs/PROTOCOL.md, schema, registry and fixtures must remain byte-identical in both repositories. No third shared package is needed. The registry separates offline foundation types from reserved feature contracts. Neither status means end-to-end implementation.

Run `python3 scripts/check_contracts.py` for integrity and structural checks; use `--companion PATH` to compare a companion checkout. The script has no third-party dependencies and is not a full JSON Schema validator. Kotlin and Swift tests parse the same acceptance/rejection fixture list. protocol/manifest.json pins each shared file SHA-256.

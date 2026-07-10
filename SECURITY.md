# Security Policy

## Reporting a vulnerability

Please **do not** open a public issue for security vulnerabilities. Instead, use
GitHub's private vulnerability reporting (the "Report a vulnerability" button under
the repository's **Security** tab), or open a minimal private channel with the
maintainers.

Because SkipperKit holds an accessibility service (broad read access to on-screen
content for its scoped apps) and can dispatch taps, the areas of most interest are:

- anything that could widen the service's package scope without explicit user action,
- the remote-config fetch path (HTTPS-only, bounded, falls back to bundled),
- any path that could cause an unintended tap (the engine clicks; discovery and
  Teach Mode only *propose* and require user confirmation),
- the one-tap contribution path — both the on-device side (`ContributionPort`
  builds a payload of skip plus taught custom buttons; `ContributionSender` POSTs
  over HTTPS only; nothing about what the user watches leaves the device) and the
  ingestion side (validation, risky-word filter, custom buttons land in PRs
  disabled-by-default, human merge required to publish).

## Remote config signing

The remote config is only applied when its detached signature verifies against
the maintainer public key bundled in the app (`config/ConfigSignature.kt` —
ECDSA P-256 over the exact published bytes, fetched from `<configUrl>.sig`).
A missing or invalid signature is logged and ignored; the app falls back to
its cached, then bundled identifiers. Note the rollout consequence: builds
with verification enabled ignore remote updates entirely until a `.sig` is
published alongside `config.json` — bundled identifiers keep working, so this
degrades gracefully rather than breaking. The private key is handled like the
release keystore: a local gitignored file (`config-signing-key.pem`) or a CI
secret, never committed. Sign a payload with `tools/sign-config.sh`. Forks
must generate their own keypair and replace `PUBLIC_KEY_B64`.

## Scope reminder

SkipperKit reads only the accessibility node tree of its scoped apps (the built-ins
plus any app the user explicitly adds) and never captures the screen, runs OCR, or
analyzes media. Reports that depend on disabling these guarantees are out of scope.

We aim to acknowledge reports within a few days.

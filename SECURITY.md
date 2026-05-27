# Security Policy

EquiTrack handles government asset ledger data and authentication tokens. We take security reports seriously.

## Supported Versions

Active development happens on the `main` branch. Only the latest commit on `main` receives security fixes during the current pre-1.0 phase.

| Version       | Supported |
| ------------- | --------- |
| `main` (HEAD) | Yes       |
| Older commits | No        |

## Reporting a Vulnerability

**Do not open a public GitHub issue for security vulnerabilities.**

Please report suspected vulnerabilities privately via one of the following channels:

- GitHub Security Advisories — use the **"Report a vulnerability"** button under the Security tab of this repository (preferred).
- Email the maintainer directly at the address listed in the repository's `CODEOWNERS` file.

When reporting, include:

1. A description of the vulnerability and its potential impact.
2. Steps to reproduce, including any proof-of-concept code or curl commands.
3. The commit SHA or version where the issue was observed.
4. Your suggested remediation, if any.

## Response Expectations

- **Acknowledgement:** within 3 business days.
- **Initial assessment:** within 7 business days (severity classification + remediation plan).
- **Fix and disclosure:** coordinated with the reporter; credit given in release notes unless anonymity is requested.

## Out of Scope

- Vulnerabilities in third-party dependencies that already have a published Common Vulnerabilities and Exposures (CVE) entry and are tracked by Dependabot.
- Issues that require physical access to a developer machine.
- Social engineering attacks against contributors.
- Dev-only credentials in [`deploy/keycloak/realm-export.json`](deploy/keycloak/realm-export.json) — these are placeholder secrets intended for local development only and must be replaced before any non-local deployment.

## Secure Coding Practices

This repository enforces the following security baselines via Continuous Integration (CI):

- CodeQL static analysis on every push (Java + JavaScript).
- Dependabot weekly updates for Maven, npm, Docker, and GitHub Actions.
- SonarQube quality gate including security hotspots.
- No secrets in source — secrets are sourced from HashiCorp Vault at runtime.

Thank you for helping keep EquiTrack and its users safe.

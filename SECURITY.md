# Security Policy

## Supported Versions

The `main` branch is the active development branch. Security fixes are applied there first.

## Reporting a Vulnerability

Please do not open a public issue for sensitive security reports. Contact the maintainer privately and include:

- Affected component and version or commit.
- Reproduction steps.
- Impact assessment.
- Suggested fix if available.

## Secret Handling

Never commit real API keys, database passwords, JWT secrets, production `.env` files, or uploaded documents. Use `.env.example` as a template and rotate any secret that was accidentally committed.

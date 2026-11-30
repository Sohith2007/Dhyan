# Security

Security fixes target the latest release and `main`; older versions do not have
a separate maintenance branch.

Use the repository's **Security → Report a vulnerability** option for sensitive
reports once the maintainer enables GitHub private vulnerability reporting.
If that option is unavailable, open an issue asking for a private contact route
without disclosing the vulnerability. Do not include exploits, private data,
credentials, notification contents, or browsing history in public issues.

Include affected versions, Android version, impact, and sanitized reproduction
steps in the private report. Response times are not guaranteed.

Maintainer setup: enable private vulnerability reporting and secret scanning
where available, protect `main`, and restrict the `release` environment to
trusted version tags and approved maintainers.

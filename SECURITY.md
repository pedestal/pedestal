# Security Policy

## Reporting a Vulnerability

Please **do not** report security vulnerabilities in public GitHub issues, pull requests, or discussions, or in the
Clojurians Slack.

Instead, report them privately through GitHub:
[**Report a vulnerability**](https://github.com/pedestal/pedestal/security/advisories/new).
Your report, and the discussion that follows, stays private between you and the Pedestal maintainers until a
security advisory is published.

Please include as much of the following as you can:

- The affected Pedestal modules and versions (for example, `io.pedestal/pedestal.service` 0.8.3).
- The connector in use (Jetty, Http-Kit, ...), if it matters.
- A description of the vulnerability and its impact: what can an attacker do?
- Steps to reproduce: ideally a minimal service, a request (such as a `curl` command), or a failing test.
- Any workaround or fix you have in mind.

## What to Expect

A maintainer will acknowledge your report and work with you to confirm the problem and understand its impact.
If you'd like to contribute the fix, we can work on it together in a temporary private fork, so that it isn't
disclosed before it is released.

Once a fix is released, we publish a [security advisory](https://github.com/pedestal/pedestal/security/advisories)
(requesting a CVE identifier where appropriate) that credits you, unless you prefer otherwise.

Please keep the details private until the advisory is published.

## Vulnerabilities in Dependencies

Report vulnerabilities in Pedestal's dependencies, such as Jetty, to those projects. Once such a vulnerability is
public and fixed upstream, feel free to open a regular issue asking us to upgrade the dependency.

If you're not sure whether a problem is in Pedestal or in one of its dependencies, report it to us privately.

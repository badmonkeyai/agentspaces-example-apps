# Security Policy

The AgentSpaces example apps show how to build fleets of agents on the released
AgentSpaces libraries. They are teaching and demonstration code: each one runs
on a laptop, on loopback, with scripted or fixture models by default. The
examples inherit the security model of the AgentSpaces core (signed,
self-certifying peers and agents, mutual TLS between peers by default; the
threat model in the AgentSpaces specification, SPEC §11).

## Reporting a vulnerability

Please report vulnerabilities **privately** via GitHub's security advisories:

> https://github.com/badmonkeyai/agentspaces-example-apps/security/advisories/new

A vulnerability in the AgentSpaces core libraries belongs in the core
repository's advisories:
https://github.com/badmonkeyai/AgentSpaces/security/advisories/new

A vulnerability in a framework integration (Spring AI, LangChain4j, Micronaut,
TypeScript and the others) belongs in that integration's repository.

Do not open public issues for suspected vulnerabilities, and do not include
exploit details in public discussions until a fix is released.

We will acknowledge your report within five business days, keep you informed of
progress, credit you in the advisory unless you prefer otherwise, and
coordinate the disclosure timeline with you. There is currently no bug bounty
program.

Questions can be sent to `oss [at] badmonkey.ai`

## Scope

In scope: anything in this repository that would mislead a developer who copies
an example into production, or that is unsafe as shipped. For example:
- a committed secret, key, token, or keystore;
- an example that turns off a core protection (TLS, signature checks, the
  authorizer) without saying so in its README;
- a pattern an example teaches that lets an untrusted peer or document act with
  more authority than the example claims, such as a reranker or guardrail
  example whose stated protection doesn't hold;
- a dependency with a known vulnerability that a release of the example pins;
- a page in `docs/reports/` that loads script from a source other than this
  repository.

Out of scope: the fixed demo operator tokens (such as `opscenter-operator`)
and the loopback-only defaults the examples use so they run without setup.
They exist to make the demo run. Replace them in any real deployment.

## Supported versions

The examples track the latest AgentSpaces release. Only the `main` branch
receives fixes.

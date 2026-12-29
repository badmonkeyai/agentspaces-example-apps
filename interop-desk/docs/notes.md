# Security and what the example found

This document covers the security profile the interop desk runs under and what building it found in the libraries.

## Security note

This example runs under `agentspaces.security.profile=dev-local` and binds Micronaut HTTP to `127.0.0.1` so it starts
offline with zero key setup. Outside `dev-local`, `ServedAgents` requires a group content key
(`agentspaces.groups[0].content-key`) so checkpoints and session logs are encrypted at rest and in
flight.

## What the example found

- **Spring AI Agent's `SessionFeature` writes a run's turns only when the run ends.** It appends the run's conversation
  after the turns already in the session, and it fails only when the session holds more turns than the run's own
  conversation. In this desk, the specialist writes 2 turns during the run and the desk's own conversation also holds 2,
  so the check passes and the desk's turns are dropped without a warning. The desk therefore serves with
  `session=none` and writes its turn as it makes it, through the fleet's session advisors
  (`FleetSessionAdvisors`, `ChatMemory.CONVERSATION_ID` set to the case's session). A served agent that shares its
  session with other writers during a run needs this, or a `SessionFeature` that appends by turn rather than by count.
- **With session memory on and no `SessionService` bean, served agents run without session memory and nothing is
  logged.** The autoconfiguration warns for two or more beans, and for a missing `spring-ai-agent-session`, but not
  for none.
- **The guardrail screens what the desk sends, not what the log keeps.** The log holds the customer's card and email as
  they were written, and so does the desk's own turn. A deployment that must not store them screens before the write,
  or keeps the `conversations` space on peers allowed to hold them.

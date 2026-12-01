# Where Spring AI and TypeSafe come in

Written for: Spring AI developers who want to see the model client, the lease advisor, and the TypeSafe judge in place.

**Spring AI.** The drafter is a `ChatClient` over `FleetChatModel` from `agentspaces-springai`,
so its prompt is a `ModelRequest` entry that the model-server peer takes and answers with its
own `ChatModel` bean; with the `haiku-live` profile that bean is Spring AI's `AnthropicChatModel`
from the Anthropic auto-configuration (`spring.ai.anthropic.*`), and without it the fixture.
`TakeLeaseAdvisor` on the drafter's client renews the ticket's take lease, from now, once before each
non-streamed model call, so a call has the 20 s of the lease. The drafter's model client therefore waits
at most 15 s (`agentspaces.springai.model-client.timeout`), and `JevFleet.DrafterConfig` refuses to build the
drafter when that wait is not shorter than `Drafter.LEASE`. A call that outlasts its wait fails the draft,
the take lapses, and the ticket reappears for whichever drafter is alive.
`agentspaces.security.grants.model-serve` names the model-server peer, so every drafter checks
that a response came from it. The launcher sets that grant on every peer from the model-server's
pinned identity; it is enforced under the `dev-local` profile too.

**TypeSafe.** The judge builds a `JevJudge` with three criteria and asks one System One
request with the three triage questions of the original post's support-ticket example, then
one more for the judge's verdict on the reply. The `spring-ai-starter-typesafe` starter contributes the
`TypeSafeClient` when `spring.ai.typesafe.api-key` is set (the `jev-live` profile); otherwise the
`FixtureJev` bean does. `JevSelfRefineAdvisor` is deliberately absent: the retry is the space's
business, and the judge's `feedback()` rides the retry ticket into the next prompt.

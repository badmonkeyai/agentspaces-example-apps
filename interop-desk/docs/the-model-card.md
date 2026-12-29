# The model card

This document explains how the desk's model is published as a signed `ModelCard` and how each framework resolves it.

Only the model server's configuration names `desk-model`. With `agentspaces.springai.model-server.card.publish=true`,
`ModelCards.Publisher` in `agentspaces-springai-core` publishes a signed `ModelCard` for it (task `chat`, itself as the
server) to the group's discovery and refreshes it before its lease runs out. Every caller resolves an authorized card
(permitted `Authorizer.Operation.MODEL_SERVE` for both issuer and server) via `ModelCards.resolve(...)`:

- the desk passes the card's model on its Spring AI request;
- Embabel's LLM is named by its role (`fleet`), reuses the auto-configured `fleetChatModel` bean, and resolves the card
  lazily in its `FleetChatOptions` converter, since Embabel otherwise names its LLM on each request;
- the LangChain4j specialist builds its fleet chat model from the card on its first consultation, with `TakeLeaseListener`
  and a managed `FleetScheduler`.

The fleet test checks that the card reaches the customer's peer in another process, exercises billing, delivery, refusal,
pass, custom `aspace.session` propagation, reactive `TopicCloud` publication, and cross-replica checkpoint failover.

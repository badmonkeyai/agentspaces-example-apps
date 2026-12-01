# The cast

Written for: developers who want to know which peer runs on which framework, and what each one brings.

| Peer | Framework and library | Vendor (served model) | Hall services | Other roles |
|---|---|---|---|---|
| [`grok`](grok-peer.md) | plain Java, `agentspaces-runtime` + `agentspaces-langchain4j` | xAI (`grok-4`) | x-search, social-sentiment, buzz | analyst-grok ballot |
| [`gpt`](gpt-peer.md) | Spring Boot 4.1, starter + `agentspaces-springai` | OpenAI (`gpt-5`) | filings, fundamentals, options-chain, chart | analyst-gpt ballot; the `vectors` asset; the filing room; a desk executor |
| [`claude`](claude-peer.md) | Micronaut 5.2, `agentspaces-micronaut-langchain4j` + `-mcp` | Anthropic (`claude-opus-4-6`) | entity-lookup, document-digest, report, deck | analyst-claude ballot; a desk executor; MCP import and export (off by default) |
| [`planner`](planner-peer.md) | Spring Boot 4.1, starter + `agentspaces-springai` + console | none (calls the fleet) | the chair | join, propose, estimate, decision, position book, ledger, the archive, console, a desk executor |
| [`search`](search-peer.md) | plain Java | none | web-search | the newcomer: started late to show a service picked up by a running chair |
| [`graph`](graph-peer.md) | Clojure, `agentspaces-clj` + DataScript | none | the `graph` asset | an asset peer with no agent: subscribes, transacts, answers |

Without a key a peer serves a scripted model that answers from fixtures about two fictional
tickers, ACME Robotics and Nimbus Cloud. So the whole scenario runs offline and gives the same
result every time.

Each vendor's persona decides its thesis:

- Grok reads the street.
- GPT reads the numbers.
- Claude reads the risk factors.

So ACME splits buy-buy-hold, and Nimbus hold-sell-sell.

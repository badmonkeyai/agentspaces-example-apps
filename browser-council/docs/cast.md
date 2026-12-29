# The cast

Written for: anyone who wants to meet the senators before watching them vote.

| Seat | Kind | Peer | Bio |
| --- | --- | --- | --- |
| The Speaker | `@Propose` and `@OnDecision` | speaker | Puts each motion to the committee and brings the gavel down. |
| Mr Never | scripted | speaker | Has voted nay since the committee was founded, on principle and on everything. |
| Ms Always | scripted | speaker | Believes every motion deserves a chance, and gives it one. |
| The Coin | scripted, seeded | speaker | Decides by a seeded coin; insists the coin is wise. |
| Senator Pork | scripted | speaker | Votes aye on any motion that mentions Nebraska, and on nothing else. |
| The Fence | scripted, abstains | speaker | Has never come down on either side, and sees no reason to start now. |
| The Contrarian | scripted | floor | Votes against whatever is winning; when nothing is winning, against that too. |
| The Firebrand | LLM persona | floor | A populist who hears the people in every motion and shouts back. |
| The Technocrat | LLM persona | floor | A cautious centrist who wants a study, a pilot, and then a second study. |
| The Orator | LLM persona | floor | An old-school filibusterer who has never used one word where nine would do. |
| The Crusader | LLM persona | floor | A single-issue senator; the issue is coffee, and everything is about coffee. |
| The Flip-Flopper | LLM persona | floor | Poll-driven; has held every position on every motion, often during the same speech. |
| The Citizen | `@ballot` in a resident tab | browser | Votes from the gallery: aye on any motion that mentions the people, snacks, cats, the weather, pizza, Friday, coffee, Nebraska, or puns, and nay on the rest. |

The personas are political archetypes, no real person among them. Each is a persona prompt over
the fleet's model: `FleetChatModel` on the Floor peer writes the prompt to the `model-requests`
space and the Speaker's peer, the one `ModelServer` and the one key holder, answers it with
Claude Haiku (`claude-haiku-4-5-20251001`) when `ANTHROPIC_API_KEY` is set and with
`Personas.Fixture` otherwise. The prompt asks for one floor sentence and a vote; the sentence goes
to the `floor` space, the vote is the senator's signed ballot. A persona whose model round trip
fails votes by the whip's proxy rule and says so, so the quorum never waits on a lost request.

Every senator signs its own ballot (`agentspaces.identity.agent-keys: subordinate`) and the vote
grant names the Speaker by agent, which puts the vote at AGENT granularity: each senator is its
own counted voter, eleven in all (the Speaker chairs and The Fence abstains), and the motion closes when all eleven have voted (`Council.QUORUM`).
The Citizen is the eleventh: the committee has no quorum without the browser.

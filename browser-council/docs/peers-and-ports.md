# Peers and ports

Written for: developers who run the example and need to know what listens where.

| Peer | Runtime | Listens | Dials | Demo ports |
| --- | --- | --- | --- | --- |
| speaker | Spring Boot | tcp, ws, wss | nothing (the seed) | 7711, 7712, 7721 |
| floor | Spring Boot | tcp | speaker:7711 and clerk:7714 | 7713 |
| clerk | Node (`agentspaces-node`) | tcp | speaker:7711 | 7714 |
| archive | workerd | HTTP for `/wake`, `/status`, `/pause`, `/runs`, `/roll`, `/precedent`, `/precedents` | ws://speaker:7712/aspace | a free port (8788 under Compose) |
| gallery, resident, caucus | Chromium | nothing | wss://speaker:7721/aspace | served on 8787 |

The fleet test picks free ports for everything. Ports 7500 and 8080 are never touched.

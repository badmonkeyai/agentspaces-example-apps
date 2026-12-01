# Key dependencies

Written for: developers who copy this example's build into their own project.

`ai.badmonkey.agentspaces:agentspaces-dependencies:0.7.0` (the BOM) manages the starter, the
capabilities module, and the console; `agentspaces-springai:0.7.0` carries `FleetChatModel`,
`ModelServer`, and `TakeLeaseAdvisor`. `org.springaicommunity:spring-ai-starter-typesafe:0.1.0`
and `typesafe-spring-ai:0.1.0` are the versions the original post names. 0.4.0 is the newest
release, and `mvn -Dtypesafe.version=0.4.0 verify` passes against it (checked 2026-11-04). Spring Boot 4.1.1, Spring AI 2.1.0-RC2, Jackson
2.21.7 and 3.1.7 are pinned in the pom, Jackson first so its versions win.

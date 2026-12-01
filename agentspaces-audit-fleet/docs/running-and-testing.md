# Running and testing the audit fleet

Written for: Java developers who run the audit and want to know what its tests prove.

Requires JDK 21. The AgentSpaces 0.7.0 libraries resolve from Maven Central. The fleet
is four peers (`audit-security`, `audit-licensing`, `audit-privacy`, `audit-lead`) and seven
agents in one JVM, talking over loopback TCP; the demo uses ports 7681 to 7684, the test
picks free ports. Nothing calls a model or needs a key.

```
mvn test           # five tests over real TCP, about five seconds
mvn -q exec:java   # the live demo: four findings, three specialists, one verdict
./run-demo.sh      # the same demo, compiling first
```

The vote-capability test checks that the capability is advertised to the fleet and rides
the peer clock. The panel test asserts the load-bearing behavior: the backed findings are
confirmed and the unbacked one dismissed, the contested privacy finding carries exactly
2-to-1 on cross-discipline backing, the risk verdict is HIGH off the confirmed critical,
every adjudication and the report carry the CID of the block the target's own entry carries,
and the adjudications, the report, and every ballot are attributed to certified agent keys.
The fourth-peer test shows the electorate holds. The lead test hands the lead a decision whose
records are missing and checks that the finding stays pending until they arrive. The refresh
test shortens the refresh period and checks that a second member sees a publisher's card and
vote advertisement re-issued.

# Running and testing the intake fleet

Written for: Java developers who run the pipeline and want to know what its tests prove.

Requires JDK 21 and Maven. The AgentSpaces 0.7.0 libraries resolve from Maven
Central, and no model key is needed.

```
mvn test                   # six flow tests over real TCP, about 30 s: the pipeline, a rogue extractor,
                           # an extractor down, a scan nobody reads, a forged approval, a dissenter
mvn -q compile exec:java   # the live demo: three scans, one of which lands in review
./run-demo.sh              # the same demo, as a script
```

The demo intakes an easy scan, a moderate one, and a barely-legible one. The
first two file with the correct field values; the cheap extractor misreads the
moderate scan and is left out of that filing's provenance. On the illegible one
two readers misread the same character and so agree on a wrong value, but their
mean confidence (38) is below the threshold (55), so it routes to human review,
printed with the fleet's best guess and why.

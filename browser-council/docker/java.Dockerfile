# One image for both Java peers; the role is the command argument. The fleet's keys live on the
# shared `keys` volume so the clerk's member list can name the peers. The build resolves the
# AgentSpaces 0.6.0 artifacts from Maven Central.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -q -B -ntp -DskipTests package dependency:copy-dependencies -DoutputDirectory=target/lib

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/*.jar /app/
COPY --from=build /build/target/lib /app/lib
COPY docker/run-peer.sh /app/run-peer.sh
ENTRYPOINT ["/app/run-peer.sh"]

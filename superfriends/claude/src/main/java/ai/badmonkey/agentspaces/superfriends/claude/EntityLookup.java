package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.agent.Tagged;
import ai.badmonkey.agentspaces.agent.annotation.SpaceTake;
import ai.badmonkey.agentspaces.micronaut.SpaceAgent;
import ai.badmonkey.agentspaces.agent.annotation.BidFunction;
import ai.badmonkey.agentspaces.superfriends.common.Bids;
import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.common.Json;
import ai.badmonkey.agentspaces.superfriends.common.Refs;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Entity;
import ai.badmonkey.agentspaces.superfriends.wire.EntityLookupRequest;
import ai.badmonkey.agentspaces.superfriends.wire.Finding;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Ref;
import ai.badmonkey.agentspaces.superfriends.wire.Relation;
import ai.badmonkey.agentspaces.superfriends.wire.ServiceDone;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The {@code entity-lookup} service (CONTRACT.md section 5): one {@link Entity} per fixture person
 * and the company, every fixture {@link Relation}, one {@link Finding} of kind {@code entity}, and
 * the {@link ServiceDone} the chair's join counts. Live, the people and relations would come from
 * Wikidata or OpenCorporates through an imported MCP server; at level 0 they come from the fixture,
 * and the model is still asked once (marker {@code entity}) so the model service, lease renewal
 * and usage are exercised.
 */
@SpaceAgent(name = EntityLookup.SERVICE, description = "Looks up the people, places and companies around a ticker and writes them as entities and relations", goals = {"entity-lookup"})
public class EntityLookup {
    /** The one bid function of the claude peer on the AUCTION tasks space (CONTRACT.md section 5). */
    @BidFunction(space = Hall.TASKS)
    public double bid(Object request) {
        return Bids.bid("claude", request);
    }


    public static final String SERVICE = "entity-lookup";
    private static final Logger LOG = LoggerFactory.getLogger(EntityLookup.class);

    private final Librarian librarian;

    public EntityLookup(Librarian librarian) {
        this.librarian = librarian;
    }

    @SpaceTake(space = Hall.TASKS, lease = "5m", pollTimeout = "300ms",
               resultSpace = Hall.KNOWLEDGE, resultLease = "30d",
               description = "Entities and relations for a ticker's company and its people")
    public Tagged<ServiceDone> lookup(EntityLookupRequest request) {
        String inquiryId = request.inquiryId();
        String ticker = request.ticker();
        Fixture fixture = Fixtures.of(ticker);
        Instant now = Instant.now();
        List<Source> sources = List.of(Source.url("fixture://" + ticker + "/entities", ticker + " entity fixture"));

        // The model's view of who matters (JSON entities[]); the fixture's facts fill them in.
        String answer = librarian.ask("entity", ticker, null,
                "List the company and the people who matter for " + fixture.company() + " (" + ticker
                        + ") as JSON {\"entities\":[{\"kind\",\"name\",\"role\"}]}.");
        JsonNode entities = Json.object(answer).path("entities");
        Map<String, String> rolesFromModel = new LinkedHashMap<>();
        for (JsonNode e : entities) {
            rolesFromModel.put(Json.text(e, "name", ""), Json.text(e, "role", ""));
        }

        int written = 0;
        List<Ref> about = new ArrayList<>();
        about.add(Ref.ticker(ticker));
        about.add(Ref.company(fixture.company()));
        librarian.writeKnowledge(new Entity(inquiryId, "company", fixture.company(), fixture.companyFacts(), sources, now),
                inquiryId, ticker, SERVICE);
        written++;
        for (Fixture.Person person : fixture.people()) {
            Map<String, String> facts = new LinkedHashMap<>();
            facts.put("role", person.role());
            facts.put("note", person.note());
            facts.put("company", fixture.company());
            String modelRole = rolesFromModel.get(person.name());
            if (modelRole != null && !modelRole.isBlank()) {
                facts.put("modelRole", modelRole);
            }
            librarian.writeKnowledge(new Entity(inquiryId, "person", person.name(), facts, sources, now),
                    inquiryId, ticker, SERVICE);
            about.add(Ref.person(person.name()));
            written++;
        }
        for (Fixture.RelationRow row : fixture.relations()) {
            librarian.writeKnowledge(new Relation(inquiryId, SERVICE, Refs.parse(row.subject()), row.predicate(),
                    Refs.parse(row.object()), sources, 0.9, now), inquiryId, ticker, SERVICE);
            written++;
        }
        String text = fixture.company() + " (" + ticker + "): " + (1 + fixture.people().size()) + " entities and "
                + fixture.relations().size() + " relations; " + describe(fixture);
        librarian.writeKnowledge(new Finding(inquiryId, SERVICE, ticker, "entity", text, about, sources, 0.9, now),
                inquiryId, ticker, SERVICE);
        LOG.info("entity-lookup {} {}: {} entries, 1 finding", inquiryId, ticker, written + 1);
        return Tagged.of(new ServiceDone(inquiryId, ticker, SERVICE, 1, Instant.now()), Tags.of(inquiryId, ticker, SERVICE));
    }

    private static String describe(Fixture fixture) {
        StringBuilder out = new StringBuilder();
        for (Fixture.Person person : fixture.people()) {
            if (!out.isEmpty()) {
                out.append(", ");
            }
            out.append(person.name()).append(" (").append(person.role()).append(')');
        }
        return out.isEmpty() ? "no people on record" : out.toString();
    }
}

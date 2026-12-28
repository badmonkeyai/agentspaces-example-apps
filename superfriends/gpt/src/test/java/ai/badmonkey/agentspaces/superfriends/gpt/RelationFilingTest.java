package ai.badmonkey.agentspaces.superfriends.gpt;

import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** An officer relation cites the filing that names the officer, and no other. */
class RelationFilingTest {

    @Test
    void theChairIsCitedToTheEightK() {
        Fixture acme = Fixtures.of("ACME");
        assertThat(FilingsService.filingsFor(acme, relation(acme, "chair", "person:Priya Sethi")))
                .extracting(Fixture.Filing::url).containsExactly("https://edgar.example/acme/8-K/502");
        assertThat(FilingsService.filingsFor(acme, relation(acme, "ceo", "person:Dana Vale")))
                .extracting(Fixture.Filing::url).containsExactly("https://edgar.example/acme/8-K/502");
    }

    @Test
    void theDepartingCfoIsCitedToTheEightK() {
        Fixture nimbus = Fixtures.of("NIMBUS");
        assertThat(FilingsService.filingsFor(nimbus, relation(nimbus, "cfo", "person:Lena Okafor")))
                .extracting(Fixture.Filing::url).containsExactly("https://edgar.example/nimbus/8-K/502");
    }

    @Test
    void anOfficerNoFilingNamesIsNotCitedToAFiling() {
        Fixture acme = Fixtures.of("ACME");
        assertThat(FilingsService.filingsFor(acme, relation(acme, "cfo", "person:Marcus Oyelaran"))).isEmpty();
    }

    private static Fixture.RelationRow relation(Fixture f, String predicate, String object) {
        return f.relations().stream().filter(r -> r.predicate().equals(predicate) && r.object().equals(object))
                .findFirst().orElseThrow();
    }
}

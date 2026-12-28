package ai.badmonkey.agentspaces.superfriends.claude;

import ai.badmonkey.agentspaces.superfriends.common.Fixture;
import ai.badmonkey.agentspaces.superfriends.common.Fixtures;
import ai.badmonkey.agentspaces.superfriends.wire.Source;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A digest claim cites the filing it came from under that filing's own title. */
class DigestSourceTest {

    @Test
    void eachFilingKeepsItsOwnTitle() {
        Fixture acme = Fixtures.of("ACME");
        List<Source> sources = acme.filings().stream()
                .map(f -> DocumentDigest.source(f.url(), "latest-10-K", acme)).toList();
        assertThat(sources).extracting(Source::url).containsExactly(
                "https://edgar.example/acme/10-K/1A", "https://edgar.example/acme/10-K/7", "https://edgar.example/acme/8-K/502");
        assertThat(sources).extracting(Source::title).containsExactly(
                "10-K Item 1A Risk Factors", "10-K Item 7 MD&A", "8-K Item 5.02");
    }

    @Test
    void aSourceOutsideTheFixtureKeepsTheDocumentName() {
        Fixture nimbus = Fixtures.of("NIMBUS");
        assertThat(DocumentDigest.source("https://edgar.example/nimbus/10-Q/2", "latest-10-K", nimbus).title())
                .isEqualTo("10-Q Item 2 MD&A");
        assertThat(DocumentDigest.source("https://example.com/other", "latest-10-K", nimbus).title())
                .isEqualTo("latest-10-K");
        assertThat(DocumentDigest.source("", "latest-10-K", nimbus))
                .isEqualTo(Source.url("fixture://NIMBUS/latest-10-K", "latest-10-K"));
    }
}

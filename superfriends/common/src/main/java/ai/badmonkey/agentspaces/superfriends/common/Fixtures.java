package ai.badmonkey.agentspaces.superfriends.common;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Loads the level-0 fixtures from the classpath. */
public final class Fixtures {

    public static final List<String> TICKERS = List.of("ACME", "NIMBUS");

    private static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private Fixtures() {
    }

    public static Optional<Fixture> find(String ticker) {
        String name = "/fixtures/" + ticker.toUpperCase(Locale.ROOT) + ".json";
        try (InputStream in = Fixtures.class.getResourceAsStream(name)) {
            if (in == null) {
                return Optional.empty();
            }
            return Optional.of(JSON.readValue(in, Fixture.class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The fixture, or a thin one for an unknown ticker so a service still answers something. */
    public static Fixture of(String ticker) {
        return find(ticker).orElseGet(() -> new Fixture(ticker, ticker + " Corp", "unknown", "unknown",
                "unknown", "unknown", "unknown", List.of(), List.of(), List.of(),
                new Fixture.Buzz(0, 0, 1.0), List.of(),
                new Fixture.Fundamentals(0, 0, 0, 0, 0, 0), new Fixture.Options(0, 1, "none", 0),
                List.of(), List.of(), List.of(), 0, List.of()));
    }
}

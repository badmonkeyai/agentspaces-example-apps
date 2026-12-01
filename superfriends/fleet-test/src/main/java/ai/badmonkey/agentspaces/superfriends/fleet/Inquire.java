package ai.badmonkey.agentspaces.superfriends.fleet;

import ai.badmonkey.agentspaces.api.ad.AgentCard;
import ai.badmonkey.agentspaces.common.id.PeerId;
import ai.badmonkey.agentspaces.api.space.Lease;
import ai.badmonkey.agentspaces.api.space.Template;
import ai.badmonkey.agentspaces.content.Content;
import ai.badmonkey.agentspaces.content.Fetch;
import ai.badmonkey.agentspaces.superfriends.common.Await;
import ai.badmonkey.agentspaces.superfriends.common.Tags;
import ai.badmonkey.agentspaces.superfriends.wire.Artifact;
import ai.badmonkey.agentspaces.superfriends.wire.Dossier;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.Inquiry;
import ai.badmonkey.agentspaces.superfriends.wire.InquiryClosed;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static ai.badmonkey.agentspaces.api.space.Matchers.eq;

/**
 * The demo's inquirer: joins the running fleet, writes one inquiry, waits for its dossier and the
 * ledger line, and collects the inquiry's file pack (dossier.md, chart.svg, deck.md) from the
 * content swarm into {@code out/<inquiryId>/}, saying which peers served the pieces. Without a
 * swarm in the fleet it saves the dossier from its record, as before.
 *
 * <pre>java -cp ... Inquire ACME "What is the street saying ahead of earnings?" [seeds] [timeoutSeconds]</pre>
 */
public final class Inquire {

    private static final Duration PACK_WAIT = Duration.ofSeconds(60);

    private Inquire() {
    }

    public static void main(String[] args) throws Exception {
        String ticker = args.length > 0 ? args[0] : "ACME";
        String question = args.length > 1 ? args[1] : "Should we hold " + ticker + " into earnings?";
        String seeds = args.length > 2 ? args[2] : System.getenv().getOrDefault("SUPERFRIENDS_SEEDS", "127.0.0.1:7801");
        Duration timeout = Duration.ofSeconds(args.length > 3 ? Long.parseLong(args[3]) : 300);
        String inquiryId = "INQ-" + Long.toString(System.currentTimeMillis() % 1_000_000, 36).toUpperCase();
        try (Observer observer = Observer.start(List.of(seeds.split(",")))) {
            Await.until(Duration.ofSeconds(30), () -> observer.group().runtime().membership().allMembers().size() > 1);
            observer.space(Hall.INQUIRIES).write(new Inquiry(inquiryId, ticker, question, 360, "", "inquirer", Instant.now()),
                    Lease.of(Duration.ofHours(1)), Tags.of(inquiryId, ticker, ""));
            System.out.println("opened " + inquiryId + " about " + ticker + ": " + question);
            Template<Dossier> dossiers = Template.of(Dossier.class).where("inquiryId", eq(inquiryId));
            boolean done = Await.until(timeout, () -> observer.space(Hall.REPORTS).read(dossiers).isPresent());
            Optional<Dossier> dossier = observer.space(Hall.REPORTS).read(dossiers);
            if (!done || dossier.isEmpty()) {
                System.err.println("no dossier within " + timeout);
                System.exit(1);
            }
            Path out = Path.of("out", inquiryId);
            Files.createDirectories(out);
            Optional<InquiryClosed> closed = observer.space(Hall.REPORTS)
                    .read(Template.of(InquiryClosed.class).where("inquiryId", eq(inquiryId)), Duration.ofSeconds(10));
            System.out.println(dossier.get().markdown());
            closed.ifPresent(c -> System.out.println("\nclosed: " + c.outcome() + ": " + c.summary()));
            boolean fromSwarm = observer.swarm().isPresent() && collectPack(observer, inquiryId, out);
            if (!fromSwarm || !Files.exists(out.resolve("dossier.md"))) {
                Files.writeString(out.resolve("dossier.md"), dossier.get().markdown());
                System.out.println("saved " + out.resolve("dossier.md").toAbsolutePath() + " from the record");
            }
        }
    }

    /** Waits for the pack's announcements, then fetches each file from the swarm into {@code out}. */
    private static boolean collectPack(Observer observer, String inquiryId, Path out) throws IOException {
        Content content = observer.swarm().orElseThrow();
        Template<Artifact> announced = Template.of(Artifact.class).where("inquiryId", eq(inquiryId));
        Await.until(PACK_WAIT, () -> observer.space(Hall.REPORTS).readAll(announced, 10).stream()
                .map(Artifact::kind).collect(Collectors.toSet()).containsAll(Hall.PACK));
        Map<String, Artifact> pack = new LinkedHashMap<>();
        observer.space(Hall.REPORTS).readAll(announced, 10).forEach(a -> pack.putIfAbsent(a.kind(), a));
        if (pack.isEmpty()) {
            System.out.println("no files announced for " + inquiryId + " (is the content swarm enabled on the peers?)");
            return false;
        }
        Map<PeerId, String> names = peerNames(observer);
        System.out.println("\nthe file pack, from the content swarm:");
        for (Artifact a : pack.values()) {
            Fetch fetch = content.fetch(a.root());
            boolean complete;
            try {
                complete = fetch.await(PACK_WAIT);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            if (!complete) {
                System.out.println("  " + a.name() + " did not arrive within " + PACK_WAIT);
                continue;
            }
            Path file = out.resolve(a.name());
            try (SeekableByteChannel channel = fetch.open(); InputStream in = Channels.newInputStream(channel)) {
                Files.write(file, in.readAllBytes());
            }
            String sources = fetch.progress().bytesBySource().keySet().stream()
                    .map(p -> names.getOrDefault(p, p.value().substring(0, Math.min(8, p.value().length()))))
                    .sorted().collect(Collectors.joining(", "));
            System.out.printf("  %-11s %7d bytes, %d piece(s), %s, published by %s, fetched from %s%n", a.name(), a.size(),
                    a.pieces(), a.root().substring(0, 16) + "...", a.publisher(), sources.isEmpty() ? "this store" : sources);
        }
        System.out.println("saved under " + out.toAbsolutePath());
        return true;
    }

    /** The fleet's peers by name, from the desk volunteers' cards (one per desk peer). */
    private static Map<PeerId, String> peerNames(Observer observer) {
        Map<PeerId, String> names = new HashMap<>();
        for (AgentCard card : observer.group().discovery().find(AgentCard.class, c -> true)) {
            String agent = card.agent().localName();
            if (Hall.DESKS.contains(agent)) {
                names.put(card.issuer(), agent.substring("desk-".length()));
            }
        }
        return names;
    }
}

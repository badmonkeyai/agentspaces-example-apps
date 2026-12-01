package ai.badmonkey.agentspaces.superfriends.wire;

import java.util.List;

/**
 * The names every peer agrees on: the group, the spaces, the tags, the vote prefix and
 * the aggregate epoch prefix. Strings only, so a Clojure peer reads them too.
 */
public final class Hall {

    private Hall() {
    }

    public static final String GROUP = "superfriends";
    public static final String FOUNDING = "superfriends-v1";

    // The common room.
    public static final String MODEL_REQUESTS = "model-requests";
    public static final String CONVERSATIONS = "conversations";
    public static final String USAGE = "usage";

    // The hall of trading.
    public static final String INQUIRIES = "inquiries";
    public static final String TASKS = "tasks";
    public static final String KNOWLEDGE = "knowledge";
    public static final String SIGNALS = "signals";
    public static final String VOTES = "votes";
    public static final String ORDERS = "orders";
    public static final String REPORTS = "reports";
    public static final String DATA = "data";
    public static final String MCP_CALLS = "mcp-calls";

    /** Every space, in the order the peers register them. */
    public static final List<String> SPACES = List.of(MODEL_REQUESTS, CONVERSATIONS, USAGE,
            INQUIRIES, TASKS, KNOWLEDGE, SIGNALS, VOTES, ORDERS, REPORTS, DATA, MCP_CALLS);

    // Tags on every hall record.
    public static final String TAG_INQUIRY = "inquiry";
    public static final String TAG_TICKER = "ticker";
    public static final String TAG_SERVICE = "service";

    /** Proposal ids are {@code position:<inquiryId>}; options are buy, sell, hold. */
    public static final String POSITION_PREFIX = "position:";
    public static final String BUY = "buy";
    public static final String SELL = "sell";
    public static final String HOLD = "hold";
    public static final List<String> POSITIONS = List.of(BUY, SELL, HOLD);
    /** One ballot per vendor peer. */
    public static final int QUORUM = 3;

    /** Push-sum epochs are {@code sentiment:<inquiryId>}, averaged (AVG) across contributors. */
    public static final String SENTIMENT_PREFIX = "sentiment:";

    /** The data assets. */
    public static final String ASSET_GRAPH = "graph";
    public static final String ASSET_VECTORS = "vectors";

    /**
     * The content swarm (aspace:cap/content-swarm). Files are published in {@code SWARM_PIECE_SIZE}
     * pieces, so even a small filing travels as several pieces from several holders. Manifests
     * carry {@code kind} and {@code ticker} attrs; a {@link Source} cites a file as
     * {@code swarm:<root>}.
     */
    public static final int SWARM_PIECE_SIZE = 64 * 1024;
    public static final String SWARM_SCHEME = "swarm:";
    public static final String ARTIFACT_FILING = "filing";
    public static final String ARTIFACT_DOSSIER = "dossier";
    public static final String ARTIFACT_DECK = "deck";
    public static final String ARTIFACT_CHART = "chart";
    /** The inquiry products an inquirer collects into {@code out/<inquiryId>/}. */
    public static final List<String> PACK = List.of(ARTIFACT_DOSSIER, ARTIFACT_CHART, ARTIFACT_DECK);

    /** The ballot agents, one per vendor peer; the electorate of the position vote. */
    public static final String ANALYST_GROK = "analyst-grok";
    public static final String ANALYST_GPT = "analyst-gpt";
    public static final String ANALYST_CLAUDE = "analyst-claude";

    /** The desk volunteers whose cards form the ordered-log quorum for {@link #ORDERS}. */
    public static final String DESK_PLANNER = "desk-planner";
    public static final String DESK_GPT = "desk-gpt";
    public static final String DESK_CLAUDE = "desk-claude";
    public static final List<String> DESKS = List.of(DESK_PLANNER, DESK_GPT, DESK_CLAUDE);

    /** The served model names, by vendor peer. */
    public static final String MODEL_GROK = "grok-4";
    public static final String MODEL_GPT = "gpt-5";
    public static final String MODEL_CLAUDE = "claude-opus-4-6";
    public static final List<String> MODELS = List.of(MODEL_GROK, MODEL_GPT, MODEL_CLAUDE);

    public static String positionProposal(String inquiryId) {
        return POSITION_PREFIX + inquiryId;
    }

    public static String sentimentEpoch(String inquiryId) {
        return SENTIMENT_PREFIX + inquiryId;
    }
}

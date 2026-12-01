package ai.badmonkey.agentspaces.superfriends.planner;

import ai.badmonkey.agentspaces.agent.annotation.SpaceReduce;
import ai.badmonkey.agentspaces.spring.SpaceAgent;
import ai.badmonkey.agentspaces.superfriends.wire.Fill;
import ai.badmonkey.agentspaces.superfriends.wire.Hall;
import ai.badmonkey.agentspaces.superfriends.wire.PositionBook;

/**
 * The paper book (CONTRACT.md section 7 item 6): folds every {@link Fill} per ticker into a
 * {@link PositionBook} accumulator that lives in {@code orders}; any peer reads it with
 * {@code Reductions.current(orders, PositionBook.class, "position", ticker)}.
 *
 * <p>The book is one accumulator per ticker, and it stays in the leased mode because a fleet runs one
 * planner, so one ledger contends for each ticker's ticket and folds each fill once, with or without a
 * desk. The leased ticket is a LEASE_RACE take, which picks one winner only while every claim arrives
 * within the settle window (SPEC §7.4): a fleet that runs a second planner must switch this reduce to
 * {@code mode = ORDERED} over the desk's log, or a late claim can fold a fill twice.
 */
@SpaceAgent(name = "position-ledger", description = "Keeps the running paper position per ticker",
        goals = {"keep the book"})
public class PositionLedger {

    public static final String NAME = "position";

    @SpaceReduce(space = Hall.ORDERS, key = "ticker", name = NAME, accumulatorLease = "30d",
            description = "Folds fills into the position book")
    public PositionBook fold(PositionBook book, Fill fill) {
        int signed = Hall.SELL.equals(fill.side()) ? -fill.quantity() : fill.quantity();
        int quantity = (book == null ? 0 : book.quantity()) + signed;
        int fills = (book == null ? 0 : book.fills()) + 1;
        double notional = (book == null ? 0 : book.notional()) + signed * fill.price();
        return new PositionBook(fill.ticker(), quantity, fills, notional, fill.inquiryId(), fill.filledBy());
    }
}

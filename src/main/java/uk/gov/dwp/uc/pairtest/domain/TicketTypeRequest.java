package uk.gov.dwp.uc.pairtest.domain;

public final class TicketTypeRequest {

    private final Type type;
    private final int noOfTickets;

    public TicketTypeRequest(Type type, int noOfTickets) {
        this.type = type;
        this.noOfTickets = noOfTickets;
    }

    public Type getTicketType() {
        return type;
    }

    public int getNoOfTickets() {
        return noOfTickets;
    }

    public enum Type {
        ADULT,
        CHILD,
        INFANT
    }
}

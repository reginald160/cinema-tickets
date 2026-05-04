package uk.gov.dwp.uc.pairtest;

import thirdparty.paymentgateway.TicketPaymentService;
import thirdparty.paymentgateway.TicketPaymentServiceImpl;
import thirdparty.seatbooking.SeatReservationService;
import thirdparty.seatbooking.SeatReservationServiceImpl;
import uk.gov.dwp.uc.pairtest.domain.TicketTypeRequest;
import uk.gov.dwp.uc.pairtest.exception.InvalidPurchaseException;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

public class TicketServiceImpl implements TicketService {

    private static final String APPLICATION_PROPERTIES = "application.properties";
    private static final String MAX_TICKETS_PER_PURCHASE_PROPERTY = "ticket.purchase.max-limit";
    private static final String ADULT_TICKET_PRICE_PROPERTY = "ticket.price.adult";
    private static final String CHILD_TICKET_PRICE_PROPERTY = "ticket.price.child";
    private static final String INFANT_TICKET_PRICE_PROPERTY = "ticket.price.infant";

    private final TicketPaymentService ticketPaymentService;
    private final SeatReservationService seatReservationService;
    private final TicketPurchaseConfiguration configuration;

    public TicketServiceImpl() {
        this(new TicketPaymentServiceImpl(), new SeatReservationServiceImpl());
    }

    public TicketServiceImpl(TicketPaymentService ticketPaymentService,
                             SeatReservationService seatReservationService) {
        this(ticketPaymentService, seatReservationService, TicketPurchaseConfiguration.fromApplicationProperties());
    }

    TicketServiceImpl(TicketPaymentService ticketPaymentService,
                      SeatReservationService seatReservationService,
                      TicketPurchaseConfiguration configuration) {
        this.ticketPaymentService = ticketPaymentService;
        this.seatReservationService = seatReservationService;
        this.configuration = configuration;
    }

    @Override
    public void purchaseTickets(Long accountId, TicketTypeRequest... ticketTypeRequests) throws InvalidPurchaseException {
        validateAccountId(accountId);

        PurchaseSummary summary = calculatePurchaseSummary(ticketTypeRequests);
        validateTicketRules(summary);

        ticketPaymentService.makePayment(accountId, summary.totalAmount);
        seatReservationService.reserveSeat(accountId, summary.totalSeats);
    }

    private void validateAccountId(Long accountId) {
        if (accountId == null || accountId <= 0) {
            throw new InvalidPurchaseException("accountId must be greater than 0");
        }
    }

    private PurchaseSummary calculatePurchaseSummary(TicketTypeRequest... ticketTypeRequests) {
        if (ticketTypeRequests == null || ticketTypeRequests.length == 0) {
            throw new InvalidPurchaseException("ticketTypeRequests must not be null or empty");
        }

        Map<TicketTypeRequest.Type, Integer> ticketCounts = new EnumMap<>(TicketTypeRequest.Type.class);
        ticketCounts.put(TicketTypeRequest.Type.ADULT, 0);
        ticketCounts.put(TicketTypeRequest.Type.CHILD, 0);
        ticketCounts.put(TicketTypeRequest.Type.INFANT, 0);

        for (TicketTypeRequest request : ticketTypeRequests) {
            validateTicketRequest(request);
            ticketCounts.merge(request.getTicketType(), request.getNoOfTickets(), Integer::sum);
        }

        int adultTickets = ticketCounts.get(TicketTypeRequest.Type.ADULT);
        int childTickets = ticketCounts.get(TicketTypeRequest.Type.CHILD);
        int infantTickets = ticketCounts.get(TicketTypeRequest.Type.INFANT);
        int totalTickets = adultTickets + childTickets + infantTickets;
        int totalAmount = adultTickets * configuration.adultTicketPrice
                + childTickets * configuration.childTicketPrice
                + infantTickets * configuration.infantTicketPrice;
        int totalSeats = adultTickets + childTickets;

        return new PurchaseSummary(adultTickets, childTickets, infantTickets, totalTickets, totalAmount, totalSeats);
    }

    private void validateTicketRequest(TicketTypeRequest request) {
        if (request == null) {
            throw new InvalidPurchaseException("ticket request must not be null");
        }
        if (request.getTicketType() == null) {
            throw new InvalidPurchaseException("ticket type must not be null");
        }
        if (request.getNoOfTickets() <= 0) {
            throw new InvalidPurchaseException("noOfTickets must be greater than 0");
        }
    }

    private void validateTicketRules(PurchaseSummary summary) {
        if (summary.totalTickets > configuration.maxTicketsPerPurchase) {
            throw new InvalidPurchaseException("total ticket count must not exceed " + configuration.maxTicketsPerPurchase);
        }
        if (summary.childTickets > 0 && summary.adultTickets == 0) {
            throw new InvalidPurchaseException("child tickets cannot be purchased without adult tickets");
        }
        if (summary.infantTickets > 0 && summary.adultTickets == 0) {
            throw new InvalidPurchaseException("infant tickets cannot be purchased without adult tickets");
        }
        if (summary.infantTickets > summary.adultTickets) {
            throw new InvalidPurchaseException("infant count must not exceed adult count");
        }
    }

    private static final class PurchaseSummary {
        private final int adultTickets;
        private final int childTickets;
        private final int infantTickets;
        private final int totalTickets;
        private final int totalAmount;
        private final int totalSeats;

        private PurchaseSummary(int adultTickets,
                                int childTickets,
                                int infantTickets,
                                int totalTickets,
                                int totalAmount,
                                int totalSeats) {
            this.adultTickets = adultTickets;
            this.childTickets = childTickets;
            this.infantTickets = infantTickets;
            this.totalTickets = totalTickets;
            this.totalAmount = totalAmount;
            this.totalSeats = totalSeats;
        }
    }

    static final class TicketPurchaseConfiguration {
        private final int maxTicketsPerPurchase;
        private final int adultTicketPrice;
        private final int childTicketPrice;
        private final int infantTicketPrice;

        private TicketPurchaseConfiguration(int maxTicketsPerPurchase,
                                            int adultTicketPrice,
                                            int childTicketPrice,
                                            int infantTicketPrice) {
            this.maxTicketsPerPurchase = maxTicketsPerPurchase;
            this.adultTicketPrice = adultTicketPrice;
            this.childTicketPrice = childTicketPrice;
            this.infantTicketPrice = infantTicketPrice;
        }

        private static TicketPurchaseConfiguration fromApplicationProperties() {
            Properties properties = new Properties();

            try (InputStream inputStream = TicketServiceImpl.class.getClassLoader()
                    .getResourceAsStream(APPLICATION_PROPERTIES)) {
                if (inputStream == null) {
                    throw new IllegalStateException(APPLICATION_PROPERTIES + " was not found on the classpath");
                }
                properties.load(inputStream);
            } catch (IOException exception) {
                throw new IllegalStateException("Unable to load " + APPLICATION_PROPERTIES, exception);
            }

            return new TicketPurchaseConfiguration(
                    readRequiredInt(properties, MAX_TICKETS_PER_PURCHASE_PROPERTY),
                    readRequiredInt(properties, ADULT_TICKET_PRICE_PROPERTY),
                    readRequiredInt(properties, CHILD_TICKET_PRICE_PROPERTY),
                    readRequiredInt(properties, INFANT_TICKET_PRICE_PROPERTY)
            );
        }

        private static int readRequiredInt(Properties properties, String propertyName) {
            String value = properties.getProperty(propertyName);
            if (value == null || value.isBlank()) {
                throw new IllegalStateException(propertyName + " must be configured in " + APPLICATION_PROPERTIES);
            }

            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException exception) {
                throw new IllegalStateException(propertyName + " must be a valid integer", exception);
            }
        }
    }
}

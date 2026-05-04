package uk.gov.dwp.uc.pairtest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import thirdparty.paymentgateway.TicketPaymentService;
import thirdparty.seatbooking.SeatReservationService;
import uk.gov.dwp.uc.pairtest.domain.TicketTypeRequest;
import uk.gov.dwp.uc.pairtest.exception.InvalidPurchaseException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class TicketServiceImplTest {

    private static final long ACCOUNT_ID = 123L;

    @Mock
    private TicketPaymentService ticketPaymentService;

    @Mock
    private SeatReservationService seatReservationService;

    private TicketServiceImpl ticketService;

    @BeforeEach
    void setUp() {
        ticketService = new TicketServiceImpl(ticketPaymentService, seatReservationService);
    }

    @Test
    void adultOnlyPurchase() {
        ticketService.purchaseTickets(ACCOUNT_ID, adult(2));

        verify(ticketPaymentService).makePayment(ACCOUNT_ID, 50);
        verify(seatReservationService).reserveSeat(ACCOUNT_ID, 2);
    }

    @Test
    void adultAndChildPurchase() {
        ticketService.purchaseTickets(ACCOUNT_ID, adult(2), child(3));

        verify(ticketPaymentService).makePayment(ACCOUNT_ID, 95);
        verify(seatReservationService).reserveSeat(ACCOUNT_ID, 5);
    }

    @Test
    void adultChildAndInfantPurchase() {
        ticketService.purchaseTickets(ACCOUNT_ID, adult(2), child(2), infant(2));

        verify(ticketPaymentService).makePayment(ACCOUNT_ID, 80);
        verify(seatReservationService).reserveSeat(ACCOUNT_ID, 4);
    }

    @Test
    void infantNotIncludedInPayment() {
        ticketService.purchaseTickets(ACCOUNT_ID, adult(1), infant(1));

        verify(ticketPaymentService).makePayment(ACCOUNT_ID, 25);
    }

    @Test
    void infantNotIncludedInSeatReservation() {
        ticketService.purchaseTickets(ACCOUNT_ID, adult(1), infant(1));

        verify(seatReservationService).reserveSeat(ACCOUNT_ID, 1);
    }

    @Test
    void childWithoutAdultRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, child(1)));
    }

    @Test
    void infantWithoutAdultRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, infant(1)));
    }

    @Test
    void infantCountGreaterThanAdultCountRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, adult(1), infant(2)));
    }

    @Test
    void moreThanTwentyFiveTicketsRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, adult(20), child(6)));
    }

    @Test
    void invalidAccountIdRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(0L, adult(1)));
    }

    @Test
    void zeroOrNegativeQuantityRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, adult(0)));
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, adult(-1)));
    }

    @Test
    void nullRequestRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, adult(1), null));
    }

    @Test
    void nullTicketTypeRejected() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, new TicketTypeRequest(null, 1)));
    }

    @Test
    void noPaymentOrSeatReservationHappensForInvalidRequests() {
        assertInvalid(() -> ticketService.purchaseTickets(ACCOUNT_ID, child(1)));
    }

    private void assertInvalid(Purchase purchase) {
        assertThrows(InvalidPurchaseException.class, purchase::execute);
        verifyNoInteractions(ticketPaymentService, seatReservationService);
    }

    private TicketTypeRequest adult(int noOfTickets) {
        return new TicketTypeRequest(TicketTypeRequest.Type.ADULT, noOfTickets);
    }

    private TicketTypeRequest child(int noOfTickets) {
        return new TicketTypeRequest(TicketTypeRequest.Type.CHILD, noOfTickets);
    }

    private TicketTypeRequest infant(int noOfTickets) {
        return new TicketTypeRequest(TicketTypeRequest.Type.INFANT, noOfTickets);
    }

    @FunctionalInterface
    private interface Purchase {
        void execute();
    }
}

# Proposed contract with Section 2

These types are new Section 3 boundary types, not pre-existing shared classes.
Agree this port with the teammate before merging. Their existing PaymentGateway
does not have to be renamed or duplicated: implement a thin orchestrator that
delegates to it and to their refund Strategy.

```java
public interface PaymentOperations {
    PaymentReceipt pay(Booking booking, String operationKey);
    RefundReceipt refund(Booking booking, PaymentReceipt originalPayment,
                         LocalDate cancellationDate, String operationKey);
}
```

`PaymentReceipt(String providerId, String transactionId, Money amount)` means
payment has succeeded for the complete frozen booking total. A decline must
throw PaymentOperationException; the service leaves the booking PENDING.
Translate SDK codes/exceptions at the adapter boundary. Do not modify SDK classes.

`RefundReceipt(String providerId, String transactionId, Money amount)` means the
refund completed successfully. A zero amount means no money was returned; a
positive amount requires a transaction ID and irreversibly prevents cancellation
undo. Reject/throw on a failed refund; the booking then remains CONFIRMED.
Validate the entire refund request before charging the external provider.

Use originalPayment.providerId() and originalPayment.transactionId(), not the
currently selected provider. Refund must not exceed the original payment.
The integration must use stable keys (`booking:<id>:payment` and
`booking:<id>:refund`) to avoid repeating successful financial operations on retry.
The in-memory console uses unique booking IDs during its session.

Cancellation date is supplied from Section 3's Clock. Section 2 computes the
7-day/2-day/GOLD refund rules and rounds once to Money. Do not call LocalDate.now()
inside the port. Pending cancellation and no-show do not call refund at all.

Call Main.createApplication(..., yourPaymentOperations, ...) instead of
Main.createSimulation(...) when merging. Continue using the existing Booking
Builder and its final totalPrice. New bookings receive the active pricing policy;
Section 3 never recalculates existing bookings.

After merging, run P1-P5, Y1-Y3, R1-R5 and L1-L8/U1-U3 with real Section 2 adapters.
The current 11 Section 3 acceptance checks deliberately use simulated receipts.

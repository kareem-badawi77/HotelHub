# Section 3: analysis before implementation

Base: team repository `kareem-badawi77/HotelHub`, commit
`ac89648226aafaff2679853a1900a66594686809`.
The instructor ZIP contains legacy examples, two payment SDKs and rooms.txt;
it is not the new shared implementation. The existing team code is the base.

## Verified shared API

| Class | Existing signatures relevant to Section 3 |
| --- | --- |
| Booking | Builder(int, Guest, Room, DateRange), Builder.totalPrice(Money), build(), getId(), getGuest(), getRoom(), getDateRange(), getStatus(), getTotalPrice() |
| Room | getNumber(), getStatus(), setStatus(RoomStatus), calculatePrice(int) returning BigDecimal |
| Guest | Guest(String, Email, String, MembershipLevel), getEmail(), getPhone(), hasPhone() |
| DateRange | DateRange(LocalDate, LocalDate), getCheckIn(), getCheckOut(), getNights() returning long, overlaps(DateRange) |
| Money | Money(BigDecimal), of(String), getAmount(), add(Money), subtract(Money) |
| BookingRepository | save(Booking), findById(int) returning Optional, findAll() returning immutable List |
| RoomRepository | save(Room), findByNumber(int) returning Optional, findAll() returning immutable List |
| RoomLoader | RoomLoader(Map<String, RoomFactory>), loadRooms(String) |

Booking always starts PENDING. Its total price is final. There is no status
mutation method and no repository deletion method in the base commit.
Email already validates the L8 example. DateRange already implements half-open
overlap checking, so adjacent bookings are valid. Existing exceptions can be reused.

## Required shared changes, identified before implementation

These local changes need the team leader's review before merging. No remote
shared branch is changed by preparing this feature branch.

1. Booking.transitionTo(BookingStatus expected, BookingStatus next): one guarded
   mutation hook. State objects decide what is legal; the service invokes it.
   Callers must go through BookingService, not call this infrastructure hook directly.
2. BookingRepository.deleteById(int), implemented by InMemoryBookingRepository:
   needed to undo creation by removing the booking rather than leaving a fake
   CANCELLED booking behind.
3. Booking.Builder uses the existing RoomNotAvailableException for maintenance
   instead of a generic IllegalArgumentException. The validation rule is unchanged.
4. Main becomes the composition root for the Section 3 console demonstration;
   the original Main was only a hardcoded builder/repository demonstration.
5. Maven metadata is added without moving src/hotelhub or changing shared constructors.

## Section boundaries

- Section 1 owns domain objects, their builder, factories, loading and repositories.
- Section 2 owns all price calculation, refund percentages, provider adapters and
  the unchanged instructor SDK. No Section 2 implementation is present in the base.
- Section 3 owns State, Observer, Command/history, housekeeping and orchestration.

Section 3 accepts an already-priced Booking and never recalculates its total.
PaymentOperations is a proposed constructor-injected integration port, not an
invented existing PaymentGateway. Section 2 implements it using its gateway and
refund strategies. pay returns the successful provider transaction; refund
receives that same transaction and the date from the injected Clock.
Declines/failures throw PaymentOperationException before changing the booking.
Stable operation keys must be honored as idempotency keys by the integration.

The runnable Section 3 demo uses an explicitly named simulated implementation
with preconfigured totals/refunds. It does not prove P1-P5, Y1-Y3 or R1-R4.
Those scenarios remain the responsibility of the integrated team application.

## Requirement decisions

- PENDING, CONFIRMED and CHECKED_IN reserve dates. Terminal states release inventory.
- Check-in requires CONFIRMED, exactly its scheduled check-in date, and AVAILABLE.
- NO_SHOW requires CONFIRMED and today on/after check-in; it never triggers a refund.
- The PDF gives no separate checkout date restriction. Checkout requires CHECKED_IN;
  early/late checkout is not prohibited by an invented rule.
- Checkout makes a DIRTY room and a task; cleaning makes it AVAILABLE.
- Undo/redo restore snapshots of the booking, room and that booking's task.
- A stale snapshot is rejected rather than overwriting cleaning or another operation.
- A positive refund is irreversible; undo of that cancellation is rejected.
- Observer transport errors are audited without undoing a successful operation.
- All current dates/timestamps come from injected Clock instances.

## Acceptance ownership

Section 3 runs L1-L8 and U1-U3. Lifecycle payment steps use a simulated port until
Section 2 is merged. U3 uses a scripted 174.00 refund receipt to verify the undo
barrier, not to claim an implemented refund strategy. L8 intentionally tests the
existing shared Email rather than duplicating its validation.

package hotelhub.domain;

import java.math.BigDecimal;

public class SingleRoom extends Room {

    public SingleRoom(int number, RoomStatus status) {
        super(number, status);
    }

    @Override
    public String getType() {
        return "SINGLE";
    }

    @Override
    public BigDecimal calculatePrice(int nights) {
        return new BigDecimal("50.00")
                .multiply(BigDecimal.valueOf(nights));
    }
}
package hotelhub.domain;

import java.math.BigDecimal;

public class DoubleRoom extends Room {

    public DoubleRoom(int number, RoomStatus status) {
        super(number, status);
    }

    @Override
    public String getType() {
        return "DOUBLE";
    }

    @Override
    public BigDecimal calculatePrice(int nights) {
        BigDecimal roomPrice = new BigDecimal("80.00");
        BigDecimal breakfast = new BigDecimal("10.00");

        return roomPrice.add(breakfast)
                .multiply(BigDecimal.valueOf(nights));
    }
}
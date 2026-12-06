package hotelhub.domain;

import java.math.BigDecimal;

public class SuiteRoom extends Room {

    public SuiteRoom(int number, RoomStatus status) {
        super(number, status);
    }

    @Override
    public String getType() {
        return "SUITE";
    }

    @Override
    public BigDecimal calculatePrice(int nights) {
        BigDecimal roomPrice = new BigDecimal("150.00");
        BigDecimal butler = new BigDecimal("30.00");
        BigDecimal welcomeBasket = new BigDecimal("25.00");

        return roomPrice.add(butler)
                .multiply(BigDecimal.valueOf(nights))
                .add(welcomeBasket);
    }
}
package hotelhub.payment;

import com.thirdparty.GlobalPayGateway;
import com.thirdparty.GlobalPayGateway.GlobalPayException;
import hotelhub.domain.Money;

import java.util.Objects;

// Adapter pattern - Adapter for GlobalPayGateway
// GlobalPay throws GlobalPayException; we catch it here so it never leaks.
public class GlobalPayAdapter implements PaymentGateway {

    private final GlobalPayGateway gateway;
    private final String apiToken;
    private final String currency;

    public GlobalPayAdapter(GlobalPayGateway gateway, String apiToken, String currency) {
        this.gateway = Objects.requireNonNull(gateway);
        this.apiToken = Objects.requireNonNull(apiToken);
        this.currency = Objects.requireNonNull(currency);
    }

    @Override
    public PaymentResult charge(String reference, Money amount) {
        try {
            String transactionId = gateway.charge(apiToken, amount.getAmount(), currency, reference);
            return PaymentResult.success(transactionId, "Paid " + amount + " with GlobalPay");
        } catch (GlobalPayException e) {
            return PaymentResult.declined("GlobalPay declined the payment: " + e.getMessage());
        }
    }

    @Override
    public PaymentResult refund(String transactionId, Money amount) {
        try {
            gateway.refund(apiToken, transactionId, amount.getAmount());
            return PaymentResult.success(transactionId, "Refunded " + amount + " with GlobalPay");
        } catch (GlobalPayException e) {
            return PaymentResult.declined("GlobalPay refused the refund: " + e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "GlobalPay";
    }
}

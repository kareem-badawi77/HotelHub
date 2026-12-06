package hotelhub.payment;

import com.thirdparty.PayFastClient;
import hotelhub.domain.Money;

import java.util.Map;
import java.util.Objects;

// Adapter pattern - Adapter for PayFastClient
// PayFast works in cents and returns error codes (0 = success).
public class PayFastAdapter implements PaymentGateway {

    private static final int SUCCESS = 0;

    private static final Map<Integer, String> ERROR_MESSAGES = Map.of(
            402, "invalid amount",
            451, "amount is above the PayFast limit (5000.00)"
    );

    private final PayFastClient client;
    private final String merchantKey;
    private final String currency;

    public PayFastAdapter(PayFastClient client, String merchantKey, String currency) {
        this.client = Objects.requireNonNull(client);
        this.merchantKey = Objects.requireNonNull(merchantKey);
        this.currency = Objects.requireNonNull(currency);
    }

    @Override
    public PaymentResult charge(String reference, Money amount) {
        int code = client.makeTxn(merchantKey, toCents(amount), currency);

        if (code != SUCCESS) {
            return PaymentResult.declined("PayFast declined the payment: " + errorMessage(code));
        }

        // PayFast does not return a transaction id, so we create our own
        String transactionId = "PF-" + reference;
        return PaymentResult.success(transactionId, "Paid " + amount + " with PayFast");
    }

    @Override
    public PaymentResult refund(String transactionId, Money amount) {
        // PayFast reverses by amount only, it does not need the transaction id
        int code = client.reverseTxn(merchantKey, toCents(amount));

        if (code != SUCCESS) {
            return PaymentResult.declined("PayFast refused the refund: " + errorMessage(code));
        }

        return PaymentResult.success(transactionId, "Refunded " + amount + " with PayFast");
    }

    @Override
    public String getName() {
        return "PayFast";
    }

    // 174.00 -> 17400 cents (Money always has scale 2)
    private long toCents(Money amount) {
        return amount.getAmount().movePointRight(2).longValueExact();
    }

    private String errorMessage(int code) {
        return ERROR_MESSAGES.getOrDefault(code, "error code " + code);
    }
}

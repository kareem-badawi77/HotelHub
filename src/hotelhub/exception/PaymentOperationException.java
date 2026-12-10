package hotelhub.exception;

/** Integration boundary: SDK exceptions and codes must be translated into this error. */
public final class PaymentOperationException extends RuntimeException {
    public PaymentOperationException(String message) { super(message); }
    public PaymentOperationException(String message, Throwable cause) { super(message, cause); }
}

package net.innoventa.central.exception;

/** The AI Assistant gateway isn't configured (no API key) or the upstream provider call failed. */
public class AiGatewayException extends RuntimeException {

    public AiGatewayException(String message) {
        super(message);
    }

    public AiGatewayException(String message, Throwable cause) {
        super(message, cause);
    }

}

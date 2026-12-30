package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Duration;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.*;

@Component
@RequiredArgsConstructor
public class RazorpayGateway {
    private final RazorpaySettings settings;
    private final ObjectMapper json;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

    static long paise(BigDecimal amount) { return amount.movePointRight(2).longValueExact(); }

    private JsonNode call(String path,Map<String,Object> body) {
        if(!settings.enabled()) throw new AuthFailure(409,"PAYMENTS_DISABLED");
        try {
            var credentials=(settings.key+":"+settings.secret).getBytes(StandardCharsets.UTF_8);
            var request=HttpRequest.newBuilder(URI.create("https://api.razorpay.com/v1/"+path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization","Basic "+Base64.getEncoder().encodeToString(credentials));
            boolean refund=path.endsWith("/refund");
            if(refund) request.header("X-Refund-Idempotency",body.get("receipt").toString());
            if(body!=null) request.header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
            var response=client.send(request.build(),HttpResponse.BodyHandlers.ofString());
            if(refund && response.statusCode()==400) throw new RefundRejected();
            if(response.statusCode()/100!=2) throw new AuthFailure(502,"GATEWAY_UNAVAILABLE");
            return json.readTree(response.body());
        } catch(InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AuthFailure(502,"GATEWAY_UNAVAILABLE");
        } catch(java.io.IOException | tools.jackson.core.JacksonException ex) {
            throw new AuthFailure(502,"GATEWAY_UNAVAILABLE");
        }
    }

    public String order(UUID id,BigDecimal amount) {
        var order=call("orders",Map.of("amount",paise(amount),"currency","INR","receipt",id.toString()));
        if(!order.path("id").asString("").matches("order_[A-Za-z0-9]+")
            || !matches(order,amount)) throw new AuthFailure(502,"GATEWAY_ORDER");
        return order.get("id").asString();
    }

    static boolean matches(JsonNode result,BigDecimal amount) {
        return "INR".equals(result.path("currency").asString(""))
            && result.path("amount").isIntegralNumber() && result.get("amount").asLong()==paise(amount);
    }

    void verify(String order,String payment,String signature) {
        try {
            var mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(settings.secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            var expected=mac.doFinal((order+"|"+payment).getBytes(StandardCharsets.UTF_8));
            if(!signature.matches("[a-fA-F0-9]{64}") ||
               !MessageDigest.isEqual(expected,HexFormat.of().parseHex(signature)))
                throw new AuthFailure(400,"PAYMENT_SIGNATURE");
        } catch(GeneralSecurityException ex) { throw new IllegalStateException(ex); }
    }

    public JsonNode payments(String order) { return call("orders/"+order+"/payments",null).path("items"); }
    public static final class RefundRejected extends RuntimeException {}

    public JsonNode refund(String payment,UUID id,BigDecimal amount) {
        return call("payments/"+payment+"/refund",Map.of("amount",paise(amount),"receipt",id.toString()));
    }
    public JsonNode refunds(String payment) { return call("payments/"+payment+"/refunds",null).path("items"); }
}

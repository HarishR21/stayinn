package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

class RazorpayTests {
    private final ObjectMapper json=new ObjectMapper();

    @Test void requireTestKeys() {
        assertFalse(new RazorpaySettings("","").enabled());
        assertThrows(IllegalArgumentException.class,()->new RazorpaySettings("rzp_live_example","fixture"));
        assertThrows(IllegalArgumentException.class,()->new RazorpaySettings("rzp_test_example",""));
        assertThrows(IllegalArgumentException.class,()->new RazorpaySettings("","fixture"));
    }

    @Test void verifyCheckoutEvidenceAgainstStoredOrder() throws Exception {
        var settings=new RazorpaySettings("rzp_test_example","fixture");
        var gateway=new RazorpayGateway(settings,json);
        var mac=Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(settings.secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        var signature=HexFormat.of().formatHex(mac.doFinal("order_one|pay_one".getBytes(StandardCharsets.UTF_8)));
        gateway.verify("order_one","pay_one",signature);
        assertThrows(AuthFailure.class,()->gateway.verify("order_two","pay_one",signature));
        assertThrows(AuthFailure.class,()->gateway.verify("order_one","pay_two",signature));
        assertThrows(AuthFailure.class,()->gateway.verify("order_one","pay_one","invalid"));
    }

    @Test void requireExactPaiseAndCurrency() {
        var amount=new BigDecimal("5000.00");
        assertEquals(500000L,RazorpayGateway.paise(amount));
        assertThrows(ArithmeticException.class,()->RazorpayGateway.paise(new BigDecimal("1.001")));
        assertTrue(RazorpayGateway.matches(json.readTree("{\"currency\":\"INR\",\"amount\":500000}"),amount));
        assertFalse(RazorpayGateway.matches(json.readTree("{\"currency\":\"USD\",\"amount\":500000}"),amount));
        assertFalse(RazorpayGateway.matches(json.readTree("{\"currency\":\"INR\",\"amount\":499999}"),amount));
        assertFalse(RazorpayGateway.matches(json.readTree("{}"),amount));
    }
}

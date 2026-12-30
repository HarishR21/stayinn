package com.stayinn.coupon;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stayinn.auth.AuthFailure;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import tools.jackson.databind.annotation.JsonDeserialize;

public record CouponTerms(Kind kind, String amount, String cap, String minimum,
                          @JsonDeserialize(converter=ExactInteger.class) Integer nights,
                          Instant startsAt, Instant endsAt,
                          @JsonDeserialize(converter=ExactInteger.class) Integer totalLimit,
                          @JsonDeserialize(converter=ExactInteger.class) Integer guestLimit) {
    public static class ExactInteger extends tools.jackson.databind.util.StdConverter<BigDecimal,Integer> {
        @Override public Integer convert(BigDecimal value) { return value.intValueExact(); }
    }
    public enum Kind { FLAT, PERCENT }

    @JsonAnySetter public void unknown(String key,Object value) { throw invalid(); }

    public static String normalize(String code) {
        if (code==null || !code.strip().matches("[A-Za-z0-9_-]{3,32}")) throw invalid();
        return code.strip().toUpperCase(Locale.ROOT);
    }

    static AuthFailure invalid() { return new AuthFailure(400,"INVALID_COUPON"); }

    static BigDecimal decimal(String value) {
        if (value==null) return null;
        if (!value.matches("[0-9]{1,13}(\\.[0-9]{1,2})?")) throw invalid();
        return new BigDecimal(value).setScale(2);
    }

    void validate() {
        if (kind==null || amount==null || decimal(amount).signum()<=0 ||
            (kind==Kind.PERCENT && (decimal(amount).compareTo(BigDecimal.valueOf(100))>0 ||
                cap==null || decimal(cap).signum()<=0)) ||
            (kind==Kind.FLAT && cap!=null) || (nights!=null && (nights<1 || nights>30)) ||
            (totalLimit!=null && totalLimit<1) || (guestLimit!=null && (guestLimit<1 ||
                (totalLimit!=null && guestLimit>totalLimit))) ||
            (startsAt!=null && endsAt!=null && !startsAt.isBefore(endsAt))) throw invalid();
        decimal(minimum);
    }

    boolean sameFinancialTerms(CouponTerms other) {
        return kind==other.kind && decimal(amount).equals(decimal(other.amount)) &&
            Objects.equals(decimal(cap),decimal(other.cap)) && Objects.equals(nights,other.nights) &&
            Objects.equals(decimal(minimum),decimal(other.minimum));
    }

    public static final class Unavailable extends AuthFailure {
        public final String detail;
        public Unavailable(String detail) {
            super(409,"COUPON_UNAVAILABLE");
            this.detail=detail;
        }
    }

    public void check(Instant now, BigDecimal subtotal, int stayLength, long used, long byGuest) {
        if (startsAt!=null && now.isBefore(startsAt)) throw new Unavailable("This coupon is not active yet.");
        if (endsAt!=null && !now.isBefore(endsAt)) throw new Unavailable("This coupon has expired.");
        if (minimum!=null && subtotal.compareTo(decimal(minimum))<0)
            throw new Unavailable("Spend at least INR "+minimum+" before tax to use this coupon.");
        if (nights!=null && stayLength<nights) throw new Unavailable("Stay at least "+nights+" nights to use this coupon.");
        if (totalLimit!=null && used>=totalLimit) throw new Unavailable("This coupon has reached its usage limit.");
        if (guestLimit!=null && byGuest>=guestLimit) throw new Unavailable("You have reached your limit for this coupon.");
    }
}

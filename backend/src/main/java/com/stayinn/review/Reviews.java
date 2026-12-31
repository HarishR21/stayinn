package com.stayinn.review;

import com.stayinn.auth.AuthFailure;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.util.StdConverter;

@Service
@RequiredArgsConstructor
public class Reviews {
    private final JdbcClient db;
    private final Clock clock;

    public static class Rating extends StdConverter<Object,Integer> {
        @Override public Integer convert(Object value) {
            if (value instanceof Integer rating) return rating;
            throw new IllegalArgumentException("Expected an integer rating");
        }
    }
    public record ReviewInput(@NotNull @Min(1) @Max(5) @JsonDeserialize(converter=Rating.class) Integer rating,
                              @Schema(maxLength=1000) String text) {}

    @Transactional
    public void publish(UUID guest,UUID booking,ReviewInput input) {
        var text=input.text();
        if (text!=null && (text.indexOf(0)>=0 || text.codePointCount(0,text.length())>1000))
            throw new AuthFailure(400,"VALIDATION_FAILED");
        var state=db.sql("""
            select s.state from booked_stay s join booking b on b.id=s.booking_id
            where b.id=? and b.guest_id=? for update of s
            """).params(booking,guest).query(String.class).optional()
            .orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        if (!state.equals("CHECKED_OUT")) throw new AuthFailure(409,"REVIEW_NOT_ELIGIBLE");
        int inserted=db.sql("""
            insert into stay_review(booking_id,hotel_id,first_name,stay_month,rating,feedback,published_at)
            select s.booking_id,s.hotel_id,substring(a.full_name from '[^[:space:]]+'),
                   date_trunc('month',s.arrival::timestamp)::date,?,?,?
            from booked_stay s join booking b on b.id=s.booking_id join account a on a.id=b.guest_id
            where s.booking_id=? and a.id=?
            on conflict (booking_id) do nothing
            """).param(input.rating()).param(text).param(clock.instant().atOffset(java.time.ZoneOffset.UTC))
            .param(booking).param(guest).update();
        if (inserted==0) throw new AuthFailure(409,"REVIEW_ALREADY_PUBLISHED");
    }
}

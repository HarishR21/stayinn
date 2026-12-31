package com.stayinn.booking;

import com.stayinn.TestcontainersConfiguration;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest(properties="stayinn.demo.enabled=true")
@Import(TestcontainersConfiguration.class)
class DemoSeedTests {
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired Clock clock;
    @Autowired Cancellation cancellation;
    @MockitoBean RazorpayGateway gateway;

    private void script(String name) throws Exception {
        db.execute(new ClassPathResource("demo/"+name+".sql").getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test @Transactional
    void demoCancellationSettlesOnceWithoutGateway() throws Exception {
        db.execute("set local time zone 'Asia/Kolkata'");
        db.execute("create temp table credentials as select n,'unused' hash from generate_series(-2,150)n");
        script("catalog");
        new DemoStays(db,json,clock.instant()).load(2400,150);
        script("history");
        script("verify");
        assertEquals(600,db.queryForObject("select count(*) from stay_review",Integer.class));
        assertTrue(db.queryForObject("""
            select exists(select from nightly_inventory a join nightly_inventory b using(type_id)
              where a.stay_date=current_date+9 and b.stay_date=current_date+10
                and a.sold=a.total and b.sold=b.total-1)
            """,Boolean.class));
        assertTrue(db.queryForObject("select exists(select from payment_refund where reason='EARLY_CHECKOUT')",Boolean.class));
        var stay=db.queryForMap("""
            select id,guest,total from stays where state='CONFIRMED' and method='ONLINE'
              and arrival>current_date+2 order by n limit 1
            """);
        UUID guest=(UUID)stay.get("guest"), id=(UUID)stay.get("id");
        var preview=cancellation.preview(guest,id);
        assertEquals(stay.get("total").toString(),preview.refund());
        cancellation.cancel(guest,id,preview.previewId());
        cancellation.cancel(guest,id,preview.previewId());
        var refund=db.queryForMap("select status,amount,provider_id from payment_refund where payment_id=?","demo_pay_"+id);
        assertEquals("PROCESSED",refund.get("status"));
        assertEquals(stay.get("total"),refund.get("amount"));
        assertTrue(refund.get("provider_id").toString().startsWith("demo_rfnd_"));
        verifyNoInteractions(gateway);
    }
}

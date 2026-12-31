package com.stayinn;

import com.stayinn.auth.*;
import com.stayinn.notification.*;
import com.stayinn.partner.PartnerService;
import jakarta.servlet.http.Cookie;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class PartnerTests {
    @Autowired MockMvc mvc;
    @Autowired PartnerService partners;
    @Autowired RegistrationService registrations;
    @Autowired DeliveryWorker worker;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcClient db;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;
    @MockitoBean org.springframework.mail.javamail.JavaMailSenderImpl mail;
    @MockitoBean Clock clock;
    Instant now=Instant.parse("2026-12-29T00:00:00Z");
    UUID adminId=UUID.randomUUID();
    String email=UUID.randomUUID()+"@example.test";
    String password=UUID.randomUUID()+"Aa1!";
    String code;
    UUID user;
    UUID application;
    Cookie applicant,admin;
    String root="/api/v1/";
    String queue="partner-applications";
    String resubmit=queue+"/mine/resubmit";

    @BeforeEach void setup() {
        when(clock.instant()).thenAnswer(call -> now);
        doAnswer(call -> {
            SimpleMailMessage message=call.getArgument(0);
            if (message.getSubject().startsWith("Verify")) code=message.getText().split(" is ")[1].substring(0,6);
            return null;
        }).when(mail).send(any(SimpleMailMessage.class));
    }

    @AfterEach void finishDueWork() {
        // The shared PostgreSQL fixture retains Admins. Finish this case's fan-out
        // so it cannot consume the next case's bounded delivery batch.
        while (worker.deliverOne()) { }
    }

    ResultActions send(String path,Cookie cookie,Object body) throws Exception {
        var request=post(root+path).with(csrf()).header("X-Real-IP",email);
        if (cookie!=null) request.cookie(cookie);
        if (body!=null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }

    Cookie login(String address) throws Exception {
        return send("sessions/password",null,Map.of("email",address,"password",password))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    Cookie create(UUID id,String role) throws Exception {
        db.sql("insert into account values (?,?,?,?,?,?,?,?)").params(id,id+"@example.test","Test Member",
            "+910123456789",passwords.encode(password),role,"ACTIVE",java.sql.Timestamp.from(now)).update();
        return login(id+"@example.test");
    }

    RegistrationInput input(String name,String type) {
        return new RegistrationInput("Partner",email,"0123456789",password,password,type,name);
    }

    void submit() throws Exception {
        admin=create(adminId,"ADMIN");
        var id=registrations.send(input(" Courtyard ","PARTNER"),null,email).registrationId();
        assertEquals(0,count("select count(*) from account where email=?",email));
        String path="registrations/"+id+"/verify";
        applicant=send(path,null,Map.of("code",code)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING_APPROVAL")).andExpect(jsonPath("$.role").value("PARTNER"))
            .andReturn().getResponse().getCookie("SESSION");
        send(path,null,Map.of("code",code)).andExpect(status().isBadRequest());
        user=db.sql("select id from account where email=?").param(email).query(UUID.class).single();
        application=partners.mine(user).applicationId();
    }

    int count(String sql,Object arg) { return db.sql(sql).param(arg).query(Integer.class).single(); }

    PartnerService.Correction correction() {
        return new PartnerService.Correction(application,"Updated Member","9876543210","New Courtyard");
    }

    @Test void registrationBoundariesAndResend() throws Exception {
        for (var bad:List.of(input(null,"PARTNER"),input("  ","PARTNER"),input("x".repeat(151),"PARTNER"),
                input("Business","GUEST"),input(null,"ADMIN"),input("Business",null)))
            send("registrations",null,bad).andExpect(status().isBadRequest());
        String name="x".repeat(150);
        var id=registrations.send(input(name,"PARTNER"),null,email).registrationId();
        assertThrows(AuthFailure.class,()->registrations.send(null,id,email));
        now=now.plusSeconds(60);
        registrations.send(null,id,email);
        user=registrations.verify(id,code,email);
        assertEquals(name,partners.mine(user).businessName());
        send("registrations",null,input(null,"GUEST")).andExpect(status().isConflict());
    }

    @Test void restrictedAccessAndReview() throws Exception {
        submit();
        String mine=root+queue+"/mine";
        mvc.perform(get(mine)).andExpect(status().isUnauthorized());
        mvc.perform(get(mine).cookie(applicant)).andExpect(status().isOk())
            .andExpect(jsonPath("$.businessName").value("Courtyard"));
        mvc.perform(get(root+"users/me").cookie(applicant)).andExpect(status().isForbidden());
        send("hotels",applicant,Map.of()).andExpect(status().isForbidden());
        mvc.perform(get(root+queue).cookie(applicant)).andExpect(status().isForbidden());
        mvc.perform(get(mine).cookie(admin)).andExpect(status().isForbidden());
        Cookie guest=create(UUID.randomUUID(),"GUEST");
        mvc.perform(get(mine).cookie(guest)).andExpect(status().isForbidden());
        mvc.perform(get(root+queue).cookie(guest)).andExpect(status().isForbidden());
        send(resubmit,applicant,correction()).andExpect(status().isConflict());
        String action=queue+"/"+application;
        send(action+"/approve",applicant,null).andExpect(status().isForbidden());
        mvc.perform(post(root+action+"/approve").cookie(admin)).andExpect(status().isForbidden());
        for (String reason:List.of("","      "," bad ","x".repeat(501)))
            send(action+"/reject",admin,Map.of("reason",reason)).andExpect(status().isBadRequest());
        send(action+"/reject",admin,Map.of("reason"," Correct name ")).andExpect(status().isNoContent());
        mvc.perform(get(mine).cookie(applicant)).andExpect(jsonPath("$.rejectionReason").value("Correct name"));
        assertEquals(403,assertThrows(AuthFailure.class,()->partners.resubmit(UUID.randomUUID(),correction())).status);
        send(resubmit,applicant,Map.of("applicationId",application,"fullName","Member","businessName","Mall",
            "mobile","0123456789","email","forged@example.test")).andExpect(status().isBadRequest());
        send(resubmit,applicant,new PartnerService.Correction(application," ","123","")).andExpect(status().isBadRequest());
        send(resubmit,applicant,correction()).andExpect(status().isOk())
            .andExpect(jsonPath("$.reviewStatus").value("PENDING_APPROVAL")).andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.mobile").value("+919876543210"));
        send(resubmit,applicant,correction()).andExpect(status().isConflict());
        send(action+"/approve",admin,null).andExpect(status().isConflict());
        mvc.perform(get(root+queue).cookie(admin).param("search",email)).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].history[1].rejectionReason").value("Correct name"))
            .andExpect(jsonPath("$.items[0].application.businessName").value("New Courtyard"));
        mvc.perform(get(root+queue).cookie(admin).param("size","100")).andExpect(status().isBadRequest());
        var current=partners.mine(user).applicationId();
        send(queue+"/"+current+"/approve",admin,null).andExpect(status().isNoContent());
        NotificationChecks.assertRecipients(db,application,"PARTNER_SUBMITTED",user);
        NotificationChecks.assertRecipients(db,application,"PARTNER_REJECTED",user);
        NotificationChecks.assertRecipients(db,current,"PARTNER_RESUBMITTED",user);
        NotificationChecks.assertRecipients(db,current,"PARTNER_APPROVED",user);
        mvc.perform(get(mine).cookie(applicant)).andExpect(status().isUnauthorized());
        var active=login(email);
        mvc.perform(get(mine).cookie(active)).andExpect(status().isForbidden());
        mvc.perform(get(root+"users/me").cookie(active)).andExpect(status().isOk());
        assertEquals(1,partners.list("APPROVED",email,0,25).totalElements());
        assertEquals(4,count("select count(*) from partner_application_history where account_id=?",user));
        assertEquals(2,count("select count(*) from auth_audit where actor_type='ADMIN' and account_id=?",user));
        assertEquals(1,count("select count(*) from notification_delivery d join notification_event e on e.id=d.event_id where e.target_id=? and event_type='PARTNER_APPROVED' and channel='EMAIL'",current));
    }

    @Test void concurrentDecisionsAndRollback() throws Exception {
        submit();
        tx.executeWithoutResult(t -> {
            partners.decide(adminId,application,null);
            t.setRollbackOnly();
        });
        assertEquals("PENDING_APPROVAL",partners.mine(user).reviewStatus());
        assertEquals(1,count("select count(*) from notification_event where target_id=?",application));
        var second=UUID.randomUUID();
        create(second,"ADMIN");
        var start=new CyclicBarrier(2);
        try (var pool=Executors.newFixedThreadPool(2)) {
            var tasks=List.<Callable<Integer>>of(
                ()->decision(start,adminId,null),
                ()->decision(start,second,new PartnerService.Rejection("Update details")));
            assertEquals(List.of(204,409),pool.invokeAll(tasks).stream().map(Future::resultNow).sorted().toList());
        }
        assertEquals(2,count("select count(*) from notification_event where target_id=?",application));
        assertEquals(2,count("select count(*) from partner_application_history where account_id=?",user));
    }

    int decision(CyclicBarrier start,UUID actor,PartnerService.Rejection rejection) throws Exception {
        start.await(5,TimeUnit.SECONDS);
        try { partners.decide(actor,application,rejection); return 204; }
        catch (AuthFailure e) { return e.status; }
    }

    @Test void concurrentCorrectionsAndRepeatedApproval() throws Exception {
        submit();
        partners.decide(adminId,application,new PartnerService.Rejection("Update details"));
        var start=new CyclicBarrier(2);
        Callable<Integer> correct=()->{
            start.await(5,TimeUnit.SECONDS);
            try { partners.resubmit(user,correction()); return 200; }
            catch (AuthFailure e) { return e.status; }
        };
        try (var pool=Executors.newFixedThreadPool(2)) {
            assertEquals(List.of(200,409),pool.invokeAll(List.of(correct,correct)).stream()
                .map(Future::resultNow).sorted().toList());
        }
        var current=partners.mine(user).applicationId();
        assertNotEquals(application,current);
        partners.decide(adminId,current,null);
        assertEquals(409,assertThrows(AuthFailure.class,()->partners.decide(adminId,current,null)).status);
        assertEquals(4,count("select count(*) from partner_application_history where account_id=?",user));
        assertEquals(1,count("select count(*) from notification_event where target_id=? and event_type='PARTNER_RESUBMITTED'",current));
        assertEquals(2,count("select count(*) from notification_delivery d join notification_event e on e.id=d.event_id where e.target_id=? and event_type='PARTNER_APPROVED'",current));
    }

    @Autowired Outbox outbox;

    @Test void inboxPagingOwnershipAndReadIsolation() throws Exception {
        submit();
        var url=root+"notifications";
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).cookie(applicant)).andExpect(status().isForbidden());
        var other=UUID.randomUUID();
        var guest=create(other,"GUEST");
        tx.executeWithoutResult(status->{
            for(int i=0;i<11;i++)
                outbox.enqueue("REFUND_FAILED",UUID.randomUUID(),"Refund failed","Review",List.of(adminId,other));
        });
        while(worker.deliverOne()) { }
        mvc.perform(get(url+"?page=-1").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(url+"?size=100").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(url+"?sort=body").cookie(admin)).andExpect(status().isBadRequest());
        var first=mvc.perform(get(url).cookie(admin)).andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadCount").value(12)).andExpect(jsonPath("$.items.length()").value(10))
            .andReturn().getResponse();
        var id=json.readTree(first.getContentAsString()).path("items").get(0).path("id").asString();
        mvc.perform(get(url+"?page=1").cookie(admin)).andExpect(jsonPath("$.items.length()").value(2))
            .andExpect(jsonPath("$.items[0].id").value(org.hamcrest.Matchers.not(id)));
        var single="notifications/"+id+"/mark-read";
        mvc.perform(post(root+single).cookie(admin)).andExpect(status().isForbidden());
        send(single,guest,null).andExpect(status().isNotFound());
        send(single,admin,null).andExpect(jsonPath("$.unreadCount").value(11));
        now=now.plusSeconds(30);
        send(single,admin,null).andExpect(jsonPath("$.unreadCount").value(11));
        assertEquals(now.minusSeconds(30),db.sql("select read_at from inbox_message where id=?")
            .param(UUID.fromString(id)).query(java.sql.Timestamp.class).single().toInstant());
        for(int i=0;i<2;i++)
            send("notifications/mark-all-read",admin,null).andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(get(url+"?size=25").cookie(admin)).andExpect(jsonPath("$.totalElements").value(12))
            .andExpect(jsonPath("$.items[?(@.destination == '/admin/partner-applications')]").isNotEmpty());
        mvc.perform(get(url).cookie(guest)).andExpect(jsonPath("$.unreadCount").value(11))
            .andExpect(jsonPath("$.items[0].destination").doesNotExist());
    }

    @Test void pollingDoesNotExtendAdminIdleTime() throws Exception {
        admin=create(adminId,"ADMIN");
        now=now.plusSeconds(899);
        mvc.perform(get(root+"notifications").cookie(admin)).andExpect(status().isOk());
        now=now.plusSeconds(1);
        mvc.perform(get(root+"notifications").cookie(admin)).andExpect(status().isUnauthorized());
    }

    @Test void concurrentWorkersDeliverOncePerRecipientAndChannel() throws Exception {
        submit();
        var start=new CyclicBarrier(2);
        Callable<Boolean> run=()->{
            start.await(5,TimeUnit.SECONDS);
            worker.dispatch();
            return true;
        };
        try (var pool=Executors.newFixedThreadPool(2)) {
            for (var result:pool.invokeAll(List.of(run,run))) assertTrue(result.get());
        }
        worker.dispatch();
        assertEquals(2,count("select count(*) from notification_delivery where recipient=? and attempts=1 and status='SENT'",user));
        assertEquals(1,count("select count(*) from inbox_message where recipient=?",user));
        assertEquals(2,count("select count(*) from notification_delivery d join notification_event e on e.id=d.event_id where d.recipient=? and event_type='PARTNER_SUBMITTED' and status='SENT'",adminId));
        verify(mail,times(1)).send(argThat((SimpleMailMessage m)->email.equals(m.getTo()[0])
            && m.getSubject().equals("StayInn Partner application submitted")));
    }

    @Autowired com.stayinn.jobs.Sweeps sweeps;

    @Test void abandonedDeliveryAndCleanupPreserveInboxAndAudit() throws Exception {
        submit();
        var event=db.sql("select id from notification_event where target_id=?").param(application).query(UUID.class).single();
        // Lose the claim before commit, as when PostgreSQL closes a disconnected worker session.
        tx.executeWithoutResult(status->{
            db.sql("select id from notification_delivery where event_id=? for update").param(event).query(Long.class).list();
            db.sql("update notification_delivery set status='SENT' where event_id=?").param(event).update();
            status.setRollbackOnly();
        });
        var origin=com.stayinn.jobs.JobRuns.Origin.STARTUP;
        var job=com.stayinn.jobs.JobRuns.Job.NOTIFICATIONS;
        assertEquals("SUCCEEDED",sweeps.run(job,origin,null).outcome());
        assertEquals(1,count("select count(*) from inbox_message where recipient=?",user));
        db.sql("update notification_delivery set status='PENDING' where event_id=? and channel='INBOX'").param(event).update();
        sweeps.run(job,origin,null);
        db.sql("insert into password_reset values (?,?::bytea,?)")
            .params(user,new byte[]{1,2,3},java.sql.Timestamp.from(now)).update();
        now=now.plus(Duration.ofDays(31));
        var cleanup=sweeps.run(com.stayinn.jobs.JobRuns.Job.AUTH_CLEANUP,origin,null);
        assertTrue(cleanup.processed()>0);
        assertEquals(0,count("select count(*) from password_reset where account_id=?",user));
        assertEquals(1,count("select count(*) from inbox_message where recipient=?",user));
        assertTrue(count("select count(*) from auth_audit where account_id=?",user)>0);
        assertEquals(1,count("select count(*) from scheduled_job_run where id=?",cleanup.runId()));
    }

    @Test void independentChannelsAndRetryDeadlines() throws Exception {
        submit();
        assertEquals(2,count("select count(*) from notification_delivery where recipient=?",user));
        doAnswer(call -> {
            SimpleMailMessage message=call.getArgument(0);
            if (email.equals(message.getTo()[0])) throw new MailSendException("unavailable");
            return null;
        }).when(mail).send(any(SimpleMailMessage.class));
        worker.dispatch();
        assertEquals(1,count("select count(*) from inbox_message where recipient=?",user));
        String sql="select attempts from notification_delivery where channel='EMAIL' and recipient=?";
        int attempts=1;
        for (int delay:List.of(60,300,900)) {
            now=now.plusSeconds(delay-1);
            worker.dispatch();
            assertEquals(attempts,count(sql,user));
            now=now.plusSeconds(1);
            worker.dispatch();
            assertEquals(++attempts,count(sql,user));
        }
        now=now.plusSeconds(3600);
        worker.dispatch();
        assertEquals(1,count("select count(*) from notification_delivery where recipient=? and status='FAILED'",user));
        assertEquals(1,count("select count(*) from inbox_message where recipient=?",user));
    }
}

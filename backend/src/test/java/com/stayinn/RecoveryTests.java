package com.stayinn;

import com.stayinn.auth.*;
import jakarta.servlet.http.Cookie;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class RecoveryTests {
    @Autowired MockMvc mvc;
    @Autowired LoginService login;
    @Autowired AuthHistory history;
    @Autowired JdbcClient db;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;
    @MockitoBean org.springframework.mail.javamail.JavaMailSenderImpl mail;
    @MockitoBean Clock clock;
    Instant now = Instant.parse("2026-12-29T00:00:00Z");
    UUID user = UUID.randomUUID();
    String address = user+"@example.test";
    String ip = "ip:"+user;
    String password = UUID.randomUUID()+"Aa1!";
    @Autowired ResetService resets;
    String next = UUID.randomUUID()+"Aa1!";
    BlockingQueue<String> inbox = new LinkedBlockingQueue<>();

    @BeforeEach void setup() {
        when(clock.instant()).thenAnswer(call -> now);
        doAnswer(call -> {
            SimpleMailMessage message = call.getArgument(0);
            if (message.getSubject().startsWith("Reset"))
                inbox.add(message.getText().split("/reset-password#")[1].substring(0,43));
            return null;
        }).when(mail).send(any(SimpleMailMessage.class));
    }

    void account(String role, String state, boolean verified) {
        db.sql("insert into account values (?,?,?,?,?,?,?,?)")
            .params(user,address,"Test User","+910123456789",passwords.encode(password),role,state,
                verified ? java.sql.Timestamp.from(now) : null).update();
    }

    ResultActions postJson(String path, Object body) throws Exception {
        return mvc.perform(post("/api/v1/"+path).with(csrf()).header("X-Real-IP",user.toString())
            .contentType("application/json").content(json.writeValueAsBytes(body)));
    }

    Cookie signIn() throws Exception {
        return postJson("sessions/password",Map.of("email",address.toUpperCase(Locale.ROOT),"password",password))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    String issue() throws Exception {
        postJson("password-resets",Map.of("email",address)).andExpect(status().isAccepted())
            .andExpect(content().string(""));
        String token = inbox.poll(10,TimeUnit.SECONDS);
        assertNotNull(token);
        return token;
    }

    Map<String,String> pair(String value) {
        return Map.of("password",value,"confirmPassword",value);
    }

    ResultActions change(Cookie cookie,String old,Map<String,String> pair) throws Exception {
        return mvc.perform(post("/api/v1/users/me/change-password").cookie(cookie).with(csrf())
            .header("X-Real-IP",user.toString()).contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("currentPassword",old,"next",pair))));
    }

    ResultActions edit(Cookie cookie,Map<String,String> fields) throws Exception {
        return mvc.perform(patch("/api/v1/users/me").cookie(cookie).with(csrf())
            .contentType("application/json").content(json.writeValueAsBytes(fields)));
    }

    @ParameterizedTest
    @CsvSource({"GUEST","PARTNER","ADMIN"})
    void editOwnProfileOnly(String role) throws Exception {
        account(role,"ACTIVE",true);
        Cookie cookie = signIn();
        edit(cookie,Map.of("fullName","  New Name  ","mobile","0012345678")).andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("New Name")).andExpect(jsonPath("$.mobile").value("+910012345678"));
        edit(cookie,Map.of("mobile","9876543210")).andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("New Name"));
        for (String field : List.of("email","role","id","status"))
            edit(cookie,Map.of(field,"changed")).andExpect(status().isBadRequest());
        edit(cookie,Map.of("mobile","1234")).andExpect(status().isBadRequest());
        edit(cookie,Map.of("fullName"," ")).andExpect(status().isBadRequest());
        edit(cookie,Map.of()).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/users/me").cookie(cookie)).andExpect(jsonPath("$.email").value(address));
        mvc.perform(patch("/api/v1/users/me").cookie(cookie)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @CsvSource({"GUEST","PARTNER","ADMIN"})
    void changeRequiresCurrentPasswordAndRevokesBothSessions(String role) throws Exception {
        account(role,"ACTIVE",true);
        Cookie first = signIn(), second = signIn();
        String token = issue();
        login.send(address,ip);
        change(first,"wrong",pair(next)).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_INVALID"));
        change(first,password,pair(password)).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("PASSWORD_REUSED"));
        change(first,password,pair("weak")).andExpect(status().isBadRequest());
        change(first,password,Map.of("password",next,"confirmPassword",password)).andExpect(status().isBadRequest());
        change(first,password,pair(next)).andExpect(status().isNoContent());
        revoked(first,second);
        assertThrows(AuthFailure.class,() -> resets.complete(token,password));
        assertEquals(0,db.sql("select count(*) from login_challenge where account_id=?").param(user).query(Integer.class).single());
        assertEquals(1,db.sql("select count(*) from auth_audit where account_id=? and action='PASSWORD_CHANGE' and outcome='SUCCESS'")
            .param(user).query(Integer.class).single());
    }

    void revoked(Cookie first,Cookie second) throws Exception {
        for (var cookie : List.of(first,second))
            mvc.perform(get("/api/v1/sessions/current").cookie(cookie)).andExpect(status().isUnauthorized());
        assertThrows(AuthFailure.class,() -> login.password(address,password,ip));
        assertEquals(user,login.password(address,next,ip).id());
    }

    @ParameterizedTest
    @CsvSource({"GUEST","PARTNER","ADMIN"})
    void resetReplacesEarlierLinksRejectsReplayAndRevokesSessions(String role) throws Exception {
        account(role,"ACTIVE",true);
        var first = signIn();
        var second = signIn();
        String old = issue();
        now = now.plusSeconds(59);
        postJson("password-resets",Map.of("email",address)).andExpect(status().isTooManyRequests());
        now = now.plusSeconds(1);
        String latest = issue();
        assertThrows(AuthFailure.class,() -> resets.complete(old,next));
        String path = "password-resets/complete";
        postJson(path,Map.of("token",latest,"next",pair(password))).andExpect(status().isBadRequest());
        postJson(path,Map.of("token",latest,"next",pair(next))).andExpect(status().isNoContent());
        postJson(path,Map.of("token",latest,"next",pair(password))).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("RESET_INVALID"));
        revoked(first,second);
    }

    @Test void expiresAtFifteenMinutesAndCleansUp() throws Exception {
        account("GUEST","ACTIVE",true);
        String token = issue();
        now = now.plusSeconds(900);
        assertThrows(AuthFailure.class,() -> resets.complete(token,next));
        history.cleanup();
        assertEquals(0,db.sql("select count(*) from password_reset where account_id=?").param(user).query(Integer.class).single());
        signIn();
    }

    @Test void concurrentResetDoesNotVerifyEmail() throws Exception {
        account("GUEST","ACTIVE",false);
        String token = issue();
        now = now.plusSeconds(899);
        var gate = new CyclicBarrier(2);
        Callable<Boolean> submit = () -> {
            gate.await(10,TimeUnit.SECONDS);
            try { return user.equals(resets.complete(token,next)); }
            catch (AuthFailure failure) { assertEquals("RESET_INVALID",failure.getMessage()); return false; }
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(submit,submit));
            assertNotEquals(results.get(0).get(),results.get(1).get());
        }
        assertThrows(AuthFailure.class,() -> login.password(address,next,ip));
        assertTrue(db.sql("select verified_at is null from account where id=?").param(user).query(Boolean.class).single());
    }

    @Test void unknownAndInactiveRecipientsGetGenericResponseAndSendLimits() throws Exception {
        for (int i=0;i<5;i++) {
            if (i==1) account("GUEST","DEACTIVATED",true);
            postJson("password-resets",Map.of("email",address)).andExpect(status().isAccepted())
                .andExpect(content().string(""));
            now = now.plusSeconds(60);
        }
        postJson("password-resets",Map.of("email",address)).andExpect(status().isTooManyRequests());
        verifyNoInteractions(mail);
    }

    @Test void resetIpLimitRecoversAtFifteenMinutesAcrossAddresses() throws Exception {
        for (int i=0;i<30;i++) {
            postJson("password-resets",Map.of("email",i+address)).andExpect(status().isAccepted());
        }
        now = now.plusSeconds(899);
        postJson("password-resets",Map.of("email",address)).andExpect(status().isTooManyRequests());
        now = now.plusSeconds(1);
        postJson("password-resets",Map.of("email",address)).andExpect(status().isAccepted());
        verifyNoInteractions(mail);
    }

    @Test void resetOnlyRevokesTargetAndAuditsSignedInCaller() throws Exception {
        account("GUEST","ACTIVE",true);
        var caller = signIn();
        var target = UUID.randomUUID();
        String recipient = target+"@example.test";
        db.sql("insert into account values (?,?,?,?,?,?,?,?)")
            .params(target,recipient,"Other User","+910123456789",passwords.encode(password),"ADMIN","ACTIVE",
                java.sql.Timestamp.from(now)).update();
        var other = postJson("sessions/password",Map.of("email",recipient,"password",password))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
        mvc.perform(post("/api/v1/password-resets").cookie(caller).with(csrf())
            .header("X-Real-IP",user.toString()).contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("email",recipient)))).andExpect(status().isAccepted());
        String token = inbox.poll(10,TimeUnit.SECONDS);
        assertNotNull(token);
        mvc.perform(post("/api/v1/password-resets/complete").cookie(caller).with(csrf())
            .contentType("application/json").content(json.writeValueAsBytes(Map.of("token",token,"next",pair(next)))))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/users/me").cookie(caller)).andExpect(jsonPath("$.email").value(address));
        mvc.perform(get("/api/v1/sessions/current").cookie(other)).andExpect(status().isUnauthorized());
        assertEquals(2,db.sql("""
            select count(*) from auth_audit where account_id=? and actor_type='GUEST'
            and actor_id=? and action in ('RESET_REQUEST','PASSWORD_RESET')
            """).params(target,user).query(Integer.class).single());
    }

    @Test void anonymousRequestTargetsAccountWithoutImpersonatingIt() throws Exception {
        account("ADMIN","ACTIVE",true);
        String token = issue();
        resets.complete(token,next);
        assertEquals(2,db.sql("""
            select count(*) from auth_audit where account_id=? and actor_type='VISITOR'
            and actor_id is null and action in ('RESET_REQUEST','PASSWORD_RESET')
            """).param(user).query(Integer.class).single());
    }

    @Test void failedMailLeavesNoUsableReset() throws Exception {
        account("GUEST","ACTIVE",true);
        doThrow(new MailSendException("offline")).when(mail).send(any(SimpleMailMessage.class));
        postJson("password-resets",Map.of("email",address)).andExpect(status().isAccepted());
        for (int i=0;i<100;i++) {
            if (db.sql("""
                select count(*) from auth_audit where account_id=? and actor_type='SYSTEM'
                and actor_id is null and action='RESET_DELIVERY' and outcome='FAILURE'
                """).param(user).query(Integer.class).single()==1) {
                assertEquals(0,db.sql("select count(*) from password_reset where account_id=?")
                    .param(user).query(Integer.class).single());
                signIn();
                now = now.plusSeconds(60);
                doAnswer(call -> { inbox.add("retried"); return null; }).when(mail).send(any(SimpleMailMessage.class));
                postJson("password-resets",Map.of("email",address)).andExpect(status().isAccepted());
                assertEquals("retried",inbox.poll(10,TimeUnit.SECONDS));
                return;
            }
            Thread.sleep(50);
        }
        fail("Undelivered challenge remained active");
    }
}

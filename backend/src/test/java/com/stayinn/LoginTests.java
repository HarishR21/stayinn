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
class LoginTests {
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
    String code;

    @BeforeEach void setup() {
        when(clock.instant()).thenAnswer(call -> now);
        doAnswer(call -> {
            SimpleMailMessage message = call.getArgument(0);
            code = message.getText().split(" is ")[1].substring(0,6);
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

    @Test void unverifiedAccountNeedsEmailCodeBeforePassword() throws Exception {
        account("GUEST","ACTIVE",false);
        postJson("sessions/password",Map.of("email",address,"password",password))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
        var response = postJson("login-challenges",Map.of("email",address)).andExpect(status().isOk())
            .andReturn().getResponse();
        String id = json.readTree(response.getContentAsString()).get("challengeId").asString();
        var first = postJson("login-challenges/"+id+"/verify",Map.of("code",code))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
        var second = signIn();
        assertNotEquals(first.getValue(),second.getValue());
        mvc.perform(delete("/api/v1/sessions/current").cookie(first).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/sessions/current").cookie(first)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/me").cookie(second)).andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(address));
        var events = db.sql("select action||':'||outcome from auth_audit where account_id=?")
            .param(user).query(String.class).list();
        assertTrue(events.containsAll(List.of("PASSWORD_LOGIN:FAILURE","PASSWORD_LOGIN:SUCCESS",
            "OTP_LOGIN:SUCCESS","LOGOUT:SUCCESS")));
        assertFalse(events.toString().contains(password) || events.toString().contains(code));
    }

    @ParameterizedTest
    @CsvSource({"GUEST,30,24","PARTNER,30,12","ADMIN,15,8"})
    void sessionLimits(String role, int idle, int hours) throws Exception {
        account(role,"ACTIVE",true);
        Instant start = now;
        Cookie cookie = signIn();
        var session = get("/api/v1/sessions/current").cookie(cookie);
        mvc.perform(session).andExpect(status().isOk()).andExpect(jsonPath("$.idleMinutes").value(idle))
            .andExpect(jsonPath("$.role").value(role)).andExpect(jsonPath("$.expiresAt").value(start.plusSeconds(hours*3600L).toString()));
        now = now.plusSeconds(idle*60L);
        mvc.perform(session).andExpect(status().isUnauthorized());
        start = now;
        var active = get("/api/v1/sessions/current").cookie(signIn());
        for (int minute=idle-1;minute<hours*60;minute+=idle-1) {
            now = start.plusSeconds(minute*60L);
            mvc.perform(active).andExpect(status().isOk());
        }
        now = start.plusSeconds(hours*3600L);
        mvc.perform(active).andExpect(status().isUnauthorized());
    }

    @Test void pendingPartnerHasStatusOnly() throws Exception {
        account("PARTNER","PENDING_APPROVAL",true);
        var cookie = signIn();
        mvc.perform(get("/api/v1/sessions/current").cookie(cookie)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));
        mvc.perform(get("/api/v1/users/me").cookie(cookie)).andExpect(status().isForbidden());
        db.sql("update account set status='DEACTIVATED' where id=?").param(user).update();
        mvc.perform(get("/api/v1/sessions/current").cookie(cookie)).andExpect(status().isForbidden());
        assertThrows(AuthFailure.class,() -> login.password(address,password,ip));
        login.send(address,ip);
        verifyNoInteractions(mail);
    }

    @Test void throttleByAccountAndIpAcrossMethodsThenRecover() {
        account("GUEST","ACTIVE",true);
        var challenge = login.send(address,ip);
        String wrong = code.equals("111111") ? "222222" : "111111";
        for (int i=0;i<4;i++) assertEquals(401,assertThrows(AuthFailure.class,
            () -> login.password(address,"incorrect",ip)).status);
        assertEquals(401,assertThrows(AuthFailure.class,() -> login.verify(challenge.challengeId(),wrong,ip)).status);
        assertEquals(429,assertThrows(AuthFailure.class,() -> login.password(address,password,"other")).status);
        assertEquals(429,assertThrows(AuthFailure.class,() -> login.password("unknown@example.test",password,ip)).status);
        now = now.plusSeconds(900);
        assertEquals(user,login.password(address,password,ip).id());
    }

    @Test void genericUnknownAndMailFailure() {
        var unknown = login.send(address,ip);
        verifyNoInteractions(mail);
        assertThrows(AuthFailure.class,() -> login.verify(unknown.challengeId(),"123456",ip));
        assertThrows(AuthFailure.class,() -> login.password(address,password,ip));
        account("GUEST","ACTIVE",true);
        now = now.plusSeconds(60);
        doThrow(new MailSendException("offline")).when(mail).send(any(SimpleMailMessage.class));
        assertEquals(503,assertThrows(AuthFailure.class,() -> login.send(address,ip)).status);
        assertEquals(user,login.password(address,password,ip).id());
    }

    @Test void expiryReplacementSendLimitsAndCleanup() {
        account("ADMIN","ACTIVE",true);
        var first = login.send(address,ip);
        String old = code;
        now = now.plusSeconds(59);
        assertEquals(429,assertThrows(AuthFailure.class,() -> login.send(address,ip)).status);
        now = now.plusSeconds(1);
        var replacement = login.send(address,ip);
        assertThrows(AuthFailure.class,() -> login.verify(first.challengeId(),old,ip));
        now = now.plusSeconds(300);
        assertThrows(AuthFailure.class,() -> login.verify(replacement.challengeId(),code,ip));
        for (int i=0;i<3;i++) {
            login.send(address,ip);
            now = now.plusSeconds(60);
        }
        assertEquals(429,assertThrows(AuthFailure.class,() -> login.send(address,ip)).status);
        now = now.plusSeconds(300);
        history.cleanup();
        assertEquals(0,db.sql("select count(*) from login_challenge where account_id=?").param(user).query(Integer.class).single());
        assertEquals(1,db.sql("select count(*) from auth_audit where account_id=? and actor_type='ADMIN'").param(user).query(Integer.class).single());
        assertEquals(user,login.password(address,password,ip).id());
    }

    @Test void oneCodeHasOneWinner() throws Exception {
        account("GUEST","ACTIVE",true);
        UUID id = login.send(address,ip).challengeId();
        var gate = new CyclicBarrier(2);
        Callable<Boolean> submit = () -> {
            gate.await(10,TimeUnit.SECONDS);
            try { return login.verify(id,code,UUID.randomUUID().toString()).id().equals(user); }
            catch (AuthFailure failure) { assertEquals(401,failure.status); return false; }
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(submit,submit));
            assertNotEquals(results.get(0).get(),results.get(1).get());
        }
    }
}

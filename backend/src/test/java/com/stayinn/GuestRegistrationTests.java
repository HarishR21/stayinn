package com.stayinn;

import com.stayinn.auth.*;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class GuestRegistrationTests {
    @Autowired MockMvc mvc;
    @Autowired RegistrationService service;
    @Autowired AuthHistory history;
    @Autowired JdbcClient db;
    @MockitoBean org.springframework.mail.javamail.JavaMailSenderImpl mail;
    @MockitoBean Clock clock;
    Instant now = Instant.parse("2026-12-29T00:00:00Z");
    String address = UUID.randomUUID()+"@example.test";
    String password = UUID.randomUUID()+"Aa1!";
    String code;
    RegistrationInput guest() {
        return new RegistrationInput("Guest",address,"0123456789",password,password);
    }

    @BeforeEach void setup() {
        when(clock.instant()).thenAnswer(call -> now);
        doAnswer(call -> {
            SimpleMailMessage message = call.getArgument(0);
            code = message.getText().split(" is ")[1].substring(0,6);
            return null;
        }).when(mail).send(any(SimpleMailMessage.class));
    }

    int accounts() {
        return db.sql("select count(*) from account where email=?").param(address).query(Integer.class).single();
    }

    @Test void registrationContractAndResend() throws Exception {
        var json = new tools.jackson.databind.ObjectMapper();
        mvc.perform(get("/api/v1/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        var response = mvc.perform(post("/api/v1/registrations").with(csrf())
            .contentType("application/json").content(json.writeValueAsBytes(guest())))
            .andExpect(status().isOk()).andReturn().getResponse();
        String id = json.readTree(response.getContentAsString()).get("registrationId").asString();
        String resend = "/api/v1/registrations/"+id+"/resend";
        mvc.perform(post(resend).with(csrf())).andExpect(status().isTooManyRequests());
        now = now.plusSeconds(60);
        mvc.perform(post(resend).with(csrf())).andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationId").value(id));
        assertEquals(0,accounts());
        assertFalse(guest().toString().contains(password));
        assertFalse(new AuthController.Verification(code).toString().contains(code));
    }

    @Test void boundariesAndCleanup() {
        UUID id = service.send(guest(),null,address).registrationId();
        assertEquals(0,accounts());
        String old = code;
        now = now.plusSeconds(59);
        assertThrows(AuthFailure.class, () -> service.send(null,id,address));
        now = now.plusSeconds(1);
        service.send(null,id,address);
        assertThrows(AuthFailure.class, () -> service.verify(id,old,address));
        now = now.plusSeconds(300);
        assertThrows(AuthFailure.class, () -> service.verify(id,code,address));
        for (int i=0;i<3;i++) {
            service.send(null,id,address);
            now = now.plusSeconds(60);
        }
        assertEquals(429,assertThrows(AuthFailure.class, () -> service.send(null,id,address)).status);
        now = now.plusSeconds(360);
        history.cleanup();
        assertThrows(AuthFailure.class, () -> service.verify(id,code,address));
        assertEquals(0,accounts());
    }

    @Test void replacingRegistrationCannotReuseAbandonedDetails() {
        var original = service.send(guest(),null,address);
        now = now.plusSeconds(60);
        var replacement = new RegistrationInput("New Guest",address.toUpperCase(Locale.ROOT),
            "1234567890",password,password);
        var current = service.send(replacement,null,address);
        assertThrows(AuthFailure.class, () -> service.verify(original.registrationId(),code,address));
        UUID user = service.verify(current.registrationId(),code,address);
        assertEquals("New Guest",db.sql("select full_name from account where id=?").param(user).query(String.class).single());
        assertEquals(1,accounts());
    }

    @Test void rejectRoleAndUntrustedOrigin() throws Exception {
        mvc.perform(post("/api/v1/registrations").with(csrf()).contentType("application/json")
            .content("""
                {"role":"ADMIN","email":"guest@example.test","fullName":"Guest","mobile":"1234567890",
                 "password":"%s","confirmPassword":"%s"}
                """.formatted(password,password))).andExpect(status().isBadRequest());
        mvc.perform(options("/api/v1/registrations").header("Origin","https://other.example")
            .header("Access-Control-Request-Method","POST"))
            .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        verifyNoInteractions(mail);
    }

    @Test void failedDeliveryCannotActivateAccount() {
        doThrow(new MailSendException("offline")).when(mail).send(any(SimpleMailMessage.class));
        assertEquals(503,assertThrows(AuthFailure.class, () -> service.send(guest(),null,address)).status);
        assertEquals(0,accounts());
    }

    @Test void fiveFailuresInvalidateCode() {
        UUID id = service.send(guest(),null,address).registrationId();
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int i=0;i<5;i++) assertThrows(AuthFailure.class, () -> service.verify(id,wrong,address));
        assertEquals(429,assertThrows(AuthFailure.class, () -> service.verify(id,code,address)).status);
        assertEquals(0,accounts());
    }

    @Test void competingVerificationCreatesOneSession() throws Exception {
        var id = service.send(guest(),null,address).registrationId();
        var barrier = new CyclicBarrier(2);
        Callable<Integer> submit = () -> {
            barrier.await(10,TimeUnit.SECONDS);
            var response = mvc.perform(post("/api/v1/registrations/"+id+"/verify").with(csrf())
                .contentType("application/json").content("{\"code\":\""+code+"\"}")).andReturn().getResponse();
            if (response.getStatus()==200) assertNotNull(response.getCookie("SESSION"));
            return response.getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(submit,submit));
            var statuses = new ArrayList<>(List.of(results.get(0).get(),results.get(1).get()));
            Collections.sort(statuses);
            assertEquals(List.of(200,400),statuses);
        }
        assertEquals(1,accounts());
        assertThrows(AuthFailure.class, () -> service.verify(id,code,address));
        assertEquals(409,assertThrows(AuthFailure.class, () -> service.send(guest(),null,address)).status);
        assertTrue(db.sql("select password_hash from account where email=?").param(address)
            .query(String.class).single().startsWith("$argon2id$"));
    }

    @Test void validateAndDenyAccess() throws Exception {
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/me").with(user("fixture").roles("ADMIN")))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/registrations")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/registrations").with(csrf()).contentType("application/json")
            .content("""
                {"email":"guest@example.test","fullName":"Guest","mobile":"1234567890",
                 "password":"short","confirmPassword":"different"}
                """)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors").isArray());
        verifyNoInteractions(mail);
    }
}

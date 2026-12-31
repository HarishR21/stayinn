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

@org.springframework.test.context.ActiveProfiles("production")
@SpringBootTest(properties="stayinn.jobs.manual=true")
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class AdministrationTests {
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
    BlockingQueue<String> inbox = new LinkedBlockingQueue<>();


    final String root = "/api/v1/";
    final String invite = "admin-invitations";
    final String accept = invite+"/accept";
    final String path = "users/"+user;
    final String recipient = UUID.randomUUID()+"@example.test";
    UUID adminId = UUID.randomUUID();
    Cookie admin;

    @BeforeEach void setup() throws Exception {
        when(clock.instant()).thenAnswer(call -> now);
        doAnswer(call -> {
            SimpleMailMessage message = call.getArgument(0);
            if (message.getSubject().startsWith("Activate"))
                inbox.add(message.getText().split("/activate-admin#")[1].substring(0,43));
            return null;
        }).when(mail).send(any(SimpleMailMessage.class));
        account(adminId,"ADMIN","ACTIVE");
        admin = signIn(adminId);
    }

    void account(UUID id,String role,String status) {
        db.sql("insert into account values (?,?,?,?,?,?,?,?)").params(id,id+"@example.test","Test Member",
            "+910123456789",passwords.encode(password),role,status,java.sql.Timestamp.from(now)).update();
    }

    ResultActions send(String endpoint,Cookie caller,Object body) throws Exception {
        var request = post(root+endpoint).with(csrf()).header("X-Real-IP",user.toString());
        if (caller!=null) request.cookie(caller);
        if (body!=null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }

    Cookie signIn(UUID id) throws Exception {
        return send("sessions/password",null,Map.of("email",id+"@example.test","password",password))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    @Test void productionOmitsManualRunsEvenWithFlag() throws Exception {
        String endpoint="scheduled-jobs/AUTH_CLEANUP/runs";
        send(endpoint,admin,null).andExpect(status().isNotFound());
        send(endpoint,null,null).andExpect(status().isNotFound());
        mvc.perform(get(root+"sessions/current").cookie(admin)).andExpect(jsonPath("$.manualJobs").value(false));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/v1/scheduled-jobs/{jobName}/runs']").doesNotExist())
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("runSweep"))));
        assertEquals(0,db.sql("select count(*) from scheduled_job_run where origin='MANUAL'").query(Integer.class).single());
    }

    Map<String,String> invitation(String email) {
        return Map.of("fullName"," New Admin ","email",email);
    }

    Map<String,Object> activation(String token) {
        return Map.of("token",token,"mobile","0123456789","next",Map.of("password",password,"confirmPassword",password));
    }

    String issue() throws Exception {
        send(invite,admin,invitation(recipient.toUpperCase(Locale.ROOT))).andExpect(status().isNoContent());
        return inbox.remove();
    }

    @Test void invitationExpiresIsReplacedAndActivatesExactlyOnce() throws Exception {
        String old = issue();
        send(invite,admin,invitation(recipient)).andExpect(status().isTooManyRequests());
        now = now.plusSeconds(60);
        String token = issue();
        send(accept,null,activation(old)).andExpect(status().isBadRequest());
        send("sessions/password",null,Map.of("email",recipient,"password",password)).andExpect(status().isUnauthorized());
        var barrier = new CyclicBarrier(2);
        Callable<Integer> redeem = () -> {
            barrier.await(10,TimeUnit.SECONDS);
            return send(accept,null,activation(token)).andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(redeem,redeem));
            assertEquals(List.of(204,400),results.stream().map(Future::resultNow).sorted().toList());
        }
        send(accept,null,activation(token)).andExpect(status().isBadRequest());
        var session = send("sessions/password",null,Map.of("email",recipient,"password",password))
            .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"))
            .andReturn().getResponse().getCookie("SESSION");
        mvc.perform(get(root+"users/me").cookie(session)).andExpect(jsonPath("$.mobile").value("+910123456789"))
            .andExpect(jsonPath("$.fullName").value("New Admin"));
        mvc.perform(get(root+"users").cookie(session)).andExpect(status().isOk());
        now = now.plusSeconds(60);
        send(invite,admin,invitation(recipient)).andExpect(status().isConflict());
    }

    @Test void rejectAt24HoursAndCleanUp() throws Exception {
        String token = issue();
        now = now.plusSeconds(86400);
        send(accept,null,activation(token)).andExpect(status().isBadRequest());
        history.cleanup();
        assertEquals(0,db.sql("select count(*) from admin_invitation where email=?").param(recipient).query(Integer.class).single());
    }

    @Test void invitationCannotPromoteAnAccountCreatedInTheMeantime() throws Exception {
        send(invite,admin,invitation(address)).andExpect(status().isNoContent());
        account(user,"GUEST","ACTIVE");
        send(accept,null,activation(inbox.remove())).andExpect(status().isConflict());
        assertEquals("GUEST",db.sql("select role from account where id=?").param(user).query(String.class).single());
    }

    @Test void failedDeliveryRevokesLinkAndAllowsLimitedRetry() throws Exception {
        doThrow(new MailSendException("offline")).when(mail).send(any(SimpleMailMessage.class));
        send(invite,admin,invitation(recipient)).andExpect(status().isServiceUnavailable());
        assertEquals(0,db.sql("select count(*) from admin_invitation where email=?").param(recipient).query(Integer.class).single());
        send(invite,admin,invitation(recipient)).andExpect(status().isTooManyRequests());
    }

    @ParameterizedTest
    @CsvSource({"GUEST","PARTNER"})
    void selfDeactivationRequiresPasswordAndOnlyAdminCanRestore(String role) throws Exception {
        account(user,role,"ACTIVE");
        var first = signIn(user);
        var second = signIn(user);
        login.send(address,ip);
        send(path+"/deactivate",first,Map.of("currentPassword","wrong")).andExpect(status().isBadRequest());
        send(path+"/deactivate",first,Map.of("currentPassword",password)).andExpect(status().isNoContent());
        for (var cookie : List.of(first,second))
            mvc.perform(get(root+"users/me").cookie(cookie)).andExpect(status().isUnauthorized());
        assertThrows(AuthFailure.class,()->login.password(address,password,ip));
        assertEquals(0,db.sql("select count(*) from login_challenge where account_id=?").param(user).query(Integer.class).single());
        clearInvocations(mail);
        now = now.plusSeconds(60);
        login.send(address,ip);
        verifyNoInteractions(mail);
        send(path+"/reactivate",admin,null).andExpect(status().isNoContent());
        signIn(user);
        send(path+"/reactivate",admin,null).andExpect(status().isConflict());
    }

    @Test void filteringOwnershipAndDecisionAudit() throws Exception {
        account(user,"PARTNER","ACTIVE");
        var partner = signIn(user);
        mvc.perform(get(root+"users").cookie(partner)).andExpect(status().isForbidden());
        mvc.perform(get(root+"users").cookie(admin).param("search",user.toString())
            .param("role","PARTNER").param("status","ACTIVE").param("size","25"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].email").value(address))
            .andExpect(jsonPath("$.items[0].passwordHash").doesNotExist());
        mvc.perform(get(root+"users").cookie(admin).param("size","100")).andExpect(status().isBadRequest());
        mvc.perform(get(root+"users").cookie(admin).param("search",adminId.toString()))
            .andExpect(jsonPath("$.totalElements").value(0));
        for (var role:List.of("ADMIN","ALL")) {
            mvc.perform(get(root+"users").cookie(admin).param("search",adminId.toString()).param("role",role))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].role").value("ADMIN"))
                .andExpect(jsonPath("$.items[0].passwordHash").doesNotExist());
        }
        send(invite,null,invitation(recipient)).andExpect(status().is4xxClientError());
        send(invite,partner,invitation(recipient)).andExpect(status().isForbidden());
        mvc.perform(post(root+invite).cookie(admin)).andExpect(status().isForbidden());
        send("users/"+adminId+"/deactivate",admin,Map.of("reason","test")).andExpect(status().isNotFound());
        send("users/"+UUID.randomUUID()+"/deactivate",partner,Map.of("currentPassword",password)).andExpect(status().isForbidden());
        send(path+"/reactivate",partner,null).andExpect(status().isForbidden());
        send(path+"/deactivate",admin,Map.of("reason"," ")).andExpect(status().isBadRequest());
        send(path+"/deactivate",admin,Map.of("reason","Owner request")).andExpect(status().isNoContent());
        mvc.perform(get(root+"users/me").cookie(partner)).andExpect(status().isUnauthorized());
        assertEquals(1,db.sql("""
            select count(*) from auth_audit where actor_id=? and account_id=? and reason='Owner request'
            and from_status='ACTIVE' and to_status='DEACTIVATED'
            """).params(adminId,user).query(Integer.class).single());
        send(path+"/reactivate",admin,null).andExpect(status().isNoContent());
    }

    @Test void accountActionsCannotApproveApplicants() throws Exception {
        account(user,"PARTNER","PENDING_APPROVAL");
        send(path+"/deactivate",admin,Map.of("reason","test")).andExpect(status().isConflict());
        send(path+"/reactivate",admin,null).andExpect(status().isConflict());
    }
}

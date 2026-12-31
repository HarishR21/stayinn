package com.stayinn.auth;

import jakarta.servlet.http.HttpSession;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final JdbcClient db;
    private final TransactionTemplate tx;
    private final AuthLimits limits;
    private final org.springframework.context.ApplicationEventPublisher events;

    public record Deactivating(UUID account,UUID actor) {}
    private final AuthHistory history;
    private final PasswordEncoder passwords;
    private final SessionService sessions;

    public record AccountRow(UUID id, String fullName, String email, String role, String status) {}
    public record AccountPage(List<AccountRow> items, int page, int size, String sort, long totalElements) {}

    public UUID admin(Authentication auth, HttpSession session) {
        var user = sessions.current(session,auth);
        if (!"ADMIN".equals(user.role()) || !"ACTIVE".equals(user.status())) throw denied();
        return UUID.fromString(auth.getName());
    }

    private AuthFailure denied() { return new AuthFailure(403,"ACCESS_DENIED"); }

    AccountPage list(String search, String role, String state, int page, int size, String sort) {
        if (page < 0 || !Set.of(10,25,50).contains(size) || search.length()>254 ||
            !Set.of("fullName,asc","fullName,desc").contains(sort) ||
            !Set.of("","ALL","GUEST","PARTNER","ADMIN").contains(role) ||
            !Set.of("","ACTIVE","DEACTIVATED","PENDING_APPROVAL","REJECTED").contains(state))
            throw new AuthFailure(400,"VALIDATION_FAILED");
        String where = """
             from account where role in ('GUEST','PARTNER','ADMIN')
             and ((:role='' and role<>'ADMIN') or :role='ALL' or role=:role) and (:state='' or status=:state)
             and (strpos(lower(full_name),lower(:q))>0 or strpos(email,lower(:q))>0)
            """;
        var filters = Map.of("role",role,"state",state,"q",search.strip());
        long count = db.sql("select count(*)"+where).params(filters).query(Long.class).single();
        String direction = sort.endsWith(",asc") ? "asc" : "desc";
        var rows = db.sql("select id,full_name,email,role,status"+where+
            " order by lower(full_name) "+direction+",id limit :limit offset :offset")
            .params(filters).param("limit",size).param("offset",(long)page*size).query(AccountRow.class).list();
        return new AccountPage(rows,page,size,sort,count);
    }

    private record Target(String status, String hash) {}

    boolean change(UUID id, boolean activate, String reason, String currentPassword,
                   Authentication auth, HttpSession session, String ip) {
        UUID actor = UUID.fromString(auth.getName());
        boolean self = actor.equals(id);
        if (self && activate) throw denied();
        if (!self) admin(auth,session);
        String email = db.sql("select email from account where id=? and role in ('GUEST','PARTNER')")
            .param(id).query(String.class).optional().orElseThrow(() -> new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        if (self ? currentPassword == null || currentPassword.isBlank() || reason != null :
            currentPassword != null || (!activate && (reason == null || reason.isBlank())))
            throw new AuthFailure(400,"VALIDATION_FAILED");

        AuthFailure failure = tx.execute(status -> {
            // Match login lock order. Keep the account locked through eligibility and revocation.
            if (self) limits.check(ip,email);
            else limits.lock(email);
            Target target = db.sql("select status,password_hash from account where id=? for update")
                .param(id).query((rs,i)->new Target(rs.getString(1),rs.getString(2))).single();
            var caller = sessions.current(session,auth);
            if (!"ACTIVE".equals(caller.status()) || (!self && !"ADMIN".equals(caller.role()))) throw denied();
            String expected = activate ? "DEACTIVATED" : "ACTIVE";
            String next = activate ? "ACTIVE" : "DEACTIVATED";
            String action = activate ? "REACTIVATE" : "DEACTIVATE";
            // Never turn pending or rejected Partner applications into approved accounts.
            if (!expected.equals(target.status())) throw new AuthFailure(409,"ACCOUNT_STATE");
            if (self && !passwords.matches(currentPassword,target.hash())) {
                limits.failed(ip,email);
                history.decision(actor,caller.role(),id,null,action,"FAILURE",null,expected,expected);
                return new AuthFailure(400,"CURRENT_PASSWORD_INVALID");
            }
            // US06-02 checks live commitments under this account lock before deactivation.
            if (!activate) events.publishEvent(new Deactivating(id,actor));
            db.sql("update account set status=?,credential_version=credential_version+1 where id=?")
                .params(next,id).update();
            sessions.revokeAll(id);
            history.decision(actor,caller.role(),id,null,action,"SUCCESS",
                reason==null ? null : reason.strip(),expected,next);
            return null;
        });
        if (failure != null) throw failure;
        return self;
    }
}

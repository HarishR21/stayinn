package com.stayinn.partner;

import com.stayinn.auth.*;
import jakarta.validation.constraints.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PartnerService {
    private final JdbcClient db;
    private final Clock clock;
    private final AuthHistory audit;
    private final SessionService sessions;
    private final com.stayinn.notification.Outbox outbox;

    public record Application(UUID applicationId,String businessName,String fullName,String email,
                              String mobile,Instant submittedAt,String reviewStatus,String rejectionReason) {}
    public record Revision(UUID applicationId,String fullName,String mobile,String businessName,
                           Instant occurredAt,String reviewStatus,String rejectionReason) {}
    public record Review(Application application,List<Revision> history) {}
    public record Page(List<Review> items,int page,int size,String sort,long totalElements) {}
    public record Correction(@NotNull UUID applicationId,@NotBlank @Size(max=120) String fullName,
                             @NotNull @Pattern(regexp="[0-9]{10}") String mobile,
                             @NotBlank @Size(max=150) String businessName) {
        public Correction {
            if (businessName!=null) businessName=businessName.strip();
            if (fullName!=null) fullName=fullName.strip();
        }
    }
    public record Rejection(@NotBlank @Size(min=5,max=500) String reason) {
        public Rejection { if (reason!=null) reason=reason.strip(); }
    }

    private static final String FIELDS = """
        select p.application_id,p.business_name,a.full_name,a.email,a.mobile,p.submitted_at,
               p.review_status,p.rejection_reason
        """;
    private static final String SOURCE = """
         from partner_profile p join account a on a.id=p.account_id where a.role='PARTNER'
        """;

    public Application mine(UUID id) {
        return db.sql(FIELDS+SOURCE+" and a.id=? and a.status in ('PENDING_APPROVAL','REJECTED')")
            .param(id).query(Application.class).optional().orElseThrow(PartnerService::conflict);
    }

    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Page list(String status,String search,int page,int size) {
        if (!Set.of("PENDING_APPROVAL","APPROVED","REJECTED").contains(status) ||
            search.length()>254 || page<0 || !Set.of(10,25,50).contains(size))
            throw new AuthFailure(400,"VALIDATION_FAILED");
        String filters=SOURCE+"""
             and p.review_status=:status and (strpos(lower(a.full_name),lower(:q))>0
             or strpos(a.email,lower(:q))>0 or strpos(lower(p.business_name),lower(:q))>0)
            """;
        var args=Map.of("status",status,"q",search.strip());
        long total=db.sql("select count(*)"+filters).params(args).query(Long.class).single();
        var rows=db.sql(FIELDS+filters+" order by p.submitted_at,p.application_id limit :limit offset :offset")
            .params(args).param("limit",size).param("offset",(long)page*size).query(Application.class).list();
        var revisions=new HashMap<UUID,List<Revision>>();
        if (!rows.isEmpty()) db.sql("""
            select p.application_id as current_id,h.application_id,h.full_name,h.mobile,h.business_name,
                   h.occurred_at,h.review_status,h.rejection_reason
            from partner_profile p join partner_application_history h using(account_id)
            where p.application_id in (:ids) order by h.id
            """).param("ids",rows.stream().map(Application::applicationId).toList())
            .query(rs -> {
                while (rs.next()) revisions.computeIfAbsent(rs.getObject(1,UUID.class),k -> new ArrayList<>())
                    .add(new Revision(rs.getObject(2,UUID.class),rs.getString(3),rs.getString(4),rs.getString(5),
                        rs.getTimestamp(6).toInstant(),rs.getString(7),rs.getString(8)));
                return true;
            });
        return new Page(rows.stream().map(row -> new Review(row,revisions.getOrDefault(row.applicationId(),List.of())))
            .toList(),page,size,"submittedAt,asc",total);
    }

    private static AuthFailure conflict() { return new AuthFailure(409,"APPLICATION_STATE"); }

    private UUID lock(UUID application,UUID owner,String expected) {
        UUID id=db.sql("select a.id"+SOURCE+"""
             and p.application_id=? and p.review_status=? and a.status=? for update of a,p
            """).params(application,expected,expected).query(UUID.class).optional().orElseThrow(PartnerService::conflict);
        if (owner!=null && !owner.equals(id)) throw new AuthFailure(403,"ACCESS_DENIED");
        return id;
    }

    @Transactional
    public Application resubmit(UUID id,Correction input) {
        lock(input.applicationId(),id,"REJECTED");
        db.sql("update account set full_name=?,mobile=?,status='PENDING_APPROVAL' where id=?")
            .params(input.fullName(),"+91"+input.mobile(),id).update();
        db.sql("""
            update partner_profile set application_id=?,business_name=?,submitted_at=?,
                rejection_reason=null,review_status='PENDING_APPROVAL' where account_id=?
            """).params(UUID.randomUUID(),input.businessName(),Timestamp.from(clock.instant()),id).update();
        recordChange(id,id,"REJECTED","PENDING_APPROVAL",null);
        return mine(id);
    }

    @Transactional
    public void decide(UUID actor,UUID application,Rejection rejection) {
        UUID id=lock(application,null,"PENDING_APPROVAL");
        boolean approve=rejection==null;
        String reason=approve ? null : rejection.reason();
        String next=approve ? "ACTIVE" : "REJECTED";
        db.sql("update partner_profile set review_status=?,rejection_reason=? where account_id=?")
            .params(approve ? "APPROVED" : "REJECTED",reason,id).update();
        db.sql("update account set status=?,credential_version=credential_version+? where id=?")
            .params(next,approve ? 1 : 0,id).update();
        if (approve) sessions.revokeAll(id);
        recordChange(id,actor,"PENDING_APPROVAL",next,reason);
    }

    public void submitted(UUID id) {
        recordChange(id,id,null,"PENDING_APPROVAL",null);
    }

    private void recordChange(UUID id,UUID actor,String from,String to,String reason) {
        db.sql("""
            insert into partner_application_history(account_id,application_id,actor_id,occurred_at,
                full_name,mobile,business_name,review_status,rejection_reason)
            select a.id,p.application_id,?,?,a.full_name,a.mobile,p.business_name,p.review_status,p.rejection_reason
            from partner_profile p join account a on a.id=p.account_id where a.id=?
            """).params(actor,Timestamp.from(clock.instant()),id).update();
        String event=switch(to) {
            case "ACTIVE" -> "PARTNER_APPROVED";
            case "REJECTED" -> "PARTNER_REJECTED";
            default -> from==null ? "PARTNER_SUBMITTED" : "PARTNER_RESUBMITTED";
        };
        audit.decision(actor,actor.equals(id) ? "PARTNER" : "ADMIN",id,null,event,"SUCCESS",reason,from,to);
        var recipients=new ArrayList<UUID>();
        recipients.add(id);
        if (to.equals("PENDING_APPROVAL")) {
            recipients.addAll(db.sql("select id from account where role='ADMIN' and status='ACTIVE'")
                .query(UUID.class).list());
        }
        String outcome=switch(event) {
            case "PARTNER_APPROVED" -> "approved";
            case "PARTNER_REJECTED" -> "rejected";
            case "PARTNER_RESUBMITTED" -> "resubmitted";
            default -> "submitted";
        };
        String subject="StayInn Partner application "+outcome;
        String instruction=switch(to) {
            case "ACTIVE" -> "Sign in again to access My hotels.";
            case "REJECTED" -> "Sign in to see the reason and correct the application.";
            default -> "Sign in to view the pending application.";
        };
        UUID application=db.sql("select application_id from partner_profile where account_id=?")
            .param(id).query(UUID.class).single();
        outbox.enqueue(event,application,subject,subject+". "+instruction,recipients);
    }
}

package com.stayinn.coupon;

import com.stayinn.auth.AuthFailure;
import java.sql.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import static com.stayinn.coupon.CouponTerms.*;

@Service
@RequiredArgsConstructor
public class CouponService {
    private final JdbcClient db;
    private final Clock clock;

    public record Coupon(UUID id,String code,CouponTerms terms,boolean active,int version,
                         boolean locked,long reserved,long consumed,long maxByGuest) {}
    public record CouponPage(List<Coupon> items,int page,int size,long totalElements) {}

    private static Timestamp stamp(Instant time) { return time==null?null:Timestamp.from(time); }
    private static Instant instant(ResultSet rs,String key) throws SQLException {
        var time=rs.getTimestamp(key);
        return time==null?null:time.toInstant();
    }

    private static final String SELECT="""
        select c.*,u.* from coupon c cross join lateral (
            select count(*)>0 locked,coalesce(sum(r),0) reserved,coalesce(sum(d),0) consumed,
                   coalesce(max(r+d),0) max_by_guest from (
                select count(*) filter(where state='RESERVED' and expires_at>?) r,
                       count(*) filter(where state='CONSUMED') d
                from coupon_use where coupon_id=c.id group by guest_id
            ) counts
        ) u
        """;

    private Coupon map(ResultSet rs,int row) throws SQLException {
        var terms=new CouponTerms(Kind.valueOf(rs.getString("kind")),rs.getString("amount"),rs.getString("cap"),
            rs.getString("minimum"),rs.getObject("nights",Integer.class),instant(rs,"starts_at"),instant(rs,"ends_at"),
            rs.getObject("total_limit",Integer.class),rs.getObject("guest_limit",Integer.class));
        return new Coupon(rs.getObject("id",UUID.class),rs.getString("code"),terms,rs.getBoolean("active"),
            rs.getInt("version"),rs.getBoolean("locked"),rs.getLong("reserved"),rs.getLong("consumed"),rs.getLong("max_by_guest"));
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public CouponPage list(String search,String status,int page,int size) {
        if (page<0 || !Set.of(10,25,50).contains(size) || search.length()>32 ||
            !Set.of("ALL","ACTIVE","INACTIVE").contains(status)) throw invalid();
        var filter=" where strpos(c.code,upper(?))>0 and (?='ALL' or c.active=?)";
        boolean active=status.equals("ACTIVE");
        var count=db.sql("select count(*) from coupon c"+filter).params(search.strip(),status,active).query(Long.class).single();
        var items=db.sql(SELECT+filter+" order by c.code limit ? offset ?")
            .params(stamp(clock.instant()),search.strip(),status,active,size,(long)page*size).query(this::map).list();
        return new CouponPage(items,page,size,count);
    }

    // Called inside the read-only quote snapshot. Expired holds count only as historical use.
    public List<java.math.BigDecimal> preview(String code,UUID guest,int nights,List<Discount.Line> lines) {
        var now=clock.instant();
        var coupon=db.sql(SELECT+" where c.code=? and c.active").params(stamp(now),normalize(code))
            .query(this::map).optional().orElseThrow(()->new Unavailable("This coupon is unknown or inactive."));
        long personal=db.sql("""
            select count(*) from coupon_use where coupon_id=? and guest_id=?
            and (state='CONSUMED' or (state='RESERVED' and expires_at>?))
            """).params(coupon.id,guest,stamp(now)).query(Long.class).single();
        coupon.terms.check(now,Discount.sum(lines),nights,coupon.reserved+coupon.consumed,personal);
        return Discount.allocate(coupon.terms,lines);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public Coupon forBooking(String code) {
        var id=db.sql("select id from coupon where code=? and active for update").param(normalize(code))
            .query(UUID.class).optional().orElseThrow(()->new Unavailable("This coupon is unknown or inactive."));
        var now=clock.instant();
        db.sql("update coupon_use set state='RELEASED' where coupon_id=? and state='RESERVED' and expires_at<=?")
            .params(id,stamp(now)).update();
        return read(id,now);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void allocate(UUID booking,UUID guest,Coupon locked,java.time.Instant deadline,java.math.BigDecimal subtotal,int nights) {
        var current=forBooking(locked.code);
        long personal=db.sql("select count(*) from coupon_use where coupon_id=? and guest_id=? and state<>'RELEASED'")
            .params(current.id,guest).query(Long.class).single();
        current.terms.check(clock.instant(),subtotal,nights,current.reserved+current.consumed,personal);
        db.sql("insert into coupon_use(booking_id,coupon_id,guest_id,state,expires_at) values (?,?,?,?,?)")
            .params(booking,current.id,guest,deadline==null?"CONSUMED":"RESERVED",deadline==null?null:stamp(deadline)).update();
    }

    public void lockReservation(UUID booking) {
        db.sql("select id from coupon where id in (select coupon_id from coupon_use where booking_id=?) for update")
            .param(booking).query(UUID.class).list();
    }

    public void settleReservation(UUID booking,boolean paid) {
        db.sql("update coupon_use set state=? where booking_id=? and state='RESERVED'")
            .params(paid?"CONSUMED":"RELEASED",booking).update();
    }

    private Coupon read(UUID id,Instant now) {
        return db.sql(SELECT+" where c.id=?").params(stamp(now),id).query(this::map).single();
    }

    private Coupon audit(UUID id,UUID actor,String action) {
        var now=clock.instant();
        db.sql("""
            insert into coupon_audit select id,version,?,?,?,to_jsonb(c) from coupon c where id=?
            """).params(actor,stamp(now),action,id).update();
        return read(id,now);
    }

    @Transactional
    public Coupon create(UUID actor,String code,CouponTerms t,boolean active) {
        t.validate();
        var id=UUID.randomUUID();
        int rows=db.sql("""
            insert into coupon(id,code,kind,amount,cap,minimum,nights,starts_at,ends_at,total_limit,guest_limit,active)
            values (?,?,?,?,?,?,?,?,?,?,?,?) on conflict(code) do nothing
            """).params(id,normalize(code),t.kind().name(),decimal(t.amount()),decimal(t.cap()),decimal(t.minimum()),
                t.nights(),stamp(t.startsAt()),stamp(t.endsAt()),t.totalLimit(),t.guestLimit(),active).update();
        if (rows==0) throw new AuthFailure(409,"COUPON_EXISTS");
        return audit(id,actor,"CREATE");
    }

    private Coupon lock(UUID id,int version) {
        int current=db.sql("select version from coupon where id=? for update").param(id).query(Integer.class)
            .optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        if (version!=current) throw new AuthFailure(409,"COUPON_STALE");
        // Read usage after acquiring the writer lock, including a concurrent first use.
        return read(id,clock.instant());
    }

    @Transactional
    public Coupon edit(UUID actor,UUID id,int version,CouponTerms t) {
        t.validate();
        var old=lock(id,version);
        if (old.locked && !old.terms.sameFinancialTerms(t)) throw new AuthFailure(409,"COUPON_LOCKED");
        if ((t.totalLimit()!=null && t.totalLimit()<old.reserved+old.consumed) ||
            (t.guestLimit()!=null && t.guestLimit()<old.maxByGuest)) throw new AuthFailure(409,"COUPON_LIMIT");
        db.sql("""
            update coupon set kind=?,amount=?,cap=?,minimum=?,nights=?,starts_at=?,ends_at=?,total_limit=?,guest_limit=?,
                version=version+1 where id=?
            """).params(t.kind().name(),decimal(t.amount()),decimal(t.cap()),decimal(t.minimum()),t.nights(),
                stamp(t.startsAt()),stamp(t.endsAt()),t.totalLimit(),t.guestLimit(),id).update();
        return audit(id,actor,"EDIT");
    }

    @Transactional
    public Coupon activate(UUID actor,UUID id,int version,boolean active) {
        if (lock(id,version).active==active) throw new AuthFailure(409,"COUPON_STALE");
        db.sql("update coupon set active=?,version=version+1 where id=?").params(active,id).update();
        return audit(id,actor,active?"ACTIVATE":"DEACTIVATE");
    }
}

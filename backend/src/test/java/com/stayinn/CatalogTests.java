package com.stayinn;

import com.stayinn.auth.AuthFailure;
import com.stayinn.coupon.*;
import com.stayinn.hotel.*;
import com.stayinn.hotel.CityService.*;
import com.stayinn.hotel.AmenityService.*;
import jakarta.servlet.http.Cookie;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CatalogTests {
    @Autowired CouponService coupons;
    String coupon="/api/v1/coupons";
    String code=UUID.randomUUID().toString().substring(0,15);
    CouponTerms flat=new CouponTerms(CouponTerms.Kind.FLAT,"250",null,null,null,null,null,null,null);

    @Test void couponLifecycleAndFirstUse() throws Exception {
        var result=send(post(coupon),admin,Map.of("code",code,"terms",flat))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.active").value(false))
            .andExpect(jsonPath("$.code").value(code.toUpperCase(Locale.ROOT))).andReturn();
        UUID id=UUID.fromString(json.readTree(result.getResponse().getContentAsString()).get("id").asString());
        var path=coupon+"/"+id;
        send(post(path+"/activate"),admin,Map.of("version",1)).andExpect(status().isOk());
        var terms=Map.of("kind","PERCENT","amount","20","cap","500","minimum","100","nights",2);
        send(patch(path),admin,Map.of("version",2,"terms",terms)).andExpect(status().isOk());
        var guest=UUID.randomUUID();
        login(guest,"GUEST","ACTIVE");
        for (String state:List.of("RESERVED","CONSUMED")) {
            var booking=UUID.randomUUID();
            db.sql("insert into booking values (?,?,?,?,?)").params(booking,guest,booking.toString(),booking,"{}").update();
            db.sql("insert into coupon_use values (?,?,?,?,now()+interval '10 minutes')")
                .params(booking,id,guest,state).update();
        }
        mvc.perform(get(coupon).cookie(admin).param("search",code).param("status","ACTIVE"))
            .andExpect(jsonPath("$.items[0].reserved").value(1)).andExpect(jsonPath("$.items[0].consumed").value(1))
            .andExpect(jsonPath("$.items[0].locked").value(true));
        for (String limit:List.of("guestLimit","totalLimit")) {
            var reduced=new HashMap<String,Object>(terms);
            reduced.put(limit,1);
            send(patch(path),admin,Map.of("version",3,"terms",reduced)).andExpect(jsonPath("$.code").value("COUPON_LIMIT"));
        }
        send(patch(path),admin,Map.of("version",3,"terms",flat)).andExpect(jsonPath("$.code").value("COUPON_LOCKED"));
        send(post(path+"/deactivate"),admin,Map.of("version",3)).andExpect(status().isOk());
        db.sql("delete from coupon_use where coupon_id=? and state='CONSUMED'").param(id).update();
        db.sql("update coupon_use set state='RELEASED' where coupon_id=?").param(id).update();
        send(patch(path),admin,Map.of("version",4,"terms",flat)).andExpect(jsonPath("$.code").value("COUPON_LOCKED"));
        var updated=new HashMap<String,Object>(terms);
        updated.put("totalLimit",5);
        updated.put("startsAt","2027-01-01T00:00:00Z");
        send(patch(path),admin,Map.of("version",4,"terms",updated)).andExpect(status().isOk())
            .andExpect(jsonPath("$.reserved").value(0)).andExpect(jsonPath("$.terms.totalLimit").value(5));
        assertEquals(5,db.sql("select count(*) from coupon_audit where coupon_id=? and actor_id=?")
            .params(id,actor).query(Integer.class).single());
    }

    @Test void couponAccessAndValidation() throws Exception {
        mvc.perform(get(coupon)).andExpect(status().isUnauthorized());
        mvc.perform(post(coupon).cookie(admin)).andExpect(status().isForbidden());
        for (String role:List.of("GUEST","PARTNER")) {
            var cookie=login(UUID.randomUUID(),role,"ACTIVE");
            mvc.perform(get(coupon).cookie(cookie)).andExpect(status().isForbidden());
            for (var req:List.of(post(coupon),patch(coupon+"/"+actor),post(coupon+"/"+actor+"/activate"),
                    post(coupon+"/"+actor+"/deactivate")))
                send(req,cookie,Map.of()).andExpect(status().isForbidden());
        }
        for(var terms:List.of(Map.of("kind","PERCENT","amount","10"),Map.of("kind","FLAT","amount","2","nights",1.5),
            Map.of("kind","PERCENT","amount","101","cap","10"),Map.of("kind","FLAT","amount","20","cap","1"),
            Map.of("kind","FLAT","amount","1","guestLimit",2,"totalLimit",1)))
            send(post(coupon),admin,Map.of("code",code,"terms",terms)).andExpect(status().isBadRequest());
        send(patch(coupon+"/"+actor),admin,Map.of("version",1,"terms",flat)).andExpect(status().isNotFound());
        mvc.perform(get(coupon).cookie(admin).param("page","-1")).andExpect(status().isBadRequest());
    }

    @Test void couponConcurrentWritesAndRollback() throws Exception {
        race(()->coupons.create(actor,code,flat,true),()->coupons.create(actor,code.toUpperCase(Locale.ROOT),flat,true));
        var id=coupons.list(code,"ALL",0,10).items().getFirst().id();
        race(()->coupons.activate(actor,id,1,false),()->coupons.edit(actor,id,1,flat));
        tx.executeWithoutResult(t->{ coupons.edit(actor,id,2,flat); t.setRollbackOnly(); });
        assertEquals(2,coupons.list(code,"ALL",0,10).items().getFirst().version());
        assertEquals(2,db.sql("select count(*) from coupon_audit where coupon_id=?").param(id).query(Integer.class).single());
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder passwords;
    @Autowired CityService cities;
    @Autowired AmenityService amenities;
    @Autowired TransactionTemplate tx;
    @MockitoBean CityUsage hotels;
    @MockitoBean AmenityUsage assignments;

    String city="/api/v1/cities";
    String amenity="/api/v1/amenities";
    UUID actor=UUID.randomUUID();
    String prefix="Lake "+actor;
    Cookie admin;
    String password=UUID.randomUUID()+"Aa1!";

    @BeforeEach void setup() throws Exception { admin=login(actor,"ADMIN","ACTIVE"); }

    Cookie login(UUID id,String role,String status) throws Exception {
        String address=id+"@example.test";
        db.sql("""
            insert into account(id,email,full_name,mobile,password_hash,role,status,verified_at)
            values (?,?,'Catalog Member','+911234567890',?,?,?,now())
            """).params(id,address,passwords.encode(password),role,status).update();
        return send(post("/api/v1/sessions/password"),null,Map.of("email",address,"password",password))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    ResultActions send(MockHttpServletRequestBuilder req,Cookie caller,Object body) throws Exception {
        if (caller!=null) req.cookie(caller);
        return mvc.perform(req.with(csrf()).contentType("application/json").content(json.writeValueAsBytes(body)));
    }

    @Test void cityLifecycleAndAudit() throws Exception {
        var response=send(post(city),admin,new NewCity(" "+prefix+"   Hills ","tamil  NADU"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value(prefix+" Hills"))
            .andExpect(jsonPath("$.country").value("India")).andExpect(jsonPath("$.state").value("Tamil Nadu"))
            .andReturn().getResponse();
        UUID id=UUID.fromString(json.readTree(response.getContentAsString()).get("id").asString());
        String path=city+"/"+id;
        send(post(city),admin,new NewCity(prefix.toUpperCase(Locale.ROOT)+" Hills","Tamil Nadu"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CITY_EXISTS"));
        var other=cities.create(actor,new NewCity(prefix+" Hills","Kerala"));
        send(patch(path),admin,Map.of("version",0,"state","Kerala")).andExpect(status().isConflict());
        send(patch(path),admin,Map.of("version",0,"name",prefix+" Ridge")).andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value(1));
        send(patch(path),admin,Map.of("version",1,"active",false)).andExpect(status().isBadRequest());
        when(hotels.hasApprovedHotel(id)).thenReturn(true);
        send(post(path+"/deactivate"),admin,new CityVersion(1L)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CITY_IN_USE"));
        send(patch(path),admin,Map.of("version",1,"state","Goa")).andExpect(status().isConflict());
        when(hotels.hasApprovedHotel(id)).thenReturn(false);
        send(post(path+"/deactivate"),admin,new CityVersion(1L)).andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false));
        send(post(path+"/deactivate"),admin,new CityVersion(2L)).andExpect(status().isConflict());
        mvc.perform(get(city).param("search",prefix.toUpperCase(Locale.ROOT))).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].id").value(other.id().toString()))
            .andExpect(jsonPath("$.states.length()").value(36));
        mvc.perform(get(city).cookie(admin).param("status","INACTIVE").param("search",prefix))
            .andExpect(jsonPath("$.items[0].id").value(id.toString()));
        send(patch(path),admin,Map.of("version",2,"active",true)).andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(true));
        assertEquals(List.of("CITY_CREATED","CITY_EDITED","CITY_DEACTIVATED","CITY_REACTIVATED"),
            db.sql("select action from catalog_audit where target_id=? and actor_id=? order by version")
                .params(id,actor).query(String.class).list());
    }

    @Test void scopeAndAssignmentGuards() throws Exception {
        for (var scope:Scope.values()) {
            send(post(amenity),admin,new NewAmenity(prefix+" "+scope,scope)).andExpect(status().isCreated());
            for (var target:List.of(Scope.HOTEL,Scope.ROOM_TYPE))
                assertEquals(scope==Scope.BOTH || scope==target,scope.permits(target));
        }
        for (String target:List.of("HOTEL","ROOM_TYPE")) {
            mvc.perform(get(amenity).param("search",prefix).param("appliesTo",target))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        }
        var both=amenities.list(prefix,"BOTH","",0,10,"name,desc").items().getFirst();
        String path=amenity+"/"+both.id();
        send(post(amenity),admin,new NewAmenity(prefix+"   both",Scope.HOTEL)).andExpect(status().isConflict());
        send(patch(path),admin,Map.of("version",0,"name",prefix+" HOTEL")).andExpect(status().isConflict());
        when(assignments.assignedTo(both.id())).thenReturn(Set.of(Scope.HOTEL));
        send(patch(path),admin,Map.of("version",0,"scope","ROOM_TYPE")).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("AMENITY_IN_USE"));
        send(patch(path),admin,Map.of("version",0,"scope","HOTEL")).andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value(both.name()));
        send(patch(path),admin,Map.of("version",0,"name","changed")).andExpect(status().isConflict());
        send(patch(path),admin,Map.of("version",1,"name",prefix+" renamed")).andExpect(status().isOk());
        assertEquals(3,db.sql("select count(*) from catalog_audit where target_id=?").param(both.id()).query(Integer.class).single());
    }

    @Test void invalidAndImmutableFields() throws Exception {
        for (String bad:List.of(" ","x".repeat(101))) {
            send(post(city),admin,Map.of("name",bad,"state","Delhi")).andExpect(status().isBadRequest());
            send(post(amenity),admin,Map.of("name",bad,"scope","BOTH")).andExpect(status().isBadRequest());
        }
        send(post(city),admin,Map.of("name","a","state","unknown")).andExpect(status().isBadRequest());
        send(post(city),admin,Map.of("name","a","state","Goa","country","other")).andExpect(status().isBadRequest());
        send(post(amenity),admin,Map.of("name","a","scope","INVALID")).andExpect(status().isBadRequest());
        for (String base:List.of(city,amenity)) {
            mvc.perform(get(base).param("page","-1")).andExpect(status().isBadRequest());
            mvc.perform(get(base).param("size","11")).andExpect(status().isBadRequest());
            mvc.perform(get(base).param("sort","other")).andExpect(status().isBadRequest());
            send(patch(base+"/"+actor),admin,Map.of("version",0)).andExpect(status().isBadRequest());
            send(patch(base+"/"+actor),admin,Map.of("name","a")).andExpect(status().isBadRequest());
            send(patch(base+"/"+actor),admin,Map.of("version",0,"name","a")).andExpect(status().isNotFound());
        }
        mvc.perform(get(amenity).param("scope","ANY")).andExpect(status().isBadRequest());
        mvc.perform(get(amenity).param("appliesTo","BOTH")).andExpect(status().isBadRequest());
        mvc.perform(get(city).cookie(admin).param("status","UNKNOWN")).andExpect(status().isBadRequest());
    }

    @Test void publicLookupAndAdminOnlyWrites() throws Exception {
        mvc.perform(get(city).param("status","ALL")).andExpect(status().isUnauthorized());
        send(post(city),null,Map.of()).andExpect(status().isUnauthorized());
        mvc.perform(post(city).cookie(admin)).andExpect(status().isForbidden());
        for (String role:List.of("GUEST","PARTNER","PENDING_APPROVAL","REJECTED")) {
            boolean restricted=role.equals("PENDING_APPROVAL") || role.equals("REJECTED");
            var user=login(UUID.randomUUID(),restricted ? "PARTNER" : role,restricted ? role : "ACTIVE");
            mvc.perform(get(city).cookie(user).param("status","ALL")).andExpect(status().isForbidden());
            for (String base:List.of(city,amenity)) {
                mvc.perform(get(base).cookie(user)).andExpect(status().isOk());
                send(post(base),user,Map.of()).andExpect(status().isForbidden());
                send(patch(base+"/"+actor),user,Map.of()).andExpect(status().isForbidden());
            }
            send(post(city+"/"+actor+"/deactivate"),user,Map.of()).andExpect(status().isForbidden());
        }
    }

    @Test void concurrentDuplicatesAndStaleEdits() throws Exception {
        race(()->cities.create(actor,new NewCity(prefix,"Goa")),
             ()->cities.create(actor,new NewCity(prefix.toUpperCase(Locale.ROOT),"goa")));
        race(()->amenities.create(actor,new NewAmenity(prefix,Scope.HOTEL)),
             ()->amenities.create(actor,new NewAmenity(prefix.toUpperCase(Locale.ROOT),Scope.BOTH)));
        UUID id=cities.list(prefix,"ALL",0,10,"name,asc").items().getFirst().id();
        race(()->cities.edit(actor,id,new CityPatch(0L,prefix+" Edited",null,null)),
             ()->cities.deactivate(actor,id,new CityVersion(0L)));
        assertEquals(2,db.sql("select count(*) from catalog_audit where target_id=?").param(id).query(Integer.class).single());
    }

    void race(Runnable left,Runnable right) throws Exception {
        var barrier=new CyclicBarrier(2);
        List<Callable<Integer>> tasks=List.of(left,right).stream().<Callable<Integer>>map(action->()->{
            barrier.await(5,TimeUnit.SECONDS);
            try { action.run(); return 200; }
            catch (AuthFailure failure) { return failure.status; }
        }).toList();
        try (var pool=Executors.newFixedThreadPool(2)) {
            assertEquals(List.of(200,409),pool.invokeAll(tasks).stream().map(Future::resultNow).sorted().toList());
        }
    }

    @Test void paginationAndAtomicRollback() {
        tx.executeWithoutResult(t->{
            for (int i=0;i<11;i++) cities.create(actor,new NewCity(prefix+" "+i,"Goa"));
            var last=cities.list(prefix,"ACTIVE",1,10,"name,desc");
            assertEquals(11,last.totalElements());
            assertEquals(prefix+" 0",last.items().getFirst().name());
            t.setRollbackOnly();
        });
        assertEquals(0,cities.list(prefix,"ALL",0,10,"name,asc").totalElements());
        assertEquals(0,db.sql("select count(*) from catalog_audit where actor_id=?").param(actor).query(Integer.class).single());
    }
}

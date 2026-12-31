package com.stayinn;

import com.stayinn.auth.AuthFailure;
import com.stayinn.pricing.NightlyRates;
import com.stayinn.pricing.NightlyRates.RateEdit;
import com.stayinn.inventory.Availability;
import com.stayinn.inventory.Maintenance;
import com.stayinn.inventory.InventoryPreparation;
import com.stayinn.inventory.RoomCatalog.TypeEdit;
import com.stayinn.inventory.PhysicalRooms.RoomEdit;
import com.stayinn.hotel.*;
import com.stayinn.hotel.Listing.*;
import com.stayinn.hotel.HotelSubmission.Submission;
import com.stayinn.hotel.AmenityService.*;
import jakarta.servlet.http.Cookie;
import java.io.InputStream;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.context.ActiveProfiles("demo")
@SpringBootTest(properties={"RAZORPAY_KEY_ID=rzp_test_fixture","RAZORPAY_KEY_SECRET=fixture","stayinn.payments.cron=-","stayinn.jobs.manual=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HotelTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder passwords;
    @Autowired HotelSubmission submissions;
    @Autowired HotelReview reviews;
    @Autowired CityService cities;
    @Autowired AmenityService amenities;
    @Autowired PropertyImages images;
    @MockitoBean ImageStore storage;
    @MockitoBean Clock clock;
    Clock time=Clock.systemUTC();

    UUID owner=UUID.randomUUID(),admin=UUID.randomUUID(),city,shared;
    String root="/api/v1/",password=UUID.randomUUID()+"Aa1!";
    byte[] jpeg;
    Cookie partner,reviewer;
    Map<String,byte[]> objects=new ConcurrentHashMap<>();

    Cookie login(UUID id,String role,String status) throws Exception {
        String address=id+"@example.test";
        db.sql("""
            insert into account(id,email,full_name,mobile,password_hash,role,status,verified_at)
            values (?,?,'Member','+911234567890',?,?,?,now())
            """).params(id,address,passwords.encode(password),role,status).update();
        if (role.equals("PARTNER")) db.sql("""
            insert into partner_profile(account_id,application_id,business_name,submitted_at,review_status)
            values (?,?,'Partner business',now(),'APPROVED')
            """).params(id,UUID.randomUUID()).update();
        return signInAgain(address);
    }
    Cookie signInAgain(String address) throws Exception {
        return mvc.perform(post(root+"sessions/password").with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("email",address,"password",password))))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    @BeforeEach void setup() throws Exception {
        when(clock.instant()).thenAnswer(call->time.instant());
        when(clock.withZone(any())).thenAnswer(call->time.withZone(call.getArgument(0)));
        jpeg=Files.readAllBytes(Path.of("../frontend/public/resort.jpg"));
        reviewer=login(admin,"ADMIN","ACTIVE");
        partner=login(owner,"PARTNER","ACTIVE");
        city=cities.create(admin,new CityService.NewCity("Town "+admin,"Goa")).id();
        shared=amenities.create(admin,new NewAmenity("Pool "+admin,Scope.BOTH)).id();
        doAnswer(call->{objects.put(call.getArgument(0),call.<InputStream>getArgument(2).readAllBytes());return null;})
            .when(storage).put(anyString(),anyString(),any(),anyLong());
        when(storage.get(anyString())).thenAnswer(call->objects.get(call.<String>getArgument(0)));
    }

    MockMultipartFile photo() { return new MockMultipartFile("files","cover.jpg","image/jpeg",jpeg); }
    UnitType type(String name,String number,int adults) {
        return new UnitType(name,"With balcony","7500.10",8,adults,4,List.of(shared),List.of(),
            List.of(new RoomNumber(number,"Ground")));
    }
    Submission input(List<String> refs,List<UnitType> types,Long version) {
        return new Submission(UUID.randomUUID(),version,new Listing("Seaview","Garden",city,"Bay Road",
            "403001","0123456789","desk@example.test","Asia/Kolkata",null,null,List.of(shared),refs,types));
    }
    Submission valid() { return input(List.of("upload:0"),List.of(type("Suite","001",8)),null); }
    ResultActions send(Cookie caller,Submission input,UUID existing,MockMultipartFile... files) throws Exception {
        var req=multipart(root+"hotels"+(existing==null ? "" : "/"+existing+"/resubmit"))
            .file(new MockMultipartFile("metadata","metadata.json","application/json",json.writeValueAsBytes(input)));
        for (var file:files) req.file(file);
        return mvc.perform(req.cookie(caller).with(csrf()));
    }
    UUID create() { return submissions.submit(owner,null,valid(),List.of(photo())).hotelId(); }
    int count(String sql,UUID id) { return db.sql(sql).param(id).query(Integer.class).single(); }

    @Test void independentReviewAndRetainedPreview() throws Exception {
        var response=send(partner,valid(),null,photo()).andExpect(status().isCreated()).andReturn().getResponse();
        UUID id=UUID.fromString(json.readTree(response.getContentAsString()).get("hotelId").asString());
        UUID second=create();
        String path=root+"hotels/"+id;
        var detail=reviews.detail(owner,false,id);
        String image=root+"images/"+detail.hotel().cover();
        mvc.perform(get(image)).andExpect(status().isNotFound());
        mvc.perform(get(image).cookie(partner)).andExpect(status().isOk()).andExpect(content().bytes(jpeg));
        mvc.perform(get(image).cookie(reviewer)).andExpect(status().isOk());
        mvc.perform(get(root+"hotel-submissions").cookie(partner)).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get(root+"hotel-submissions/"+id).cookie(reviewer))
            .andExpect(jsonPath("$.listing.types[0].rooms[0].number").value("001"));
        mvc.perform(post(path+"/reject").cookie(reviewer).with(csrf()).contentType("application/json")
            .content("{\"version\":0,\"reason\":\"     \"}")).andExpect(status().isBadRequest());
        mvc.perform(post(path+"/reject").cookie(reviewer).with(csrf()).contentType("application/json")
            .content("{\"version\":0,\"reason\":\"Correct room\"}")).andExpect(status().isNoContent());
        var revised=input(detail.listing().images(),List.of(type("Deluxe","A-101",4)),1L);
        send(partner,revised,id).andExpect(status().isOk());
        send(partner,revised,id).andExpect(status().isConflict());
        assertThrows(AuthFailure.class,()->reviews.decide(admin,id,0,null));
        mvc.perform(post(path+"/approve").cookie(reviewer).with(csrf()).contentType("application/json")
            .content("{\"version\":2}")).andExpect(status().isNoContent());
        mvc.perform(get(image)).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"));
        assertEquals("PENDING_APPROVAL",reviews.detail(owner,false,second).hotel().status());
        assertEquals(4,reviews.detail(admin,true,id).history().size());
        assertEquals(4,count("select count(*) from notification_event where target_id=?",id));
        assertMessages(id,"HOTEL_SUBMITTED",owner);
        assertMessages(id,"HOTEL_RESUBMITTED",owner);
        assertMessages(id,"HOTEL_APPROVED",owner);
        assertMessages(id,"HOTEL_REJECTED",owner);
        assertEquals(180,count("select count(*) from nightly_inventory n join room_type t on n.type_id=t.id where total=1 and blocked+held+sold=0 and hotel_id=?",id));
        assertEquals("7500.10",db.sql("select base_price::text from room_type where hotel_id=?").param(id).query(String.class).single());
        assertThrows(AuthFailure.class,()->cities.deactivate(admin,city,new CityService.CityVersion(0L)));
        assertThrows(AuthFailure.class,()->cities.edit(admin,city,new CityService.CityPatch(0L,"Other",null,null)));
        assertThrows(AuthFailure.class,()->amenities.edit(admin,shared,new AmenityPatch(0L,null,Scope.HOTEL)));
        assertThrows(AuthFailure.class,()->amenities.edit(admin,shared,new AmenityPatch(0L,null,Scope.ROOM_TYPE)));
    }

    @Test void permissionsAndInvalidSubmission() throws Exception {
        for (String state:List.of("PENDING_APPROVAL","REJECTED"))
            send(login(UUID.randomUUID(),"PARTNER",state),valid(),null,photo()).andExpect(status().isForbidden());
        send(reviewer,valid(),null,photo()).andExpect(status().isForbidden());
        send(login(UUID.randomUUID(),"GUEST","ACTIVE"),valid(),null,photo()).andExpect(status().isForbidden());
        send(partner,valid(),null).andExpect(status().isBadRequest());
        send(partner,input(List.of(),valid().listing().types(),null),null,photo()).andExpect(status().isBadRequest());
        send(partner,input(List.of("upload:0"),List.of(),null),null,photo()).andExpect(status().isBadRequest());
        send(partner,input(Collections.nCopies(11,"upload:0"),valid().listing().types(),null),null,photo())
            .andExpect(status().isBadRequest());
        var six=new UnitType("View","Test","1",2,2,2,List.of(),Collections.nCopies(6,"upload:0"),List.of(new RoomNumber("1",null)));
        send(partner,input(List.of("upload:0"),List.of(six),null),null,photo()).andExpect(status().isBadRequest());
        assertEquals(0,count("select count(*) from hotel where owner_id=?",owner));
        UUID id=create();
        var other=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        mvc.perform(get(root+"hotel-submissions/"+id).cookie(other)).andExpect(status().isNotFound());
        mvc.perform(get(root+"images/"+reviews.detail(owner,false,id).hotel().cover()).cookie(other)).andExpect(status().isNotFound());
        mvc.perform(post(root+"hotels/"+id+"/approve").cookie(partner).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post(root+"hotels/"+id+"/approve").cookie(reviewer)).andExpect(status().isForbidden());
        send(other,input(List.of("upload:0"),valid().listing().types(),1L),id,photo()).andExpect(status().isNotFound());
        db.sql("update account set status='DEACTIVATED' where id=?").param(owner).update();
        assertThrows(AuthFailure.class,()->reviews.decide(admin,id,0,null));
    }

    @Test void fileContentAndCleanup() throws Exception {
        var wrong=new MockMultipartFile("files","x.png","image/png",jpeg);
        var corrupt=new MockMultipartFile("files","x.jpg","image/jpeg",new byte[]{0,1});
        var large=new MockMultipartFile("files","x.jpg","image/jpeg",Arrays.copyOf(jpeg,5242881));
        for (var file:List.of(wrong,corrupt,large)) send(partner,valid(),null,file).andExpect(status().isBadRequest());
        byte[] png=Files.readAllBytes(Path.of("../frontend/public/bright-hotel.png"));
        var validPng=new MockMultipartFile("files","photo.png","image/png",png);
        var input=input(List.of("upload:1","upload:0"),valid().listing().types(),null);
        send(partner,input,null,photo(),validPng).andExpect(status().isCreated());
        assertEquals(2,objects.size());
        send(partner,input,null,photo(),photo()).andExpect(status().isConflict());
        assertEquals(4,objects.size());
        doThrow(new java.io.IOException()).when(storage).put(anyString(),anyString(),any(),anyLong());
        send(partner,valid(),null,photo()).andExpect(status().isServiceUnavailable());
        assertEquals(1,count("select count(*) from hotel where owner_id=?",owner));
        db.sql("update staged_image set expires_at=now()").update();
        images.cleanup();
        verify(storage,atLeast(3)).remove(anyString());
    }

    @Test void sameFilenameAtBothPhotoCountLimits() throws Exception {
        var refs=java.util.stream.IntStream.range(0,15).mapToObj(i->"upload:"+i).toList();
        var suite=new UnitType("Suite","View","4500.50",8,8,4,List.of(),refs.subList(10,15),
            List.of(new RoomNumber("001",null)));
        var files=refs.stream().map(ref->photo()).toArray(MockMultipartFile[]::new);
        send(partner,input(refs.subList(0,10),List.of(suite),null),null,files).andExpect(status().isCreated());
        assertEquals(15,objects.size());
        assertEquals(15,count("select count(distinct object_key) from property_image i join hotel h on h.id=i.hotel_id where h.owner_id=?",owner));
    }

    @Test void correctedPhotosAreScopedAndReplacedOnlyOnCommit() throws Exception {
        var initial=valid();
        var atLimit=new MockMultipartFile("files","cover.jpg","image/jpeg",Arrays.copyOf(jpeg,5242880));
        send(partner,initial,null,atLimit).andExpect(status().isCreated());
        send(partner,initial,null,photo()).andExpect(status().isConflict());
        var id=db.sql("select id from hotel where owner_id=?").param(owner).query(UUID.class).single();
        var original=reviews.detail(owner,false,id).listing().images();
        var foreign=reviews.detail(owner,false,create()).listing().images();
        reviews.decide(admin,id,0,"Replace the cover");
        var types=initial.listing().types();
        send(partner,input(foreign,types,1L),id).andExpect(status().isBadRequest());
        send(partner,input(List.of("upload:0","upload:0"),types,1L),id,photo()).andExpect(status().isBadRequest());
        var replacement=input(List.of("upload:0"),types,1L);
        doThrow(new java.io.IOException()).doNothing().when(storage).put(anyString(),anyString(),any(),anyLong());
        send(partner,replacement,id,photo()).andExpect(status().isServiceUnavailable());
        assertEquals(original,reviews.detail(owner,false,id).listing().images());
        mvc.perform(get(root+"images/"+original.getFirst()).cookie(partner)).andExpect(status().isOk());
        send(partner,replacement,id,photo()).andExpect(status().isOk());
        mvc.perform(get(root+"images/"+original.getFirst()).cookie(partner)).andExpect(status().isNotFound());
        assertEquals("PENDING_APPROVAL",reviews.detail(owner,false,id).hotel().status());
    }

    @Test void limitsAndDuplicateInventory() {
        var suite=type("Suite","G01",8);
        assertTrue(suite.fits(5,0) && suite.fits(4,4) && suite.fits(6,2));
        assertFalse(suite.fits(5,4) || suite.fits(2,5) || type("Suite","101",4).fits(5,0));
        for (var duplicate:List.of(type("suite","102",8),type("Another","g01",8),type("Other","103",9)))
            assertThrows(AuthFailure.class,()->input(List.of("upload:0"),List.of(suite,duplicate),null).listing().check());
    }

    @Test void concurrentReviewAndCityChange() throws Exception {
        UUID id=create();
        race(()->reviews.decide(admin,id,0,null),()->cities.deactivate(admin,city,new CityService.CityVersion(0L)));
        assertFalse(db.sql("select exists(select 1 from hotel h join city c on c.id=h.city_id where h.id=? and h.status='APPROVED' and not c.active)")
            .param(id).query(Boolean.class).single());
        if (!db.sql("select active from city where id=?").param(city).query(Boolean.class).single())
            cities.edit(admin,city,new CityService.CityPatch(1L,null,null,true));
        UUID another=create();
        race(()->reviews.decide(admin,another,0,null),()->reviews.decide(admin,another,0,"Check phone"));
        assertEquals(2,count("select count(*) from hotel_history where hotel_id=?",another));
    }

    @Test void concurrentScopeChangeAndSubmission() throws Exception {
        race(this::create,()->amenities.edit(admin,shared,new AmenityPatch(0L,null,Scope.HOTEL)));
        assertEquals(0,count("""
            select count(*) from room_type_amenity r join amenity a on a.id=r.amenity_id
            where a.id=? and a.scope='HOTEL'
            """,shared));
    }

    void race(Runnable a,Runnable b) throws Exception {
        var barrier=new CyclicBarrier(2);
        List<Callable<Integer>> tasks=List.of(a,b).stream().<Callable<Integer>>map(action->()->{
            barrier.await(10,TimeUnit.SECONDS);
            try { action.run(); return 200; }
            catch (AuthFailure ex) { return ex.status; }
        }).toList();
        try (var pool=Executors.newFixedThreadPool(2)) {
            var results=pool.invokeAll(tasks);
            assertEquals(List.of(200,409),List.of(results.get(0).get(),results.get(1).get()).stream().sorted().toList());
        }
    }

    @Autowired HotelControls controls;

    ResultActions editHotel(Cookie user,UUID id,Object patch,MockMultipartFile... files) throws Exception {
        var req=multipart(org.springframework.http.HttpMethod.PATCH,root+"hotels/"+id)
            .file(new MockMultipartFile("metadata","metadata.json","application/json",json.writeValueAsBytes(patch)));
        for (var file:files) req.file(file);
        return mvc.perform(req.cookie(user).with(csrf()));
    }

    ResultActions change(Cookie user,String path,Object body) throws Exception {
        var req=post(root+path).cookie(user).with(csrf());
        if (body!=null) req.contentType("application/json").content(json.writeValueAsBytes(body));
        return mvc.perform(req);
    }

    @Test void galleryChangesAreAtomicAndScoped() throws Exception {
        var suite=new UnitType("Suite","Sea view","2500",2,2,1,List.of(shared),List.of("upload:1"),
            List.of(new RoomNumber("101",null)));
        var id=submissions.submit(owner,null,input(List.of("upload:0"),List.of(suite),null),List.of(photo(),photo())).hotelId();
        var original=reviews.detail(owner,false,id).listing();
        var room=original.types().getFirst().images().getFirst();
        var patch=new HashMap<String,Object>(Map.of("version",1,"description","New view","amenities",List.of(),"images",original.images()));
        editHotel(partner,id,patch).andExpect(status().isConflict());
        reviews.decide(admin,id,0,null);
        editHotel(reviewer,id,patch).andExpect(status().isForbidden());
        editHotel(login(UUID.randomUUID(),"PARTNER","ACTIVE"),id,patch).andExpect(status().isNotFound());
        for (var key:List.of("name","address","types","ownerId","phone","zone","status","commission")) {
            patch.put(key,"Changed");
            editHotel(partner,id,patch).andExpect(status().isBadRequest());
            patch.remove(key);
        }
        for (var invalid:List.of(List.of(),List.of(room),reviews.detail(owner,false,create()).listing().images(),
                Collections.nCopies(11,original.images().getFirst()),List.of("upload:0"))) {
            patch.put("images",invalid);
            editHotel(partner,id,patch).andExpect(status().isBadRequest());
        }
        var old=original.images().getFirst();
        patch.put("images",List.of("upload:0",old));
        editHotel(partner,id,patch,photo()).andExpect(status().isNoContent());
        var edited=reviews.detail(owner,false,id);
        assertEquals("New view",edited.listing().description());
        assertTrue(edited.listing().amenities().isEmpty());
        assertEquals(original.types(),edited.listing().types());
        assertEquals("APPROVED",edited.hotel().status());
        assertEquals(2,edited.listing().images().size());
        assertEquals(old,edited.listing().images().getLast());
        assertEquals("HOTEL_EDITED",edited.history().getFirst().action());
        editHotel(partner,id,patch,photo()).andExpect(status().isConflict());
        patch.put("version",2);
        patch.put("images",List.of(edited.hotel().cover()));
        editHotel(partner,id,patch).andExpect(status().isNoContent());
        mvc.perform(get(root+"images/"+old).cookie(reviewer)).andExpect(status().isNotFound());
        mvc.perform(get(root+"images/"+room)).andExpect(status().isOk());
        assertEquals(180,count("select count(*) from nightly_inventory n join room_type t on n.type_id=t.id where hotel_id=?",id));
        patch.put("version",3);
        patch.put("images",List.of("upload:0"));
        doThrow(new java.io.IOException()).when(storage).put(anyString(),anyString(),any(),anyLong());
        editHotel(partner,id,patch,photo()).andExpect(status().isServiceUnavailable());
        assertEquals(edited.hotel().cover(),reviews.detail(owner,false,id).hotel().cover());
    }

    @Test void suspensionProtectsSalesAndKeepsOperationalData() throws Exception {
        UUID id=create();
        String prefix="hotels/"+id;
        var decision=Map.of("version",1,"reason","  Repairs  ");
        change(reviewer,prefix+"/suspend",decision).andExpect(status().isConflict());
        reviews.decide(admin,id,0,null);
        String image=root+"images/"+reviews.detail(owner,false,id).hotel().cover();
        change(partner,prefix+"/suspend",decision).andExpect(status().isForbidden());
        change(reviewer,prefix+"/suspend",Map.of("version",1,"reason","     ")).andExpect(status().isBadRequest());
        change(reviewer,prefix+"/suspend",decision).andExpect(status().isNoContent());
        change(reviewer,prefix+"/suspend",decision).andExpect(status().isConflict());
        assertEquals(0,count("select count(*) from sellable_hotel where id=?",id));
        mvc.perform(get(image)).andExpect(status().isNotFound());
        mvc.perform(get(image).cookie(partner)).andExpect(status().isOk());
        mvc.perform(get(image).cookie(reviewer)).andExpect(status().isOk());
        var detail=reviews.detail(owner,false,id);
        assertEquals("Repairs",detail.hotel().reason());
        editHotel(partner,id,new HotelControls.HotelPatch(2L,"Repainting",List.of(shared),detail.listing().images()))
            .andExpect(status().isNoContent());
        assertEquals("Repairs",reviews.detail(owner,false,id).hotel().reason());
        assertThrows(AuthFailure.class,()->cities.edit(admin,city,new CityService.CityPatch(0L,"Rename",null,null)));
        cities.deactivate(admin,city,new CityService.CityVersion(0L));
        var restore=Map.of("version",3,"remarks","  Open  ");
        change(partner,prefix+"/reactivate",restore).andExpect(status().isForbidden());
        change(reviewer,prefix+"/reactivate",restore).andExpect(status().isConflict());
        cities.edit(admin,city,new CityService.CityPatch(1L,null,null,true));
        change(reviewer,prefix+"/reactivate",restore).andExpect(status().isNoContent());
        change(reviewer,prefix+"/reactivate",restore).andExpect(status().isConflict());
        assertEquals("Open",reviews.detail(owner,false,id).history().getFirst().reason());
        assertEquals(1,count("select count(*) from sellable_hotel where id=?",id));
        assertEquals(4,count("select count(*) from notification_delivery d join notification_event e on e.id=d.event_id where target_id=? and event_type in ('HOTEL_SUSPENDED','HOTEL_REACTIVATED')",id));
        assertMessages(id,"HOTEL_SUSPENDED",owner);
        assertMessages(id,"HOTEL_REACTIVATED",owner);
        mvc.perform(get(image)).andExpect(status().isOk());
    }

    @Test void accountDeactivationSuspendsOnlyApprovedProperties() throws Exception {
        UUID first=create(),second=create(),pending=create(),rejected=create(),paused=create();
        for (var id:List.of(first,second,paused)) reviews.decide(admin,id,0,null);
        controls.suspend(admin,paused,new HotelControls.Suspension(1L,"Repairs"));
        reviews.decide(admin,rejected,0,"Clarify address");
        String prefix="users/"+owner;
        change(partner,prefix+"/deactivate",Map.of("currentPassword","wrong")).andExpect(status().isBadRequest());
        assertEquals(2,count("select count(*) from sellable_hotel where owner_id=?",owner));
        change(partner,prefix+"/deactivate",Map.of("currentPassword",password)).andExpect(status().isNoContent());
        for (var id:List.of(first,second,paused)) assertEquals("SUSPENDED",reviews.detail(admin,true,id).hotel().status());
        assertEquals("Repairs",reviews.detail(admin,true,paused).hotel().reason());
        assertEquals("PENDING_APPROVAL",reviews.detail(admin,true,pending).hotel().status());
        assertEquals("REJECTED",reviews.detail(admin,true,rejected).hotel().status());
        assertEquals(2,count("select count(*) from hotel_history where actor_id=? and actor_type='PARTNER' and action='HOTEL_SUSPENDED'",owner));
        assertThrows(AuthFailure.class,()->reviews.decide(admin,pending,0,null));
        assertThrows(AuthFailure.class,()->controls.reactivate(admin,first,new HotelControls.Reactivation(2L,null)));
        change(reviewer,prefix+"/reactivate",null).andExpect(status().isNoContent());
        assertEquals(0,count("select count(*) from sellable_hotel where owner_id=?",owner));
        controls.reactivate(admin,first,new HotelControls.Reactivation(2L,null));
        change(reviewer,prefix+"/deactivate",Map.of("reason","Partner request")).andExpect(status().isNoContent());
        assertEquals(0,count("select count(*) from sellable_hotel where owner_id=?",owner));
        assertEquals(1,count("select count(*) from hotel_history where hotel_id=? and actor_type='ADMIN' and action='HOTEL_SUSPENDED'",first));
    }

    @Test void editAndSuspensionSerializeOnOneRevision() throws Exception {
        UUID id=create();
        reviews.decide(admin,id,0,null);
        var row=reviews.detail(owner,false,id).listing();
        race(()->controls.edit(owner,id,new HotelControls.HotelPatch(1L,"Edited",List.of(),row.images()),List.of()),
            ()->controls.suspend(admin,id,new HotelControls.Suspension(1L,"Repairs")));
        assertEquals(3,reviews.detail(admin,true,id).history().size());
    }

    @Autowired InventoryManagement inventory;

    UUID approved() {
        UUID hotel=create();
        reviews.decide(admin,hotel,0,null);
        return hotel;
    }

    LocalDate arrival=LocalDate.now(ZoneId.of("Asia/Kolkata")).plusWeeks(1)
        .with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder search(String... rooms) {
        return get(root+"hotels").param("cityId",city.toString()).param("checkIn",arrival.toString())
            .param("checkOut",arrival.plusDays(2).toString()).param("room",rooms);
    }

    @Test void publishedDetailsAndChoiceContinuity() throws Exception {
        var h=submissions.submit(owner,null,input(List.of("upload:0"),
            List.of(type("Standard","101",2),type("Deluxe","102",4)),null),List.of(photo())).hotelId();
        var path=root+"hotels/"+h;
        for (var suffix:List.of("","/reviews"))
            mvc.perform(get(path+suffix)).andExpect(status().isNotFound());
        reviews.decide(admin,h,0,null);
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.profile.address").value("Bay Road"))
            .andExpect(jsonPath("$.profile.email").doesNotExist()).andExpect(jsonPath("$.profile.ownerId").doesNotExist())
            .andExpect(jsonPath("$.types.length()").value(2)).andExpect(jsonPath("$.gallery[0].id").exists())
            .andExpect(jsonPath("$.gallery[0].objectKey").doesNotExist()).andExpect(jsonPath("$.checkInTime").value("12:00"))
            .andExpect(jsonPath("$.cancellation").exists());
        mvc.perform(get(path+"/reviews")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(path+"/reviews?page=-1")).andExpect(status().isBadRequest());
        var standard=db.sql("select id from room_type where hotel_id=? and name='Standard'").param(h).query(UUID.class).single();
        var url=path+"/availability?checkIn="+arrival+"&checkOut="+arrival.plusDays(2)+"&room=2,0&room=0,1";
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$[0].selected").doesNotExist())
            .andExpect(jsonPath("$[0].options.length()").value(2)).andExpect(jsonPath("$[0].options[0].nights.length()").value(2));
        mvc.perform(get(url).param("selected","1:"+standard)).andExpect(jsonPath("$[0].selected").value(standard.toString()))
            .andExpect(jsonPath("$[1].options.length()").value(1)).andExpect(jsonPath("$[1].options[0].name").value("Deluxe"));
        mvc.perform(get(url).param("selected","3:"+standard)).andExpect(status().isBadRequest());
        mvc.perform(get(url).param("selected","1:"+standard,"1:"+standard)).andExpect(status().isBadRequest());
        mvc.perform(get(url.replace("2,0","3,0")).param("selected","1:"+standard))
            .andExpect(jsonPath("$[0].selected").doesNotExist()).andExpect(jsonPath("$[0].options[0].name").value("Deluxe"));
        db.sql("update nightly_inventory set held=1 where type_id=? and stay_date=?").params(standard,arrival).update();
        mvc.perform(get(url).param("selected","1:"+standard)).andExpect(jsonPath("$[0].options").isEmpty());
        db.sql("update hotel set status='SUSPENDED' where id=?").param(h).update();
        mvc.perform(get(url)).andExpect(status().isNotFound());
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @Autowired com.stayinn.coupon.CouponService coupons;

    @Test void couponPreviewWithoutReservations() throws Exception {
        var h=approved();
        var type=db.sql("select id from room_type where hotel_id=?").param(h).query(UUID.class).single();
        db.sql("update room_type set base_price=4000 where id=?").param(type).update();
        var guest=UUID.randomUUID();
        var cookie=login(guest,"GUEST","ACTIVE");
        var code=h.toString().substring(0,12);
        var terms=new com.stayinn.coupon.CouponTerms(com.stayinn.coupon.CouponTerms.Kind.PERCENT,
            "20","500","4000",1,null,null,2,1);
        var coupon=coupons.create(admin,code,terms,true);
        var room=Map.of("roomTypeId",type,"adults",2,"children",0);
        var body=new HashMap<String,Object>();
        body.put("stay",Map.of("checkIn",arrival,"checkOut",arrival.plusDays(1),"rooms",List.of(room)));
        body.put("hotelId",h);
        body.put("code",code);
        var path=root+"coupon-previews";
        mvc.perform(post(path).cookie(cookie)).andExpect(status().isForbidden());
        mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
        for (var other:List.of(reviewer,partner))
            mvc.perform(post(path).with(csrf()).cookie(other)).andExpect(status().isForbidden());
        for (int i=0;i<2;i++)
            mvc.perform(post(path).with(csrf()).cookie(cookie).contentType("application/json").content(json.writeValueAsBytes(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.discount").value("500.00"))
                .andExpect(jsonPath("$.quote.rooms[0].nights[0].discount").value("500.00"))
                .andExpect(jsonPath("$.quote.totalPrice").value("3920.00"))
                .andExpect(jsonPath("$.original.totalPrice").value("4480.00"));
        assertEquals(0,count("select count(*) from coupon_use where coupon_id=?",coupon.id()));
        assertEquals(0,count("select sum(held+sold) from nightly_inventory where type_id=?",type));
        assertEquals(0,count("select count(*) from room_commitment where type_id=?",type));
        var reserved=UUID.randomUUID();
        db.sql("insert into booking values (?,?,?,?,?)").params(reserved,guest,reserved.toString(),reserved,"{}").update();
        db.sql("insert into coupon_use values (?,?,?,'RESERVED',now()+interval '1 minute')")
            .params(reserved,coupon.id(),guest).update();
        mvc.perform(post(path).with(csrf()).cookie(cookie).contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COUPON_UNAVAILABLE"));
        db.sql("update coupon_use set expires_at=now() where coupon_id=?").param(coupon.id()).update();
        mvc.perform(post(path).with(csrf()).cookie(cookie).contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isOk());
        coupons.activate(admin,coupon.id(),1,false);
        mvc.perform(post(path).with(csrf()).cookie(cookie).contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COUPON_UNAVAILABLE"));
        body.put("code",code+",ABC");
        mvc.perform(post(path).with(csrf()).cookie(cookie).contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isBadRequest());
        body.put("code","FREE"+code);
        coupons.create(admin,"FREE"+code,new com.stayinn.coupon.CouponTerms(com.stayinn.coupon.CouponTerms.Kind.FLAT,
            "50000",null,null,null,null,null,null,null),true);
        body.put("stay",Map.of("checkIn",arrival,"checkOut",arrival.plusDays(4),"rooms",List.of(room)));
        mvc.perform(post(path).with(csrf()).cookie(cookie).contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.quote.totalPrice").value("0.00"))
            .andExpect(jsonPath("$.quote.gst").value("0.00"));
    }

    @Autowired com.stayinn.booking.BookingService bookings;
    @Autowired com.stayinn.booking.Trips trips;
    UUID buyer=UUID.randomUUID();
    Cookie customer;
    UUID property,unit;

    void setupBooking() throws Exception {
        customer=login(buyer,"GUEST","ACTIVE");
        property=approved();
        unit=db.sql("select id from room_type where hotel_id=?").param(property).query(UUID.class).single();
        db.sql("update room_type set base_price=5000 where id=?").param(unit).update();
    }

    Map<String,Object> selection(LocalDate start,int nights,UUID type,int adults,int children) {
        return Map.of("checkIn",start,"checkOut",start.plusDays(nights),
            "rooms",List.of(Map.of("roomTypeId",type,"adults",adults,"children",children)));
    }

    Map<String,Object> checkout(LocalDate start,int nights,String code) throws Exception {
        return checkout(customer,property,unit,start,nights,code);
    }

    Map<String,Object> checkout(Cookie customer,UUID property,UUID unit,LocalDate start,int nights,String code) throws Exception {
        var stay=selection(start,nights,unit,2,0);
        var quote=code==null?change(customer,"hotels/"+property+"/quotes",stay)
            :change(customer,"coupon-previews",Map.of("hotelId",property,"code",code,"stay",stay));
        var data=json.readTree(quote.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        if(code!=null) data=data.get("quote");
        var body=new HashMap<String,Object>();
        body.put("hotelId",property);
        body.put("stay",stay);
        body.put("primaryName","Guest One");
        body.put("mobile","0123456789");
        body.put("consent",true);
        body.put("quoteId",data.get("quoteId").asString());
        body.put("method",data.get("totalPrice").asString().equals("0.00")?"ZERO_DUE":"PAY_AT_HOTEL");
        if(code!=null) body.put("coupon",code);
        return body;
    }

    ResultActions reserve(Cookie user,UUID key,Object body) throws Exception {
        return mvc.perform(post(root+"bookings").cookie(user).header("Idempotency-Key",key).with(csrf())
            .contentType("application/json").content(json.writeValueAsBytes(body)));
    }

    UUID booked(Map<String,Object> body) throws Exception {
        var response=reserve(customer,UUID.randomUUID(),body).andExpect(status().isCreated())
            .andExpect(jsonPath("$.state").value("CONFIRMED")).andReturn().getResponse();
        return UUID.fromString(json.readTree(response.getContentAsString()).get("bookingId").asString());
    }

    @MockitoBean com.stayinn.booking.RazorpayGateway gateway;
    @Autowired com.stayinn.booking.Payments payments;
    @Autowired com.stayinn.booking.PaymentHolds holds;
    @Autowired com.stayinn.booking.Refunds refunds;

    @Autowired com.stayinn.booking.MovePreviews movePreviews;
    @Autowired com.stayinn.booking.DateMoves moves;

    UUID paidStay(int nights) throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,nights,null));
        receive(attempt(id,"captured"));
        return id;
    }

    void reprice(int price) {
        db.sql("update room_type set base_price=? where id=?").params(price,unit).update();
    }

    UUID holdMove(UUID id) {
        reprice(6000);
        var preview=movePreviews.preview(buyer,id,arrival.plusDays(1));
        assertTrue(new java.math.BigDecimal(preview.plan().topUp()).signum()>0);
        moves.confirm(buyer,id,preview.previewId());
        assertEquals(preview.previewId(),trips.detail(buyer,id).pendingMove().moveId());
        return preview.previewId();
    }

    @Test void moveDeskPreviewConsentAndSuspension() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,2,null));
        controls.suspend(admin,property,new HotelControls.Suspension(1L,"Repairs"));
        var path="bookings/"+id+"/date-change-previews";
        var next=arrival.plusWeeks(1);
        change(customer,path,Map.of("arrival",next,"departure",next.plusDays(5))).andExpect(status().isBadRequest());
        var other=login(UUID.randomUUID(),"GUEST","ACTIVE");
        change(other,path,Map.of("arrival",next)).andExpect(status().isNotFound());
        var token=change(customer,path,Map.of("arrival",next)).andExpect(status().isOk())
            .andExpect(jsonPath("$.plan.replacement.checkOut").value(next.plusDays(2).toString()))
            .andReturn().getResponse();
        var accept="bookings/"+id+"/change-dates";
        var request=Map.of("previewId",json.readTree(token.getContentAsString()).get("previewId").asString(),"consent",true);
        reprice(6000);
        change(customer,accept,request).andExpect(status().isConflict());
        var p=movePreviews.preview(buyer,id,next);
        change(customer,accept,Map.of("previewId",p.previewId(),"consent",false)).andExpect(status().isBadRequest());
        change(customer,accept,Map.of("previewId",p.previewId(),"consent",true)).andExpect(status().isOk())
            .andExpect(jsonPath("$.datesChanged").value(true)).andExpect(jsonPath("$.amountDue").value(p.plan().deskBalance()));
        moves.confirm(buyer,id,p.previewId());
        assertThrows(AuthFailure.class,()->movePreviews.preview(buyer,id,arrival));
        assertMessages(id,"BOOKING_CHANGED",buyer,owner);
        assertEquals(0,payments.history(id).size());
    }

    @Test void movePaidOverlapAndCapture() throws Exception {
        var id=paidStay(3);
        var move=holdMove(id);
        var pending=trips.detail(buyer,id);
        assertEquals(arrival,pending.checkIn());
        assertEquals(1,count("select sum(held) from nightly_inventory where type_id=?",unit));
        assertEquals(3,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        var order=attempt(id,move,"captured");
        assertEquals(new java.math.BigDecimal(pending.pendingMove().plan().topUp()).movePointRight(2).longValueExact(),order.amountPaise());
        receive(order);
        receive(order);
        var trip=trips.detail(buyer,id);
        assertEquals(arrival.plusDays(1),trip.checkIn());
        assertEquals(trip.totalPrice(),trip.collected());
        assertNull(trip.pendingMove());
        assertEquals(0,count("select sum(held) from nightly_inventory where type_id=?",unit));
        assertEquals(3,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        assertEquals(1,count("select count(*) from booking_history where booking_id=? and trigger_name='DATES_CHANGED'",id));
        assertEquals(2,cancellation.preview(buyer,id).portions().size());
    }

    @Test void moveCheaperThenCancel() throws Exception {
        var id=paidStay(2);
        reprice(4000);
        var preview=movePreviews.preview(buyer,id,arrival.plusWeeks(1));
        moves.confirm(buyer,id,preview.previewId());
        var trip=trips.detail(buyer,id);
        assertEquals("2240.00",trip.refundCommitted());
        assertEquals("8960.00",trip.totalPrice());
        assertEquals("8960.00",cancellation.preview(buyer,id).refund());
        var refund=payments.history(id).getFirst().refunds().getFirst();
        db.sql("update payment_refund set status='FAILED' where id=?").param(refund.refundId()).update();
        assertFalse(trips.detail(buyer,id).canChange());
        cancellation.cancel(buyer,id,cancellation.preview(buyer,id).previewId());
        assertEquals(2,payments.history(id).getFirst().refunds().size());
    }

    @Test void moveExpiryAndLateCapture() throws Exception {
        var id=paidStay(3);
        var move=holdMove(id);
        var order=attempt(id,move,"captured");
        time=Clock.fixed(order.expiresAt(),ZoneOffset.UTC);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var one=pool.submit(moves::sweep);
            var two=pool.submit(moves::sweep);
            one.get(30,TimeUnit.SECONDS);
            two.get(30,TimeUnit.SECONDS);
        }
        receive(order);
        receive(order);
        var trip=trips.detail(buyer,id);
        assertTrue(trip.canChange());
        assertEquals(arrival,trip.checkIn());
        assertEquals(0,count("select sum(held) from nightly_inventory where type_id=?",unit));
        assertEquals(1,count("select count(*) from payment_refund join payment_receipt using(payment_id) where booking_id=?",id));
    }

    @Test void moveSavedCouponThresholdAndUsage() throws Exception {
        setupBooking();
        var code=property.toString().substring(0,12);
        var terms=new com.stayinn.coupon.CouponTerms(com.stayinn.coupon.CouponTerms.Kind.PERCENT,
            "10","2000","9000",1,null,null,1,1);
        coupons.create(admin,code,terms,true);
        var id=booked(checkout(arrival,2,code));
        reprice(6000);
        var higher=movePreviews.preview(buyer,id,arrival.plusWeeks(1)).plan();
        assertEquals("1200.00",higher.newDiscount());
        assertEquals("12096.00",higher.deskBalance());
        reprice(4000);
        var lower=movePreviews.preview(buyer,id,arrival.plusWeeks(1));
        assertEquals("0.00",lower.plan().newDiscount());
        assertEquals("8960.00",lower.plan().deskBalance());
        moves.confirm(buyer,id,lower.previewId());
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='CONSUMED'",id));
    }

    @Test void moveEqualCutoffAndPreviewTimeout() throws Exception {
        var id=paidStay(2);
        var next=arrival.plusWeeks(1);
        assertThrows(AuthFailure.class,()->movePreviews.preview(buyer,id,arrival));
        var token=movePreviews.preview(buyer,id,next);
        time=Clock.fixed(token.expiresAt(),ZoneOffset.UTC);
        assertThrows(AuthFailure.class,()->moves.confirm(buyer,id,token.previewId()));
        var before=time;
        time=Clock.fixed(arrival.atTime(12,0).atZone(ZoneId.of("Asia/Kolkata")).toInstant(),ZoneOffset.UTC);
        assertFalse(trips.detail(buyer,id).canChange());
        assertThrows(AuthFailure.class,()->movePreviews.preview(buyer,id,next));
        time=before;
        moves.confirm(buyer,id,movePreviews.preview(buyer,id,next).previewId());
        assertEquals(next,trips.detail(buyer,id).checkIn());
        assertEquals(1,payments.history(id).size());
        assertTrue(payments.history(id).getFirst().refunds().isEmpty());
    }

    @Test void moveFailureAbandonAndCancel() throws Exception {
        var id=paidStay(3);
        var first=holdMove(id);
        receive(attempt(id,first,"failed"));
        assertTrue(trips.detail(buyer,id).canChange());
        var second=holdMove(id);
        var late=attempt(id,second,"captured");
        moves.abandon(buyer,id,second);
        var third=holdMove(id);
        receive(late);
        moves.abandon(buyer,id,second);
        assertEquals(third,trips.detail(buyer,id).pendingMove().moveId());
        var order=attempt(id,third,"captured");
        cancellation.cancel(buyer,id,cancellation.preview(buyer,id).previewId());
        receive(order);
        var trip=trips.detail(buyer,id);
        assertEquals("CANCELLED",trip.state());
        assertNull(trip.pendingMove());
        assertEquals(0,count("select sum(sold+held) from nightly_inventory where type_id=?",unit));
        assertEquals(3,count("select count(*) from payment_refund join payment_receipt using(payment_id) where booking_id=?",id));
    }

    @Test void twoPendingMovesMustFitTogether() throws Exception {
        var first=paidStay(2);
        var room=db.sql("select id from physical_room where type_id=?").param(unit).query(UUID.class).single();
        inventory.room(owner,property,null,new RoomEdit(1L,unit,"202",null,true));
        var originalBuyer=buyer;
        buyer=UUID.randomUUID();
        customer=login(buyer,"GUEST","ACTIVE");
        var second=pending(checkout(arrival.plusDays(3),2,null));
        receive(attempt(second,"captured"));
        reprice(6000);
        var secondMove=movePreviews.preview(buyer,second,arrival.plusDays(2)).previewId();
        moves.confirm(buyer,second,secondMove);
        var secondBuyer=buyer;
        buyer=originalBuyer;
        var firstMove=holdMove(first);
        maintenance.block(owner,room,block(2,arrival.plusDays(1),1));
        // Both replacements would require room 202 on their shared night.
        assertThrows(com.stayinn.inventory.MaintenanceConflict.class,
            ()->maintenance.block(owner,room,block(2,arrival.plusDays(3),1)));
        receive(attempt(first,firstMove,"captured"));
        buyer=secondBuyer;
        receive(attempt(second,secondMove,"captured"));
        assertEquals(arrival.plusDays(1),trips.detail(originalBuyer,first).checkIn());
        assertEquals(arrival.plusDays(2),trips.detail(secondBuyer,second).checkIn());
    }

    void checkExpiryVisibility(LocalDate date,Instant expiry) throws Exception {
        time=Clock.fixed(expiry.minusSeconds(1),ZoneOffset.UTC);
        change(customer,"hotels/"+property+"/quotes",selection(date,1,unit,2,0))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ROOMS_UNAVAILABLE"));
        time=Clock.fixed(expiry,ZoneOffset.UTC);
        checkout(date,1,null);
        assertEquals(1,db.sql("select held from nightly_inventory where type_id=? and stay_date=?")
            .params(unit,date).query(Integer.class).single());
    }

    @Test void quoteIgnoresExpiredPaymentBeforeSweep() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,1,null));
        checkExpiryVisibility(arrival,trips.detail(buyer,id).expiresAt());
        holds.expireDue(buyer);
        assertEquals(0,count("select sum(held) from nightly_inventory where type_id=?",unit));
    }

    @Test void quoteIgnoresExpiredMoveBeforeSweep() throws Exception {
        var id=paidStay(2);
        holdMove(id);
        checkExpiryVisibility(arrival.plusDays(2),trips.detail(buyer,id).pendingMove().expiresAt());
        moves.sweep();
        assertEquals(arrival,trips.detail(buyer,id).checkIn());
        assertEquals(0,count("select sum(held) from nightly_inventory where type_id=?",unit));
    }

    @Test void moveProtectsContinuousStayDuringMaintenance() throws Exception {
        var id=paidStay(3);
        var a=db.sql("select id from physical_room where type_id=?").param(unit).query(UUID.class).single();
        var b=UUID.randomUUID();
        db.sql("insert into physical_room(id,hotel_id,type_id,number) values (?,?,?,'002')")
            .params(b,property,unit).update();
        var move=holdMove(id);
        maintenance.block(owner,a,block(1,arrival.plusDays(1),1));
        // The original stay fits in B and the extra night fits in A, but the proposed stay needs B throughout.
        assertThrows(com.stayinn.inventory.MaintenanceConflict.class,
            ()->maintenance.block(owner,b,block(1,arrival.plusDays(3),1)));
        receive(attempt(id,move,"captured"));
        assertEquals(arrival.plusDays(1),trips.detail(buyer,id).checkIn());
    }

    @Test void moveConcurrentProposals() throws Exception {
        var id=paidStay(2);
        var a=movePreviews.preview(buyer,id,arrival.plusWeeks(1));
        var b=movePreviews.preview(buyer,id,arrival.plusWeeks(2));
        race(()->moves.confirm(buyer,id,a.previewId()),()->moves.confirm(buyer,id,b.previewId()));
        assertEquals(1,count("select count(*) from stay_move where booking_id=? and status='APPLIED'",id));
    }

    @Test void moveOverlappingGuestAndUnavailableReplacement() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,2,null));
        var other=booked(checkout(arrival.plusDays(4),2,null));
        assertThrows(AuthFailure.class,()->movePreviews.preview(buyer,id,arrival.plusDays(3)));
        cancellation.cancel(buyer,other,cancellation.preview(buyer,other).previewId());
        var next=arrival.plusDays(4);
        var preview=movePreviews.preview(buyer,id,next);
        db.sql("update nightly_inventory set blocked=total where type_id=? and stay_date=?")
            .params(unit,next).update();
        assertThrows(AuthFailure.class,()->moves.confirm(buyer,id,preview.previewId()));
        assertTrue(trips.detail(buyer,id).canChange());
    }

    UUID pending(Map<String,Object> body) throws Exception {
        body.put("method","ONLINE");
        var response=reserve(customer,UUID.randomUUID(),body).andExpect(status().isCreated())
            .andExpect(jsonPath("$.state").value("PENDING_PAYMENT")).andReturn().getResponse();
        return UUID.fromString(json.readTree(response.getContentAsString()).get("bookingId").asString());
    }

    com.stayinn.booking.Payments.CheckoutOrder attempt(UUID id,String status) {
        return attempt(id,null,status);
    }

    com.stayinn.booking.Payments.CheckoutOrder attempt(UUID id,UUID move,String status) {
        var suffix=UUID.randomUUID().toString().replace("-","");
        var order="order_"+suffix;
        when(gateway.order(any(),any())).thenReturn(order);
        var result=payments.start(buyer,id,move);
        when(gateway.payments(order)).thenReturn(json.valueToTree(List.of(Map.of("id","pay_"+suffix,
            "order_id",order,"amount",result.amountPaise(),"currency","INR","status",status))));
        return result;
    }

    void receive(com.stayinn.booking.Payments.CheckoutOrder order) {
        payments.verify(buyer,order.attemptId(),new com.stayinn.booking.Payments.Evidence(order.orderId(),
            order.orderId().replace("order_","pay_"),"0".repeat(64)));
    }

    @Test void onlineRetryAndPrepaidCancellation() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,4,offer(1,1,"100")));
        commissions.change(admin,property,0,"0");
        var trip=trips.detail(buyer,id);
        assertEquals(trip.createdAt().plusSeconds(600),trip.expiresAt());
        assertEquals(4,count("select sum(held) from nightly_inventory where type_id=?",unit));
        assertThrows(AuthFailure.class,()->payments.start(UUID.randomUUID(),id));
        time=Clock.fixed(trip.expiresAt().minusSeconds(60),ZoneOffset.UTC);
        receive(attempt(id,"failed"));
        assertEquals(trip.expiresAt(),trips.detail(buyer,id).expiresAt());
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='RESERVED'",id));
        time=Clock.fixed(trip.expiresAt().minusSeconds(1),ZoneOffset.UTC);
        var paid=attempt(id,"captured");
        receive(paid);
        receive(paid);
        assertEquals("CONFIRMED",trips.detail(buyer,id).state());
        assertSettlement(id,"15.00/19900.00/2985.00/16915.00");
        assertMessages(id,"PAYMENT_FAILED",buyer);
        assertMessages(id,"PAYMENT_SUCCESS",buyer);
        assertMessages(id,"BOOKING_CONFIRMED",buyer,owner);
        assertEquals(4,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        assertEquals(0,count("select sum(held) from nightly_inventory where type_id=?",unit));
        var preview=cancellation.preview(buyer,id);
        assertEquals(trip.totalPrice(),preview.refund());
        cancellation.cancel(buyer,id,preview.previewId());
        cancellation.cancel(buyer,id,preview.previewId());
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='CONSUMED'",id));
        assertEquals(1,payments.history(id).stream().filter(p->preview.refund().equals(p.refundAmount())).count());
        assertMessages(id,"BOOKING_CANCELLED",buyer,owner);
        assertMessages(id,"REFUND_INITIATED",buyer);
        assertSettlement(id,"15.00/0.00/0.00/0.00");
        var today=time.instant().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate();
        report("cities",today,today.plusDays(1)).andExpect(jsonPath("$[0].amounts.refunds").value(trip.totalPrice()))
            .andExpect(jsonPath("$[0].amounts.revenue").value("0.00"))
            .andExpect(jsonPath("$[0].amounts.commission").value("0.00"));
        assertEquals(0,count("select sum(sold) from nightly_inventory where type_id=?",unit));
    }

    @Test void onlineCancelBeforeCapture() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,1,offer(1,1,"100")));
        var order=attempt(id,"captured");
        var preview=cancellation.preview(buyer,id);
        assertEquals("0.00",preview.retained());
        cancellation.cancel(buyer,id,preview.previewId());
        receive(order);
        receive(order);
        assertEquals("CANCELLED",trips.detail(buyer,id).state());
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='RELEASED'",id));
        assertEquals("REQUESTED",payments.history(id).getFirst().refundStatus());
        assertEquals(0,count("select sum(held+sold) from nightly_inventory where type_id=?",unit));
    }

    @Test void onlineRefundRejectionAndRetry() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,2,null));
        var order=attempt(id,"captured");
        receive(order);
        cancellation.cancel(buyer,id,cancellation.preview(buyer,id).previewId());
        var item=payments.history(id).getFirst();
        var amount=new java.math.BigDecimal(item.refundAmount());
        var result=json.valueToTree(Map.of("id","rfnd_"+item.paymentId().substring(4),"payment_id",item.paymentId(),
            "receipt",item.refundId().toString(),"currency","INR","amount",order.amountPaise(),"status","processed"));
        when(gateway.refund(item.paymentId(),item.refundId(),amount))
            .thenThrow(new com.stayinn.booking.RazorpayGateway.RefundRejected()).thenReturn(result);
        when(gateway.refunds(item.paymentId())).thenReturn(json.createArrayNode());
        refunds.dispatch();
        assertEquals("FAILED",payments.history(id).getFirst().refundStatus());
        assertEquals("CANCELLED",trips.detail(buyer,id).state());
        assertEquals(0,count("select sum(held+sold) from nightly_inventory where type_id=?",unit));
        refunds.dispatch();
        verify(gateway,times(1)).refund(item.paymentId(),item.refundId(),amount);
        time=Clock.offset(time,Duration.ofMinutes(6));
        refunds.submitNew();
        verify(gateway,never()).refunds(item.paymentId());
        refunds.dispatch();
        refunds.dispatch();
        verify(gateway,times(1)).refunds(item.paymentId());
        verify(gateway,times(2)).refund(item.paymentId(),item.refundId(),amount);
        assertEquals("PROCESSED",payments.history(id).getFirst().refundStatus());
        assertEquals(1,count("select count(*) from payment_history where entity_id=? and status='PROCESSED'",item.refundId()));
        assertMessages(id,"REFUND_FAILED",buyer);
        assertMessages(id,"REFUND_COMPLETED",buyer);
    }

    @Test void paymentPollBatchIsBoundedAndFair() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,1,null));
        bookingTx.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            db.sql("update payment_attempt set next_poll_at=null").update();
            db.sql("""
                insert into payment_attempt(id,booking_id,order_id,amount,status,created_at,updated_at)
                select gen_random_uuid(),?,'order_batch'||i,100,'OPEN',now(),now() from generate_series(1,101) i
                """).param(id).update();
            when(gateway.payments(startsWith("order_batch"))).thenReturn(json.valueToTree(List.of()));
            payments.sweep();
            verify(gateway,times(100)).payments(startsWith("order_batch"));
            payments.sweep();
            verify(gateway,times(101)).payments(startsWith("order_batch"));
            assertEquals(101,count("select count(*) from payment_history h join payment_attempt a on a.id=h.entity_id where a.booking_id=?",id));
        });
    }

    @Test void paymentPollRequiresFreshFailureAndAcceptsLateEvidence() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,1,null));
        var order=attempt(id,"failed");
        receive(order);
        var payment=order.orderId().replace("order_","pay_");
        var failed=json.valueToTree(List.of(Map.of("id",payment,"order_id",order.orderId(),
            "amount",order.amountPaise(),"currency","INR","status","failed")));
        var captured=json.valueToTree(List.of(Map.of("id",payment,"order_id",order.orderId(),
            "amount",order.amountPaise(),"currency","INR","status","captured")));
        when(gateway.payments(order.orderId())).thenReturn(failed)
            .thenThrow(new IllegalStateException("offline")).thenReturn(json.valueToTree(List.of()))
            .thenReturn(failed).thenReturn(captured);
        time=Clock.offset(time,Duration.ofHours(23));
        payments.sweep();
        time=Clock.offset(time,Duration.ofHours(1));
        payments.sweep();
        for(int i=0;i<3;i++) {
            time=Clock.offset(time,Duration.ofMinutes(5));
            payments.sweep();
        }
        verify(gateway,times(5)).payments(order.orderId());
        assertEquals(1,count("select count(*) from payment_attempt where id=? and status='FAILED' and next_poll_at is null",order.attemptId()));
        receive(order);
        receive(order);
        assertEquals(1,count("select count(*) from payment_refund join payment_receipt using(payment_id) where booking_id=?",id));
        assertEquals("EXPIRED",trips.detail(buyer,id).state());
    }

    @Test void onlineExpiryRacesCaptureAndRecovery() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,1,offer(1,1,"535.71")));
        var order=attempt(id,"captured");
        var trip=trips.detail(buyer,id);
        assertEquals("5000.00",trip.totalPrice());
        time=Clock.fixed(trip.expiresAt(),ZoneOffset.UTC);
        var barrier=new CyclicBarrier(2);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var expiry=pool.submit(()->{barrier.await(10,TimeUnit.SECONDS);holds.expireDue(buyer);return true;});
            var capture=pool.submit(()->{barrier.await(10,TimeUnit.SECONDS);receive(order);return true;});
            assertTrue(expiry.get()&&capture.get());
        }
        holds.expireDue(buyer);
        receive(order);
        assertMessages(id,"BOOKING_EXPIRED",buyer);
        assertEquals("EXPIRED",trips.detail(buyer,id).state());
        assertEquals(1,count("select count(*) from booking_history where booking_id=? and actor_type='SYSTEM'",id));
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='RELEASED'",id));
        assertEquals(0,count("select sum(held+sold) from nightly_inventory where type_id=?",unit));
        var item=payments.history(id).getFirst();
        assertEquals(trip.totalPrice(),item.refundAmount());
        when(gateway.refund(eq(item.paymentId()),eq(item.refundId()),any())).thenReturn(json.valueToTree(Map.of(
            "id","rfnd_test","receipt",item.refundId().toString(),"payment_id",item.paymentId(),
            "amount",order.amountPaise(),"currency","INR","status","processed")));
        refunds.dispatch();
        refunds.dispatch();
        verify(gateway,times(1)).refund(eq(item.paymentId()),eq(item.refundId()),any());
        assertEquals("PROCESSED",payments.history(id).getFirst().refundStatus());
    }

    @Test void settlementWeekendRequiresFreshConsent() throws Exception {
        var zone=ZoneId.of("Asia/Kolkata");
        var friday=arrival.plusDays(4);
        var cutoff=friday.atTime(12,0).atZone(zone).toInstant().minusSeconds(86400);
        time=Clock.fixed(cutoff.minusSeconds(86400),zone);
        setupBooking();
        db.sql("update room_type set base_price=6000 where id=?").param(unit).update();
        for(long i=1;i<10;i++) inventory.room(owner,property,null,new RoomEdit(i,unit,"10"+i,null,true));
        int[] sold={9,8,4};
        for(int i=0;i<sold.length;i++)
            db.sql("update nightly_inventory set sold=? where type_id=? and stay_date=?")
                .params(sold[i],unit,friday.plusDays(i)).update();
        var code=UUID.randomUUID().toString().substring(0,12);
        coupons.create(admin,code,new com.stayinn.coupon.CouponTerms(
            com.stayinn.coupon.CouponTerms.Kind.PERCENT,"5","1500",null,null,null,null,1,1),true);
        var id=pending(checkout(friday,3,code));
        receive(attempt(id,"captured"));
        time=Clock.fixed(cutoff.minusSeconds(1),zone);
        var free=cancellation.preview(buyer,id);
        assertEquals("22688.28",free.refund());
        time=Clock.fixed(cutoff,zone);
        assertEquals("PREVIEW_STALE",assertThrows(AuthFailure.class,
            ()->cancellation.cancel(buyer,id,free.previewId())).getMessage());
        assertEquals("CONFIRMED",trips.detail(buyer,id).state());
        var late=cancellation.preview(buyer,id);
        assertEquals("9281.88",late.retained());
        assertEquals("13406.40",late.refund());
        cancellation.cancel(buyer,id,late.previewId());
        var trip=trips.detail(buyer,id);
        assertEquals(late.retained(),trip.retainedCharge());
        assertEquals(late.refund(),trip.refundCommitted());
        assertEquals("0.00",trip.refunded());
    }

    @Test void settlementPriorObligationsAndChangedSource() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,2,null));
        receive(attempt(id,"captured"));
        var old=payments.history(id).getFirst().paymentId();
        var original=cancellation.preview(buyer,id);
        // Represent a later top-up without exposing a date-change action in this story.
        var second=UUID.randomUUID();
        var newer="pay_"+second.toString().replace("-","");
        db.sql("""
            insert into payment_attempt(id,booking_id,amount,status,created_at,updated_at)
            values (?,?,2000,'CAPTURED',now(),now())
            """).params(second,id).update();
        db.sql("""
            insert into payment_receipt(payment_id,attempt_id,booking_id,amount,applied,received_at,stay_version)
            values (?,?,?,2000,true,now()+interval '1 day',3)
            """).params(newer,second,id).update();
        db.sql("""
            insert into payment_refund(id,payment_id,amount,reason,status,created_at,updated_at)
            values (?,?,2000,'CHANGE','PROCESSED',now(),now())
            """).params(UUID.randomUUID(),old).update();
        var revised=cancellation.preview(buyer,id);
        assertEquals(original.refund(),revised.refund());
        assertEquals("2000.00",revised.previouslyCommitted());
        assertEquals("13200.00",revised.collected());
        assertEquals(newer,revised.portions().getFirst().paymentId());
        assertEquals("2000.00",revised.portions().getFirst().amount());
        assertEquals("9200.00",revised.portions().getLast().amount());
        assertEquals("PREVIEW_STALE",assertThrows(AuthFailure.class,
            ()->cancellation.cancel(buyer,id,original.previewId())).getMessage());
        cancellation.cancel(buyer,id,revised.previewId());
        cancellation.cancel(buyer,id,revised.previewId());
        var history=payments.history(id);
        assertEquals(2,history.size());
        assertEquals(3,history.stream().mapToInt(p->p.refunds().size()).sum());
        assertEquals("13200.00",trips.detail(buyer,id).refundCommitted());
        assertEquals("2000.00",trips.detail(buyer,id).refunded());
        assertEquals(0,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        mvc.perform(get(root+"bookings/"+id+"/payments").cookie(customer))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test void settlementTwoRoomsWholeStayOnly() throws Exception {
        customer=login(buyer,"GUEST","ACTIVE");
        property=submissions.submit(owner,null,input(List.of("upload:0"),
            List.of(type("Standard","101",2),type("Deluxe","102",4)),null),List.of(photo())).hotelId();
        reviews.decide(admin,property,0,null);
        var types=db.sql("select id from room_type where hotel_id=? order by name desc")
            .param(property).query(UUID.class).list();
        unit=types.getFirst();
        db.sql("update room_type set base_price=case name when 'Standard' then 2000 else 3000 end where hotel_id=?")
            .param(property).update();
        db.sql("insert into price_override(type_id,stay_date,price) values (?,?,1500),(?,?,1535.71)")
            .params(unit,arrival.plusDays(1),types.getLast(),arrival.plusDays(1)).update();
        var stay=Map.of("checkIn",arrival,"checkOut",arrival.plusDays(2),"rooms",
            types.stream().map(type->Map.of("roomTypeId",type,"adults",1,"children",0)).toList());
        var quote=change(customer,"hotels/"+property+"/quotes",stay).andExpect(status().isOk())
            .andReturn().getResponse();
        var body=checkout(arrival,2,null);
        body.put("stay",stay);
        body.put("quoteId",json.readTree(quote.getContentAsString()).get("quoteId").asString());
        var id=pending(body);
        receive(attempt(id,"captured"));
        time=Clock.fixed(arrival.atTime(11,0).atZone(ZoneId.of("Asia/Kolkata")).toInstant(),ZoneOffset.UTC);
        var preview=cancellation.preview(buyer,id);
        assertEquals("9000.00",preview.collected());
        assertEquals("5600.00",preview.retained());
        assertEquals("3400.00",preview.refund());
        // Advancing to arrival day expired the original booking session.
        customer=signInAgain(buyer+"@example.test");
        change(customer,"bookings/"+id+"/cancel",Map.of("previewId",preview.previewId(),"consent",true,
            "roomTypeId",unit)).andExpect(status().isBadRequest());
        assertEquals("CONFIRMED",trips.detail(buyer,id).state());
        cancellation.cancel(buyer,id,preview.previewId());
        assertEquals(2,count("select count(*) from room_commitment where booking_id=? and released_at is not null",id));
        assertEquals("3400.00",payments.history(id).getFirst().refundAmount());
    }

    @Test void settlementDeskExactlyOneDayBeforeArrival() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,1,null));
        var cutoff=arrival.atTime(12,0).atZone(ZoneId.of("Asia/Kolkata")).toInstant().minusSeconds(86400);
        time=Clock.fixed(cutoff,ZoneOffset.UTC);
        var preview=cancellation.preview(buyer,id);
        assertEquals("0.00",preview.refund());
        assertEquals("5600.00",preview.amountDue());
        assertTrue(preview.portions().isEmpty());
        cancellation.cancel(buyer,id,preview.previewId());
        assertEquals("5600.00",trips.detail(buyer,id).amountDue());
        assertTrue(payments.history(id).isEmpty());
    }

    @Test void settlementConcurrentCancellationAndReplay() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,2,null));
        receive(attempt(id,"captured"));
        var token=cancellation.preview(buyer,id).previewId();
        var barrier=new CyclicBarrier(2);
        try(var pool=Executors.newFixedThreadPool(2)) {
            Callable<Boolean> accept=()->{
                barrier.await(10,TimeUnit.SECONDS);
                cancellation.cancel(buyer,id,token);
                return true;
            };
            var a=pool.submit(accept);
            var b=pool.submit(accept);
            assertTrue(a.get()&&b.get());
        }
        assertEquals(1,count("select count(*) from booking_history where booking_id=? and next_state='CANCELLED'",id));
        assertEquals(0,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        var entry=payments.history(id).getFirst();
        assertEquals(1,entry.refunds().size());
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->db.sql("""
            insert into payment_refund(id,payment_id,amount,reason,status,created_at,updated_at)
            values (?,?,0.01,'EXTRA','REQUESTED',now(),now())
            """).params(UUID.randomUUID(),entry.paymentId()).update());
        assertEquals("11200.00",trips.detail(buyer,id).refundCommitted());
    }

    @Test void settlementRetryWithEarlierRefund() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,2,null));
        receive(attempt(id,"captured"));
        var payment=payments.history(id).getFirst().paymentId();
        var prior=UUID.randomUUID();
        var provider="rfnd_"+UUID.randomUUID().toString().replace("-","");
        db.sql("""
            insert into payment_refund(id,payment_id,provider_id,amount,reason,status,created_at,updated_at)
            values (?,?,?,100,'CHANGE','PENDING',now()-interval '1 day',now())
            """).params(prior,payment,provider).update();
        var preview=cancellation.preview(buyer,id);
        assertEquals("11100.00",preview.refund());
        cancellation.cancel(buyer,id,preview.previewId());
        var item=payments.history(id).getFirst();
        var amount=new java.math.BigDecimal("11100.00");
        var result=json.valueToTree(Map.of("id","rfnd_"+payment.substring(4),"payment_id",payment,
            "receipt",item.refundId().toString(),"currency","INR","amount",1110000,"status","processed"));
        when(gateway.refund(payment,item.refundId(),amount))
            .thenThrow(new com.stayinn.booking.RazorpayGateway.RefundRejected()).thenReturn(result);
        var old=json.valueToTree(List.of(Map.of("id",provider,"payment_id",payment,"receipt",prior.toString(),
            "currency","INR","amount",10000,"status","processed")));
        when(gateway.refunds(payment)).thenReturn(old);
        refunds.dispatch();
        assertEquals("FAILED",payments.history(id).getFirst().refundStatus());
        time=Clock.offset(time,Duration.ofMinutes(6));
        refunds.dispatch();
        refunds.dispatch();
        assertEquals("11200.00",trips.detail(buyer,id).refunded());
        assertEquals(2,payments.history(id).getFirst().refunds().size());
        verify(gateway,times(2)).refund(payment,item.refundId(),amount);
    }

    @Test void onlineNoShowAndBrowserRecovery() throws Exception {
        var zone=ZoneId.of("Asia/Kolkata");
        var friday=arrival.plusDays(4);
        time=Clock.fixed(friday.minusDays(2).atTime(12,0).atZone(zone).toInstant(),zone);
        setupBooking();
        db.sql("update room_type set base_price=6000 where id=?").param(unit).update();
        for(long i=1;i<10;i++) inventory.room(owner,property,null,new RoomEdit(i,unit,"10"+i,null,true));
        int[] sold={9,8,4};
        for(int i=0;i<sold.length;i++)
            db.sql("update nightly_inventory set sold=? where type_id=? and stay_date=?")
                .params(sold[i],unit,friday.plusDays(i)).update();
        var code=UUID.randomUUID().toString().substring(0,12);
        coupons.create(admin,code,new com.stayinn.coupon.CouponTerms(
            com.stayinn.coupon.CouponTerms.Kind.PERCENT,"5","1500",null,null,null,null,1,1),true);
        var id=pending(checkout(friday,3,code));
        attempt(id,"captured");
        payments.sweep();
        assertEquals("CONFIRMED",trips.detail(buyer,id).state());
        time=Clock.fixed(friday.atTime(23,59).atZone(zone).toInstant(),zone);
        cancellation.noShow(buyer,id);
        time=Clock.offset(time,Duration.ofMinutes(2));
        cancellation.noShow(buyer,id);
        assertEquals("NO_SHOW",trips.detail(buyer,id).state());
        assertEquals("0.00",trips.detail(buyer,id).amountDue());
        assertEquals("13406.40",payments.history(id).getFirst().refundAmount());
        simultaneousSweeps();
        assertMissedOnce(id);
        assertEquals("9281.88",trips.detail(buyer,id).retainedCharge());
        assertEquals(1,count("""
            select count(*) from payment_refund r join payment_receipt p using(payment_id)
            where p.booking_id=? and r.reason='NO_SHOW'
            """,id));
        assertEquals(List.of(10,8,4),db.sql("""
            select sold from nightly_inventory where type_id=? and stay_date between ? and ? order by stay_date
            """).params(unit,friday,friday.plusDays(2)).query(Integer.class).list());
        partner=signInAgain(owner+"@example.test");
        mvc.perform(get(root+"hotels/"+property+"/front-desk").param("queue","NO_SHOWS").cookie(partner))
            .andExpect(jsonPath("$.items[0].noShowRefund").value("13406.40"))
            .andExpect(jsonPath("$.items[0].noShowRefunded").value("0.00"));
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='CONSUMED'",id));
    }

    @Test void onlineApiOwnershipAndProviderFailures() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,1,null));
        var path=root+"bookings/"+id;
        var other=login(UUID.randomUUID(),"GUEST","ACTIVE");
        mvc.perform(get(path+"/payments").cookie(other)).andExpect(status().isNotFound());
        mvc.perform(post(path+"/payment-attempts").cookie(other).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(path+"/payment-attempts").cookie(partner).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post(path+"/payment-attempts").cookie(customer)).andExpect(status().isForbidden());
        when(gateway.order(any(),any())).thenThrow(new AuthFailure(502,"GATEWAY_UNAVAILABLE")).thenReturn("order_test");
        mvc.perform(post(path+"/payment-attempts").cookie(customer).with(csrf())).andExpect(status().isBadGateway());
        assertEquals("FAILED",payments.history(id).getFirst().status());
        var response=mvc.perform(post(path+"/payment-attempts").cookie(customer).with(csrf()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.keyId").value("rzp_test_fixture")).andReturn().getResponse();
        var attempt=json.readTree(response.getContentAsString()).get("attemptId").asString();
        var evidence=Map.of("paymentId","pay_test","orderId","order_test","signature","0".repeat(64));
        var verify="payment-attempts/"+attempt+"/verify";
        change(other,verify,evidence).andExpect(status().isNotFound());
        change(customer,verify,Map.of("paymentId","pay_test","orderId","order_wrong","signature","x"))
            .andExpect(status().isBadRequest());
        when(gateway.payments("order_test")).thenReturn(json.valueToTree(List.of(Map.of("id","pay_test",
            "order_id","order_test","currency","INR","amount",1,"status","captured"))));
        change(customer,verify,evidence).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("PENDING_PAYMENT"));
        mvc.perform(get(path+"/payments").cookie(customer)).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));
        assertEquals(0,count("select count(*) from payment_receipt where booking_id=?",id));
    }

    @Test void manualJobAuthorizationAndDeadlines() throws Exception {
        setupBooking();
        String path=root+"scheduled-jobs/PAYMENT_HOLDS/runs";
        mvc.perform(get(root+"sessions/current").cookie(reviewer)).andExpect(jsonPath("$.manualJobs").value(true));
        mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post(path).cookie(reviewer)).andExpect(status().isForbidden());
        for(var caller:List.of(partner,customer)) {
            mvc.perform(get(root+"sessions/current").cookie(caller)).andExpect(jsonPath("$.manualJobs").value(false));
            mvc.perform(post(path).with(csrf()).cookie(caller)).andExpect(status().isForbidden());
        }
        for(String suffix:List.of("?now=2030-01-01","?bookingId="+buyer,"?force=true"))
            mvc.perform(post(path+suffix).with(csrf()).cookie(reviewer)).andExpect(status().isBadRequest());
        mvc.perform(post(path).with(csrf()).cookie(reviewer).contentType("application/json")
            .content("{\"state\":\"EXPIRED\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(root+"scheduled-jobs/UNKNOWN/runs").with(csrf()).cookie(reviewer)).andExpect(status().isBadRequest());
        assertEquals(0,count("select count(*) from scheduled_job_run where requested_by=?",admin));
        var due=pending(checkout(arrival,1,null));
        time=Clock.offset(time,Duration.ofSeconds(60));
        var later=pending(checkout(arrival.plusDays(2),1,null));
        time=Clock.fixed(trips.detail(buyer,due).expiresAt(),ZoneOffset.UTC);
        for(int i=0;i<2;i++)
            mvc.perform(post(path).with(csrf()).cookie(reviewer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("SUCCEEDED"));
        assertEquals("EXPIRED",trips.detail(buyer,due).state());
        assertEquals("PENDING_PAYMENT",trips.detail(buyer,later).state());
        assertEquals(2,count("select count(*) from scheduled_job_run where origin='MANUAL' and job_name='PAYMENT_HOLDS' and requested_by=? and outcome='SUCCEEDED'",admin));
        assertEquals(1,count("select count(*) from booking_history where booking_id=? and actor_type='SYSTEM' and actor_id is null and next_state='EXPIRED'",due));
        assertMessages(due,"BOOKING_EXPIRED",buyer);
        assertMessages(later,"BOOKING_EXPIRED");
    }

    @Test void onlineExpiryAndCancelReleaseOnlyOnce() throws Exception {
        setupBooking();
        var id=pending(checkout(arrival,2,offer(1,1,"25")));
        var trip=trips.detail(buyer,id);
        time=Clock.fixed(trip.expiresAt().minusSeconds(1),ZoneOffset.UTC);
        var token=cancellation.preview(buyer,id).previewId();
        time=Clock.fixed(trip.expiresAt(),ZoneOffset.UTC);
        try(var pool=Executors.newFixedThreadPool(3)) {
            var first=pool.submit(()->sweeps.run(com.stayinn.jobs.JobRuns.Job.PAYMENT_HOLDS,
                com.stayinn.jobs.JobRuns.Origin.STARTUP,null));
            var second=pool.submit(()->sweeps.run(com.stayinn.jobs.JobRuns.Job.PAYMENT_HOLDS,
                com.stayinn.jobs.JobRuns.Origin.SCHEDULED,null));
            var cancel=pool.submit(()->{
                try { cancellation.cancel(buyer,id,token); }
                catch(AuthFailure ex) { assertEquals(409,ex.status); }
            });
            assertEquals(0,first.get().failed());
            assertEquals(0,second.get().failed());
            cancel.get();
        }
        assertEquals("EXPIRED",trips.detail(buyer,id).state());
        assertSettlement(id,"15.00/0.00/0.00/0.00");
        assertEquals(1,count("select count(*) from booking_history where booking_id=? and next_state='EXPIRED'",id));
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='RELEASED'",id));
        assertEquals(0,count("select sum(held+sold) from nightly_inventory where type_id=?",unit));
    }


    @Autowired com.stayinn.jobs.Sweeps sweeps;
    @Autowired com.stayinn.booking.Arrivals desk;

    void atDesk(LocalDate day,int hour,int minute,int second) throws Exception {
        time=Clock.fixed(day.atTime(hour,minute,second).atZone(ZoneId.of("Asia/Kolkata")).toInstant(),ZoneOffset.UTC);
        partner=signInAgain(owner+"@example.test");
    }

    com.stayinn.booking.Arrivals.CheckIn assignment(UUID id,String amount) {
        var rows=desk.options(owner,property,id,List.of());
        return new com.stayinn.booking.Arrivals.CheckIn(tripVersion(id),rows.stream().map(r->
            new com.stayinn.booking.Arrivals.Assignment(r.commitmentId(),r.suggested())).toList(),
            amount==null?null:new com.stayinn.booking.Arrivals.DeskPayment(amount,com.stayinn.booking.Arrivals.Tender.UPI,"R1"));
    }

    int tripVersion(UUID id) {
        return db.sql("select version from booked_stay where booking_id=?").param(id).query(Integer.class).single();
    }

    @Test void deskAccessSearchAndReceipt() throws Exception {
        setupBooking();
        var another=approved();
        var id=booked(checkout(arrival,2,null));
        atDesk(arrival,12,0,0);
        var path=root+"hotels/"+property+"/front-desk";
        var options=root+"bookings/"+id+"/room-options?hotelId="+property;
        var check="bookings/"+id+"/check-in?hotelId="+property;
        var request=assignment(id,"11200.00");
        var stranger=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        var board=root+"hotels/"+property+"/occupancy";
        for(var url:List.of(path,options,board)) {
            mvc.perform(get(url).cookie(stranger)).andExpect(status().isNotFound());
            mvc.perform(get(url).cookie(login(UUID.randomUUID(),"GUEST","ACTIVE"))).andExpect(status().isForbidden());
        }
        change(stranger,check,request).andExpect(status().isNotFound());
        change(partner,check.replace(property.toString(),another.toString()),request).andExpect(status().isNotFound());
        mvc.perform(get(root+"hotels/"+another+"/front-desk").cookie(partner)).andExpect(jsonPath("$.counts.ARRIVALS").value(0));
        for(var search:List.of("guest one",trips.detail(buyer,id).bookingReference()))
            mvc.perform(get(path).param("search",search).cookie(partner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.BALANCES").value(1)).andExpect(jsonPath("$.items[0].eligible").value(true));
        mvc.perform(get(options).cookie(partner)).andExpect(status().isOk()).andExpect(jsonPath("$[0].options.length()").value(1));
        for(var amount:Arrays.asList(null,"5000.00","11201.00"))
            change(partner,check,assignment(id,amount)).andExpect(status().isConflict());
        assertEquals(0,count("select count(*) from room_commitment where booking_id=? and fixed",id));
        var pair=request.assignments().getFirst();
        var body=Map.of("version",request.version(),"payment",request.payment(),"assignments",List.of(
            new com.stayinn.booking.Arrivals.Assignment(pair.commitmentId(),pair.roomId(),List.of(" Guest One "))));
        change(partner,check,Map.of("version",request.version(),"payment",request.payment(),"assignments",List.of(
            new com.stayinn.booking.Arrivals.Assignment(pair.commitmentId(),pair.roomId(),Collections.nCopies(20,"Excess")))))
            .andExpect(status().isBadRequest());
        mvc.perform(get(board).cookie(partner)).andExpect(jsonPath("$[0].status").value("VACANT"))
            .andExpect(jsonPath("$[0].contact").doesNotExist());
        change(partner,check,body).andExpect(status().isOk()).andExpect(jsonPath("$.receiptId").isNotEmpty());
        mvc.perform(get(board).cookie(partner)).andExpect(jsonPath("$[0].status").value("OCCUPIED"))
            .andExpect(jsonPath("$[0].occupants").value("Guest One"));
        change(partner,check,request).andExpect(status().isConflict());
        assertEquals("11200.00",trips.detail(buyer,id).collected());
        assertEquals("0.00",trips.detail(buyer,id).amountDue());
        assertEquals(1,count("select count(*) from desk_receipt where booking_id=?",id));
        assertEquals(owner,db.sql("select actor_id from booking_history where booking_id=? and actor_type='PARTNER'")
            .param(id).query(UUID.class).single());
        atDesk(arrival.plusDays(2),11,0,1);
        mvc.perform(get(board).cookie(partner)).andExpect(jsonPath("$[0].status").value("OVERDUE"));
        mvc.perform(get(path).param("queue","OVERDUE").cookie(partner)).andExpect(status().isOk())
            .andExpect(jsonPath("$.counts.CURRENT").value(1)).andExpect(jsonPath("$.counts.DEPARTURES").value(1))
            .andExpect(jsonPath("$.items[0].numbers").isNotEmpty()).andExpect(jsonPath("$.counts.BALANCES").value(0));
    }

    UUID bookPair() throws Exception {
        var room=Map.of("roomTypeId",unit,"adults",2,"children",0);
        var stay=Map.of("checkIn",arrival,"checkOut",arrival.plusDays(1),"rooms",List.of(room,room));
        var body=checkout(arrival,1,null);
        var quote=change(customer,"hotels/"+property+"/quotes",stay).andExpect(status().isOk()).andReturn().getResponse();
        body.put("stay",stay);
        body.put("quoteId",json.readTree(quote.getContentAsString()).get("quoteId").asString());
        return booked(body);
    }

    @Test void deskUnsafePairStrandsLongStay() throws Exception {
        setupBooking();
        for(int n=1;n<=3;n++) inventory.room(owner,property,null,new RoomEdit((long)n,unit,"20"+n,null,true));
        var physical=db.sql("select id from physical_room where type_id=? order by number")
            .param(unit).query(UUID.class).list();
        // Only A and B can host the other Guest continuously across both nights.
        for(var room:physical.subList(2,4)) maintenance.block(owner,room,block(4,arrival.plusDays(1),1));
        var other=login(UUID.randomUUID(),"GUEST","ACTIVE");
        reserve(other,UUID.randomUUID(),checkout(other,property,unit,arrival,2,null)).andExpect(status().isCreated());
        var id=bookPair();
        atDesk(arrival,12,0,0);
        var rows=desk.options(owner,property,id,List.of(physical.get(0)));
        assertEquals(4,rows.getFirst().options().size());
        assertFalse(rows.getLast().options().stream().anyMatch(r->r.id().equals(physical.get(1))));
        var invalid=List.of(new com.stayinn.booking.Arrivals.Assignment(rows.getFirst().commitmentId(),physical.get(0)),
            new com.stayinn.booking.Arrivals.Assignment(rows.getLast().commitmentId(),physical.get(1)));
        var valid=assignment(id,trips.detail(buyer,id).amountDue());
        assertThrows(AuthFailure.class,()->desk.checkIn(owner,property,id,
            new com.stayinn.booking.Arrivals.CheckIn(1,invalid,valid.payment())));
        assertEquals(0,count("select count(*) from room_commitment where booking_id=? and fixed",id));
        assertEquals(0,count("select count(*) from desk_receipt where booking_id=?",id));
        desk.checkIn(owner,property,id,valid);
    }

    @Test void deskZeroDueCancellationRace() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,1,offer(1,1,"9999999")));
        atDesk(arrival,12,0,0);
        var valid=assignment(id,null);
        var token=cancellation.preview(buyer,id).previewId();
        race(()->cancellation.cancel(buyer,id,token),()->desk.checkIn(owner,property,id,valid));
        assertEquals(0,count("select count(*) from desk_receipt where booking_id=?",id));
        assertEquals(2,count("select count(*) from booking_history where booking_id=?",id));
    }

    @Test void deskPairAndConcurrentCheckIn() throws Exception {
        setupBooking();
        inventory.room(owner,property,null,new RoomEdit(1L,unit,"201",null,true));
        var id=bookPair();
        atDesk(arrival,23,58,59);
        var options=desk.options(owner,property,id,List.of());
        var first=options.getFirst();
        var second=options.getLast();
        assertEquals(2,first.options().size());
        var swapped=desk.options(owner,property,id,List.of(second.suggested()));
        assertEquals(first.suggested(),swapped.getLast().suggested());
        var payment=assignment(id,trips.detail(buyer,id).amountDue()).payment();
        var one=new com.stayinn.booking.Arrivals.Assignment(first.commitmentId(),second.suggested());
        var duplicate=new com.stayinn.booking.Arrivals.Assignment(second.commitmentId(),second.suggested());
        for(var invalid:List.of(List.of(one),List.of(one,duplicate)))
            assertThrows(AuthFailure.class,()->desk.checkIn(owner,property,id,new com.stayinn.booking.Arrivals.CheckIn(1,invalid,payment)));
        assertEquals(0,count("select count(*) from room_commitment where booking_id=? and fixed",id));
        var two=new com.stayinn.booking.Arrivals.Assignment(second.commitmentId(),first.suggested());
        var valid=new com.stayinn.booking.Arrivals.CheckIn(1,List.of(one,two),payment);
        race(()->desk.checkIn(owner,property,id,valid),()->desk.checkIn(owner,property,id,valid));
        assertEquals(2,count("select count(distinct room_id) from room_commitment where booking_id=? and fixed",id));
        assertEquals(1,count("select count(*) from desk_receipt where booking_id=?",id));
    }



    @Autowired com.stayinn.booking.Departures departures;

    UUID deskArrival(int nights) throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,nights,null));
        atDesk(arrival,12,0,0);
        desk.checkIn(owner,property,id,assignment(id,trips.detail(buyer,id).amountDue()));
        return id;
    }

    int soldNights() {
        return count("select sum(sold) from nightly_inventory where type_id=?",unit);
    }

    @Test void departureManualReceiptAndOwnership() throws Exception {
        var id=deskArrival(3);
        assertMessages(id,"BOOKING_CHECKED_IN",buyer);
        assertMessages(id,"PAYMENT_SUCCESS",buyer);
        atDesk(arrival.plusDays(1),11,0,0);
        var path="bookings/"+id+"/check-out";
        var url=root+path+"-preview?hotelId="+property;
        var foreign=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        var guest=signInAgain(buyer+"@example.test");
        mvc.perform(get(url).cookie(guest)).andExpect(status().isForbidden());
        mvc.perform(get(url).cookie(foreign)).andExpect(status().isNotFound());
        var preview=mvc.perform(get(url).cookie(partner)).andExpect(status().isOk())
            .andExpect(jsonPath("$.refundable").value("11200.00"))
            .andExpect(jsonPath("$.unusedNights.length()").value(2))
            .andExpect(jsonPath("$.unusedNights[0].gst").value("600.00")).andReturn().getResponse();
        var token=json.readTree(preview.getContentAsString()).get("previewId").asString();
        var command=path+"?hotelId="+property;
        var body=new HashMap<String,Object>();
        body.put("previewId",token);
        change(partner,command,body).andExpect(status().isBadRequest());
        body.put("refundUnused",true);
        change(guest,command,body).andExpect(status().isForbidden());
        change(foreign,command,body).andExpect(status().isNotFound());
        change(partner,command,body).andExpect(status().isConflict());
        body.put("manualRefund",Map.of("amount","5600.00","method","CASH"));
        change(partner,command,body).andExpect(status().isConflict());
        assertEquals(3,soldNights());
        assertEquals("CHECKED_IN",trips.detail(buyer,id).state());
        body.put("manualRefund",Map.of("amount","11200.00","method","UPI","reference","refund-1"));
        assertMessages(id,"BOOKING_CHECKED_OUT");
        change(partner,command,body).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CHECKED_OUT"))
            .andExpect(jsonPath("$.releasedNights").value(2)).andExpect(jsonPath("$.retained").value("5600.00"));
        change(partner,command,body).andExpect(status().isConflict());
        assertEquals(1,soldNights());
        var trip=trips.detail(buyer,id);
        assertEquals("11200.00",trip.refunded());
        assertEquals(trip.refunded(),trip.refundCommitted());
        assertEquals(time.instant(),trip.checkedOutAt());
        assertEquals(1,count("select count(*) from desk_refund where booking_id=?",id));
        assertMessages(id,"BOOKING_CHECKED_OUT",buyer);
        assertMessages(id,"REFUND_COMPLETED",buyer);
        assertEquals(0,count("select count(*) from payment_refund r join payment_receipt p using(payment_id) where booking_id=?",id));
        assertEquals(owner,db.sql("select actor_id from booking_history where booking_id=? and next_state='CHECKED_OUT'")
            .param(id).query(UUID.class).single());
        assertEquals("750.00",db.sql("select commission::text from booked_stay where booking_id=?").param(id).query(String.class).single());
    }

    private void assertMessages(UUID target,String event,UUID... recipients) {
        NotificationChecks.assertRecipients(db,target,event,recipients);
    }

    @Test void departureCutoffAndStaleConsent() throws Exception {
        var id=deskArrival(3);
        atDesk(arrival.plusDays(1),11,0,0);
        var first=departures.preview(owner,property,id);
        time=Clock.fixed(time.instant().plusSeconds(1),ZoneOffset.UTC);
        var stale=new com.stayinn.booking.Departures.CheckOut(first.previewId(),false,null);
        assertThrows(AuthFailure.class,()->departures.complete(owner,property,id,stale));
        var second=departures.preview(owner,property,id);
        assertEquals("5600.00",second.refundable());
        time=Clock.fixed(second.expiresAt(),ZoneOffset.UTC);
        var expired=new com.stayinn.booking.Departures.CheckOut(second.previewId(),false,null);
        assertThrows(AuthFailure.class,()->departures.complete(owner,property,id,expired));
        assertEquals(3,soldNights());
        var fresh=departures.preview(owner,property,id);
        var decision=new com.stayinn.booking.Departures.CheckOut(fresh.previewId(),false,null);
        race(()->departures.complete(owner,property,id,decision),()->departures.complete(owner,property,id,decision));
        assertEquals(2,soldNights());
        assertEquals("16800.00",trips.detail(buyer,id).retainedCharge());
        assertEquals("0.00",trips.detail(buyer,id).refunded());
        var room=db.sql("select room_id from room_commitment where booking_id=?").param(id).query(UUID.class).single();
        assertThrows(AuthFailure.class,()->maintenance.block(owner,room,block(1,arrival.plusDays(1),1)));
        maintenance.block(owner,room,block(1,arrival.plusDays(2),1));
    }

    @Test void departureOnlineFullRefund() throws Exception {
        var id=paidStay(3);
        atDesk(arrival,12,0,0);
        desk.checkIn(owner,property,id,assignment(id,null));
        atDesk(arrival.plusDays(1),11,0,1);
        var plan=departures.preview(owner,property,id);
        var decision=new com.stayinn.booking.Departures.CheckOut(plan.previewId(),true,null);
        var result=departures.complete(owner,property,id,decision);
        assertEquals("5600.00",result.refund());
        assertEquals(2,soldNights());
        assertEquals("5600.00",trips.detail(buyer,id).refundCommitted());
        assertEquals(0,count("select count(*) from desk_refund where booking_id=?",id));
        assertThrows(AuthFailure.class,()->departures.complete(owner,property,id,decision));
    }

    @Autowired com.stayinn.review.Reviews publications;

    void finishStay(UUID id,LocalDate start) throws Exception {
        atDesk(start,12,0,0);
        desk.checkIn(owner,property,id,assignment(id,trips.detail(buyer,id).amountDue()));
        atDesk(start.plusDays(1),11,0,0);
        var plan=departures.preview(owner,property,id);
        departures.complete(owner,property,id,new com.stayinn.booking.Departures.CheckOut(plan.previewId(),false,null));
    }

    @Test void verifiedReviewRejectsIncompleteStays() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,1,null));
        var path="bookings/"+id+"/reviews";
        for(var state:List.of("CONFIRMED","PENDING_PAYMENT","CANCELLED","EXPIRED","NO_SHOW")) {
            db.sql("update booked_stay set state=?,method='ONLINE',expires_at=now()+interval '1 hour' where booking_id=?")
                .params(state,id).update();
            change(customer,path,Map.of("rating",5)).andExpect(status().isConflict());
            assertFalse(trips.detail(buyer,id).canReview());
        }
        assertEquals(0,count("select count(*) from stay_review where booking_id=?",id));
    }

    @Test void verifiedReviewOwnershipAndContent() throws Exception {
        var id=deskArrival(3);
        var path="bookings/"+id+"/reviews";
        var input=Map.of("rating",1,"text","x".repeat(1000));
        customer=signInAgain(buyer+"@example.test");
        change(customer,path,input).andExpect(status().isConflict());
        var plan=departures.preview(owner,property,id);
        departures.complete(owner,property,id,new com.stayinn.booking.Departures.CheckOut(plan.previewId(),false,null));
        atDesk(arrival.plusMonths(6),12,0,0);
        customer=signInAgain(buyer+"@example.test");
        assertTrue(trips.detail(buyer,id).canReview());
        change(partner,path,input).andExpect(status().isForbidden());
        change(login(UUID.randomUUID(),"GUEST","ACTIVE"),path,input).andExpect(status().isNotFound());
        for (Object bad:List.of(Map.of(),Map.of("rating",0),Map.of("rating",6),Map.of("rating",2.7),
                Map.of("rating","4"),Map.of("rating",5,"text","x".repeat(1001))))
            change(customer,path,bad).andExpect(status().isBadRequest());
        change(customer,path,input).andExpect(status().isCreated());
        change(customer,path,input).andExpect(status().isConflict());
        mvc.perform(put(root+path).cookie(customer).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(input))).andExpect(status().isMethodNotAllowed());
        assertFalse(trips.detail(buyer,id).canReview());
        mvc.perform(get(root+"hotels/"+property+"/reviews")).andExpect(jsonPath("$.items[0].rating").value(1))
            .andExpect(jsonPath("$.items[0].text").value("x".repeat(1000)));
    }

    @Test void verifiedReviewConcurrentPages() throws Exception {
        setupBooking();
        // Isolate publication from desk work. Give all eleven reviews the same timestamp.
        var ids=new ArrayList<UUID>();
        for(int n=0;n<11;n++) {
            var id=booked(checkout(arrival.plusDays(n),1,null));
            db.sql("update booked_stay set state='CHECKED_OUT',checked_out_at=now() where booking_id=?")
                .param(id).update();
            ids.add(id);
        }
        try(var pool=Executors.newFixedThreadPool(3)) {
            var tasks=ids.stream().<Callable<Void>>map(id->()->{
                publications.publish(buyer,id,new com.stayinn.review.Reviews.ReviewInput(5,"Stay "+ids.indexOf(id)));
                return null;
            }).toList();
            for(var result:pool.invokeAll(tasks)) result.get();
        }
        var path=root+"hotels/"+property+"/reviews";
        var texts=new HashSet<String>();
        for(int page=0;page<=2;page++) {
            var body=mvc.perform(get(path).param("page",""+page)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(11)).andReturn().getResponse().getContentAsString();
            var items=json.readTree(body).get("items");
            assertEquals(page==0?10:page==1?1:0,items.size());
            for(var item:items) assertTrue(texts.add(item.get("text").asString()));
        }
        assertEquals(11,texts.size());
    }

    @Test void verifiedReviewRaceAndPublicRating() throws Exception {
        setupBooking();
        var first=booked(checkout(arrival,1,null));
        var second=booked(checkout(arrival.plusDays(2),1,null));
        var third=booked(checkout(arrival.plusDays(4),1,null));
        var five=new com.stayinn.review.Reviews.ReviewInput(5,null);
        var four=new com.stayinn.review.Reviews.ReviewInput(4,null);
        db.sql("update account set full_name='Mira Private' where id=?").param(buyer).update();
        finishStay(first,arrival);
        race(()->publications.publish(buyer,first,five),()->publications.publish(buyer,first,five));
        finishStay(second,arrival.plusDays(2));
        publications.publish(buyer,second,new com.stayinn.review.Reviews.ReviewInput(4,"Good"));
        finishStay(third,arrival.plusDays(4));
        publications.publish(buyer,third,four);
        var path=root+"hotels/"+property;
        var body=mvc.perform(get(path+"/reviews")).andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.items[0].firstName").value("Mira")).andExpect(jsonPath("$.items[0].stayMonth").isNotEmpty())
            .andExpect(jsonPath("$.items[0].rating").value(4)).andExpect(jsonPath("$.items[1].text").value("Good"))
            .andExpect(jsonPath("$.items[2].rating").value(5)).andReturn().getResponse().getContentAsString();
        for (var secret:List.of("Private","@","mobile","booking","STY-",buyer.toString(),first.toString()))
            assertFalse(body.contains(secret));
        mvc.perform(get(path)).andExpect(jsonPath("$.rating").value("4.3")).andExpect(jsonPath("$.reviewCount").value(3));
        var start=arrival.plusDays(7);
        for (String minimum:List.of("4","4.5")) {
            var results=mvc.perform(get(root+"hotels").param("cityId",city.toString()).param("checkIn",start.toString())
                .param("checkOut",start.plusDays(1).toString()).param("room","2,0").param("minRating",minimum)
                .param("sort","rating,desc")).andExpect(status().isOk());
            if(minimum.equals("4")) results.andExpect(jsonPath("$.items[0].rating").value("4.3"))
                .andExpect(jsonPath("$.items[0].reviewCount").value(3));
            else results.andExpect(jsonPath("$.totalElements").value(0));
        }
    }

    @Test void departureNoRefundAtEleven() throws Exception {
        var id=deskArrival(3);
        atDesk(arrival.plusDays(1),11,0,0);
        var plan=departures.preview(owner,property,id);
        var decision=new com.stayinn.booking.Departures.CheckOut(plan.previewId(),false,null);
        assertEquals("0.00",departures.complete(owner,property,id,decision).refund());
        assertEquals(1,soldNights());
        assertEquals("2250.00",db.sql("select commission::text from booked_stay where booking_id=?").param(id).query(String.class).single());
    }

    @Test void departureOverdueUntilActualCheckout() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,1,null));
        var other=login(UUID.randomUUID(),"GUEST","ACTIVE");
        var next=checkout(other,property,unit,arrival.plusDays(1),1,null);
        var booked=reserve(other,UUID.randomUUID(),next).andExpect(status().isCreated()).andReturn().getResponse();
        var later=UUID.fromString(json.readTree(booked.getContentAsString()).get("bookingId").asString());
        atDesk(arrival,12,0,0);
        desk.checkIn(owner,property,id,assignment(id,"5600.00"));
        atDesk(arrival.plusDays(1),11,0,0);
        var url=root+"hotels/"+property+"/front-desk?queue=DEPARTURES";
        mvc.perform(get(url).cookie(partner)).andExpect(jsonPath("$.items[0].overdue").value(false));
        time=Clock.fixed(time.instant().plusSeconds(1),ZoneOffset.UTC);
        mvc.perform(get(url).cookie(partner)).andExpect(jsonPath("$.items[0].overdue").value(true));
        atDesk(arrival.plusDays(1),12,0,0);
        assertThrows(AuthFailure.class,()->desk.options(owner,property,later,List.of()));
        var plan=departures.preview(owner,property,id);
        assertTrue(plan.unusedNights().isEmpty());
        var decision=new com.stayinn.booking.Departures.CheckOut(plan.previewId(),false,null);
        assertEquals("5600.00",departures.complete(owner,property,id,decision).retained());
        assertEquals(1,desk.options(owner,property,later,List.of()).size());
        assertEquals(2,soldNights());
    }

    @Test void deskPrepaidAndOverdueRoom() throws Exception {
        var id=paidStay(1);
        var nextGuest=login(UUID.randomUUID(),"GUEST","ACTIVE");
        var future=checkout(nextGuest,property,unit,arrival.plusDays(1),1,null);
        var response=reserve(nextGuest,UUID.randomUUID(),future).andExpect(status().isCreated()).andReturn().getResponse();
        var later=UUID.fromString(json.readTree(response.getContentAsString()).get("bookingId").asString());
        atDesk(arrival,12,0,0);
        var paid=assignment(id,null);
        desk.checkIn(owner,property,id,paid);
        assertEquals(0,count("select count(*) from desk_receipt where booking_id=?",id));
        atDesk(arrival.plusDays(1),12,0,0);
        assertThrows(AuthFailure.class,()->desk.options(owner,property,later,List.of()));
    }

    @Test void deskMovedLowerBalanceSettlesOnceWithoutRefund() throws Exception {
        setupBooking();
        db.sql("update room_type set base_price=2232.14 where id=?").param(unit).update();
        var id=booked(checkout(arrival,2,null));
        assertEquals("5000.00",trips.detail(buyer,id).amountDue());
        var next=arrival.plusDays(1);
        db.sql("update room_type set base_price=1785.71 where id=?").param(unit).update();
        moves.confirm(buyer,id,movePreviews.preview(buyer,id,next).previewId());
        assertEquals("4000.00",trips.detail(buyer,id).amountDue());
        atDesk(next,12,0,0);
        var settlement=assignment(id,"4000.00");
        desk.checkIn(owner,property,id,settlement);
        assertThrows(AuthFailure.class,()->desk.checkIn(owner,property,id,settlement));
        assertEquals("4000.00",trips.detail(buyer,id).collected());
        assertEquals("0.00",trips.detail(buyer,id).amountDue());
        assertEquals(1,count("select count(*) from desk_receipt where booking_id=?",id));
        assertTrue(payments.history(id).isEmpty());
        assertEquals(0,count("select count(*) from payment_refund join payment_receipt using(payment_id) where booking_id=?",id));
    }

    @Test void deskMovedBalanceAndSuspension() throws Exception {
        setupBooking();
        db.sql("update room_type set base_price=2232.14 where id=?").param(unit).update();
        var id=booked(checkout(arrival,2,null));
        assertEquals("5000.00",trips.detail(buyer,id).amountDue());
        var next=arrival.plusDays(1);
        for(var rate:List.of("1785.71","2901.79")) {
            db.sql("update room_type set base_price=cast(? as numeric) where id=?").params(rate,unit).update();
            var preview=movePreviews.preview(buyer,id,next);
            assertEquals(rate.equals("1785.71")?"4000.00":"6500.00",preview.plan().deskBalance());
            assertEquals("0.00",preview.plan().refund());
            if(rate.equals("2901.79")) moves.confirm(buyer,id,preview.previewId());
        }
        controls.suspend(admin,property,new HotelControls.Suspension(1L,"Repairs"));
        atDesk(next,12,0,0);
        var shortfall=assignment(id,"5000.00");
        assertThrows(AuthFailure.class,()->desk.checkIn(owner,property,id,shortfall));
        desk.checkIn(owner,property,id,assignment(id,"6500.00"));
        assertEquals("6500.00",trips.detail(buyer,id).collected());
        assertTrue(payments.history(id).isEmpty());
    }

    @Test void deskBlockedRoomAndMaintenanceRace() throws Exception {
        setupBooking();
        inventory.room(owner,property,null,new RoomEdit(1L,unit,"202",null,true));
        var id=booked(checkout(arrival,2,null));
        atDesk(arrival,12,0,0);
        var selected=assignment(id,"11200.00");
        var number=selected.assignments().getFirst().roomId();
        race(()->maintenance.block(owner,number,block(2,arrival.plusDays(1),1)),
            ()->desk.checkIn(owner,property,id,selected));
        if(trips.detail(buyer,id).state().equals("CONFIRMED")) {
            assertThrows(AuthFailure.class,()->desk.checkIn(owner,property,id,selected));
            assertEquals(0,count("select count(*) from desk_receipt where booking_id=?",id));
            desk.checkIn(owner,property,id,assignment(id,"11200.00"));
        }
        assertEquals(1,count("select count(*) from room_commitment where booking_id=? and fixed",id));
    }

    @Test void deskCutoffAndRetainedDebt() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,2,null));
        atDesk(arrival,12,0,0);
        var request=assignment(id,"11200.00");
        atDesk(arrival,23,59,0);
        assertThrows(AuthFailure.class,()->desk.checkIn(owner,property,id,request));
        cancellation.noShow(buyer,id);
        var path="bookings/"+id+"/desk-payments?hotelId="+property+"&version="+tripVersion(id);
        var payment=Map.of("method","CASH","amount","5600.00");
        change(partner,path,payment).andExpect(status().isOk());
        change(partner,path,payment).andExpect(status().isConflict());
        assertEquals("5600.00",trips.detail(buyer,id).collected());
    }

    @Test void bookingDeskAndOwnership() throws Exception {
        setupBooking();
        var body=checkout(arrival,2,null);
        var id=booked(body);
        var path=root+"bookings/"+id;
        mvc.perform(get(path).cookie(customer)).andExpect(status().isOk())
            .andExpect(jsonPath("$.bookingReference").value(org.hamcrest.Matchers.matchesPattern("STY-[A-Z2-9]{10}")))
            .andExpect(jsonPath("$.amountDue").value("11200.00")).andExpect(jsonPath("$.email").value(buyer+"@example.test"));
        mvc.perform(get(root+"bookings").cookie(customer)).andExpect(jsonPath("$.totalElements").value(1));
        var other=login(UUID.randomUUID(),"GUEST","ACTIVE");
        mvc.perform(get(path).cookie(other)).andExpect(status().isNotFound());
        mvc.perform(get(root+"bookings").cookie(other)).andExpect(jsonPath("$.totalElements").value(0));
        assertEquals("1500.00",db.sql("select commission::text from booked_stay where booking_id=?").param(id).query(String.class).single());
        assertEquals(2,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        assertEquals(1,count("select count(*) from booking_history where booking_id=?",id));
        assertEquals(4,count("select count(*) from notification_delivery d join notification_event e on d.event_id=e.id where e.target_id=?",id));
        for(var account:List.of(buyer,owner))
            change(reviewer,"users/"+account+"/deactivate",Map.of("reason","Paused")).andExpect(status().isConflict());
        change(customer,"users/"+buyer+"/deactivate",Map.of("currentPassword",password)).andExpect(status().isConflict());
        change(partner,"users/"+owner+"/deactivate",Map.of("currentPassword",password))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACTIVE_BOOKINGS"));
        reserve(customer,UUID.randomUUID(),body).andExpect(jsonPath("$.code").value("GUEST_OVERLAP"));
        booked(checkout(arrival.plusDays(2),3,null));
    }

    @Test void bookingPreservesCapacityAfterTypeEdit() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,1,null));
        inventory.type(owner,property,unit,new TypeEdit(1L,"Suite","View","5000",6,4,2,true,
            List.of(shared),List.of()),List.of());
        assertEquals(1,count("""
            select count(*) from room_commitment c join room_type t on t.id=c.type_id
            where c.booking_id=? and (t.max_occupancy,t.max_adults,t.max_children)=(6,4,2)
            and c.snapshot @> '{"maxOccupancy":8,"maxAdults":8,"maxChildren":4}'::jsonb
            """,id));
    }

    @Test void bookingRechecksAdultLimitAndHotelMembership() throws Exception {
        setupBooking();
        var body=checkout(arrival,1,null);
        inventory.type(owner,property,unit,managed(1,"Suite",4,List.of()),List.of());
        body.put("stay",selection(arrival,1,unit,5,0));
        reserve(customer,UUID.randomUUID(),body).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("SOLD_OUT"));
        var other=db.sql("select id from room_type where hotel_id=?").param(approved()).query(UUID.class).single();
        body.put("stay",Map.of("checkIn",arrival,"checkOut",arrival.plusDays(1),"rooms",List.of(
            Map.of("roomTypeId",unit,"adults",2,"children",0),
            Map.of("roomTypeId",other,"adults",1,"children",0))));
        reserve(customer,UUID.randomUUID(),body).andExpect(status().isNotFound());
        assertEquals(0,count("select count(*) from booking where guest_id=?",buyer));
    }

    @Test void bookingSameDayCutoffInHotelZone() throws Exception {
        var zone=ZoneId.of("Asia/Kolkata");
        var cutoff=arrival.atTime(22,0).atZone(zone).toInstant();
        time=Clock.fixed(cutoff.minusSeconds(1),zone);
        setupBooking();
        var body=checkout(arrival,1,null);
        time=Clock.fixed(cutoff,zone);
        reserve(customer,UUID.randomUUID(),body).andExpect(status().isBadRequest());
        assertEquals(0,count("select count(*) from booking where guest_id=?",buyer));
        time=Clock.fixed(cutoff.minusSeconds(1),zone);
        booked(body);
    }

    @Test void bookingValidationAndStalePrice() throws Exception {
        setupBooking();
        var body=checkout(arrival,1,null);
        mvc.perform(post(root+"bookings").cookie(customer)).andExpect(status().isForbidden());
        mvc.perform(get(root+"bookings")).andExpect(status().isUnauthorized());
        for(var denied:List.of(partner,reviewer)) reserve(denied,UUID.randomUUID(),body).andExpect(status().isForbidden());
        for(var entry:Map.<String,Object>of("primaryName"," ","mobile","123","consent",false,"guestId",owner,
                "occupants",List.of("Two","Three"),"method","ZERO_DUE","requests","x".repeat(501)).entrySet()) {
            var invalid=new HashMap<>(body);
            invalid.put(entry.getKey(),entry.getValue());
            reserve(customer,UUID.randomUUID(),invalid).andExpect(status().isBadRequest());
        }
        reserve(customer,UUID.randomUUID(),checkout(arrival,4,null)).andExpect(status().isBadRequest());
        db.sql("update room_type set base_price=7000 where id=?").param(unit).update();
        reserve(customer,UUID.randomUUID(),body).andExpect(jsonPath("$.code").value("PRICE_CHANGED"));
        for(int[] party:List.of(new int[]{5,4},new int[]{2,5},new int[]{0,1})) {
            body.put("stay",selection(arrival,1,unit,party[0],party[1]));
            reserve(customer,UUID.randomUUID(),body).andExpect(status().is4xxClientError());
        }
        assertEquals(0,count("select count(*) from booking where guest_id=?",buyer));
    }

    com.stayinn.booking.BookingInput inputFor(Map<String,Object> body) {
        return json.readValue(json.writeValueAsBytes(body),com.stayinn.booking.BookingInput.class);
    }

    @Test void bookingLastRoomRaceAndFinalNightRollback() throws Exception {
        setupBooking();
        UUID other=UUID.randomUUID();
        login(other,"GUEST","ACTIVE");
        var input=inputFor(checkout(arrival,3,null));
        race(()->bookings.create(buyer,UUID.randomUUID(),input),()->bookings.create(other,UUID.randomUUID(),input));
        assertEquals(3,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        assertEquals(1,count("select count(*) from room_commitment where type_id=?",unit));
        assertEquals(1,count("select count(*) from booked_stay where hotel_id=?",property));
        var next=inputFor(checkout(arrival.plusDays(4),2,null));
        db.sql("update nightly_inventory set blocked=total where type_id=? and stay_date=?")
            .params(unit,arrival.plusDays(5)).update();
        for(var id:List.of(other,buyer))
            assertEquals("SOLD_OUT",assertThrows(AuthFailure.class,()->bookings.create(id,UUID.randomUUID(),next)).getMessage());
        assertEquals(3,count("select sum(sold) from nightly_inventory where type_id=?",unit));
    }

    @Test void bookingOverlapAcrossTypesAndMaintenanceRace() throws Exception {
        setupBooking();
        var first=inputFor(checkout(arrival,2,null));
        inventory.type(owner,property,null,managed(1,"Double",8,List.of()),List.of());
        var secondType=db.sql("select id from room_type where hotel_id=? and id<>?").params(property,unit).query(UUID.class).single();
        inventory.room(owner,property,null,new RoomEdit(2L,secondType,"002",null,true));
        unit=secondType;
        var second=inputFor(checkout(arrival.plusDays(1),2,null));
        race(()->bookings.create(buyer,UUID.randomUUID(),first),()->bookings.create(buyer,UUID.randomUUID(),second));
        assertEquals(1,count("select count(*) from booking where guest_id=?",buyer));
        var future=inputFor(checkout(arrival.plusDays(5),2,null));
        var room=db.sql("select id from physical_room where type_id=?").param(unit).query(UUID.class).single();
        race(()->bookings.create(buyer,UUID.randomUUID(),future),
            ()->maintenance.block(owner,room,block(3,arrival.plusDays(5),1)));
    }

    @Test void bookingVersusGuestDeactivation() throws Exception {
        setupBooking();
        raceDeactivation(buyer,403);
    }

    @Test void bookingVersusPartnerDeactivation() throws Exception {
        setupBooking();
        raceDeactivation(owner,409);
    }

    void raceDeactivation(UUID account,int denied) throws Exception {
        var request=inputFor(checkout(arrival,2,null));
        try(var pool=Executors.newFixedThreadPool(2)) {
            var barrier=new CyclicBarrier(2);
            var creation=pool.submit(()->{
                barrier.await(10,TimeUnit.SECONDS);
                try { bookings.create(buyer,UUID.randomUUID(),request); return 201; }
                catch(AuthFailure e) { return e.status; }
            });
            var deactivation=pool.submit(()->{
                barrier.await(10,TimeUnit.SECONDS);
                return change(reviewer,"users/"+account+"/deactivate",Map.of("reason","Request"))
                    .andReturn().getResponse().getStatus();
            });
            int result=creation.get();
            assertTrue(result==201||result==denied);
            assertEquals(result==201?409:204,deactivation.get());
            assertEquals(result==201?"ACTIVE":"DEACTIVATED",
                db.sql("select status from account where id=?").param(account).query(String.class).single());
            assertEquals(result==201?2:0,count("select sum(sold) from nightly_inventory where type_id=?",unit));
            assertEquals(result==201?1:0,count("select count(*) from booking where guest_id=?",buyer));
        }
    }

    String offer(int total,int personal,String amount) {
        var code=UUID.randomUUID().toString().substring(0,12);
        coupons.create(admin,code,new com.stayinn.coupon.CouponTerms(com.stayinn.coupon.CouponTerms.Kind.FLAT,
            amount,null,null,null,null,null,total,personal),true);
        return code;
    }

    @Test void bookingLastCouponAcrossIndependentHotels() throws Exception {
        setupBooking();
        var host=UUID.randomUUID();
        login(host,"PARTNER","ACTIVE");
        var hotel=submissions.submit(host,null,valid(),List.of(photo())).hotelId();
        reviews.decide(admin,hotel,0,null);
        var type=db.sql("select id from room_type where hotel_id=?").param(hotel).query(UUID.class).single();
        var other=UUID.randomUUID();
        var guest=login(other,"GUEST","ACTIVE");
        var code=offer(1,1,"1000");
        var first=inputFor(checkout(arrival,2,code));
        var second=inputFor(checkout(guest,hotel,type,arrival,2,code));
        race(()->bookings.create(buyer,UUID.randomUUID(),first),
             ()->bookings.create(other,UUID.randomUUID(),second));
        var coupon=coupons.list(code,"ALL",0,10).items().getFirst();
        assertEquals(1,coupon.consumed());
        var winner=db.sql("select booking_id from coupon_use where coupon_id=? and state='CONSUMED'")
            .param(coupon.id()).query(UUID.class).single();
        var saved=db.sql("select * from booked_stay where booking_id=?").param(winner).query().singleRow();
        coupons.activate(admin,coupon.id(),coupon.version(),false);
        assertEquals(saved,db.sql("select * from booked_stay where booking_id=?").param(winner).query().singleRow());
        assertEquals(1,count("select count(*) from booking where guest_id=?",buyer)
            +count("select count(*) from booking where guest_id=?",other));
        assertEquals(1,count("select count(*) from booking_history where booking_id=?",winner));
        assertEquals(2,count("select sum(sold) from nightly_inventory where type_id=?",unit)
            +count("select sum(sold) from nightly_inventory where type_id=?",type));
        assertEquals(1,count("select count(*) from room_commitment where booking_id=?",winner));
    }

    @Test void bookingCouponRacesAndFirstUse() throws Exception {
        setupBooking();
        var other=UUID.randomUUID();
        login(other,"GUEST","ACTIVE");
        for(boolean same:List.of(false,true)) {
            String code=offer(same?3:1,1,"1000");
            var start=arrival.plusDays(same?7:0);
            var first=inputFor(checkout(start,2,code));
            var second=inputFor(checkout(start.plusDays(3),2,code));
            race(()->bookings.create(buyer,UUID.randomUUID(),first),
                 ()->bookings.create(same?buyer:other,UUID.randomUUID(),second));
            var locked=coupons.list(code,"ALL",0,10).items().getFirst();
            assertEquals(1,locked.consumed());
            assertTrue(locked.locked());
            coupons.activate(admin,locked.id(),locked.version(),false);
            assertEquals(1,count("select count(*) from coupon_use where coupon_id=? and state='CONSUMED'",locked.id()));
        }
        assertEquals(4,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        assertEquals(2,count("select count(*) from booked_stay where hotel_id=? and coupon_terms is not null",property));
    }

    ResultActions report(String name,LocalDate start,LocalDate end) throws Exception {
        return mvc.perform(get(root+"reports/"+name).cookie(reviewer).param("start",start.toString())
            .param("end",end.toString()).param("cityId",city.toString()).param("hotelId",property.toString())
            .param("includeDetails","true")).andExpect(status().isOk());
    }

    @Test void reportAuthorizationAndFilters() throws Exception {
        setupBooking();
        for(var name:List.of("summary","hotel-days","arrivals","cities")) {
            var url=root+"reports/"+name+"?start="+arrival+"&end="+arrival.plusDays(1);
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
            for(var user:List.of(customer,partner))
                mvc.perform(get(url).cookie(user)).andExpect(status().isForbidden());
            mvc.perform(get(url).cookie(reviewer)).andExpect(status().isOk());
            mvc.perform(get(url).cookie(reviewer).param("hotelId",UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
        }
        var other=cities.create(admin,new CityService.NewCity("Elsewhere "+admin,"Goa")).id();
        var url=root+"reports/summary?start="+arrival;
        mvc.perform(get(url).cookie(reviewer).param("end",arrival.toString())).andExpect(status().isBadRequest());
        mvc.perform(get(url).cookie(reviewer).param("end",arrival.plusDays(1).toString())
            .param("cityId",other.toString()).param("hotelId",property.toString())).andExpect(status().isBadRequest());
        mvc.perform(get(url).cookie(reviewer).param("end",arrival.plusDays(1).toString()).param("cityId",other.toString()))
            .andExpect(jsonPath("$.metrics.available").value(0)).andExpect(jsonPath("$.metrics.occupancy").isEmpty())
            .andExpect(jsonPath("$.amounts.revenue").value("0.00")).andExpect(jsonPath("$.details").isEmpty());
    }

    @Test void reportRecognizesConsumedNightsAndRounding() throws Exception {
        setupBooking();
        db.sql("update room_type set base_price=2500.03 where id=?").param(unit).update();
        var id=booked(checkout(arrival,2,null));
        atDesk(arrival,12,0,0);
        reviewer=signInAgain(admin+"@example.test");
        report("summary",arrival,arrival.plusDays(2)).andExpect(jsonPath("$.metrics.occupied").value(0))
            .andExpect(jsonPath("$.amounts.revenue").value("0.00"));
        desk.checkIn(owner,property,id,assignment(id,trips.detail(buyer,id).amountDue()));
        report("summary",arrival,arrival.plusDays(2)).andExpect(jsonPath("$.metrics.occupied").value(1))
            .andExpect(jsonPath("$.amounts.revenue").value("2500.03")).andExpect(jsonPath("$.amounts.commission").value("375.00"));
        atDesk(arrival.plusDays(1),11,0,0);
        reviewer=signInAgain(admin+"@example.test");
        report("summary",arrival,arrival.plusDays(2)).andExpect(jsonPath("$.metrics.occupied").value(1));
        time=Clock.offset(time,Duration.ofSeconds(1));
        report("cities",arrival.plusDays(1),arrival.plusDays(2)).andExpect(jsonPath("$[0].amounts.commission").value("375.01"));
        report("summary",arrival,arrival.plusDays(2)).andExpect(jsonPath("$.metrics.occupied").value(2))
            .andExpect(jsonPath("$.amounts.commission").value("750.01")).andExpect(jsonPath("$.amounts.payout").value("4250.05"));
    }

    @Test void reportCapacityAndWeightedTotals() throws Exception {
        setupBooking();
        reprice(2500);
        var id=booked(checkout(arrival,1,null));
        finishStay(id,arrival);
        reviewer=signInAgain(admin+"@example.test");
        // Scale the accepted room-night fixture without making 72 external bookings.
        db.sql("""
            update booked_stay set quote=jsonb_set(quote,'{rooms}',
                to_jsonb(array_fill(quote->'rooms'->0,array[72])))
            where booking_id=?
            """).param(id).update();
        db.sql("update nightly_inventory set total=100,blocked=10 where type_id=? and stay_date=?")
            .params(unit,arrival).update();
        db.sql("update nightly_inventory set total=10 where type_id=? and stay_date=?")
            .params(unit,arrival.plusDays(1)).update();
        db.sql("update nightly_inventory set blocked=total where type_id=? and stay_date=?")
            .params(unit,arrival.plusDays(2)).update();
        db.sql("update hotel set status='SUSPENDED' where id=?").param(property).update();
        report("hotel-days",arrival,arrival.plusDays(3)).andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].metrics.available").value(90)).andExpect(jsonPath("$[0].metrics.occupied").value(72))
            .andExpect(jsonPath("$[0].metrics.occupancy").value("80.00")).andExpect(jsonPath("$[0].metrics.adr").value("2500.00"))
            .andExpect(jsonPath("$[0].metrics.revPar").value("2000.00")).andExpect(jsonPath("$[1].metrics.adr").isEmpty())
            .andExpect(jsonPath("$[1].metrics.revPar").value("0.00")).andExpect(jsonPath("$[1].metrics.occupancy").value("0.00"))
            .andExpect(jsonPath("$[2].metrics.occupancy").isEmpty()).andExpect(jsonPath("$[2].metrics.adr").isEmpty())
            .andExpect(jsonPath("$[2].metrics.revPar").isEmpty());
        report("summary",arrival,arrival.plusDays(3)).andExpect(jsonPath("$.metrics.occupancy").value("72.00"))
            .andExpect(jsonPath("$.metrics.revPar").value("1800.00")).andExpect(jsonPath("$.amounts.occupiedRevenue").value("180000.00"))
            .andExpect(jsonPath("$.details.hotelDays.length()").value(3));
    }

    @Test void reportArrivalCohorts() throws Exception {
        setupBooking();
        var original=booked(checkout(arrival,1,null));
        var move=movePreviews.preview(buyer,original,arrival.plusWeeks(1));
        moves.confirm(buyer,original,move.previewId());
        report("arrivals",arrival,arrival.plusWeeks(1)).andExpect(jsonPath("$").isEmpty());
        report("arrivals",arrival.plusWeeks(1),arrival.plusWeeks(2)).andExpect(jsonPath("$[0].rates.confirmed").value(1));
        db.sql("""
            with sample as (select n,gen_random_uuid() id from generate_series(1,103) n),
            entries as (
              insert into booking select id,?,id::text,id,'{}' from sample returning id
            ), stays as (
              insert into booked_stay
              select (jsonb_populate_record(null::booked_stay,to_jsonb(s)||jsonb_build_object(
                'booking_id',e.id,'arrival',cast(? as date)+(n=103)::int,'departure',cast(? as date),'state',
                case when n<=20 or n in (101,103) then 'CANCELLED' when n<=28 then 'NO_SHOW'
                     when n=102 then 'EXPIRED' else 'CONFIRMED' end))).*
              from entries e join sample using(id) cross join booked_stay s where s.booking_id=?
              returning booking_id
            )
            insert into booking_history(booking_id,version,occurred_at,actor_type,next_state,trigger_name)
            select booking_id,1,now(),'SYSTEM','CONFIRMED','FIXTURE' from stays join sample on id=booking_id
            where n<=100 or n=103
            """)
            .params(buyer,arrival,arrival.plusDays(2),original).update();
        report("arrivals",arrival,arrival.plusDays(2)).andExpect(jsonPath("$[0].rates.confirmed").value(100))
            .andExpect(jsonPath("$[0].rates.cancelled").value(20)).andExpect(jsonPath("$[0].rates.eligible").value(80))
            .andExpect(jsonPath("$[0].rates.missed").value(8)).andExpect(jsonPath("$[0].rates.cancellationRate").value("20.00"))
            .andExpect(jsonPath("$[0].rates.noShowRate").value("10.00")).andExpect(jsonPath("$[1].rates.noShowRate").isEmpty());
    }

    @Autowired com.stayinn.commission.Commissions commissions;

    ResultActions setCommission(Cookie caller,Object body) throws Exception {
        return mvc.perform(put(root+"hotels/"+property+"/commission").cookie(caller).with(csrf())
            .contentType("application/json").content(json.writeValueAsBytes(body)));
    }

    void assertSettlement(UUID id,String expected) {
        assertEquals(expected,db.sql("""
            select commission_rate||'/'||retained_net||'/'||commission||'/'||payout
            from booked_stay where booking_id=?
            """).param(id).query(String.class).single());
    }

    @Test void commissionAccessHistoryAndDelivery() throws Exception {
        setupBooking();
        var url=root+"hotels/"+property+"/commission";
        var edit=Map.of("version",0,"rate","12.75");
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        for(var user:List.of(customer,partner)) {
            mvc.perform(get(url).cookie(user)).andExpect(status().isForbidden());
            setCommission(user,edit).andExpect(status().isForbidden());
        }
        mvc.perform(put(url).cookie(reviewer).contentType("application/json").content(json.writeValueAsBytes(edit)))
            .andExpect(status().isForbidden());
        mvc.perform(get(root+"hotels/"+UUID.randomUUID()+"/commission").cookie(reviewer)).andExpect(status().isNotFound());
        mvc.perform(get(url).cookie(reviewer)).andExpect(status().isOk()).andExpect(jsonPath("$.rate").value("15.00"))
            .andExpect(jsonPath("$.version").value(0)).andExpect(jsonPath("$.history").isEmpty());
        for(String rate:List.of("-1","100.01","101","3.456","10.000","2e1","NaN","12%"," ","+10"))
            setCommission(reviewer,Map.of("rate",rate,"version",0)).andExpect(status().isBadRequest());
        for(Object bad:List.of(Map.of("rate","1"),Map.of("version",0),Map.of("version",0.2,"rate","10"),
                Map.of("version",-1,"rate","10"),Map.of("version",0,"rate",12.75),Map.of("version",0,"rate","1","actorId",owner)))
            setCommission(reviewer,bad).andExpect(status().isBadRequest());
        setCommission(reviewer,edit).andExpect(status().isOk()).andExpect(jsonPath("$.rate").value("12.75"))
            .andExpect(jsonPath("$.history[0].previousRate").value("15.00"))
            .andExpect(jsonPath("$.history[0].newRate").value("12.75"))
            .andExpect(jsonPath("$.history[0].actorId").value(admin.toString()))
            .andExpect(jsonPath("$.history[0].occurredAt").isNotEmpty());
        setCommission(reviewer,edit).andExpect(status().isConflict());
        setCommission(reviewer,Map.of("version",1,"rate","12.75")).andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value(1));
        setCommission(reviewer,Map.of("version",1,"rate","0")).andExpect(status().isOk())
            .andExpect(jsonPath("$.rate").value("0.00"));
        setCommission(reviewer,Map.of("version",2,"rate","100")).andExpect(status().isOk());
        mvc.perform(get(url).cookie(reviewer)).andExpect(jsonPath("$.rate").value("100.00"))
            .andExpect(jsonPath("$.history.length()").value(3)).andExpect(jsonPath("$.history[0].version").value(3))
            .andExpect(jsonPath("$.history[0].previousRate").value("0.00"));
        assertEquals(1,count("select version from hotel where id=?",property));
        var deliveries=db.sql("""
            select d.recipient||'/'||d.channel from notification_delivery d join notification_event e on e.id=d.event_id
            where e.target_id=? and e.event_type='COMMISSION_CHANGED' order by d.channel
            """).param(property).query(String.class).list();
        assertEquals(List.of(owner+"/EMAIL",owner+"/EMAIL",owner+"/EMAIL",owner+"/INBOX",owner+"/INBOX",owner+"/INBOX"),deliveries);
    }

    @Test void commissionConcurrentEditorsAndRollback() throws Exception {
        setupBooking();
        bookingTx.executeWithoutResult(tx->{
            commissions.change(admin,property,0,"10");
            tx.setRollbackOnly();
        });
        assertEquals("15.00",commissions.read(property).rate());
        assertEquals(0,count("select count(*) from notification_event where target_id=? and event_type='COMMISSION_CHANGED'",property));
        race(()->commissions.change(admin,property,0,"20"),()->commissions.change(admin,property,0,"25"));
        var result=commissions.read(property);
        assertEquals(1,result.history().size());
        assertEquals(result.rate(),result.history().getFirst().newRate());
        assertEquals(1,count("select count(*) from notification_event where target_id=? and event_type='COMMISSION_CHANGED'",property));
    }

    @Test void commissionSnapshotAcrossMoveAndNewBooking() throws Exception {
        setupBooking();
        var original=booked(checkout(arrival,2,null));
        var discounted=booked(checkout(arrival.plusWeeks(2),2,offer(1,1,"1000")));
        assertSettlement(discounted,"15.00/9000.00/1350.00/7650.00");
        setCommission(reviewer,Map.of("version",0,"rate","20")).andExpect(status().isOk());
        var plan=movePreviews.preview(buyer,original,arrival.plusWeeks(1));
        moves.confirm(buyer,original,plan.previewId());
        assertEquals(arrival.plusWeeks(1),trips.detail(buyer,original).checkIn());
        assertSettlement(original,"15.00/10000.00/1500.00/8500.00");
        var fresh=booked(checkout(arrival,2,null));
        assertSettlement(fresh,"20.00/10000.00/2000.00/8000.00");
        cancellation.cancel(buyer,fresh,cancellation.preview(buyer,fresh).previewId());
        assertSettlement(fresh,"20.00/0.00/0.00/0.00");
    }

    @Test void commissionBookingRaceAndBoundaryRates() throws Exception {
        setupBooking();
        commissions.change(admin,property,0,"0");
        var first=booked(checkout(arrival,1,null));
        assertSettlement(first,"0.00/5000.00/0.00/5000.00");
        var input=inputFor(checkout(arrival.plusWeeks(1),1,null));
        try(var pool=Executors.newFixedThreadPool(2)) {
            var barrier=new CyclicBarrier(2);
            var creation=pool.submit(()->{
                barrier.await(10,TimeUnit.SECONDS);
                return bookings.create(buyer,UUID.randomUUID(),input);
            });
            var update=pool.submit(()->{
                barrier.await(10,TimeUnit.SECONDS);
                return commissions.change(admin,property,1,"100");
            });
            var id=creation.get(30,TimeUnit.SECONDS);
            assertEquals("100.00",update.get(30,TimeUnit.SECONDS).rate());
            var rate=db.sql("select commission_rate::text from booked_stay where booking_id=?").param(id).query(String.class).single();
            assertSettlement(id,rate.equals("0.00")?"0.00/5000.00/0.00/5000.00":"100.00/5000.00/5000.00/0.00");
        }
        var last=booked(checkout(arrival.plusWeeks(2),1,null));
        assertSettlement(last,"100.00/5000.00/5000.00/0.00");
        assertSettlement(first,"0.00/5000.00/0.00/5000.00");
    }

    @Test void commissionEarlyRefundAndRetention() throws Exception {
        setupBooking();
        reprice(2000);
        var refunded=booked(checkout(arrival,3,null));
        var retained=booked(checkout(arrival.plusWeeks(1),3,null));
        commissions.change(admin,property,0,"100");
        for(var id:List.of(refunded,retained)) {
            var start=trips.detail(buyer,id).checkIn();
            atDesk(start,12,0,0);
            desk.checkIn(owner,property,id,assignment(id,"6720.00"));
            atDesk(start.plusDays(2),11,0,0);
            var plan=departures.preview(owner,property,id);
            var cash=new com.stayinn.booking.Arrivals.DeskPayment("2240.00",com.stayinn.booking.Arrivals.Tender.CASH,null);
            departures.complete(owner,property,id,new com.stayinn.booking.Departures.CheckOut(
                plan.previewId(),id.equals(refunded),id.equals(refunded)?cash:null));
            assertEquals(start.plusDays(2),db.sql("select used_until from booked_stay where booking_id=?")
                .param(id).query(LocalDate.class).single());
        }
        assertSettlement(refunded,"15.00/4000.00/600.00/3400.00");
        assertSettlement(retained,"15.00/6000.00/900.00/5100.00");
        reviewer=signInAgain(admin+"@example.test");
        report("cities",arrival,arrival.plusDays(3)).andExpect(jsonPath("$[0].amounts.commission").value("600.00"))
            .andExpect(jsonPath("$[0].amounts.refunds").value("2240.00")).andExpect(jsonPath("$[0].amounts.refunded").value("2240.00"))
            .andExpect(jsonPath("$[0].amounts.occupiedRevenue").value("4000.00")).andExpect(jsonPath("$[0].amounts.retained").value("0.00"));
        report("cities",arrival.plusWeeks(1),arrival.plusWeeks(2)).andExpect(jsonPath("$[0].amounts.commission").value("900.00"))
            .andExpect(jsonPath("$[0].amounts.occupiedRevenue").value("4000.00")).andExpect(jsonPath("$[0].amounts.retained").value("2000.00"));
    }

    @Autowired javax.sql.DataSource dataSource;

    @Autowired com.stayinn.notification.Outbox outbox;

    @Test void partnerInboxScopesPagesAndReadActionsToOwnedHotels() throws Exception {
        UUID first=create(), second=create();
        bookingTx.executeWithoutResult(tx->{
            outbox.enqueue("PARTNER_APPROVED",owner,"Approved","Account",List.of(owner));
            for(int i=0;i<10;i++) outbox.enqueue("COMMISSION_CHANGED",first,"Updated","Rate",List.of(owner));
        });
        var worker=new com.stayinn.notification.DeliveryWorker(db,mock(org.springframework.mail.MailSender.class),clock,dataSource);
        while(worker.deliverOne()) { }
        String url=root+"notifications", filter="?hotelId="+first;
        var page=mvc.perform(get(url+filter+"&page=1").cookie(partner)).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(11)).andExpect(jsonPath("$.unreadCount").value(11))
            .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].hotelName").value("Seaview"))
            .andReturn().getResponse();
        String message=json.readTree(page.getContentAsString()).path("items").get(0).path("id").asString();
        var other=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        mvc.perform(get(url+filter).cookie(other)).andExpect(status().isNotFound());
        mvc.perform(get(url+filter).cookie(reviewer)).andExpect(status().isForbidden());
        String all=url+"/mark-all-read", one=url+"/"+message+"/mark-read";
        mvc.perform(post(all+filter).cookie(other).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(all+"?hotelId=").cookie(partner).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(post(one+"?hotelId="+second).cookie(partner).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(one+filter).cookie(partner).with(csrf())).andExpect(jsonPath("$.unreadCount").value(10));
        mvc.perform(get(url).cookie(partner)).andExpect(jsonPath("$.unreadCount").value(12));
        mvc.perform(post(all+filter).cookie(partner).with(csrf())).andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(get(url).cookie(partner)).andExpect(jsonPath("$.unreadCount").value(2));
        mvc.perform(get(url+"?hotelId="+second).cookie(partner)).andExpect(jsonPath("$.unreadCount").value(1));
        mvc.perform(post(all).cookie(partner).with(csrf())).andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(get(url+"?hotelId="+second).cookie(partner)).andExpect(jsonPath("$.unreadCount").value(0));
    }

    @Test void bookingNotificationRollbackAndMailRecovery() throws Exception {
        setupBooking();
        var input=inputFor(checkout(arrival,1,null));
        var key=UUID.randomUUID();
        var rolledBack=bookingTx.execute(tx->{
            UUID id=bookings.create(buyer,key,input);
            assertMessages(id,"BOOKING_CONFIRMED",buyer,owner);
            tx.setRollbackOnly();
            return id;
        });
        assertEquals(0,count("select count(*) from notification_event where target_id=?",rolledBack));
        UUID id=bookings.create(buyer,key,input);
        assertEquals(id,bookings.create(buyer,key,input));
        var sender=mock(org.springframework.mail.MailSender.class);
        doThrow(new org.springframework.mail.MailSendException("private detail"))
            .when(sender).send(argThat((org.springframework.mail.SimpleMailMessage m)->m.getTo()[0].equals(buyer+"@example.test")));
        var worker=new com.stayinn.notification.DeliveryWorker(db,sender,clock,dataSource);
        while(worker.deliverOne()) { }
        assertEquals("CONFIRMED",trips.detail(buyer,id).state());
        assertEquals(1,count("select count(*) from inbox_message where recipient=?",buyer));
        mvc.perform(get(root+"notifications").cookie(customer))
            .andExpect(jsonPath("$.items[0].destination").value("/my-trips/"+id));
        mvc.perform(get(root+"notifications?hotelId="+property).cookie(partner))
            .andExpect(jsonPath("$.items[?(@.destination == '/partner/hotels/"+property+"/front-desk')]").isNotEmpty());
        assertEquals(1,count("select count(*) from notification_delivery where recipient=? and last_error='MailSendException' and attempts=1",buyer));
        reset(sender);
        time=Clock.offset(time,Duration.ofMinutes(1));
        while(worker.deliverOne()) { }
        assertEquals(1,count("select count(*) from notification_delivery where recipient=? and channel='EMAIL' and attempts=2 and last_error is null and status='SENT'",buyer));
        assertEquals(1,count("select count(*) from inbox_message where recipient=?",buyer));
    }

    @Test void bookingConcurrentReplayZeroAndCommission() throws Exception {
        setupBooking();
        var code=offer(1,1,"1000000");
        var body=checkout(arrival,4,code);
        var key=UUID.randomUUID();
        var input=inputFor(body);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var barrier=new CyclicBarrier(2);
            Callable<UUID> submit=()->{barrier.await(10,TimeUnit.SECONDS);return bookings.create(buyer,key,input);};
            var results=pool.invokeAll(List.of(submit,submit));
            var id=results.getFirst().get();
            assertEquals(id,results.getLast().get());
            assertSettlement(id,"15.00/0.00/0.00/0.00");
            reserve(customer,key,body).andExpect(status().isCreated()).andExpect(jsonPath("$.amountDue").value("0.00"));
            assertEquals(1,count("select count(*) from booking_payment where amount=0 and outcome='SUCCESS' and booking_id=?",id));
            assertMessages(id,"PAYMENT_SUCCESS",buyer);
            assertMessages(id,"BOOKING_CONFIRMED",buyer,owner);
            assertEquals(1,count("select count(*) from coupon_use where booking_id=?",id));
            assertEquals(1,count("select count(*) from booking_history where booking_id=?",id));
            assertEquals(4,count("select sum(sold) from nightly_inventory where type_id=?",unit));
            body.put("requests","changed");
            reserve(customer,key,body).andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
        }
        commissions.change(admin,property,0,"10");
        var next=booked(checkout(arrival.plusWeeks(1),2,offer(2,1,"1000")));
        assertEquals("900.00/8100.00",db.sql("select commission||'/'||payout from booked_stay where booking_id=?")
            .param(next).query(String.class).single());
    }

    @Autowired com.stayinn.booking.Cancellation cancellation;
    @Autowired com.stayinn.booking.NoShows noShows;

    @Test void bookingCancelPreviewReplayAndCouponRetention() throws Exception {
        setupBooking();
        var code=offer(1,1,"1000");
        var id=booked(checkout(arrival,2,code));
        var path="bookings/"+id;
        var other=login(UUID.randomUUID(),"GUEST","ACTIVE");
        mvc.perform(get(root+path+"/cancellation-preview").cookie(other)).andExpect(status().isNotFound());
        var preview=mvc.perform(get(root+path+"/cancellation-preview").cookie(customer))
            .andExpect(jsonPath("$.refund").value("0.00")).andExpect(jsonPath("$.amountDue").value("0.00"))
            .andReturn().getResponse();
        String token=json.readTree(preview.getContentAsString()).get("previewId").asString();
        change(customer,path+"/cancel",Map.of("previewId",token,"consent",false)).andExpect(status().isBadRequest());
        var stale=cancellation.preview(buyer,id);
        db.sql("update cancellation_preview set expires_at=now() where id=?").param(stale.previewId()).update();
        assertEquals("PREVIEW_STALE",assertThrows(AuthFailure.class,()->cancellation.cancel(buyer,id,stale.previewId())).getMessage());
        for(int i=0;i<2;i++)
            change(customer,path+"/cancel",Map.of("previewId",token,"consent",true)).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CANCELLED")).andExpect(jsonPath("$.amountDue").value("0.00"));
        assertEquals(0,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        assertEquals(1,count("select count(*) from coupon_use where state='CONSUMED' and booking_id=?",id));
        assertEquals(2,count("select count(*) from booking_history where booking_id=?",id));
        assertEquals(1,trips.list(buyer,"OTHERS","",0).totalElements());
        assertEquals(0,trips.list(buyer,"UPCOMING","",0).totalElements());
    }

    @Test void bookingUnpaidWeekendNoShow() throws Exception {
        var zone=ZoneId.of("Asia/Kolkata");
        var friday=arrival.plusDays(4);
        time=Clock.fixed(friday.minusDays(2).atTime(12,0).atZone(zone).toInstant(),zone);
        setupBooking();
        db.sql("update room_type set base_price=6000 where id=?").param(unit).update();
        for(long i=1;i<10;i++) inventory.room(owner,property,null,new RoomEdit(i,unit,"10"+i,null,true));
        // AC-NSH-02 starts with 9, 8 and 4 of ten rooms sold on successive nights.
        int[] sold={9,8,4};
        for(int i=0;i<sold.length;i++)
            db.sql("update nightly_inventory set sold=? where type_id=? and stay_date=?")
                .params(sold[i],unit,friday.plusDays(i)).update();
        var code=UUID.randomUUID().toString().substring(0,12);
        coupons.create(admin,code,new com.stayinn.coupon.CouponTerms(
            com.stayinn.coupon.CouponTerms.Kind.PERCENT,"5","1500",null,null,null,null,1,1),true);
        var id=booked(checkout(friday,3,code));
        assertEquals("22688.28",trips.detail(buyer,id).amountDue());
        time=Clock.fixed(friday.atTime(23,59).atZone(zone).toInstant(),zone);
        cancellation.noShow(buyer,id);
        time=Clock.offset(time,Duration.ofMinutes(2));
        cancellation.noShow(buyer,id);
        var trip=trips.detail(buyer,id);
        assertEquals("NO_SHOW",trip.state());
        assertEquals("9281.88",trip.amountDue());
        assertSettlement(id,"15.00/7866.00/1179.90/6686.10");
        reviewer=signInAgain(admin+"@example.test");
        report("summary",friday,friday.plusDays(1)).andExpect(jsonPath("$.amounts.revenue").value("7866.00"))
            .andExpect(jsonPath("$.amounts.receivable").value("9281.88")).andExpect(jsonPath("$.amounts.gst").value("1415.88"))
            .andExpect(jsonPath("$.amounts.occupiedRevenue").value("0.00")).andExpect(jsonPath("$.amounts.retained").value("7866.00"))
            .andExpect(jsonPath("$.amounts.commission").value("1179.90")).andExpect(jsonPath("$.amounts.payout").value("6686.10"));
        desk.debt(owner,property,id,tripVersion(id),new com.stayinn.booking.Arrivals.DeskPayment(
            "9281.88",com.stayinn.booking.Arrivals.Tender.CASH,null));
        report("cities",friday,friday.plusDays(1)).andExpect(jsonPath("$[0].amounts.revenue").value("7866.00"))
            .andExpect(jsonPath("$[0].amounts.receivable").value("0.00"));
        assertEquals(List.of(10,8,4),db.sql("""
            select sold from nightly_inventory where type_id=? and stay_date between ? and ? order by stay_date
            """).params(unit,friday,friday.plusDays(2)).query(Integer.class).list());
        assertEquals(0,count("select count(*) from booking_payment where booking_id=?",id));
        assertEquals(1,count("select count(*) from coupon_use where booking_id=? and state='CONSUMED'",id));
        assertEquals(1,count("select count(*) from booking_history where booking_id=? and actor_type='SYSTEM'",id));
    }


    @Test void missedArrivalBatchWithTiedDeadlines() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,1,null));
        // Leave processed rows visible like a failed settlement. Each key still gets one attempt.
        var handler=mock(com.stayinn.booking.Cancellation.class);
        var worker=new com.stayinn.booking.NoShows(db,clock,handler);
        bookingTx.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            var ids=db.sql("""
                insert into booking(id,guest_id,reference,creation_key,request_body)
                select gen_random_uuid(),guest_id,reference||'-'||n,gen_random_uuid(),request_body
                from booking cross join generate_series(1,101) n where id=? returning id
                """).param(id).query(UUID.class).list();
            db.sql("""
                insert into booked_stay
                select (jsonb_populate_record(null::booked_stay,to_jsonb(s) ||
                    jsonb_build_object('booking_id',b.id,'no_show_at',cast(:deadline as timestamptz)))).*
                from booked_stay s cross join booking b where s.booking_id=:id and b.id in (:ids)
                """).param("deadline",java.sql.Timestamp.from(time.instant())).param("id",id).param("ids",ids).update();
            worker.sweep();
            assertEquals(101,ids.size());
            for(var key:ids) verify(handler).noShow(buyer,key);
        });
    }

    void simultaneousSweeps() throws Exception {
        var start=new CyclicBarrier(2);
        Callable<Void> task=()->{
            start.await(10,TimeUnit.SECONDS);
            noShows.sweep();
            return null;
        };
        try(var pool=Executors.newFixedThreadPool(2)) {
            var first=pool.submit(task);
            var second=pool.submit(task);
            first.get(60,TimeUnit.SECONDS);
            second.get(60,TimeUnit.SECONDS);
        }
    }

    void assertMissedOnce(UUID id) {
        assertEquals("NO_SHOW",trips.detail(buyer,id).state());
        assertEquals(1,count("""
            select count(*) from booking_history where booking_id=? and actor_type='SYSTEM' and actor_id is null
                and previous_state='CONFIRMED' and next_state='NO_SHOW' and trigger_name='ARRIVAL_CUTOFF'
            """,id));
        assertEquals(1,count("select count(*) from notification_event where target_id=? and event_type='BOOKING_NO_SHOW'",id));
        assertMessages(id,"BOOKING_NO_SHOW",buyer,owner);
        assertEquals(0,count("select count(*) from room_commitment where booking_id=? and (fixed or released_at is null)",id));
    }

    @Test void missedArrivalCheckInWinsBeforeCutoff() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,2,null));
        atDesk(arrival,23,58,59);
        var request=assignment(id,"11200.00");
        desk.checkIn(owner,property,id,request);
        time=Clock.offset(time,Duration.ofSeconds(1));
        simultaneousSweeps();
        assertEquals("CHECKED_IN",trips.detail(buyer,id).state());
        assertEquals(2,soldNights());
        assertEquals(1,count("select count(*) from desk_receipt where booking_id=?",id));
        assertEquals(0,count("select count(*) from booking_history where booking_id=? and next_state='NO_SHOW'",id));
    }

    @Test void missedArrivalRaceAtCutoffAndDebt() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,3,null));
        atDesk(arrival,23,58,59);
        var request=assignment(id,"16800.00");
        time=Clock.offset(time,Duration.ofSeconds(1));
        var url=root+"hotels/"+property+"/front-desk";
        mvc.perform(get(url).cookie(partner)).andExpect(jsonPath("$.items[0].awaitingSweep").value(true))
            .andExpect(jsonPath("$.counts.BALANCES").value(0));
        assertThrows(AuthFailure.class,()->desk.checkIn(owner,property,id,request));
        race(()->desk.checkIn(owner,property,id,request),noShows::sweep);
        time=Clock.offset(time,Duration.ofMinutes(2));
        simultaneousSweeps();
        assertMissedOnce(id);
        assertEquals(1,soldNights());
        assertEquals(0,count("select count(*) from desk_receipt where booking_id=?",id));
        var reference=trips.detail(buyer,id).bookingReference();
        for(String search:List.of("guest one",reference)) {
            mvc.perform(get(url).param("queue","NO_SHOWS").param("search",search).cookie(partner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.counts.NO_SHOWS").value(1))
                .andExpect(jsonPath("$.items[0].retainedCharge").value("5600.00"))
                .andExpect(jsonPath("$.items[0].due").value("5600.00"));
        }
        var stranger=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        mvc.perform(get(url).param("queue","NO_SHOWS").cookie(stranger)).andExpect(status().isNotFound());
        var tender=new com.stayinn.booking.Arrivals.DeskPayment("5600.00",com.stayinn.booking.Arrivals.Tender.CASH,null);
        int version=tripVersion(id);
        race(()->desk.debt(owner,property,id,version,tender),()->desk.debt(owner,property,id,version,tender));
        noShows.sweep();
        mvc.perform(get(url).param("queue","NO_SHOWS").cookie(partner))
            .andExpect(jsonPath("$.counts.BALANCES").value(0)).andExpect(jsonPath("$.items[0].due").value("0.00"));
        assertEquals("5600.00",trips.detail(buyer,id).collected());
        assertMissedOnce(id);
    }

    @Test void missedArrivalOneNightPrepaid() throws Exception {
        var id=paidStay(1);
        atDesk(arrival.plusDays(1),0,10,0);
        simultaneousSweeps();
        assertMissedOnce(id);
        assertEquals("5600.00",trips.detail(buyer,id).retainedCharge());
        assertEquals("0.00",trips.detail(buyer,id).refundCommitted());
        assertEquals(1,soldNights());
    }

    @Test void missedArrivalTwoRoomDeskAfterMidnight() throws Exception {
        setupBooking();
        inventory.room(owner,property,null,new RoomEdit(1L,unit,"201",null,true));
        var id=bookPair();
        atDesk(arrival.plusDays(1),0,5,0);
        simultaneousSweeps();
        assertMissedOnce(id);
        assertEquals("11200.00",trips.detail(buyer,id).amountDue());
        assertEquals("0.00",trips.detail(buyer,id).refunded());
        assertEquals(2,soldNights());
    }

    @Test void bookingNoShowSweepAndCutoff() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,3,null));
        var preview=cancellation.preview(buyer,id);
        cancellation.noShow(buyer,id);
        assertEquals("CONFIRMED",trips.detail(buyer,id).state());
        db.sql("update booked_stay set no_show_at=now()-interval '1 day' where booking_id=?").param(id).update();
        assertFalse(trips.detail(buyer,id).canCancel());
        assertEquals("INVALID_TRANSITION",assertThrows(AuthFailure.class,()->cancellation.cancel(buyer,id,preview.previewId())).getMessage());
        noShows.sweep();
        noShows.sweep();
        assertEquals("NO_SHOW",trips.detail(buyer,id).state());
        assertEquals("5600.00",trips.detail(buyer,id).amountDue());
        assertEquals(1,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        assertEquals(1,count("select count(*) from booking_history where actor_type='SYSTEM' and booking_id=?",id));
        assertEquals(1,count("select count(*) from notification_event where event_type='BOOKING_NO_SHOW' and target_id=?",id));
    }

    @Test void bookingAllTripGroupsAndZeroCancellation() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,4,offer(1,1,"999999")));
        var preview=cancellation.preview(buyer,id);
        assertEquals("0.00",preview.amountDue());
        cancellation.cancel(buyer,id,preview.previewId());
        assertEquals(0,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        var groups=Map.of("PENDING_PAYMENT","PENDING","CONFIRMED","UPCOMING","CHECKED_IN","ACTIVE",
            "CHECKED_OUT","PAST","CANCELLED","OTHERS","EXPIRED","OTHERS","NO_SHOW","OTHERS");
        for(var entry:groups.entrySet()){
            db.sql("update booked_stay set state=?,method='ONLINE',expires_at=created_at+interval '10 minutes' where booking_id=?").params(entry.getKey(),id).update();
            for(String group:new HashSet<>(groups.values()))
                assertEquals(group.equals(entry.getValue())?1:0,trips.list(buyer,group,"",0).totalElements());
            if(entry.getKey().equals("CHECKED_IN")) assertThrows(AuthFailure.class,()->cancellation.preview(buyer,id));
        }
    }

    @Test void bookingFourRoomsThirtyNightsAndDates() throws Exception {
        setupBooking();
        for(int i=1;i<=3;i++) inventory.room(owner,property,null,new RoomEdit((long)i,unit,"10"+i,null,true));
        var today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
        var rooms=List.of(Map.of("roomTypeId",unit,"adults",5,"children",0),
            Map.of("roomTypeId",unit,"adults",4,"children",4),Map.of("roomTypeId",unit,"adults",6,"children",2),
            Map.of("roomTypeId",unit,"adults",1,"children",0));
        var stay=Map.of("checkIn",today.plusDays(150),"checkOut",today.plusDays(180),"rooms",rooms);
        var code=offer(1,1,"9999999");
        var preview=change(customer,"coupon-previews",Map.of("hotelId",property,"code",code,"stay",stay))
            .andExpect(status().isOk()).andReturn().getResponse();
        var body=checkout(arrival,1,null);
        body.put("quoteId",json.readTree(preview.getContentAsString()).get("quote").get("quoteId").asString());
        body.put("method","ZERO_DUE");
        body.put("coupon",code);
        for(var dates:List.of(new int[]{-1,1},new int[]{151,181},new int[]{1,32},new int[]{2,2})){
            body.put("stay",Map.of("checkIn",today.plusDays(dates[0]),"checkOut",today.plusDays(dates[1]),"rooms",rooms));
            reserve(customer,UUID.randomUUID(),body).andExpect(status().isBadRequest());
        }
        body.put("stay",Map.of("checkIn",today.plusDays(150),"checkOut",today.plusDays(180),
            "rooms",Collections.nCopies(5,rooms.getFirst())));
        reserve(customer,UUID.randomUUID(),body).andExpect(status().isBadRequest());
        body.put("stay",stay);
        var id=booked(body);
        assertEquals(4,count("select count(distinct room_id) from room_commitment where booking_id=?",id));
        assertEquals(120,count("select sum(sold) from nightly_inventory where type_id=?",unit));
        var saved=trips.detail(buyer,id);
        var cover=db.sql("select id from property_image where hotel_id=? and type_id is null order by position limit 1")
            .param(property).query(UUID.class).single();
        assertEquals(cover,saved.cover());
        assertEquals(cover,trips.list(buyer,"UPCOMING","",0).items().getFirst().cover());
        db.sql("update hotel set status='SUSPENDED' where id=?").param(property).update();
        assertNull(trips.detail(buyer,id).cover());
        db.sql("update room_type set base_price=999 where id=?").param(unit).update();
        assertEquals(saved.quote(),trips.detail(buyer,id).quote());
    }

    @Autowired org.springframework.context.ApplicationContext context;
    @Autowired org.springframework.transaction.support.TransactionTemplate bookingTx;

    @Test void bookingCancellationTimeBoundaries() throws Exception {
        setupBooking();
        var id=booked(checkout(arrival,2,null));
        var zone=ZoneId.of("Asia/Kolkata");
        var noon=arrival.atTime(12,0).atZone(zone).toInstant();
        var cutoff=arrival.atTime(23,59).atZone(zone).toInstant();
        var clock=mock(Clock.class);
        var service=new com.stayinn.booking.Cancellation(db,clock,context.getBean(com.stayinn.booking.DateMoves.class),
            context.getBean(com.stayinn.booking.Refunds.class),context.getBean(com.stayinn.booking.PaymentHolds.class),
            context.getBean(com.stayinn.booking.BookingInventory.class),context,json);
        bookingTx.executeWithoutResult(tx->{
            when(clock.instant()).thenReturn(noon.minusSeconds(86401));
            var free=service.preview(buyer,id);
            assertEquals("0.00",free.retained());
            when(clock.instant()).thenReturn(noon.minusSeconds(86400));
            assertEquals("PREVIEW_STALE",assertThrows(AuthFailure.class,()->service.cancel(buyer,id,free.previewId())).getMessage());
            assertEquals("5600.00",service.preview(buyer,id).amountDue());
            when(clock.instant()).thenReturn(cutoff.minusSeconds(1));
            var late=service.preview(buyer,id);
            when(clock.instant()).thenReturn(cutoff);
            assertEquals("INVALID_TRANSITION",assertThrows(AuthFailure.class,()->service.cancel(buyer,id,late.previewId())).getMessage());
            when(clock.instant()).thenReturn(cutoff.minusSeconds(1));
            service.cancel(buyer,id,late.previewId());
        });
        assertEquals("5600.00",trips.detail(buyer,id).amountDue());
        assertSettlement(id,"15.00/5000.00/750.00/4250.00");
        report("cities",arrival,arrival.plusDays(1)).andExpect(jsonPath("$[0].amounts.retained").value("5000.00"))
            .andExpect(jsonPath("$[0].amounts.occupiedRevenue").value("0.00"));
        assertEquals(0,count("select sum(sold) from nightly_inventory where type_id=?",unit));
    }

    @Test void exactRoomQuoteRepricesWithoutHolds() throws Exception {
        var h=approved();
        var type=db.sql("select id from room_type where hotel_id=?").param(h).query(UUID.class).single();
        var date=arrival.plusDays(4);
        db.sql("update room_type set base_price=3000 where id=?").param(type).update();
        db.sql("update nightly_inventory set total=10,sold=9 where type_id=? and stay_date=?").params(type,date).update();
        db.sql("insert into price_override values (?,?,3500)").params(type,date).update();
        var path=root+"hotels/"+h+"/quotes";
        var body=json.writeValueAsString(Map.of("checkIn",date,"checkOut",date.plusDays(1),
            "rooms",List.of(Map.of("roomTypeId",type,"adults",2,"children",0))));
        mvc.perform(post(path).contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(body))
            .andExpect(status().isOk()).andExpect(jsonPath("$.quoteId").exists())
            .andExpect(jsonPath("$.rooms[0].nights[0].base").value("3000.00"))
            .andExpect(jsonPath("$.rooms[0].nights[0].override").value("3500.00"))
            .andExpect(jsonPath("$.rooms[0].nights[0].weekend").value("700.00"))
            .andExpect(jsonPath("$.rooms[0].nights[0].surcharge").value("630.00"))
            .andExpect(jsonPath("$.rooms[0].nights[0].subtotal").value("4830.00"))
            .andExpect(jsonPath("$.gst").value("579.60")).andExpect(jsonPath("$.totalPrice").value("5409.60"));
        for (int rate:List.of(4000,3000)) {
            db.sql("update price_override set price=? where type_id=?").params(rate,type).update();
            mvc.perform(post(path).with(csrf()).contentType("application/json").content(body))
                .andExpect(jsonPath("$.totalPrice").value(rate==4000?"6182.40":"4636.80"));
        }
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(body.replace("\"adults\":2","\"adults\":2.5")))
            .andExpect(status().isBadRequest());
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(body.replace(type.toString(),UUID.randomUUID().toString())))
            .andExpect(status().isConflict());
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(body.replace("\"rooms\"","\"price\":1,\"rooms\"")))
            .andExpect(status().isBadRequest());
        assertEquals(0,count("select count(*) from room_commitment where type_id=?",type));
        assertEquals(0,count("select sum(held) from nightly_inventory where type_id=?",type));
        db.sql("update nightly_inventory set held=1 where type_id=? and stay_date=?").params(type,date).update();
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(body))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ROOMS_UNAVAILABLE"));
    }

    @Test void liveSearchTotalsAndAmenities() throws Exception {
        var spa=amenities.create(admin,new NewAmenity("Spa "+admin,Scope.ROOM_TYPE)).id();
        var standard=new UnitType("Standard","View","3000",3,2,2,List.of(),List.of(),
            List.of(new RoomNumber("1",null),new RoomNumber("2",null)));
        var deluxe=new UnitType("Deluxe","View","4500",3,2,2,List.of(spa),List.of(),
            List.of(new RoomNumber("3",null),new RoomNumber("4",null)));
        UUID h=submissions.submit(owner,null,input(List.of("upload:0"),List.of(standard,deluxe),null),List.of(photo())).hotelId();
        mvc.perform(search("2,0")).andExpect(jsonPath("$.totalElements").value(0));
        reviews.decide(admin,h,0,null);
        var type=db.sql("select id from room_type where hotel_id=? and name='Standard'").param(h).query(UUID.class).single();
        mvc.perform(search("2,0","0,2").param("amenityIds",shared.toString()).param("minPrice","13440.00"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].totalPrice").value("13440.00"))
            .andExpect(jsonPath("$.items[0].gst").value("1440.00")).andExpect(jsonPath("$.items[0].address").value("Bay Road"))
            .andExpect(jsonPath("$.items[0].cover").exists()).andExpect(jsonPath("$.items[0].reviewCount").value(0))
            .andExpect(jsonPath("$.items[0].ownerId").doesNotExist());
        mvc.perform(search("3,0","1,0")).andExpect(jsonPath("$.totalElements").value(0));
        db.sql("update nightly_inventory set held=1 where type_id=? and stay_date=?").params(type,arrival.plusDays(1)).update();
        mvc.perform(search("2,0","1,0")).andExpect(jsonPath("$.items[0].totalPrice").value("16800.00"))
            .andExpect(jsonPath("$.items[0].gst").value("1800.00"))
            .andExpect(jsonPath("$.items[0].recommendation[1].name").value("Standard"));
        mvc.perform(search("2,0","1,0").param("amenityIds",spa.toString()))
            .andExpect(jsonPath("$.items[0].totalPrice").value("20160.00"));
        mvc.perform(search("2,0","1,0").param("amenityIds",spa.toString()).param("maxPrice","20000"))
            .andExpect(jsonPath("$.totalElements").value(0));
        assertEquals(0,count("select count(*) from room_commitment where type_id=?",type));
        db.sql("insert into price_override values (?,?,4000)").params(type,arrival).update();
        mvc.perform(search("2,0")).andExpect(jsonPath("$.items[0].totalPrice").value("7840.00"));
        db.sql("update hotel set status='SUSPENDED' where id=?").param(h).update();
        mvc.perform(search("2,0")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test void searchBoundariesAndContinuity() throws Exception {
        var h=approved();
        var type=db.sql("select id from room_type where hotel_id=?").param(h).query(UUID.class).single();
        mvc.perform(get(root+"hotels")).andExpect(status().isBadRequest());
        for(String room:List.of("1","0,2","-1,1","0,0","a,b"))
            mvc.perform(search(room)).andExpect(status().isBadRequest());
        for(String room:List.of("5,0","4,4","6,2")) mvc.perform(search(room)).andExpect(jsonPath("$.totalElements").value(1));
        for(String room:List.of("5,4","2,5")) mvc.perform(search(room)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(search("1,0").param("minRating","4")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(search("1,0").param("maxPrice","1.001")).andExpect(status().isBadRequest());
        mvc.perform(search("1,0").param("sort","name,asc")).andExpect(status().isBadRequest());
        mvc.perform(search("1,0").param("minPrice","2").param("maxPrice","1")).andExpect(status().isBadRequest());
        db.sql("update room_type set max_adults=4 where id=?").param(type).update();
        mvc.perform(search("5,0")).andExpect(jsonPath("$.totalElements").value(0));
        db.sql("insert into physical_room(id,hotel_id,type_id,number) values (?,?,?,'002')")
            .params(UUID.randomUUID(),h,type).update();
        db.sql("update nightly_inventory set total=2,blocked=1 where type_id=?").param(type).update();
        int offset=0;
        for(var room:db.sql("select id from physical_room where type_id=?").param(type).query(UUID.class).list()) {
            var start=arrival.plusDays(offset++);
            db.sql("insert into room_block(id,room_id,starts,ends,reason,actor_id,created_at) values (?,?,?,?,'repair',?,now())")
                .params(UUID.randomUUID(),room,start,start.plusDays(1),owner).update();
        }
        mvc.perform(search("2,0")).andExpect(jsonPath("$.totalElements").value(0));
    }

    TypeEdit managed(long version,String name,int adults,List<String> refs) {
        return new TypeEdit(version,name,"View","8900.55",8,adults,4,true,List.of(shared),refs);
    }

    ResultActions writeType(String path,TypeEdit edit,MockMultipartFile... files) throws Exception {
        var method=path.startsWith("hotels") ? org.springframework.http.HttpMethod.POST : org.springframework.http.HttpMethod.PATCH;
        var req=multipart(method,root+path).file(new MockMultipartFile("metadata","metadata.json",
            "application/json",json.writeValueAsBytes(edit)));
        for (var file:files) req.file(file);
        return mvc.perform(req.cookie(partner).with(csrf()));
    }

    @Test void manageTypesNumbersAndSnapshots() throws Exception {
        var h=approved();
        String path="hotels/"+h;
        var suite=inventory.types(owner,h).items().getFirst();
        var room=inventory.rooms(owner,h).items().getFirst();
        writeType(path+"/room-types",managed(1,"Deluxe",8,List.of("upload:0","upload:1")),photo(),photo())
            .andExpect(status().isNoContent());
        writeType(path+"/room-types",managed(2," deluxe ",8,List.of())).andExpect(status().isConflict());
        writeType(path+"/room-types",managed(2,"Standard",8,List.of())).andExpect(status().isNoContent());
        var deluxe=inventory.types(owner,h).items().getFirst();
        assertEquals(0,deluxe.count());
        assertNotEquals(deluxe.images().getFirst(),deluxe.images().getLast());
        assertEquals(180,count("select count(*) from nightly_inventory where type_id=? and total=0",deluxe.id()));
        writeType("room-types/"+suite.id(),managed(3,"Suite",8,deluxe.images())).andExpect(status().isBadRequest());
        var retained=deluxe.images().getLast();
        writeType("room-types/"+deluxe.id(),managed(3,"Deluxe",4,List.of(retained))).andExpect(status().isNoContent());
        mvc.perform(get(root+"images/"+deluxe.images().getFirst())).andExpect(status().isNotFound());
        mvc.perform(get(root+"images/"+retained)).andExpect(status().isOk());
        change(partner,path+"/rooms",new RoomEdit(4L,deluxe.id(),"001","G",true)).andExpect(status().isConflict());
        change(partner,path+"/rooms",new RoomEdit(4L,deluxe.id(),"A-01","G",true)).andExpect(status().isNoContent());
        change(partner,path+"/rooms",new RoomEdit(5L,suite.id(),"a-01","1",true)).andExpect(status().isConflict());
        mvc.perform(patch(root+"rooms/"+room.id()).cookie(partner).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(new RoomEdit(5L,deluxe.id(),"001","G",true)))).andExpect(status().isNoContent());
        mvc.perform(get(root+path+"/room-types").cookie(partner)).andExpect(jsonPath("$.items[0].count").value(2))
            .andExpect(jsonPath("$.items[2].count").value(0));
        mvc.perform(get(root+path+"/rooms").cookie(partner)).andExpect(jsonPath("$.items[0].number").value("001"));
        assertEquals(180,count("select count(*) from nightly_inventory where type_id=? and total=2",deluxe.id()));
        assertEquals(180,count("select count(*) from nightly_inventory where type_id=? and total=0",suite.id()));
        assertEquals(5,count("select count(*) from inventory_history where hotel_id=?",h));
        assertEquals(1,count("select count(*) from hotel_history where hotel_id=? and version=1 and snapshot->'types'->0->>'name'='Suite'",h));
        var listing=reviews.detail(owner,false,h).listing();
        assertEquals(2,listing.types().getFirst().rooms().size());
        controls.edit(owner,h,new HotelControls.HotelPatch(6L,"Edited",List.of(),listing.images()),List.of());
        assertEquals(List.of(retained),reviews.detail(owner,false,h).listing().types().getFirst().images());
        controls.suspend(admin,h,new HotelControls.Suspension(7L,"Repairs"));
        inventory.room(owner,h,room.id(),new RoomEdit(8L,deluxe.id(),"001",null,false));
        assertEquals("Repairs",reviews.detail(owner,false,h).hotel().reason());
        change(partner,path+"/rooms",new RoomEdit(9L,suite.id(),"001",null,true)).andExpect(status().isConflict());
        controls.reactivate(admin,h,new HotelControls.Reactivation(9L,null));
        inventory.room(owner,h,room.id(),new RoomEdit(10L,suite.id(),"002",null,true));
        assertEquals(1,inventory.types(owner,h).items().getLast().count());
    }

    @Test void inventoryAccessAndValidation() throws Exception {
        UUID pending=create(),h=approved();
        var type=inventory.types(owner,h).items().getFirst();
        String path="hotels/"+h+"/rooms";
        var edit=new RoomEdit(1L,type.id(),"017",null,true);
        for (var user:List.of(reviewer,login(UUID.randomUUID(),"GUEST","ACTIVE"),login(UUID.randomUUID(),"PARTNER","PENDING_APPROVAL"))) {
            change(user,path,edit).andExpect(status().isForbidden());
            mvc.perform(get(root+path).cookie(user)).andExpect(status().isForbidden());
        }
        var other=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        change(other,path,edit).andExpect(status().isNotFound());
        mvc.perform(get(root+"hotels/"+pending+"/rooms").cookie(partner)).andExpect(status().isConflict());
        mvc.perform(post(root+path).cookie(partner)).andExpect(status().isForbidden());
        change(partner,path,new RoomEdit(1L,UUID.randomUUID(),"002",null,true)).andExpect(status().isNotFound());
        change(partner,path,new RoomEdit(1L,type.id(),"A!!",null,true)).andExpect(status().isBadRequest());
        change(partner,path,Map.of("version",1,"typeId",type.id(),"number","002","active",true,"count",8))
            .andExpect(status().isBadRequest());
        String url="room-types/"+type.id();
        writeType(url,managed(1,"Suite",9,List.of())).andExpect(status().isBadRequest());
        writeType(url,new TypeEdit(1L,"Suite","View","0.01",2,2,2,true,List.of(UUID.randomUUID()),List.of()))
            .andExpect(status().isConflict());
        writeType(url,managed(1,"Suite",8,Collections.nCopies(6,"upload:0"))).andExpect(status().isBadRequest());
        writeType(url,managed(1,"Suite",8,List.of("upload:0")),new MockMultipartFile("files","bad.png","image/png",jpeg))
            .andExpect(status().isBadRequest());
        assertEquals(1,inventory.types(owner,h).version());
        assertEquals("7500.10",inventory.types(owner,h).items().getFirst().price());
    }

    @Test void protectCommitmentsAndReallocate() {
        var h=approved();
        var first=inventory.rooms(owner,h).items().getFirst();
        UUID type=first.typeId();
        var start=LocalDate.now(ZoneId.of("Asia/Kolkata"));
        db.sql("insert into nightly_inventory(type_id,stay_date,total) values (?,?,7)").params(type,start.minusDays(1)).update();
        db.sql("""
            insert into room_commitment(id,type_id,room_id,arrival,departure,adults,children,snapshot)
            values (?,?,?,?,?,5,2,'{"price":"7500.10"}')
            """).params(UUID.randomUUID(),type,first.id(),start,start.plusDays(2)).update();
        db.sql("update nightly_inventory set sold=1 where type_id=? and stay_date>=? and stay_date<?")
            .params(type,start,start.plusDays(2)).update();
        for (var edit:List.of(managed(1,"Suite",4,List.of()),
            new TypeEdit(1L,"Suite","View","1",6,6,4,true,List.of(),List.of()),
            new TypeEdit(1L,"Suite","View","1",8,8,1,true,List.of(),List.of()),
            new TypeEdit(1L,"Suite","View","1",8,8,4,false,List.of(),List.of())))
            assertThrows(AuthFailure.class,()->inventory.type(owner,h,type,edit,List.of()));
        assertThrows(AuthFailure.class,()->inventory.room(owner,h,first.id(),new RoomEdit(1L,type,"001",null,false)));
        inventory.type(owner,h,null,managed(1,"Deluxe",8,List.of()),List.of());
        var other=inventory.types(owner,h).items().getFirst().id();
        assertThrows(AuthFailure.class,()->inventory.room(owner,h,first.id(),new RoomEdit(2L,other,"001",null,true)));
        inventory.room(owner,h,null,new RoomEdit(2L,type,"002",null,true));
        db.sql("update room_commitment set fixed=true where type_id=?").param(type).update();
        assertThrows(AuthFailure.class,()->inventory.room(owner,h,first.id(),new RoomEdit(3L,type,"001",null,false)));
        db.sql("update room_commitment set fixed=false where type_id=?").param(type).update();
        inventory.room(owner,h,first.id(),new RoomEdit(3L,other,"001",null,true));
        assertEquals(1,count("select count(*) from room_commitment where type_id=? and snapshot->>'price'='7500.10' and room_id in (select id from physical_room where number='002')",type));
        assertEquals(1,count("select count(*) from nightly_inventory where type_id=? and total=7",type));
        assertEquals(3,count("select count(*) from inventory_history where hotel_id=?",h));
    }

    @Test void competingTransfersAndReductions() throws Exception {
        var h=approved();
        var room=inventory.rooms(owner,h).items().getFirst();
        inventory.type(owner,h,null,managed(1,"Double",8,List.of()),List.of());
        inventory.type(owner,h,null,managed(2,"King",8,List.of()),List.of());
        var types=inventory.types(owner,h).items();
        race(()->inventory.room(owner,h,room.id(),new RoomEdit(3L,types.get(0).id(),"001",null,true)),
            ()->inventory.room(owner,h,room.id(),new RoomEdit(3L,types.get(1).id(),"001",null,true)));
        var target=inventory.rooms(owner,h).items().getFirst().typeId();
        assertNotEquals(room.typeId(),target);
        assertEquals(180,count("select count(*) from nightly_inventory where type_id=? and total=1",target));
        race(()->inventory.type(owner,h,target,managed(4,"New",3,List.of()),List.of()),
            ()->inventory.type(owner,h,target,managed(4,"Other",4,List.of()),List.of()));
        assertEquals(4,count("select count(*) from inventory_history where hotel_id=?",h));
    }

    @Test void holdDeadlineAndConcurrentInventory() throws Exception {
        var h=approved();
        var r=inventory.rooms(owner,h).items().getFirst();
        var date=LocalDate.now(ZoneId.of("Asia/Kolkata"));
        db.sql("""
            insert into room_commitment(id,type_id,room_id,arrival,departure,adults,children,snapshot,hold_until)
            values (?,?,?,?,?,1,0,'{}',now()+interval '10 minutes')
            """).params(UUID.randomUUID(),r.typeId(),r.id(),date,date.plusDays(1)).update();
        db.sql("update nightly_inventory set held=1 where type_id=? and stay_date=?").params(r.typeId(),date).update();
        var off=new RoomEdit(1L,r.typeId(),"001",null,false);
        assertThrows(AuthFailure.class,()->inventory.room(owner,h,r.id(),off));
        db.sql("update room_commitment set hold_until=now() where type_id=?").param(r.typeId()).update();
        inventory.room(owner,h,r.id(),off);
        assertEquals(180,count("select count(*) from nightly_inventory where type_id=? and held=0 and total=0",r.typeId()));
        Runnable add=()->inventory.room(owner,h,null,new RoomEdit(2L,r.typeId(),"003",null,true));
        race(add,add);
        race(()->inventory.room(owner,h,r.id(),new RoomEdit(3L,r.typeId(),"001",null,true)),
            ()->controls.suspend(admin,h,new HotelControls.Suspension(3L,"Repairs")));
        assertEquals(4,inventory.types(owner,h).version());
        assertEquals(1,count("select count(*) from physical_room where hotel_id=? and number='003'",h));
    }

    @Autowired Availability availability;
    @Autowired Maintenance maintenance;
    @Autowired InventoryPreparation preparation;

    private Maintenance.BlockRequest block(long version,LocalDate date,int nights) {
        return new Maintenance.BlockRequest(version,date,date.plusDays(nights),"  Paint walls  ");
    }

    @Test void calendarAndMaintenanceApi() throws Exception {
        UUID h=approved();
        var data=availability.calendar(owner,h);
        var today=data.today();
        var room=data.rooms().getFirst();
        String url=root+"hotels/"+h+"/availability-calendar";
        String path="rooms/"+room.id()+"/maintenance-blocks";
        mvc.perform(get(url).cookie(partner)).andExpect(status().isOk())
            .andExpect(jsonPath("$.types[0].nights.length()").value(30))
            .andExpect(jsonPath("$.types[0].nights[0].date").value(today.toString()))
            .andExpect(jsonPath("$.types[0].nights[29].date").value(today.plusDays(29).toString()))
            .andExpect(jsonPath("$.types[0].nights[0].price").value("7500.10"));
        for (var invalid:List.of(block(1,today.minusDays(1),1),block(1,today,0),block(1,today,-1),
            block(1,today.plusDays(179),2),new Maintenance.BlockRequest(1L,today,today.plusDays(1),"    roof  "),
            new Maintenance.BlockRequest(1L,today,today.plusDays(1),"a".repeat(501))))
            change(partner,path,invalid).andExpect(status().isBadRequest());
        change(partner,path,block(0,today,1)).andExpect(status().isConflict());
        change(partner,path,block(1,today,2)).andExpect(status().isNoContent());
        change(partner,path,block(1,today.plusDays(1),3)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("BLOCK_OVERLAP"))
            .andExpect(jsonPath("$.dates[0]").value(today.plusDays(1).toString()));
        change(partner,path,block(1,today.plusDays(2),1)).andExpect(status().isNoContent());
        change(partner,path,block(1,today.plusDays(179),1)).andExpect(status().isNoContent());
        mvc.perform(get(root+path).cookie(partner)).andExpect(jsonPath("$[0].status").value("SCHEDULED"))
            .andExpect(jsonPath("$[2].status").value("ONGOING")).andExpect(jsonPath("$[2].reason").value("Paint walls"));
        var nights=availability.calendar(owner,h).types().getFirst().nights();
        for (int i=0;i<30;i++) {
            var n=nights.get(i);
            assertEquals(1,n.total());
            assertEquals(i<3?1:0,n.blocked());
            assertEquals(1-n.blocked(),n.sellable());
            assertEquals(n.sellable(),n.free());
            assertEquals(i<3,n.soldOut());
        }
        var history=maintenance.history(owner,room.id());
        for (var item:history) {
            String release="maintenance-blocks/"+item.id()+"/release";
            change(partner,release,null).andExpect(status().isNoContent());
            change(partner,release,null).andExpect(status().isNoContent());
        }
        assertEquals(data,availability.calendar(owner,h));
        assertTrue(maintenance.history(owner,room.id()).stream().allMatch(b->b.status().equals("RELEASED")));
        assertEquals(3,count("select count(*) from room_block where released_by=actor_id and actor_id=?",owner));
    }

    @Test void maintenancePermissionsAndSuspension() throws Exception {
        var h=create();
        var url=root+"hotels/"+h+"/availability-calendar";
        mvc.perform(get(url).cookie(partner)).andExpect(status().isConflict());
        reviews.decide(admin,h,0,null);
        var calendar=availability.calendar(owner,h);
        UUID room=calendar.rooms().getFirst().id();
        String path="rooms/"+room+"/maintenance-blocks";
        var request=block(1,calendar.today(),1);
        mvc.perform(post(root+path).cookie(partner).contentType("application/json")
            .content(json.writeValueAsBytes(request))).andExpect(status().isForbidden());
        UUID id=maintenance.block(owner,room,request);
        String release="maintenance-blocks/"+id+"/release";
        var other=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        for (var user:List.of(reviewer,other,login(UUID.randomUUID(),"GUEST","ACTIVE"),
            login(UUID.randomUUID(),"PARTNER","PENDING_APPROVAL"))) {
            int expected=user==other ? 404 : 403;
            for (var result:List.of(mvc.perform(get(url).cookie(user)),mvc.perform(get(root+path).cookie(user)),
                change(user,path,request),change(user,release,null)))
                result.andExpect(status().is(expected)).andExpect(jsonPath("$.references").doesNotExist())
                    .andExpect(jsonPath("$.dates").doesNotExist());
        }
        controls.suspend(admin,h,new HotelControls.Suspension(1L,"Repairs"));
        assertEquals("SUSPENDED",availability.calendar(owner,h).status());
        maintenance.release(owner,id);
        maintenance.block(owner,room,block(2,calendar.today(),1));
        assertThrows(AuthFailure.class,()->inventory.room(owner,h,room,new RoomEdit(2L,calendar.rooms().getFirst().typeId(),"001",null,false)));
    }

    private void reserve(UUID type,UUID room,LocalDate date,boolean fixed,boolean hold) {
        db.sql("""
            insert into room_commitment(id,type_id,room_id,arrival,departure,adults,children,fixed,
                hold_until,snapshot,booking_reference)
            values (?,?,?,?,?,1,0,?,case when ? then now()+interval '10 minutes' end,'{}','STAY-42')
            """).params(UUID.randomUUID(),type,room,date,date.plusDays(2),fixed,hold).update();
        db.sql("update nightly_inventory set held=?,sold=? where type_id=? and stay_date>=? and stay_date<?")
            .params(hold?1:0,hold?0:1,type,date,date.plusDays(2)).update();
    }

    @Test void continuityAndOwnerConflictDetails() throws Exception {
        UUID h=approved();
        var first=inventory.rooms(owner,h).items().getFirst();
        inventory.room(owner,h,null,new RoomEdit(1L,first.typeId(),"002",null,true));
        var calendar=availability.calendar(owner,h);
        var second=calendar.rooms().getLast();
        var today=calendar.today();
        reserve(first.typeId(),first.id(),today,true,false);
        String path="rooms/"+first.id()+"/maintenance-blocks";
        change(partner,path,block(2,today,1)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.references[0]").value("STAY-42")).andExpect(jsonPath("$.dates[0]").value(today.toString()));
        db.sql("update room_commitment set fixed=false where type_id=?").param(first.typeId()).update();
        change(partner,path,block(2,today,1)).andExpect(status().isNoContent());
        assertEquals(second.id(),db.sql("select room_id from room_commitment where type_id=?").param(first.typeId()).query(UUID.class).single());
        String secondPath="rooms/"+second.id()+"/maintenance-blocks";
        for (int offset:List.of(0,1))
            change(partner,secondPath,block(2,today.plusDays(offset),1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAINTENANCE_CONFLICT"))
                .andExpect(jsonPath("$.references[0]").value("STAY-42"))
                .andExpect(jsonPath("$.dates[0]").value(today.plusDays(offset).toString()));
        assertTrue(maintenance.history(owner,second.id()).isEmpty());
        var nights=availability.calendar(owner,h).types().getFirst().nights();
        assertEquals(1,nights.getFirst().sold());
        assertEquals(0,nights.getFirst().free());
        assertEquals(1,nights.get(1).free());
    }

    @Test void concurrentBlocksReleasesAndDailyPreparation() throws Exception {
        UUID h=approved();
        var first=inventory.rooms(owner,h).items().getFirst();
        UUID type=first.typeId();
        inventory.room(owner,h,null,new RoomEdit(1L,type,"002",null,true));
        var data=availability.calendar(owner,h);
        var start=data.today();
        var second=data.rooms().getLast();
        reserve(type,first.id(),start,false,true);
        var req=block(2,start,2);
        race(()->maintenance.block(owner,first.id(),req),()->maintenance.block(owner,second.id(),req));
        UUID id=db.sql("select b.id from room_block b join physical_room r on r.id=b.room_id where r.type_id=?")
            .param(type).query(UUID.class).single();
        db.sql("delete from nightly_inventory where type_id=? and stay_date in (?,?)")
            .params(type,start,start.plusDays(179)).update();
        db.sql("update hotel set inventory_prepared_on=null where id=?").param(h).update();
        try (var pool=Executors.newFixedThreadPool(2)) {
            var a=pool.submit(preparation::daily);
            var b=pool.submit(preparation::daily);
            a.get(60,TimeUnit.SECONDS);
            b.get(60,TimeUnit.SECONDS);
            preparation.prepare(true);
            assertEquals(180,count("select count(*) from nightly_inventory where type_id=?",type));
            assertEquals(2,count("select count(*) from nightly_inventory where type_id=? and total=2 and held=1 and blocked=1",type));
            var night=availability.calendar(owner,h).types().getFirst().nights().getFirst();
            assertEquals(1,night.held());
            assertEquals(0,night.free());
            var x=pool.submit(()->maintenance.release(owner,id));
            var y=pool.submit(()->maintenance.release(owner,id));
            x.get(20,TimeUnit.SECONDS);
            y.get(20,TimeUnit.SECONDS);
        }
        assertEquals(180,count("select count(*) from nightly_inventory where type_id=? and blocked=0",type));
        db.sql("update room_commitment set hold_until=now() where type_id=?").param(type).update();
        assertEquals(2,availability.calendar(owner,h).types().getFirst().nights().getFirst().free());
        assertEquals(0,count("select count(*) from nightly_inventory where type_id=? and held>0",type));
        Runnable add=()->maintenance.block(owner,first.id(),req);
        race(add,add);
    }

    @Test void earlyReleasePreservesPastAndRejectsInactiveRooms() {
        UUID h=approved();
        var data=availability.calendar(owner,h);
        var r=data.rooms().getFirst();
        var today=data.today();
        var id=maintenance.block(owner,r.id(),block(1,today,2));
        db.sql("update room_block set starts=? where id=?").params(today.minusDays(1),id).update();
        db.sql("insert into nightly_inventory(type_id,stay_date,total,blocked) values (?,?,1,1)")
            .params(r.typeId(),today.minusDays(1)).update();
        maintenance.release(owner,id);
        assertEquals(today,maintenance.history(owner,r.id()).getFirst().releaseFrom());
        assertEquals(1,count("select count(*) from nightly_inventory where type_id=? and blocked=1",r.typeId()));
        UUID past=UUID.randomUUID();
        db.sql("""
            insert into room_block(id,room_id,starts,ends,reason,actor_id,created_at)
            values (?,?,?,?,'Past work',?,now())
            """).params(past,r.id(),today.minusDays(5),today,owner).update();
        assertEquals("COMPLETED",maintenance.history(owner,r.id()).getLast().status());
        assertThrows(AuthFailure.class,()->maintenance.release(owner,past));
        inventory.room(owner,h,r.id(),new RoomEdit(1L,r.typeId(),"001",null,false));
        assertThrows(AuthFailure.class,()->maintenance.block(owner,r.id(),block(2,today,1)));
    }

    @Test void maintenanceAndTransferSerialize() throws Exception {
        UUID h=approved();
        var r=inventory.rooms(owner,h).items().getFirst();
        inventory.type(owner,h,null,managed(1,"Double",8,List.of()),List.of());
        var data=availability.calendar(owner,h);
        var target=data.types().getFirst().id();
        race(()->maintenance.block(owner,r.id(),block(2,data.today(),1)),
            ()->inventory.room(owner,h,r.id(),new RoomEdit(2L,target,r.number(),null,true)));
        var after=availability.calendar(owner,h);
        boolean moved=after.rooms().getFirst().typeId().equals(target);
        assertEquals(moved,maintenance.history(owner,r.id()).isEmpty());
        assertEquals(moved?0:1,after.types().getLast().nights().getFirst().blocked());
    }

    @Autowired NightlyRates rates;

    ResultActions setRate(Cookie user,String url,Object body) throws Exception {
        return mvc.perform(put(url).cookie(user).with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(body)));
    }

    @Test void fridayReplacementAndCurrentBase() throws Exception {
        UUID hotel=approved();
        var data=availability.calendar(owner,hotel);
        var type=data.types().getFirst().id();
        var friday=data.today().with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
        var saturday=friday.plusDays(1);
        var sunday=friday.plusDays(2);
        var monday=friday.plusDays(3);
        String path=root+"room-types/"+type+"/price-overrides";
        String weekend=path+"/"+friday+"/"+sunday;
        String overlap=path+"/"+saturday+"/"+monday;
        setRate(partner,weekend,new RateEdit(1L,0L,"8500.5",false)).andExpect(status().isNoContent());
        mvc.perform(get(path).param("startDate",friday.toString()).param("endDate",monday.toString()).cookie(partner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.rateVersion").value(1))
            .andExpect(jsonPath("$.nights.length()").value(3)).andExpect(jsonPath("$.nights[0].price").value("8500.50"))
            .andExpect(jsonPath("$.nights[2].overridden").value(false));
        setRate(partner,weekend,new RateEdit(1L,1L,"8500.50",false)).andExpect(status().isNoContent());
        setRate(partner,overlap,new RateEdit(1L,1L,"9000.99",false)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("RATE_CONFIRMATION"));
        assertEquals(2,count("select count(*) from price_override where type_id=?",type));
        assertEquals(2,count("select count(*) from price_override_history where type_id=?",type));
        setRate(partner,overlap,new RateEdit(1L,1L,"9000.99",true)).andExpect(status().isNoContent());
        var selected=availability.calendar(owner,hotel).types().getFirst();
        assertEquals(2,selected.rateVersion());
        assertEquals(List.of("8500.50","9000.99","9000.99"),selected.nights().stream()
            .filter(n->n.overridden()).map(n->n.price()).toList());
        inventory.type(owner,hotel,type,managed(1,"Suite",8,List.of()),List.of());
        assertEquals("9000.99",rates.preview(owner,type,saturday,sunday).nights().getFirst().price());
        String deletePath=overlap+"?version=2&rateVersion=2&confirmed=";
        mvc.perform(delete(deletePath+"false").cookie(partner).with(csrf())).andExpect(status().isConflict());
        mvc.perform(delete(deletePath+"true").cookie(partner).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete(deletePath+"true").cookie(partner).with(csrf())).andExpect(status().isConflict());
        rates.remove(owner,type,saturday,monday,2,3,true);
        var after=rates.preview(owner,type,friday,monday);
        assertEquals(3,after.rateVersion());
        assertEquals(List.of("8500.50","8900.55","8900.55"),after.nights().stream().map(NightlyRates.RateNight::price).toList());
        assertEquals(6,count("select count(*) from price_override_history where type_id=?",type));
        assertEquals(2,count("select count(*) from price_override_history where actor_id=? and previous_price=9000.99 and next_price is null and base_price=8900.55",owner));
    }

    @Test void rateAuthorizationAndInputBoundaries() throws Exception {
        UUID h=approved();
        var data=availability.calendar(owner,h);
        UUID type=data.types().getFirst().id();
        LocalDate day=data.today(),end=day.plusDays(1);
        String path=root+"room-types/"+type+"/price-overrides";
        String interval=path+"/"+day+"/"+end;
        var valid=new RateEdit(1L,0L,"0.01",false);
        var other=login(UUID.randomUUID(),"PARTNER","ACTIVE");
        for (var caller:List.of(other,reviewer,login(UUID.randomUUID(),"GUEST","ACTIVE"),login(UUID.randomUUID(),"PARTNER","PENDING_APPROVAL"))) {
            int expected=caller==other?404:403;
            mvc.perform(get(path+"?startDate="+day+"&endDate="+end).cookie(caller)).andExpect(status().is(expected));
            setRate(caller,interval,valid).andExpect(status().is(expected));
            mvc.perform(delete(interval+"?version=1&rateVersion=0&confirmed=true").cookie(caller).with(csrf()))
                .andExpect(status().is(expected));
        }
        mvc.perform(put(interval).cookie(partner)).andExpect(status().isForbidden());
        for (String value:List.of("","0","-1","0.00","1e2","1.009","12345678901234"," 3","NaN"))
            setRate(partner,interval,new RateEdit(1L,0L,value,false)).andExpect(status().isBadRequest());
        setRate(partner,interval,Map.of("version",1,"rateVersion",0,"price","20","actor",owner))
            .andExpect(status().isBadRequest());
        for (var dates:List.of(day+"/"+day,end+"/"+day,day.minusDays(1)+"/"+end,day+"/"+day.plusDays(181)))
            setRate(partner,path+"/"+dates,valid).andExpect(status().isBadRequest());
        assertEquals(0,count("select count(*) from price_override_history where type_id=?",type));
        setRate(partner,interval,valid).andExpect(status().isNoContent());
        rates.set(owner,type,day.plusDays(179),data.horizonEnd(),new RateEdit(1L,1L,"9999999999999.99",false));
        assertEquals("9999999999999.99",rates.preview(owner,type,day,data.horizonEnd()).nights().getLast().price());
        assertThrows(AuthFailure.class,()->rates.preview(owner,UUID.randomUUID(),day,end));
    }

    @Test void ratesPreserveHeldAndSoldSnapshots() {
        for (boolean held:List.of(true,false)) {
            UUID h=approved();
            var data=availability.calendar(owner,h);
            var room=data.rooms().getFirst();
            UUID type=room.typeId();
            LocalDate start=data.today(),end=start.plusDays(2);
            reserve(type,room.id(),start,false,held);
            db.sql("update room_commitment set snapshot='{\"price\":\"7500.10\"}' where type_id=?").param(type).update();
            assertTrue(availability.calendar(owner,h).types().getFirst().nights().getFirst().soldOut());
            rates.set(owner,type,start,end,new RateEdit(1L,0L,"1",false));
            assertEquals("1.00",availability.calendar(owner,h).types().getFirst().nights().getFirst().price());
            rates.set(owner,type,start,end,new RateEdit(1L,1L,"2000.55",true));
            rates.remove(owner,type,start,end,1,2,true);
            assertEquals(1,count("select count(*) from room_commitment where type_id=? and snapshot->>'price'='7500.10' and released_at is null",type));
            var n=availability.calendar(owner,h).types().getFirst().nights().getFirst();
            assertEquals(held?1:0,n.held());
            assertEquals(held?0:1,n.sold());
            assertEquals("7500.10",n.price());
        }
    }

    @Test void rateEditsSerializeAndRespectHotelState() throws Exception {
        UUID h=create();
        var type=db.sql("select id from room_type where hotel_id=?").param(h).query(UUID.class).single();
        var day=LocalDate.now(ZoneId.of("Asia/Kolkata"));
        var end=day.plusDays(3);
        assertThrows(AuthFailure.class,()->rates.preview(owner,type,day,end));
        reviews.decide(admin,h,0,null);
        race(()->rates.set(owner,type,day,end,new RateEdit(1L,0L,"100",false)),
            ()->rates.set(owner,type,day,end,new RateEdit(1L,0L,"200",false)));
        assertEquals(3,count("select count(*) from price_override_history where type_id=?",type));
        race(()->rates.set(owner,type,day,end,new RateEdit(1L,1L,"300",true)),
            ()->rates.remove(owner,type,day,end,1,1,true));
        assertEquals(6,count("select count(*) from price_override_history where type_id=?",type));
        controls.suspend(admin,h,new HotelControls.Suspension(1L,"Repairs"));
        assertThrows(AuthFailure.class,()->rates.set(owner,type,day,end,new RateEdit(1L,2L,"10",true)));
        inventory.type(owner,h,type,new TypeEdit(2L,"Suite","View","50",2,2,2,false,List.of(),List.of()),List.of());
        rates.set(owner,type,day,end,new RateEdit(3L,2L,"10",true));
        var calendar=availability.calendar(owner,h);
        assertFalse(calendar.types().getFirst().active());
        assertEquals("SUSPENDED",calendar.status());
        assertEquals("10.00",calendar.types().getFirst().nights().getFirst().price());
    }
}

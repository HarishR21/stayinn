package com.stayinn;

import com.stayinn.auth.AuthFailure;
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

@SpringBootTest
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
        return mvc.perform(post(root+"sessions/password").with(csrf()).contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("email",address,"password",password))))
            .andExpect(status().isOk()).andReturn().getResponse().getCookie("SESSION");
    }

    @BeforeEach void setup() throws Exception {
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
}

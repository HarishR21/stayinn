package com.stayinn.booking;

import com.stayinn.hotel.ImageStore;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

@Component
@Profile("development")
@ConditionalOnProperty(name="stayinn.demo.enabled", havingValue="true")
@RequiredArgsConstructor
@Slf4j
class DemoSeeder implements ApplicationRunner {
    private final JdbcTemplate db;
    private final TransactionTemplate transaction;
    private final PasswordEncoder encoder;
    private final ImageStore store;
    private final ObjectMapper json;
    private final Clock clock;
    @Value("${stayinn.demo.password}") private String password;
    @Value("${stayinn.demo.guests:150}") private int guests;
    @Value("${stayinn.demo.bookings:2400}") private int bookings;

    public void run(ApplicationArguments args) {
        transaction.executeWithoutResult(status -> {
            db.execute("select pg_advisory_xact_lock(731103)");
            if (Boolean.TRUE.equals(db.queryForObject("""
                select exists(select from account) or exists(select from city)
                    or exists(select from amenity) or exists(select from coupon)
                    or exists(select from registration)
                """,Boolean.class))) {
                log.info("Demo seed skipped. Existing data preserved.");
                return;
            }
            if (guests<10 || guests>1000 || bookings<120 || bookings>5000 || password.length()<12)
                throw new IllegalArgumentException("Invalid demo volumes or password");
            var keys=new ArrayList<String>();
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    public void afterCompletion(int result) {
                        if (result==STATUS_ROLLED_BACK) for(String key:keys) {
                            try { store.remove(key); } catch(Exception e) { log.warn("Orphaned demo image {}",key); }
                        }
                    }
                });
            try {
                db.execute("set local time zone 'Asia/Kolkata'");
                db.execute("create temp table credentials(n int, hash text) on commit drop");
                for(int i=-2;i<=guests;i++)
                    db.update("insert into credentials values (?,?)",i,encoder.encode(password));
                script("catalog");
                var cache=new HashMap<Path,byte[]>();
                for(var photo:db.queryForList("select object_key,media_type from property_image order by object_key")) {
                    String key=photo.get("object_key").toString();
                    String source=key.substring(key.lastIndexOf('/')+1);
                    Path path=source.equals("fixture") ? Path.of("/demo-room.png")
                        : Path.of("/demo",key.contains("/hotel/")?"Hotels":"Rooms",source+".jpg");
                    byte[] bytes=cache.get(path);
                    if(bytes==null) {
                        bytes=source.equals("fixture") ? Files.readAllBytes(path) : jpeg(path);
                        cache.put(path,bytes);
                    }
                    keys.add(key);
                    store.put(key,photo.get("media_type").toString(),new ByteArrayInputStream(bytes),bytes.length);
                    if(!Arrays.equals(bytes,store.get(key))) throw new IOException("Image mismatch "+key);
                }
                new DemoStays(db,json,clock.instant()).load(bookings,guests);
                script("history");
                script("verify");
                log.info("Demo checks passed for {} bookings and {} guests",bookings,guests);
            } catch(Exception e) { throw new IllegalStateException("Demo setup failed",e); }
        });
    }

    private void script(String name) throws IOException {
        db.execute(new ClassPathResource("demo/"+name+".sql").getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    // Only trusted, repository-supplied photographs are mounted here.
    private byte[] jpeg(Path path) throws IOException {
        BufferedImage image;
        try(var input=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(Files.readAllBytes(path)))) {
            var reader=ImageIO.getImageReadersByFormatName("JPEG").next();
            try {
                reader.setInput(input);
                var params=reader.getDefaultReadParam();
                int step=Math.max(1,Math.max(reader.getWidth(0),reader.getHeight(0))/1600);
                params.setSourceSubsampling(step,step,0,0);
                image=reader.read(0,params);
            } finally { reader.dispose(); }
        }
        int w=image.getWidth(),h=image.getHeight();
        double scale=Math.min(1,1600.0/Math.max(w,h));
        var target=new BufferedImage((int)(w*scale),(int)(h*scale),BufferedImage.TYPE_INT_RGB);
        var g=target.createGraphics();
        try {
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(image,0,0,target.getWidth(),target.getHeight(),null);
        } finally { g.dispose(); image.flush(); }
        var out=new ByteArrayOutputStream();
        if(!ImageIO.write(target,"jpeg",out) || out.size()>5242880) throw new IOException("Invalid image "+path);
        return out.toByteArray();
    }
}

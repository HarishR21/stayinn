package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class PropertyImages {
    private final ImageStore store;
    private final JdbcClient db;

    record Photo(UUID id,String objectKey,String mediaType) {}
    record Content(String mediaType,byte[] bytes) {}

    static String validate(MultipartFile file) {
        if (file.isEmpty() || file.getSize()>5L*1024*1024) throw invalid();
        try (var input=file.getInputStream(); var data=new MemoryCacheImageInputStream(input)) {
            var readers=ImageIO.getImageReaders(data);
            if (!readers.hasNext()) throw invalid();
            var reader=readers.next();
            try {
                String format=reader.getFormatName().toLowerCase(Locale.ROOT);
                String mime="image/"+format;
                if (!Set.of("jpeg","png","webp").contains(format) || !mime.equals(file.getContentType()))
                    throw invalid();
                String name=Objects.toString(file.getOriginalFilename(),"").toLowerCase(Locale.ROOT);
                if (!name.endsWith("."+format) && !(format.equals("jpeg") && name.endsWith(".jpg"))) throw invalid();
                reader.setInput(data,true,true);
                if (reader.getWidth(0)>4096 || reader.getHeight(0)>4096) throw invalid();
                reader.addIIOReadWarningListener((source,warning)->{ throw invalid(); });
                reader.read(0).flush();
                return mime;
            } finally { reader.dispose(); }
        } catch (IOException | RuntimeException ex) { throw invalid(); }
    }

    private static AuthFailure invalid() { return new AuthFailure(400,"IMAGE_INVALID"); }
    private static AuthFailure unavailable() { return new AuthFailure(503,"IMAGE_STORAGE"); }

    // Register cleanup before the first remote write. Only a committed listing cancels it.
    List<Photo> stage(List<MultipartFile> files) {
        var formats=files.stream().map(PropertyImages::validate).toList();
        var photos=new ArrayList<Photo>();
        for (int i=0;i<files.size();i++) {
            var file=files.get(i);
            String key="listings/"+UUID.randomUUID();
            db.sql("insert into staged_image values (?,now()+interval '1 hour')").param(key).update();
            try (var input=file.getInputStream()) {
                store.put(key,formats.get(i),input,file.getSize());
            } catch (Exception ex) { throw unavailable(); }
            photos.add(new Photo(UUID.randomUUID(),key,formats.get(i)));
        }
        return photos;
    }

    Map<UUID,Photo> retained(UUID hotel) {
        var result=new HashMap<UUID,Photo>();
        db.sql("select id,object_key,media_type from property_image where hotel_id=?").param(hotel)
            .query(Photo.class).list().forEach(row->result.put(row.id(),row));
        return result;
    }

    Listing resolve(Listing listing,List<Photo> files,Map<UUID,Photo> old,Map<UUID,Photo> selected) {
        return resolve(files,old,selected,listing::withImages);
    }

    void updateType(UUID hotel,UUID type,List<String> refs,List<Photo> files) {
        var old=new HashMap<UUID,Photo>();
        db.sql("select id,object_key,media_type from property_image where hotel_id=? and type_id=?")
            .params(hotel,type).query(Photo.class).list().forEach(p->old.put(p.id(),p));
        var selected=new HashMap<UUID,Photo>();
        List<String> ids=resolve(files,old,selected,mapper->refs.stream().map(mapper).toList());
        db.sql("delete from property_image where type_id=?").param(type).update();
        attach(hotel,type,ids,selected);
    }

    private <T> T resolve(List<Photo> files,Map<UUID,Photo> old,Map<UUID,Photo> selected,
            java.util.function.Function<java.util.function.Function<String,String>,T> apply) {
        Map<String,Photo> available=new HashMap<>();
        old.forEach((id,p)->available.put(id.toString(),p));
        for (int i=0;i<files.size();i++) available.put("upload:"+i,files.get(i));
        var result=apply.apply(ref->{
            Photo photo=available.remove(ref);
            if (photo==null) throw invalid();
            selected.put(photo.id(),photo);
            return photo.id().toString();
        });
        for (var photo:files) {
            if (!selected.containsKey(photo.id()) || db.sql("delete from staged_image where object_key=?")
                .param(photo.objectKey()).update()!=1) throw invalid();
        }
        for (var photo:available.values())
            db.sql("insert into staged_image values (?,now())").param(photo.objectKey()).update();
        return result;
    }

    void attach(UUID hotel,UUID type,List<String> ids,Map<UUID,Photo> selected) {
        for (int i=0;i<ids.size();i++) {
            Photo photo=selected.get(UUID.fromString(ids.get(i)));
            db.sql("insert into property_image(id,hotel_id,type_id,position,media_type,object_key) values (?,?,?,?,?,?)")
                .params(photo.id(),hotel,type,i,photo.mediaType(),photo.objectKey()).update();
        }
    }

    Content read(UUID image,UUID caller) {
        var photo=db.sql("""
            select i.id,i.object_key,i.media_type from property_image i join hotel h on h.id=i.hotel_id
            left join account viewer on viewer.id=?
            where i.id=? and ((exists(select 1 from sellable_hotel s where s.id=h.id)
              and (i.type_id is null or exists(select from room_type t where t.id=i.type_id and t.active)))
              or (viewer.status='ACTIVE' and (viewer.id=h.owner_id or viewer.role='ADMIN')))
            """).params(caller,image).query(Photo.class).optional().orElseThrow(CatalogRules::missing);
        try { return new Content(photo.mediaType(),store.get(photo.objectKey())); }
        catch (Exception ex) { throw unavailable(); }
    }

    @org.springframework.transaction.annotation.Transactional
    @Scheduled(fixedDelay=600000,initialDelay=600000)
    public void cleanup() {
        for (String key:db.sql("select object_key from staged_image where expires_at<=now() order by expires_at limit 100 for update skip locked")
                .query(String.class).list()) {
            // Claim only expired, unreferenced objects. Failed cleanup remains retryable.
            if (db.sql("""
                update staged_image set expires_at=now()+interval '10 minutes'
                where object_key=? and expires_at<=now()
                """).param(key).update()==0) continue;
            try { store.remove(key); }
            catch (Exception unavailable) { continue; }
            db.sql("delete from staged_image where object_key=?").param(key).update();
        }
    }
}

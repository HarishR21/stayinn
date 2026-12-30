package com.stayinn.hotel;

import io.minio.*;
import java.io.InputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class S3ImageStore implements ImageStore {
    private final MinioClient client;
    private final String bucket;

    S3ImageStore(@Value("${IMAGE_ENDPOINT:http://minio:9000}") String endpoint,
                 @Value("${IMAGE_BUCKET:stayinn-images}") String bucket,
                 @Value("${IMAGE_ACCESS:}") String access,@Value("${IMAGE_SECRET:}") String secret) {
        this.bucket=bucket;
        var builder=MinioClient.builder().endpoint(endpoint);
        if (!access.isEmpty() && !secret.isEmpty()) builder.credentials(access,secret);
        client=builder.build();
    }

    public void put(String key,String mediaType,InputStream stream,long length) throws Exception {
        client.putObject(PutObjectArgs.builder().bucket(bucket).object(key).contentType(mediaType)
            .stream(stream,length,-1).build());
    }

    public byte[] get(String key) throws Exception {
        try (var in=client.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
            return in.readAllBytes();
        }
    }

    public void remove(String key) throws Exception {
        client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
    }
}

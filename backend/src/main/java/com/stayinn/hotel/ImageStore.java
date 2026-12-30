package com.stayinn.hotel;

import java.io.InputStream;

public interface ImageStore {
    void put(String key,String mediaType,InputStream stream,long length) throws Exception;
    byte[] get(String key) throws Exception;
    void remove(String key) throws Exception;
}

package com.stayinn.auth;

public class AuthFailure extends RuntimeException {
    public final int status;
    public AuthFailure(int status, String code) {
        super(code);
        this.status = status;
    }
}

package com.coldchain;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class BcryptTest {
    public static void main(String[] args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String hash = "123456";
        System.out.println("matches 123456: " + encoder.matches("123456", hash));
        System.out.println("matches admin: " + encoder.matches("admin", hash));
        System.out.println("matches password: " + encoder.matches("password", hash));
        // 生成一个新的 hash 用于对比
        System.out.println("new hash for 123456: " + encoder.encode("123456"));
    }
}

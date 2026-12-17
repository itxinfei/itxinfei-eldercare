package com.itxinfei.eldercare.test;

import java.util.Objects;

public class MyTests {
private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(MyTests.class);

    public static void main(String[] args) {

        int result = Objects.hash("123abc","f","dsd","好的");
        int result2 = Objects.hash("123abc","f","dsd","好的");

        log.info("{}", result);
        log.info("{}", result2);

    }
}
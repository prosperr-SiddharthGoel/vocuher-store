package com.prosperr.voucherstore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VoucherStoreApplication {
    public static void main(String[] args) {
        SpringApplication.run(VoucherStoreApplication.class, args);
    }
}

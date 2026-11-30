package com.prosperr.voucherstore.employee;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A demo employee of an enrolled company. The id is the stable "sub" sent to Hubble. */
@Entity
@Table(name = "employees")
public class Employee {
    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false)
    private String name;

    private String email;

    /** 10 digits, no country code (Hubble requirement). */
    @Column(nullable = false, length = 10)
    private String phoneNumber;

    private String company;

    protected Employee() {
    }

    public Employee(String id, String name, String email, String phoneNumber, String company) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.company = company;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getCompany() {
        return company;
    }
}

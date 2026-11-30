package com.prosperr.voucherstore.employee;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds demo employees on first start. Edit the phone numbers here (10 digits, no +91) before testing
 * if you want them to match real accounts; delete backend/data/ to reseed.
 */
@Component
public class DemoEmployeeSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoEmployeeSeeder.class);

    static final List<Employee> DEMO_EMPLOYEES = List.of(
            new Employee("emp-001", "Aarav Sharma", "aarav.sharma@example.com", "9000000001", "Acme Technologies"),
            new Employee("emp-002", "Diya Patel", "diya.patel@example.com", "9000000002", "Acme Technologies"),
            new Employee("emp-003", "Kabir Mehta", "kabir.mehta@example.com", "9000000003", "Globex Finance"));

    private final EmployeeRepository repository;

    public DemoEmployeeSeeder(EmployeeRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() == 0) {
            repository.saveAll(DEMO_EMPLOYEES);
            log.info("Seeded {} demo employees", DEMO_EMPLOYEES.size());
        }
    }
}

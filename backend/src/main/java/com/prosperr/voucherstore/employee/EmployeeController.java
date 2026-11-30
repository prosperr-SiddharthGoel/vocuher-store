package com.prosperr.voucherstore.employee;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    public record EmployeeResponse(String id, String name, String email, String company) {
    }

    private final EmployeeRepository repository;

    public EmployeeController(EmployeeRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<EmployeeResponse> list() {
        return repository.findAll(Sort.by("id")).stream()
                .map(e -> new EmployeeResponse(e.getId(), e.getName(), e.getEmail(), e.getCompany()))
                .toList();
    }
}

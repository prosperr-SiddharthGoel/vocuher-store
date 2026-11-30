package com.prosperr.voucherstore.sso;

import com.prosperr.voucherstore.employee.Employee;
import com.prosperr.voucherstore.employee.EmployeeRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Returns a ready-to-load Hubble SDK URL with a freshly signed 60 second JWT.
 * The app calls this every time it opens the store and never caches the result.
 */
@RestController
@RequestMapping("/api/sdk")
public class SdkSessionController {
    /** platform: "rn" (default, React Native WebView) or "web" (browser iframe). */
    public record SessionRequest(@NotBlank String employeeId, String route, Map<String, String> params, String platform) {
    }

    public record SessionResponse(String url, long expiresInSeconds) {
    }

    public record LogoutRequest(@NotBlank String employeeId) {
    }

    private final EmployeeRepository employees;
    private final JwtSigner jwtSigner;
    private final SdkUrlBuilder urlBuilder;
    private final HubbleLogoutService logoutService;

    public SdkSessionController(EmployeeRepository employees, JwtSigner jwtSigner, SdkUrlBuilder urlBuilder,
            HubbleLogoutService logoutService) {
        this.employees = employees;
        this.jwtSigner = jwtSigner;
        this.urlBuilder = urlBuilder;
        this.logoutService = logoutService;
    }

    @PostMapping("/session")
    public ResponseEntity<SessionResponse> createSession(@Valid @RequestBody SessionRequest request) {
        Employee employee = findEmployee(request.employeeId());
        String token = jwtSigner.sign(employee);
        String url = urlBuilder.build(request.route(), request.params(), token, request.platform());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new SessionResponse(url, JwtSigner.TOKEN_TTL_SECONDS));
    }

    /** Invalidates the employee's Hubble session (call on logout or account switch). */
    @PostMapping("/logout")
    public Map<String, Object> logout(@Valid @RequestBody LogoutRequest request) {
        Employee employee = findEmployee(request.employeeId());
        return logoutService.logout(employee.getId());
    }

    private Employee findEmployee(String employeeId) {
        return employees.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown employee: " + employeeId));
    }
}

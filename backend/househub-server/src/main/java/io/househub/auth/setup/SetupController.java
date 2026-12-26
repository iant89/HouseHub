package io.househub.auth.setup;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Creates the first admin account. Available only while no admin exists (ADR-022). */
@RestController
@RequestMapping("/api/v1/setup")
public class SetupController {

    public record AdminSetupRequest(
            @NotBlank @Size(max = 20) String setupCode,
            @NotBlank @Size(max = 100) String householdName,
            @NotBlank @Size(max = 60) String timeZone,
            @NotBlank @Size(max = 60) String displayName,
            @NotBlank @Pattern(regexp = "^[a-z0-9._-]{3,40}$") String username,
            @NotBlank @Size(min = 12, max = 200) String password) {
    }

    public record AdminSetupResponse(UUID accountId, UUID memberId) {
    }

    private final SetupService setup;

    public SetupController(SetupService setup) {
        this.setup = setup;
    }

    @PostMapping("/admin")
    public ResponseEntity<AdminSetupResponse> createAdmin(@Valid @RequestBody AdminSetupRequest request) {
        SetupService.Created created = setup.createFirstAdmin(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AdminSetupResponse(created.accountId(), created.memberId()));
    }
}

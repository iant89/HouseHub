package io.househub.household.api;

import io.househub.core.security.Caller;
import io.househub.core.security.CallerResolver;
import io.househub.household.service.MemberService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members")
public class MemberController {

    public record ChildRequest(@NotBlank @Size(max = 60) String displayName, @NotBlank String colour) {
    }

    private final MemberService members;
    private final CallerResolver callers;

    public MemberController(MemberService members, CallerResolver callers) {
        this.members = members;
        this.callers = callers;
    }

    @GetMapping
    public ResponseEntity<List<MemberService.Member>> list(HttpServletRequest request) {
        return callers.resolve(request)
                .map(c -> ResponseEntity.ok(members.list(c)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    @PostMapping
    public ResponseEntity<?> addChild(@Valid @RequestBody ChildRequest body, HttpServletRequest request) {
        Caller caller = callers.resolve(request).orElse(null);
        if (caller == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        MemberService.Member created = members.addChild(caller, new MemberService.NewChild(body.displayName(), body.colour()));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}

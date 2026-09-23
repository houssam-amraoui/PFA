package com.recruitai.common;

import com.recruitai.common.exception.ApiProblems;
import com.recruitai.common.exception.GlobalExceptionHandler;
import com.recruitai.common.security.SecurityConfiguration;
import com.recruitai.common.security.SecurityProperties;
import com.recruitai.common.web.CorrelationIdFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = FoundationProbeController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
        properties = "recruitai.security.allowed-origins=https://frontend.example")
@Import({SecurityConfiguration.class, ApiProblems.class, GlobalExceptionHandler.class, CorrelationIdFilter.class})
@EnableConfigurationProperties(SecurityProperties.class)
@WithMockUser
class FoundationWebTest {
    @Autowired MockMvc mvc;

    @Test @WithAnonymousUser
    void protectedRoutesRejectAnonymousWithoutLoginRedirectOrSession() throws Exception {
        mvc.perform(get("/api/v1/probe"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(header().doesNotExist("Location"))
                .andExpect(cookie().doesNotExist("JSESSIONID"));
    }

    @Test
    void invalidRequestHasFieldErrorsWithoutEchoingRejectedContent() throws Exception {
        mvc.perform(post("/api/v1/probe").with(csrf()).contentType("application/json")
                        .content("{\"name\":\"\",\"count\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].code", containsInAnyOrder("REQUIRED", "OUT_OF_RANGE")))
                .andExpect(jsonPath("$.fieldErrors[*].rejectedValue").doesNotExist());
    }

    @Test
    void unknownJsonFieldsAreRejected() throws Exception {
        mvc.perform(post("/api/v1/probe").with(csrf()).contentType("application/json")
                        .content("{\"name\":\"valid\",\"count\":1,\"role\":\"PLATFORM_ADMIN\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void invalidQueryParameterHasSafeFieldError() throws Exception {
        mvc.perform(get("/api/v1/probe/query").param("count", "-1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("count"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("OUT_OF_RANGE"));
    }

    @Test
    void malformedJsonAndUnsupportedMediaUseProblemDetails() throws Exception {
        mvc.perform(post("/api/v1/probe").with(csrf()).contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mvc.perform(post("/api/v1/probe").with(csrf()).contentType("text/plain").content("secret"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void writesRequireCsrf() throws Exception {
        mvc.perform(post("/api/v1/probe").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_FAILED"));
    }

    @Test
    void methodSecurityUsesSafeErrorResponse() throws Exception {
        mvc.perform(get("/api/v1/probe/admin"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void unexpectedAndPersistenceErrorsDoNotLeakInternals() throws Exception {
        mvc.perform(get("/api/v1/probe/failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("secret"))));
        mvc.perform(get("/api/v1/probe/conflict"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STATE_CONFLICT"))
                .andExpect(content().string(not(containsString("secret"))));
    }

    @Test
    void missingResourceUsesContract404() throws Exception {
        mvc.perform(get("/api/v1/missing"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void correlationIdMatchesHeaderAndDoesNotTrustCaller() throws Exception {
        var result = mvc.perform(get("/api/v1/probe/failure").header("X-Correlation-ID", "untrusted"))
                .andExpect(jsonPath("$.correlationId").isString()).andReturn();
        String id = result.getResponse().getHeader("X-Correlation-ID");
        java.util.UUID.fromString(id);
        org.assertj.core.api.Assertions.assertThat(result.getResponse().getContentAsString()).contains(id).doesNotContain("untrusted");
    }

    @Test @WithAnonymousUser
    void corsOnlyAllowsConfiguredOrigins() throws Exception {
        mvc.perform(options("/api/v1/probe").header("Origin", "https://frontend.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://frontend.example"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/v1/probe").header("Origin", "https://attacker.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}

/** Test fixture only: no business or probe routes are shipped in the application. */
@RestController
@RequestMapping("/api/v1/probe")
class FoundationProbeController {
    record Input(@NotBlank String name, @Min(0) int count) {}
    @GetMapping String get() { return "ok"; }
    @GetMapping("/query") int query(@RequestParam @Min(0) int count) { return count; }
    @PostMapping Input validate(@Valid @RequestBody Input input) { return input; }
    @GetMapping("/admin") @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    String admin() { return "ok"; }
    @GetMapping("/failure") String failure() { throw new IllegalStateException("secret internal details"); }
    @GetMapping("/conflict") String conflict() { throw new DataIntegrityViolationException("secret SQL"); }
}

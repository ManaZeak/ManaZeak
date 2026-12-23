package org.manazeak.manazeak.controller;

import org.junit.jupiter.api.BeforeEach;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.configuration.security.MzkGrantedAuthority;
import org.manazeak.manazeak.configuration.security.MzkUserDetail;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.manazeak.manazeak.entity.security.Privilege;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Arrays;

/**
 * Base class for controller integration tests.
 * Provides MockMvc setup and security context helpers.
 * Uses the full Spring context (Spring Boot 4 removed @WebMvcTest).
 */
public abstract class AbstractControllerTest extends AbstractManaZeakTest {

    @Autowired
    protected WebApplicationContext context;

    protected MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    /**
     * Sets up a security context for the given user with the specified privileges.
     * Authorities use the "SCOPE_" prefix to match what SecurityUtil expects
     * (production JWT authorities have this prefix).
     * Uses MzkUserDetail as the principal to support @AuthenticationPrincipal.
     *
     * @param user       The user to authenticate.
     * @param privileges The privileges to grant.
     */
    protected void setSecurityContext(MzkUser user, PrivilegeEnum... privileges) {
        var authorities = Arrays.stream(privileges)
                .map(p -> {
                    Privilege privilege = new Privilege();
                    privilege.setCodePrivilege("SCOPE_" + p.name());
                    return new MzkGrantedAuthority(privilege);
                })
                .toList();
        MzkUserDetail userDetail = new MzkUserDetail(user, authorities);
        var auth = new UsernamePasswordAuthenticationToken(userDetail, "pw", authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}

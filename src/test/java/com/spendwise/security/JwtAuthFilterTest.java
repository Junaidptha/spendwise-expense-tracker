package com.spendwise.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.entity.User;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

class JwtAuthFilterTest {

    private final JwtService jwtService = new JwtService("filter-test-secret-filter-test-secret-12", 60);
    private final CustomUserDetailsService userDetailsService = mock(CustomUserDetailsService.class);
    private final JwtAuthFilter filter = new JwtAuthFilter(jwtService, userDetailsService);
    private final FilterChain chain = mock(FilterChain.class);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validToken_marksRequestAsLoggedIn() throws Exception {
        User user = new User("Asha", "asha@test.com", "hash");
        when(userDetailsService.loadUserByUsername("asha@test.com")).thenReturn(user);
        MockHttpServletRequest request = requestWithHeader("Bearer " + jwtService.generateToken("asha@test.com"));

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isSameAs(user);
        verify(chain).doFilter(request, response);
    }

    @Test
    void noHeader_staysAnonymous() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void invalidToken_staysAnonymousButRequestContinues() throws Exception {
        MockHttpServletRequest request = requestWithHeader("Bearer not-a-real-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    @Test
    void validTokenButUserDeleted_staysAnonymous() throws Exception {
        when(userDetailsService.loadUserByUsername("gone@test.com")).thenThrow(new UsernameNotFoundException("gone"));
        MockHttpServletRequest request = requestWithHeader("Bearer " + jwtService.generateToken("gone@test.com"));

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void headerWithoutBearerPrefix_isIgnored() throws Exception {
        MockHttpServletRequest request = requestWithHeader("Basic abc123");

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private MockHttpServletRequest requestWithHeader(String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", value);
        return request;
    }
}

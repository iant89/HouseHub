package io.househub.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CsrfFilterTest {

    private final CsrfFilter filter = new CsrfFilter();

    @Test
    void unsafeRequestWithoutATokenIsRefused() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/logout");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("CSRF_FAILED");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void encodedAndParameterisedPathsAreNotAnEscape() throws Exception {
        for (String uri : new String[] {"/%61pi/v1/auth/logout", "/api/v1/auth/logout;x=1", "/api;x/v1/auth/logout"}) {
            FilterChain chain = mock(FilterChain.class);
            MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, chain);

            assertThat(response.getStatus()).as(uri).isEqualTo(403);
            verify(chain, never()).doFilter(request, response);
        }
    }

    @Test
    void matchingCookieAndHeaderAreAccepted() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/api/v1/members/1");
        request.setCookies(new jakarta.servlet.http.Cookie(CsrfFilter.CSRF_COOKIE, "abc123"));
        request.addHeader(CsrfFilter.CSRF_HEADER, "abc123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void safeMethodsPassWithoutAToken() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/auth/me");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }
}

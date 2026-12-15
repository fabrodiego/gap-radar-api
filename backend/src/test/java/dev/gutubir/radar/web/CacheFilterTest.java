package dev.gutubir.radar.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CacheFilterTest {

    private String cache(String uri) throws Exception {
        var resp = new MockHttpServletResponse();
        new CacheFilter().doFilter(new MockHttpServletRequest("GET", uri), resp, new MockFilterChain());
        return resp.getHeader("Cache-Control");
    }

    @Test
    void indexSemCacheEAssetsImutaveis() throws Exception {
        assertEquals("no-cache", cache("/"));
        assertEquals("no-cache", cache("/index.html"));
        assertEquals("public, max-age=31536000, immutable", cache("/assets/index-abc.js"));
        assertNull(cache("/api/vagas"));
    }
}

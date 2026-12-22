package com.cafematch;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Context must start without a Places key or a reachable Supabase DB. */
@SpringBootTest
class CafeMatchApplicationTest {

    @Test
    void contextLoads() {
    }
}

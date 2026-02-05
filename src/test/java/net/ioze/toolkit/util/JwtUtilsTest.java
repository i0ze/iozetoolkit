package net.ioze.toolkit.util;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class JwtUtilsTest {

    @Test
    void testTokenGenerationAndValidation() {
        String secret = "this-is-a-very-secure-secret-key-for-testing-purposes-only";
        JwtUtils jwtUtils = new JwtUtils(secret, 1000 * 60); // 1 minute

        String userId = "user123";
        String token = jwtUtils.generateToken(userId, Map.of("role", "admin"));

        assertNotNull(token);
        
        String extractedUser = jwtUtils.extractSubject(token);
        assertEquals(userId, extractedUser);
        
        String role = jwtUtils.extractClaim(token, "role", String.class);
        assertEquals("admin", role);
    }
    
    @Test
    void testExpiredToken() {
         // Token with 1ms expiration
        String secret = "this-is-a-very-secure-secret-key-for-testing-purposes-only";
        JwtUtils jwtUtils = new JwtUtils(secret, 1); 
        
        String token = jwtUtils.generateToken("user123");
        
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {}

        assertThrows(io.jsonwebtoken.ExpiredJwtException.class, () -> {
            jwtUtils.validateToken(token);
        });
    }
}

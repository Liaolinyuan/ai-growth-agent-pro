package cn.example.growthagent;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class GrowthAgentApplicationTests extends IntegrationTestBase {

    @Test
    void contextLoads() {
        assertTrue(true, "Application context loads successfully");
    }
}

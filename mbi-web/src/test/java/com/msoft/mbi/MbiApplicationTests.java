package com.msoft.mbi;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "MBI_INTEGRATION_TEST", matches = "true")
@org.springframework.test.context.ActiveProfiles("test")
@SpringBootTest
class MbiApplicationTests {

	@Test
	void contextLoads() {
	}

}

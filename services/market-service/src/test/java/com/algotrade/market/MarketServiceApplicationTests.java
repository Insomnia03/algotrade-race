package com.algotrade.market;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "app.scheduler.enabled=false")
class MarketServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
